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

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The arrays MEOS fills beside the array it answers are the lists of one record, or the columns of
 * rows where a SQL signature states them, as ExampleTPoint_Coords and ExampleNDStats_Histogram of
 * GoMEOS's types/example_filled_arrays_test.go read them.
 */
public class FilledArrayTest {

    private static final List<OffsetDateTime> TIMES = List.of(
            OffsetDateTime.parse("2000-01-01T00:00:00Z"), OffsetDateTime.parse("2000-01-02T00:00:00Z"));

    private static PointCoords coords(String point) {
        PointCoords coords = TGeomPoint.fromText(point).coords();
        assertEquals(TIMES, coords.times().stream().map(t -> t.withOffsetSameInstant(TIMES.get(0).getOffset())).toList());
        return coords;
    }

    @Test
    void theInstantsOfAPointAreParallelLists() {
        PointCoords coords = coords("[Point Z(1 2 3)@2000-01-01 00:00:00+00, Point Z(4 5 6)@2000-01-02 00:00:00+00]");
        assertEquals(List.of(1.0, 4.0), coords.xcoords());
        assertEquals(List.of(2.0, 5.0), coords.ycoords());
        assertEquals(List.of(3.0, 6.0), coords.zcoords());
    }

    @Test
    void aPointWithoutZHasNoZCoordinates() {
        PointCoords coords = coords("[Point(1 2)@2000-01-01 00:00:00+00, Point(3 4)@2000-01-02 00:00:00+00]");
        assertEquals(List.of(1.0, 3.0), coords.xcoords());
        assertEquals(List.of(2.0, 4.0), coords.ycoords());
        assertEquals(List.of(), coords.zcoords());
    }

    @Test
    void eachCellOfAHistogramHasItsValue() {
        List<Temporal> points = new ArrayList<>();
        for (int k = 0; k < 100; k++) {
            points.add(TGeomPoint.fromText("Point(" + k + " " + k + ")@2000-01-01 00:00:00+00"));
        }
        List<TspatialStatsHistogram> cells = NDStats.make(points, 100).histogram();
        assertEquals(cells.size(), cells.stream().map(c -> c.cell().toString()).distinct().count());
        assertEquals(100, cells.stream().mapToDouble(TspatialStatsHistogram::value).sum(), 1e-6);
    }
}
