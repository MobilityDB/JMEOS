/*****************************************************************************
 *
 * This MobilityDB code is provided under The PostgreSQL License.
 * Copyright (c) 2020-2026, Université libre de Bruxelles and MobilityDB
 * contributors
 *
 * Permission to use, copy, modify, and distribute this software and its
 * documentation for any purpose, without fee, and without a written
 * agreement is hereby granted, provided that the above copyright notice and
 * this paragraph and the following two paragraphs appear in all copies.
 *
 * IN NO EVENT SHALL UNIVERSITE LIBRE DE BRUXELLES BE LIABLE TO ANY PARTY FOR
 * DIRECT, INDIRECT, SPECIAL, INCIDENTAL, OR CONSEQUENTIAL DAMAGES, INCLUDING
 * LOST PROFITS, ARISING OUT OF THE USE OF THIS SOFTWARE AND ITS DOCUMENTATION,
 * EVEN IF UNIVERSITE LIBRE DE BRUXELLES HAS BEEN ADVISED OF THE POSSIBILITY
 * OF SUCH DAMAGE.
 *
 * UNIVERSITE LIBRE DE BRUXELLES SPECIFICALLY DISCLAIMS ANY WARRANTIES,
 * INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY
 * AND FITNESS FOR A PARTICULAR PURPOSE. THE SOFTWARE PROVIDED HEREUNDER IS ON
 * AN "AS IS" BASIS, AND UNIVERSITE LIBRE DE BRUXELLES HAS NO OBLIGATIONS TO
 * PROVIDE MAINTENANCE, SUPPORT, UPDATES, ENHANCEMENTS, OR MODIFICATIONS.
 *
 *****************************************************************************/

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Stream;

/**
 * Generates the JMEOS type layer: a class for every class of the MEOS object model, carrying the
 * readers and writers of its type, its {@code toString}, and the methods, operators and aggregates the
 * object model gives it.
 *
 * <p>The projection is MEOS.NET's {@code tools/objectgen.py}: its {@code Model._build} gives each
 * class its parent (the {@code lattice}, the template subtypes, the {@code companions}), its C type
 * ({@code classes.<Class>.cType}) and its MEOS type; its {@code portable_methods} gives each
 * encoding of the type's {@code typeEncodings} a writer {@code as<Format>} and a static reader
 * {@code from<Format>}, calling the function the catalog names for the class's SQL type
 * ({@code writers}/{@code readers}), else for its C type ({@code encoders}/{@code decoders}); and its
 * {@code to_string} makes {@code toString} the text writer the catalog names, with the decimal
 * digits the catalog records (rules 1 and 2 of the bindings in the input and output notes of
 * MobilityDB, doc/contributing/io/00-INDEX.md). The arguments and returns are marshalled by the
 * helpers of the generator beside it, #ObjectClassGenerator (#marshalArg, #isByteInput,
 * #isSizeOut, #scalarReturn), so the two layers cannot marshal one function two ways. A class with no
 * parent extends the generated {@code MeosObject}, which holds the pointer, as MEOS.NET's classes
 * extend its {@code MEOSObject}; a pointer of a temporal value, a set, a span or a span set is
 * answered through the generated {@code MeosFactory} as the class of the type its header carries,
 * and a pointer of a geometry or a geography as the one its geodetic flag states,
 * as MEOS.NET's {@code MEOSFactory} answers it. A class the catalog marks
 * {@code byValue} (a grid cell) is a record holding the value MEOS passes, its methods handing the
 * value over at each call; a parameter or result of its C type elsewhere is that record.
 *
 * <p>Every class carries the methods and operators the object model gives it
 * ({@code classes.<Class>.methods}/{@code operators}) and the aggregates of the catalog over its values
 * ({@code aggregates}), as PyMEOS's {@code tools/oo_codegen/classgen.py} writes the classes of a
 * family: #member, #aggregates. An array the catalog states a function answers
 * ({@code shape.arrayReturn}) is a {@code java.util.List} of its elements; the rows its SQL signatures
 * state the columns of ({@code sqlSignatures[].columns}) are a list of generated records, one a row,
 * as Spark and Flink answer each set-returning signature as an array of its rows: #rowMember. The
 * values a function answers through several out-parameters are the record the object model states
 * ({@code objectModel.records}): #recordMember.
 *
 * <p>Usage: {@code ObjectClassGenerator <meos-idl.json> <output dir>}
 */
public class ObjectClassGenerator {

    private static final String PACKAGE = "types";

    /** The portable spelling of each encoding, as MEOS.NET's {@code FORMAT_SPELLING}. */
    static final Map<String, String> FORMAT_SPELLING = new LinkedHashMap<>();
    static {
        FORMAT_SPELLING.put("text", "Text");
        FORMAT_SPELLING.put("ewkt", "EWKT");
        FORMAT_SPELLING.put("wkb", "Binary");
        FORMAT_SPELLING.put("hexwkb", "HexWKB");
        FORMAT_SPELLING.put("ewkb", "EWKB");
        FORMAT_SPELLING.put("hexewkb", "HexEWKB");
        FORMAT_SPELLING.put("mfjson", "MFJSON");
    }

    /**
     * The suffix of a concrete class of a template subtype, as MEOS.NET's {@code SUBTYPE_SUFFIX}, in the
     * order of the subtypes in tempSubtype, so that each class and switch it writes comes out the same
     * on every run.
     */
    private static final List<Map.Entry<String, String>> SUBTYPE_SUFFIX = List.of(
            Map.entry("TInstant", "Inst"), Map.entry("TSequence", "Seq"),
            Map.entry("TSequenceSet", "SeqSet"));

    /** One method of a generated class. */
    private record Method(String name, String fn, String javaReturn, boolean isStatic,
                          List<Arg> args, String body) {
        Method(String name, String fn, String javaReturn, boolean isStatic,
               List<Arg> args) {
            this(name, fn, javaReturn, isStatic, args, null);
        }
    }

    private final JsonNode root;
    private final Map<String, JsonNode> functions = new HashMap<>();
    private final Map<String, String> parent = new HashMap<>();
    private final Map<String, String> ctype = new HashMap<>();
    private final Map<String, String> meostype = new HashMap<>();
    private final Map<String, String> doc = new HashMap<>();
    /**
     * The class of each C type the catalog marks {@code byValue} ({@code classes.<Class>.byValue}): a
     * value MEOS passes as itself, never as a pointer, so the class holds the value rather than the
     * pointer #MeosObject holds. The by-value counterpart of #ctype, read the same way.
     */
    private final Map<String, String> valueClass = new HashMap<>();
    /** The Java type of the value a by-value class holds: the type its wrappers take and answer. */
    private final Map<String, String> valueJava = new HashMap<>();
    private final List<String> deferred = new ArrayList<>();
    /** The records the members answering rows answer, by name: the Java type and name of each field. */
    private final Map<String, List<String[]>> rowRecords = new TreeMap<>();
    /** The structs of the catalog a member takes or answers as a record of their fields. */
    private final Set<String> valueStructs = new TreeSet<>();
    /** The SQL type each record is the row of, or the SQL function answering it. */
    private final Map<String, String> rowOf = new HashMap<>();
    /** The members a class hands to the classes below it, whose rows it cannot name alone. */
    private final Map<String, List<JsonNode>> inheritedRows = new HashMap<>();
    /** The out-parameters of the member being built that #call gives a slot the rows are read from. */
    private Set<String> rowSlots = Set.of();

    /**
     * The catalog with each member the object model gives a {@code readableName} ({@code everLessThan}
     * on {@code eLessThan}, {@code temporalDwithin} on {@code tDwithin}) also stated under that name,
     * so the class carries the method of each name, built as every member is built and overloaded with
     * the members of its name. The catalog states the names (parser/readable.py of MEOS-API); the
     * binding keeps no rule of its own, as #withReadableNames of MEOS.js's codegen/ObjectGenerator.ts
     * reads them.
     */
    static JsonNode withReadableNames(JsonNode root) {
        if (!(root instanceof ObjectNode) || !root.path("objectModel").path("classes").isObject()) {
            return root;
        }
        ObjectNode copy = ((ObjectNode) root).deepCopy();
        copy.path("objectModel").path("classes").forEach(spec -> {
            for (String kind : new String[] {"methods", "operators"}) {
                JsonNode members = spec.path(kind);
                if (!members.isArray()) {
                    continue;
                }
                List<JsonNode> readable = new ArrayList<>();
                for (JsonNode e : members) {
                    if (e.hasNonNull("readableName")) {
                        readable.add(((ObjectNode) e.deepCopy()).put("ooName", e.path("readableName").asText()));
                    }
                }
                ((ArrayNode) members).addAll(readable);
            }
        });
        return copy;
    }

    ObjectClassGenerator(JsonNode root) {
        root = withReadableNames(root);
        this.root = root;
        for (JsonNode f : root.path("functions")) {
            functions.put(f.path("name").asText(), f);
        }
        for (JsonNode e : root.path("enums")) {
            enumNames.add(e.path("name").asText());
            if (e.path("text").isObject()) {
                enumText.put(e.path("name").asText(), e.path("text"));
            }
        }
        build();
        checkBindingScope();
    }

    /**
     * Refuse a class over a type the catalog marks {@code bindingScope} ({@code host}: the time
     * types a binding casts to its language's own; {@code none}: a type no binding carries), as
     * {@code check_scope_classes} of MEOS-API refuses one in the model, so a class over one stops
     * the generation rather than reaching the object layer.
     */
    private void checkBindingScope() {
        JsonNode encodings = root.path("typeEncodings");
        List<String> scoped = new ArrayList<>();
        for (String cls : new java.util.TreeSet<>(parent.keySet())) {
            String ct = ctype.get(cls);
            if (ct != null && encodings.path(ct).hasNonNull("bindingScope")) {
                scoped.add(cls + " (" + ct + ", bindingScope "
                        + encodings.path(ct).path("bindingScope").asText() + ")");
            }
        }
        if (!scoped.isEmpty()) {
            throw new IllegalStateException(
                    "classes over types out of the object layer: " + String.join("; ", scoped));
        }
    }

    /** The class hierarchy and types of the object model, as MEOS.NET's {@code Model._build}. */
    private void build() {
        JsonNode om = root.path("objectModel");
        JsonNode lattice = om.path("lattice");
        lattice.fields().forEachRemaining(e -> {
            JsonNode node = e.getValue();
            parent.put(e.getKey(), node.path("parent").isNull() ? null : node.path("parent").asText(null));
            JsonNode temptypes = node.path("temptypes");
            if (node.path("kind").asText().equals("leaf") && temptypes.size() == 1) {
                meostype.put(e.getKey(), temptypes.get(0).asText());
            }
            if (node.hasNonNull("doc")) {
                doc.put(e.getKey(), node.path("doc").asText());
            }
        });
        for (JsonNode v : om.path("axes").path("subtype").path("values")) {
            if (v.hasNonNull("class")) {
                parent.put(v.path("class").asText(), "Temporal");
            }
        }
        lattice.fields().forEachRemaining(e -> {
            if (!e.getValue().path("kind").asText().equals("leaf")) {
                return;
            }
            for (Map.Entry<String, String> s : SUBTYPE_SUFFIX) {
                String concrete = e.getKey() + s.getValue();
                if (om.path("classes").has(concrete)) {
                    parent.put(concrete, e.getKey());
                    doc.putIfAbsent(concrete, "A " + e.getKey() + " of subtype " + s.getKey() + ".");
                }
            }
        });
        om.path("companions").fields().forEachRemaining(fam -> {
            if (fam.getKey().startsWith("_")) {
                return;
            }
            fam.getValue().path("nodes").fields().forEachRemaining(e -> {
                if (e.getKey().startsWith("_")) {
                    return;
                }
                JsonNode node = e.getValue();
                parent.put(e.getKey(), node.path("parent").isNull() ? null : node.path("parent").asText(null));
                if (node.hasNonNull("temptype")) {
                    meostype.put(e.getKey(), node.path("temptype").asText());
                }
                if (node.hasNonNull("doc")) {
                    doc.putIfAbsent(e.getKey(), node.path("doc").asText());
                }
            });
        });
        om.path("classes").fields().forEachRemaining(e -> {
            if (e.getValue().hasNonNull("cType")) {
                ctype.put(e.getKey(), e.getValue().path("cType").asText());
                if (e.getValue().path("byValue").asBoolean(false)) {
                    valueClass.put(e.getValue().path("cType").asText(), e.getKey());
                }
            }
        });
        // A slot of a by-value C type states that type as its typedef and its width as its
        // canonical (FunctionsGenerator#slotType), and the wrapper takes and answers the width.
        // The record holds it in the one Java type every such slot maps to.
        for (JsonNode f : root.path("functions")) {
            List<JsonNode> slots = new ArrayList<>();
            slots.add(f.path("returnType"));
            f.path("params").forEach(slots::add);
            for (JsonNode s : slots) {
                String cls = valueClassOf(s);
                if (cls == null) {
                    continue;
                }
                String java = scalarReturn(
                        cleanType(FunctionsGenerator.slotType(s)));
                String known = valueJava.putIfAbsent(cls, java);
                if (java == null || (known != null && !known.equals(java))) {
                    throw new IllegalStateException("the by-value class " + cls + " has no single width: "
                            + known + " and " + s);
                }
            }
        }
    }

    /**
     * The by-value class a catalog slot holds a value of, through its typedef, or {@code null}; a
     * slot pointing at values of the type (an array of cells) holds none.
     */
    private String valueClassOf(JsonNode slot) {
        String cls = valueClass.get(slot.path("typedef").asText(""));
        return cls == null || slot.path("canonical").asText("").contains("*") ? null : cls;
    }

    /**
     * Whether the member takes the array the catalog states ({@code shape.inputArrays}) as a Java
     * array, an {@code int[]}, {@code long[]}, {@code double[]} or {@code boolean[]}, as
     * #arrayElement reads one of these elements back, rather than as a list: an array of cells
     * the class holds by value (#valueClass) is a list of those cells.
     */
    private boolean isJavaArray(JsonNode params, JsonNode spec) {
        String name = spec.path("param").asText();
        for (JsonNode p : params) {
            if (name.equals(p.path("name").asText()) && valueClass.containsKey(p.path("typedef").asText(""))) {
                return false;
            }
        }
        return spec.path("element").path("canonical").asText().matches("int|int32_t|double|bool|int64_t|uint64_t|DateADT");
    }

    /** Whether the class holds its value (#valueClass) rather than a pointer. */
    private boolean isByValue(String cls) {
        return valueJava.containsKey(cls);
    }

    /** The encoding of the class's C type in the catalog's typeEncodings, or a missing node. */
    private JsonNode encoding(String cls) {
        String ct = ctype.get(cls);
        return ct == null ? root.path("typeEncodings").path("") : root.path("typeEncodings").path(ct);
    }

    /**
     * The class of the operand at position {@code i} of f, as the SQL signatures of f state it: the
     * class whose SQL type each signature gives there, the nearest common class when they give
     * several, so that two functions taking one C type for different SQL types
     * ({@code tintersects_geo_tgeo} over {@code tgeometry}, {@code tintersects_geo_trgeometry} over
     * {@code trgeometry}) are two Java overloads the compiler tells apart. {@code held}, the class of
     * the C type, when a signature differs from f in arity, names a type no class has, or the class
     * is not below {@code held}.
     */
    private String operandClass(JsonNode f, JsonNode sigs, int i, String held, Set<String> generated) {
        if (held == null || sigs.isEmpty()) {
            return held;
        }
        String common = null;
        for (JsonNode sig : sigs) {
            JsonNode args = sig.path("args");
            if (args.size() != f.path("params").size()) {
                return held;
            }
            String cls = classOfSqlType(args.path(i).asText(), generated);
            if (cls == null) {
                return held;
            }
            common = common == null ? cls : nearestCommon(common, cls);
            if (common == null) {
                return held;
            }
        }
        return isSelfOrAncestor(held, common) ? common : held;
    }

