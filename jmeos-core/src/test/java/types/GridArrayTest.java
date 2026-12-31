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
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The two-dimensional arrays ObjectClassGenerator writes as the C arrays MEOS reads row by row
 * ({@code inputShape}), an absent element flagged beside its values or read as the value the
 * catalog states. The answers are those MobilityDB's 700_io_every_type_tbl test states for
 * setValues over the same rasters.
 */
public class GridArrayTest {

    /** Three by three pixels of 5, the nodata value -1. */
    private static Raster fives() {
        return Raster.makeEmpty(3, 3, 0, 3, 1, -1, 0, 0, 3857).addBand(1, "16BSI", 5, -1, true);
    }

    private static final Double[][] BLOCK = {{1.0, 2.0}, {3.0, 4.0}};

    @Test
    void theValuesAreSetRowByRow() {
        assertEquals(List.of(1.0, 2.0, 5.0, 3.0, 4.0, 5.0, 5.0, 5.0, 5.0),
                fives().setValues(1, 1, 1, BLOCK, null, false).dumpValues(1, false));
        // One row of three, which a block read by columns would not fit
        assertEquals(List.of(5.0, 5.0, 5.0, 5.0, 5.0, 5.0, 7.0, 8.0, 9.0),
                fives().setValues(1, 1, 3, new Double[][] {{7.0, 8.0, 9.0}}, null, false).dumpValues(1, false));
    }

    @Test
    void anAbsentValueIsNodata() {
        Raster r = fives().setValues(1, 2, 1, new Double[][] {{1.0, 2.0}, {null, 4.0}}, null, false);
        assertEquals(8L, r.summaryStats(1, true).count());
        assertEquals(9L, r.summaryStats(1, false).count());
    }

    @Test
    void aNodataPixelIsReadAsNull() {
        // As #anAbsentValueIsNodata, read back: the pixel is null, or the nodata value when asked for
        Raster r = fives().setValues(1, 2, 1, new Double[][] {{1.0, 2.0}, {null, 4.0}}, null, false);
        assertEquals(java.util.Arrays.asList(5.0, 1.0, 2.0, 5.0, null, 4.0, 5.0, 5.0, 5.0), r.dumpValues(1, true));
        assertEquals(List.of(5.0, 1.0, 2.0, 5.0, -1.0, 4.0, 5.0, 5.0, 5.0), r.dumpValues(1, false));
    }

    @Test
    void theFlagsAreABlockOfTheirOwn() {
        Boolean[][] wider = {{false, false, false}, {true, true, true}, {true, true, true}};
        assertEquals(List.of(1.0, 2.0, 5.0, 5.0, 5.0, 5.0, 5.0, 5.0, 5.0),
                fives().setValues(1, 1, 1, BLOCK, wider, false).dumpValues(1, false));
        // An absent flag sets its value
        assertEquals(List.of(1.0, 5.0, 5.0, 3.0, 4.0, 5.0, 5.0, 5.0, 5.0),
                fives().setValues(1, 1, 1, BLOCK, new Boolean[][] {{null, true}, {false, null}}, false)
                        .dumpValues(1, false));
    }

    @Test
    void rowsOfTwoLengthsAreRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> fives().setValues(1, 1, 1, new Double[][] {{1.0, 2.0}, {3.0}}, null, false));
    }
}
