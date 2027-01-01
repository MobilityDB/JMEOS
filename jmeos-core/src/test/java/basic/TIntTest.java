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
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.stream.Stream;
import functions.*;
import org.junit.jupiter.params.provider.Arguments;
import types.IntSpan;
import types.NumberTInt;
import types.NumberTimeTInt;
import types.TimeTInt;
import types.IntSpanSet;
import types.MeosObject;
import types.Set;
import types.Span;
import types.SpanSet;
import types.TBox;
import types.TFloat;
import types.TFloatInst;
import types.TFloatSeq;
import types.TFloatSeqSet;
import types.TInt;
import types.TIntInst;
import types.TIntSeq;
import types.TIntSeqSet;
import types.TNumber;
import types.Temporal;
import types.Text;
import types.TsTzSet;
import types.TsTzSpan;
import types.TsTzSpanSet;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(TestLogger.class)
public class TIntTest {


    private static OffsetDateTime utc(int year, int month, int day) {
        return OffsetDateTime.of(year, month, day, 0, 0, 0, 0, ZoneOffset.UTC);
    }

    /** The temporal integer of value "value" on the time frame of "base", a set, span or span set of timestamps. */
    private static Temporal fromBaseTime(int value, MeosObject base) {
        if (base instanceof TsTzSet) {
            return TIntSeq.fromBaseTstzset(value, (Set) base);
        } else if (base instanceof TsTzSpan) {
            return TIntSeq.fromBaseTstzspan(value, (Span) base);
        } else if (base instanceof TsTzSpanSet) {
            return TIntSeqSet.fromBaseTstzspanset(value, (SpanSet) base);
        }
        throw new UnsupportedOperationException("Operation not supported with type " + base.getClass());
    }