    /**
     * The SQL signatures of f that apply to a member of the class: those whose operand at the
     * receiver's position is of the class, of a class below it or of a class above it, so that
     * {@code set_distance} on {@code IntSet} reads only the signature over {@code intset}; every
     * signature for a static member or when none applies.
     */
    private JsonNode applicableSignatures(JsonNode f, int receiver, String cls, Set<String> generated) {
        JsonNode sigs = f.path("sqlSignatures");
        if (receiver < 0 || sigs.isEmpty()) {
            return sigs;
        }
        ArrayNode out = new ObjectMapper().createArrayNode();
        for (JsonNode sig : sigs) {
            String r = classOfSqlType(sig.path("args").path(receiver).asText(), generated);
            if (r != null && (isSelfOrAncestor(cls, r) || isSelfOrAncestor(r, cls))) {
                out.add(sig);
            }
        }
        return out.isEmpty() ? sigs : out;
    }

    /** The generated class whose SQL type is {@code sql}, or {@code null}. */
    private String classOfSqlType(String sql, Set<String> generated) {
        for (String cls : generated) {
            if (sql.equals(sqlType(cls))) {
                return cls;
            }
        }
        return null;
    }

    /** The nearest class both classes are or descend from, or {@code null}. */
    private String nearestCommon(String a, String b) {
        for (String c = a; c != null; c = parent.get(c)) {
            if (isSelfOrAncestor(c, b)) {
                return c;
            }
        }
        return null;
    }

    /** The class's SQL type, its MEOS type's name without its {@code T_}, lower-cased. */
    private String sqlType(String cls) {
        String mt = meostype.get(cls);
        return mt == null ? null : mt.substring(2).toLowerCase(Locale.ROOT);
    }

    /**
     * The readers and writers of every encoding the catalog's typeEncodings gives the class's type,
     * as MEOS.NET's {@code portable_methods}: the function of the type's SQL name in
     * {@code readers}/{@code writers}, else the C type's {@code decoders}/{@code encoders}. A writer
     * a generated ancestor has is inherited. A reader is the class's own, whatever its ancestors
     * read: it is static and answers its class, {@code TInt.fromHexWKB} a {@code TInt}.
     */
    private List<Method> portableMethods(String cls, Set<String> taken) {
        List<Method> out = new ArrayList<>();
        String sql = sqlType(cls);
        JsonNode enc = encoding(cls);
        if (sql == null || enc.isMissingNode()) {
            return out;
        }
        for (JsonNode e : enc.path("encodings")) {
            String spelling = FORMAT_SPELLING.get(e.asText());
            if (spelling == null) {
                continue;
            }
            for (boolean reader : new boolean[] {false, true}) {
                String name = (reader ? "from" : "as") + spelling;
                String fn = enc.path(reader ? "readers" : "writers").path(e.asText()).path(sql).asText(null);
                if (fn == null) {
                    fn = enc.path(reader ? "decoders" : "encoders").path(e.asText()).asText(null);
                }
                if (fn == null || !reader && taken.contains(name)) {
                    continue;
                }
                Method m = reader ? reader(cls, name, fn) : writer(cls, name, fn);
                if (m != null) {
                    out.add(m);
                    taken.add(name);
                }
            }
        }
        return out;
    }

    /** The roles the object model names a reader and a writer of a type by. */
    private static final Set<String> READER_ROLES = Set.of("in", "hexIn");
    private static final Set<String> WRITER_ROLES = Set.of("out", "hexOut");

    /** Whether the object model names a member by its role, the reader or the writer of a type. */
    private static boolean roleNamed(JsonNode entry) {
        String name = entry.path("ooName").asText();
        return READER_ROLES.contains(name) || WRITER_ROLES.contains(name);
    }

    /**
     * The entry of the object model under the name the object layer gives it, as MEOS.NET's
     * {@code take_portable_names}: a reader or writer named by its role ({@code in}, {@code out},
     * {@code hexIn}, {@code hexOut}) takes the portable name of the first format, in the order of
     * #FORMAT_SPELLING, the catalog's typeEncodings reads or writes with its function for any type
     * (set_out is {@code Set.asText}, stbox_out {@code STBox.asEWKT}), and {@code null} where it
     * serves none: pose_out writes the PostgreSQL wire form, which {@code Pose.fromText} reads. Every
     * other entry keeps its name.
     */
    private JsonNode portableEntry(JsonNode entry) {
        if (!roleNamed(entry)) {
            return entry;
        }
        boolean reader = READER_ROLES.contains(entry.path("ooName").asText());
        String fn = entry.path("function").asText();
        for (Map.Entry<String, String> format : FORMAT_SPELLING.entrySet()) {
            for (JsonNode enc : root.path("typeEncodings")) {
                boolean serves = enc.path(reader ? "decoders" : "encoders").path(format.getKey()).asText("").equals(fn);
                for (JsonNode typed : enc.path(reader ? "readers" : "writers").path(format.getKey())) {
                    serves |= typed.asText().equals(fn);
                }
                if (serves) {
                    return ((ObjectNode) entry.deepCopy())
                            .put("ooName", (reader ? "from" : "as") + format.getValue());
                }
            }
        }
        return null;
    }

    /** A static reader: every parameter marshalled, the returned pointer wrapped in the class. */
    private Method reader(String cls, String name, String fn) {
        JsonNode f = functions.get(fn);
        if (f == null || !f.path("api").asText().equals("public")) {
            deferred.add(cls + "." + name + " — " + fn + " is no public function");
            return null;
        }
        String retC = cleanType(FunctionsGenerator.slotType(f.path("returnType")));
        if (isByValue(cls) ? !cls.equals(valueClassOf(f.path("returnType"))) : !retC.endsWith("*")) {
            deferred.add(cls + "." + name + " — " + fn + " returns " + retC + ", no "
                    + (isByValue(cls) ? ctype.get(cls) : "pointer"));
            return null;
        }
        List<Arg> args = marshal(f, 0, cls + "." + name);
        return args == null ? null : new Method(name, fn, cls, true, args);
    }

    /** An instance writer: the receiver forwarded as the pointer, the other parameters marshalled. */
    private Method writer(String cls, String name, String fn) {
        JsonNode f = functions.get(fn);
        if (f == null || !f.path("api").asText().equals("public")) {
            deferred.add(cls + "." + name + " — " + fn + " is no public function");
            return null;
        }
        String retC = cleanType(FunctionsGenerator.slotType(f.path("returnType")));
        String ret = valueClassOf(f.path("returnType")) != null ? valueClassOf(f.path("returnType"))
                : retC.equals("uint8_t *") ? "byte[]" : scalarReturn(retC);
        if (ret == null) {
            deferred.add(cls + "." + name + " — " + fn + " returns " + retC);
            return null;
        }
        // The receiver of a by-value class is its value, which the first parameter must take.
        JsonNode recv = f.path("params").path(0);
        if (isByValue(cls) && !cls.equals(valueClassOf(recv))) {
            deferred.add(cls + "." + name + " — " + fn + " takes no " + ctype.get(cls) + " first");
            return null;
        }
        List<Arg> args = marshal(f, 1, cls + "." + name);
        return args == null ? null : new Method(name, fn, ret, false, args);
    }

    /** The marshalled parameters of f from index {@code from}, as #ObjectClassGenerator marshals them. */
    private List<Arg> marshal(JsonNode f, int from, String where) {
        JsonNode params = f.path("params");
        Set<String> outs = new HashSet<>();
        for (JsonNode o : f.path("shape").path("outParams")) {
            outs.add(o.asText());
        }
        List<Arg> args = new ArrayList<>();
        for (int i = from; i < params.size(); i++) {
            JsonNode p = params.get(i);
            String pname = p.path("name").asText();
            if (outs.contains(pname) && isSizeOut(params, pname)) {
                continue;
            }
            String name = sanitize(pname);
            if (isByteInput(params, i)) {
                args.add(new Arg("byte[]", name, name));
                i++;
                continue;
            }
            String pC = cleanType(FunctionsGenerator.slotType(p));
            String vc = valueClassOf(p);
            if (vc != null && !outs.contains(pname)) {
                // A value of a by-value class crosses as the value it holds.
                args.add(new Arg(vc, name, name + ".value()"));
                continue;
            }
            Arg a = outs.contains(pname) ? null
                    : marshalArg(pC, name, f.path("name").asText());
            if (a == null || a.javaType().equals("Temporal") || a.javaType().startsWith("types.")) {
                deferred.add(where + " — argument " + name + " of type " + pC);
                return null;
            }
            args.add(a);
        }
        return args;
    }

    /**
     * The text writer of the class, as MEOS.NET's {@code text_writer}: the writer of its SQL type in
     * {@code writers.text}, else the text encoder of its C type. A class of a C type the catalog gives
     * no encoding, {@code text}, writes itself through its own output function (text_out).
     */
    private String textWriter(String cls) {
        JsonNode enc = encoding(cls);
        if (enc.isMissingNode()) {
            for (JsonNode entry : root.path("objectModel").path("classes").path(cls).path("methods")) {
                if (entry.path("ooName").asText().equals("out") && !entry.path("ooExclude").asBoolean(false)) {
                    return entry.path("function").asText();
                }
            }
        }
        String sql = sqlType(cls);
        if (sql != null) {
            String w = enc.path("writers").path("text").path(sql).asText(null);
            if (w != null) {
                return w;
            }
        }
        return enc.path("encoders").path("text").asText(null);
    }

    /**
     * The decimal digits a text writer takes by default, as MEOS.NET's {@code to_string}: the text
     * encoding's own default, else MEOS's {@code OUT_DEFAULT_DECIMAL_DIGITS}.
     */
    private String defaultDigits(String cls) {
        JsonNode enc = encoding(cls);
        for (JsonNode aux : new JsonNode[] {enc.path("encoderAux").path("text"), enc.path("out_aux")}) {
            for (JsonNode a : aux) {
                if (a.path("name").asText().equals("maxdd") && a.has("default")) {
                    return a.path("default").asText();
                }
            }
        }
        for (JsonNode m : root.path("macros")) {
            if (m.path("name").asText().equals("OUT_DEFAULT_DECIMAL_DIGITS")) {
                return m.path("value").asText();
            }
        }
        return null;
    }

    /** The enums of the catalog, which the wrappers take and answer as an {@code int}. */
    private final Set<String> enumNames = new HashSet<>();

    /**
     * The two functions reading and writing the values of an enum as text ({@code enums[].text}), as
     * MEOS.NET's {@code enum_text}: a member takes and answers such a value as SQL writes it
     * ({@code "linear"}), through MEOS's own functions, so the binding names no value of its own.
     */
    private final Map<String, JsonNode> enumText = new HashMap<>();

    /** The parameters, the call and the statements before it of one member, as #member builds them. */
    private record Call(List<Arg> args, List<String> call, String prelude, List<String> kept,
                        List<String> released) {

        /**
         * The body that runs {@code stmts} after the prelude, the values the call reads through a
         * C array of pointers ({@code kept}) reachable until it returns: a C array holds their
         * addresses only, and the cleaner of a value collected before the call releases what MEOS
         * then reads. The array MEOS writes into each slot of {@code released}, an output array the
         * member does not answer, is freed once the call returns.
         */
        String body(String stmts) {
            if (kept.isEmpty() && released.isEmpty()) {
                return prelude + stmts;
            }
            StringBuilder fence = new StringBuilder();
            for (String k : kept) {
                fence.append("            java.lang.ref.Reference.reachabilityFence(").append(k).append(");\n");
            }
            for (String r : released) {
                fence.append("            if (").append(r).append(".getLong(0) != 0) {\n")
                     .append("                functions.GeneratedFunctions.release(jnr.ffi.Pointer.wrap(")
                     .append("jnr.ffi.Runtime.getSystemRuntime(), ").append(r).append(".getLong(0)));\n")
                     .append("            }\n");
            }
            return prelude + "        try {\n" + stmts.replaceAll("(?m)^", "    ")
                    + "        } finally {\n" + fence + "        }\n";
        }
    }

    /**
     * The classes carrying the methods, operators and aggregates of the object model: every class it
     * states, as MEOS.NET's {@code tools/objectgen.py} gives each class its members.
     */
    private Set<String> memberClasses() {
        Set<String> out = new TreeSet<>();
        root.path("objectModel").path("classes").fieldNames().forEachRemaining(out::add);
        return out;
    }

    /** The C type a single pointer points at ({@code struct Raster *} gives {@code Raster}), or {@code null}. */
    private static String pointee(String c) {
        String t = cleanType(c);
        if (!t.endsWith("*") || t.endsWith("**")) {
            return null;
        }
        return t.substring(0, t.length() - 1).replace("struct ", "").trim();
    }

    /** Whether {@code anc} is the class or one of its ancestors. */
    private boolean isSelfOrAncestor(String anc, String cls) {
        for (String c = cls; c != null; c = parent.get(c)) {
            if (c.equals(anc)) {
                return true;
            }
        }
        return false;
    }

    /** The number of ancestors of the class. */
    private int depth(String cls) {
        int d = 0;
        for (String p = parent.get(cls); p != null && d < 64; p = parent.get(p)) {
            d++;
        }
        return d;
    }

    /**
     * The generated class holding a pointer of the C type, as MEOS.NET's {@code wrap_root}: the class
     * named as the C type, else the shallowest class of that C type, so a {@code GSERIALIZED *} is a
     * {@code Geo} with its {@code Geometry} and {@code Geography} below it, as a {@code Set *} is a
     * {@code Set}; {@code null} when two classes of the C type are equally shallow.
     */
    private String heldClass(String c, Set<String> generated) {
        String t = pointee(c);
        if (t == null) {
            return null;
        }
        if (TEMPORAL_STRUCTS.contains(t)) {
            return generated.contains("Temporal") ? "Temporal" : null;
        }
        // Over every class of the C type: a C type several classes share (a Span) is held by the
        // class of its own name, else by the shallowest.
        List<String> of = new ArrayList<>();
        for (Map.Entry<String, String> e : ctype.entrySet()) {
            if (e.getValue().equals(t)) {
                of.add(e.getKey());
            }
        }
        String cls = null;
        if (of.contains(t)) {
            cls = t;
        } else if (!of.isEmpty()) {
            of.sort(Comparator.comparingInt(this::depth));
            if (of.size() == 1 || depth(of.get(0)) < depth(of.get(1))) {
                cls = of.get(0);
            }
        }
        return cls != null && generated.contains(cls) && !isByValue(cls) ? cls : null;
    }

    /**
     * How an element of an array of structs crosses, its value written as {@code _e}, or {@code null}
     * when the element is no struct of the catalog or has no class: a value of a generated class
     * through its pointer, else as #ObjectClassGenerator#marshalArg passes one such struct.
     */
    private Arg structElement(String elem, String fn, Set<String> generated) {
        String t = structName(elem);
        boolean struct = false;
        for (JsonNode s : root.path("structs")) {
            struct |= s.path("name").asText().equals(t) && !s.path("fields").isEmpty();
        }
        if (t.contains("*") || !struct) {
            return null;
        }
        String held = heldClass(t + " *", generated);
        if (held != null) {
            return new Arg(held, "_e", "_e.getInner()");
        }
        Arg a = marshalArg(t + " *", "_e", fn);
        return a == null || a.javaType().equals("Temporal") ? null : a;
    }

