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

import org.junit.jupiter.params.provider.Arguments;
import types.FloatSpan;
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
import types.TNumber;
import types.Temporal;
import types.TsTzSet;
import types.TsTzSpan;
import types.TsTzSpanSet;
import functions.*;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(TestLogger.class)
public class TFloatTest {


    private static OffsetDateTime utc(int year, int month, int day) {
        return OffsetDateTime.of(year, month, day, 0, 0, 0, 0, ZoneOffset.UTC);
    }

    /** The name MEOS gives the interpolation "interp", as temporal_interp writes it. */
    private static String interpName(interpType interp) {
        switch (interp) {
            case INTERP_NONE: return "None";
            case DISCRETE: return "Discrete";
            case STEP: return "Step";
            default: return "Linear";
        }
    }

    /** The temporal float of value "value" on the time frame of "base", a set, span or span set of timestamps. */
    private static Temporal fromBaseTime(double value, MeosObject base, interpType interpolation) {
        if (base instanceof TsTzSet) {
            return TFloatSeq.fromBaseTstzset(value, (Set) base);
        } else if (base instanceof TsTzSpan) {
            return TFloatSeq.fromBaseTstzspan(value, (Span) base, GeneratedFunctions.interptype_name(interpolation.getValue()));
        } else if (base instanceof TsTzSpanSet) {
            return TFloatSeqSet.fromBaseTstzspanset(value, (SpanSet) base, GeneratedFunctions.interptype_name(interpolation.getValue()));
        }
        throw new UnsupportedOperationException("Operation not supported with type " + base.getClass());
    }

