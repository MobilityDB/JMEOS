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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * Generates NewFunctions.java from the meos-idl.json file produced by the
 * C IDL extraction script.
 *
 * The output mirrors the structure of old_functions.txt so the two files can be
 * diff-compared:
 *   - an inner MeosLibrary interface with one declaration per MEOS function
 *   - a public static wrapper method per function that delegates to the interface
 *     and calls MeosErrorHandler.checkError()
 */
public class FunctionsGenerator {

    // Enum names extracted from the JSON "enums" section.
    // These are mapped to int in Java (JNR-FFI represents C enums as int).
    private final Set<String> enumNames = new HashSet<>();
    /** The enums of the catalog, in its order, each written as a Java enum by {@link #writeEnumClasses}. */
    private final List<JsonNode> enumDefs = new ArrayList<>();
    /** Struct names the catalog defines, used to spot a by-value struct return. */
    private final Set<String> structNames = new HashSet<>();
    /** Fields of each struct the catalog defines, keyed by struct name. */
    private final Map<String, List<StructField>> structFields = new LinkedHashMap<>();
    /** Structs a generated function returns by value, so a Struct class is emitted for each. */
    private final Set<String> returnedStructs = new LinkedHashSet<>();
    /** Functions left out because their return is a by-value struct; reported at the end. */
    private final List<String> byValueStructReturns = new ArrayList<>();
    /**
     * C types a slot can state that jnr-ffi cannot pass: a {@code long double} has no Java
     * primitive of its width, and passing it as any other type misreads the call.
     */
    private static final Set<String> NO_JAVA_FFI_TYPE = Set.of("long double");
    /** Functions left out because a slot states a type of {@link #NO_JAVA_FFI_TYPE}; reported. */
    private final List<String> unpassableSlots = new ArrayList<>();
    /**
     * The definition of each name MEOS keeps from PostgreSQL in its declarations (TimestampTz,
     * DateADT, Datum, Oid, text, ...), from the catalog's {@code typedefs}: a slot spelling one of
     * these names is mapped by the type it stands for.
     */
    private final Map<String, String> typedefs = new HashMap<>();
    /** The callback types the catalog defines, each passed to MEOS as the address of a function. */
    private final Set<String> callbackNames = new HashSet<>();
    /**
     * The function releasing the result of each wrapper when the collector reclaims it, by
     * wrapper name, from the ownership the catalog states (MEOS-API parser/ownership.py): the
     * release the catalog states for the result, the releaser of its type or #meos_free.
     */
    private final Map<String, String> releaseOf = new HashMap<>();
    /**
     * The function freeing each string or byte buffer a wrapper copies into Java, by wrapper
     * name, from the release the catalog states for the result (#releaseOf).
     */
    private final Map<String, String> bufferReleaseOf = new HashMap<>();
    /** The arguments each wrapper hands over to MEOS, which frees them or replaces them by its result. */
    private final Map<String, List<String>> consumedOf = new HashMap<>();
    /**
     * Function -> the arguments its result reads until it is released
     * ({@code params[].ownership} borrowed: the cursor rtree_nn_cursor_open answers reads its
     * tree), which the release of the result holds ({@code _own}), the twin of {@link #consumedOf}.
     */
    private final Map<String, List<String>> keptOf = new HashMap<>();
    /** The result types the caller owns that no rule releases, with their count of functions. */
    private final Map<String, Integer> unreleased = new TreeMap<>();

    // A TimestampTz or a Timestamp is an int64_t the wrapper carries as a java.time value: an
    // OffsetDateTime for the one with a timezone, a LocalDateTime for the one without.
    private static final Set<String> TIMESTAMP_C_TYPES = Set.of("Timestamp", "TimestampTz");

    /** Name of the leading parameter carrying the address of a struct returned through memory. */
    private static final String RESULT_PARAM = "_result_address";

    /** The per-thread MEOS initialisation every wrapper performs before reaching the library. */
    private static final String GUARD_CALL = "ensureReady();";

    /**
     * The C callback types bound to a Java interface, so a caller hands MEOS a Java object.
     *
     * <p>jnr-ffi refers to the Java object behind a native callback only weakly: once nothing in
     * Java holds it, the collector reclaims it, and the next time MEOS calls the function pointer
     * it registered, jnr-ffi finds no object and raises {@code NullPointerException: callable is
     * null} in place of what the callback was to do. MEOS keeps every callback it is given for
     * later calls, so each wrapper taking one holds it in a static field of its own.
     */
    private static final Set<String> CALLBACK_TYPES = Set.of("error_handler_fn");

    /**
     * The MEOS functions that install MEOS's default error handler, which ends the process with
     * exit(EXIT_FAILURE) on an error and so takes the whole JVM down. meos_initialize() installs
     * it, so a program calling meos_initialize() after the binding has initialised MEOS would
     * otherwise lose the binding's handler; the wrapper of each installs the binding's handler
     * again once MEOS returns.
     */
    private static final Set<String> INSTALLS_DEFAULT_ERROR_HANDLER = Set.of("meos_initialize");

    /** The call that installs the binding's error handler in place of MEOS's default. */
    private static final String BINDING_HANDLER_CALL = "meos_initialize_error_handler(ERROR_HANDLER);";

    // -------------------------------------------------------------------------
    // Optional MEOS type families, gated by build flags mirroring the
    // MobilityDB/MEOS flag names and ON|OFF (also 1|0) values: -DCBUFFER=OFF,
    // -DNPOINT=OFF, -DPOSE=OFF, -DRGEO=OFF, -DH3=OFF. The family of a catalog
    // entry is its ``family`` field, which MEOS-API derives from the declaring
    // header's ``meos/include/<family>/`` subdirectory; an entry of an excluded
    // family is omitted from the generated binding, so a subset jar ships
    // without it. The shared binding jar includes every family by default; pass
    // -D<FAMILY>=OFF|0 to drop one (RGEO needs POSE).
    // -------------------------------------------------------------------------
    // The optional families of this generation: the catalog's top-level ``families`` field, the
    // list MobilityDB's ``-DALL`` enables, which MEOS-API publishes. A catalog stating none stops
    // the generation.
    private Set<String> optionalFamilies;

    // Families enabled for this generation run; core entries are always emitted.
    private Set<String> enabledFamilies;

    static Set<String> catalogFamilies(JsonNode root) {
        JsonNode families = root.get("families");
        if (families == null || !families.isArray()) {
            throw new IllegalStateException("the catalog states no families");
        }
        Set<String> optional = new LinkedHashSet<>();
        for (JsonNode family : families) {
            optional.add(family.asText());
        }
        return optional;
    }

    // The families of the catalog: the optional ones it states, and those of them this run keeps.
    private void readFamilies(JsonNode root) {
        optionalFamilies = catalogFamilies(root);
        enabledFamilies = resolveEnabledFamilies(optionalFamilies);
    }

    private static Set<String> resolveEnabledFamilies(Set<String> optional) {
        Set<String> enabled = new LinkedHashSet<>();
        for (String family : optional) {
            String v = System.getProperty(family);
            boolean off = v != null
                    && (v.equalsIgnoreCase("OFF") || v.equals("0") || v.equalsIgnoreCase("false"));
            if (!off) {
                enabled.add(family); // included by default, dropped only by -D<FAMILY>=OFF|0
            }
        }
        return enabled;
    }

    // The family of a catalog entry: its ``family`` field. A catalog stating none for an entry
    // stops the generation.
    private static String familyOf(JsonNode entry) {
        JsonNode familyNode = entry.get("family");
        if (familyNode == null || !familyNode.isTextual()) {
            throw new IllegalStateException("the catalog entry " + entry.path("name").asText()
                    + " states no family");
        }
        return familyNode.asText();
    }

    private boolean familyEnabled(String family) {
        // CORE (and any family not in the optional set) is always emitted; an
        // optional family is emitted only while it stays enabled.
        return family == null
                || !optionalFamilies.contains(family)
                || enabledFamilies.contains(family);
    }

    // Out-parameters — the arguments a function writes to rather than reads — are declared
    // ONCE at the source by the Doxygen @param[out] tag, carried here as the catalog's
    // shape.outParams flag (cross-checked against the C signature in MEOS-API) on each
    // ParamDef.  A wrapper hides an out-param from its signature and folds it; the ROLE is
    // read from the C type, via isSizeOut()/isResultOut():
    //
    //   size_t* out-param  → the throwaway byte-count of the *_as_wkb/_as_hexwkb family:
    //                        allocated internally (Memory.allocateDirect), forwarded, discarded.
    //   other pointer out-param on a boolean-returning method → the VALUE (the C idiom
    //                        `bool fn(.., T *result)`): allocated, read back with the accessor
    //                        matching *result's C type, and returned.
    //
    // The flag is keyed by the source's @param[out] tag, so an out-param folds regardless of
    // how it is spelled in the signature (`size_out`, `size`, `result`, `value`, …).

    // -------------------------------------------------------------------------
    // Entry point
    // -------------------------------------------------------------------------

    public static void main(String[] args) throws IOException {
        String base = System.getProperty("user.dir");

        String inputPath  = args.length > 0 ? args[0]
                : base + "/codegen/input/meos-idl.json";
        String outputPath = args.length > 1 ? args[1]
                : base + "/jmeos-core/src/main/java/functions/GeneratedFunctions.java";

        new FunctionsGenerator().run(inputPath, outputPath);
    }

    // -------------------------------------------------------------------------
    // Core processing
    // -------------------------------------------------------------------------

    private void run(String inputPath, String outputPath) throws IOException {
        System.out.println("=== NewFunctionsGenerator ===");
        System.out.println("Input : " + inputPath);
        System.out.println("Output: " + outputPath);

        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(new File(inputPath));

        // 1. Collect the names a slot's canonical type can spell besides a C type: the enums,
        //    mapped to int, the structures, the callbacks and the definitions of the kept names
        collectEnumNames(root);
        collectTypedefs(root);
        collectStructNames(root);
        System.out.println("Enums collected: " + enumNames);

        // 2. Parse all functions
        JsonNode functionsNode = root.get("functions");
        if (functionsNode == null || !functionsNode.isArray()) {
            throw new IllegalStateException("No 'functions' array found in JSON.");
        }

        List<FunctionDef> functions = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>(); // deduplicate by name#arity

        readFamilies(root);
        System.out.println("Enabled optional families: " + enabledFamilies
                + " (core always included)");

        for (JsonNode fn : functionsNode) {
            if (!familyEnabled(familyOf(fn))) {
                continue; // function belongs to a disabled type family
            }
            String unpassable = unpassableSlot(fn);
            if (unpassable != null) {
                unpassableSlots.add(fn.get("name").asText() + " (" + unpassable + ")");
                continue;
            }
            FunctionDef def = parseFunctionDef(fn);
            if (returnsStructByValue(def)) {
                String struct = def.retCType().replace("const ", "").trim();
                if (!returnedThroughMemory(struct)) {
                    byValueStructReturns.add(def.name() + " -> " + struct
                            + " (" + structSize(struct) + " bytes, returned in registers)");
                    continue;
                }
                returnedStructs.add(struct);
                def = withResultParam(def, struct);
            }
            String key = def.name + "#" + def.params.size();
            if (seen.add(key)) {
                functions.add(def);
            }
        }
        System.out.println("Functions parsed: " + functions.size());
        collectOwnership(root, functions);
        System.out.println("Results released when collected: " + releaseOf.size()
                + "; strings and byte buffers freed once copied: " + bufferReleaseOf.size()
                + "; arguments handed over in "
                + consumedOf.size() + " functions");
        unreleased.forEach((type, n) -> System.out.println("Not released: " + n + " result(s) of " + type));
        if (!returnedStructs.isEmpty()) {
            System.out.println("Structs returned through caller memory, bound with a generated "
                    + "Struct class (" + returnedStructs.size() + "): " + returnedStructs);
        }
        if (!byValueStructReturns.isEmpty()) {
            System.out.println("Left out, returning a struct small enough to travel in registers ("
                    + byValueStructReturns.size() + "): " + byValueStructReturns);
        }
        if (!unpassableSlots.isEmpty()) {
            System.out.println("Left out, a slot of a type jnr-ffi cannot pass ("
                    + unpassableSlots.size() + "): " + unpassableSlots);
        }

        // 3. Generate file content
        String content = generateFile(functions);

        // 3b. Every wrapper reaching the library must initialise MEOS for its thread first, so a
        //     future emit path cannot drop the guard unnoticed.
        List<String> unguarded = unguardedWrappers(content);
        if (!unguarded.isEmpty()) {
            System.err.println("FATAL: " + unguarded.size() + " generated wrapper(s) reach MEOS "
                    + "without the per-thread init guard (" + GUARD_CALL + "):");
            unguarded.stream().limit(20).forEach(w -> System.err.println("   " + w));
            System.exit(1);
        }
        System.out.println("Per-thread MEOS-init guard: every wrapper verified");

        // 4. Write to disk
        Path out = Paths.get(outputPath);
        Files.createDirectories(out.getParent());
        Files.writeString(out, content);
        System.out.println("Written: " + out.toAbsolutePath());
        writeEnumClasses(out.getParent());
        writeCallbackInterfaces(out.getParent(), root);
        writeErrorTaxonomy(out.getParent(), errorCodes(root));
        Set<String> bound = functions.stream().map(f -> f.name)
                .collect(java.util.stream.Collectors.toSet());
        writeConversions(out.getParent(), bound);
        writeBindingVersion(out.getParent(), bound);
        System.out.println("=== Done ===");
    }

