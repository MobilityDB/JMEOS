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

package boxes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import java.sql.SQLException;
import java.util.stream.Stream;
import functions.*;
import types.FloatSpan;
import types.IntSpan;
import types.MeosObject;
import types.Set;
import types.Span;
import types.SpanSet;
import types.TBox;
import types.TsTzSet;
import types.TsTzSpan;
import types.TsTzSpanSet;
import org.locationtech.jts.io.ParseException;
import utils.TestLogger;


import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(TestLogger.class)
class TBoxTest {

    static error_handler_fn errorHandler = new error_handler();

    /** The time box of a set, span or span set of timestamps, as the hand {@code TBox.from_time}. */
    private static TBox fromTime(MeosObject t) throws Exception {
        if (t instanceof Set) {
            return ((Set) t).toTbox();
        } else if (t instanceof Span) {
            return ((Span) t).toTbox();
        } else if (t instanceof SpanSet) {
            return ((SpanSet) t).toTbox();
        }
        throw new Exception("Operation not supported with this type.");
    }

    static Stream<Arguments> TBox_sources() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBox.fromText("TBOXFLOAT X([1, 2])"),"TBox", "TBOXFLOAT X([1, 2])" ),
                Arguments.of(TBox.fromText("TBOX T([2019-09-01, 2019-09-02])"), "TBox", "TBOX T([2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])" ),
                Arguments.of(TBox.fromText("TBOXFLOAT XT([1, 2],[2019-09-01, 2019-09-02])"),"TBox", "TBOXFLOAT XT([1, 2],[2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])" )
        );
    }

    static Stream<Arguments> TBox_number() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(1, "TBOXINT X([1, 2))","TBox"),
                Arguments.of(1.5f, "TBOXFLOAT X([1.5, 1.5])", "TBox")
        );
    }

    static Stream<Arguments> TBox_span() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(IntSpan.make(1, 2, true, true),"TBox", "TBOXINT X([1, 3))" ),
                Arguments.of(FloatSpan.make(1.5f, 2.5f, true, true),"TBox", "TBOXFLOAT X([1.5, 2.5])" )
        );
    }


    static Stream<Arguments> TBox_time() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TsTzSet.fromText("{2019-09-01, 2019-09-02}"),"TBox", "TBOX T([2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])" ),
                Arguments.of(TsTzSpan.fromText("[2019-09-01, 2019-09-02]"),"TBox", "TBOX T([2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])" ),
                Arguments.of(TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02],[2019-09-03, 2019-09-05]}"), "TBox","TBOX T([2019-09-01 00:00:00+00, 2019-09-05 00:00:00+00])")
        );
    }


    static Stream<Arguments> TBox_basic() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBox.fromText("TBOXFLOAT X([1,2])"),"TBox", "TBOXFLOAT X([1, 2])" ),
                Arguments.of(TBox.fromText("TBOX T([2019-09-01,2019-09-02])"),"TBox", "TBOX T([2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])" ),
                Arguments.of(TBox.fromText("TBOXFLOAT XT([1,2],[2019-09-01,2019-09-02])"), "TBox","TBOXFLOAT XT([1, 2],[2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])")
        );
    }


    static Stream<Arguments> TBox_tofloatspan() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBox.fromText("TBOXFLOAT X([1,2])"),"TBox", FloatSpan.make(1.0f, 2.0f, true, true) ),
                Arguments.of(TBox.fromText("TBOXFLOAT XT([1,2],[2019-09-01,2019-09-02])"), "TBox",FloatSpan.make(1.0f, 2.0f, true, true))
        );
    }

    static Stream<Arguments> TBox_toperiod() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBox.fromText("TBOXFLOAT X([1,2])"),"TBox", TsTzSpan.fromText("[2019-09-08 02:03:00+0, 2019-09-10 02:03:00+0]")),
                Arguments.of(TBox.fromText("TBOXFLOAT XT([1,2],[2019-09-01,2019-09-02])"), "TBox", TsTzSpan.fromText("[2019-09-08 02:03:00+0, 2019-09-10 02:03:00+0]"))
        );
    }

    static Stream<Arguments> TBox_expandfloat() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBox.fromText("TBOXFLOAT X([1,2])"),"TBox", TBox.fromText("TBOXFLOAT X([1, 2])")),
                Arguments.of(TBox.fromText("TBOXFLOAT XT([1,2],[2019-09-01,2019-09-02])"), "TBox", TBox.fromText("TBOXFLOAT XT([1,2],[2019-09-01, 2019-09-02])"))
        );
    }

    static Stream<Arguments> TBox_expandtime() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBox.fromText("TBOXFLOAT X([1,2])"),"TBox", TsTzSpan.fromText("[2019-09-08 02:03:00+0, 2019-09-10 02:03:00+0]")),
                Arguments.of(TBox.fromText("TBOXFLOAT XT([1,2],[2019-09-01,2019-09-02])"), "TBox", TsTzSpan.fromText("[2019-09-08 02:03:00+0, 2019-09-10 02:03:00+0]"))
        );
    }



    static Stream<Arguments> TBox_round() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBox.fromText("TBOXFLOAT X([1.123456789,2.123456789])"),"TBox", TBox.fromText("TBOXFLOAT X([1.12,2.12])")),
                Arguments.of(TBox.fromText("TBOXFLOAT XT([1.123456789,2.123456789],[2019-09-01, 2019-09-03])"), "TBox", TBox.fromText("TBOXFLOAT XT([1.12,2.12],[2019-09-01, 2019-09-03])"))
        );
    }






    /* ---------------------------------------------------------------------------------------- */
    /* ---------------------------------------------------------------------------------------- */
    /* ---------------------------------------------------------------------------------------- */
    /* ---------------------------------------------------------------------------------------- */


    @ParameterizedTest(name = "box={0}, type={1}, expected={2}")
    @MethodSource("TBox_sources")
    public void testStringConstructor(TBox box, String type, String expected) throws ParseException, SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertTrue(box instanceof TBox);
        assertEquals(box.toString(),expected);
    }


    @ParameterizedTest(name = "val={0}, box={1}, type={2}")
    @MethodSource("TBox_number")
    public void testFromValueNConstructor(Number val, String box, String type) throws ParseException, SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TBox new_tb = (val instanceof Integer) ? TBox.fromInt(val.intValue()) : TBox.fromFloat(val.floatValue());
        assertTrue(new_tb instanceof TBox);
        assertEquals(new_tb.toString(),box);
    }


    @ParameterizedTest(name = "sp={0}, type={1}, expected={2}")
    @MethodSource("TBox_span")
    public void testFromSpanConstructor(Span sp, String type, String expected) throws ParseException, SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TBox new_tb = sp.toTbox();
        assertTrue(new_tb instanceof TBox);
        assertEquals(new_tb.toString(),expected);
    }


    @ParameterizedTest(name = "t={0}, type={1}, expected={2}")
    @MethodSource("TBox_time")
    public void testFromTimeConstructor(MeosObject t, String type, String expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TBox new_tb = fromTime(t);
        assertTrue(new_tb instanceof TBox);
        assertEquals(new_tb.toString(),expected);
    }



    @ParameterizedTest(name = "t={0}, type={1}, expected={2}")
    @MethodSource("TBox_time")
    public void testCopyConstructor(MeosObject t, String type, String expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TBox new_tb = fromTime(t);
        assertTrue(new_tb instanceof TBox);
        assertEquals(new_tb.toString(),expected);
    }


    @ParameterizedTest(name = "t={0}, type={1}, expected={2}")
    @MethodSource("TBox_basic")
    public void testCopyConstructor(TBox t, String type, String expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TBox new_tb = t.copy();
        assertTrue(new_tb instanceof TBox);
        assertEquals(new_tb.toString(), t.toString());
    }


    @ParameterizedTest(name = "t={0}, type={1}, expected={2}")
    @MethodSource("TBox_basic")
    public void testStrConstructor(TBox t, String type, String expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertTrue(t instanceof TBox);
        assertEquals(t.toString(), expected);
    }

    @ParameterizedTest(name = "t={0}, type={1}, expected={2}")
    @MethodSource("TBox_tofloatspan")
    public void testStrConstructor(TBox t, String type, Span expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Span z = t.toFloatspan();
        assertTrue(z instanceof FloatSpan);
        assertEquals(((FloatSpan) z).out(15), ((FloatSpan) expected).out(15));
    }




    @ParameterizedTest(name = "t={0}, type={1}, expected={2}")
    @MethodSource("TBox_expandfloat")
    public void testExpandFloat(TBox t, String type, TBox expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TBox tb = t.expandFloat(1.0f);
        assertTrue(tb instanceof TBox);
        assertEquals(t.out(15),expected.out(15));

    }


    @ParameterizedTest(name = "t={0}, type={1}, expected={2}")
    @MethodSource("TBox_round")
    public void testRound(TBox t, String type, TBox expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TBox new_tb = t.round(2);
        System.out.println(t.toString());
        System.out.println(new_tb.toString());
        assertEquals(new_tb.out(15), expected.out(15));
    }
}