    private static Stream<Arguments> frombasetemporal() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TInt.fromText("1@2019-09-01"), "TFloatInst", interpType.INTERP_NONE),
                Arguments.of(TInt.fromText("[1@2019-09-01, 2@2019-09-02]"), "TFloatSeq", interpType.LINEAR),
                Arguments.of(TInt.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"), "TFloatSeqSet", interpType.LINEAR)
        );
    }


    private static Stream<Arguments> frombasetime() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TsTzSet.fromText("{2019-09-01, 2019-09-02}"), "TFloatSeq", interpType.DISCRETE),
                Arguments.of(TsTzSpan.fromText("[2019-09-01, 2019-09-02]"), "TFloatSeq", interpType.LINEAR),
                Arguments.of(TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02],[2019-09-03, 2019-09-05]}"), "TFloatSeqSet", interpType.LINEAR)
        );
    }


    private static Stream<Arguments> fromstring() {
        return Stream.of(
                Arguments.of("1.5@2019-09-01", "TFloatInst", interpType.INTERP_NONE, "1.5@2019-09-01 00:00:00+00"),
                Arguments.of("[1.5@2019-09-01, 2.5@2019-09-02]", "TFloatSeq", interpType.LINEAR, "[1.5@2019-09-01 00:00:00+00, 2.5@2019-09-02 00:00:00+00]"),
                Arguments.of("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}", "TFloatSeqSet", interpType.LINEAR, "{[1.5@2019-09-01 00:00:00+00, 2.5@2019-09-02 00:00:00+00], [1.5@2019-09-03 00:00:00+00, 1.5@2019-09-05 00:00:00+00]}")
        );
    }



    private static Stream<Arguments> fromcopy() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst"),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq"),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet")
                //Arguments.of(TFloat.fromText("Interp=Step;{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]"), "TFloatInst")
        );
    }

    private static Stream<Arguments> totint() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", "1@2019-09-01 00:00:00+00")
                //Arguments.of(TFloat.fromText("{1.5@2019-09-01, 2.5@2019-09-02}"), "TFloatSeq", "[1@2019-09-01 00:00:00+00, 2@2019-09-02 00:00:00+00]"),
                //Arguments.of(TFloat.fromText("Interp=Step;{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", "{[1@2019-09-01 00:00:00+00, 2@2019-09-02 00:00:00+00], [1@2019-09-03 00:00:00+00, 1@2019-09-05 00:00:00+00]}")
        );
    }



    private static Stream<Arguments> bounding() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", TBox.fromText("TBOXFLOAT XT([1.5,1.5],[2019-09-01, 2019-09-01])")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", TBox.fromText("TBOXFLOAT XT([1.5,2.5],[2019-09-01, 2019-09-02])")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", TBox.fromText("TBOXFLOAT XT([1.5,2.5],[2019-09-01, 2019-09-05])"))
        );
    }



    private static Stream<Arguments> interp() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", interpType.INTERP_NONE),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", interpType.LINEAR),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", interpType.LINEAR)
        );
    }


    private static Stream<Arguments> value_span() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", FloatSpan.make(1.5f, 1.5f, true, true)),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", FloatSpan.make(1.5f, 2.5f, true, true)),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", FloatSpan.make(1.5f, 2.5f, true, true))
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
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 1.5f),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", 1.5f),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 1.5f)
        );
    }


    private static Stream<Arguments> end_value() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 1.5f),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", 2.5f),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 1.5f)
        );
    }


    private static Stream<Arguments> min_value() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 1.5f),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", 1.5f),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 1.5f)
        );
    }


    private static Stream<Arguments> max_value() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TIntInst", 1.5f),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TIntSeq", 2.5f),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TIntSeqSet", 2.5f)
        );
    }


    private static Stream<Arguments> time() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01]}")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02]}")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02], [2019-09-03, 2019-09-05]}"))
        );
    }


    private static Stream<Arguments> period() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", TsTzSpan.fromText("[2019-09-01, 2019-09-01]")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", TsTzSpan.fromText("[2019-09-01, 2019-09-02]")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", TsTzSpan.fromText("[2019-09-01, 2019-09-05]"))
        );
    }

    private static Stream<Arguments> num_instant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 1),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq",2),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 4)
        );
    }



    private static Stream<Arguments> start_instant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TIntInst", TFloat.fromText("1.5@2019-09-01")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TIntSeq",TFloat.fromText("1.5@2019-09-01")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TIntSeqSet", TFloat.fromText("1.5@2019-09-01"))
        );
    }



    private static Stream<Arguments> end_instant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", TFloat.fromText("1.5@2019-09-01")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq",TFloat.fromText("2.5@2019-09-02")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", TFloat.fromText("1.5@2019-09-05"))
        );
    }


    private static Stream<Arguments> max_instant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", TFloat.fromText("1.5@2019-09-01")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq",TFloat.fromText("2.5@2019-09-02")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", TFloat.fromText("2.5@2019-09-02"))
        );
    }


    private static Stream<Arguments> instant_n() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), 0, TFloat.fromText("1.5@2019-09-01")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), 1,TFloat.fromText("2.5@2019-09-02")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), 2, TFloat.fromText("1.5@2019-09-03"))
        );
    }



    private static Stream<Arguments> num_timestamps() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), 1, TInt.fromText("1@2019-09-01")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), 2,TInt.fromText("2@2019-09-02")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), 4, TInt.fromText("1@2019-09-03"))
        );
    }



    private static Stream<Arguments> start_timestamps() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), 1, utc(2019, 9, 1)),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), 2, utc(2019, 9, 1)),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), 4, utc(2019, 9, 1))
        );
    }


    private static Stream<Arguments> end_timestamps() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), 1, utc(2019, 9, 1)),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), 2, utc(2019, 9, 2)),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), 4, utc(2019, 9, 5))
        );
    }


    private static Stream<Arguments> hash() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), 1307112109, utc(2019, 9, 1)),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), -1130512577, utc(2019, 9, 2))