    private static Stream<Arguments> frombasetemporal() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TIntInst", "None"),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 0.5@2019-09-02]"), "TIntSeq", "Step"),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 0.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TIntSeqSet", "Step")
        );
    }


    private static Stream<Arguments> frombasetime() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TsTzSet.fromText("{2019-09-01, 2019-09-02}"), "TIntSeq", "Discrete"),
                Arguments.of(TsTzSpan.fromText("[2019-09-01, 2019-09-02]"), "TIntSeq", "Step"),
                Arguments.of(TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02],[2019-09-03, 2019-09-05]}"), "TIntSeqSet", "Step")
        );
    }


    private static Stream<Arguments> fromstring() {
        return Stream.of(
                Arguments.of("1@2019-09-01", "TIntInst", "None", "1@2019-09-01 00:00:00+00"),
                Arguments.of("[1@2019-09-01, 2@2019-09-02]", "TIntSeq", "Step", "[1@2019-09-01 00:00:00+00, 2@2019-09-02 00:00:00+00]"),
                Arguments.of("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}", "TIntSeqSet", "Step", "{[1@2019-09-01 00:00:00+00, 2@2019-09-02 00:00:00+00], [1@2019-09-03 00:00:00+00, 1@2019-09-05 00:00:00+00]}")
        );
    }



    private static Stream<Arguments> fromcopy() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst"),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq"),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet")
        );
    }

    private static Stream<Arguments> totfloat() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", "1@2019-09-01 00:00:00+00"),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", "Interp=Step;[1@2019-09-01 00:00:00+00, 2@2019-09-02 00:00:00+00]"),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", "Interp=Step;{[1@2019-09-01 00:00:00+00, 2@2019-09-02 00:00:00+00], [1@2019-09-03 00:00:00+00, 1@2019-09-05 00:00:00+00]}")
        );
    }



    private static Stream<Arguments> bounding() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TBox.fromText("TBOXINT XT([1,1],[2019-09-01, 2019-09-01])")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", TBox.fromText("TBOXINT XT([1,2],[2019-09-01, 2019-09-02])")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TBox.fromText("TBOXINT XT([1,2],[2019-09-01, 2019-09-05])"))
        );
    }

    private static Stream<Arguments> interp() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", "None"),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", "Step"),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", "Step")
        );
    }


    private static Stream<Arguments> value_span() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", IntSpan.make(1, 1, true, true)),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", IntSpan.make(1, 2, true, true)),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", IntSpan.make(1, 2, true, true))
        );
    }


    private static Stream<Arguments> value_spans() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", IntSpanSet.fromText("{[1,1]}")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", IntSpanSet.fromText("{[1,2]}")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", IntSpanSet.fromText("{[1,2]}"))
        );
    }


    private static Stream<Arguments> start_value() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 1),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 1),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 1)
        );
    }


    private static Stream<Arguments> end_value() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 1),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 2),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 1)
        );
    }


    private static Stream<Arguments> min_value() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 1),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 1),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 1)
        );
    }


    private static Stream<Arguments> max_value() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 1),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 2),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 2)
        );
    }


    private static Stream<Arguments> time() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01]}")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02]}")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02], [2019-09-03, 2019-09-05]}"))
        );
    }


    private static Stream<Arguments> period() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TsTzSpan.fromText("[2019-09-01, 2019-09-01]")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", TsTzSpan.fromText("[2019-09-01, 2019-09-02]")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TsTzSpan.fromText("[2019-09-01, 2019-09-05]"))
        );
    }

    private static Stream<Arguments> num_instant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 1),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq",2),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 4)
        );
    }



    private static Stream<Arguments> start_instant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TInt.fromText("1@2019-09-01")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq",TInt.fromText("1@2019-09-01")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TInt.fromText("1@2019-09-01"))
        );
    }



    private static Stream<Arguments> end_instant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TInt.fromText("1@2019-09-01")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq",TInt.fromText("2@2019-09-02")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TInt.fromText("1@2019-09-05"))
        );
    }


    private static Stream<Arguments> max_instant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TInt.fromText("1@2019-09-01")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq",TInt.fromText("2@2019-09-02")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TInt.fromText("2@2019-09-02"))
        );
    }


    private static Stream<Arguments> instant_n() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), 0, TInt.fromText("1@2019-09-01")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), 1,TInt.fromText("2@2019-09-02")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), 2, TInt.fromText("1@2019-09-03"))
        );
    }



    private static Stream<Arguments> num_timestamps() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), 1, TInt.fromText("1@2019-09-01")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), 2,TInt.fromText("2@2019-09-02")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), 4, TInt.fromText("1@2019-09-03"))
        );
    }



    private static Stream<Arguments> start_timestamps() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), 1, utc(2019, 9, 1)),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), 2, utc(2019, 9, 1)),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), 4, utc(2019, 9, 1))
        );
    }


    private static Stream<Arguments> end_timestamps() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), 1, utc(2019, 9, 1)),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), 2, utc(2019, 9, 2)),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), 4, utc(2019, 9, 5))
        );
    }


    private static Stream<Arguments> hash() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), 440045318, utc(2019, 9, 1)),
//                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), 3589664982l, utc(2019, 9, 2)),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), -1633977015l, utc(2019, 9, 5))
        );
    }


    private static Stream<Arguments> toinstant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TInt.fromText("1@2019-09-01")),
                Arguments.of(TInt.fromText("[1@2019-09-01]"), "TIntSeq", TInt.fromText("1@2019-09-01")),
                Arguments.of(TInt.fromText("{[1@2019-09-01]}"), "TIntSeqSet", TInt.fromText("1@2019-09-01"))
        );
    }


    private static Stream<Arguments> tosequence() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", interpType.INTERP_NONE, TInt.fromText("[1@2019-09-01]")),
//                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", interpType.DISCRETE, TInt.fromText("[1@2019-09-01, 2@2019-09-02]"))
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02]}"), "TIntSeqSet", interpType.INTERP_NONE, TInt.fromText("[1@2019-09-01, 2@2019-09-02]"))
        );
    }


    private static Stream<Arguments> tosequenceset() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", interpType.INTERP_NONE, TInt.fromText("{[1@2019-09-01]}"))
