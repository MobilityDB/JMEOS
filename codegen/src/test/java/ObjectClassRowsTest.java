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

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The rows ObjectClassGenerator answers for a function whose SQL signatures state their columns
 * ({@code sqlSignatures[].columns}): a list of records, one a row, or the record of the one row a
 * signature not {@code retSet} answers. A record is named as its SQL type ({@code ret}), each word
 * spelled as the class of that name spells it, else as the SQL function when the type is
 * {@code record}; its fields are the columns, in their order. A member over a class whose
 * signatures name several records goes to the classes below it. The generator runs over a catalog
 * of four functions, as #ObjectClassArrayElementTest runs it, so no jar and no libmeos.
 */
class ObjectClassRowsTest {

    private static String param(String name, String c) {
        return "{\"name\": \"" + name + "\", \"c\": \"" + c + "\", \"canonical\": \"" + c + "\"}";
    }

    private static String col(String name, String type, String from, String extra) {
        return "{\"name\": \"" + name + "\", \"type\": \"" + type + "\", \"from\": \"" + from + "\""
                + (extra == null ? "" : ", " + extra) + "}";
    }

    private static String sig(String arg, String ret, boolean retSet, String sqlName, String... cols) {
        return "{\"args\": [\"" + arg + "\"], \"ret\": \"" + ret + "\""
                + (retSet ? ", \"retSet\": true" : "")
                + (sqlName == null ? "" : ", \"sqlName\": \"" + sqlName + "\"")
                + ", \"columns\": [" + String.join(", ", cols) + "]}";
    }

    private static String fn(String name, String sqlfn, String ret, String elem, String params,
                             String outputArrays, String... sigs) {
        return "{\"name\": \"" + name + "\", \"api\": \"public\", \"sqlfn\": \"" + sqlfn + "\","
                + " \"returnType\": {\"c\": \"" + ret + "\", \"canonical\": \"" + ret + "\"},"
                + " \"params\": [" + params + "],"
                + " \"shape\": {\"arrayReturn\": {\"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                + " \"element\": {\"c\": \"" + elem + "\", \"canonical\": \"" + elem + "\"}}"
                + (outputArrays == null ? "" : ", \"outputArrays\": [{\"param\": \"" + outputArrays + "\"}]")
                + ", \"outParams\": [\"count\"]},"
                + " \"sqlSignatures\": [" + String.join(", ", sigs) + "]}";
    }

    private static final String SEQ = param("seq", "const Seq *");
    private static final String COUNT = param("count", "int *");

    private static final String CATALOG = "{\"functions\": ["
            + fn("seq_unnest", "unnest", "Span **", "Span *", SEQ + ", " + param("values", "int32_t **") + ", " + COUNT,
                 "values",
                 sig("iseq", "int_span", true, null, col("value", "integer", "values", null), col("time", "span", "return", null)),
                 sig("fseq", "float_span", true, null, col("value", "integer", "values", null), col("time", "span", "return", null)))
            + ", " + fn("seq_pairs", "pairs", "Pair *", "Pair", SEQ + ", " + COUNT, null,
                 sig("iseq", "record", true, "pairs", col("i", "integer", "return", "\"field\": \"i\""), col("j", "integer", "return", "\"field\": \"j\"")),
                 sig("fseq", "record", true, "pairs", col("i", "integer", "return", "\"field\": \"i\""), col("j", "integer", "return", "\"field\": \"j\"")))
            + ", " + fn("seq_tiles", "tiles", "Span **", "Span *", SEQ + ", " + COUNT, null,
                 sig("iseq", "index_span", true, null, col("index", "integer", "ordinal", null), col("tile", "span", "return", null)),
                 sig("fseq", "index_span", true, null, col("index", "integer", "ordinal", null), col("tile", "span", "return", null)))
            + ", " + fn("span_quad", "quad", "double *", "double", param("s", "const Span *") + ", " + COUNT, null,
                 sig("span", "quad", false, null, col("Lower_W", "float", "return", "\"element\": 0"), col("upper", "float", "return", "\"element\": 1")))
            + "], \"aggregates\": [], \"typeEncodings\": {}, \"enums\": [], \"macros\": [],"
            + " \"structs\": [{\"name\": \"Pair\", \"sizeBytes\": 8, \"fields\": ["
            + "{\"name\": \"i\", \"canonical\": \"int\", \"offset_bits\": 0},"
            + " {\"name\": \"j\", \"canonical\": \"int\", \"offset_bits\": 32}]}],"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Seq\": {\"parent\": null}, \"ISeq\": {\"parent\": \"Seq\", \"temptype\": \"T_ISEQ\"},"
            + " \"FSeq\": {\"parent\": \"Seq\", \"temptype\": \"T_FSEQ\"},"
            + " \"Span\": {\"parent\": null, \"temptype\": \"T_SPAN\"}}}},"
            + " \"classes\": {\"Seq\": {\"cType\": \"Seq\", \"methods\": ["
            + "{\"function\": \"seq_unnest\", \"ooName\": \"unnest\"},"
            + " {\"function\": \"seq_pairs\", \"ooName\": \"pairs\"},"
            + " {\"function\": \"seq_tiles\", \"ooName\": \"tiles\"}]},"
            + " \"ISeq\": {\"cType\": \"Seq\", \"methods\": []}, \"FSeq\": {\"cType\": \"Seq\", \"methods\": []},"
            + " \"Span\": {\"cType\": \"Span\", \"methods\": [{\"function\": \"span_quad\", \"ooName\": \"quad\"}]}}}}";

