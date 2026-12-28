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
 * What ObjectClassGenerator makes of a struct the catalog lays out and no class holds: a record of
 * its fields, read and written at the offsets stated ({@code offset_bits}, {@code sizeBytes}),
 * which a member answers, takes, or takes a list of. A struct with a field that is neither a scalar
 * nor a text defers the member. A class the catalog states MEOS keeps ({@code ownership} borrowed)
 * is answered by no member. The generator runs over a catalog of six functions, as
 * #ObjectClassArrayElementTest runs it, so no jar and no libmeos.
 */
class ObjectClassStructValueTest {

    private static String slot(String c, String canonical) {
        return "\"cType\": \"" + c + "\", \"c\": \"" + c + "\", \"canonical\": \"" + canonical + "\"";
    }

    private static String field(String name, String c, int bits) {
        return "{\"name\": \"" + name + "\", " + slot(c, c) + ", \"offset_bits\": " + bits + "}";
    }

    private static String function(String name, String ret, String ownership, String shape, String... params) {
        return "{\"name\": \"" + name + "\", \"api\": \"public\", \"returnType\": {" + slot(ret, ret) + "},"
                + ownership + " \"params\": [" + String.join(", ", params) + "], \"shape\": " + shape + "}";
    }

    private static String param(String name, String c) {
        return "{\"name\": \"" + name + "\", " + slot(c, c) + "}";
    }

    private static final String CATALOG = "{\"functions\": ["
            + function("tree_extent", "Extent *", " \"ownership\": \"caller\",", "{}", param("t", "const Tree *")) + ", "
            + function("tree_grow", "int", "", "{}", param("t", "const Tree *"), param("by", "const Extent *")) + ", "
            + function("tree_cover", "int", "", "{\"inputArrays\": [{\"param\": \"parts\", \"lengthFrom\":"
                    + " {\"kind\": \"param\", \"name\": \"n\"}, \"element\": {" + slot("Extent", "Extent") + "}}]}",
                    param("t", "const Tree *"), param("parts", "const Extent *"), param("n", "int")) + ", "
            + function("tree_state", "State *", " \"ownership\": \"caller\",", "{}", param("t", "const Tree *")) + ", "
            + function("tree_copy", "Tree *", " \"ownership\": \"caller\",", "{}", param("t", "const Tree *")) + ", "
            + function("tree_cached", "Tree *", " \"ownership\": \"borrowed\",", "{}", param("id", "int"))
            + "], \"aggregates\": [], \"typeEncodings\": {}, \"enums\": [], \"macros\": [], \"structs\": ["
            + "{\"name\": \"Extent\", \"sizeBytes\": 24, \"fields\": [" + field("flags", "uint16_t", 0) + ", "
            + field("x_min", "double", 64) + ", " + field("label", "const char *", 128) + "]},"
            + " {\"name\": \"State\", \"sizeBytes\": 8, \"fields\": [" + field("next", "void *", 0) + "]}],"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Tree\": {\"parent\": null}}}}, \"classes\": {\"Tree\": {\"cType\": \"Tree\", \"methods\": ["
            + "{\"function\": \"tree_extent\", \"ooName\": \"extent\"},"
            + " {\"function\": \"tree_grow\", \"ooName\": \"grow\"},"
            + " {\"function\": \"tree_cover\", \"ooName\": \"cover\"},"
            + " {\"function\": \"tree_state\", \"ooName\": \"state\"},"
            + " {\"function\": \"tree_copy\", \"ooName\": \"copy\"},"
            + " {\"function\": \"tree_cached\", \"ooName\": \"cached\"}]}}}}";

    private static String tree;
    private static String extent;
    private static boolean state;

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-struct-value");
        try {
            ObjectClassGenerator g = new ObjectClassGenerator(new ObjectMapper().readTree(CATALOG));
            g.run(out);
            tree = Files.readString(out.resolve("Tree.java"));
            extent = Files.readString(out.resolve("Extent.java"));
            state = Files.exists(out.resolve("State.java"));
        } finally {
            try (var stream = Files.walk(out)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    @Test
    void theRecordHasTheFieldsAtTheirOffsets() {
        assertTrue(extent.contains("public record Extent(int flags, double xMin, String label) {"), extent);
        assertTrue(extent.contains("_p.getShort(0) & 0xFFFF"), extent);
        assertTrue(extent.contains("_b.putDouble(_at + 8, _e.xMin());"), extent);
        assertTrue(extent.contains("_at += 24;"), extent);
        assertTrue(extent.contains("requireNonNull(label"), extent);
    }

    @Test
    void anAnswerIsCopiedOutAndReleased() {
        assertTrue(tree.contains("public Extent extent() {"), tree);
        assertTrue(tree.contains("Extent _out = Extent.read(_r);\n        functions.GeneratedFunctions.release(_r);"), tree);
    }

    @Test
    void anArgumentAndAnArrayCrossAsRecords() {
        assertTrue(tree.contains("public int grow(Extent by) {"), tree);
        assertTrue(tree.contains("public int cover(java.util.List<Extent> parts) {"), tree);
        assertTrue(tree.contains("GeneratedFunctions.tree_cover(getInner(), _parts, (parts == null ? 0 : parts.size()))"), tree);
    }

    /** The member is left out, as #aStructWithAnAddressIsNoRecord leaves out its own. */
    @Test
    void aClassMeosKeepsIsAnsweredByNoMember() {
        assertTrue(tree.contains("copy()"), tree);
        assertFalse(tree.contains("tree_cached"), tree);
    }

    @Test
    void aStructWithAnAddressIsNoRecord() {
        assertFalse(state);
        assertFalse(tree.contains("state()"), tree);
    }
}