    /** The parameter names of the out-parameters the catalog states for f. */
    private static Set<String> outParams(JsonNode f) {
        Set<String> outs = new HashSet<>();
        for (JsonNode o : f.path("shape").path("outParams")) {
            outs.add(o.asText());
        }
        return outs;
    }

    /**
     * The single value out-parameter a {@code bool} function folds to, as #ObjectClassGenerator folds
     * the bool+result pattern, or {@code null}.
     */
    private static String resultOut(JsonNode f) {
        JsonNode params = f.path("params");
        List<String> unfolded = new ArrayList<>();
        for (String o : outParams(f)) {
            if (!isSizeOut(params, o)) {
                unfolded.add(o);
            }
        }
        String retC = cleanType(FunctionsGenerator.slotType(f.path("returnType")));
        return retC.equals("bool") && unfolded.size() == 1 ? unfolded.get(0) : null;
    }

    /**
     * The Java parameters and the wrapper call of f, the parameters before {@code from} and the one at
     * {@code receiver} being the call expressions given, as {@code classgen.py}'s {@code argument}
     * unwraps each one: a value of a generated class or of a hand class crosses as its pointer, an
     * array the catalog states ({@code shape.inputArrays}) as a list whose size is its count, a byte
     * buffer as a {@code byte[]}; {@code null} with the member deferred when one cannot cross.
     */
    private Call call(JsonNode f, List<String> given, int receiver, String self, Set<String> generated,
                      String where, JsonNode sigs) {
        JsonNode params = f.path("params");
        Set<String> outs = outParams(f);
        String result = resultOut(f);
        Map<String, JsonNode> arrays = new java.util.LinkedHashMap<>();
        Map<String, String> countOf = new HashMap<>();
        for (JsonNode a : f.path("shape").path("inputArrays")) {
            arrays.put(a.path("param").asText(), a);
            String n = a.path("lengthFrom").path("name").asText(null);
            if (n == null) {
                deferred.add(where + " — array " + a.path("param").asText() + " of no count");
                return null;
            }
            // Arrays sharing a count (the values and their nodata flags) have the length of the first,
            // as #sameLength checks.
            countOf.putIfAbsent(n, a.path("param").asText());
        }
        Map<String, JsonNode> grids = inputGrids(f);
        Map<String, String> gridParts = new HashMap<>();
        for (Map.Entry<String, JsonNode> g : grids.entrySet()) {
            String n = "_" + sanitize(g.getKey());
            gridParts.put(g.getValue().path("rows").asText(), n + "Rows");
            gridParts.put(g.getValue().path("columns").asText(), n + "Columns");
            if (g.getValue().has("count")) {
                gridParts.put(g.getValue().path("count").asText(), n + "Rows * " + n + "Columns");
            }
            if (g.getValue().has("nulls")) {
                gridParts.put(g.getValue().path("nulls").asText(), n + "Nulls");
            }
        }
        Set<String> outputArrays = new HashSet<>();
        for (JsonNode a : f.path("shape").path("outputArrays")) {
            outputArrays.add(a.path("param").asText());
        }
        Set<String> nullable = new HashSet<>();
        for (JsonNode n : f.path("shape").path("nullable")) {
            nullable.add(n.asText());
        }
        List<Arg> args = new ArrayList<>();
        List<String> call = new ArrayList<>(given);
        StringBuilder prelude = new StringBuilder();
        List<String> kept = new ArrayList<>();
        List<String> released = new ArrayList<>();
        for (int i = given.size(); i < params.size(); i++) {
            JsonNode p = params.get(i);
            String pname = p.path("name").asText();
            String name = sanitize(pname);
            String pC = cleanType(FunctionsGenerator.slotType(p));
            if (i == receiver) {
                call.add(self);
                continue;
            }
            if (rowSlots.contains(pname)) {
                // An output array of a column, or its length, read once the call returns
                prelude.append("        Pointer _").append(name).append(" = jnr.ffi.Memory.allocateDirect(")
                       .append("jnr.ffi.Runtime.getSystemRuntime(), Long.BYTES, true);\n");
                call.add("_" + name);
                continue;
            }
            if (pname.equals(arrayCount(f)) && countedList(f) == null) {
                prelude.append("        Pointer _count = jnr.ffi.Memory.allocateDirect(")
                       .append("jnr.ffi.Runtime.getSystemRuntime(), Long.BYTES);\n");
                call.add("_count");
                continue;
            }
            if (outs.contains(pname) && (isSizeOut(params, pname) || pname.equals(result))) {
                continue;
            }
            // A pointer to a value of a class is the value itself, which the caller hands over for
            // the call to fill, as MEOS.NET takes it: rtree_search_stbox writes what it finds into the
            // MeosArray it is given, so one array serves the searches of a loop. It is an argument
            // as any other.
            if (outs.contains(pname) && (pC.endsWith("**") || heldClass(pC, generated) == null)) {
                // An output array beside the answered one (the bins of a split) is not answered.
                // An array of scalars goes to a slot whose array is freed after the call, whether
                // or not the catalog marks it nullable: tint_value_split tags its bins @nullable
                // and refuses a NULL. An array of pointers owns its elements too, so it is NULL
                // where the catalog marks it nullable and the member deferred otherwise.
                if (outputArrays.contains(pname) && pC.endsWith("**") && !pC.endsWith("***")
                        && scalarReturn(pC.substring(0, pC.length() - 2).trim()) != null) {
                    prelude.append("        Pointer _").append(name).append(" = jnr.ffi.Memory.allocateDirect(")
                           .append("jnr.ffi.Runtime.getSystemRuntime(), Long.BYTES, true);\n");
                    call.add("_" + name);
                    released.add("_" + name);
                    continue;
                }
                if (outputArrays.contains(pname) && nullable.contains(pname)) {
                    call.add("null");
                    continue;
                }
                deferred.add(where + " — out-parameter " + pname + " of type " + pC);
                return null;
            }
            if (gridParts.containsKey(pname)) {
                call.add(gridParts.get(pname));
                continue;
            }
            if (grids.containsKey(pname)) {
                String type = gridType(p);
                args.add(new Arg(type + "[][]", name, "_" + name));
                prelude.append(gridPrelude(name, type, grids.get(pname)));
                call.add("_" + name);
                continue;
            }
            if (countOf.containsKey(pname)) {
                call.add(length(params, arrays.get(countOf.get(pname))));
                continue;
            }
            if (isByteInput(params, i)) {
                args.add(new Arg("byte[]", name, name));
                call.add(name);
                i++;
                continue;
            }
            if (arrays.containsKey(pname)) {
                String elem = arrays.get(pname).path("element").path("canonical").asText();
                String held = heldClass(elem, generated);
                String buf = "_" + name;
                String fill;
                // A null element raises, as it does in MobilityDB, but in an array of texts whose
                // parameter the catalog states reads a NULL one (nullableElements)
                String item = "functions.MeosConvert.element(" + name + ".get(_i))";
                if (elem.replace("const ", "").trim().equals("text *")) {
                    // Each text is a value the wrapper builds and Java owns
                    String texts = buf + "Texts";
                    args.add(new Arg("java.util.List<String>", name, buf));
                    prelude.append("        Pointer[] ").append(texts).append(" = ").append(name)
                           .append(" == null ? null : new Pointer[").append(name).append(".size()];\n");
                    fill = texts + "[_i] = " + (p.path("nullableElements").asBoolean()
                            ? name + ".get(_i) == null ? null : GeneratedFunctions.cstring_to_text(" + name + ".get(_i))"
                            : "GeneratedFunctions.cstring_to_text(" + item + ")") + ";\n"
                            + "                " + buf + ".putPointer((long) _i * Long.BYTES, " + texts + "[_i]);";
                    kept.add(texts);
                } else if (held != null) {
                    // Each element owns its value, which the list keeps
                    args.add(new Arg("java.util.List<" + held + ">", name, buf));
                    fill = buf + ".putPointer((long) _i * Long.BYTES, " + item + ".getInner());";
                    kept.add(name);
                } else if (valueJava.getOrDefault(valueClass.get(p.path("typedef").asText("")), "").equals("long")) {
                    // A cell the class holds by value (an H3 index, a quadbin) is its 64-bit value
                    String vc = valueClass.get(p.path("typedef").asText(""));
                    args.add(new Arg("java.util.List<" + vc + ">", name, buf));
                    fill = buf + ".putLong((long) _i * Long.BYTES, " + item + ".value());";
                } else if (elem.equals("TimestampTz")) {
                    // As #arrayElement reads a timestamp back, through MeosConvert
                    args.add(new Arg("java.util.List<java.time.OffsetDateTime>", name, buf));
                    fill = buf + ".putLong((long) _i * Long.BYTES, functions.MeosConvert.toTimestampTz("
                            + item + "));";
                } else if (isJavaArray(params, arrays.get(pname)) && !elem.equals("bool")) {
                    // As #arrayElement reads them back: a date is its int, a 64-bit integer its long
                    String jt = elem.equals("double") ? "double" : elem.matches("int64_t|uint64_t") ? "long" : "int";
                    String width = elem.equals("double") ? "Double.BYTES"
                            : jt.equals("long") ? "Long.BYTES" : "Integer.BYTES";
                    args.add(new Arg(jt + "[]", name, buf));
                    prelude.append("        Pointer ").append(buf).append(" = null;\n")
                           .append("        if (").append(name).append(" != null) {\n")
                           .append("            ").append(buf).append(" = jnr.ffi.Memory.allocateDirect(")
                           .append("jnr.ffi.Runtime.getSystemRuntime(), Math.max(1, ").append(name)
                           .append(".length) * ").append(width).append(");\n")
                           .append("            ").append(buf).append(".put(0, ").append(name).append(", 0, ")
                           .append(name).append(".length);\n        }\n");
                    call.add(buf);
                    continue;
                } else if (structElement(elem, f.path("name").asText(), generated) != null) {
                    // An array of structs (the validity periods of a raster series) holds each
                    // element's bytes at the stride the catalog's layout gives, as
                    // ObjectLayerGenerator#structSize reads an array of spans back.
                    Arg e = structElement(elem, f.path("name").asText(), generated);
                    int stride = structSize(root, structName(elem));
                    String expr = e.callExpr().replace("_e", item);
                    args.add(new Arg("java.util.List<? extends " + e.javaType() + ">",
                            name, buf));
                    prelude.append("        Pointer ").append(buf).append(" = null;\n")
                           .append("        if (").append(name).append(" != null) {\n")
                           .append("            ").append(buf).append(" = jnr.ffi.Memory.allocateDirect(")
                           .append("jnr.ffi.Runtime.getSystemRuntime(), Math.max(1, ").append(name)
                           .append(".size()) * ").append(stride).append(");\n")
                           .append("            byte[] _bytes = new byte[").append(stride).append("];\n")
                           .append("            for (int _i = 0; _i < ").append(name).append(".size(); _i++) {\n")
                           .append("                ").append(expr).append(".get(0, _bytes, 0, ").append(stride)
                           .append(");\n")
                           .append("                ").append(buf).append(".put((long) _i * ").append(stride)
                           .append(", _bytes, 0, ").append(stride).append(");\n            }\n        }\n");
                    call.add(buf);
                    continue;
                } else if (valueStruct(elem + " *", generated) != null) {
                    // The elements one after another, and the texts they name, which the call reads
                    String rec = valueStruct(elem + " *", generated);
                    valueStructs.add(rec);
                    args.add(new Arg("java.util.List<" + rec + ">", name, buf));
                    prelude.append("        java.util.List<Pointer> ").append(buf)
                           .append("Texts = new java.util.ArrayList<>();\n")
                           .append("        Pointer ").append(buf).append(" = ").append(name)
                           .append(" == null ? null : ").append(rec).append(".block(").append(name).append(", ")
                           .append(buf).append("Texts);\n");
                    kept.add(buf + "Texts");
                    call.add(buf);
                    continue;
                } else if (elem.equals("bool")) {
                    // A C bool is one byte.
                    args.add(new Arg("boolean[]", name, buf));
                    prelude.append("        Pointer ").append(buf).append(" = null;\n")
                           .append("        if (").append(name).append(" != null) {\n")
                           .append("            ").append(buf).append(" = jnr.ffi.Memory.allocateDirect(")
                           .append("jnr.ffi.Runtime.getSystemRuntime(), Math.max(1, ").append(name)
                           .append(".length));\n")
                           .append("            for (int _i = 0; _i < ").append(name).append(".length; _i++) {\n")
                           .append("                ").append(buf).append(".putByte(_i, (byte) (").append(name)
                           .append("[_i] ? 1 : 0));\n            }\n        }\n");
                    call.add(buf);
                    continue;
                } else {
                    deferred.add(where + " — array " + pname + " of " + elem);
                    return null;
                }
                prelude.append("        Pointer ").append(buf).append(" = null;\n")
                       .append("        if (").append(name).append(" != null) {\n")
                       .append("            ").append(buf).append(" = jnr.ffi.Memory.allocateDirect(")
                       .append("jnr.ffi.Runtime.getSystemRuntime(), Math.max(1, ").append(name)
                       .append(".size()) * Long.BYTES);\n")
                       .append("            for (int _i = 0; _i < ").append(name).append(".size(); _i++) {\n")
                       .append("                ").append(fill).append("\n            }\n        }\n");
                call.add(buf);
                continue;
            }
            String vc = valueClassOf(p);
            String held = operandClass(f, sigs, i, heldClass(pC, generated), generated);
            String t = pointee(pC);
            Arg a;
            if (vc != null) {
                a = new Arg(vc, name, name + ".value()");
            } else if (held != null) {
                a = new Arg(held, name, name + ".getInner()");
            } else if (enumText.containsKey(pC)) {
                a = new Arg("String", name, "GeneratedFunctions."
                        + enumText.get(pC).path("fromString").asText() + "(" + name + ")");
            } else if (enumNames.contains(pC) || pC.equals("DateADT")) {
                a = new Arg("int", name, name);
            } else {
                a = marshalArg(pC, name, f.path("name").asText());
                if (a != null && a.javaType().equals("Temporal")) {
                    a = null;
                }
            }
            String rec = a != null || !p.path("cType").asText().startsWith("const ") ? null
                    : valueStruct(pC, generated);
            if (rec != null) {
                // One value MEOS reads is a block of one element
                valueStructs.add(rec);
                args.add(new Arg(rec, name, "_" + name));
                prelude.append("        java.util.List<Pointer> _").append(name)
                       .append("Texts = new java.util.ArrayList<>();\n")
                       .append("        Pointer _").append(name).append(" = ").append(name).append(" == null ? null : ")
                       .append(rec).append(".block(java.util.List.of(").append(name).append("), _").append(name)
                       .append("Texts);\n");
                kept.add("_" + name + "Texts");
                call.add("_" + name);
                continue;
            }
            if (a == null) {
                deferred.add(where + " — argument " + name + " of type " + pC);
                return null;
            }
            args.add(a);
            call.add(a.callExpr());
        }
        return new Call(args, call, sameLength(params, args, arrays, nullable) + prelude, kept, released);
    }

