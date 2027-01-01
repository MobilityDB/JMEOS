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

package basic;

import functions.GeneratedFunctions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import types.GeomSet;
import types.IntSpan;
import types.STBox;
import types.Span;
import types.TGeomPoint;
import types.Temporal;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * asBinary and asHexWKB write plain WKB, which carries no SRID, as MobilityDB's asBinary and
 * asHexWKB; asEWKB and asHexEWKB write the SRID, as asEWKB and asHexEWKB.
 */
@ExtendWith(TestLogger.class)
public class WkbEwkbTest {

    @BeforeAll
    static void utc() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
    }

    private static final TGeomPoint TRIP =
        TGeomPoint.fromText("SRID=4326;[Point(1 1)@2001-01-01, Point(2 2)@2001-01-02]");

    @Test
    void testWkbCarriesNoSrid() {
        TGeomPoint read = TGeomPoint.fromBinary(TRIP.asBinary((byte) 0));
        assertEquals(0, read.SRID());
        assertEquals(TRIP.toString(), read.toString());
    }

    @Test
    void testHexwkbCarriesNoSrid() {
        TGeomPoint read = (TGeomPoint) Temporal.fromHexWKB(TRIP.asHexWKB((byte) 0));
        assertEquals(0, read.SRID());
        assertEquals(TRIP.toString(), read.toString());
    }

    @Test
    void testEwkbCarriesTheSrid() {
        TGeomPoint read = TGeomPoint.fromEWKB(TRIP.asEWKB((byte) 0));
        assertEquals(4326, read.SRID());
        assertEquals(TRIP.asEWKT(15), read.asEWKT(15));
    }

    @Test
    void testHexewkbCarriesTheSrid() {
        TGeomPoint read = TGeomPoint.fromHexEWKB(TRIP.asHexEWKB((byte) 0));
        assertEquals(4326, read.SRID());
        assertEquals(TRIP.asEWKT(15), read.asEWKT(15));
    }

    @Test
    void testGeometrySetEwkb() {
        GeomSet set = GeomSet.fromText("SRID=3812;{\"Point(1 1)\", \"Point(2 2)\"}");
        assertEquals(3812, GeomSet.fromEWKB(set.asEWKB((byte) 0)).SRID());
        assertEquals(3812, GeomSet.fromHexEWKB(set.asHexEWKB((byte) 0)).SRID());
        assertEquals(0, GeomSet.fromBinary(set.asBinary((byte) 0)).SRID());
    }

    @Test
    void testSTBoxEwkb() {
        STBox box = STBox.fromText("SRID=4326;STBOX X((1, 1),(2, 2))");
        assertEquals(4326, STBox.fromEWKB(box.asEWKB((byte) 0)).SRID());
        assertEquals(4326, STBox.fromHexEWKB(box.asHexEWKB((byte) 0)).SRID());
    }

    @Test
    void testSpanHexwkb() {
        IntSpan span = IntSpan.fromText("[1, 5)");
        assertEquals(span.toString(), Span.fromHexWKB(span.asHexWKB((byte) 0)).toString());
        assertEquals(span.toString(), Span.fromBinary(span.asBinary((byte) 0)).toString());
    }
}
