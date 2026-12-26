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

/**
 * The rows the object layer answers for a function whose SQL signatures state their columns, each
 * a record of the columns the SQL function answers, read back against the value they come from:
 * the values of a temporal value with the times at each value, the keys of a JSON value with their
 * values, the path of a warping, the numbered tiles of a box and the one row of a quaternion.
 */
public class RowsTest {

    @Test
    void unnestAnswersEachValueWithItsTime() {
        List<IntTsTzSpanSet> rows = ((TInt) TInt.fromText(
                "[1@2001-01-01, 2@2001-01-02, 1@2001-01-03]")).unnest();
        assertEquals(List.of(1, 2), rows.stream().map(IntTsTzSpanSet::value).toList());
        assertEquals("{[2001-01-01 00:00:00+00, 2001-01-02 00:00:00+00), [2001-01-03 00:00:00+00, 2001-01-03 00:00:00+00]}",
                rows.get(0).time().toString());
        assertEquals("{[2001-01-02 00:00:00+00, 2001-01-03 00:00:00+00)}", rows.get(1).time().toString());
    }

    @Test
    void unnestOfATextAnswersItsStrings() {
        List<TextTsTzSpanSet> rows = ((TText) TText.fromText("{AA@2001-01-01, BB@2001-01-02}")).unnest();
        assertEquals(List.of("AA", "BB"), rows.stream().map(TextTsTzSpanSet::value).toList());
    }

    @Test
    void unnestOfAGeometryAnswersItsGeometries() {
        List<GeomTsTzSpanSet> rows = ((TGeometry) TGeometry.fromText(
                "{Point(1 1)@2001-01-01, Point(2 2)@2001-01-02}")).unnest();
        assertEquals(List.of("POINT(1 1)", "POINT(2 2)"), rows.stream().map(r -> r.value().asText(15)).toList());
    }

    @Test
    void eachAnswersTheKeysWithTheirValues() {
        Jsonb j = Jsonb.fromText("{\"a\": 1, \"b\": \"x\"}");
        List<JsonbEach> rows = j.each();
        assertEquals(List.of("a", "b"), rows.stream().map(JsonbEach::key).toList());
        assertEquals("1", rows.get(0).value().toString());
        assertEquals(List.of("1", "x"), j.eachText().stream().map(JsonbEachText::value).toList());
    }

    @Test
    void theWarpingPathIsItsPairsOfIndexes() {
        TFloat t = (TFloat) TFloat.fromText("[1@2001-01-01, 2@2001-01-02]");
        List<Warp> path = t.dynTimeWarpPath(t, false);
        assertEquals(List.of(new Warp(0, 0), new Warp(1, 1)), path);
    }

    @Test
    void theTilesAreNumberedFromOne() {
        List<IndexTBox> tiles = TBox.fromText("TBOXINT XT([1,5),[2001-01-01, 2001-01-02])")
                .valueTilesInt(2, 0, true);
        assertEquals(List.of(1, 2, 3), tiles.stream().map(IndexTBox::index).toList());
    }

    @Test
    void aQuaternionIsOneRow() {
        assertEquals(new Quaternion(1, 0, 0, 0), Pose.fromText("Pose(Point(1 1), 0)").quaternion());
    }
}
