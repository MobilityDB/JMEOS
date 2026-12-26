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
 * An enum the catalog gives two functions reading and writing its values as text
 * ({@code enums[].text}) crosses the object layer as that text, an argument through the first and an
 * answer through the second, as SQL writes it; an enum with no such pair crosses as its
 * {@code int}. The generator runs over a catalog of three functions, as #ObjectClassFilledValueTest
 * runs it, so no jar and no libmeos.
 */
class ObjectClassEnumTextTest {

    private static String type(String c) {
        return "{\"c\": \"" + c + "\", \"canonical\": \"" + c + "\"}";
    }

    private static String function(String name, String answer, String argument) {
        return "{\"name\": \"" + name + "\", \"api\": \"public\", \"returnType\": " + type(answer) + ","
                + " \"params\": [{\"name\": \"line\", \"c\": \"const Line *\", \"canonical\": \"const struct Line *\"}"
                + (argument == null ? "" : ", {\"name\": \"how\", \"c\": \"" + argument + "\", \"canonical\": \""
                        + argument + "\"}") + "], \"shape\": {}}";
    }

    private static final String CATALOG = "{\"functions\": ["
            + function("line_draw", "int", "Style") + ", "
            + function("line_style", "Style", null) + ", "
            + function("line_mark", "int", "Mark")
            + "], \"aggregates\": [], \"typeEncodings\": {}, \"macros\": [], \"structs\": [],"
            + " \"enums\": [{\"name\": \"Style\", \"values\": [], \"text\": {\"name\": \"style_name\","
            + " \"fromString\": \"style_from_string\"}}, {\"name\": \"Mark\", \"values\": []}],"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Line\": {\"parent\": null}}}}, \"classes\": {\"Line\": {\"cType\": \"Line\", \"methods\": ["
            + "{\"function\": \"line_draw\", \"ooName\": \"draw\"},"
            + " {\"function\": \"line_style\", \"ooName\": \"style\"},"
            + " {\"function\": \"line_mark\", \"ooName\": \"mark\"}]}}}}";

    private static String line;

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-enum-text");
        try {
            ObjectClassGenerator g = new ObjectClassGenerator(new ObjectMapper().readTree(CATALOG));
            g.run(out);
            line = Files.readString(out.resolve("Line.java"));
        } finally {
            try (var stream = Files.walk(out)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    @Test
    void anArgumentIsReadFromItsText() {
        assertTrue(line.contains("public int draw(String how) {"), line);
        assertTrue(line.contains("line_draw(getInner(), GeneratedFunctions.style_from_string(how))"), line);
    }

    @Test
    void anAnswerIsWrittenAsItsText() {
        assertTrue(line.contains("public String style() {"), line);
        assertTrue(line.contains("GeneratedFunctions.style_name(GeneratedFunctions.line_style(getInner()))"), line);
    }

    @Test
    void anEnumOfNoTextIsItsInt() {
        assertTrue(line.contains("public int mark(int how) {"), line);
    }
}
