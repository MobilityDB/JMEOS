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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The aggregates the catalog states without a final function, which answer their state, tested as
 * #RasterTest tests the aggregates over the tiles: extent over two overlapping values of a class,
 * each answer the one PyMEOS's tests/aggregators/aggregators_test.py states for the same values,
 * and null for no values.
 */
public class AggregateWithoutFinalTest {

    @Test
    void theExtentOfTemporalNumbersIsTheirBox() {
        List<TFloat> floats = List.of(
                TFloat.fromText("[1@2000-01-01, 3@2000-01-03]"),
                TFloat.fromText("[2@2000-01-02, 2@2000-01-04]"));
        assertEquals(TBox.fromText("TBOXFLOAT XT([1, 3],[2000-01-01, 2000-01-04])").toString(),
                TFloat.extent(floats).toString());
    }

    @Test
    void theExtentOfTemporalPointsIsTheirSpatiotemporalBox() {
        List<TGeomPoint> points = List.of(
                TGeomPoint.fromText("[POINT(0 0)@2000-01-01, POINT(2 2)@2000-01-03]"),
                TGeomPoint.fromText("[POINT(1 3)@2000-01-02, POINT(1 3)@2000-01-04]"));
        assertEquals(STBox.fromText("STBOX XT(((0,0),(2,3)),[2000-01-01, 2000-01-04])").toString(),
                TGeomPoint.extent(points).toString());
    }

    @Test
    void theExtentOfTemporalBooleansIsTheirPeriod() {
        List<TBool> bools = List.of(
                TBool.fromText("[t@2000-01-01, f@2000-01-03]"),
                TBool.fromText("[t@2000-01-02, t@2000-01-04]"));
        assertEquals(TsTzSpan.fromText("[2000-01-01, 2000-01-04]").toString(),
                TBool.extent(bools).toString());
    }

    @Test
    void anExtentOverNoValuesIsNull() {
        assertNull(TFloat.extent(List.of()));
        assertNull(TGeomPoint.extent(List.of()));
        assertNull(TBool.extent(List.of()));
    }
}
