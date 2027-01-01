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
import org.junit.jupiter.api.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A structure with no SQL type, which a SQL signature holds as a bytea, on the Flink and Spark
 * surfaces of tools/codegen_jvm.py: the statistics spanStats builds are read by the function the
 * catalog states for the parameter (params[].bytes), freed by its own function, and a structure
 * the function answers is written and freed by those of its result (returnType.bytes). An enum
 * crosses as the text its reader takes (enums[].text). The generator runs over a catalog of
 * three functions, as JvmReturnedRowTest runs it, so no jar and no libmeos.
 */
class JvmByteFormTest {

    private static final Path TOOLS = Path.of("..", "tools").toAbsolutePath().normalize();

    /** A parameter of a structure the form, if any, reads from its bytes. */
    private static String stats(String form) {
        return "{\"name\": \"stats\", \"cType\": \"const Stats *\", \"canonical\": \"const struct Stats *\"" + form + "}";
    }

    private static final String IN = ", \"bytes\": {\"decoder\": \"stats_deserialize\", \"free\": \"stats_free\"}";

    private static String fn(String name, String ret, String form, String params, String args, String sret) {
        return "{\"name\": \"" + name + "\", \"file\": \"meos.h\", \"api\": \"public\", \"sqlfn\": \"" + name + "\","
            + " \"returnType\": {\"c\": \"" + ret + "\", \"canonical\": \"" + ret + "\"" + form + "},"
            + " \"params\": [" + params + "], \"shape\": {},"
            + " \"sqlSignatures\": [{\"args\": [" + args + "], \"ret\": \"" + sret + "\"}]}";
    }

    private static final String CATALOG = "{\"functions\": ["
        // span_stats_sel: the bytes of the statistics and the name of an operator
        + fn("sel", "double", "", stats(IN) + ", {\"name\": \"oper\", \"cType\": \"Oper\", \"canonical\": \"Oper\"}",
            "\"bytea\", \"text\"", "float") + ", "
        // temporal_stats_time: statistics read from bytes and answered as bytes
        + fn("part", "struct Part *", ", \"bytes\": {\"encoder\": \"part_serialize\", \"free\": \"part_free\"}",
            stats(IN), "\"bytea\"", "bytea") + ", "
        // A structure whose bytes the catalog does not state
        + fn("unstated", "double", "", stats(""), "\"bytea\"", "float")
        + "], \"sqlTypes\": {}, \"typeEncodings\": {}, \"structs\": [], \"objectModel\": {\"classes\": {}},"
        + " \"enums\": [{\"name\": \"Oper\", \"values\": [], \"text\": {\"name\": \"oper_name\", \"fromString\": \"oper_from_string\"}}],"
        + " \"macros\": []}";

    private static String sig(String name, String ret, String... args) {
        return "\"" + name + "\": {\"ret\": \"" + ret + "\", \"arg_types\": ["
            + (args.length == 0 ? "" : "\"" + String.join("\", \"", args) + "\"") + "]}";
    }

    private static final String P = "jnr.ffi.Pointer";
    private static final String JAR = "{" + String.join(", ",
        sig("sel", "double", P, "int"), sig("part", P, P), sig("unstated", "double", P),
        sig("stats_deserialize", P, "byte[]"), sig("stats_free", "void", P),
        sig("part_serialize", "byte[]", P), sig("part_free", "void", P),
        sig("oper_from_string", "int", "java.lang.String")) + "}";

    /** Prints {engine: {function: {cls, type, body} or reason}}, its one signature each. */
    private static final String DRIVER = String.join("\n",
        "import json, sys",
        "sys.path.insert(0, sys.argv[1])",
        "import codegen_jvm as g",
        "from collections import defaultdict",
        "cat = json.load(open(sys.argv[2]))",
        "jar = json.load(open(sys.argv[3]))",
        "out = {}",
        "for engine, m in (('flink', g.SqlModel(cat, jar)),",
        "                  ('spark', g.SqlModel(cat, jar, g.SPARK_SQL_PKG, 'spark'))):",
        "    out[engine] = {}",
        "    for f in cat['functions']:",
        "        for name, sargs, sdef, ov, why, isset, arity in g._sql_overloads(",
        "                m, cat, jar, m.layout, defaultdict(int), lambda h: h is f):",
        "            out[engine][name] = why if ov is None else {",
        "                'src': '\\n'.join(g._emit_eval(ov))}",
        "print(json.dumps(out))",
        "");

    private static JsonNode results;

    @BeforeAll
    static void generate() throws Exception {
        Path dir = Files.createTempDirectory("byte-form");
        try {
            Files.writeString(dir.resolve("catalog.json"), CATALOG);
            Files.writeString(dir.resolve("jar.json"), JAR);
            Files.writeString(dir.resolve("driver.py"), DRIVER);
            Process p = new ProcessBuilder("python3", "-B", dir.resolve("driver.py").toString(),
                TOOLS.toString(), dir.resolve("catalog.json").toString(),
                dir.resolve("jar.json").toString()).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(p.waitFor(120, TimeUnit.SECONDS), "the generator ran");
            assertEquals(0, p.exitValue(), out);
            results = new ObjectMapper().readTree(out);
        } finally {
            try (var stream = Files.walk(dir)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    private static String src(String engine, String name) {
        JsonNode one = results.get(engine).get(name);
        assertTrue(one != null && one.isObject(), engine + " " + name + " " + results);
        return one.get("src").asText();
    }

    @Test
    void theBytesAreReadAndFreedByTheFunctionsOfTheParameter() {
        for (String engine : new String[] {"flink", "spark"}) {
            String s = src(engine, "sel");
            assertTrue(s.contains("public Double eval(byte[] a0, String a1)"), engine + " " + s);
            assertTrue(s.contains("Pointer _p0 = _in.freed(GeneratedFunctions.stats_deserialize(a0), "
                + "GeneratedFunctions::stats_free);"), engine + " " + s);
            assertTrue(s.contains("_in.free();"), engine + " " + s);
        }
    }

    @Test
    void anEnumIsReadByTheFunctionTheCatalogStates() {
        for (String engine : new String[] {"flink", "spark"}) {
            String s = src(engine, "sel");
            assertTrue(s.contains("GeneratedFunctions.sel(_p0, GeneratedFunctions.oper_from_string(a1))"),
                engine + " " + s);
        }
    }

    @Test
    void anAnsweredStructureIsWrittenThenFreedByItsOwnFunctions() {
        for (String engine : new String[] {"flink", "spark"}) {
            String s = src(engine, "part");
            assertTrue(s.contains("public byte[] eval(byte[] a0)"), engine + " " + s);
            assertTrue(s.contains("if (_r == null) return null;"), engine + " " + s);
            assertTrue(s.contains("return GeneratedFunctions.part_serialize(_r);"), engine + " " + s);
            assertTrue(s.contains("finally { GeneratedFunctions.part_free(_r); }"), engine + " " + s);
        }
    }

    @Test
    void aStructureWhoseBytesAreNotStatedIsRefused() {
        for (String engine : new String[] {"flink", "spark"}) {
            assertEquals("arg:bytea/Stats *", results.get(engine).get("unstated").asText(), engine);
        }
    }
}
