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
 * The name ObjectClassGenerator gives a reader or a writer the object model names by its role
 * ({@code in}, {@code out}, {@code hexIn}, {@code hexOut}): the portable name of the format the
 * catalog's typeEncodings gives its function, and no member where it serves none. The generator
 * runs over a catalog of two classes, as #ObjectClassStructValueTest runs it, so no jar and no
 * libmeos: Shape, whose functions serve a format, and Wire, whose functions serve none.
 */
class ObjectClassPortableNameTest {

    private static String slot(String c) {
        return "\"cType\": \"" + c + "\", \"c\": \"" + c + "\", \"canonical\": \"" + c + "\"";
    }

    private static String function(String name, String ret, String param, String c) {
        return "{\"name\": \"" + name + "\", \"api\": \"public\", \"returnType\": {" + slot(ret) + "},"
                + " \"params\": [{\"name\": \"" + param + "\", " + slot(c) + "}], \"shape\": {}}";
    }

    private static final String CATALOG = "{\"functions\": ["
            + function("shape_in", "Shape *", "str", "const char *") + ", "
            + function("shape_out", "char *", "s", "const Shape *") + ", "
            + function("shape_hex_out", "char *", "s", "const Shape *") + ", "
            + function("shape_as_wkb", "char *", "s", "const Shape *") + ", "
            + function("wire_in", "Wire *", "str", "const char *") + ", "
            + function("wire_out", "char *", "w", "const Wire *") + ", "
            + function("wire_flip", "Wire *", "w", "const Wire *")
            + "], \"aggregates\": [], \"enums\": [], \"macros\": [], \"structs\": [],"
            + " \"typeEncodings\": {\"Shape\": {\"encodings\": [\"text\", \"ewkt\"],"
            + " \"decoders\": {\"ewkt\": \"shape_in\", \"text\": \"shape_in\"},"
            + " \"encoders\": {\"text\": \"shape_out\", \"wkb\": \"shape_as_wkb\"},"
            + " \"writers\": {\"ewkt\": {\"shape\": \"shape_hex_out\"}}}},"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Shape\": {\"parent\": null}, \"Wire\": {\"parent\": null}}}}, \"classes\": {"
            + "\"Shape\": {\"cType\": \"Shape\", \"methods\": ["
            + "{\"function\": \"shape_in\", \"ooName\": \"in\"},"
            + " {\"function\": \"shape_out\", \"ooName\": \"out\"},"
            + " {\"function\": \"shape_hex_out\", \"ooName\": \"hexOut\"},"
            + " {\"function\": \"shape_as_wkb\", \"ooName\": \"out\"}]},"
            + " \"Wire\": {\"cType\": \"Wire\", \"methods\": ["
            + "{\"function\": \"wire_in\", \"ooName\": \"in\"},"
            + " {\"function\": \"wire_out\", \"ooName\": \"out\"},"
            + " {\"function\": \"wire_flip\", \"ooName\": \"flip\"}]}}}}";

    private static String shape;
    private static String wire;

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-portable-name");
        try {
            new ObjectClassGenerator(new ObjectMapper().readTree(CATALOG)).run(out);
            shape = Files.readString(out.resolve("Shape.java"));
            wire = Files.readString(out.resolve("Wire.java"));
        } finally {
            try (var stream = Files.walk(out)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    /** A function serving the text and the EWKT takes the name of the text, the first format. */
    @Test
    void aReaderAndAWriterTakeTheNameOfTheirFormat() {
        assertTrue(shape.contains("public static Shape fromText(String str) {"), shape);
        assertTrue(shape.contains("public String asText() {"), shape);
        assertTrue(shape.contains("public String asEWKT() {"), shape);
        assertTrue(shape.contains("public String asBinary() {"), shape);
        assertTrue(shape.contains("return asText();"), shape);
    }

    /** The text of a class with no encoding stays reachable through toString, as MEOS.NET's Text. */
    @Test
    void aReaderAndAWriterOfNoFormatLeaveTheClass() {
        assertTrue(wire.contains("flip()"), wire);
        assertFalse(wire.contains("wire_in"), wire);
        assertTrue(wire.contains("public String toString() {\n        return GeneratedFunctions.wire_out(getInner());"), wire);
        assertEquals(wire.indexOf("wire_out"), wire.lastIndexOf("wire_out"), wire);
    }

    @Test
    void noMemberIsNamedByItsRole() {
        for (String source : new String[] {shape, wire}) {
            assertFalse(source.matches("(?s).*public [^\\n]*\\b(in|out|hexIn|hexOut)\\(.*"), source);
        }
    }
}
