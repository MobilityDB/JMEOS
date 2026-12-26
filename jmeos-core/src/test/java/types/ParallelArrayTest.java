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
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Arrays MEOS reads in step up to one count are refused when their lengths differ, whichever is the
 * shorter, and read when they agree.
 */
public class ParallelArrayTest {

    private static final STBox NEAR = STBox.fromText("STBOX X((1,1),(2,2))");
    private static final STBox FAR = STBox.fromText("STBOX X((9,9),(10,10))");
    private static final OffsetDateTime T1 = OffsetDateTime.of(2001, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T2 = OffsetDateTime.of(2001, 1, 2, 0, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void loadOfAnRTreeTakesAnIdentifierPerBox() {
        RTree tree = RTree.createStbox();
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> tree.loadStbox(List.of(NEAR), new long[] {1, 2}));
        assertEquals("ids and boxes are read in step, so they hold the same number of elements.", e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> tree.loadStbox(List.of(NEAR, FAR), new long[] {1}));
        assertThrows(IllegalArgumentException.class, () -> tree.loadStbox(null, new long[] {1}));
        assertTrue(tree.loadStbox(List.of(NEAR, FAR), new long[] {1, 2}));
        tree.free();
    }

    @Test
    void sequenceTakesATimestampPerValue() {
        H3Index h = H3Index.fromText("8a2a1072b59ffff");
        assertThrows(IllegalArgumentException.class, () -> TH3IndexSeq.make(List.of(h, h), List.of(T1), true, true));
        assertThrows(IllegalArgumentException.class, () -> TH3IndexSeq.make(List.of(h), List.of(T1, T2), true, true));
    }
}
