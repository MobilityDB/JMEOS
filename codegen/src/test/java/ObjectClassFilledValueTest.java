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
 * What ObjectClassGenerator makes of an out-parameter ({@code shape.outParams}) by its type: a
 * pointer to a value of a class ({@code Bag *found}) is the value the caller hands over for the call
 * to fill, an argument of that class beside the answer, while a pointer the call writes a scalar
 * through ({@code double *radius}) is an answer, which defers the member unless the object model
 * states the record holding it (#ObjectClassRecordTest). The generator runs over a catalog of three functions, as #ObjectClassArrayElementTest
 * runs it, so no jar and no libmeos.
 */
class ObjectClassFilledValueTest {

    private static String param(String name, String c) {
        return "{\"name\": \"" + name + "\", \"c\": \"" + c + "\", \"canonical\": \"" + c + "\"}";
    }

    private static String function(String name, String out, String... params) {
        return "{\"name\": \"" + name + "\", \"api\": \"public\","
                + " \"returnType\": {\"c\": \"int\", \"canonical\": \"int\"},"
                + " \"params\": [" + String.join(", ", params) + "],"
                + " \"shape\": {\"outParams\": [\"" + out + "\"]}}";
    }

    private static final String CATALOG = "{\"functions\": ["
            + function("tree_search", "found", param("tree", "const struct Tree *"), param("level", "int"),
                    param("found", "struct Bag *")) + ", "
            + function("tree_radius", "radius", param("tree", "const struct Tree *"), param("radius", "double *")) + ", "
            + function("tree_bags", "bags", param("tree", "const struct Tree *"), param("bags", "struct Bag **"))
            + "], \"aggregates\": [], \"typeEncodings\": {}, \"enums\": [], \"macros\": [], \"structs\": [],"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Tree\": {\"parent\": null}, \"Bag\": {\"parent\": null}}}},"
            + " \"classes\": {\"Tree\": {\"cType\": \"Tree\", \"methods\": ["
            + "{\"function\": \"tree_search\", \"ooName\": \"search\"},"
            + " {\"function\": \"tree_radius\", \"ooName\": \"radius\"},"
            + " {\"function\": \"tree_bags\", \"ooName\": \"bags\"}]},"
            + " \"Bag\": {\"cType\": \"Bag\", \"methods\": []}}}}";

    private static String tree;

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-filled-value");
        try {
            ObjectClassGenerator g = new ObjectClassGenerator(new ObjectMapper().readTree(CATALOG));
            g.run(out);
            tree = Files.readString(out.resolve("Tree.java"));
        } finally {
            try (var stream = Files.walk(out)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    @Test
    void aValueOfAClassTheCallFillsIsAnArgument() {
        assertTrue(tree.contains("public int search(int level, Bag found) {"), tree);
        assertTrue(tree.contains("GeneratedFunctions.tree_search(getInner(), level, found.getInner())"), tree);
    }

    @Test
    void aScalarTheCallWritesIsNoArgument() {
        assertFalse(tree.contains("radius("), tree);
    }

    @Test
    void anAddressTheCallWritesIsNoArgument() {
        assertFalse(tree.contains("bags("), tree);
    }
}
