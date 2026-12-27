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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A geometry and a geography are one C type, and each value MEOS answers is of the class its header
 * states, so the members of that class are callable on it.
 */
public class GeometryGeographyTest {

    @Test
    void aValueReadFromTextHasTheMembersOfAGeometry() {
        Geometry line = assertInstanceOf(Geometry.class, Geo.fromText("LINESTRING (0 0, 2 0)", 0));
        assertTrue(line.isSimple());
        assertInstanceOf(Geometry.class, line.convexHull());
    }

    @Test
    void aGeographyIsReadInItsOwnClass() {
        Geography point = Geography.fromEWKT("POINT (4 50)");
        assertInstanceOf(Geography.class, Geography.fromHexEWKB(point.asHexEWKB((byte) 0)));
        assertInstanceOf(Geography.class, Geography.fromMFJSON("{\"type\":\"Point\",\"coordinates\":[4,50]}"));
        assertInstanceOf(Geometry.class, Geometry.fromMFJSON("{\"type\":\"Point\",\"coordinates\":[4,50]}"));
    }

    @Test
    void aConversionAnswersTheClassItConvertsTo() {
        Geography geodetic = assertInstanceOf(Geography.class, Geometry.fromEWKT("SRID=4326;POINT (4 50)").toGeog());
        Geometry planar = assertInstanceOf(Geometry.class, geodetic.toGeom());
        assertEquals("POINT(4 50)", planar.asText(6));
    }

    @Test
    void theValuesOfASetAreOfTheClassOfTheSet() {
        assertInstanceOf(Geometry.class, GeomSet.fromText("{POINT(1 1), POINT(2 2)}").startValue());
        assertInstanceOf(Geography.class, GeogSet.fromText("{POINT(1 1), POINT(2 2)}").startValue());
    }

    @Test
    void theValuesOfATemporalPointAreOfItsClass() {
        assertInstanceOf(Geometry.class,
                TGeomPoint.fromText("[POINT(0 0)@2000-01-01, POINT(2 0)@2000-01-02]").startValue());
        assertInstanceOf(Geography.class,
                TGeogPoint.fromText("[POINT(0 0)@2000-01-01, POINT(2 0)@2000-01-02]").startValue());
    }
}
