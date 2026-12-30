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
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The constructors ObjectClassGenerator generates over a C array build from Java arrays and lists
 * the value its text reads, as #GeneratedClassRoundTripTest reads each from its text: a 64-bit
 * integer is a {@code long}, a date its {@code int}, a timestamp an {@code OffsetDateTime}, a
 * grid cell its record and a circular buffer its object.
 */
public class ArrayConstructorTest {

    private static final OffsetDateTime T1 = OffsetDateTime.of(2001, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T2 = OffsetDateTime.of(2001, 1, 2, 0, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void bigintSet() {
        assertEquals(BigIntSet.fromText("{1, 5000000000}").toString(),
                BigIntSet.make(new long[] {1L, 5000000000L}).toString());
    }

    @Test
    void dateSet() {
        DateSet s = DateSet.fromText("{2001-01-01, 2001-01-03}");
        assertEquals(s.toString(), DateSet.make(new int[] {366, 368}).toString());
    }

    @Test
    void timestampSet() {
        assertEquals(TsTzSet.fromText("{2001-01-01 00:00:00+00, 2001-01-02 00:00:00+00}").toString(),
                TsTzSet.make(List.of(T1, T2)).toString());
    }

    @Test
    void gridCellSets() {
        H3Index h = H3Index.fromText("8a2a1072b59ffff");
        assertEquals(H3IndexSet.fromText("{8a2a1072b59ffff}").toString(), H3IndexSet.make(List.of(h)).toString());
        Quadbin q = Quadbin.fromText("48427fffffffffff");
        assertEquals(QuadbinSet.fromText("{48427fffffffffff}").toString(), QuadbinSet.make(List.of(q)).toString());
        S2Cell c = S2Cell.fromText("47c3c444c");
        assertEquals(S2CellSet.fromText("{47c3c444c}").toString(), S2CellSet.make(List.of(c)).toString());
    }

    @Test
    void gridCellSequence() {
        H3Index h = H3Index.fromText("8a2a1072b59ffff");
        assertEquals(TH3Index.fromText("[8a2a1072b59ffff@2001-01-01 00:00:00+00, 8a2a1072b59ffff@2001-01-02 00:00:00+00]")
                        .toString(),
                TH3IndexSeq.make(List.of(h, h), List.of(T1, T2), true, true).toString());
    }

    @Test
    void circularBufferSet() {
        CBuffer a = CBuffer.fromText("Cbuffer(Point(1 1),0.5)");
        CBuffer b = CBuffer.fromText("Cbuffer(Point(2 2),0.5)");
        assertEquals(CBufferSet.fromText("{\"Cbuffer(Point(1 1),0.5)\", \"Cbuffer(Point(2 2),0.5)\"}").toString(),
                CBufferSet.make(List.of(a, b)).toString());
    }

    /** A null element raises the error of MobilityDB for a text, a time and an object alike. */
    @Test
    void nullElementIsRefused() {
        CBuffer a = CBuffer.fromText("Cbuffer(Point(1 1),0.5)");
        for (org.junit.jupiter.api.function.Executable make : List.<org.junit.jupiter.api.function.Executable>of(
                () -> TextSet.make(Arrays.asList("a", null)),
                () -> TsTzSet.make(Arrays.asList(T1, null)),
                () -> CBufferSet.make(Arrays.asList(a, null)),
                () -> Jsonb.makeTwoArg(Arrays.asList("a", null), Arrays.asList("1", "2")))) {
            assertEquals("null array element not allowed in this context",
                    assertThrows(IllegalArgumentException.class, make).getMessage());
        }
    }

    /** A null value of a JSON object is the JSON null, and a null key to delete names none. */
    @Test
    void nullElementMeosReads() {
        Jsonb made = Jsonb.makeTwoArg(Arrays.asList("a", "b"), Arrays.asList("1", null));
        assertEquals(Jsonb.fromText("{\"a\": \"1\", \"b\": null}").toString(), made.toString());
        assertEquals(Jsonb.fromText("{\"b\": null}").toString(),
                made.deleteArray(Arrays.asList("a", null)).toString());
    }
}
