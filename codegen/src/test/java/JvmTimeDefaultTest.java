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
 * The call leaving a time origin to its SQL default '-infinity', on the Flink and Spark surfaces of
 * tools/codegen_jvm.py (#_default_literal there). No java.time.Instant nor LocalDate states an
 * infinity, so the default stays the TimestampTz or the DateADT MEOS reads, and reaches MEOS
 * through no host type. The generator runs over a catalog of two functions, as
 * JvmShorterCallOrderTest runs it, so no jar and no libmeos.
 */
class JvmTimeDefaultTest {

    private static final Path TOOLS = Path.of("..", "tools").toAbsolutePath().normalize();

    private static final String CATALOG = "{\"functions\": ["
        + "{\"name\": \"binStart\", \"file\": \"meos.h\", \"api\": \"public\", \"sqlfn\": \"binStart\","
        + " \"returnType\": {\"c\": \"TimestampTz\", \"canonical\": \"TimestampTz\"},"
        + " \"params\": [{\"name\": \"n\", \"cType\": \"int\", \"canonical\": \"int\"},"
        + "  {\"name\": \"torigin\", \"cType\": \"TimestampTz\", \"canonical\": \"TimestampTz\"}], \"shape\": {},"
        + " \"sqlSignatures\": [{\"args\": [\"integer\", \"timestamptz\"], \"ret\": \"timestamptz\","
        + "  \"argDefaults\": [null, \"'-infinity'\"]}]},"
        + "{\"name\": \"binDate\", \"file\": \"meos.h\", \"api\": \"public\", \"sqlfn\": \"binDate\","
        + " \"returnType\": {\"c\": \"DateADT\", \"canonical\": \"DateADT\"},"
        + " \"params\": [{\"name\": \"n\", \"cType\": \"int\", \"canonical\": \"int\"},"
        + "  {\"name\": \"torigin\", \"cType\": \"DateADT\", \"canonical\": \"DateADT\"}], \"shape\": {},"
        + " \"sqlSignatures\": [{\"args\": [\"integer\", \"date\"], \"ret\": \"date\","
        + "  \"argDefaults\": [null, \"'-infinity'\"]}]}],"
        + " \"typeEncodings\": {}, \"structs\": [],"
        + " \"objectModel\": {\"classes\": {}}, \"enums\": [], \"macros\": []}";

    private static final String JAR = "{"
        + "\"binStart\": {\"ret\": \"long\", \"arg_types\": [\"int\", \"long\"]},"
        + "\"binDate\": {\"ret\": \"int\", \"arg_types\": [\"int\", \"int\"]}}";

    /** Prints {engine: {name: [eval]}}, the eval of each call the engine registers. */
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
        "    rows = defaultdict(list)",
        "    for name, sargs, sdef, ov, why, isset, arity in g._sql_overloads(",
        "            m, cat, jar, m.layout, defaultdict(int), lambda f: True):",
        "        for dv in g._default_variants(sargs, sdef, len(ov[0]), arity, m):",
        "            rows[name].append('\\n'.join(g._emit_eval(ov, dv)))",
        "    out[engine] = rows",
        "print(json.dumps(out))",
        "");

    private static JsonNode results;

    @BeforeAll
    static void generate() throws Exception {
        Path dir = Files.createTempDirectory("time-default");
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

    private static void assertCalls(String name, String stated, String held, String cast) {
        for (String engine : new String[] {"flink", "spark"}) {
            JsonNode calls = results.get(engine).get(name);
            assertEquals(2, calls.size(), engine + " " + calls);
            assertTrue(calls.get(0).asText().contains("eval(Integer a0, " + stated + " a1)"),
                engine + " " + calls.get(0));
            assertTrue(calls.get(1).asText().contains("eval(Integer a0)"), engine + " " + calls.get(1));
            assertTrue(calls.get(1).asText().contains(held), engine + " " + calls.get(1));
            for (JsonNode call : calls) {
                assertTrue(call.asText().contains("GeneratedFunctions." + name + "((int) a0, " + cast)
                    || call.asText().contains("GeneratedFunctions." + name + "(a0, " + cast),
                    engine + " " + call);
            }
        }
    }

    @Test
    void theDefaultOriginOfATimestampStaysATimestampTz() {
        assertCalls("binStart", "java.time.Instant",
            "long a1 = MeosSqlRuntime.timestamptzIn(\"-infinity\");", "MeosSqlRuntime.micros(a1))");
    }

    @Test
    void theDefaultOriginOfADateStaysADateADT() {
        assertCalls("binDate", "java.time.LocalDate",
            "int a1 = MeosSqlRuntime.dateIn(\"-infinity\");", "MeosSqlRuntime.dateAdt(a1))");
    }
}
