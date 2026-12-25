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
 * The overloads ObjectClassGenerator gives members that the classes of their C types would give one
 * Java signature: each takes the class its SQL signatures state, so the compiler tells the MEOS
 * functions apart, as an overloading binding gives one overload per MEOS function with its operand
 * types. The generator runs over a catalog of four classes, as #ObjectClassMembersTest runs it over
 * two, so no jar and no libmeos: Box has two members over one C signature, (Box *, Thing *), whose
 * SQL signatures take a thinga and a thingb, and a third member over that C signature alone, which
 * keeps the class of the C type. Thing holds the C type, ThingA and ThingB are below it.
 */
class ObjectClassOverloadTest {

    private static String slot(String c) {
        return "{\"c\": \"" + c + "\", \"canonical\": \"" + c + "\"}";
    }

    private static String param(String name, String c) {
        return "{\"name\": \"" + name + "\", \"c\": \"" + c + "\", \"canonical\": \"" + c + "\"}";
    }

    private static String fn(String name, String sqlArg) {
        return "{\"name\": \"" + name + "\", \"api\": \"public\", \"returnType\": " + slot("bool")
                + ", \"params\": [" + param("box", "const struct Box *") + ", "
                + param("thing", "const struct Thing *") + "], \"shape\": {},"
                + " \"sqlSignatures\": [{\"args\": [\"box\", \"" + sqlArg + "\"], \"ret\": \"boolean\"}]}";
    }

    private static String node(String parent, String temptype) {
        return "{\"parent\": " + (parent == null ? "null" : "\"" + parent + "\"")
                + (temptype == null ? "" : ", \"temptype\": \"" + temptype + "\"") + "}";
    }

    private static final String CATALOG = "{\"functions\": ["
            + fn("touches_box_thinga", "thinga") + ", "
            + fn("touches_box_thingb", "thingb") + ", "
            + fn("near_box_thinga", "thinga")
            + "], \"aggregates\": [], \"typeEncodings\": {}, \"enums\": [], \"macros\": [], \"structs\": [],"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Box\": " + node(null, "T_BOX") + ", \"Thing\": " + node(null, null) + ","
            + " \"ThingA\": " + node("Thing", "T_THINGA") + ", \"ThingB\": " + node("Thing", "T_THINGB") + "}}},"
            + " \"classes\": {\"Box\": {\"cType\": \"Box\", \"methods\": ["
            + "{\"function\": \"touches_box_thinga\", \"ooName\": \"touches\"},"
            + " {\"function\": \"touches_box_thingb\", \"ooName\": \"touches\"},"
            + " {\"function\": \"near_box_thinga\", \"ooName\": \"near\"}]},"
            + " \"Thing\": {\"cType\": \"Thing\", \"methods\": []},"
            + " \"ThingA\": {\"cType\": \"Thing\", \"methods\": []},"
            + " \"ThingB\": {\"cType\": \"Thing\", \"methods\": []}}}}";

    private static String box;

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-overload");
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
    void membersOfOneJavaSignatureTakeTheClassesOfTheirSqlSignatures() {
        assertTrue(box.contains("public boolean touches(ThingA thing) {"), box);
        assertTrue(box.contains("GeneratedFunctions.touches_box_thinga(getInner(), thing.getInner())"), box);
        assertTrue(box.contains("public boolean touches(ThingB thing) {"), box);
        assertTrue(box.contains("GeneratedFunctions.touches_box_thingb(getInner(), thing.getInner())"), box);
        assertFalse(box.contains("touches(Thing thing)"), box);
    }

    @Test
    void aMemberOfItsOwnJavaSignatureKeepsTheClassOfItsCType() {
        assertTrue(box.contains("public boolean near(Thing thing) {"), box);
    }
}