    private static final java.util.Map<String, String> SRC = new java.util.HashMap<>();

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-rows");
        try {
            new ObjectClassGenerator(new ObjectMapper().readTree(CATALOG)).run(out);
            try (var files = Files.list(out)) {
                for (Path p : files.toList()) {
                    SRC.put(p.getFileName().toString().replace(".java", ""), Files.readString(p));
                }
            }
        } finally {
            try (var stream = Files.walk(out)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    @Test
    void aRowIsARecordOfItsColumnsNamedAsItsType() {
        assertTrue(SRC.get("IntSpan").contains("public record IntSpan(int value, Span time) {"), SRC.get("IntSpan"));
        assertTrue(SRC.get("IntSpan").contains("A row of {@code int_span}"), SRC.get("IntSpan"));
    }

    @Test
    void aMemberWhoseSignaturesNameSeveralRecordsGoesToTheClassesBelow() {
        assertFalse(SRC.get("Seq").contains(" unnest()"), SRC.get("Seq"));
        assertTrue(SRC.get("ISeq").contains("public java.util.List<IntSpan> unnest() {"), SRC.get("ISeq"));
        assertTrue(SRC.get("FSeq").contains("public java.util.List<FloatSpan> unnest() {"), SRC.get("FSeq"));
    }

    @Test
    void anOutputArrayColumnIsReadBesideTheAnswerAndFreed() {
        String s = SRC.get("ISeq");
        assertTrue(s.contains("Pointer _avalues = _values.getPointer(0);"), s);
        assertTrue(s.contains("int _c0 = _avalues.getInt((long) _i * Integer.BYTES);"), s);
        assertTrue(s.contains("_out.add(new IntSpan(_c0, _c1));"), s);
        assertTrue(s.contains("functions.GeneratedFunctions.release(_avalues);"), s);
    }

    @Test
    void aRecordRowTakesTheNameOfItsSqlFunctionAndReadsTheFieldsOfItsStruct() {
        assertTrue(SRC.get("Pairs").contains("public record Pairs(int i, int j) {"), SRC.get("Pairs"));
        String s = SRC.get("Seq");
        assertTrue(s.contains("public java.util.List<Pairs> pairs() {"), s);
        assertTrue(s.contains("int _c1 = _r.getInt((long) _i * 8 + 4);"), s);
    }

    @Test
    void anOrdinalColumnIsTheRowNumberFromOne() {
        assertTrue(SRC.get("IndexSpan").contains("public record IndexSpan(int index, Span tile) {"), SRC.get("IndexSpan"));
        assertTrue(SRC.get("Seq").contains("int _c0 = _i + 1;"), SRC.get("Seq"));
    }

    @Test
    void aSignatureOfOneRowAnswersOneRecordWithFieldsInTheJavaIdiom() {
        assertTrue(SRC.get("Quad").contains("public record Quad(double lowerW, double upper) {"), SRC.get("Quad"));
        String s = SRC.get("Span");
        assertTrue(s.contains("public Quad quad() {"), s);
        assertTrue(s.contains("double _c1 = _r.getDouble((long) 1 * Double.BYTES);"), s);
    }
}