    /** The number of elements of the argument the array {@code a} of the catalog crosses as. */
    private String length(JsonNode params, JsonNode a) {
        String arr = sanitize(a.path("param").asText());
        return "(" + arr + " == null ? 0 : " + arr + (isJavaArray(params, a) ? ".length)" : ".size())");
    }

    /**
     * The statements refusing arrays of one count that differ in length: MEOS reads them in step up
     * to the count, the length of the first, so it reads a shorter one past its end. An array the
     * catalog marks nullable is compared where it is given, and one that is no argument of the
     * member is not compared.
     */
    private String sameLength(JsonNode params, List<Arg> args, Map<String, JsonNode> arrays, Set<String> nullable) {
        Set<String> given = new HashSet<>();
        for (Arg a : args) {
            given.add(a.name());
        }
        Map<String, List<JsonNode>> groups = new java.util.LinkedHashMap<>();
        for (JsonNode a : arrays.values()) {
            if (given.contains(sanitize(a.path("param").asText()))) {
                groups.computeIfAbsent(a.path("lengthFrom").path("name").asText(), k -> new ArrayList<>()).add(a);
            }
        }
        StringBuilder out = new StringBuilder();
        for (List<JsonNode> group : groups.values()) {
            if (group.size() < 2) {
                continue;
            }
            List<String> names = new ArrayList<>();
            List<String> differ = new ArrayList<>();
            for (JsonNode a : group) {
                String name = sanitize(a.path("param").asText());
                if (!names.isEmpty()) {
                    differ.add((nullable.contains(a.path("param").asText()) ? name + " != null && " : "")
                            + length(params, a) + " != " + length(params, group.get(0)));
                }
                names.add(name);
            }
            out.append("        if (").append(String.join("\n                || ", differ)).append(") {\n")
               .append("            throw new IllegalArgumentException(\"")
               .append(String.join(", ", names.subList(0, names.size() - 1))).append(" and ")
               .append(names.get(names.size() - 1))
               .append(" are read in step, so they hold the same number of elements.\");\n        }\n");
        }
        return out.toString();
    }

    /**
     * The C arrays f reads as the elements of a two-dimensional array row by row, each with the
     * layout its signatures state ({@code inputShape}): the parameters of its rows, its columns, its
     * number of elements and the flags of its NULL elements. An array whose element type no Java
     * array of objects holds, or that signatures lay out differently, is not among them.
     */
    private static Map<String, JsonNode> inputGrids(JsonNode f) {
        Map<String, JsonNode> grids = new TreeMap<>();
        Set<String> differing = new HashSet<>();
        for (JsonNode sig : f.path("sqlSignatures")) {
            for (JsonNode layout : sig.path("inputShape")) {
                String values = layout.path("values").asText();
                if (!layout.has("rows") || !layout.has("columns")) {
                    continue;
                }
                JsonNode known = grids.putIfAbsent(values, layout);
                if (known != null && !known.equals(layout)) {
                    differing.add(values);
                }
            }
        }
        for (JsonNode p : f.path("params")) {
            if (gridType(p) == null) {
                differing.add(p.path("name").asText());
            }
        }
        grids.keySet().removeAll(differing);
        return grids;
    }

    /** The Java type of an element of the C array p, which {@code null} states absent, or {@code null}. */
    private static String gridType(JsonNode p) {
        return switch (cleanType(FunctionsGenerator.slotType(p))) {
            case "double *" -> "Double";
            case "bool *" -> "Boolean";
            default -> null;
        };
    }

    /**
     * The statements writing the two-dimensional array {@code name} as the C array {@code _name} of
     * its elements row by row, with its numbers of rows and columns, and the flags of its absent
     * elements where the layout names a C array of them, an absent element else being the value the
     * layout states ({@code nullElement}). An array of no element is the {@code NULL} a wrapper
     * passes for one.
     */
    private static String gridPrelude(String name, String type, JsonNode layout) {
        String rows = "_" + name + "Rows";
        String cols = "_" + name + "Columns";
        boolean flags = layout.has("nulls");
        boolean bool = type.equals("Boolean");
        String absent = flags ? (bool ? "false" : "0") : layout.path("nullElement").asText(null);
        String value = absent == null ? "functions.MeosConvert.element(_e)" : "(_e == null ? " + absent + " : _e)";
        String alloc = " = jnr.ffi.Memory.allocateDirect(jnr.ffi.Runtime.getSystemRuntime(), " + rows + " * " + cols;
        return "        int " + rows + " = " + name + " == null ? 0 : " + name + ".length;\n"
                + "        int " + cols + " = " + rows + " == 0 ? 0 : " + name + "[0].length;\n"
                + "        Pointer _" + name + " = null;\n"
                + (flags ? "        Pointer _" + name + "Nulls = null;\n" : "")
                + "        if (" + cols + " > 0) {\n"
                + "            _" + name + alloc + (bool ? "" : " * Double.BYTES") + ");\n"
                + (flags ? "            _" + name + "Nulls" + alloc + ");\n" : "")
                + "            for (int _i = 0; _i < " + rows + "; _i++) {\n"
                + "                if (" + name + "[_i].length != " + cols + ") {\n"
                + "                    throw new IllegalArgumentException(\"the rows of " + name
                + " differ in length\");\n                }\n"
                + "                for (int _j = 0; _j < " + cols + "; _j++) {\n"
                + "                    " + type + " _e = " + name + "[_i][_j];\n"
                + "                    long _k = (long) _i * " + cols + " + _j;\n"
                + "                    _" + name + (bool ? ".putByte(_k, (byte) (" + value + " ? 1 : 0));\n"
                        : ".putDouble(_k * Double.BYTES, " + value + ");\n")
                + (flags ? "                    _" + name + "Nulls.putByte(_k, (byte) (_e == null ? 1 : 0));\n" : "")
                + "                }\n            }\n        }\n";
    }

    /**
     * The parameter holding the length of the array f answers ({@code shape.arrayReturn}, its
     * {@code lengthFrom} a parameter), or {@code null} when f answers no such array: one MEOS writes,
     * or the length of the array #countedList names.
     */
    private static String arrayCount(JsonNode f) {
        JsonNode ar = f.path("shape").path("arrayReturn");
        if (ar.isMissingNode() || !ar.path("lengthFrom").path("kind").asText().equals("param")) {
            return null;
        }
        return ar.path("lengthFrom").path("name").asText(null);
    }

    /**
     * The array f takes whose length #arrayCount is, so that f answers one element for each of its
     * values, or {@code null} when MEOS writes the length of the array f answers.
     */
    private static String countedList(JsonNode f) {
        for (JsonNode a : f.path("shape").path("inputArrays")) {
            if (a.path("lengthFrom").path("name").asText().equals(arrayCount(f))) {
                return a.path("param").asText();
            }
        }
        return null;
    }

    /**
     * The Java type of the elements of an array result and how element {@code _i} is read from the
     * block {@code _r}, or {@code null}: a pointer of a class in its class, a struct the catalog
     * states copied out of the block by its copy function into its class, a scalar read at its
     * width, a timestamp converted as the flat layer converts one, a C string read and released.
     */
    private String[] arrayElement(String elem, Set<String> generated) {
        String e = cleanType(elem).replace("struct ", "").trim();
        if (e.endsWith("**")) {
            return null;
        }
        if (e.equals("char *")) {
            return new String[] {"String", "GeneratedFunctions.takeString(_r.getPointer((long) _i * Long.BYTES))"};
        }
        if (e.endsWith("*")) {
            String held = heldClass(e, generated);
            if (held == null) {
                return null;
            }
            return new String[] {held, wrap(held, "_r.getPointer((long) _i * Long.BYTES)")};
        }
        String held = heldClass(e + " *", generated);
        if (held != null) {
            String copy = e.toLowerCase(Locale.ROOT) + "_copy";
            JsonNode cf = functions.get(copy);
            int size = structSize(root, e);
            if (cf == null || cf.path("params").size() != 1 || size <= 0) {
                return null;
            }
            return new String[] {held, "new " + held + "(GeneratedFunctions." + copy + "(_r.slice((long) _i * "
                    + size + ")))"};
        }
        return switch (e) {
            case "int", "int32_t", "uint32_t", "DateADT" ->
                    new String[] {"Integer", "_r.getInt((long) _i * Integer.BYTES)"};
            case "int64_t", "uint64_t" -> new String[] {"Long", "_r.getLong((long) _i * Long.BYTES)"};
            case "double" -> new String[] {"Double", "_r.getDouble((long) _i * Double.BYTES)"};
            case "bool" -> new String[] {"Boolean", "_r.getByte(_i) != 0"};
            case "TimestampTz" -> new String[] {"java.time.OffsetDateTime",
                    "functions.MeosConvert.toOffsetDateTime(_r.getLong((long) _i * Long.BYTES))"};
            default -> null;
        };
    }

    /**
     * The field of each root struct that holds the MEOS type of a value, as MEOS.NET's
     * {@code factory_file} names it: a pointer to one of these is answered as the class of its type.
     */
    static final Map<String, String> DISCRIMINATOR = new LinkedHashMap<>();

    /** The structs that begin with the Temporal header, as MEOS.NET's {@code TEMPORAL_STRUCTS}. */
    static final Set<String> TEMPORAL_STRUCTS = Set.of("Temporal", "TInstant", "TSequence", "TSequenceSet");
    static {
        DISCRIMINATOR.put("Temporal", "temptype");
        DISCRIMINATOR.put("Set", "settype");
        DISCRIMINATOR.put("Span", "spantype");
        DISCRIMINATOR.put("SpanSet", "spansettype");
    }

    /**
     * The root whose header carries no MEOS type but the flag of its geodetic class, as MEOS.NET's
     * {@code GEODETIC_FLAG} names it: the struct, its field and the macro of the flag, all three of the
     * catalog, as #DISCRIMINATOR names the fields of the other roots.
     */
    private static final String GEO = "Geo";
    private static final String GEO_STRUCT = "GSERIALIZED";
    private static final String GEO_FIELD = "gflags";
    private static final String GEO_FLAG = "LWFLAG_GEODETIC";

    /**
     * How a pointer the class holds is answered as a value of the class: through #factory for a root
     * the factory discriminates, so the value is of the class its own type names, else its constructor.
     */
    private String wrap(String cls, String ptr) {
        if (discriminated.contains(cls)) {
            return "MeosFactory.wrap" + cls + "(" + ptr + ")";
        }
        return "new " + cls + "(" + ptr + ")";
    }

    /**
     * How a reader of the class answers the pointer {@code _r}: through the factory, cast to the class,
     * for a class whose values the factory discriminates, so a {@code TFloat} read from text is the
     * {@code TFloatSeq} its text states; else its constructor.
     */
    private String readerAnswer(String cls) {
        String c = ctype.get(cls);
        String rootCls = c != null && TEMPORAL_STRUCTS.contains(c) ? "Temporal" : GEO_STRUCT.equals(c) ? GEO : c;
        if (rootCls != null && discriminated.contains(rootCls) && !cls.equals(rootCls)) {
            return "(" + cls + ") MeosFactory.wrap" + rootCls + "(_r)";
        }
        return wrap(cls, "_r");
    }

    /**
     * The roots the factory discriminates: those generated whose struct the catalog states with the
     * field holding the MEOS type, or the geodetic flag (#GEO), set by #run before any class is written.
     */
    private final Set<String> discriminated = new HashSet<>();

    /** The class below {@link #GEO} whose traits state it geodetic, or the one whose traits do not. */
    private String geoClass(boolean geodetic) {
        List<String> found = new ArrayList<>();
        for (JsonNode family : root.path("objectModel").path("companions")) {
            family.path("nodes").fields().forEachRemaining(e -> {
                boolean flagged = false;
                for (JsonNode t : e.getValue().path("traits")) {
                    flagged |= t.asText().equals("geodetic");
                }
                if (GEO.equals(e.getValue().path("parent").asText(null)) && flagged == geodetic) {
                    found.add(e.getKey());
                }
            });
        }
        if (found.size() != 1) {
            throw new IllegalStateException(GEO + " has the " + (geodetic ? "geodetic" : "planar") + " classes " + found);
        }
        return found.get(0);
    }

    /** The value of a macro of the catalog. */
    private int macroValue(String name) {
        for (JsonNode m : root.path("macros")) {
            if (m.path("name").asText().equals(name) && m.path("value").isInt()) {
                return m.path("value").asInt();
            }
        }
        throw new IllegalStateException("the macro " + name + " has no value in the catalog");
    }

