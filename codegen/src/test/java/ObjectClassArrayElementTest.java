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
 * The Java form ObjectClassGenerator gives an array the catalog states ({@code shape.inputArrays})
 * by its element, as #arrayElement reads each element back: a 64-bit integer array is a
 * {@code long[]}, a date array an {@code int[]}, a timestamp array a list of {@code OffsetDateTime},
 * an array of cells the class holds by value a list of those cells, and an array of a tagged struct
 * ({@code struct Disc}) a list of the class holding it, copied at the struct's size. The generator
 * runs over a catalog of five functions, as #ObjectClassMembersTest runs it, so no jar and no
 * libmeos.
 */
class ObjectClassArrayElementTest {

    private static String param(String name, String c, String typedef) {
        return "{\"name\": \"" + name + "\", \"c\": \"" + c + "\", \"canonical\": \"" + c + "\""
                + (typedef == null ? "" : ", \"typedef\": \"" + typedef + "\"") + "}";
    }

    private static String make(String name, String elemC, String elemCanonical, String typedef) {
        return "{\"name\": \"" + name + "\", \"api\": \"public\","
                + " \"returnType\": {\"c\": \"Box *\", \"canonical\": \"Box *\"},"
                + " \"params\": [" + param("values", "const " + elemC + " *", typedef) + ", "
                + param("count", "int", null) + "],"
                + " \"shape\": {\"inputArrays\": [{\"param\": \"values\", \"lengthFrom\": {\"kind\": \"param\","
                + " \"name\": \"count\"}, \"element\": {\"c\": \"" + elemC + "\", \"canonical\": \""
                + elemCanonical + "\"}}]}}";
    }

    private static final String CATALOG = "{\"functions\": ["
            + make("box_make_bigints", "int64", "int64_t", null) + ", "
            + make("box_make_dates", "DateADT", "DateADT", null) + ", "
            + make("box_make_times", "TimestampTz", "TimestampTz", null) + ", "
            + make("box_make_cells", "uint64_t", "uint64_t", "Cell") + ", "
            + make("box_make_discs", "Disc", "struct Disc", null) + ", "
            + "{\"name\": \"cell_level\", \"api\": \"public\", \"returnType\": {\"c\": \"int\", \"canonical\": \"int\"},"
            + " \"params\": [" + param("cell", "uint64_t", "Cell") + "], \"shape\": {}}"
            + "], \"aggregates\": [], \"typeEncodings\": {}, \"enums\": [], \"macros\": [],"
            + " \"structs\": [{\"name\": \"Disc\", \"fields\": [{\"name\": \"xmin\", \"c\": \"double\","
            + " \"canonical\": \"double\"}, {\"name\": \"xmax\", \"c\": \"double\", \"canonical\": \"double\"}]}],"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Box\": {\"parent\": null}, \"Cell\": {\"parent\": null}, \"Disc\": {\"parent\": null}}}},"
            + " \"classes\": {\"Box\": {\"cType\": \"Box\", \"methods\": ["
            + "{\"function\": \"box_make_bigints\", \"ooName\": \"makeBigints\"},"
            + " {\"function\": \"box_make_dates\", \"ooName\": \"makeDates\"},"
            + " {\"function\": \"box_make_times\", \"ooName\": \"makeTimes\"},"
            + " {\"function\": \"box_make_cells\", \"ooName\": \"makeCells\"},"
            + " {\"function\": \"box_make_discs\", \"ooName\": \"makeDiscs\"}]}, \"Disc\": {\"cType\": \"Disc\", \"methods\": []},"
            + " \"Cell\": {\"cType\": \"Cell\", \"byValue\": true, \"methods\": []}}}}";

    private static String box;

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-array-element");
        try {
            ObjectClassGenerator g = new ObjectClassGenerator(new ObjectMapper().readTree(CATALOG));
            g.run(out);
            box = Files.readString(out.resolve("Box.java"));
        } finally {
            try (var stream = Files.walk(out)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    @Test
    void aSixtyFourBitIntegerArrayIsALongArray() {
        assertTrue(box.contains("public static Box makeBigints(long[] values) {"), box);
        assertTrue(box.contains("* Long.BYTES);\n            _values.put(0, values, 0, values.length);"), box);
        assertTrue(box.contains("(values == null ? 0 : values.length)"), box);
    }

    @Test
    void aDateArrayIsAnIntArray() {
        assertTrue(box.contains("public static Box makeDates(int[] values) {"), box);
    }

    @Test
    void aTimestampArrayIsAListOfOffsetDateTimes() {
        assertTrue(box.contains("public static Box makeTimes(java.util.List<java.time.OffsetDateTime> values) {"), box);
        assertTrue(box.contains("functions.MeosConvert.toTimestampTz(functions.MeosConvert.element(values.get(_i)))"), box);
        assertTrue(box.contains("(values == null ? 0 : values.size())"), box);
    }

    @Test
    void anArrayOfCellsIsAListOfTheirRecords() {
        assertTrue(box.contains("public static Box makeCells(java.util.List<Cell> values) {"), box);
        assertTrue(box.contains("_values.putLong((long) _i * Long.BYTES, functions.MeosConvert.element(values.get(_i)).value());"), box);
    }

    @Test
    void anArrayOfATaggedStructIsCopiedAtItsSize() {
        assertTrue(box.contains("public static Box makeDiscs(java.util.List<? extends Disc> values) {"), box);
        assertTrue(box.contains("functions.MeosConvert.element(values.get(_i)).getInner().get(0, _bytes, 0, 16);"), box);
    }
}
