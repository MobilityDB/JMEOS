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

package types;

import functions.MeosException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The records ObjectClassGenerator generates for the structs of MEOS no class holds: one MEOS
 * answers is read at the offsets the catalog states, and one MEOS reads is written at them.
 */
public class StructValueTest {

    /** The dimensions MobilityDB's meos/test/decimal_digits_test.c registers. */
    private static List<PCDimensionSpec> dims() {
        return List.of(
                new PCDimensionSpec("X", "X coordinate", 1, "int32_t", 0.01, 0, true),
                new PCDimensionSpec("Y", null, 2, "int32_t", 0.01, 0, true),
                new PCDimensionSpec("Z", "Z coordinate", 3, "int32_t", 0.01, 0, true));
    }

    @Test
    void aBox3dCarriesTheBoundsAndTheSrid() {
        STBox box = STBox.fromText("SRID=4326;STBOX Z((1,2,3),(4,5,6))");
        BOX3D b = box.toBox3d();
        assertEquals(new BOX3D(1, 2, 3, 4, 5, 6, 4326), b);
        assertEquals(box.toString(), STBox.fromBox3d(b).toString());
    }

    @Test
    void aGboxCarriesTheBoundsAndTheFlags() {
        STBox box = STBox.fromText("STBOX Z((1,2,3),(4,5,6))");
        GBOX b = box.toGbox();
        assertEquals(new GBOX(b.flags(), 1, 4, 2, 5, 3, 6, 0, 0), b);
        assertNotEquals(STBox.fromText("STBOX X((1,2),(4,5))").toGbox().flags(), b.flags());
        assertEquals(box.toString(), STBox.fromGbox(b).toString());
    }

    @Test
    void aSchemaRegisteredFromItsDimensionsStatesThem() {
        assertTrue(PCSchema.registerDims(9101, 4326, "none", dims()));
        assertEquals(3, PCSchema.NDims(9101));
        assertEquals(4326, PCSchema.SRID(9101));
        String xml = PCSchema.xml(9101);
        for (String part : List.of("<pc:position>3</pc:position>", "<pc:name>Z</pc:name>",
                "<pc:interpretation>int32_t</pc:interpretation>", "<pc:scale>0.01</pc:scale>",
                "<pc:active>1</pc:active>")) {
            assertTrue(xml.contains(part), part + " in " + xml);
        }
    }

    @Test
    void aDescriptionReachesTheSchemaWhereItIsStated() {
        assertTrue(PCSchema.registerDims(9104, 0, "none", List.of(
                new PCDimensionSpec("X", "X coordinate", 1, "int32_t", 0.01, 0, true),
                new PCDimensionSpec("Y", null, 2, "int32_t", 0.01, 0, true),
                new PCDimensionSpec("Z", "Z < 9 & up", 3, "int32_t", 0.01, 0, true))));
        String xml = PCSchema.xml(9104);
        assertTrue(xml.contains("<pc:description>X coordinate</pc:description>"), xml);
        assertTrue(xml.contains("<pc:description>Z &lt; 9 &amp; up</pc:description>"), xml);
        // Y states none
        assertEquals(3, xml.split("<pc:description>", -1).length, xml);
    }

    @Test
    void aSchemaIsBuiltFromItsDimensions() {
        PCSchema schema = PCSchema.fromDims(9102, 0, "none", dims());
        assertNotNull(schema);
        // The cache of the schemas owns the one it is given
        PCSchema.register(9102, schema);
        assertEquals(3, PCSchema.NDims(9102));
    }

    @Test
    void aDimensionMeosCannotReadIsRefused() {
        List<PCDimensionSpec> unknown = List.of(new PCDimensionSpec("X", null, 1, "nonsense", 1, 0, true));
        assertThrows(MeosException.class, () -> PCSchema.fromDims(9103, 0, "none", unknown));
        assertThrows(NullPointerException.class, () -> new PCDimensionSpec(null, null, 1, "int32_t", 1, 0, true));
    }
}
