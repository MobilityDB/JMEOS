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
 * The factory the object class generator writes (ObjectClassGenerator#factory) answers a pointer of a
 * root as the class of the MEOS type its header carries, read at the offsets the catalog's struct
 * layout states, and a temporal value of a leaf with classes per subtype as the class of its subtype;
 * a reader of such a class answers through it; a pointer to a template subtype struct is a Temporal; a
 * geometry and a geography are told apart by the geodetic flag of the header they share.
 */
class ObjectClassFactoryTest {

    private static final String CATALOG = "{\"functions\": ["
            + "{\"name\": \"twidget_in\", \"api\": \"public\", \"returnType\": {\"c\": \"Temporal *\","
            + " \"canonical\": \"Temporal *\"}, \"params\": [{\"name\": \"str\", \"c\": \"const char *\","
            + " \"canonical\": \"const char *\"}], \"shape\": {}},"
            + "{\"name\": \"twidget_seq\", \"api\": \"public\", \"returnType\": {\"c\": \"TSequence *\","
            + " \"canonical\": \"TSequence *\"}, \"params\": [{\"name\": \"temp\", \"c\": \"const Temporal *\","
            + " \"canonical\": \"const Temporal *\"}], \"shape\": {}}],"
            + " \"aggregates\": [], \"macros\": [],"
            + " \"typeEncodings\": {\"Temporal\": {\"encodings\": [\"text\"],"
            + " \"readers\": {\"text\": {\"twidget\": \"twidget_in\"}}}},"
            + " \"enums\": [{\"name\": \"MeosType\", \"values\": [{\"name\": \"T_TWIDGET\", \"value\": 7}]}],"
            + " \"structs\": [{\"name\": \"Temporal\", \"fields\": ["
            + "{\"name\": \"vl_len_\", \"cType\": \"int32\", \"offset_bits\": 0},"
            + " {\"name\": \"temptype\", \"cType\": \"uint8\", \"offset_bits\": 32},"
            + " {\"name\": \"subtype\", \"cType\": \"uint8\", \"offset_bits\": 40}]}],"
            + " \"objectModel\": {\"axes\": {\"subtype\": {\"values\": ["
            + "{\"name\": \"TSEQUENCE\", \"value\": 2, \"class\": \"TSequence\"}]}},"
            + " \"lattice\": {\"Temporal\": {\"parent\": null, \"kind\": \"root\"},"
            + " \"TWidget\": {\"parent\": \"Temporal\", \"kind\": \"leaf\", \"temptypes\": [\"T_TWIDGET\"]}},"
            + " \"companions\": {},"
            + " \"classes\": {\"Temporal\": {\"cType\": \"Temporal\", \"methods\": []},"
            + " \"TWidget\": {\"cType\": \"Temporal\", \"methods\": ["
            + "{\"function\": \"twidget_seq\", \"ooName\": \"toSequence\"}]},"
            + " \"TWidgetSeq\": {\"cType\": \"TSequence\", \"methods\": []}}}}";

    private static String factory;
    private static String twidget;

    @BeforeAll
    static void generate() throws Exception {
        String[] written = written(CATALOG, "MeosFactory.java", "TWidget.java");
        factory = written[0];
        twidget = written[1];
    }

    /**
     * The files the generator writes from a catalog, read before its output directory is removed, as
     * ObjectClassMembersTest#generate writes and reads them.
     */
    private static String[] written(String catalog, String... files) throws Exception {
        Path out = Files.createTempDirectory("object-class-factory");
        try {
            new ObjectClassGenerator(new ObjectMapper().readTree(catalog)).run(out);
            String[] read = new String[files.length];
            for (int i = 0; i < files.length; i++) {
                read[i] = Files.readString(out.resolve(files[i]));
            }
            return read;
        } finally {
            try (var stream = Files.walk(out)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    @Test
    void theFactoryReadsTheTypeAtTheOffsetTheCatalogStates() {
        assertTrue(factory.contains("public static Temporal wrapTemporal(Pointer p) {"), factory);
        assertTrue(factory.contains("switch (p.getByte(4) & 0xff) {"), factory);
        assertTrue(factory.contains("case 7:"), factory);
    }

    @Test
    void aTemporalValueIsTheClassOfItsSubtype() {
        assertTrue(factory.contains("switch (p.getByte(5) & 0xff) {"), factory);
        assertTrue(factory.contains("case 2:\n                        return new TWidgetSeq(p);"), factory);
        assertTrue(factory.contains("default:\n                        return new TWidget(p);"), factory);
    }

    @Test
    void theSubtypesOfALeafAreSwitchedInTheOrderOfTheirEnum() throws Exception {
        String catalog = CATALOG
                .replace("{\"name\": \"TSEQUENCE\", \"value\": 2, \"class\": \"TSequence\"}",
                        "{\"name\": \"TINSTANT\", \"value\": 1, \"class\": \"TInstant\"},"
                        + " {\"name\": \"TSEQUENCE\", \"value\": 2, \"class\": \"TSequence\"},"
                        + " {\"name\": \"TSEQUENCESET\", \"value\": 3, \"class\": \"TSequenceSet\"}")
                .replace(" \"TWidgetSeq\": {\"cType\": \"TSequence\", \"methods\": []}}}}",
                        " \"TWidgetInst\": {\"cType\": \"TInstant\", \"methods\": []},"
                        + " \"TWidgetSeq\": {\"cType\": \"TSequence\", \"methods\": []},"
                        + " \"TWidgetSeqSet\": {\"cType\": \"TSequenceSet\", \"methods\": []}}}}");
        String written = written(catalog, "MeosFactory.java")[0];
        int inst = written.indexOf("return new TWidgetInst(p);");
        int seq = written.indexOf("return new TWidgetSeq(p);");
        int seqSet = written.indexOf("return new TWidgetSeqSet(p);");
        assertTrue(inst >= 0 && seq >= 0 && seqSet >= 0, written);
        assertTrue(inst < seq && seq < seqSet, written);
    }

    @Test
    void aReaderAnswersThroughTheFactory() {
        assertTrue(twidget.contains("return _r == null ? null : (TWidget) MeosFactory.wrapTemporal(_r);"), twidget);
    }

    @Test
    void aSubtypeStructIsATemporalOfTheReceiversClass() {
        assertTrue(twidget.contains("public Temporal toSequence() {"), twidget);
        assertTrue(twidget.contains("MeosFactory.wrapTemporal(_r)"), twidget);
    }

    /** A catalog of the struct of the geometries and the geographies, its flag and their two classes. */
    private static final String GEO_CATALOG = "{\"functions\": ["
            + "{\"name\": \"geo_hull\", \"api\": \"public\", \"returnType\": {\"c\": \"GSERIALIZED *\","
            + " \"canonical\": \"GSERIALIZED *\"}, \"params\": [{\"name\": \"gs\", \"c\": \"const GSERIALIZED *\","
            + " \"canonical\": \"const GSERIALIZED *\"}], \"shape\": {}}],"
            + " \"aggregates\": [], \"typeEncodings\": {}, \"enums\": [],"
            + " \"macros\": [{\"name\": \"LWFLAG_GEODETIC\", \"value\": 16}],"
            + " \"structs\": [{\"name\": \"GSERIALIZED\", \"fields\": ["
            + "{\"name\": \"gflags\", \"cType\": \"uint8_t\", \"canonical\": \"uint8_t\", \"offset_bits\": 24}]}],"
            + " \"objectModel\": {\"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Geo\": {\"parent\": null}, \"Geometry\": {\"parent\": \"Geo\"},"
            + " \"Geography\": {\"parent\": \"Geo\", \"traits\": [\"geodetic\"]}}}},"
            + " \"classes\": {\"Geo\": {\"cType\": \"GSERIALIZED\", \"methods\": ["
            + "{\"function\": \"geo_hull\", \"ooName\": \"hull\"}]},"
            + " \"Geometry\": {\"cType\": \"GSERIALIZED\", \"methods\": []},"
            + " \"Geography\": {\"cType\": \"GSERIALIZED\", \"methods\": []}}}}";

    @Test
    void aGeometryAndAGeographyAreToldApartByTheFlagTheCatalogStates() throws Exception {
        String[] written = written(GEO_CATALOG, "MeosFactory.java", "Geo.java");
        assertTrue(written[0].contains(
                "return (p.getByte(3) & 16) != 0 ? new Geography(p) : new Geometry(p);"), written[0]);
        assertTrue(written[1].contains("return _r == null ? null : MeosFactory.wrapGeo(_r);"), written[1]);
    }
}
