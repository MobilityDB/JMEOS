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
 * Arrays the catalog states of one count ({@code shape.inputArrays} naming one {@code lengthFrom})
 * are compared before the call, which reads them in step up to the length of the first; one the
 * catalog marks nullable is compared where it is given, and an array alone under its count is not
 * compared. The generator runs over a catalog of two functions, as #ObjectClassMembersTest runs
 * it, so no jar and no libmeos.
 */
class ObjectClassParallelArrayTest {

    private static String param(String name, String c) {
        return "{\"name\": \"" + name + "\", \"c\": \"" + c + "\", \"canonical\": \"" + c + "\"}";
    }

    private static String array(String name, String elem) {
        return "{\"param\": \"" + name + "\", \"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                + " \"element\": {\"c\": \"" + elem + "\", \"canonical\": \"" + elem + "\"}}";
    }

    private static final String CATALOG = "{\"functions\": ["
            + "{\"name\": \"box_make\", \"api\": \"public\", \"returnType\": {\"c\": \"Box *\","
            + " \"canonical\": \"Box *\"}, \"params\": [" + param("xs", "const double *") + ", "
            + param("times", "const TimestampTz *") + ", " + param("zs", "const double *") + ", "
            + param("count", "int") + "], \"shape\": {\"nullable\": [\"zs\"], \"inputArrays\": ["
            + array("xs", "double") + ", " + array("times", "TimestampTz") + ", " + array("zs", "double") + "]}}, "
            + "{\"name\": \"box_of\", \"api\": \"public\", \"returnType\": {\"c\": \"Box *\","
            + " \"canonical\": \"Box *\"}, \"params\": [" + param("xs", "const double *") + ", "
            + param("count", "int") + "], \"shape\": {\"inputArrays\": [" + array("xs", "double") + "]}}"
            + "], \"aggregates\": [], \"typeEncodings\": {}, \"enums\": [], \"macros\": [], \"structs\": [],"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Box\": {\"parent\": null}}}}, \"classes\": {\"Box\": {\"cType\": \"Box\", \"methods\": ["
            + "{\"function\": \"box_make\", \"ooName\": \"make\"},"
            + " {\"function\": \"box_of\", \"ooName\": \"of\"}]}}}}";

    private static String box;

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-parallel-array");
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
    void arraysOfOneCountAreComparedBeforeTheCall() {
        int check = box.indexOf("if ((times == null ? 0 : times.size()) != (xs == null ? 0 : xs.length)");
        assertTrue(check > 0, box);
        assertTrue(box.contains("xs, times and zs are read in step, so they hold the same number of elements."), box);
        assertTrue(check < box.indexOf("allocateDirect", box.indexOf(" make(")), box);
    }

    @Test
    void anArrayThatMayBeAbsentIsComparedWhereItIsGiven() {
        assertTrue(box.contains("|| zs != null && (zs == null ? 0 : zs.length) != (xs == null ? 0 : xs.length)"), box);
    }

    @Test
    void anArrayAloneUnderItsCountIsNotCompared() {
        String of = box.substring(box.indexOf(" of("));
        assertTrue(of.contains("(xs == null ? 0 : xs.length)"), of);
        assertEquals(box.indexOf("read in step"), box.lastIndexOf("read in step"), box);
    }
}