    // -------------------------------------------------------------------------
    // JSON parsing helpers
    // -------------------------------------------------------------------------

    /** Reads the catalog's {@code typedefs} and {@code callbacks} into {@link #typedefs} and {@link #callbackNames}. */
    private void collectTypedefs(JsonNode root) {
        for (JsonNode t : root.path("typedefs")) {
            typedefs.put(t.get("name").asText(), t.get("canonical").asText());
        }
        for (JsonNode c : root.path("callbacks")) {
            callbackNames.add(c.get("name").asText());
        }
    }

    /**
     * The type a kept name stands for, through the catalog's {@code typedefs}, after the
     * {@code const} qualifier is dropped; any other type as it is.
     */
    private String resolveTypedef(String cType) {
        String type = cType.replace("const ", "").trim();
        String definition = typedefs.get(type);
        return definition == null ? type : resolveTypedef(definition);
    }

    /**
     * Fills {@link #releaseOf} and {@link #consumedOf} from the ownership the catalog states
     * (MEOS-API parser/ownership.py), as PyMEOS-CFFI's result_release reads it: a result the
     * caller owns is released by its {@code release}, the function releasing it whole, and a
     * result stating none (a skip list, a raster, an array read as views into it) is not
     * released. A string or a byte buffer is copied, then freed by its {@code release}
     * (#bufferReleaseOf), and a releaser left unbound has no wrapper to call.
     */
    private void collectOwnership(JsonNode root, List<FunctionDef> functions) {
        Map<String, JsonNode> entries = new HashMap<>();
        for (JsonNode fn : root.path("functions")) {
            entries.putIfAbsent(fn.path("name").asText(), fn);
        }
        Set<String> bound = new HashSet<>();
        functions.forEach(f -> bound.add(f.name()));
        for (FunctionDef def : functions) {
            JsonNode fn = entries.get(def.name());
            List<String> consumed = new ArrayList<>();
            List<String> kept = new ArrayList<>();
            for (JsonNode p : fn.path("params")) {
                String own = p.path("ownership").asText("");
                if (own.equals("freed") || own.equals("replaced")) {
                    consumed.add(sanitizeParamName(p.path("name").asText()));
                } else if (own.equals("borrowed")) {
                    kept.add(sanitizeParamName(p.path("name").asText()));
                }
            }
            if (!consumed.isEmpty()) {
                consumedOf.put(def.name(), consumed);
            }
            if (!kept.isEmpty()) {
                keptOf.put(def.name(), kept);
            }
            if (!fn.path("ownership").asText("").equals("caller") || isStructResultPattern(def)) {
                continue;
            }
            String canonical = String.join(" ", fn.path("returnType").path("canonical").asText("").trim().split("\\s+"));
            String compact = canonical.replace(" ", "");
            String release = fn.path("release").asText("");
            if (compact.equals("char*") || compact.equals("uint8_t*")) {
                if (bound.contains(release)) {
                    bufferReleaseOf.put(def.name(), release);
                }
                continue;
            }
            if (bound.contains(release)) {
                releaseOf.put(def.name(), release);
            } else {
                unreleased.merge(canonical, 1, Integer::sum);
            }
        }
    }

    /**
     * The function freeing the string or byte buffer fn answers once it is copied, the release
     * the catalog states for it, as #collectOwnership reads #releaseOf for a value.
     */
    private String bufferRelease(FunctionDef fn) {
        String release = bufferReleaseOf.get(fn.name);
        if (release == null) {
            throw new IllegalStateException("the catalog states no bound release for the result of "
                    + fn.name);
        }
        return release;
    }

    private void collectStructNames(JsonNode root) {
        JsonNode structs = root.get("structs");
        if (structs != null && structs.isArray()) {
            for (JsonNode st : structs) {
                JsonNode nameNode = st.get("name");
                if (nameNode == null) {
                    continue;
                }
                structNames.add(nameNode.asText());
                List<StructField> fields = new ArrayList<>();
                JsonNode fieldsNode = st.get("fields");
                if (fieldsNode != null && fieldsNode.isArray()) {
                    for (JsonNode f : fieldsNode) {
                        try {
                            fields.add(new StructField(f.get("name").asText(), slotType(f).trim()));
                        } catch (IllegalStateException e) {
                            throw new IllegalStateException("struct " + nameNode.asText() + ": "
                                    + e.getMessage(), e);
                        }
                    }
                }
                structFields.put(nameNode.asText(), fields);
            }
        }
    }

    /**
     * Size in bytes of a struct field on the 64-bit targets the binding ships for; a type of no
     * known size stops the generation.
     */
    private int fieldSize(String cType) {
        if (cType.endsWith("*")) {
            return 8;
        }
        return switch (resolveTypedef(cType)) {
            case "bool", "char", "int8_t", "uint8_t" -> 1;
            case "short", "int16_t", "uint16_t" -> 2;
            case "int", "int32_t", "uint32_t", "unsigned int", "float" -> 4;
            case "long", "int64_t", "uint64_t", "double", "size_t", "uintptr_t" -> 8;
            default -> throw new IllegalStateException(
                    "no size for the struct field type '" + cType + "'");
        };
    }

    /**
     * Size of a struct laid out by the C rules: each field sits at a multiple of its own size and
     * the whole is padded to a multiple of its widest field. Returns -1 when the catalog carries no
     * fields for it.
     */
    private int structSize(String name) {
        List<StructField> fields = structFields.get(name);
        if (fields == null || fields.isEmpty()) {
            return -1;
        }
        int offset = 0;
        int widest = 1;
        for (StructField f : fields) {
            int size = fieldSize(f.cType());
            widest = Math.max(widest, size);
            offset = (offset + size - 1) / size * size + size;
        }
        return (offset + widest - 1) / widest * widest;
    }

    /**
     * Whether a struct returned by value travels through memory the caller supplies.
     *
     * <p>A struct wider than two eightbytes is returned that way on every target the binding ships
     * for: the caller passes the address of the result as a hidden first argument and the callee
     * fills it. A struct small enough to travel in registers is returned in them instead, a shape
     * jnr-ffi cannot express, so those stay out of the generated surface.
     */
    private boolean returnedThroughMemory(String structName) {
        return structSize(structName) > 16;
    }

    /** The same function with the hidden result address named as its leading parameter. */
    private static FunctionDef withResultParam(FunctionDef fn, String structName) {
        List<ParamDef> params = new ArrayList<>();
        params.add(new ParamDef(RESULT_PARAM, "Pointer", structName + " *", false));
        params.addAll(fn.params());
        return new FunctionDef(fn.name(), "Pointer", fn.retCType(), params);
    }

    /** Whether this function returns a struct through memory the wrapper supplies. */
    private boolean isStructResultPattern(FunctionDef fn) {
        return returnedStructs.contains(fn.retCType().replace("const ", "").trim());
    }

    /** The Java name of the jnr Struct class generated for a C struct. */
    private static String structClassName(String cName) {
        return cName;
    }