    /** Whether a catalog struct states the field. */
    private boolean hasField(String struct, String field) {
        for (JsonNode s : root.path("structs")) {
            if (s.path("name").asText().equals(struct)) {
                for (JsonNode f : s.path("fields")) {
                    if (f.path("name").asText().equals(field)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** The byte offset of a field of a catalog struct. */
    private int fieldOffset(String struct, String field) {
        for (JsonNode s : root.path("structs")) {
            if (s.path("name").asText().equals(struct)) {
                for (JsonNode f : s.path("fields")) {
                    if (f.path("name").asText().equals(field)) {
                        return f.path("offset_bits").asInt() / 8;
                    }
                }
            }
        }
        throw new IllegalStateException(struct + "." + field + " is not in the catalog");
    }

    /** The value of a constant of a catalog enum. */
    private Integer enumValue(String en, String name) {
        for (JsonNode e : root.path("enums")) {
            if (e.path("name").asText().equals(en)) {
                for (JsonNode v : e.path("values")) {
                    if (v.path("name").asText().equals(name)) {
                        return v.path("value").asInt();
                    }
                }
            }
        }
        return null;
    }

    /**
     * The factory, as MEOS.NET's {@code MEOSFactory}: a MEOS value carries its type in its header, so
     * a pointer of a root is answered as the class the object model gives that type, read at the offset
     * the catalog's layout of the struct puts the field at; a temporal value of a leaf with classes per
     * subtype is refined by its {@code subtype} field. A type no class carries is answered as the root.
     * A geometry and a geography are one struct, told apart by the geodetic flag of its header (#GEO).
     */
    private String factory(Set<String> generated) {
        StringBuilder sb = new StringBuilder();
        sb.append(header())
          .append("/**\n * Answers a MEOS pointer as the class the object model gives the type the value carries\n")
          .append(" * in its header.\n */\n")
          .append("public final class MeosFactory {\n\n    private MeosFactory() {\n    }\n");
        Map<String, Integer> subValue = new LinkedHashMap<>();
        for (JsonNode v : root.path("objectModel").path("axes").path("subtype").path("values")) {
            if (v.hasNonNull("class")) {
                subValue.put(v.path("class").asText(), v.path("value").asInt());
            }
        }
        for (Map.Entry<String, String> d : DISCRIMINATOR.entrySet()) {
            String rootCls = d.getKey();
            if (!discriminated.contains(rootCls)) {
                continue;
            }
            int off = fieldOffset(rootCls, d.getValue());
            TreeMap<Integer, String> cases = new TreeMap<>();
            for (Map.Entry<String, String> m : meostype.entrySet()) {
                String cls = m.getKey();
                if (!generated.contains(cls) || !rootCls.equals(ctype.get(cls))) {
                    continue;
                }
                Integer value = enumValue("MeosType", m.getValue());
                if (value == null) {
                    continue;
                }
                List<String[]> concrete = new ArrayList<>();
                int subOff = rootCls.equals("Temporal") ? fieldOffset("Temporal", "subtype") : -1;
                if (rootCls.equals("Temporal")) {
                    for (Map.Entry<String, String> sfx : SUBTYPE_SUFFIX) {
                        String c = cls + sfx.getValue();
                        if (generated.contains(c) && cls.equals(parent.get(c)) && subValue.containsKey(sfx.getKey())) {
                            concrete.add(new String[] {String.valueOf(subValue.get(sfx.getKey())), c});
                        }
                    }
                }
                if (concrete.isEmpty()) {
                    cases.put(value, "                return new " + cls + "(p);  // " + m.getValue() + "\n");
                } else {
                    StringBuilder c = new StringBuilder("                // " + m.getValue() + "\n"
                            + "                switch (p.getByte(" + subOff + ") & 0xff) {\n");
                    for (String[] k : concrete) {
                        c.append("                    case ").append(k[0]).append(":\n")
                         .append("                        return new ").append(k[1]).append("(p);\n");
                    }
                    c.append("                    default:\n                        return new ").append(cls)
                     .append("(p);\n                }\n");
                    cases.put(value, c.toString());
                }
            }
            sb.append("\n    /** A pointer to a {@code ").append(rootCls).append("} as the class of its {@code ")
              .append(d.getValue()).append("}, at byte ").append(off).append("; {@code null} for none. */\n")
              .append("    public static ").append(rootCls).append(" wrap").append(rootCls).append("(Pointer p) {\n")
              .append("        if (p == null) {\n            return null;\n        }\n")
              .append("        switch (p.getByte(").append(off).append(") & 0xff) {\n");
            for (Map.Entry<Integer, String> c : cases.entrySet()) {
                sb.append("            case ").append(c.getKey()).append(":\n").append(c.getValue());
            }
            sb.append("            default:\n                return new ").append(rootCls).append("(p);\n")
              .append("        }\n    }\n");
        }
        if (discriminated.contains(GEO)) {
            int off = fieldOffset(GEO_STRUCT, GEO_FIELD);
            sb.append("\n    /** A pointer to a {@code ").append(GEO_STRUCT).append("} as the class its {@code ")
              .append(GEO_FLAG).append("} flag states, in {@code ").append(GEO_FIELD).append("} at byte ").append(off)
              .append("; {@code null} for none. */\n")
              .append("    public static ").append(GEO).append(" wrap").append(GEO).append("(Pointer p) {\n")
              .append("        if (p == null) {\n            return null;\n        }\n")
              .append("        return (p.getByte(").append(off).append(") & ").append(macroValue(GEO_FLAG))
              .append(") != 0 ? new ").append(geoClass(true)).append("(p) : new ").append(geoClass(false))
              .append("(p);\n    }\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    /** Whether a SQL signature of f states the columns of the rows it answers. */
    private static boolean hasRows(JsonNode f) {
        for (JsonNode s : f.path("sqlSignatures")) {
            if (!s.path("columns").isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** The SQL name of the function a signature of f states. */
    private static String sqlName(JsonNode f, JsonNode sig) {
        return sig.path("sqlName").asText(f.path("sqlfn").asText());
    }

    /**
     * The signatures stating the rows a member of the class answers: those over the class, a class
     * above it or a class below it; of these, when they are of several SQL functions
     * ({@code valueCount} and {@code valuePercent} over {@code raster_value_count}), those of the SQL
     * function the member is named as.
     */
    private List<JsonNode> rowSignatures(JsonNode f, String name, int receiver, String cls,
                                         Set<String> generated) {
        List<JsonNode> out = new ArrayList<>();
        for (JsonNode sig : f.path("sqlSignatures")) {
            if (sig.path("columns").isEmpty()) {
                continue;
            }
            String r = receiver < 0 ? null
                    : classOfSqlType(sig.path("args").path(receiver).asText(), generated);
            if (receiver < 0 || (r != null && (isSelfOrAncestor(cls, r) || isSelfOrAncestor(r, cls)))) {
                out.add(sig);
            }
        }
        // Every signature when none is over a type of a class (a raster), as #applicableSignatures
        boolean classed = false;
        for (JsonNode sig : f.path("sqlSignatures")) {
            classed |= receiver >= 0 && classOfSqlType(sig.path("args").path(receiver).asText(), generated) != null;
        }
        if (!classed) {
            for (JsonNode sig : f.path("sqlSignatures")) {
                if (!sig.path("columns").isEmpty() && !out.contains(sig)) {
                    out.add(sig);
                }
            }
        }
        Set<String> sql = new HashSet<>();
        for (JsonNode s : out) {
            sql.add(sqlName(f, s));
        }
        if (sql.size() > 1) {
            out.removeIf(s -> !sqlName(f, s).equals(name));
        }
        return out;
    }

    /**
     * The name of the record a row of the signature is: its SQL type ({@code ret}), each word of it
     * spelled as the class of that name spells it ({@code int_tstzspanset} is
     * {@code IntTsTzSpanSet}), else the SQL name of the function when the type is {@code record}
     * ({@code jsonbEach} is {@code JsonbEach}).
     */
    private static String rowName(JsonNode f, JsonNode sig, Set<String> generated) {
        String ret = sig.path("ret").asText();
        if (ret.equals("record")) {
            String n = sqlName(f, sig);
            return Character.toUpperCase(n.charAt(0)) + n.substring(1);
        }
        StringBuilder sb = new StringBuilder();
        for (String word : ret.split("_")) {
            String cls = generated.stream().filter(c -> c.equalsIgnoreCase(word)).findFirst().orElse(null);
            sb.append(cls != null ? cls : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return sb.toString();
    }

    /** The name of the field of a column in the Java idiom: {@code frame_id} is {@code frameId}, {@code W} is {@code w}. */
    static String fieldName(String column) {
        StringBuilder sb = new StringBuilder();
        boolean up = false;
        for (char ch : column.toCharArray()) {
            if (ch == '_') {
                up = sb.length() > 0;
                continue;
            }
            sb.append(sb.length() == 0 ? Character.toLowerCase(ch) : up ? Character.toUpperCase(ch) : ch);
            up = false;
        }
        return sanitize(sb.toString());
    }

    /** The boxed type of a Java primitive, or the type itself. */
    private static String boxed(String t) {
        return switch (t) {
            case "int" -> "Integer";
            case "long" -> "Long";
            case "double" -> "Double";
            case "boolean" -> "Boolean";
            default -> t;
        };
    }

    /** The primitive of a boxed Java type, or the type itself. */
    private static String unboxed(String t) {
        return switch (t) {
            case "Integer" -> "int";
            case "Long" -> "long";
            case "Double" -> "double";
            case "Boolean" -> "boolean";
            default -> t;
        };
    }

    /**
     * The class of a column, the nearest class above the classes of its SQL types over the
     * signatures ({@code tint} and {@code tfloat} give {@code TNumber}), or {@code null} when one of
     * them has no class.
     */
    private String columnClass(List<String> types, Set<String> generated) {
        String common = null;
        for (String t : types) {
            String cls = classOfSqlType(t, generated);
            if (cls == null) {
                return null;
            }
            common = common == null ? cls : nearestCommon(common, cls);
            if (common == null) {
                return null;
            }
        }
        return common;
    }

    /**
     * The Java type of the pointer {@code ptr} to a value of the class {@code held} and how it is
     * answered: as the class of the column when that class is below {@code held}, through the
     * factory for a class whose values the factory discriminates, else through its constructor.
     */
    private String[] narrowed(String held, String ptr, List<String> types, Set<String> generated) {
        String narrow = columnClass(types, generated);
        if (narrow == null || narrow.equals(held) || !isSelfOrAncestor(held, narrow)) {
            return new String[] {held, wrap(held, ptr)};
        }
        if (discriminated.contains(held)) {
            return new String[] {narrow, "(" + narrow + ") " + wrap(held, ptr)};
        }
        return discriminated.contains(narrow) ? new String[] {held, wrap(held, ptr)}
                : new String[] {narrow, wrap(narrow, ptr)};
    }

    /**
     * The Java type of element {@code idx} of the C array {@code block} of elements of C type
     * {@code elem}, and the statements declaring it as {@code var}, or {@code null}: a text as a
     * {@code String}, freed once read; a pointer as #narrowed answers it; a scalar as
     * #arrayElement reads it, held by the class of the column when MEOS passes that class by value.
     */
    private String[] rowElement(String elem, String block, String idx, String var, List<String> types,
                                Set<String> generated) {
        String e = cleanType(elem);
        if (e.equals("text *")) {
            String t = "_t" + var;
            return new String[] {"String",
                    "        Pointer " + t + " = " + block + ".getPointer((long) " + idx + " * Long.BYTES);\n"
                    + "        String " + var + " = " + t + " == null ? null : GeneratedFunctions.text_to_cstring(" + t + ");\n"
                    + "        if (" + t + " != null) {\n"
                    + "            functions.GeneratedFunctions.release(" + t + ");\n        }\n"};
        }
        String held = e.endsWith("*") && !e.endsWith("**") ? heldClass(e.replace("struct ", ""), generated) : null;
        String[] te;
        if (held != null) {
            te = narrowed(held, block + ".getPointer((long) " + idx + " * Long.BYTES)", types, generated);
        } else {
            String[] el = arrayElement(elem, generated);
            if (el == null) {
                return null;
            }
            te = new String[] {unboxed(el[0]), el[1].replaceAll("\\b_r\\b", block).replaceAll("\\b_i\\b", idx)};
            String narrow = columnClass(types, generated);
            if (narrow != null && isByValue(narrow) && te[0].equals(valueJava.get(narrow))) {
                te = new String[] {narrow, "new " + narrow + "(" + te[1] + ")"};
            }
        }
        return new String[] {te[0], "        " + te[0] + " " + var + " = " + te[1] + ";\n"};
    }

    /**
     * The Java type of a column of the rows of f and the statements declaring its value in row
     * {@code _i} as {@code var}, as the catalog states its source ({@code from}): the row's number
     * ({@code ordinal}); an element of the array f answers, a field of it ({@code field}) or a
     * value of a group of its elements ({@code element}); an element of an output array.
     */
    private String[] rowColumn(JsonNode f, JsonNode col, List<String> types, String var, boolean retSet,
                                Set<String> generated) {
        String from = col.path("from").asText();
        String i = retSet ? "_i" : "0";
        JsonNode ar = f.path("shape").path("arrayReturn");
        if (from.equals("ordinal")) {
            return new String[] {"int", "        int " + var + " = " + i + " + 1;\n"};
        }
        if (from.equals("return") && col.has("field")) {
            String st = structName(ar.path("element").path("canonical").asText());
            for (JsonNode s : root.path("structs")) {
                if (!s.path("name").asText().equals(st)) {
                    continue;
                }
                for (JsonNode fd : s.path("fields")) {
                    if (!fd.path("name").asText().equals(col.path("field").asText())) {
                        continue;
                    }
                    String at = "(long) " + i + " * " + s.path("sizeBytes").asInt() + " + "
                            + fd.path("offset_bits").asInt() / 8;
                    String fc = cleanType(fd.path("canonical").asText());
                    String held = fc.endsWith("*") ? heldClass(fc, generated) : null;
                    String[] te = held != null ? narrowed(held, "_r.getPointer(" + at + ")", types, generated)
                            : switch (fc) {
                                case "int", "int32_t", "uint32_t" -> new String[] {"int", "_r.getInt(" + at + ")"};
                                case "int64_t", "uint64_t" -> new String[] {"long", "_r.getLong(" + at + ")"};
                                case "double" -> new String[] {"double", "_r.getDouble(" + at + ")"};
                                case "bool" -> new String[] {"boolean", "_r.getByte(" + at + ") != 0"};
                                default -> null;
                            };
                    return te == null ? null
                            : new String[] {te[0], "        " + te[0] + " " + var + " = " + te[1] + ";\n"};
                }
            }
            return null;
        }
        if (from.equals("return") && col.has("element")) {
            int k = col.path("element").asInt();
            String idx = retSet ? (ar.has("groupSize") ? "_i * " + ar.path("groupSize").asInt() + " + " + k : null)
                    : String.valueOf(k);
            if (idx == null) {
                return null;
            }
            String[] e = rowElement(ar.path("element").path("canonical").asText(), "_r", idx, var, types, generated);
            if (e != null && col.has("offset")) {
                e[1] = e[1].replace(";\n", " + " + col.path("offset").asInt() + ";\n");
            }
            return e;
        }
        if (from.equals("return")) {
            if (ar.isMissingNode()) {
                String held = heldClass(cleanType(FunctionsGenerator.slotType(f.path("returnType"))), generated);
                String[] te = held == null ? null : narrowed(held, "_r", types, generated);
                return te == null ? null : new String[] {te[0], "        " + te[0] + " " + var + " = " + te[1] + ";\n"};
            }
            return rowElement(ar.path("element").path("canonical").asText(), "_r", i, var, types, generated);
        }
        for (JsonNode p : f.path("params")) {
            if (!p.path("name").asText().equals(from)) {
                continue;
            }
            String pc = cleanType(FunctionsGenerator.slotType(p));
            if (!pc.endsWith("**")) {
                return null;
            }
            String elem = pc.substring(0, pc.length() - 2).trim();
            String block = "_a" + sanitize(from);
            boolean list = false;
            for (JsonNode a : f.path("shape").path("outputArrays")) {
                list |= a.path("param").asText().equals(from) && a.has("lengthFrom");
            }
            if (!list) {
                return rowElement(elem, block, i, var, types, generated);
            }
            // An array column: every element, as many as the length the call writes
            String[] e = rowElement(elem, block, "_j", var + "e", types, generated);
            if (e == null) {
                return null;
            }
            String type = "java.util.List<" + boxed(e[0]) + ">";
            String n = "_" + sanitize(f.path("shape").path("outputArrays").get(0).path("lengthFrom").path("name").asText());
            return new String[] {type,
                    "        " + type + " " + var + " = new java.util.ArrayList<>();\n"
                    + "        for (int _j = 0; _j < " + n + ".getInt(0); _j++) {\n"
                    + e[1].replaceAll("(?m)^", "    ")
                    + "            " + var + ".add(" + var + "e);\n        }\n"};
        }
        return null;
    }

    /**
     * The member answering the rows of f, as the catalog's signatures over the class state them: a
     * list of records, one a row, or the record of the one row a signature not {@code retSet}
     * answers. The record is named as #rowName names it, and its fields are the columns, in their
     * order. A member over a class whose signatures name several records goes to the classes below
     * it, each answering the record its own signatures name.
     */
    private Method rowMember(String cls, JsonNode entry, JsonNode f, int receiver, Set<String> generated,
                             String where) {
        String name = entry.path("ooName").asText();
        List<JsonNode> sigs = rowSignatures(f, name, receiver, cls, generated);
        Set<String> names = new TreeSet<>();
        for (JsonNode s : sigs) {
            names.add(rowName(f, s, generated));
        }
        if (names.size() > 1) {
            boolean below = false;
            for (Map.Entry<String, String> e : parent.entrySet()) {
                if (cls.equals(e.getValue()) && generated.contains(e.getKey())) {
                    inheritedRows.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(entry);
                    below = true;
                }
            }
            if (!below) {
                deferred.add(where + " — rows of the records " + names);
            }
            return null;
        }
        if (names.isEmpty()) {
            // A member a class above hands down answers no row over a class no signature is of
            if (!inheritedRows.getOrDefault(cls, List.of()).contains(entry)) {
                deferred.add(where + " — no signature of " + f.path("name").asText() + " states its rows");
            }
            return null;
        }
        String rec = names.iterator().next();
        JsonNode sig = sigs.get(0);
        boolean retSet = sig.path("retSet").asBoolean(false);
        if (generated.contains(rec)) {
            deferred.add(where + " — its record " + rec + " is the name of a class");
            return null;
        }
        Set<String> slots = new HashSet<>();
        List<String> blocks = new ArrayList<>();
        for (JsonNode a : f.path("shape").path("outputArrays")) {
            slots.add(a.path("param").asText());
            blocks.add(sanitize(a.path("param").asText()));
            if (a.path("lengthFrom").path("kind").asText().equals("param")) {
                slots.add(a.path("lengthFrom").path("name").asText());
            }
        }
        rowSlots = slots;
        Call c;
        try {
            c = call(f, List.of(), receiver, isByValue(cls) ? "value" : "getInner()", generated, where,
                    MissingNode.getInstance());
        } finally {
            rowSlots = Set.of();
        }
        if (c == null) {
            return null;
        }
        List<String[]> fields = new ArrayList<>();
        StringBuilder read = new StringBuilder();
        List<String> vars = new ArrayList<>();
        int k = 0;
        for (JsonNode col : sig.path("columns")) {
            List<String> types = new ArrayList<>();
            for (JsonNode s : sigs) {
                JsonNode other = s.path("columns").path(k);
                if (!other.path("name").asText().equals(col.path("name").asText())
                        || !other.path("from").asText().equals(col.path("from").asText())) {
                    deferred.add(where + " — the columns of " + rec + " differ between its signatures");
                    return null;
                }
                types.add(other.path("type").asText());
            }
            String var = "_c" + k++;
            String[] rc = rowColumn(f, col, types, var, retSet, generated);
            if (rc == null) {
                deferred.add(where + " — column " + col.path("name").asText() + " of " + rec);
                return null;
            }
            fields.add(new String[] {rc[0], fieldName(col.path("name").asText())});
            read.append(rc[1]);
            vars.add(var);
        }
        List<String[]> known = rowRecords.get(rec);
        if (known != null && !sameFields(known, fields)) {
            deferred.add(where + " — its record " + rec + " has other fields elsewhere");
            return null;
        }
        rowRecords.put(rec, fields);
        rowOf.put(rec, sig.path("ret").asText().equals("record") ? sqlName(f, sig) : sig.path("ret").asText());

        JsonNode ar = f.path("shape").path("arrayReturn");
        StringBuilder free = new StringBuilder();
        StringBuilder take = new StringBuilder();
        for (String b : blocks) {
            take.append("        Pointer _a").append(b).append(" = _").append(b).append(".getPointer(0);\n");
            free.append("        if (_a").append(b).append(" != null) {\n")
                .append("            functions.GeneratedFunctions.release(_a").append(b).append(");\n        }\n");
        }
        // MEOS allocates the arrays; each element is a value of its own or copied out of them
        String freeR = ar.isMissingNode() ? "" : "        functions.GeneratedFunctions.release(_r);\n";
        String make = "new " + rec + "(" + String.join(", ", vars) + ")";
        String invoke = "GeneratedFunctions." + f.path("name").asText() + "(" + String.join(", ", c.call()) + ")";
        String body = "        Pointer _r = " + invoke + ";\n" + take
                + "        if (_r == null) {\n" + free.toString().replaceAll("(?m)^", "    ")
                + "            return null;\n        }\n";
        String type;
        if (retSet) {
            type = "java.util.List<" + rec + ">";
            body += "        int _n = _count.getInt(0);\n"
                    + "        " + type + " _out = new java.util.ArrayList<>(_n);\n"
                    + "        for (int _i = 0; _i < _n; _i++) {\n"
                    + read.toString().replaceAll("(?m)^", "    ")
                    + "            _out.add(" + make + ");\n        }\n"
                    + free + freeR + "        return _out;\n";
        } else {
            type = rec;
            body += read + "        " + rec + " _out = " + make + ";\n" + free + freeR + "        return _out;\n";
        }
        return new Method(name, f.path("name").asText(), type, receiver < 0, c.args(), c.body(body));
    }

    /**
     * The member answering the record the object model states for a function of several values
     * ({@code record}, its fields typed in {@code objectModel.records}), as #rowMember answers the
     * record of a row: each field the value the call writes through the out-parameter it names, or
     * the value the function returns. A {@code bool} the function returns beside its fields says
     * whether there is a record: a nearest-neighbour cursor at its end answers {@code null}. A field
     * the catalog states as an array ({@code shape.arrayReturn}, {@code shape.outputArrays}) is the
     * list #arrayField reads, as each sibling reads every array beside the one a function answers.
     */
    private Method recordMember(String cls, JsonNode entry, JsonNode f, int receiver, Set<String> generated,
                                String where) {
        String rec = entry.path("record").path("name").asText();
        JsonNode record = root.path("objectModel").path("records").path(rec);
        JsonNode reads = entry.path("record").path("fields");
        Set<String> slots = new HashSet<>();
        for (JsonNode fd : reads) {
            if (fd.has("param")) {
                slots.add(fd.path("param").asText());
            }
        }
        rowSlots = slots;
        Call c;
        try {
            c = call(f, List.of(), receiver, isByValue(cls) ? "value" : "getInner()", generated, where,
                    MissingNode.getInstance());
        } finally {
            rowSlots = Set.of();
        }
        if (c == null) {
            return null;
        }
        Set<String> arrays = new HashSet<>();
        for (JsonNode a : f.path("shape").path("outputArrays")) {
            arrays.add(a.path("param").asText());
        }
        boolean counted = arrayCount(f) != null;
        if (!arrays.isEmpty() && !counted) {
            deferred.add(where + " — arrays of no count beside the value of " + f.path("name").asText());
            return null;
        }
        String invoke = "GeneratedFunctions." + f.path("name").asText() + "(" + String.join(", ", c.call()) + ")";
        String absent = "            return null;\n        }\n";
        String body = cleanType(FunctionsGenerator.slotType(f.path("returnType"))).equals("bool")
                ? "        if (!" + invoke + ") {\n" + absent
                : "        Pointer _r = " + invoke + ";\n        if (_r == null) {\n" + absent;
        if (counted) {
            body += "        int _n = _count.getInt(0);\n";
        }
        List<String[]> fields = new ArrayList<>();
        List<String> vars = new ArrayList<>();
        for (int k = 0; k < reads.size(); k++) {
            JsonNode fd = reads.get(k);
            String var = "_c" + k;
            String type = record.path("fields").path(k).path("canonical").asText();
            String[] rc;
            if (fd.has("param") ? arrays.contains(fd.path("param").asText()) : counted) {
                rc = arrayField(type, fd.path("param").asText(null), var, generated);
            } else if (fd.has("param")) {
                rc = rowElement(type, "_" + sanitize(fd.path("param").asText()), "0", var, List.of(), generated);
            } else {
                String held = heldClass(type, generated);
                rc = held == null ? null
                        : new String[] {held, "        " + held + " " + var + " = " + wrap(held, "_r") + ";\n"};
            }
            if (rc == null) {
                deferred.add(where + " — field " + fd.path("name").asText() + " of " + rec);
                return null;
            }
            fields.add(new String[] {rc[0], fieldName(fd.path("name").asText())});
            body += rc[1];
            vars.add(var);
        }
        rowRecords.put(rec, fields);
        return new Method(entry.path("ooName").asText(), f.path("name").asText(), rec, receiver < 0, c.args(),
                c.body(body + "        return new " + rec + "(" + String.join(", ", vars) + ");\n"));
    }

    /**
     * The list a field of a record holds and the statements reading it as {@code var}: the {@code _n}
     * elements of the array of C type {@code type} the call writes through {@code param}, or
     * answers where {@code param} is {@code null}, each read as #rowElement reads one and the array
     * released. An array MEOS leaves NULL (the z coordinates of a point without Z) is an empty list.
     */
    private String[] arrayField(String type, String param, String var, Set<String> generated) {
        String array = param == null ? "_r" : "_a" + sanitize(param);
        String c = cleanType(type);
        String[] e = c.endsWith("*")
                ? rowElement(c.substring(0, c.length() - 1).trim(), array, "_i", var + "e", List.of(), generated)
                : null;
        if (e == null) {
            return null;
        }
        String list = "java.util.List<" + boxed(e[0]) + ">";
        return new String[] {list,
                (param == null ? ""
                        : "        Pointer " + array + " = _" + sanitize(param) + ".getPointer(0);\n")
                + "        " + list + " " + var + " = new java.util.ArrayList<>(_n);\n"
                + "        if (" + array + " != null) {\n"
                + "            for (int _i = 0; _i < _n; _i++) {\n"
                + e[1].replaceAll("(?m)^", "        ")
                + "                " + var + ".add(" + var + "e);\n            }\n"
                + "            functions.GeneratedFunctions.release(" + array + ");\n        }\n"};
    }

    /** Whether two records have the same fields, of the same types, in the same order. */
    private static boolean sameFields(List<String[]> a, List<String[]> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!Arrays.equals(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * The struct a pointer {@code c} is to, when a record of its fields carries its value: the catalog
     * states its layout, no class holds it, and each of its fields is a scalar or a text; else
     * {@code null}. It is what MEOS.NET's {@code tools/objectgen.py} (value_struct) answers.
     */
    private String valueStruct(String c, Set<String> generated) {
        String t = pointee(cleanType(c));
        if (t == null || heldClass(t + " *", generated) != null || marshalArg(t + " *", "_e", "") != null) {
            return null;
        }
        for (JsonNode s : root.path("structs")) {
            if (s.path("name").asText().equals(t)) {
                boolean carried = !s.path("fields").isEmpty() && s.path("sizeBytes").asInt() > 0;
                for (JsonNode fd : s.path("fields")) {
                    carried &= structField(fd) != null;
                }
                return carried ? t : null;
            }
        }
        return null;
    }

    /**
     * The Java type of a field of a struct, the expression reading it from the pointer {@code _p} and
     * the statement writing it at {@code _at} of the block {@code _b}, or {@code null}.
     */
    private static String[] structField(JsonNode fd) {
        String n = fieldName(fd.path("name").asText());
        int at = fd.path("offset_bits").asInt() / 8;
        String to = "(_at + " + at + ", ";
        return switch (cleanType(fd.path("canonical").asText())) {
            case "bool" -> new String[] {"boolean", "_p.getByte(" + at + ") != 0",
                    "_b.putByte" + to + "(byte) (_e." + n + "() ? 1 : 0));"};
            // An unsigned 16-bit integer is the int that holds each of its values
            case "uint16_t" -> new String[] {"int", "_p.getShort(" + at + ") & 0xFFFF",
                    "_b.putShort" + to + "(short) _e." + n + "());"};
            case "int", "int32_t", "uint32_t" -> new String[] {"int", "_p.getInt(" + at + ")",
                    "_b.putInt" + to + "_e." + n + "());"};
            case "int64_t", "uint64_t" -> new String[] {"long", "_p.getLong(" + at + ")",
                    "_b.putLong" + to + "_e." + n + "());"};
            case "double" -> new String[] {"double", "_p.getDouble(" + at + ")",
                    "_b.putDouble" + to + "_e." + n + "());"};
            case "char *" -> new String[] {"String", "text(_p.getPointer(" + at + "))",
                    "_b.putPointer" + to + "text(_e." + n + "(), _texts));"};
            default -> null;
        };
    }

    /**
     * The source of the record of a struct: one field a field of the struct, read from and written to
     * its bytes at the offsets the catalog states. A text the catalog does not mark nullable is
     * required, since MEOS reads it.
     */
    private String structSource(String name) {
        JsonNode s = structOf(root, name);
        List<String> parts = new ArrayList<>();
        List<String> reads = new ArrayList<>();
        StringBuilder writes = new StringBuilder();
        StringBuilder required = new StringBuilder();
        boolean texts = false;
        for (JsonNode fd : s.path("fields")) {
            String[] sf = structField(fd);
            String n = fieldName(fd.path("name").asText());
            parts.add(sf[0] + " " + n);
            reads.add(sf[1]);
            writes.append("            ").append(sf[2]).append('\n');
            if (sf[0].equals("String")) {
                texts = true;
                if (!fd.path("nullable").asBoolean(false)) {
                    required.append("        java.util.Objects.requireNonNull(").append(n).append(", \"").append(n)
                            .append("\");\n");
                }
            }
        }
        int size = s.path("sizeBytes").asInt();
        StringBuilder sb = new StringBuilder(header());
        sb.append("/**\n * A value of the MEOS struct {@code ").append(name)
          .append("}: one field a field of the struct, in their order.\n */\npublic record ").append(name).append('(')
          .append(String.join(", ", parts)).append(") {\n");
        if (required.length() > 0) {
            sb.append("\n    public ").append(name).append(" {\n").append(required).append("    }\n");
        }
        sb.append("\n    /** The value at the address given, its bytes copied out. */\n    static ").append(name)
          .append(" read(Pointer _p) {\n        return new ").append(name).append("(")
          .append(String.join(",\n                ", reads)).append(");\n    }\n")
          .append("\n    /** The values one after another; the texts they name are added to {@code _texts}. */\n")
          .append("    static Pointer block(java.util.List<").append(name).append("> _values, ")
          .append("java.util.List<Pointer> _texts) {\n")
          .append("        Pointer _b = jnr.ffi.Memory.allocateDirect(jnr.ffi.Runtime.getSystemRuntime(), ")
          .append("Math.max(1, _values.size()) * ").append(size).append(", true);\n")
          .append("        long _at = 0;\n        for (").append(name).append(" _v : _values) {\n")
          .append("            ").append(name).append(" _e = functions.MeosConvert.element(_v);\n").append(writes)
          .append("            _at += ").append(size).append(";\n        }\n        return _b;\n    }\n");
        if (texts) {
            sb.append("""

                        private static String text(Pointer _t) {
                            return _t == null ? null
                                    : _t.getString(0, Integer.MAX_VALUE, java.nio.charset.StandardCharsets.UTF_8);
                        }

                        private static Pointer text(String _s, java.util.List<Pointer> _texts) {
                            if (_s == null) {
                                return null;
                            }
                            byte[] _u = _s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                            Pointer _t = jnr.ffi.Memory.allocateDirect(jnr.ffi.Runtime.getSystemRuntime(),
                                    _u.length + 1, true);
                            _t.put(0, _u, 0, _u.length);
                            _texts.add(_t);
                            return _t;
                        }
                    """);
        }
        return sb.append("}\n").toString();
    }

    /**
     * The source of the record of a row, one field a column, or of a record of the object model
     * ({@code objectModel.records}), as the catalog states them.
     */
    private String recordSource(String rec) {
        StringBuilder sb = new StringBuilder(header());
        JsonNode stated = root.path("objectModel").path("records").path(rec);
        sb.append("/**\n * ").append(stated.has("doc") ? stated.path("doc").asText()
                        : "A row of {@code " + rowOf.get(rec) + "}: one field a column, in the order of its columns.")
          .append("\n */\npublic record ").append(rec).append('(');
        List<String> parts = new ArrayList<>();
        for (String[] fd : rowRecords.get(rec)) {
            parts.add(fd[0] + " " + fd[1]);
        }
        sb.append(String.join(", ", parts)).append(") {\n}\n");
        return sb.toString();
    }

    /**
     * The output array flagging the elements that are absent from the array f answers
     * ({@code sqlSignatures[].arrayShape.nulls}: the nodata pixels of dumpValues), or {@code null}.
     */
    private static String nullFlags(JsonNode f) {
        for (JsonNode sig : f.path("sqlSignatures")) {
            if (sig.path("arrayShape").has("nulls")) {
                return sig.path("arrayShape").path("nulls").asText();
            }
        }
        return null;
    }

    /**
     * The answer of a function answering an array: a list of its elements, or {@code null}. An
     * element #nullFlags flags is {@code null}, as the arrays #gridPrelude writes take one. Its length
     * is the one MEOS writes, or that of the array f takes, one element for each of its values.
     */
    private String[] arrayAnswer(JsonNode f, String invoke, Set<String> generated) {
        String elem = f.path("shape").path("arrayReturn").path("element").path("canonical").asText();
        String[] el = arrayElement(elem, generated);
        if (el == null) {
            return null;
        }
        String type = "java.util.List<" + el[0] + ">";
        String nulls = nullFlags(f);
        String flags = nulls == null ? null : "_a" + sanitize(nulls);
        String counted = countedList(f);
        String length = counted == null ? "_count.getInt(0)" : sanitize(counted) + ".size()";
        return new String[] {type,
                "        Pointer _r = " + invoke + ";\n"
                + "        if (_r == null) {\n            return null;\n        }\n"
                + "        int _n = " + length + ";\n"
                + (flags == null ? ""
                        : "        Pointer " + flags + " = _" + sanitize(nulls) + ".getPointer(0);\n")
                + "        " + type + " _out = new java.util.ArrayList<>(_n);\n"
                + "        for (int _i = 0; _i < _n; _i++) {\n"
                + "            _out.add(" + (flags == null ? ""
                        : flags + " != null && " + flags + ".getByte(_i) != 0 ? null : ") + el[1] + ");\n"
                + "        }\n"
                // MEOS allocates the array; each element is a value of its own or copied above
                + "        functions.GeneratedFunctions.release(_r);\n"
                + "        return _out;\n"};
    }

    /**
     * The Java type and the statements answering what the wrapper call {@code invoke} of f returns, as
     * {@code classgen.py}'s {@code answer}: a pointer of a generated class in that class, a temporal
     * value through the hand {@code Factory}, an {@code STBox} in the hand box, the value of a single
     * out-parameter boxed ({@code null} when the function finds none); {@code null} when none fits.
     * With {@code boxed}, a primitive answer is boxed so an absent value can be stated.
     */
    private String[] answer(JsonNode f, String invoke, Set<String> generated, boolean boxed) {
        if (arrayCount(f) != null) {
            return arrayAnswer(f, invoke, generated);
        }
        String retC = cleanType(FunctionsGenerator.slotType(f.path("returnType")));
        String result = resultOut(f);
        if (result != null) {
            String outT = "";
            for (JsonNode p : f.path("params")) {
                if (p.path("name").asText().equals(result)) {
                    outT = cleanType(FunctionsGenerator.slotType(p));
                }
            }
            String[] r = switch (outT) {
                case "int *", "int32_t *", "DateADT *" -> new String[] {"Integer", "_r.getInt(0)"};
                case "double *" -> new String[] {"Double", "_r.getDouble(0)"};
                case "int64_t *", "uint64_t *" -> new String[] {"Long", "_r.getLong(0)"};
                case "bool *" -> new String[] {"Boolean", "_r.getByte(0) != 0"};
                case "TimestampTz *" -> new String[] {"java.time.OffsetDateTime",
                        "functions.MeosConvert.toOffsetDateTime(_r.getLong(0))"};
                default -> {
                    String inner = outT.endsWith("**") ? heldClass(outT.substring(0, outT.length() - 1), generated)
                            : null;
                    // GeneratedFunctions answers the address the out-parameter holds
                    // (FunctionsGenerator, the pointer result of a bool result pattern).
                    yield inner == null ? null : new String[] {inner, wrap(inner, "_r")};
                }
            };
            return r == null ? null : new String[] {r[0],
                    "        Pointer _r = " + invoke + ";\n        return _r == null ? null : " + r[1] + ";\n"};
        }
        String vc = valueClassOf(f.path("returnType"));
        if (vc != null) {
            return new String[] {vc, "        return new " + vc + "(" + invoke + ");\n"};
        }
        String held = heldClass(retC, generated);
        String t = pointee(retC);
        if (held != null) {
            // A result MEOS keeps (the catalog's ownership is borrowed) is no value of this layer,
            // whose values their owner releases: the member stays in the flat layer.
            if (f.path("ownership").asText().equals("borrowed")) {
                return null;
            }
            return new String[] {held, "        Pointer _r = " + invoke + ";\n        return _r == null ? null : "
                    + wrap(held, "_r") + ";\n"};
        }
        if (retC.equals("void")) {
            return new String[] {"void", "        " + invoke + ";\n"};
        }
        if (retC.equals("Interval *")) {
            return new String[] {"java.time.Duration",
                    "        return functions.MeosConvert.toDuration(" + invoke + ");\n"};
        }
        if (retC.equals("DateADT")) {
            return new String[] {boxed ? "Integer" : "int", "        return " + invoke + ";\n"};
        }
        String rec = valueStruct(retC, generated);
        if (rec != null) {
            valueStructs.add(rec);
            return new String[] {rec, "        Pointer _r = " + invoke + ";\n"
                    + "        if (_r == null) {\n            return null;\n        }\n"
                    + "        " + rec + " _out = " + rec + ".read(_r);\n"
                    + (f.path("ownership").asText().equals("caller")
                            ? "        functions.GeneratedFunctions.release(_r);\n" : "")
                    + "        return _out;\n"};
        }
        if (enumText.containsKey(retC)) {
            return new String[] {"String", "        return GeneratedFunctions."
                    + enumText.get(retC).path("name").asText() + "(" + invoke + ");\n"};
        }
        String java = retC.equals("uint8_t *") && !outParams(f).isEmpty() ? "byte[]"
                : retC.equals("size_t") ? "long"
                : enumNames.contains(retC) ? "int"
                : scalarReturn(retC);
        if (java == null) {
            return null;
        }
        String box = boxed ? switch (java) {
            case "boolean" -> "Boolean";
            case "short" -> "Short";
            case "int" -> "Integer";
            case "long" -> "Long";
            case "double" -> "Double";
            case "float" -> "Float";
            default -> java;
        } : java;
        String value = retC.equals("TimestampTz")
                ? "functions.MeosConvert.toOffsetDateTime(" + invoke + ")" : invoke;
        return new String[] {box, "        return " + value + ";\n"};
    }

    /**
     * One method or operator of the object model, as {@code classgen.py}'s {@code member}: the
     * receiver is the parameter of the class's own type, the second one for an operator the model
     * reflects onto its right operand ({@code receiver: right}); a member with none is static.
     */
    private Method member(String cls, JsonNode entry, Set<String> generated, boolean exact) {
        String fn = entry.path("function").asText();
        String name = entry.path("ooName").asText();
        String where = cls + "." + name;
        JsonNode f = functions.get(fn);
        if (f == null || !f.path("api").asText().equals("public")) {
            deferred.add(where + " — " + fn + " is no public function");
            return null;
        }
        if (!sanitize(name).equals(name)) {
            deferred.add(where + " — a Java keyword");
            return null;
        }
        JsonNode params = f.path("params");
        int at = entry.path("receiver").asText("").equals("right") ? 1 : 0;
        JsonNode r = params.path(at);
        boolean own = !r.isMissingNode() && (isByValue(cls) ? cls.equals(valueClassOf(r))
                : isSelfOrAncestor(heldClass(FunctionsGenerator.slotType(r), generated), cls));
        if (hasRows(f)) {
            return rowMember(cls, entry, f, own ? at : -1, generated, where);
        }
        if (entry.has("record")) {
            return recordMember(cls, entry, f, own ? at : -1, generated, where);
        }
        JsonNode sigs = exact ? applicableSignatures(f, own ? at : -1, cls, generated) : MissingNode.getInstance();
        Call c = call(f, List.of(), own ? at : -1, isByValue(cls) ? "value" : "getInner()", generated, where, sigs);
        if (c == null) {
            return null;
        }
        String[] ans = answer(f, "GeneratedFunctions." + fn + "(" + String.join(", ", c.call()) + ")",
                generated, false);
        if (ans == null) {
            deferred.add(where + " — answer of " + fn);
            return null;
        }
        return new Method(name, fn, ans[0], !own, c.args(), c.body(ans[1]));
    }

    /**
     * Every aggregate of the catalog over the values of the class, as {@code classgen.py}'s
     * {@code aggregates}: a static method named as the catalog names the aggregate ({@code altSqlName},
     * else {@code sqlName}) that threads the transition over the values from a {@code NULL} state into
     * the final function, which frees the state; {@code null} for no values. An aggregate the catalog
     * states without a final function ({@code extent}) answers its state, as PostgreSQL answers an
     * aggregate with no FINALFUNC and as {@code classgen.py}'s {@code aggregates} does: the value the
     * transition returns.
     */
    private List<Method> aggregates(String cls, Set<String> generated) {
        List<Method> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JsonNode agg : root.path("aggregates")) {
            JsonNode f = functions.get(agg.path("transition").path("meos").asText(""));
            String finName = agg.path("final").path("meos").asText("");
            JsonNode fin = functions.get(finName);
            if (f == null || (!finName.isEmpty() && fin == null) || f.path("params").size() < 2) {
                continue;
            }
            if (!cls.equals(aggregateClass(agg, f.path("params").get(1), generated))) {
                continue;
            }
            String name = agg.path("altSqlName").asText(agg.path("sqlName").asText());
            if (!seen.add(name)) {
                continue;
            }
            String where = cls + "." + name;
            String v = isByValue(cls) ? "_v.value()" : "_v.getInner()";
            Call c = call(f, List.of("_state", v), -1, null, generated, where, MissingNode.getInstance());
            String[] ans = c == null ? null
                    : fin == null ? answer(f, "_state", generated, true)
                    : answer(fin, "GeneratedFunctions." + fin.path("name").asText() + "(_state)", generated, true);
            if (c == null || ans == null) {
                deferred.add(where + " — aggregate " + f.path("name").asText());
                continue;
            }
            List<Arg> args = new ArrayList<>();
            args.add(new Arg("java.util.List<" + cls + ">", "values", "values"));
            args.addAll(c.args());
            String body = c.body("        Pointer _state = null;\n"
                    + "        for (" + cls + " _v : values) {\n"
                    + "            _state = GeneratedFunctions." + f.path("name").asText() + "("
                    + String.join(", ", c.call()) + ");\n"
                    + "        }\n"
                    + "        if (_state == null) {\n            return null;\n        }\n"
                    + ans[1]);
            out.add(new Method(name, f.path("name").asText(), ans[0], true, args, body));
        }
        return out;
    }

    /**
     * The class of an aggregate, as {@code classgen.py}'s {@code aggregate_class}: the leaf whose
     * prefix is the SQL type of its values, else the class of the C type its transition takes them as.
     */
    private String aggregateClass(JsonNode agg, JsonNode valueSlot, Set<String> generated) {
        String sql = agg.path("args").path(0).asText(null);
        Iterator<Map.Entry<String, JsonNode>> it = root.path("objectModel").path("lattice").fields();
        while (it.hasNext()) {
            Map.Entry<String, JsonNode> e = it.next();
            if (e.getValue().path("kind").asText().equals("leaf")) {
                for (JsonNode p : e.getValue().path("prefixes")) {
                    if (p.asText().equals(sql)) {
                        return e.getKey();
                    }
                }
            }
        }
        String vc = valueClassOf(valueSlot);
        return vc != null ? vc : heldClass(FunctionsGenerator.slotType(valueSlot), generated);
    }

    private static String header() {
        return """
            /* AUTO-GENERATED by codegen/src/main/java/ObjectClassGenerator.java from the MEOS object
             * model of meos-idl.json: do not edit by hand. */
            package %s;

            import functions.GeneratedFunctions;
            import jnr.ffi.Pointer;

            """.formatted(PACKAGE);
    }

    private static String base() {
        return header() + """
            /**
             * A handle on a value MEOS owns: the pointer every generated method forwards to the C API.
             */
            public abstract class MeosObject {

                private final Pointer inner;

                protected MeosObject(Pointer inner) {
                    this.inner = inner;
                }

                /** The pointer to the MEOS value. */
                public Pointer getInner() {
                    return inner;
                }
            }
            """;
    }

    private String classSource(String cls, String superClass, List<Method> methods, String toString) {
        StringBuilder sb = new StringBuilder(header());
        String d = doc.getOrDefault(cls, "The " + cls + " class of the MEOS object model.");
        sb.append("/**\n * ").append(d.replace("*/", "* /")).append("\n");
        if (isByValue(cls)) {
            // A value MEOS passes by value is held as that value, with no pointer to wrap: a record
            // over the type its wrappers take, whose methods hand the value over at each call.
            sb.append(" *\n * <p>MEOS passes it by value, as its C type {@code ").append(ctype.get(cls))
              .append("}: the record holds that value.\n */\n");
            sb.append("public record ").append(cls).append('(').append(valueJava.get(cls))
              .append(" value) {\n");
        } else {
            sb.append(" */\n");
            sb.append("public class ").append(cls).append(" extends ").append(superClass).append(" {\n\n");
            sb.append("    public ").append(cls).append("(Pointer inner) {\n        super(inner);\n    }\n");
        }
        for (Method m : methods) {
            if (m.body() != null) {
                // A member of the object model carries the body #member or #aggregate wrote for it.
                String params = String.join(", ", m.args().stream().map(a -> a.javaType() + " " + a.name()).toList());
                sb.append("\n    /** {@code ").append(m.name()).append("}, through MEOS {@code ").append(m.fn())
                  .append("}. */\n    public ").append(m.isStatic() ? "static " : "").append(m.javaReturn())
                  .append(' ').append(m.name()).append('(').append(params).append(") {\n")
                  .append(m.body()).append("    }\n");
                continue;
            }
            String params = String.join(", ", m.args().stream().map(a -> a.javaType() + " " + a.name()).toList());
            List<String> call = new ArrayList<>();
            if (!m.isStatic()) {
                call.add(isByValue(cls) ? "value" : "getInner()");
            }
            m.args().forEach(a -> call.add(a.callExpr()));
            String invoke = "GeneratedFunctions." + m.fn() + "(" + String.join(", ", call) + ")";
            sb.append("\n    /** {@code ").append(m.name()).append("}, through MEOS {@code ").append(m.fn())
              .append("}. */\n");
            if (isByValue(m.javaReturn())) {
                // A by-value result is the value itself, which no absent result stands for.
                sb.append("    public ").append(m.isStatic() ? "static " : "").append(m.javaReturn()).append(' ')
                  .append(m.name()).append('(').append(params).append(") {\n        return new ")
                  .append(m.javaReturn()).append('(').append(invoke).append(");\n    }\n");
            } else if (m.isStatic()) {
                sb.append("    public static ").append(cls).append(' ').append(m.name()).append('(').append(params)
                  .append(") {\n        Pointer _r = ").append(invoke).append(";\n")
                  .append("        return _r == null ? null : ").append(readerAnswer(cls)).append(";\n    }\n");
            } else {
                sb.append("    public ").append(m.javaReturn()).append(' ').append(m.name()).append('(')
                  .append(params).append(") {\n        return ").append(invoke).append(";\n    }\n");
            }
        }
        if (toString != null) {
            sb.append("\n    /** The text MEOS writes this value as. */\n")
              .append("    @Override\n    public String toString() {\n        return ").append(toString)
              .append(";\n    }\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    /** The generated ancestors of the class, nearest first. */
    private List<String> generatedAncestors(String cls, Set<String> generated) {
        List<String> out = new ArrayList<>();
        String p = parent.get(cls);
        while (p != null && generated.contains(p) && !out.contains(p)) {
            out.add(p);
            p = parent.get(p);
        }
        return out;
    }

    /** The name and the Java parameter types of a method, which no two methods of a class share. */
    private static String signature(Method m) {
        return m.name() + m.args().stream().map(Arg::javaType).toList();
    }

    void run(Path outDir) throws IOException {
        Set<String> generated = new TreeSet<>();
        root.path("objectModel").path("classes").fieldNames().forEachRemaining(generated::add);
        Files.createDirectories(outDir);
        try (Stream<Path> s = Files.list(outDir)) {
            for (Path p : s.filter(p -> p.toString().endsWith(".java")).toList()) {
                Files.delete(p);
            }
        }
        for (Map.Entry<String, String> d : DISCRIMINATOR.entrySet()) {
            if (generated.contains(d.getKey()) && hasField(d.getKey(), d.getValue())) {
                discriminated.add(d.getKey());
            }
        }
        if (generated.contains(GEO) && hasField(GEO_STRUCT, GEO_FIELD)) {
            discriminated.add(GEO);
        }
        Files.writeString(outDir.resolve("MeosObject.java"), base());
        Files.writeString(outDir.resolve("MeosFactory.java"), factory(generated));
        Set<String> members = memberClasses();
        members.retainAll(generated);

        // Ancestors first, so a class sees the names its ancestors already carry.
        Map<String, Set<String>> names = new HashMap<>();
        Map<String, String> writerOf = new HashMap<>();
        Map<String, List<Method>> methodsOf = new HashMap<>();
        List<String> order = new ArrayList<>(generated);
        order.sort(Comparator.comparingInt(c -> generatedAncestors(c, generated).size()));
        int methodCount = 0;
        for (String cls : order) {
            List<String> anc = generatedAncestors(cls, generated);
            String superClass = anc.isEmpty() ? "MeosObject" : anc.get(0);
            Set<String> taken = new HashSet<>(anc.isEmpty() ? Set.of() : names.get(anc.get(0)));
            List<Method> methods = portableMethods(cls, taken);
            if (members.contains(cls)) {
                // The methods, operators and aggregates of the object model, one per Java signature.
                Set<String> signatures = new HashSet<>();
                for (Method m : methods) {
                    signatures.add(signature(m));
                }
                List<Method> more = new ArrayList<>();
                List<JsonNode> entries = new ArrayList<>();
                // The functions of the readers and writers #portableEntry names: the classes below
                // still declare their own under that name, which a name of #taken would stop
                Set<String> formats = new HashSet<>();
                JsonNode spec = root.path("objectModel").path("classes").path(cls);
                for (String kind : new String[] {"methods", "operators"}) {
                    for (JsonNode entry : spec.path(kind)) {
                        JsonNode named = entry.path("ooExclude").asBoolean(false) ? null : portableEntry(entry);
                        if (named == null) {
                            continue;
                        }
                        if (roleNamed(entry)) {
                            formats.add(entry.path("function").asText());
                        }
                        Method m = member(cls, named, generated, false);
                        if (m != null) {
                            more.add(m);
                            entries.add(named);
                        }
                    }
                }
                // The members answering rows a class above hands down, whose records it cannot name
                for (JsonNode entry : inheritedRows.getOrDefault(cls, List.of())) {
                    Method m = member(cls, entry, generated, false);
                    if (m != null) {
                        more.add(m);
                        entries.add(entry);
                    }
                }
                // Members the class of their C types gives one Java signature take the classes their
                // SQL signatures state, so the compiler tells the MEOS functions apart.
                Map<String, Integer> shared = new HashMap<>();
                for (Method m : more) {
                    shared.merge(signature(m), signatures.contains(signature(m)) ? 2 : 1, Integer::sum);
                }
                for (int k = 0; k < more.size(); k++) {
                    if (shared.get(signature(more.get(k))) > 1) {
                        Method exact = member(cls, entries.get(k), generated, true);
                        if (exact != null) {
                            more.set(k, exact);
                        }
                    }
                }
                more.addAll(aggregates(cls, generated));
                for (Method m : more) {
                    if (signatures.add(signature(m))) {
                        methods.add(m);
                        if (!formats.contains(m.fn())) {
                            taken.add(m.name());
                        }
                    } else if (methods.stream().noneMatch(o -> o.fn().equals(m.fn()))) {
                        deferred.add(cls + "." + m.name() + " — " + m.fn() + " has the Java signature of another member");
                    }
                }
            }
            names.put(cls, taken);
            methodsOf.put(cls, methods);
            methodCount += methods.size();

            String inherited = anc.isEmpty() ? null : writerOf.get(anc.get(0));
            String writer = textWriter(cls);
            if (writer == null) {
                writer = inherited;
            }
            writerOf.put(cls, writer);
            String toString = null;
            String w = writer;
            List<Method> visible = new ArrayList<>(methods);
            for (String a : anc) {
                visible.addAll(methodsOf.getOrDefault(a, List.of()));
            }
            Optional<Method> asText = visible.stream()
                    .filter(m -> !m.isStatic() && m.fn().equals(w)).findFirst();
            if (asText.isPresent() && !Objects.equals(writer, inherited)) {
                Method m = asText.get();
                // A nearer class may answer that name through another function (SpatialSet.asText is
                // spatialset_as_text, the text of an h3indexset set_out), which the call would run
                boolean own = visible.stream().filter(o -> signature(o).equals(signature(m)))
                        .findFirst().get().fn().equals(w);
                if (m.args().isEmpty()) {
                    toString = own ? m.name() + "()" : "GeneratedFunctions." + w + "(getInner())";
                } else if (m.args().size() == 1 && m.args().get(0).javaType().equals("int")
                        && defaultDigits(cls) != null) {
                    toString = own ? m.name() + "(" + defaultDigits(cls) + ")"
                            : "GeneratedFunctions." + w + "(getInner(), " + defaultDigits(cls) + ")";
                }
            } else if (w != null && encoding(cls).isMissingNode() && !Objects.equals(w, inherited)) {
                // The writer serves no portable format, so no member carries it (#portableEntry)
                toString = "GeneratedFunctions." + w + "(getInner())";
            }
            Files.writeString(outDir.resolve(cls + ".java"), classSource(cls, superClass, methods, toString));
        }
        for (String rec : rowRecords.keySet()) {
            Files.writeString(outDir.resolve(rec + ".java"), recordSource(rec));
        }
        for (String rec : valueStructs) {
            if (generated.contains(rec) || rowRecords.containsKey(rec)) {
                throw new IllegalStateException("the struct " + rec + " has the name of a class or of a row");
            }
            Files.writeString(outDir.resolve(rec + ".java"), structSource(rec));
        }
        System.out.println("ObjectClassGenerator: " + generated.size() + " classes, "
                + (rowRecords.size() + valueStructs.size())
                + " records, " + methodCount + " methods, " + deferred.size() + " deferred");
        for (String d : deferred) {
            System.out.println("  deferred: " + d);
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("usage: ObjectClassGenerator <meos-idl.json> <output dir>");
            System.exit(2);
        }
        JsonNode root = new ObjectMapper().readTree(new File(args[0]));
        new ObjectClassGenerator(root).run(Paths.get(args[1]));
    }

    // The marshalling of the arguments and the results the members share.

    /**
     * One argument of an emitted method: the Java type the caller passes, its name, and the
     * expression forwarded to the wrapper (the name itself for a pass-through, or a conversion).
     */
    record Arg(String javaType, String name, String callExpr) {}

    /**
     * Size in bytes of a catalog struct laid out by the C rules on the 64-bit targets the binding ships
     * for: each field sits at a multiple of its own alignment, and the whole is padded to a multiple of
     * its widest field. This is the stride of an array of that struct.
     */
    static int structSize(JsonNode root, String name) {
        int offset = 0;
        int widest = 1;
        for (JsonNode f : structOf(root, name).path("fields")) {
            int[] sa = sizeAlign(root, FunctionsGenerator.slotType(f).trim());
            widest = Math.max(widest, sa[1]);
            offset = (offset + sa[1] - 1) / sa[1] * sa[1] + sa[0];
        }
        return (offset + widest - 1) / widest * widest;
    }

    /** The alignment in bytes of a catalog struct: the widest alignment among its fields. */
    private static int structAlign(JsonNode root, String name) {
        int widest = 1;
        for (JsonNode f : structOf(root, name).path("fields")) {
            widest = Math.max(widest, sizeAlign(root, FunctionsGenerator.slotType(f).trim())[1]);
        }
        return widest;
    }

    /**
     * The {@code {size, alignment}} in bytes of a struct field's C type: a scalar, a fixed-size array, or
     * a nested catalog struct (a TBox nests two Spans), resolved recursively.
     */
    private static int[] sizeAlign(JsonNode root, String cType) {
        cType = cType.replace("const ", "").trim();
        int bracket = cType.indexOf('[');
        if (bracket >= 0) { // a fixed-size array field, e.g. char[4]
            int[] base = sizeAlign(root, cType.substring(0, bracket).trim());
            int count = Integer.parseInt(cType.substring(bracket + 1, cType.indexOf(']')).trim());
            return new int[]{base[0] * count, base[1]};
        }
        if (isStruct(root, cType)) {
            return new int[]{structSize(root, cType), structAlign(root, cType)};
        }
        int size = scalarBytes(resolveTypedef(root, cType));
        return new int[]{size, size};
    }

    /**
     * The type a name MEOS keeps from PostgreSQL (TimestampTz, DateADT, Datum, Oid, ...) stands for,
     * through the catalog's {@code typedefs}, after the {@code const} qualifier is dropped; any other
     * type as it is.
     */
    private static String resolveTypedef(JsonNode root, String cType) {
        String type = cType.replace("const ", "").trim();
        for (JsonNode t : root.path("typedefs")) {
            if (t.path("name").asText().equals(type)) {
                return resolveTypedef(root, t.path("canonical").asText());
            }
        }
        return type;
    }

    /** Whether the catalog defines a struct of this name. */
    private static boolean isStruct(JsonNode root, String name) {
        for (JsonNode s : root.path("structs")) {
            if (s.path("name").asText().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static JsonNode structOf(JsonNode root, String name) {
        for (JsonNode s : root.path("structs")) {
            if (s.path("name").asText().equals(name)) {
                return s;
            }
        }
        throw new IllegalStateException("struct " + name + " not found in the catalog");
    }

    /** Size in bytes of a scalar C type; an unhandled type is an error. */
    private static int scalarBytes(String cType) {
        cType = cType.replace("const ", "").trim();
        if (cType.endsWith("*")) {
            return 8;
        }
        return switch (cType) {
            case "bool", "char", "int8_t", "uint8_t" -> 1;
            case "short", "int16_t", "uint16_t" -> 2;
            case "int", "int32_t", "uint32_t", "unsigned int", "float" -> 4;
            case "long", "int64_t", "uint64_t", "double", "size_t", "uintptr_t" -> 8;
            default -> throw new IllegalStateException("unhandled struct field type: " + cType);
        };
    }

    /**
     * The Java type a method answers for a scalar, a string or a timestamp, or {@code null} if the
     * return is not one this slice returns directly. A {@code TimestampTz} is answered as the
     * {@code OffsetDateTime} MeosConvert casts it to.
     */
    static String scalarReturn(String retC) {
        return switch (retC) {
            case "bool"                              -> "boolean";
            case "short", "int16_t"                  -> "short";
            case "int", "int32_t", "uint32_t"        -> "int";
            case "long", "int64_t", "uint64_t"       -> "long";
            case "double"                            -> "double";
            case "float"                             -> "float";
            case "char *"                            -> "String";
            case "TimestampTz"                       -> "java.time.OffsetDateTime";
            default                                  -> null;
        };
    }

    /**
     * How to marshal one argument that is no object of the type layer, or {@code null}: a scalar
     * passes straight through, a raw byte buffer as its pointer, a {@code TimestampTz} as the
     * {@code OffsetDateTime} and an {@code Interval *} as the {@code Duration} MeosConvert casts,
     * a string as itself.
     */
    static Arg marshalArg(String pC, String name, String fnName) {
        String scalar = switch (pC) {
            case "bool"                              -> "boolean";
            case "int8_t", "uint8_t"                 -> "byte";
            case "short", "int16_t"                  -> "short";
            case "int", "int32_t", "uint32_t", "Oid" -> "int";
            case "long", "int64_t", "uint64_t",
                 "size_t", "uintptr_t"               -> "long";
            case "double"                            -> "double";
            case "float"                             -> "float";
            default                                  -> null;
        };
        if (scalar != null) {
            return new Arg(scalar, name, name);
        }
        return switch (pC) {
            // A raw byte buffer (a WKB) is passed as the pointer it already is.
            case "uint8_t *"   -> new Arg("Pointer", name, name);
            case "Interval *"  -> new Arg("java.time.Duration", name,
                    "functions.MeosConvert.toInterval(" + name + ")");
            case "TimestampTz" -> new Arg("java.time.OffsetDateTime", name,
                    "functions.MeosConvert.toTimestampTz(" + name + ")");
            case "char *"      -> new Arg("String", name, name);
            default            -> null;
        };
    }

    /**
     * Whether parameter {@code i} is a byte buffer followed by its {@code size_t} length, which the
     * wrapper takes as one {@code byte[]} (FunctionsGenerator.isByteInput), so the method does too.
     */
    static boolean isByteInput(JsonNode params, int i) {
        return i + 1 < params.size()
                && cleanType(FunctionsGenerator.slotType(params.get(i))).equals("uint8_t *")
                && cleanType(FunctionsGenerator.slotType(params.get(i + 1))).equals("size_t");
    }

    /** Whether the named parameter is a {@code size_t *} out-parameter the wrapper folds internally. */
    static boolean isSizeOut(JsonNode params, String name) {
        for (JsonNode p : params) {
            if (p.path("name").asText().equals(name)) {
                return cleanType(FunctionsGenerator.slotType(p)).contains("size_t");
            }
        }
        return false;
    }

    static String cleanType(String c) {
        return c.replace("const ", "").trim();
    }

    /**
     * The name the catalog's {@code structs} give the struct of a C type: its tag dropped, as
     * {@code struct Cbuffer}, the canonical of an element, is the struct {@code Cbuffer}.
     */
    static String structName(String c) {
        return cleanType(c).replaceFirst("^struct ", "");
    }

    private static final Set<String> JAVA_KEYWORDS = Set.of(
            "abstract","assert","boolean","break","byte","case","catch","char",
            "class","const","continue","default","do","double","else","enum",
            "extends","final","finally","float","for","goto","if","implements",
            "import","instanceof","int","interface","long","native","new",
            "package","private","protected","public","return","short","static",
            "strictfp","super","switch","synchronized","this","throw","throws",
            "transient","try","void","volatile","while"
    );

    static String sanitize(String name) {
        if (name.equals("synchronized")) {
            return "synchronize";
        }
        return JAVA_KEYWORDS.contains(name) ? name + "_param" : name;
    }
}