//                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), 4247071962l, utc(2019, 9, 5))
        );
    }


    private static Stream<Arguments> toinstant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", TFloat.fromText("1.5@2019-09-01")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01]"), "TFloatSeq", TFloat.fromText("1.5@2019-09-01")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01]}"), "TFloatSeqSet", TFloat.fromText("1.5@2019-09-01"))
        );
    }


    private static Stream<Arguments> tosequence() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", interpType.LINEAR, TFloat.fromText("[1.5@2019-09-01]")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", interpType.LINEAR, TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02]}"), "TFloatSeqSet", interpType.LINEAR, TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"))
        );
    }


    private static Stream<Arguments> tosequenceset() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", interpType.LINEAR, TFloat.fromText("{[1.5@2019-09-01]}")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", interpType.LINEAR, TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02]}")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02]}"), "TFloatSeqSet", interpType.LINEAR, TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02]}"))
        );
    }


    private static Stream<Arguments> insert() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                //Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", TFloat.fromText("{1.5@2019-09-03}"), TFloat.fromText("{1.5@2019-09-01, 1.5@2019-09-03}"))
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", TFloat.fromText("[1.5@2019-09-03]"), TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02, 1.5@2019-09-03]")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TIntSeqSet", TFloat.fromText("[1.5@2019-09-06]"), TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05],[1.5@2019-09-06]}"))
        );
    }


    private static Stream<Arguments> update() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", TFloat.fromText("2.5@2019-09-01"), TFloat.fromText("2.5@2019-09-01")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", TFloat.fromText("2.5@2019-09-01"), TFloat.fromText("{[2.5@2019-09-01], (1.5@2019-09-01, 2.5@2019-09-02]}")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", TFloat.fromText("2.5@2019-09-01"), TFloat.fromText("{[2.5@2019-09-01], (1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"))
        );
    }


    private static Stream<Arguments> append_sequence() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", TFloat.fromText("[1.5@2019-09-03]"), TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02], [1.5@2019-09-03]}")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", TFloat.fromText("[1.5@2019-09-06]"), TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05],[1.5@2019-09-06]}"))
        );
    }


    private static Stream<Arguments> abs() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", TFloat.fromText("2.5@2019-09-01"), TFloat.fromText("2.5@2019-09-01")),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", TFloat.fromText("2.5@2019-09-01"), TFloat.fromText("{[2.5@2019-09-01], (1.5@2019-09-01, 2.5@2019-09-02]}")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", TFloat.fromText("2.5@2019-09-01"), TFloat.fromText("{[2.5@2019-09-01], (1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"))
        );
    }

    /*
    private static Stream<Arguments> delta_value() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", TFloat.fromText("Interp=Step;[1@2019-09-01, 1@2019-09-02)")),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", TFloat.fromText("Interp=Step;{[1@2019-09-01, 1@2019-09-02),[0@2019-09-03, 0@2019-09-05)}"))
        );
    }

     */



    private static Stream<Arguments> aEqual() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 1.5f, true ),
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 2.5f, false ),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", 1.5f, false ),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", 2.5f, false ),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 1.5f, false),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 2.5f, false)
        );
    }



    private static Stream<Arguments> eEqual() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 1.5f, true ),
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 2.5f, false ),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", 1.5f, true ),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", 2.5f, true ),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 1.5f, true),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 2.5f, true)
        );
    }



    private static Stream<Arguments> eGreaterThan() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 1.5f, false ),
                Arguments.of(TFloat.fromText("1.5@2019-09-01"), "TFloatInst", 2.5f, true ),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", 1.5f, false ),
                Arguments.of(TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]"), "TFloatSeq", 2.5f, false ),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 1.5f, false),
                Arguments.of(TFloat.fromText("{[1.5@2019-09-01, 2.5@2019-09-02],[1.5@2019-09-03, 1.5@2019-09-05]}"), "TFloatSeqSet", 2.5f, false)
        );
    }










    /** ---------------------------------------------------------------------------------------------------- */
    /** ---------------------------------------------------------------------------------------------------- */
    /** ---------------------------------------------------------------------------------------------------- */
    /** ---------------------------------------------------------------------------------------------------- */






    @ParameterizedTest(name="source={0}, type={1}, interpolation={2}")
    @MethodSource("frombasetime")
    void testFromBaseTimeConstructor(MeosObject source, String type, interpType interpolation) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TFloatSeq") {
            Temporal ti = fromBaseTime(1.5f, source, interpolation);
            assertTrue(ti instanceof TFloatSeq);
            System.out.println(((TFloat) ti).asText(15));
            assertEquals(interpName(interpolation), ti.interp());
        } else if (type == "TFloatSeqSet") {
            Temporal ti = fromBaseTime(1.5f, source, interpolation);
            assertTrue(ti instanceof TFloatSeqSet);
            System.out.println(((TFloat) ti).asText(15));
            assertEquals(interpName(interpolation), ti.interp());
        }
    }



    @ParameterizedTest(name ="source={0}, type={1}, interpolation={2}")
    @MethodSource("frombasetemporal")
    void testFromBaseTemporalConstructor(Temporal source, String type, interpType interpolation) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TFloatInst"){
            Temporal new_ti = TFloat.fromBaseTemp(1.5f,source);
            assertTrue(new_ti instanceof TFloatInst);
            assertEquals(new_ti.interp(), interpName(interpolation));
        }
        else if (type == "TFloatSeq") {
            Temporal new_ti = TFloat.fromBaseTemp(1.5f,source);
            assertTrue(new_ti instanceof TFloatSeq);
            assertEquals(new_ti.interp(), interpName(interpolation));

        } else if (type == "TFloatSeqSet") {
            Temporal new_ti = TFloat.fromBaseTemp(1.5f,source);
            assertTrue(new_ti instanceof TFloatSeqSet);
            assertEquals(new_ti.interp(), interpName(interpolation));
        }
    }




    @ParameterizedTest(name ="source={0}, type={1}, interpolation={2}, expected={3}")
    @MethodSource("fromstring")
    void testStringConstructor(String source, String type, interpType interpolation, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TFloatInst"){
            TFloat tinst = TFloat.fromText(source);
            assertTrue(tinst instanceof TFloatInst);
            assertEquals(tinst.interp(), interpName(interpolation));
            assertEquals(tinst.asText(15),expected);
        }
        else if (type == "TFloatSeq") {
            TFloat tinst = TFloat.fromText(source);
            assertTrue(tinst instanceof TFloatSeq);
            assertEquals(tinst.interp(), interpName(interpolation));
            assertEquals(tinst.asText(15),expected);

        } else if (type == "TFloatSeqSet") {
            TFloat tinst = TFloat.fromText(source);
            assertTrue(tinst instanceof TFloatSeqSet);
            assertEquals(tinst.interp(), interpName(interpolation));
            assertEquals(tinst.asText(15),expected);
        }
    }



    @ParameterizedTest(name ="source={0}, type={1}")
    @MethodSource("fromcopy")
    void testCopyConstructor(Temporal source, String type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TFloatInst"){
            TFloatInst tb = (TFloatInst)source.copy();
            assertEquals(tb.asText(15),(((TFloatInst) source).asText(15)));
        }
        else if (type == "TFloatSeq") {
            TFloatSeq tb = (TFloatSeq) source.copy();
            assertEquals(tb.asText(15),(((TFloatSeq) source).asText(15)));

        } else if (type == "TFloatSeqSet") {
            TFloatSeqSet tb = (TFloatSeqSet) source.copy();
            assertEquals(tb.asText(15),(((TFloatSeqSet) source).asText(15)));
        }
    }



    @ParameterizedTest(name ="source={0}, type={1}, interpolation={2}, expected={3}")
    @MethodSource("fromstring")
    void testString(String source, String type, interpType interpolation, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TFloatInst"){
            TFloat tinst = TFloat.fromText(source);
            assertEquals(tinst.asText(15),expected);
        }
        else if (type == "TFloatSeq") {
            TFloat tinst = TFloat.fromText(source);
            assertEquals(tinst.asText(15),expected);

        } else if (type == "TFloatSeqSet") {
            TFloat tinst = TFloat.fromText(source);
            assertEquals(tinst.asText(15),expected);
        }
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("totint")
    void testToTInt(TFloat source, String type, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TFloatInst"){
            Temporal tinst = source.toTint();
            assertEquals(tinst.toString(),expected);
        }
        else if (type == "TFloatSeq") {
            Temporal tinst = source.toTint();
            System.out.println("here");
            assertEquals(tinst.toString(),expected);

        } else if (type == "TFloatSeqSet") {
            Temporal tinst = source.toTint();
            System.out.println("here");
            assertEquals(tinst.toString(),expected);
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
    void testInterpolation(Temporal source, String type, interpType expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.interp(),interpName(expected));
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("value_span")
    void testValueSpan(TFloat source, String type, Span expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.toSpan().asText(15),expected.asText(15));
    }