    /**
     * The generated wrappers that reach the library without initialising MEOS for their thread.
     *
     * <p>Reads the emitted source rather than the model, so it reports what actually ships.
     * {@code ensureReady} itself is excluded: it is the guard.
     */
    private static List<String> unguardedWrappers(String content) {
        List<String> unguarded = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\tpublic static [^\n]*? (\\w+)\\([^\n]*\\) \\{\n(.*?)\n\t\\}",
                        java.util.regex.Pattern.DOTALL)
                .matcher(content);
        while (m.find()) {
            String name = m.group(1);
            String body = m.group(2);
            if (name.equals("ensureReady") || !body.contains("_meos_")) {
                continue; // the guard itself, or a wrapper that never reaches the library
            }
            if (body.indexOf(GUARD_CALL) < 0
                    || body.indexOf(GUARD_CALL) > body.indexOf("_meos_")) {
                unguarded.add(name);
            }
        }
        return unguarded;
    }

    /**
     * Generates the per-thread MEOS initialisation every wrapper runs before reaching the library.
     *
     * <p>MEOS holds its session timezone, collation cache, PROJ and GEOS contexts, RNGs and errno in
     * thread-local storage, so a thread that has not initialised MEOS reads uninitialised state: a
     * text comparison reaches {@code varstr_cmp} with no collation and the process dies. A library
     * that is thread-safe still has to be thread-initialised, and the binding is what knows which
     * threads reach the library, so it initialises each one on first use.
     */
    private String generateThreadGuard() {
        return """
                \t/**
                \t * The error handler MEOS calls on this binding's threads. MEOS's own default ends
                \t * the process with exit(EXIT_FAILURE), which would take the whole JVM down;
                \t * MeosErrorHandler records the level, code and message instead, which
                \t * MeosErrorHandler.checkError() reads after each call and rethrows as a Java
                \t * exception. Registering it is what makes a MEOS error reach the caller, so every
                \t * thread installs it. Held in a static field so jnr-ffi keeps the native callback
                \t * alive for the life of the process.
                \t */
                \tpublic static final error_handler_fn ERROR_HANDLER = new MeosErrorHandler();

                \tprivate static final ThreadLocal<Boolean> MEOS_READY = new ThreadLocal<>();
                \tprivate static boolean MEOS_PROCESS_READY = false;

                \t/**
                \t * Initialises MEOS for the calling thread.
                \t *
                \t * <p>What MEOS holds per thread and what it holds per process differ, so the two
                \t * are set up separately. The session timezone and the collation cache are
                \t * thread-local, and the PROJ, GEOS and RNG contexts are created lazily per thread,
                \t * so each thread prepares its own. The error handler is a single process-wide
                \t * pointer, and meos_initialize() resets it to MEOS's default, which ends the
                \t * process on an error; running that per thread would disarm the handler the other
                \t * threads depend on. It therefore runs once, under a lock, before any thread goes on.
                \t */
                \tpublic static void ensureReady() {
                \t\tif (MEOS_READY.get() != null) {
                \t\t\treturn;
                \t\t}
                \t\t// Marked ready before the calls below, which are wrappers that ask for the
                \t\t// same guard: the flag makes that re-entry a no-op rather than a recursion.
                \t\tMEOS_READY.set(Boolean.TRUE);
                \t\tsynchronized (GeneratedFunctions.class) {
                \t\t\tif (!MEOS_PROCESS_READY) {
                \t\t\t\tmeos_initialize();
                \t\t\t\tmeos_initialize_error_handler(ERROR_HANDLER);
                \t\t\t\tMEOS_PROCESS_READY = true;
                \t\t\t}
                \t\t}
                \t\tmeos_initialize_timezone("UTC");
                \t\tmeos_initialize_collation();
                \t}

                """;
    }

    /** Generates a jnr Struct class per struct a generated function returns by value. */
    private String generateStructClasses() {
        if (returnedStructs.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String name : returnedStructs) {
            sb.append("\t/** {@code ").append(name).append("} as MEOS declares it. */\n");
            sb.append("\tpublic static final class ").append(structClassName(name))
                    .append(" extends jnr.ffi.Struct {\n");
            for (StructField f : structFields.get(name)) {
                sb.append("\t\tpublic final ").append(structFieldType(f.cType()))
                        .append(" ").append(f.name()).append(" = new ")
                        .append(structFieldType(f.cType())).append("();\n");
            }
            sb.append("\n\t\tpublic ").append(structClassName(name)).append("(Runtime runtime) {\n");
            sb.append("\t\t\tsuper(runtime);\n");
            sb.append("\t\t}\n");
            sb.append("\t}\n\n");
        }
        return sb.toString();
    }

    /**
     * The jnr Struct member type that holds a field of this C type; a type no member holds stops
     * the generation.
     */
    private String structFieldType(String cType) {
        if (cType.endsWith("*")) {
            return "Pointer";
        }
        return switch (resolveTypedef(cType)) {
            case "bool" -> "Boolean";
            case "char", "int8_t" -> "Signed8";
            case "uint8_t" -> "Unsigned8";
            case "short", "int16_t" -> "Signed16";
            case "uint16_t" -> "Unsigned16";
            case "uint32_t", "unsigned int" -> "Unsigned32";
            case "int", "int32_t" -> "Signed32";
            case "float" -> "Float";
            case "double" -> "Double";
            case "uint64_t", "size_t", "uintptr_t" -> "Unsigned64";
            case "long", "int64_t" -> "Signed64";
            default -> throw new IllegalStateException(
                    "no jnr Struct member for the struct field type '" + cType + "'");
        };
    }

    /**
     * A function returning a struct BY VALUE, which jnr-ffi reaches through a
     * {@code Struct} subclass annotated {@code @ByValue} rather than a plain type. Emitting one of
     * these as {@code Pointer} — the fallback for an unrecognised type — would declare a return the
     * library does not produce, so they are reported and left out until the struct classes are
     * generated.
     */
    private boolean returnsStructByValue(FunctionDef fn) {
        String ret = fn.retCType().replace("const ", "").trim();
        return !ret.endsWith("*") && structNames.contains(ret);
    }

    /**
     * The first slot of a function, its return or a parameter, whose type is one jnr-ffi cannot
     * pass, as "return long double" or "ratio long double"; null when every slot can be passed.
     */
    private String unpassableSlot(JsonNode fn) {
        JsonNode ret = fn.get("returnType");
        if (ret != null && NO_JAVA_FFI_TYPE.contains(slotType(ret))) {
            return "return " + slotType(ret);
        }
        JsonNode params = fn.get("params");
        if (params != null && params.isArray()) {
            for (JsonNode p : params) {
                if (NO_JAVA_FFI_TYPE.contains(slotType(p))) {
                    return p.path("name").asText() + " " + slotType(p);
                }
            }
        }
        return null;
    }

    /** Whether a type is a structure: one the catalog defines, or a {@code struct} tag. */
    private boolean isStructType(String type) {
        return structNames.contains(type) || type.startsWith("struct ");
    }

    private void collectEnumNames(JsonNode root) {
        JsonNode enums = root.get("enums");
        if (enums != null && enums.isArray()) {
            for (JsonNode e : enums) {
                JsonNode nameNode = e.get("name");
                if (nameNode != null) {
                    enumNames.add(nameNode.asText());
                    enumDefs.add(e);
                }
            }
        }
    }

    /**
     * Writes one Java enum per enum of the catalog a binding reaches, under its C name and with
     * the values MEOS gives its constants, beside {@code GeneratedFunctions}: the enums of the
     * public headers of an enabled family, neither those of {@code meos_internal.h} nor those of
     * a vendored library.
     */
    private void writeEnumClasses(Path dir) throws IOException {
        int written = 0;
        for (JsonNode e : enumDefs) {
            if (emitsEnum(e)) {
                Files.writeString(dir.resolve(e.get("name").asText() + ".java"), enumSource(e));
                written++;
            }
        }
        System.out.println("Enums written: " + written + " of " + enumDefs.size());
    }

    /**
     * Writes the interface of each callback the binding passes as a typed Java object
     * ({@link #CALLBACK_TYPES}), from the catalog's {@code callbacks} entry: its return type and
     * its parameters in order, under the names the catalog gives them. A typed callback the
     * catalog does not state stops the generation.
     */
    private void writeCallbackInterfaces(Path dir, JsonNode root) throws IOException {
        Map<String, JsonNode> stated = new HashMap<>();
        for (JsonNode c : root.path("callbacks")) {
            stated.put(c.get("name").asText(), c);
        }
        for (String name : new TreeSet<>(CALLBACK_TYPES)) {
            JsonNode c = stated.get(name);
            if (c == null) {
                throw new IllegalStateException("the catalog states no callback " + name);
            }
            Files.writeString(dir.resolve(name + ".java"), callbackSource(c));
        }
    }

    /** The jnr-ffi interface of one catalog callback: one {@code @Delegate} method, apply. */
    String callbackSource(JsonNode c) {
        String name = c.get("name").asText();
        StringBuilder sb = new StringBuilder("package functions;\n\n");
        sb.append("import jnr.ffi.annotations.Delegate;\n\n");
        sb.append("/** {@code ").append(name).append("} as {@code ")
                .append(c.path("file").asText("meos.h")).append("} declares it. */\n");
        sb.append("public interface ").append(name).append(" {\n");
        sb.append("\t@Delegate\n\t").append(mapCTypeToJava(c.get("returnType").get("c").asText()))
                .append(" apply(");
        JsonNode params = c.get("params");
        for (int i = 0; i < params.size(); i++) {
            JsonNode prm = params.get(i);
            sb.append(i == 0 ? "" : ", ").append(mapCTypeToJava(prm.get("cType").asText()))
                    .append(" ").append(prm.get("name").asText());
        }
        sb.append(");\n}\n");
        return sb.toString();
    }

    /** Whether the enum belongs to the public surface this run generates. */
    private boolean emitsEnum(JsonNode e) {
        JsonNode file = e.get("file");
        JsonNode vendored = e.get("vendored");
        return (vendored == null || !vendored.asBoolean())
                && (file == null || !file.asText().startsWith("meos_internal"))
                && familyEnabled(familyOf(e));
    }

    /**
     * The C type a catalog type slot is mapped by: its {@code canonical}, which states the width
     * and shape of the slot as MEOS declares it. A width is a C standard type ({@code int32_t},
     * {@code double}), a structure or a callback is named, and a name MEOS keeps from PostgreSQL
     * (TimestampTz, DateADT, Datum, Oid, text) is spelled as such and defined by the catalog's
     * {@code typedefs}. A slot whose header names a type of its own over a width (H3Index,
     * Quadbin, S2CellId) states that name as {@code typedef} and the width as {@code canonical},
     * and the width is what the library reads. A slot stating no canonical type stops the
     * generation.
     */
    static String slotType(JsonNode slot) {
        JsonNode canonical = slot.path("canonical");
        if (!canonical.isTextual()) {
            throw new IllegalStateException("the catalog slot " + slot + " states no canonical type");
        }
        return canonical.asText();
    }

    /** The Java source of an enum of the catalog. */
    static String enumSource(JsonNode e) {
        String name = e.get("name").asText();
        JsonNode file = e.get("file");
        StringBuilder sb = new StringBuilder("package functions;\n\n");
        sb.append("/** {@code ").append(name).append("} as ")
                .append(file == null ? "MEOS" : "{@code " + file.asText() + "}")
                .append(" declares it. */\n");
        sb.append("public enum ").append(name).append(" {\n");
        JsonNode values = e.get("values");
        for (int i = 0; i < values.size(); i++) {
            JsonNode v = values.get(i);
            sb.append("\t").append(v.get("name").asText()).append("(").append(v.get("value").asLong())
                    .append(i + 1 < values.size() ? "),\n" : ");\n");
        }
        sb.append("\n\tprivate final int value;\n\n");
        sb.append("\t").append(name).append("(int value) {\n\t\tthis.value = value;\n\t}\n\n");
        sb.append("\t/** The value MEOS gives this constant. */\n");
        sb.append("\tpublic int getValue() {\n\t\treturn value;\n\t}\n");
        sb.append("}\n");
        return sb.toString();
    }

    // -------------------------------------------------------------------------
    // The error taxonomy: an exception class per code MEOS raises with
    // -------------------------------------------------------------------------

    /**
     * The codes MEOS raises with, verbatim from its own enum, as the catalog's error contract
     * states them ({@code objectModel.errors.codes}: name, value and meaning of each, and the
     * {@code exception} every binding names the error of a code but success). A catalog stating
     * no codes, a base other than {@link #ERROR_BASE}, or a code without its exception stops the
     * generation.
     */
    static List<JsonNode> errorCodes(JsonNode root) {
        JsonNode errors = root.path("objectModel").path("errors");
        JsonNode codes = errors.path("codes");
        if (!codes.isArray() || codes.isEmpty()) {
            throw new IllegalStateException("the catalog states no objectModel.errors.codes");
        }
        if (!ERROR_BASE.equals(errors.path("base").asText())) {
            throw new IllegalStateException("the catalog names the error base "
                    + errors.path("base") + ", not " + ERROR_BASE);
        }
        List<JsonNode> list = new ArrayList<>();
        List<String> unnamed = new ArrayList<>();
        codes.forEach(c -> {
            list.add(c);
            if (c.get("value").asInt() != 0 && c.path("exception").asText().isEmpty()) {
                unnamed.add(c.get("name").asText());
            }
        });
        if (!unnamed.isEmpty()) {
            throw new IllegalStateException("the catalog names no exception for " + unnamed);
        }
        return list;
    }

    /**
     * The exception every error MEOS raises is an instance of, as the catalog's error contract
     * names it ({@code objectModel.errors.base}); {@code MeosErrorHandler} raises it.
     */
    static final String ERROR_BASE = "MeosException";

    /** The exception class of an error code, as the catalog names it ({@code exception}). */
    static String exceptionClass(JsonNode code) {
        return code.get("exception").asText();
    }

    /** The Java source of the exception every error MEOS raises is an instance of. */
    static String exceptionBaseSource() {
        return """
                package functions;

                /** An error MEOS raised, with the code it raised it with. */
                public class MeosException extends RuntimeException {
                \tprivate final int code;

                \tpublic MeosException(String message, int code) {
                \t\tsuper(message);
                \t\tthis.code = code;
                \t}

                \t/** The code MEOS raised the error with, a value of {@link errorCode}. */
                \tpublic int getCode() {
                \t\treturn code;
                \t}

                \t@Override
                \tpublic String toString() {
                \t\treturn getClass().getSimpleName() + " (" + code + "): " + getMessage();
                \t}
                }
                """;
    }

    /** The Java source of the exception of one error code, as exception_file of MEOS.NET writes it. */
    static String exceptionSource(JsonNode code) {
        String cls = exceptionClass(code);
        return "package functions;\n\n"
                + "/** " + code.path("meaning").asText() + " ({@code " + code.get("name").asText() + "}). */\n"
                + "public class " + cls + " extends MeosException {\n"
                + "\tpublic " + cls + "(String message, int code) {\n"
                + "\t\tsuper(message, code);\n"
                + "\t}\n"
                + "}\n";
    }

    /**
     * The Java source of the map from a code to its exception, as error_handling_file of MEOS.NET
     * writes it: success raises nothing, and a code the catalog does not name is still an error MEOS
     * raised, so it reaches the caller as the exception of the unspecified internal error (value 1)
     * rather than being dropped.
     */
    static String errorsSource(List<JsonNode> codes) {
        String unknown = codes.stream().filter(c -> c.get("value").asInt() == 1)
                .map(FunctionsGenerator::exceptionClass).findFirst()
                .orElseThrow(() -> new IllegalStateException("the catalog states no error code of value 1"));
        StringBuilder sb = new StringBuilder("package functions;\n\n");
        sb.append("/** Turns the code of an error MEOS reported into the exception of that code. */\n");
        sb.append("final class MeosErrors {\n\n");
        sb.append("\tprivate MeosErrors() {\n\t}\n\n");
        sb.append("\t/** The exception of a code, or {@code null} for success. */\n");
        sb.append("\tstatic MeosException exceptionFor(int code, String message) {\n");
        sb.append("\t\treturn switch (code) {\n");
        for (JsonNode c : codes) {
            int value = c.get("value").asInt();
            sb.append("\t\t\tcase ").append(value).append(" -> ")
                    .append(value == 0 ? "null" : "new " + exceptionClass(c) + "(message, code)")
                    .append(";  // ").append(c.get("name").asText()).append("\n");
        }
        sb.append("\t\t\tdefault -> new ").append(unknown).append("(message, code);\n");
        sb.append("\t\t};\n\t}\n}\n");
        return sb.toString();
    }

    /**
     * The MEOS functions the conversions of {@code MeosConvert} call, each through its generated
     * wrapper or, for a count of microseconds from the Unix epoch, through its raw cast
     * ({@link #TIME_CASTS}).
     */
    static final List<String> CONVERSION_FUNCTIONS = List.of(
            "timestamptz_to_unix_us", "unix_us_to_timestamptz",
            "timestamp_to_unix_us", "unix_us_to_timestamp",
            "unix_days_to_date", "date_to_unix_days",
            "time_from_parts", "time_to_parts",
            "timetz_from_parts", "timetz_to_parts",
            "interval_from_parts", "interval_to_parts",
            "geo_as_text", "geo_srid");

    /**
     * Writes {@code MeosConvert}, the conversions between the MEOS time values and geometries and
     * their Java types, beside the generated functions, as {@code convert_file} of MEOS.NET's
     * {@code tools/objectgen.py} writes {@code MEOSConvert.g.cs}. Each converts through the MEOS
     * function that states the value's parts, so a value is exact or refused. A function the
     * catalog does not bind stops the generation.
     */
    static void writeConversions(Path dir, Set<String> bound) throws IOException {
        List<String> missing = CONVERSION_FUNCTIONS.stream().filter(f -> !bound.contains(f)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("the catalog binds no " + missing
                    + ", which MeosConvert converts through");
        }
        Files.writeString(dir.resolve("MeosConvert.java"), CONVERSIONS_SOURCE);
        System.out.println("Conversions written: MeosConvert, through "
                + CONVERSION_FUNCTIONS.size() + " MEOS functions");
    }

    /** The name of this binding, from which {@link #writeBindingVersion} derives its names. */
    static final String BINDING = "JMEOS";

    /**
     * Writes the version pair of this binding under its own name, beside the version pair of the
     * MEOS it links ({@code meos_version}, {@code meos_full_version}, generated from the
     * catalog), as {@code binding_version} of MobilityDuck's {@code tools/codegen_duck_udfs.py}
     * writes {@code mobilityduckVersion}, and as {@link #writeConversions} writes
     * {@code MeosConvert}. From {@link #BINDING} come the class, {@code JmeosVersion}, the
     * functions, {@code jmeos_version} and {@code jmeos_full_version}, in the C naming
     * {@code GeneratedFunctions} uses, and the resource the build writes the project version
     * into, {@code /jmeos/version.properties}. A catalog that binds no {@code meos_full_version}
     * stops the generation.
     */
    static void writeBindingVersion(Path dir, Set<String> bound) throws IOException {
        if (!bound.contains("meos_full_version")) {
            throw new IllegalStateException("the catalog binds no meos_full_version, which "
                    + bindingVersionClass() + " answers after the version of " + BINDING);
        }
        String cls = bindingVersionClass();
        Files.writeString(dir.resolve(cls + ".java"), bindingVersionSource());
        System.out.println("Binding version written: " + cls);
    }

    /** The class of the version pair of this binding: {@code JmeosVersion}. */
    static String bindingVersionClass() {
        String lower = BINDING.toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1) + "Version";
    }

    /** The source of the class {@link #writeBindingVersion} writes. */
    static String bindingVersionSource() {
        String lower = BINDING.toLowerCase(java.util.Locale.ROOT);
        String cls = bindingVersionClass();
        return """
                package functions;

                import java.io.IOException;
                import java.io.InputStream;
                import java.io.UncheckedIOException;
                import java.util.Properties;

                /**
                 * The version of %1$s, under its own name, beside the version of the MEOS library it
                 * links under MEOS's name: {@link GeneratedFunctions#meos_version} and
                 * {@link GeneratedFunctions#meos_full_version}, generated from the catalog.
                 */
                public final class %2$s {

                \t/** The resource the build writes the project version into. */
                \tprivate static final String RESOURCE = "/%3$s/version.properties";

                \tprivate %2$s() {
                \t}

                \t/**
                \t * Returns the version of %1$s, its name first, as
                \t * {@link GeneratedFunctions#meos_version} answers MEOS's.
                \t *
                \t * @return "%1$s" and the version of the project the jar is built from
                \t */
                \tpublic static String %3$s_version() {
                \t\tProperties properties = new Properties();
                \t\ttry (InputStream in = %2$s.class.getResourceAsStream(RESOURCE)) {
                \t\t\tif (in == null) {
                \t\t\t\tthrow new IllegalStateException("%1$s is built without " + RESOURCE);
                \t\t\t}
                \t\t\tproperties.load(in);
                \t\t} catch (IOException e) {
                \t\t\tthrow new UncheckedIOException(e);
                \t\t}
                \t\treturn "%1$s " + properties.getProperty("version");
                \t}

                \t/**
                \t * Returns the version of %1$s followed by the string of
                \t * {@link GeneratedFunctions#meos_full_version}: the MEOS library it links
                \t * and MEOS's dependencies.
                \t *
                \t * @return the version of %1$s and the versions of MEOS and its dependencies
                \t */
                \tpublic static String %3$s_full_version() {
                \t\treturn %3$s_version() + ", " + GeneratedFunctions.meos_full_version();
                \t}
                }
                """.formatted(BINDING, cls, lower);
    }

    /** The source of {@code MeosConvert}, which {@link #writeConversions} writes. */
    static final String CONVERSIONS_SOURCE = """
            package functions;

            import java.time.Duration;
            import java.time.Instant;
            import java.time.LocalDate;
            import java.time.LocalDateTime;
            import java.time.LocalTime;
            import java.time.OffsetDateTime;
            import java.time.OffsetTime;
            import java.time.ZoneOffset;
            import java.time.temporal.ChronoUnit;

            import jnr.ffi.Memory;
            import jnr.ffi.Pointer;
            import jnr.ffi.Runtime;
            import org.locationtech.jts.geom.Geometry;
            import org.locationtech.jts.io.ParseException;
            import org.locationtech.jts.io.WKTReader;

            /**
             * The MEOS time values and geometries as Java values, and back, each through the MEOS
             * function that states its parts (MobilityDB doc/specs/meos-bindings-algebra.md, section
             * 5), so a conversion is exact or an error: a value MEOS cannot state raises the MEOS
             * error of its function, one the Java type cannot state the exception of its constructor,
             * and a value with a fraction of a microsecond, which no MEOS value holds, an
             * IllegalArgumentException. A TimestampTz is an OffsetDateTime in UTC, a Timestamp a
             * LocalDateTime, a DateADT a LocalDate, a TimeADT a LocalTime, a TimeTzADT an OffsetTime,
             * an Interval a Duration, a day being 24 hours, and a geometry a JTS Geometry.
             */
            public final class MeosConvert {

            	private static final long MICROS_PER_SECOND = 1_000_000L;
            	private static final long NANOS_PER_MICRO = 1_000L;

            	private MeosConvert() {
            	}

            	/** The whole microseconds of a count of nanoseconds, which must hold no fraction of one. */
            	private static long wholeMicros(long nanos, Object value) {
            		if (nanos % NANOS_PER_MICRO != 0) {
            			throw new IllegalArgumentException("A MEOS value holds whole microseconds: " + value);
            		}
            		return nanos / NANOS_PER_MICRO;
            	}

            	/** The microseconds from the Unix epoch of an instant. */
            	private static long unixMicros(Instant t) {
            		return Math.addExact(Math.multiplyExact(t.getEpochSecond(), MICROS_PER_SECOND),
            				wholeMicros(t.getNano(), t));
            	}

            	/** The instant of a count of microseconds from the Unix epoch. */
            	private static Instant instant(long us) {
            		return Instant.ofEpochSecond(Math.floorDiv(us, MICROS_PER_SECOND),
            				Math.floorMod(us, MICROS_PER_SECOND) * NANOS_PER_MICRO);
            	}

            	/** An OffsetDateTime as a MEOS TimestampTz, through unix_us_to_timestamptz. */
            	public static long toTimestampTz(OffsetDateTime t) {
            		return GeneratedFunctions.unixUsToTimestamptz(unixMicros(t.toInstant()));
            	}

            	/** A MEOS TimestampTz as an OffsetDateTime in UTC, through timestamptz_to_unix_us. */
            	public static OffsetDateTime toOffsetDateTime(long ts) {
            		return instant(GeneratedFunctions.timestamptzToUnixUs(ts)).atOffset(ZoneOffset.UTC);
            	}

            	/** A LocalDateTime as a MEOS Timestamp, through unix_us_to_timestamp. */
            	public static long toTimestamp(LocalDateTime t) {
            		return GeneratedFunctions.unixUsToTimestamp(unixMicros(t.toInstant(ZoneOffset.UTC)));
            	}

            	/** A MEOS Timestamp as a LocalDateTime, through timestamp_to_unix_us. */
            	public static LocalDateTime toLocalDateTime(long ts) {
            		return LocalDateTime.ofInstant(instant(GeneratedFunctions.timestampToUnixUs(ts)),
            				ZoneOffset.UTC);
            	}

            	/** A LocalDate as a MEOS DateADT, through unix_days_to_date. */
            	public static int toDateADT(LocalDate date) {
            		return GeneratedFunctions.unix_days_to_date(Math.toIntExact(date.toEpochDay()));
            	}

            	/** A MEOS DateADT as a LocalDate, through date_to_unix_days. */
            	public static LocalDate toLocalDate(int date) {
            		return LocalDate.ofEpochDay(GeneratedFunctions.date_to_unix_days(date));
            	}

            	/** A LocalTime as a MEOS TimeADT, through time_from_parts. */
            	public static long toTimeADT(LocalTime time) {
            		return GeneratedFunctions.time_from_parts(wholeMicros(time.toNanoOfDay(), time));
            	}

            	/**
            	 * A MEOS TimeADT as a LocalTime, through time_to_parts. A LocalTime ends its day before
            	 * 24:00:00, which it cannot state.
            	 */
            	public static LocalTime toLocalTime(long time) {
            		return LocalTime.ofNanoOfDay(
            				GeneratedFunctions.time_to_parts(time).getLongLong(0) * NANOS_PER_MICRO);
            	}

            	/** An OffsetTime as a MEOS TimeTzADT, through timetz_from_parts. */
            	public static Pointer toTimetzADT(OffsetTime timetz) {
            		return GeneratedFunctions.timetz_from_parts(
            				wholeMicros(timetz.toLocalTime().toNanoOfDay(), timetz),
            				timetz.getOffset().getTotalSeconds());
            	}

            	/**
            	 * A MEOS TimeTzADT as an OffsetTime, through timetz_to_parts. An OffsetTime ends its day
            	 * before 24:00:00, which it cannot state.
            	 */
            	public static OffsetTime toOffsetTime(Pointer timetz) {
            		Runtime runtime = Runtime.getSystemRuntime();
            		Pointer us = Memory.allocate(runtime, Long.BYTES);
            		Pointer offset = Memory.allocate(runtime, Integer.BYTES);
            		GeneratedFunctions.timetz_to_parts(timetz, us, offset);
            		return OffsetTime.of(LocalTime.ofNanoOfDay(us.getLongLong(0) * NANOS_PER_MICRO),
            				ZoneOffset.ofTotalSeconds(offset.getInt(0)));
            	}

            	/**
            	 * A Duration as a MEOS Interval, through interval_from_parts: no months, its whole days
            	 * as days and the rest of it as microseconds, both of its sign.
            	 */
            	public static Pointer toInterval(Duration d) {
            		long days = d.toDays();
            		return GeneratedFunctions.interval_from_parts(0, Math.toIntExact(days),
            				wholeMicros(d.minusDays(days).toNanos(), d));
            	}

            	/**
            	 * A MEOS Interval as a Duration, through interval_to_parts, a day being 24 hours. A month
            	 * has no fixed length, so an interval holding one has no Duration.
            	 */
            	public static Duration toDuration(Pointer interval) {
            		Runtime runtime = Runtime.getSystemRuntime();
            		Pointer months = Memory.allocate(runtime, Integer.BYTES);
            		Pointer days = Memory.allocate(runtime, Integer.BYTES);
            		Pointer us = Memory.allocate(runtime, Long.BYTES);
            		GeneratedFunctions.interval_to_parts(interval, months, days, us);
            		if (months.getInt(0) != 0) {
            			throw new IllegalArgumentException("an interval of " + months.getInt(0)
            					+ " month(s) has no fixed duration");
            		}
            		return Duration.ofDays(days.getInt(0)).plus(Duration.of(us.getLongLong(0), ChronoUnit.MICROS));
            	}

            	/**
            	 * A MEOS geometry or geography as a JTS Geometry, through its WKT of {@code maxdd}
            	 * decimal digits (geo_as_text) and its SRID (geo_srid).
            	 */
            	public static Geometry toGeometry(Pointer gs, int maxdd) throws ParseException {
            		Geometry geometry = new WKTReader().read(GeneratedFunctions.geo_as_text(gs, maxdd));
            		int srid = GeneratedFunctions.geo_srid(gs);
            		if (srid > 0) {
            			geometry.setSRID(srid);
            		}
            		return geometry;
            	}
            }
            """;

    /** Writes the error taxonomy beside the generated functions, as run_errors of MEOS.NET writes it. */
    static void writeErrorTaxonomy(Path dir, List<JsonNode> codes) throws IOException {
        Set<String> seen = new HashSet<>();
        Files.writeString(dir.resolve("MeosException.java"), exceptionBaseSource());
        for (JsonNode c : codes) {
            if (c.get("value").asInt() == 0) {
                continue;
            }
            String cls = exceptionClass(c);
            if (!seen.add(cls)) {
                throw new IllegalStateException("two error codes read " + cls + " in Java");
            }
            Files.writeString(dir.resolve(cls + ".java"), exceptionSource(c));
        }
        Files.writeString(dir.resolve("MeosErrors.java"), errorsSource(codes));
        System.out.println("Exceptions written: " + seen.size() + " and MeosException");
    }

    private FunctionDef parseFunctionDef(JsonNode fn) {
        String name = fn.get("name").asText();

        JsonNode retNode = fn.get("returnType");

        if (retNode == null) {
            throw new IllegalStateException("Json node of the return type of function \"" + name + "\" is null");
        }

        String retCType = slotType(retNode);
        // A structure returned by value reaches the caller through memory it supplies, read
        // back as a Pointer to it (see withResultParam), or is left out (see run).
        String retJava  = structNames.contains(retCType.replace("const ", "").trim())
                ? "Pointer" : javaTypeOf(retCType, name);

        // Parameters
        // ParamDef carries the original C type so that
        // generateStaticMethod can decide whether a conversion is needed.
        List<ParamDef> params = new ArrayList<>();
        // Out-parameters are declared once, at the source, by the Doxygen @param[out] tag —
        // carried here as shape.outParams (cross-checked against the C signature in MEOS-API).
        // The wrapper folds them instead of relying on a hardcoded parameter-name whitelist.
        java.util.Set<String> outParams = new java.util.HashSet<>();
        JsonNode shapeNode = fn.get("shape");
        if (shapeNode != null && shapeNode.has("outParams")) {
            for (JsonNode o : shapeNode.get("outParams")) {
                outParams.add(o.asText());
            }
        }
        JsonNode paramsNode = fn.get("params");
        if (paramsNode != null && paramsNode.isArray()) {
            for (JsonNode p : paramsNode) {
                if (p != null && p.isObject()) {
                    String rawName = p.get("name").asText();
                    String pName  = sanitizeParamName(rawName);
                    String pCType = slotType(p);
                    String pJava  = javaTypeOf(pCType, name);

                    params.add(new ParamDef(pName, pJava, pCType, outParams.contains(rawName)));
                }
            }
        }

        return new FunctionDef(name, retJava, retCType, params);
    }

    // -------------------------------------------------------------------------
    // C → Java type mapping (interface level)
    // -------------------------------------------------------------------------

    /** The Java type of a slot of a function; a type with none stops the generation, naming both. */
    private String javaTypeOf(String cType, String function) {
        try {
            return mapCTypeToJava(cType);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("function " + function + ": " + e.getMessage(), e);
        }
    }

    /**
     * Maps a C type, as a slot's {@code canonical} spells it, to the JNR-FFI Java type used in the
     * inner MeosLibrary interface (the low-level native binding layer). A name MEOS keeps from
     * PostgreSQL is mapped by its definition in the catalog's {@code typedefs}: TimestampTz and
     * Timestamp (int64_t) to long, DateADT (int32_t) to int, Datum (uintptr_t) to long, Oid
     * (unsigned int) to int. A type this mapping does not know throws IllegalArgumentException.
     */
    private String mapCTypeToJava(String cType) {
        cType = cType.replace("const ", "").trim();

        // Function pointers
        if (cType.contains("(*)")) {
            return "Pointer";
        }
        if (CALLBACK_TYPES.contains(cType)) {
            return cType;
        }
        // Any other callback of the catalog is passed as the address of a function.
        if (callbackNames.contains(cType)) {
            return "Pointer";
        }

        // An array parameter, T[N], is passed as a pointer to its first element, as C adjusts it;
        // a char[N] is a buffer the function may write, so it stays a Pointer, not a String.
        if (cType.endsWith("]")) {
            return "Pointer";
        }

        // Double pointer → always Pointer
        if (cType.contains("**")) {
            return "Pointer";
        }

        // Single pointer
        if (cType.endsWith("*")) {
            String base = cType.substring(0, cType.length() - 1).trim();
            if (base.equals("char")) {
                return "String";
            }
            return "Pointer";
        }

        // Enums defined in the JSON
        if (enumNames.contains(cType)) {
            return "int";
        }

        // A name MEOS keeps from PostgreSQL is mapped by the type the catalog defines it as.
        String resolved = resolveTypedef(cType);
        if (!resolved.equals(cType)) {
            return mapCTypeToJava(resolved);
        }

        return switch (cType) {
            case "void"                             -> "void";
            case "bool"                             -> "boolean";
            case "float"                            -> "float";
            case "double"                           -> "double";
            case "int", "int32_t",
                 "uint32_t", "unsigned int"         -> "int";
            case "short", "int16_t", "uint16_t"     -> "short";
            // A char passed by value is one byte; a char * is a String.
            case "char", "int8_t", "uint8_t"        -> "byte";
            case "long", "int64_t", "uint64_t"      -> "long";
            case "size_t", "uintptr_t"              -> "long";
            default -> throw new IllegalArgumentException(
                    "the catalog type '" + cType + "' maps to no Java type");
        };
    }

    // -------------------------------------------------------------------------
    // C → Java type mapping (public static wrapper level)
    // -------------------------------------------------------------------------

    /**
     * Maps a C type to the user-friendly Java type exposed by the public static
     * wrapper methods.  This is distinct from the interface-level mapping:
     *
     *   TimestampTz → OffsetDateTime
     *   Timestamp   → LocalDateTime
     *   DateADT     → int
     *
     * All other types delegate to mapCTypeToJava(), keeping a single source of
     * truth for primitive mappings.
     */
    private String mapCTypeToJavaWrapper(String cType) {
        String cleaned = cType.replace("const ", "").trim();
        return switch (cleaned) {
            case "TimestampTz" -> "OffsetDateTime";
            case "Timestamp"   -> "LocalDateTime";
            // DateADT stays int: no additional wrapper type needed
            default            -> mapCTypeToJava(cType);
        };
    }

    /**
     * Returns true if the C type is a temporal type that requires
     * epoch-conversion code in the static wrapper body.
     */
    private boolean isTemporalCType(String cType) {
        String cleaned = cType.replace("const ", "").trim();
        return TIMESTAMP_C_TYPES.contains(cleaned);
    }

    /**
     * Returns true if the C return type is an OWNED {@code char *} that the
     * caller must free: a non-const {@code char *}. {@code const char *}
     * returns are borrowed/static (e.g. temporal_interp, temporal_subtype,
     * geo_typename) and must NOT be freed. For an owned char* the interface
     * binds the return as Pointer and the wrapper frees it after copying the
     * string, instead of letting JNR-FFI copy the C string to a Java String
     * and leak the original allocation.
     */
    private boolean isOwnedCharReturn(String retCType) {
        if (retCType.contains("const")) return false;
        return retCType.replaceAll("\\s+", "").equals("char*");
    }

    // bool+result strategy: driven by the pointed-to C type
    //
    // The C function reports whether it wrote a value and writes it through its one flagged
    // out-parameter. The wrapper hides that parameter, allocates a buffer sized from the
    // pointed-to C type (Double.BYTES for double*, Long.BYTES for TimestampTz*,
    // Integer.BYTES for int*, etc.) and returns a Pointer, or null when nothing was written:
    //   - for SCALAR types, the buffer itself, so callers read the value with
    //     .getDouble(0), .getLong(0), etc. (e.g. functions.stbox_xmin(inner).getDouble(0));
    //   - for POINTER types, the address the buffer holds, read with getPointer(0): the
    //     Span*, STBox*, etc. MEOS returned. A scalar's bits are never read as an address.
    //
    // Every local the wrapper declares starts with an underscore (_found, _runtime, _buffer,
    // _value), a spelling no MEOS parameter uses, so no local shadows a visible parameter.

    /**
     * Describes how to generate the allocation and return for a hidden bool+result
     * parameter, driven by the pointed-to C type.
     *
     * @param allocExpr JNR-FFI allocation size  (e.g. {@code "Double.BYTES"})
     * @param isPointer {@code true}  → struct-pointer result: dereference with
     *                                  {@code result.getPointer(0)} and return that Pointer;
     *                  {@code false} → scalar result: return the buffer ({@code result})
     *                                  directly so the caller can read the value with
     *                                  {@code .getDouble(0)}, {@code .getLong(0)}, etc.
     */
    private record ResultStrategy(
            String  allocExpr,
            boolean isPointer
    ) {}

    /**
     * Derives the {@link ResultStrategy} from the C type of the output parameter
     * (e.g. {@code "double *"}, {@code "Span *"}, {@code "TimestampTz *"}).
     *
     * The pointed-to type, resolved through the catalog's {@code typedefs}, determines the
     * allocation size and whether the buffer should be dereferenced: a pointer or a structure
     * is an address, a scalar is read at the width of its Java type.
     */
    private ResultStrategy resultStrategyOf(String resultCType, String function) {
        try {
            return resolveResultStrategy(resultCType);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("function " + function + ": " + e.getMessage(), e);
        }
    }

    private ResultStrategy resolveResultStrategy(String resultCType) {
        String base = resultCType.replace("const ", "").trim();
        if (base.endsWith("*")) {
            base = base.substring(0, base.length() - 1).trim();
        }
        base = resolveTypedef(base);

        // Struct pointers (Span*, STBox*, GSERIALIZED*, …): the buffer holds a
        // native address → dereference with getPointer(0) to get the actual pointer.
        if (base.endsWith("*") || isStructType(base)) {
            return new ResultStrategy("Long.BYTES", true);
        }

        // Scalar types: allocate the correct size, return the buffer directly.
        // Callers read the value themselves: .getDouble(0), .getLong(0), etc.
        return switch (mapCTypeToJava(base)) {
            case "double"           -> new ResultStrategy("Double.BYTES",   false);
            case "float"            -> new ResultStrategy("Float.BYTES",    false);
            case "int"              -> new ResultStrategy("Integer.BYTES",  false);
            case "short"            -> new ResultStrategy("Short.BYTES",    false);
            case "long"             -> new ResultStrategy("Long.BYTES",     false);
            case "boolean", "byte"  -> new ResultStrategy("Byte.BYTES",     false);
            default -> throw new IllegalArgumentException(
                    "the out-parameter type '" + resultCType + "' has no width to read");
        };
    }

    // -------------------------------------------------------------------------
    // Java-keyword-safe parameter names
    // -------------------------------------------------------------------------

    private static final Set<String> JAVA_KEYWORDS = Set.of(
            "abstract","assert","boolean","break","byte","case","catch","char",
            "class","const","continue","default","do","double","else","enum",
            "extends","final","finally","float","for","goto","if","implements",
            "import","instanceof","int","interface","long","native","new",
            "package","private","protected","public","return","short","static",
            "strictfp","super","switch","synchronized","this","throw","throws",
            "transient","try","void","volatile","while"
    );

    private String sanitizeParamName(String name) {
        if (name.equals("synchronized")) {
            return "synchronize";
        }
        if (JAVA_KEYWORDS.contains(name)) {
            return name + "_param";
        }
        return name;
    }

    // -------------------------------------------------------------------------
    // Code generation
    // -------------------------------------------------------------------------

    // Number of JNR-FFI proxy interfaces to split into.
    // Each proxy handles ≈ (totalMethods / PART_COUNT) declarations.
    private static final int PART_COUNT = 4;

    private String generateFile(List<FunctionDef> functions) {
        // Determine how many methods go into each part interface.
        int partSize = (functions.size() + PART_COUNT - 1) / PART_COUNT;

        StringBuilder sb = new StringBuilder();

        sb.append("""
                package functions;

                import jnr.ffi.Pointer;
                import jnr.ffi.Memory;
                import jnr.ffi.Runtime;
                import jnr.ffi.byref.PointerByReference;
                import jnr.ffi.Struct;
                import utils.JarLibraryLoader;
                import functions.MeosErrorHandler;

                import java.time.*;

                """);

        sb.append("public class GeneratedFunctions {\n");
        // A MEOS allocation goes back through meos_free, to the free function of the
        // allocator meos_initialize_allocator installs, the one that served it.
        sb.append("""
                \t/** Free the MEOS allocation at an address by meos_free. */
                \tprivate static void _freeAddress(long _address) {
                \t\tmeos_free(Pointer.wrap(Runtime.getSystemRuntime(), _address));
                \t}

                \t/** The cleaner releasing every MEOS value a wrapper returns to its caller. */
                \tprivate static final java.lang.ref.Cleaner _CLEANER = java.lang.ref.Cleaner.create();

                \t/** The release of each value Java owns, by its address, until MEOS takes it back. */
                \tprivate static final java.util.concurrent.ConcurrentHashMap<Long, _Release> _OWNED =
                \t\t\tnew java.util.concurrent.ConcurrentHashMap<>();

                \t/**
                \t * The release of one value: it runs once the Pointer holding the value is collected,
                \t * unless the value was handed to a MEOS call that frees it or replaces it first.
                \t */
                \tprivate static final class _Release implements Runnable {
                \t\tprivate final long address;
                \t\tprivate final java.util.function.LongConsumer release;
                \t\t/** The values the result reads until it is released, held as long as it (#_own). */
                \t\t@SuppressWarnings("unused")
                \t\tprivate final Object[] kept;
                \t\t/** Its registration with the cleaner, which #unregister drops. */
                \t\tprivate java.lang.ref.Cleaner.Cleanable cleanable;

                \t\t_Release(long address, java.util.function.LongConsumer release, Object[] kept) {
                \t\t\tthis.address = address;
                \t\t\tthis.release = release;
                \t\t\tthis.kept = kept;
                \t\t}

                \t\t@Override
                \t\tpublic void run() {
                \t\t\tif (_OWNED.remove(address, this)) {
                \t\t\t\trelease.accept(address);
                \t\t\t}
                \t\t}

                \t\t/**
                \t\t * Drop the registration of a release taken out of {@code _OWNED}: the cleaner holds
                \t\t * it no longer, so a value released or handed over costs no heap once its call
                \t\t * returns. Run once more, the release finds itself out of {@code _OWNED} and frees
                \t\t * nothing.
                \t\t */
                \t\tvoid unregister() {
                \t\t\tif (cleanable != null) cleanable.clean();
                \t\t}
                \t}

                \t/**
                \t * Release the value when its Pointer is collected, by the function the catalog names.
                \t * The release holds {@code _kept}, the arguments the value reads until it is released
                \t * ({@code params[].ownership} borrowed): the cleaner keeps it, so them, until the value
                \t * is collected, and a cursor keeps the tree it walks.
                \t */
                \tprivate static Pointer _own(Pointer _p, java.util.function.LongConsumer _release, Object... _kept) {
                \t\tif (_p == null) return null;
                \t\t_Release _r = new _Release(_p.address(), _release, _kept);
                \t\t_OWNED.put(_p.address(), _r);
                \t\t_r.cleanable = _CLEANER.register(_p, _r);
                \t\treturn _p;
                \t}

                \t/**
                \t * Hand a value to a call that frees it or replaces it by its result: Java no longer
                \t * releases it. A value Java never owned, one a borrowed result gave, has nothing to hand over.
                \t */
                \tprivate static void _disown(Pointer _p) {
                \t\tif (_p == null) return;
                \t\t_Release _r = _OWNED.remove(_p.address());
                \t\tif (_r != null) _r.unregister();
                \t}

                \t/**
                \t * Release a value now, once: a value a wrapper returned by the release it registered,
                \t * which the cleaner then no longer runs, and any other MEOS allocation, an element of
                \t * an array a result holds or a value MEOS wrote through an out-parameter, by free.
                \t * Null-safe.
                \t */
                \tpublic static void release(Pointer _p) {
                \t\tif (_p == null) return;
                \t\t_Release _r = _OWNED.remove(_p.address());
                \t\tif (_r != null) {
                \t\t\t_r.release.accept(_r.address);
                \t\t\t_r.unregister();
                \t\t} else {
                \t\t\t_freeAddress(_p.address());
                \t\t}
                \t}

                """);
        sb.append(generateThreadGuard());
        sb.append(generateStructClasses());
        sb.append(generateAllInterfaces(functions, partSize));
        sb.append(generateTimeCasts(functions, partSize));
        sb.append("\n\n");

        for (int i = 0; i < functions.size(); i++) {
            int partIndex = Math.min(i / partSize, PART_COUNT - 1);
            sb.append(generateStaticMethod(functions.get(i), partIndex));
            sb.append("\n");
        }

        sb.append("}\n");
        return sb.toString();
    }

    // ---- Interface ----------------------------------------------------------

    /**
     * Generates the JNR-FFI proxy sub-interfaces (MeosLibraryPartA … D),
     * the static proxy fields (_meos_a … d), a dispatch HashMap, and the
     * backward-compatible MeosLibrary shim that routes calls via a lightweight
     * {@link java.lang.reflect.Proxy} instead of a direct JNR-FFI proxy.
     */
    private String generateAllInterfaces(List<FunctionDef> functions, int partSize) {
        StringBuilder sb = new StringBuilder();
        char[] letters = {'A', 'B', 'C', 'D'};

        // 1. Part interfaces (no INSTANCE field; JNR-FFI proxies only)
        for (int p = 0; p < PART_COUNT; p++) {
            int start = p * partSize;
            int end   = Math.min(start + partSize, functions.size());

            sb.append("\tpublic interface MeosLibraryPart").append(letters[p]).append(" {\n\n");
            for (int i = start; i < end; i++) {
                FunctionDef fn = functions.get(i);
                // Owned char* returns bind as Pointer so the wrapper can free
                // the native allocation after copying the string.
                // A C `bool` return defines only the low byte of the return register: the
                // psABI leaves the bits above it unspecified, and a MEOS function that
                // returns the value of a comparison does leave them holding whatever the
                // call before it left there. Bound as a Java boolean, JNR reads the wider
                // register and answers true for a false a caller in C reads correctly, so
                // the whole boolean surface is only as right as the code the compiler
                // happened to emit. Bind the byte the ABI defines and let the wrapper,
                // whose signature stays boolean, test it.
                String ifaceRet = isOwnedCharReturn(fn.retCType) ? "Pointer"
                        : isBoolReturn(fn.retCType) ? "@jnr.ffi.types.u_int8_t byte"
                        : fn.returnType;
                sb.append("\t\t")
                        .append(ifaceRet).append(" ")
                        .append(fn.name).append("(")
                        .append(buildInterfaceParamList(fn.params))
                        .append(");\n\n");
            }
            sb.append("\t}\n\n");
        }

        // 2. Library path constant + JNR-FFI proxy singletons
        sb.append("\tprivate static final String _LIB = \"libmeos.so\";\n\n");
        for (char l : letters) {
            sb.append("\tstatic final MeosLibraryPart").append(l)
                    .append(" _meos_").append(Character.toLowerCase(l)).append(" =\n")
                    .append("\t\t\tJarLibraryLoader.create(MeosLibraryPart").append(l)
                    .append(".class, _LIB).getLibraryInstance();\n");
        }
        sb.append("\n");

        // 3. Dispatch map: method-name to the the proxy that owns it
        sb.append("\tprivate static final java.util.Map<String, Object> _dispatch;\n");
        sb.append("\tstatic {\n");
        sb.append("\t\t_dispatch = new java.util.HashMap<>(4096);\n");
        for (char l : letters) {
            sb.append("\t\tfor (java.lang.reflect.Method _m : MeosLibraryPart").append(l)
                    .append(".class.getMethods())\n");
            sb.append("\t\t\t_dispatch.put(_m.getName(), _meos_")
                    .append(Character.toLowerCase(l)).append(");\n");
        }
        sb.append("\t}\n\n");

        return sb.toString();
    }

    /**
     * The MEOS functions the casts of a timestamp and a timestamptz convert through, each a count
     * of microseconds from the Unix epoch (MobilityDB doc/specs/meos-bindings-algebra.md, 5.1 and
     * 5.2). Each takes and answers a raw count, so its cast calls the native function itself: the
     * public wrapper of one takes the host type and would convert it through the cast again.
     */
    private static final String[][] TIME_CASTS = {
            {"timestamptzToUnixUs", "timestamptz_to_unix_us"},
            {"unixUsToTimestamptz", "unix_us_to_timestamptz"},
            {"timestampToUnixUs", "timestamp_to_unix_us"},
            {"unixUsToTimestamp", "unix_us_to_timestamp"},
    };

    /** The MEOS reader of a timestamptz, whose public wrapper answers the host type. */
    private static final String TIMESTAMPTZ_READER = "timestamptz_in";

    /**
     * Generates the native calls of the time casts {@code MeosConvert} makes, each
     * raising the MEOS error of its function. A cast whose function the catalog lacks is not
     * generated, and the converter calling it does not compile: a binding converts its time types
     * only through MEOS.
     */
    private String generateTimeCasts(List<FunctionDef> functions, int partSize) {
        StringBuilder sb = new StringBuilder();
        for (String[] cast : TIME_CASTS) {
            int index = -1;
            for (int i = 0; i < functions.size(); i++) {
                if (functions.get(i).name.equals(cast[1])) {
                    index = i;
                    break;
                }
            }
            if (index < 0) {
                continue;
            }
            char part = (char) ('a' + Math.min(index / partSize, PART_COUNT - 1));
            sb.append("\t/** The count ").append(cast[1]).append(" answers, or its MEOS error */\n");
            sb.append("\tpublic static long ").append(cast[0]).append("(long _value) {\n");
            sb.append("\t\t").append(GUARD_CALL).append("\n");
            sb.append("\t\tlong _result = _meos_").append(part).append(".").append(cast[1])
                    .append("(_value);\n");
            sb.append("\t\tMeosErrorHandler.checkError();\n");
            sb.append("\t\treturn _result;\n");
            sb.append("\t}\n\n");
        }
        for (int i = 0; i < functions.size(); i++) {
            if (functions.get(i).name.equals(TIMESTAMPTZ_READER)) {
                char part = (char) ('a' + Math.min(i / partSize, PART_COUNT - 1));
                sb.append("\t/** The TimestampTz ").append(TIMESTAMPTZ_READER)
                        .append(" reads, the infinities no host type holds included, or its MEOS error */\n");
                sb.append("\tpublic static long timestamptzIn(String _str, int _typmod) {\n");
                sb.append("\t\t").append(GUARD_CALL).append("\n");
                sb.append("\t\tlong _result = _meos_").append(part).append(".").append(TIMESTAMPTZ_READER)
                        .append("(_str, _typmod);\n");
                sb.append("\t\tMeosErrorHandler.checkError();\n");
                sb.append("\t\treturn _result;\n");
                sb.append("\t}\n\n");
            }
        }
        return sb.toString();
    }

    // ---- Static wrapper methods ---------------------------------------------

    /**
     * Generates a public static wrapper that:
     *   1. Accepts user-friendly types (OffsetDateTime for TimestampTz)
     *   2. Converts them to the low-level type expected by the interface
     *   3. Calls the interface method
     *   4. Converts the return value back to the user-friendly type if needed
     *   5. Checks for MEOS errors
     *
     * A function taking a timestamp has a form over the TimestampTz and Timestamp of MEOS, the
     * long the interface takes, and one over the host types mapCTypeToJavaWrapper() states
     * (#generateHostTimeForm). One only answering a timestamp answers the host type:
     *
     *   return MeosConvert.toOffsetDateTime(_result); // return → date
     */
    // An out-param (shape.outParams) plays one of two ROLES, read from its C type, not its
    // spelling: a size_t* out-param is the throwaway byte-count of the *_as_hexwkb/_as_wkb
    // family (allocated, forwarded, discarded); any other pointer out-param is the VALUE the
    // boolean+result pattern writes (allocated, dereferenced, returned).
    /** The static field holding the callback a wrapper hands MEOS through one parameter. */
    private static String retainedCallbackField(String fnName, String paramName) {
        return "_callback_" + fnName + "_" + paramName;
    }

    private static boolean isSizeOut(ParamDef p) {
        return p.out() && p.cType().contains("size_t");
    }

    private static boolean isResultOut(ParamDef p) {
        return p.out() && p.javaType().equals("Pointer") && !p.cType().contains("size_t");
    }

    // A byte buffer of MEOS is a uint8_t* whose length travels beside it: an input buffer is
    // followed by its by-value size_t length, a returned buffer reports its length through the
    // size_t out-parameter. The wrapper carries either as a Java byte[], so a binding holds WKB
    // as bytes without a hex round trip.
    private static boolean isByteCType(String cType) {
        return cType.replace("const ", "").trim().equals("uint8_t *");
    }

    private static boolean isByteInput(List<ParamDef> ps, int i) {
        return i + 1 < ps.size() && !ps.get(i).out() && isByteCType(ps.get(i).cType())
                && ps.get(i + 1).cType().replace("const ", "").trim().equals("size_t");
    }

    /**
     * The form of a function taking a timestamp over the host types: each OffsetDateTime or
     * LocalDateTime is cast by MeosConvert and handed to the form over the MEOS types, whose
     * timestamp is cast back.
     */
    private String generateHostTimeForm(FunctionDef fn, List<WrapperParam> wparams, String returnType) {
        StringBuilder sb = new StringBuilder();
        StringJoiner args = new StringJoiner(", ");
        sb.append("\t@SuppressWarnings(\"unused\")\n");
        sb.append("\tpublic static ").append(returnType).append(" ").append(fn.name).append("(")
                .append(buildWrapperParamList(wparams)).append(") {\n");
        for (WrapperParam wp : wparams) {
            if (wp.needsConversion()) {
                sb.append("\t\tvar ").append(wp.name()).append("_new = MeosConvert.")
                        .append(wp.wrapperType().equals("OffsetDateTime") ? "toTimestampTz(" : "toTimestamp(")
                        .append(wp.name()).append(");\n");
            }
            args.add(wp.needsConversion() ? wp.name() + "_new" : wp.name());
        }
        String call = fn.name + "(" + args + ")";
        sb.append("\t\t").append(switch (returnType) {
            case "void"           -> call;
            case "OffsetDateTime" -> "return MeosConvert.toOffsetDateTime(" + call + ")";
            case "LocalDateTime"  -> "return MeosConvert.toLocalDateTime(" + call + ")";
            default               -> "return " + call;
        }).append(";\n");
        return sb.append("\t}\n").toString();
    }

    private String generateStaticMethod(FunctionDef fn, int partIndex) {
        StringBuilder sb = new StringBuilder();

        // Detect the boolean+result pattern.
        //
        // Condition: the interface returns boolean AND the param list
        // contains a Pointer param flagged as an out-param (shape.outParams,
        // i.e. isResultOut) — the value written back through that pointer.
        //
        // When true, the wrapper:
        //   - hides the "result" param from its signature
        //   - allocates result internally via Memory.allocateDirect
        //   - reads the value with the accessor matching the C type (FIX G)
        //   - returns the typed value, or a typed default on failure
        //
        // The return type and generated code depend on the C type of *result:
        //   double* → public static double fn(...)  return result.getDouble(0)
        //   bool*   → public static boolean fn(...) return result.getByte(0) != 0
        //   Span*   → public static Pointer fn(...) return result.getPointer(0)
        // A boolean function with EXACTLY ONE value out-param folds to a returned
        // Pointer: the wrapper allocates the buffer, forwards it, reads it back, and
        // returns it. Functions with two-or-more result-out params
        // (intersection_*/synchronize_*: inter1/inter2)
        // cannot collapse to a single returned buffer, so they keep those out-params as
        // caller-provided Pointer arguments.
        boolean isBoolResultPattern = fn.returnType.equals("boolean")
                && fn.params.stream().filter(FunctionsGenerator::isResultOut).count() == 1;

        // Resolve the ResultStrategy from the C type of the result param.
        // Determines allocation size, read expression, and wrapper return type.
        // Previously hardcoded to Pointer/Long.BYTES/getPointer(0), which caused
        // a SIGSEGV at runtime for scalar result types (double*, int*, bool*…).
        ResultStrategy resultStrategy = isBoolResultPattern
                ? fn.params.stream()
                .filter(FunctionsGenerator::isResultOut)
                .findFirst()
                .map(p -> resultStrategyOf(p.cType, fn.name))
                .orElse(new ResultStrategy("Long.BYTES", true))
                : null;

        // --- Separate visible params from internal hidden params ---
        // size_out  allocated internally, discarded after call
        // result    allocated internally, dereferenced and returned
        List<WrapperParam> wparams           = new ArrayList<>();
        List<String>       internalSizeParams = new ArrayList<>();
        boolean            hasInternalResult  = false;

        boolean isStructResult = isStructResultPattern(fn);
        String resultStructClass = isStructResult
                ? structClassName(fn.retCType().replace("const ", "").trim())
                : null;

        List<String> byteInputs = new ArrayList<>();
        for (int i = 0; i < fn.params.size(); i++) {
            ParamDef p = fn.params.get(i);
            if (isStructResult && p.name().equals(RESULT_PARAM)) {
                continue; // hide from signature; the struct below owns the memory
            }
            if (isByteInput(fn.params, i)) {
                // one byte[] stands for the buffer and its length, which is hidden
                wparams.add(new WrapperParam(p.name, "byte[]", p.javaType, false));
                byteInputs.add(p.name);
                i++;
                continue;
            }
            if (isSizeOut(p)) {
                internalSizeParams.add(p.name);
                continue;
            }
            if (isBoolResultPattern && isResultOut(p)) {
                hasInternalResult = true;
                continue; // hide from signature; allocated below
            }
            String wrapperType = mapCTypeToJavaWrapper(p.cType);
            boolean needsConversion = isTemporalCType(p.cType);
            wparams.add(new WrapperParam(p.name, wrapperType, p.javaType, needsConversion));
        }

        // --- Determine wrapper return type ---
        // The wrapper always returns Pointer for the bool+result pattern:
        // callers receive the buffer and read the typed value themselves
        // (.getDouble(0), .getLong(0), etc.), matching existing call sites.
        boolean isByteResult = !isBoolResultPattern && !isStructResult
                && isByteCType(fn.retCType) && internalSizeParams.size() == 1;
        String wrapperReturnType = isBoolResultPattern
                ? "Pointer"
                : isStructResult ? resultStructClass
                : isByteResult ? "byte[]" : mapCTypeToJavaWrapper(fn.retCType);

        // A function taking a timestamp has two forms: the one taking and answering the TimestampTz
        // and the Timestamp of MEOS, which calls MEOS, and the one taking and answering their host
        // types, which casts them and calls the first.
        if (wparams.stream().anyMatch(WrapperParam::needsConversion)) {
            sb.append(generateHostTimeForm(fn, wparams, wrapperReturnType)).append("\n");
            wparams.replaceAll(wp -> wp.needsConversion()
                    ? new WrapperParam(wp.name(), wp.interfaceType(), wp.interfaceType(), false) : wp);
            if (isTemporalCType(fn.retCType) && !isBoolResultPattern) {
                wrapperReturnType = mapCTypeToJava(fn.retCType);
            }
        }

        // A callback MEOS keeps for later calls is held in a static field the wrapper fills
        // before handing it over, so it stays reachable for as long as MEOS can call it.
        List<String> retainedCallbacks = new ArrayList<>();
        for (WrapperParam wp : wparams) {
            if (CALLBACK_TYPES.contains(wp.interfaceType())) {
                String field = retainedCallbackField(fn.name, wp.name());
                retainedCallbacks.add("\t\t" + field + " = " + wp.name() + ";\n");
                sb.append("\t/** The ").append(wp.name()).append(" MEOS holds after ")
                        .append(fn.name).append(", kept reachable while MEOS can call it. */\n");
                sb.append("\tprivate static volatile ").append(wp.interfaceType()).append(" ")
                        .append(field).append(";\n\n");
            }
        }

        // --- Method signature (only visible params) ---
        sb.append("\t@SuppressWarnings(\"unused\")\n");
        sb.append("\tpublic static ").append(wrapperReturnType).append(" ")
                .append(fn.name).append("(")
                .append(buildWrapperParamList(wparams))
                .append(") {\n");

        // MEOS keeps its session timezone, collation cache, PROJ and GEOS contexts and RNGs in
        // thread-local storage, so every thread that reaches the library initialises it for itself.
        sb.append("\t\t").append(GUARD_CALL).append("\n");
        retainedCallbacks.forEach(sb::append);
        // An argument MEOS frees or replaces by its result is no longer Java's to release.
        for (String consumed : consumedOf.getOrDefault(fn.name, List.of())) {
            sb.append("\t\t_disown(").append(consumed).append(");\n");
        }

        // --- Internal allocations ---
        // Determine if we need a Runtime (needed for any Memory.allocateDirect call).
        boolean needsRuntime = !internalSizeParams.isEmpty() || hasInternalResult || isStructResult
                || !byteInputs.isEmpty();

        if (isBoolResultPattern) {
            // Whether MEOS wrote a value through the out-parameter.
            sb.append("\t\tboolean _found;\n");
        }

        if (needsRuntime) {
            sb.append("\t\tRuntime _runtime = Runtime.getSystemRuntime();\n");
        }

        // Allocate the hidden out-parameter buffer, sized from the pointed-to C type:
        //   double* → Double.BYTES, int* → Integer.BYTES, Span* → Long.BYTES, etc.
        if (hasInternalResult) {
            sb.append("\t\tPointer _buffer = Memory.allocateDirect(_runtime, ")
                    .append(resultStrategy.allocExpr()).append(");\n");
        }

        // Back the struct with memory of its own layout and hand MEOS that address.
        if (isStructResult) {
            sb.append("\t\t").append(resultStructClass).append(" _result = new ")
                    .append(resultStructClass).append("(_runtime);\n");
            sb.append("\t\tPointer ").append(RESULT_PARAM)
                    .append(" = jnr.ffi.Struct.getMemory(_result);\n");
        }

        // Allocate hidden size_out pointer(s).
        for (String paramName : internalSizeParams) {
            sb.append("\t\tPointer ").append(paramName)
                    .append(" = Memory.allocateDirect(_runtime, Long.BYTES);\n");
        }

        // Copy each byte[] into native memory MEOS reads during the call.
        for (String paramName : byteInputs) {
            sb.append("\t\tPointer ").append(paramName).append("_buf = Memory.allocateDirect(_runtime, Math.max(1, ")
                    .append(paramName).append(".length));\n");
            sb.append("\t\t").append(paramName).append("_buf.put(0, ").append(paramName).append(", 0, ")
                    .append(paramName).append(".length);\n");
        }

        // --- Build argument list for the interface call ---
        // Hidden params are forwarded by their local name: the out-parameter as `_buffer`.
        StringJoiner args = new StringJoiner(", ");
        for (int i = 0; i < fn.params.size(); i++) {
            ParamDef p = fn.params.get(i);
            if (isByteInput(fn.params, i)) {
                args.add(p.name + "_buf");
                args.add("(long) " + p.name + ".length");
                i++;
            } else if (isBoolResultPattern && isResultOut(p)) {
                args.add("_buffer");
            } else if (isSizeOut(p)) {
                args.add(p.name); // size_out buffer is allocated under its own name
            } else {
                args.add(p.name);
            }
        }

        String partField = "_meos_" + (char) ('a' + partIndex);
        String call = partField + "." + fn.name + "(" + args + ");";

        // A size_out buffer is jnr memory nothing reads after the call, so without a fence it can
        // be collected, and its memory freed, while MEOS is still writing the size into it. The
        // fence keeps it reachable until the call returns, as tools/codegen_jvm.py does for the
        // argument arrays of the NxN kernels.
        StringBuilder fence = new StringBuilder();
        for (String paramName : internalSizeParams) {
            fence.append("\t\tjava.lang.ref.Reference.reachabilityFence(").append(paramName).append(");\n");
        }
        for (String paramName : byteInputs) {
            fence.append("\t\tjava.lang.ref.Reference.reachabilityFence(").append(paramName).append("_buf);\n");
        }
        // A Pointer argument stays reachable until the call returns: once its address is read the
        // JIT may hold it dead, and the cleaner would release the value while MEOS reads it.
        for (WrapperParam wp : wparams) {
            if (wp.interfaceType().equals("Pointer") && wp.wrapperType().equals("Pointer")) {
                fence.append("\t\tjava.lang.ref.Reference.reachabilityFence(").append(wp.name()).append(");\n");
            }
        }
        // MEOS's default error handler, which this call installs, ends the process on an error.
        if (INSTALLS_DEFAULT_ERROR_HANDLER.contains(fn.name)) {
            fence.append("\t\t").append(BINDING_HANDLER_CALL).append("\n");
        }

        // --- Delegate + error check + return ---
        if (isBoolResultPattern) {
            // the same ABI-defined byte, here deciding whether the out-param holds a value
            sb.append("\t\t_found = ").append(call.substring(0, call.length() - 1))
              .append(" != 0;\n").append(fence);

            if (resultStrategy.isPointer()) {
                // pointer result (Span*, STBox*, …):
                // the buffer holds a native address --> dereference to get the actual pointer.
                sb.append("\t\tPointer _value = _buffer.getPointer(0);\n");
                sb.append("\t\tMeosErrorHandler.checkError();\n");
                sb.append("\t\treturn _found ? _value : null;\n");
            } else {
                // Scalar result (double*, TimestampTz*, int*, bool*, …):
                // the buffer holds the value itself, not an address, so it is returned as is
                // and the caller reads the typed value: .getDouble(0), .getLong(0), etc.
                sb.append("\t\tMeosErrorHandler.checkError();\n");
                sb.append("\t\treturn _found ? _buffer : null;\n");
            }
        } else if (isStructResult) {
            // MEOS fills the memory backing _result and returns that same address.
            sb.append("\t\t").append(call).append("\n").append(fence);
            sb.append("\t\tMeosErrorHandler.checkError();\n");
            sb.append("\t\treturn _result;\n");
        } else if (fn.returnType.equals("void")) {
            sb.append("\t\t").append(call).append("\n").append(fence);
            sb.append("\t\tMeosErrorHandler.checkError();\n");
        } else if (isByteResult) {
            // Interface returns Pointer (owned uint8_t*) whose length MEOS wrote into size_out.
            // Copy the bytes, free the native allocation, and return the Java byte[].
            String sizeOut = internalSizeParams.get(0);
            sb.append("\t\tPointer _result = ").append(call).append("\n").append(fence);
            sb.append("\t\tMeosErrorHandler.checkError();\n");
            sb.append("\t\tif (_result == null) return null;\n");
            sb.append("\t\tbyte[] _bytes = new byte[(int) ").append(sizeOut).append(".getLong(0)];\n");
            sb.append("\t\t_result.get(0, _bytes, 0, _bytes.length);\n");
            sb.append("\t\t").append(bufferRelease(fn)).append("(_result);\n");
            sb.append("\t\treturn _bytes;\n");
        } else if (isOwnedCharReturn(fn.retCType)) {
            // Interface returns Pointer (owned char*). Copy the string, free the
            // native allocation, and return the Java String — no leak.
            sb.append("\t\tPointer _result = ").append(call).append("\n").append(fence);
            sb.append("\t\tMeosErrorHandler.checkError();\n");
            sb.append("\t\tif (_result == null) return null;\n");
            // MEOS writes the size of the string it answers, its terminator included, so the
            // string is copied for that size as a byte buffer is (#isByteResult) rather than
            // scanned for its terminator: Pointer.getString costs twice this copy and decode.
            if (internalSizeParams.size() == 1) {
                sb.append("\t\tbyte[] _bytes = new byte[(int) ").append(internalSizeParams.get(0))
                        .append(".getLong(0) - 1];\n");
                sb.append("\t\t_result.get(0, _bytes, 0, _bytes.length);\n");
                sb.append("\t\tString _str = new String(_bytes, java.nio.charset.StandardCharsets.UTF_8);\n");
            } else {
                sb.append("\t\tString _str = _result.getString(0);\n");
            }
            sb.append("\t\t").append(bufferRelease(fn)).append("(_result);\n");
            sb.append("\t\treturn _str;\n");
        } else {
            sb.append("\t\tvar _result = ").append(call).append("\n").append(fence);
            sb.append("\t\tMeosErrorHandler.checkError();\n");

            // Convert long result back to OffsetDateTime/LocalDateTime.
            if (wrapperReturnType.equals("OffsetDateTime")) {
                sb.append("\t\treturn MeosConvert.toOffsetDateTime(_result);\n");
            } else if (wrapperReturnType.equals("LocalDateTime")) {
                sb.append("\t\treturn MeosConvert.toLocalDateTime(_result);\n");
            } else if (wrapperReturnType.equals("boolean") && isBoolReturn(fn.retCType)) {
                // the interface hands back the byte the ABI defines (see the interface emit)
                sb.append("\t\treturn _result != 0;\n");
            } else if (releaseOf.containsKey(fn.name) && wrapperReturnType.equals("Pointer")) {
                // A value the caller owns is released when its Pointer is collected.
                String release = releaseOf.get(fn.name);
                sb.append("\t\treturn _own(_result, ")
                        .append("_a -> " + release + "(Pointer.wrap(Runtime.getSystemRuntime(), _a))");
                for (String kept : keptOf.getOrDefault(fn.name, List.of())) {
                    sb.append(", ").append(kept);
                }
                sb.append(");\n");
            } else {
                sb.append("\t\treturn _result;\n");
            }
        }

        sb.append("\t}\n");
        return sb.toString();
    }

    // ---- Parameter list helpers ---------------------------------------------

    /**
     * Interface-level param list: uses the low-level JNR type (int/long).
     */
    /** Whether the C return type is `bool`, of which the ABI defines only the low byte. */
    private static boolean isBoolReturn(String retCType) {
        return retCType != null && retCType.trim().equals("bool");
    }

    private String buildInterfaceParamList(List<ParamDef> params) {
        if (params.isEmpty()) return "";
        StringJoiner sj = new StringJoiner(", ");
        for (ParamDef p : params) {
            sj.add(p.javaType + " " + p.name);
        }
        return sj.toString();
    }

    /**
     * Wrapper-level param list: uses the user-friendly type (OffsetDateTime etc.).
     */
    private String buildWrapperParamList(List<WrapperParam> params) {
        if (params.isEmpty()) return "";
        StringJoiner sj = new StringJoiner(", ");
        for (WrapperParam p : params) {
            sj.add(p.wrapperType + " " + p.name);
        }
        return sj.toString();
    }

    // -------------------------------------------------------------------------
    // Data classes
    // -------------------------------------------------------------------------

    // retCType field so generateStaticMethod can decide the
    // wrapper return type independently of the interface return type.
    private record FunctionDef(String name, String returnType, String retCType, List<ParamDef> params) {}

    // Added cType field so each param's original C type is
    // available when generating conversion code in the static wrapper; `out` carries the
    // catalog's shape.outParams flag (Doxygen @param[out], cross-checked in MEOS-API).
    private record ParamDef(String name, String javaType, String cType, boolean out) {}

    // New record for wrapper-layer parameter info.
    private record WrapperParam(String name, String wrapperType, String interfaceType, boolean needsConversion) {}

    // One field of a struct the catalog declares: its name and its C type.
    private record StructField(String name, String cType) {}
}