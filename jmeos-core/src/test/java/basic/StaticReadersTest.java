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
import types.BandStats;
import types.H3IndexSet;
import types.IntSet;
import types.IntSpan;
import types.STBox;
import types.Span;
import types.SpanSet;
import types.TBox;
import types.TGeomPoint;
import types.TGeomPointSeq;
import types.TH3Index;
import types.TInt;
import types.TIntInst;
import types.TIntSeq;
import types.TIntSeqSet;
import types.Temporal;
import types.TsTzSpanSet;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The readers of every class take the format alone and need no value to be called on: each
 * reads what the writer of the class writes, into an object of the class of the value read.
 */
@ExtendWith(TestLogger.class)
public class StaticReadersTest {

    @BeforeAll
    static void utc() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
    }

    @Test
    void testTemporalFromWkb() {
        TInt seq = TInt.fromText("[1@2001-01-01, 2@2001-01-02]");
        Temporal t = Temporal.fromBinary(seq.asBinary((byte) 0));
        assertInstanceOf(TIntSeq.class, t);
        assertEquals(seq.toString(), t.toString());
    }

    @Test
    void testTemporalFromHexwkb() {
        TInt ss = TInt.fromText("{[1@2001-01-01], [2@2001-01-03]}");
        Temporal t = Temporal.fromHexWKB(ss.asHexWKB((byte) 0));
        assertInstanceOf(TIntSeqSet.class, t);
        assertEquals(ss.toString(), t.toString());
    }

    /** A reader answers the class it is called on, which the declarations below need to compile. */
    @Test
    void testReadersAnswerTheirClass() {
        TInt temp = TInt.fromText("[1@2001-01-01, 2@2001-01-02]");
        TInt fromHex = TInt.fromHexWKB(temp.asHexWKB((byte) 0));
        TInt fromBinary = TInt.fromBinary(temp.asBinary((byte) 0));
        assertEquals(temp.toString(), fromHex.toString());
        assertEquals(temp.toString(), fromBinary.toString());
        IntSpan span = IntSpan.fromText("[1, 5)");
        IntSpan spanFromHex = IntSpan.fromHexWKB(span.asHexWKB((byte) 0));
        assertEquals(span.toString(), spanFromHex.toString());
    }

    @Test
    void testTIntFromMfjson() {
        TInt inst = TInt.fromText("1@2001-01-01");
        TInt t = TInt.fromMFJSON(inst.asMFJSON(1, 3, 6, null));
        assertInstanceOf(TIntInst.class, t);
        assertEquals(inst.toString(), t.toString());
    }

    @Test
    void testTGeomPointFromMfjson() {
        TGeomPoint seq = TGeomPoint.fromText("[Point(1 1)@2001-01-01, Point(2 2)@2001-01-02]");
        TGeomPoint t = TGeomPoint.fromMFJSON(seq.asMFJSON(1, 3, 6, null));
        assertInstanceOf(TGeomPointSeq.class, t);
        assertEquals(seq.toString(), t.toString());
    }

    @Test
    void testIntSpanFromWkb() {
        IntSpan span = IntSpan.fromText("[1, 5)");
        assertEquals(span.toString(), IntSpan.fromBinary(span.asBinary((byte) 0)).toString());
        assertEquals(span.toString(), Span.fromHexWKB(span.asHexWKB((byte) 0)).toString());
    }

    @Test
    void testSetFromWkb() throws Exception {
        IntSet set = IntSet.fromText("{1, 2, 3}");
        assertEquals(set.toString(), IntSet.fromBinary(set.asBinary((byte) 0)).toString());
    }

    @Test
    void testTstzspansetFromHexwkb() {
        TsTzSpanSet ss = TsTzSpanSet.fromText("{[2001-01-01, 2001-01-02], [2001-01-03, 2001-01-04]}");
        assertEquals(ss.toString(), SpanSet.fromHexWKB(ss.asHexWKB((byte) 0)).toString());
    }

    @Test
    void testTBoxWkb() {
        TBox box = TBox.fromText("TBOXFLOAT XT([1.5, 2.5],[2001-01-01, 2001-01-02])");
        assertEquals(box.toString(), TBox.fromBinary(box.asBinary((byte) 0)).toString());
        assertEquals(box.toString(), TBox.fromHexWKB(box.asHexWKB((byte) 0)).toString());
    }

    @Test
    void testSTBoxWkb() {
        STBox box = STBox.fromText("STBOX XT(((1, 1),(2, 2)),[2001-01-01, 2001-01-02])");
        assertEquals(box.asEWKT(15), STBox.fromBinary(box.asBinary((byte) 0)).asEWKT(15));
        assertEquals(box.asEWKT(15), STBox.fromHexWKB(box.asHexWKB((byte) 0)).asEWKT(15));
    }

    /** The text of a value of a type with no text writer of its own is the one the catalog names. */
    @Test
    void testToStringOfCells() {
        H3IndexSet set = H3IndexSet.fromText("{831c02fffffffff, 8a2a1072b59ffff}");
        assertEquals(GeneratedFunctions.set_out(set.getInner(), 15), set.toString());
        assertEquals(set.toString(), H3IndexSet.fromText(set.toString()).toString());
        Temporal cells = TH3Index.fromText("[831c02fffffffff@2001-01-01, 8a2a1072b59ffff@2001-01-02]");
        assertEquals(GeneratedFunctions.temporal_out(cells.getInner(), 15), cells.toString());
    }

    @Test
    void testBandStatsText() {
        BandStats stats = BandStats.fromText("(8,16,2,1,1,3)");
        assertEquals("(8,16,2,1,1,3)", stats.asText());
        assertEquals(stats.asText(), stats.toString());
    }
}