/*
    @ParameterizedTest(name ="Test values span ")
    @MethodSource("value_spans")
    void testValuesSpan(TInt source, String type, IntSpanSet expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.valuespans().toString(),expected.toString());
    }
 */


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("start_value")
    void testStart_value(TFloat source, String type, float expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.startValue(),expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("end_value")
    void testEnd_value(TFloat source, String type, float expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.endValue(),expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("min_value")
    void testMin_value(TFloat source, String type, float expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.minValue(),expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("max_value")
    void testMax_value(TFloat source, String type, float expected) {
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
        assertEquals(((TFloatInst)source.startInstant()).asText(15),((TFloatInst)expected.startInstant()).asText(15));
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("end_instant")
    void testEndInstant(Temporal source, String type, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TFloatInst)source.endInstant()).asText(15),((TFloatInst)expected.endInstant()).asText(15));
    }



    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("start_instant")
    void testMinInstant(Temporal source, String type, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TFloatInst)source.minInstant()).asText(15),((TFloatInst)expected.minInstant()).asText(15));
    }


    @ParameterizedTest(name ="source={0}, type={1}, expected={2}")
    @MethodSource("max_instant")
    void testMaxInstant(Temporal source, String type, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TFloatInst)source.maxInstant()).asText(15),((TFloatInst)expected.maxInstant()).asText(15));
    }



    @ParameterizedTest(name ="source={0}, n={1}, expected={2}")
    @MethodSource("instant_n")
    void testInstant_n(Temporal source, int n, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TFloatInst)source.instantN(n + 1)).asText(15),((TFloatInst)expected).asText(15));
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
    void testToinstant(Temporal source, String type, TFloatInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = source.asTinstant();
        assertTrue(tmp instanceof TFloatInst);
        assertEquals(((TFloat) tmp).asText(15),expected.asText(15));
    }



    @ParameterizedTest(name ="source={0}, type={1}, interp={2}, expected={3}")
    @MethodSource("tosequence")
    void testTosequence(Temporal source, String type, interpType interp, TFloatSeq expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = source.asTsequence(GeneratedFunctions.interptype_name(interp.getValue()));
        assertTrue(tmp instanceof TFloatSeq);
        assertEquals(((TFloat) tmp).asText(15),expected.asText(15));
    }


    @ParameterizedTest(name ="source={0}, type={1}, interp={2}, expected={3}")
    @MethodSource("tosequenceset")
    void testTosequenceset(Temporal source, String type, interpType interp, TFloatSeqSet expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = source.asTsequenceset(GeneratedFunctions.interptype_name(interp.getValue()));
        assertTrue(tmp instanceof TFloatSeqSet);
        assertEquals(interpName(interp), tmp.interp());
        assertEquals(((TFloat) tmp).asText(15),expected.asText(15));
    }



    @ParameterizedTest(name ="source={0}, type={1}, tseq={2}, expected={3}")
    @MethodSource("insert")
    void testInsert(Temporal source, String type, Temporal tseq, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TFloatInst"){
            Temporal tmp = source.insert(tseq, true);
            assertEquals(((TFloat) tmp).asText(15), ((TFloat)expected).asText(15));
        } else if (type == "TFloatSeq") {
            Temporal tmp = source.insert(tseq, true);
            assertEquals(((TFloat) tmp).asText(15), ((TFloat)expected).asText(15));
        } else if (type == "TFloatSeqSet") {
            Temporal tmp = source.insert(tseq, true);
            assertEquals(((TFloat) tmp).asText(15), ((TFloat)expected).asText(15));
        }
    }




    @ParameterizedTest(name ="source={0}, type={1}, tseq={2}, expected={3}")
    @MethodSource("update")
    void testUpdate(Temporal source, String type, TFloatInst tseq, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TFloatInst"){
            Temporal tmp = source.update(tseq, true);
            assertEquals(((TFloat) tmp).asText(15), ((TFloat)expected).asText(15));
        } else if (type == "TFloatSeq") {
            Temporal tmp = source.update(tseq, true);
            assertEquals(((TFloat) tmp).asText(15), ((TFloat)expected).asText(15));
        } else if (type == "TFloatSeqSet") {
            Temporal tmp = source.update(tseq, true);
            assertEquals(((TFloat) tmp).asText(15), ((TFloat)expected).asText(15));
        }
    }

    @ParameterizedTest(name ="source={0}, type={1}, tseq={2}, expected={3}")
    @MethodSource("append_sequence")
    void testAppendSequence(Temporal source, String type, TFloatSeq tseq, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TFloatSeq") {
            Temporal tmp = source.appendTsequence(tseq, false);
            assertEquals(((TFloat) tmp).asText(15), ((TFloat)expected).asText(15));
        } else if (type == "TFloatSeqSet") {
            Temporal tmp = source.appendTsequence(tseq, false);
            assertEquals(((TFloat) tmp).asText(15), ((TFloat)expected).asText(15));
        }
    }

    @ParameterizedTest(name ="source={0}, type={1}, tseq={2}, expected={3}")
    @MethodSource("abs")
    void testAbs(Temporal source, String type, TFloatInst tseq, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TFloatInst"){
            Temporal tmp = ((TNumber) source).abs();
            assertEquals(((TFloatInst)tmp).asText(15), ((TFloatInst)source).asText(15));
        } else if (type == "TFloatSeq") {
            Temporal tmp = ((TNumber) source).abs();
            assertEquals(((TFloatSeq)tmp).asText(15), ((TFloatSeq)source).asText(15));
        } else if (type == "TFloatSeqSet") {
            Temporal tmp = ((TNumber) source).abs();
            assertEquals(((TFloatSeqSet)tmp).asText(15), ((TFloatSeqSet)source).asText(15));
        }
    }

