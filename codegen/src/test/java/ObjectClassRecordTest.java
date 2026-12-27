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
 * What ObjectClassGenerator makes of a member the object model states a record for
 * ({@code record} of the member, {@code objectModel.records}): a record of the name, the fields and
 * the doc the catalog states, each field read from the out-parameter it names or from the
 * function's own answer. The generator runs over a catalog of two functions, as
 * #ObjectClassFilledValueTest runs it, so no jar and no libmeos.
 */
class ObjectClassRecordTest {

    private static String slot(String name, String c) {
        return "{\"name\": \"" + name + "\", \"c\": \"" + c + "\", \"canonical\": \"" + c + "\"}";
    }

    private static String function(String name, String ret, String outs, String... params) {
        return "{\"name\": \"" + name + "\", \"api\": \"public\","
                + " \"returnType\": {\"c\": \"" + ret + "\", \"canonical\": \"" + ret + "\"},"
                + " \"params\": [" + String.join(", ", params) + "],"
                + " \"shape\": {\"outParams\": [" + outs + "]}}";
    }

    private static final String CATALOG = "{\"functions\": ["
            + function("walk_step", "bool", "\"key_out\", \"cost_out\"", slot("walk", "struct Walk *"),
                    slot("key_out", "int64_t *"), slot("cost_out", "double *")) + ", "
            + function("walk_hub", "struct Walk *", "\"reach\"", slot("walk", "const struct Walk *"),
                    slot("reach", "double *"))
            + "], \"aggregates\": [], \"typeEncodings\": {}, \"enums\": [], \"macros\": [], \"structs\": [],"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Walk\": {\"parent\": null}}}},"
            + " \"records\": {\"Step\": {\"doc\": \"A step of a walk.\", \"fields\": ["
            + slot("key", "int64_t") + ", " + slot("cost", "double") + "]},"
            + " \"Hub\": {\"doc\": \"The hub of a walk.\", \"fields\": ["
            + slot("middle", "struct Walk *") + ", " + slot("reach", "double") + "]}},"
            + " \"classes\": {\"Walk\": {\"cType\": \"Walk\", \"methods\": ["
            + "{\"function\": \"walk_step\", \"ooName\": \"step\", \"record\": {\"name\": \"Step\", \"fields\": ["
            + "{\"name\": \"key\", \"param\": \"key_out\"}, {\"name\": \"cost\", \"param\": \"cost_out\"}]}},"
            + " {\"function\": \"walk_hub\", \"ooName\": \"hub\", \"record\": {\"name\": \"Hub\", \"fields\": ["
            + "{\"name\": \"middle\", \"result\": true}, {\"name\": \"reach\", \"param\": \"reach\"}]}}]}}}}";

    private static String walk;
    private static String step;
    private static String hub;

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-record");
        try {
            new ObjectClassGenerator(new ObjectMapper().readTree(CATALOG)).run(out);
            walk = Files.readString(out.resolve("Walk.java"));
            step = Files.readString(out.resolve("Step.java"));
            hub = Files.readString(out.resolve("Hub.java"));
        } finally {
            try (var stream = Files.walk(out)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    @Test
    void aRecordHasTheNameTheFieldsAndTheDocOfTheCatalog() {
        assertTrue(step.contains("public record Step(long key, double cost) {"), step);
        assertTrue(step.contains(" * A step of a walk."), step);
        assertTrue(hub.contains("public record Hub(Walk middle, double reach) {"), hub);
    }

    @Test
    void aFunctionFindingNoRecordAnswersNull() {
        assertTrue(walk.contains("public Step step() {"), walk);
        assertTrue(walk.contains("if (!GeneratedFunctions.walk_step(getInner(), _key_out, _cost_out)) {\n"
                + "            return null;"), walk);
    }

    @Test
    void aFieldIsTheAnswerOfTheFunctionBesideTheValueItWrites() {
        assertTrue(walk.contains("public Hub hub() {"), walk);
        assertTrue(walk.contains("Pointer _r = GeneratedFunctions.walk_hub(getInner(), _reach);"), walk);
        assertTrue(walk.contains("Walk _c0 = new Walk(_r);"), walk);
        assertTrue(walk.contains("return new Hub(_c0, _c1);"), walk);
    }
}