//                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", interpType.STEP, TInt.fromText("{[1@2019-09-01, 2@2019-09-02]}"))
//                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02]}"), "TIntSeqSet", interpType.DISCRETE, TInt.fromText("{[1@2019-09-01, 2@2019-09-02]}"))
        );
    }


    private static Stream<Arguments> insert() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TInt.fromText("{1@2019-09-03}"), TInt.fromText("{1@2019-09-01, 1@2019-09-03}")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02]}"), "TIntSeq", TInt.fromText("[1@2019-09-03]"), TInt.fromText("{[1@2019-09-01, 2@2019-09-02, 1@2019-09-03]}")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TInt.fromText("[1@2019-09-06]"), TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-06]}"))
        );
    }


    private static Stream<Arguments> update() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TInt.fromText("2@2019-09-01"), TInt.fromText("2@2019-09-01")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", TInt.fromText("2@2019-09-01"), TInt.fromText("{[2@2019-09-01], (1@2019-09-01, 2@2019-09-02]}")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TInt.fromText("2@2019-09-01"), TInt.fromText("{[2@2019-09-01], (1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"))
        );
    }


    private static Stream<Arguments> append_sequence() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", TInt.fromText("[1@2019-09-03]"), TInt.fromText("{[1@2019-09-01, 2@2019-09-02], [1@2019-09-03]}")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TInt.fromText("[1@2019-09-06]"), TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05],[1@2019-09-06]}"))
        );
    }


    private static Stream<Arguments> abs() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", TInt.fromText("2@2019-09-01"), TInt.fromText("2@2019-09-01")),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", TInt.fromText("2@2019-09-01"), TInt.fromText("{[2@2019-09-01], (1@2019-09-01, 2@2019-09-02]}")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TInt.fromText("2@2019-09-01"), TInt.fromText("{[2@2019-09-01], (1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"))
        );
    }


    private static Stream<Arguments> delta_value() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", TInt.fromText("2@2019-09-01"), TInt.fromText("[1@2019-09-01, 1@2019-09-02)")),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", TInt.fromText("2@2019-09-01"), TInt.fromText("{[1@2019-09-01, 1@2019-09-02),[0@2019-09-03, 0@2019-09-05)}"))
        );
    }



    private static Stream<Arguments> aEqual() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 1, true ),
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 2, false ),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 1, false ),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 2, false ),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 1, false),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 2, false)
        );
    }



    private static Stream<Arguments> eEqual() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 1, true ),
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 2, false ),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 1, false ),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 2, false ),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 1, false),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 2, false)
        );
    }



    private static Stream<Arguments> eGreaterThan() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 1, false ),
                Arguments.of(TInt.fromText("1@2019-09-01"), "TIntInst", 2, true ),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 1, false ),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TIntSeq", 2, false ),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 1, false),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TIntSeqSet", 2, false)
        );
    }










    /** ---------------------------------------------------------------------------------------------------- */
    /** ---------------------------------------------------------------------------------------------------- */
    /** ---------------------------------------------------------------------------------------------------- */
    /** ---------------------------------------------------------------------------------------------------- */






    @ParameterizedTest(name="source={0}, type={1}, interpolation={2}")
    @MethodSource("frombasetime")
    void testFromBaseTimeConstructor(MeosObject source, String type, String interpolation) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TIntSeq") {
            System.out.println(source.toString());
            Temporal ti = fromBaseTime(1, source);
            System.out.println(ti.toString());
            assertTrue(ti instanceof TIntSeq);
            assertEquals(interpolation, ti.interp());
        } else if (type == "TIntSeqSet") {
            System.out.println(source.toString());
            Temporal ti = fromBaseTime(1, source);
            System.out.println(ti.toString());
            assertTrue(ti instanceof TIntSeqSet);
            assertEquals(interpolation, ti.interp());
        }
    }



    @ParameterizedTest(name ="source={0}, type={1}, interpolation={2}")
    @MethodSource("frombasetemporal")
    void testFromBaseTemporalConstructor(Temporal source, String type, String interpolation) {
        //GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TIntInst"){
            Temporal new_ti = TInt.fromBaseTemp(1,source);
            assertTrue(new_ti instanceof TIntInst);
            assertEquals(new_ti.interp(), interpolation);
        }
        else if (type == "TIntSeq") {
            Temporal new_ti = TInt.fromBaseTemp(1,source);
            assertTrue(new_ti instanceof TIntSeq);
            assertEquals(new_ti.interp(), interpolation);

        } else if (type == "TIntSeqSet") {
            Temporal new_ti = TInt.fromBaseTemp(1,source);
            assertTrue(new_ti instanceof TIntSeqSet);
            assertEquals(new_ti.interp(), interpolation);
        }
    }




    @ParameterizedTest(name ="source={0}, type={1}, interpolation={2}, expected={3}")
    @MethodSource("fromstring")
    void testStringConstructor(String source, String type, String interpolation, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TIntInst"){
            TInt tinst = TInt.fromText(source);
            assertTrue(tinst instanceof TIntInst);
            assertEquals(tinst.interp(), interpolation);
            assertEquals(tinst.toString(),expected);
        }
        else if (type == "TIntSeq") {
            TInt tinst = TInt.fromText(source);
            assertTrue(tinst instanceof TIntSeq);
            assertEquals(tinst.interp(), interpolation);
            assertEquals(tinst.toString(),expected);

        } else if (type == "TIntSeqSet") {
            TInt tinst = TInt.fromText(source);
            assertTrue(tinst instanceof TIntSeqSet);
            assertEquals(tinst.interp(), interpolation);
            assertEquals(tinst.toString(),expected);
        }
    }




    @ParameterizedTest(name ="source={0}, type={1}")
    @MethodSource("fromcopy")
    void testCopyConstructor(Temporal source, String type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TIntInst"){
            TIntInst tb = (TIntInst)source.copy();
            assertEquals(tb.toString(),(((TIntInst) source).toString()));
        }
        else if (type == "TIntSeq") {
            TIntSeq tb = (TIntSeq) source.copy();
            assertEquals(tb.toString(),(((TIntSeq) source).toString()));

        } else if (type == "TIntSeqSet") {
            TIntSeqSet tb = (TIntSeqSet) source.copy();
            assertEquals(tb.toString(),(((TIntSeqSet) source).toString()));
        }
    }



    @ParameterizedTest(name ="source={0}, type={1}, interpolation={2}, expected={3}")
    @MethodSource("fromstring")
    void testString(String source, String type, String interpolation, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TIntInst"){
            TInt tinst = TInt.fromText(source);
            assertEquals(tinst.toString(),expected);
        }
        else if (type == "TIntSeq") {
            TInt tinst = TInt.fromText(source);
            assertEquals(tinst.toString(),expected);

        } else if (type == "TIntSeqSet") {
            TInt tinst = TInt.fromText(source);
            assertEquals(tinst.toString(),expected);
        }
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("totfloat")
    void testToTfloat(TInt source, String type, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TIntInst"){
            TFloatInst tinst = (TFloatInst) source.toTfloat();
            assertEquals(tinst.asText(2),expected);
        }
        else if (type == "TIntSeq") {
            TFloatSeq tinst = (TFloatSeq) source.toTfloat();
            assertEquals(tinst.asText(15),expected);

        } else if (type == "TIntSeqSet") {
            TFloatSeqSet tinst = (TFloatSeqSet) source.toTfloat();
            assertEquals(tinst.asText(15),expected);
        }
    }



    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("bounding")
    void testBoundingBox(Temporal source, String type, TBox expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.toTstzspan().toString(),expected.toTstzspan().toString());
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("interp")
    void testInterpolation(Temporal source, String type, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.interp(),expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("value_span")
    void testValueSpan(TInt source, String type, Span expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.toSpan().toString(),expected.toString());
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("value_spans")
    void testValuesSpan(TInt source, String type, IntSpanSet expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.valuespans().toString(),expected.toString());
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("start_value")
    void testStart_value(TInt source, String type, int expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.startValue(),expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("end_value")
    void testEnd_value(TInt source, String type, int expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.endValue(),expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("min_value")
    void testMin_value(TInt source, String type, int expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.minValue(),expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("max_value")
    void testMax_value(TInt source, String type, int expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.maxValue(),expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("time")
    void testTime(Temporal source, String type, TsTzSpanSet expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.time().toString(),expected.toString());
    }



    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("period")
    void testtstzspan(Temporal source, String type, TsTzSpan expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.toTstzspan().toString(),expected.toString());
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("period")
    void testTimespan(Temporal source, String type, TsTzSpan expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.toTstzspan().toString(),expected.toString());
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("num_instant")
    void testNumInstant(Temporal source, String type, int expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.numInstants(),expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("start_instant")
    void testStartInstant(Temporal source, String type, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TIntInst)source.startInstant()).toString(),((TIntInst)expected.startInstant()).toString());
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("end_instant")
    void testEndInstant(Temporal source, String type, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TIntInst)source.endInstant()).toString(),((TIntInst)expected.endInstant()).toString());
    }



    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("start_instant")
    void testMinInstant(Temporal source, String type, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TIntInst)source.minInstant()).toString(),((TIntInst)expected.minInstant()).toString());
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("max_instant")
    void testMaxInstant(Temporal source, String type, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TIntInst)source.maxInstant()).toString(),((TIntInst)expected.maxInstant()).toString());
    }



    @ParameterizedTest(name ="source={0}, n={1}, expected={2}")
    @MethodSource("instant_n")
    void testInstant_n(Temporal source, int n, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TIntInst)source.instantN(n + 1)).toString(),((TIntInst)expected).toString());
    }


    @ParameterizedTest(name ="source={0}, n={1}, expected={2}")
    @MethodSource("num_timestamps")
    void testNumTimestamps(Temporal source, int n, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.numTimestamps(),n);
    }


    @ParameterizedTest(name ="source={0}, n={1}, expected={2}")
    @MethodSource("start_timestamps")
    void testStartTimestamps(Temporal source, int n, OffsetDateTime expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.startTimestamptz(),expected);
    }


    @ParameterizedTest(name ="source={0}, n={1}, expected={2}")
    @MethodSource("end_timestamps")
    void testEndTimestamps(Temporal source, int n, OffsetDateTime expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.endTimestamptz(),expected);
    }


    @ParameterizedTest(name ="source={0}, n={1}, expected={2}")
    @MethodSource("hash")
    void testHash(Temporal source, long n, OffsetDateTime expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals((long) source.hash(),n);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("toinstant")
    void testToinstant(Temporal source, String type, TIntInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = source.asTinstant();
        assertTrue(tmp instanceof TIntInst);
        assertEquals(tmp.toString(),expected.toString());

    }



    @ParameterizedTest(name ="source={0}, type={1}, interp={2}, expected={3}")
    @MethodSource("tosequence")
    void testTosequence(Temporal source, String type, interpType interp, TIntSeq expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        System.out.println(source.asTsequence(GeneratedFunctions.interptype_name(interp.getValue())).startTimestamptz());
        Temporal tmp = source.asTsequence(GeneratedFunctions.interptype_name(interp.getValue()));
        assertTrue(tmp instanceof TIntSeq);
        assertEquals(tmp.toString(),expected.toString());
    }


    @ParameterizedTest(name ="source={0}, type={1}, interp={2}, expected={3}")
    @MethodSource("tosequenceset")
    void testTosequenceset(Temporal source, String type, interpType interp, TIntSeqSet expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        System.out.println(source.asTsequenceset(GeneratedFunctions.interptype_name(interp.getValue())).startTimestamptz());
        Temporal tmp = source.asTsequenceset(GeneratedFunctions.interptype_name(interp.getValue()));
        assertTrue(tmp instanceof TIntSeqSet);
        assertEquals(tmp.toString(),expected.toString());

    }



    @ParameterizedTest(name ="source={0}, type={1}, tseq={2}, expected={3}")
    @MethodSource("insert")
    void testInsert(Temporal source, String type, Temporal tseq, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = source.insert(tseq, true);
        assertEquals(tmp.toString(), expected.toString());
    }




    @ParameterizedTest(name ="source={0}, type={1}, tseq={2}, expected={3}")
    @MethodSource("update")
    void testUpdate(Temporal source, String type, TIntInst tseq, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = source.update(tseq, true);
        assertEquals(tmp.toString(), expected.toString());
    }

    @ParameterizedTest(name ="source={0}, type={1}, tseq={2}, expected={3}")
    @MethodSource("append_sequence")
    void testAppendSequence(Temporal source, String type, TIntSeq tseq, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = source.appendTsequence(tseq, false);
        assertEquals(tmp.toString(), expected.toString());
    }

    @ParameterizedTest(name ="source={0}, type={1}, tseq={2}, expected={3}")
    @MethodSource("abs")
    void testAbs(Temporal source, String type, TIntInst tseq, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TIntInst"){
            Temporal tmp = ((TNumber) source).abs();
            assertEquals(((TIntInst)tmp).toString(), ((TIntInst)source).toString());
        } else if (type == "TIntSeq") {
            Temporal tmp = ((TNumber) source).abs();
            assertEquals(((TIntSeq)tmp).toString(), ((TIntSeq)source).toString());
        } else if (type == "TIntSeqSet") {
            Temporal tmp = ((TNumber) source).abs();
            assertEquals(((TIntSeqSet)tmp).toString(), ((TIntSeqSet)source).toString());
        }
    }


    @ParameterizedTest(name ="source={0}, type={1}, tseq={2}, expected={3}")
    @MethodSource("delta_value")
    void testDeltaValue(Temporal source, String type, TIntInst tseq, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TIntInst"){
            Temporal tmp = ((TNumber) source).deltaValue();
            assertEquals(((TIntInst)tmp).toString(), ((TIntInst)expected).toString());
        } else if (type == "TIntSeq") {
            Temporal tmp = ((TNumber) source).deltaValue();
            assertEquals(((TIntSeq)tmp).toString(), ((TIntSeq)expected).toString());
        } else if (type == "TIntSeqSet") {
            Temporal tmp = ((TNumber) source).deltaValue();
            assertEquals(((TIntSeqSet)tmp).toString(), ((TIntSeqSet)expected).toString());
        }
    }



    @ParameterizedTest(name ="source={0}, type={1}, arg={2}, expected={3}")
    @MethodSource("aEqual")
    void testAlwaysEqual(Temporal source, String type, int arg, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        System.out.println(!(((TInt)source).eEqual(arg) > 0));
        System.out.println(expected);
        assertEquals(((TInt)source).aEqual(arg) > 0,expected);
        assertEquals(((TInt)source).eNotEqual(arg) > 0,! expected);
    }




    @ParameterizedTest(name ="source={0}, type={1}, arg={2}, expected={3}")
    @MethodSource("eEqual")
    void testEverEqual(Temporal source, String type, int arg, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TInt)source).eNotEqual(arg) > 0,!expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, arg={2}, expected={3}")
    @MethodSource("eGreaterThan")
    void testEverGreater(Temporal source, String type, int arg, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TInt)source).aLessThan(arg) > 0,expected);
        assertEquals(!(((TInt)source).eGreaterEqual(arg) > 0),expected);
        assertEquals(((TInt)source).eGreaterEqual(arg) > 0,! expected);
    }



    @org.junit.jupiter.api.Test
    void testValueSplit() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        java.util.List<NumberTInt> fragments = ((TInt) TInt.fromText("[1@2019-09-01, 5@2019-09-02]"))
            .valueSplit(2, 0, true);
        assertEquals(2, fragments.size());
        assertEquals(0, fragments.get(0).number());
        assertEquals("{[1@2019-09-01 00:00:00+00, 1@2019-09-02 00:00:00+00)}", fragments.get(0).tnumber().toString());
        assertEquals(4, fragments.get(1).number());
        assertEquals("{[5@2019-09-02 00:00:00+00]}", fragments.get(1).tnumber().toString());
    }

    @org.junit.jupiter.api.Test
    void testTimeSplit() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TInt source = (TInt) TInt.fromText("[1@2019-09-01, 5@2019-09-03]");
        OffsetDateTime start = source.startTimestamptz();
        java.time.Duration nth = java.time.Duration.between(start, source.endTimestamptz()).dividedBy(2);
        for (java.util.List<TimeTInt> fragments : java.util.List.of(
                source.timeSplit(java.time.Duration.ofDays(1), OffsetDateTime.of(2019, 9, 1, 0, 0, 0, 0, ZoneOffset.UTC), true,
                    Text.fromCstring("UTC")),
                source.timeSplit(nth, start, true, Text.fromCstring("UTC")))) {
            // The upper border lies on a bucket boundary and, the border included, holds its
            // own fragment, so the fragments cover the whole value; each row states its bin.
            assertEquals(3, fragments.size());
            for (int i = 0; i < 3; i++) {
                assertEquals(OffsetDateTime.of(2019, 9, 1 + i, 0, 0, 0, 0, ZoneOffset.UTC),
                    fragments.get(i).time().withOffsetSameInstant(ZoneOffset.UTC));
            }
            assertEquals("[1@2019-09-01 00:00:00+00, 1@2019-09-02 00:00:00+00)", fragments.get(0).temp().toString());
            assertEquals("[1@2019-09-02 00:00:00+00, 1@2019-09-03 00:00:00+00)", fragments.get(1).temp().toString());
            assertEquals("[5@2019-09-03 00:00:00+00]", fragments.get(2).temp().toString());
        }
    }

    @org.junit.jupiter.api.Test
    void testTimeSplitInZone() {
        // The bins are the days of the zone: midnight in Brussels is 22:00 UTC in summer, and
        // 23:00 UTC from 27 October 2019 on, when the clock goes back an hour.
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TInt source = (TInt) TInt.fromText("[1@2019-10-26 12:00:00, 5@2019-10-28 12:00:00]");
        java.util.List<TimeTInt> fragments = source.timeSplit(java.time.Duration.ofDays(1),
            OffsetDateTime.of(2019, 9, 30, 22, 0, 0, 0, ZoneOffset.UTC), true, Text.fromCstring("Europe/Brussels"));
        assertEquals(java.util.List.of(OffsetDateTime.of(2019, 10, 25, 22, 0, 0, 0, ZoneOffset.UTC),
                OffsetDateTime.of(2019, 10, 26, 22, 0, 0, 0, ZoneOffset.UTC),
                OffsetDateTime.of(2019, 10, 27, 23, 0, 0, 0, ZoneOffset.UTC)),
            fragments.stream().map(f -> f.time().withOffsetSameInstant(ZoneOffset.UTC)).toList());
    }

    @org.junit.jupiter.api.Test
    void testValueTimeSplit() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TInt source = (TInt) TInt.fromText("[1@2019-09-01, 5@2019-09-03]");
        java.time.Duration day = java.time.Duration.ofDays(1);
        for (OffsetDateTime start : java.util.List.of(OffsetDateTime.of(2019, 9, 1, 0, 0, 0, 0, ZoneOffset.UTC),
                OffsetDateTime.of(2000, 1, 3, 0, 0, 0, 0, ZoneOffset.UTC))) {
            java.util.List<NumberTimeTInt> fragments = source.valueTimeSplit(2, day, 0, start, true, Text.fromCstring("UTC"));
            assertEquals(3, fragments.size());
            assertEquals(java.util.List.of(0, 0, 4), fragments.stream().map(NumberTimeTInt::number).toList());
            assertEquals(OffsetDateTime.of(2019, 9, 2, 0, 0, 0, 0, ZoneOffset.UTC),
                fragments.get(1).time().withOffsetSameInstant(ZoneOffset.UTC));
            assertEquals("{[1@2019-09-01 00:00:00+00, 1@2019-09-02 00:00:00+00)}", fragments.get(0).tnumber().toString());
            assertEquals("{[1@2019-09-02 00:00:00+00, 1@2019-09-03 00:00:00+00)}", fragments.get(1).tnumber().toString());
            assertEquals("{[5@2019-09-03 00:00:00+00]}", fragments.get(2).tnumber().toString());
        }
        java.util.List<NumberTimeTInt> fragments = source.valueTimeSplit(2, day, 0,
            OffsetDateTime.of(2019, 9, 1, 12, 0, 0, 0, ZoneOffset.UTC), true, Text.fromCstring("UTC"));
        assertEquals(4, fragments.size());
        assertEquals(OffsetDateTime.of(2019, 8, 31, 12, 0, 0, 0, ZoneOffset.UTC),
            fragments.get(0).time().withOffsetSameInstant(ZoneOffset.UTC));
        assertEquals("{[1@2019-09-01 00:00:00+00, 1@2019-09-01 12:00:00+00)}", fragments.get(0).tnumber().toString());
        assertEquals("{[1@2019-09-01 12:00:00+00, 1@2019-09-02 12:00:00+00)}", fragments.get(1).tnumber().toString());
        assertEquals("{[1@2019-09-02 12:00:00+00, 1@2019-09-03 00:00:00+00)}", fragments.get(2).tnumber().toString());
        assertEquals("{[5@2019-09-03 00:00:00+00]}", fragments.get(3).tnumber().toString());
    }

    @org.junit.jupiter.api.Test
    void testValueSet() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals("{1, 2}", TInt.fromText("[1@2019-09-01, 2@2019-09-02]").valueset().toString());
    }
}