/*
    @ParameterizedTest(name ="Test delta value method")
    @MethodSource("delta_value")
    void testDeltaValue(Temporal source, String type, Temporal expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TFloatInst"){
            Temporal tmp = ((TNumber) source).deltaValue();
            assertEquals(((TFloat)tmp).asText(15), ((TFloat)expected).asText(15));
        } else if (type == "TFloatSeq") {
            Temporal tmp = ((TNumber) source).deltaValue();
            assertEquals(((TFloat)tmp).asText(15), ((TFloat)expected).asText(15));
        } else if (type == "TFloatSeqSet") {
            Temporal tmp = ((TNumber) source).deltaValue();
            assertEquals(((TFloat)tmp).asText(15), ((TFloat)expected).asText(15));
        }
    }
 */



    @ParameterizedTest(name ="source={0}, type={1}, arg={2}, expected={3}")
    @MethodSource("aEqual")
    void testAlwaysEqual(Temporal source, String type, float arg, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TFloat)source).aEqual(arg) > 0,expected);
        assertEquals(!(((TFloat)source).eNotEqual(arg) > 0),expected);
        assertEquals(((TFloat)source).eNotEqual(arg) > 0,! expected);
    }




    @ParameterizedTest(name ="source={0}, type={1}, arg={2}, expected={3}")
    @MethodSource("eEqual")
    void testEverEqual(Temporal source, String type, float arg, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TFloat)source).eEqual(arg) > 0,expected);
        assertEquals(((TFloat)source).aNotEqual(arg) > 0,!expected);
        assertEquals(!(((TFloat)source).eEqual(arg) > 0),! expected);
    }


    @ParameterizedTest(name ="source={0}, type={1}, arg={2}, expected={3}")
    @MethodSource("eGreaterThan")
    void testEverGreater(Temporal source, String type, float arg, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TFloat)source).aLessThan(arg) > 0,expected);
        assertEquals(!(((TFloat)source).eGreaterEqual(arg) > 0),expected);
        assertEquals(((TFloat)source).eGreaterEqual(arg) > 0,! expected);
    }


    /** The readable name of a comparison answers as its short name, as #testEverGreater reads aLessThan. */
    @org.junit.jupiter.api.Test
    void testReadableNames() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TFloat t = TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]");
        assertEquals(t.eLessThan(2.0), t.everLessThan(2.0));
        assertEquals(1, t.everLessThan(2.0));
        assertEquals(t.aLessThan(2.0), t.alwaysLessThan(2.0));
        assertEquals(0, t.alwaysLessThan(2.0));
        assertEquals(t.tEqual(1.5).asText(15), t.temporalEqual(1.5).asText(15));
    }

    @org.junit.jupiter.api.Test
    void testValueSet() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals("{1.5, 2.5}", TFloat.fromText(
            "[1.5@2019-09-01, 2.5@2019-09-02, 1.5@2019-09-03]").valueset().asText(15));
    }
}
