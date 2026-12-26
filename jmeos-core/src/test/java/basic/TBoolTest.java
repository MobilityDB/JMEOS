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
import org.junit.jupiter.params.provider.*;
import types.MeosObject;
import types.Set;
import types.Span;
import types.SpanSet;
import types.TBool;
import types.TBoolInst;
import types.TBoolSeq;
import types.TBoolSeqSet;
import types.Temporal;
import types.TsTzSet;
import types.TsTzSpan;
import types.TsTzSpanSet;
import functions.*;
import utils.TestLogger;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(TestLogger.class)
public class TBoolTest {

    TBool tbi = TBool.fromText("True@2019-09-01");
    TBool tbds = TBool.fromText("{True@2019-09-01, False@2019-09-02}");
    TBool tbs = TBool.fromText("[True@2019-09-01, False@2019-09-02]");
    TBool tbss = TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}");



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

    /** The temporal boolean of value "value" on the time frame of "base", a set, span or span set of timestamps. */
    private static Temporal fromBaseTime(boolean value, MeosObject base) {
        if (base instanceof TsTzSpanSet) {
            return TBoolSeqSet.fromBaseTstzspanset(value, (SpanSet) base);
        } else if (base instanceof TsTzSet) {
            return TBoolSeq.fromBaseTstzset(value, (Set) base);
        } else if (base instanceof TsTzSpan) {
            return TBoolSeq.fromBaseTstzspan(value, (Span) base);
        }
        return null;
    }

    static Stream<Arguments> TBool_copy_constructor() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst"),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq"),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq"),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet")
        );
    }


    static Stream<Arguments> TBool_string_constructor() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of("True@2019-09-01", "TBoolInst", interpType.INTERP_NONE, "t@2019-09-01 00:00:00+00"),
                Arguments.of("{True@2019-09-01, False@2019-09-02}", "TBoolSeq", interpType.DISCRETE, "{t@2019-09-01 00:00:00+00, f@2019-09-02 00:00:00+00}"),
                Arguments.of("[True@2019-09-01, False@2019-09-02]", "TBoolSeq", interpType.STEP, "[t@2019-09-01 00:00:00+00, f@2019-09-02 00:00:00+00]"),
                Arguments.of("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}", "TBoolSeqSet", interpType.STEP, "{[t@2019-09-01 00:00:00+00, f@2019-09-02 00:00:00+00], [t@2019-09-03 00:00:00+00, t@2019-09-05 00:00:00+00]}")
        );
    }


    static Stream<Arguments> TBool_base_time_constructor() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TsTzSet.fromText("{2019-09-01, 2019-09-02}"), "TBoolSeq", interpType.DISCRETE),
                Arguments.of(TsTzSpan.fromText("[2019-09-01, 2019-09-02]"), "TBoolSeq", interpType.STEP),
                Arguments.of(TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02],[2019-09-03, 2019-09-05]}"), "TBoolSeqSet", interpType.STEP)
        );
    }


    static Stream<Arguments> TBool_string() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", "t@2019-09-01 00:00:00+00"),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", "{t@2019-09-01 00:00:00+00, f@2019-09-02 00:00:00+00}"),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", "[t@2019-09-01 00:00:00+00, f@2019-09-02 00:00:00+00]"),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", "{[t@2019-09-01 00:00:00+00, f@2019-09-02 00:00:00+00], [t@2019-09-03 00:00:00+00, t@2019-09-05 00:00:00+00]}")
        );
    }

    static Stream<Arguments> TBool_bounding() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", TsTzSpan.fromText("[2019-09-01, 2019-09-01]")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", TsTzSpan.fromText("[2019-09-01, 2019-09-02]")),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", TsTzSpan.fromText("[2019-09-01, 2019-09-02]")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", TsTzSpan.fromText("[2019-09-01, 2019-09-05]"))
        );
    }


    static Stream<Arguments> TBool_interp() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", interpType.INTERP_NONE),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", interpType.DISCRETE),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", interpType.STEP),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", interpType.STEP)
        );
    }

    static Stream<Arguments> TBool_start() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", true),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", true),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", true),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", true)
        );
    }


    static Stream<Arguments> TBool_end() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", true),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", false),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", false),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", true)
        );
    }


    static Stream<Arguments> TBool_time() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01]}")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01], [2019-09-02, 2019-09-02]}")),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02]}")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02], [2019-09-03, 2019-09-05]}"))
        );
    }


    static Stream<Arguments> TBool_numinst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", 1),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",2),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", 2),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", 4)
        );
    }


    static Stream<Arguments> TBool_startinst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", TBool.fromText("True@2019-09-01"))
        );
    }


    static Stream<Arguments> TBool_endinst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", TBool.fromText("False@2019-09-02")),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", TBool.fromText("False@2019-09-02")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", TBool.fromText("True@2019-09-05"))
        );
    }


    static Stream<Arguments> TBool_mininst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", TBool.fromText("False@2019-09-02")),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", TBool.fromText("False@2019-09-02")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", TBool.fromText("False@2019-09-02"))
        );
    }


    static Stream<Arguments> TBool_maxinst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq", TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", TBool.fromText("True@2019-09-01"))
        );
    }



    static Stream<Arguments> TBool_instn() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", 0, TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",1, TBool.fromText("False@2019-09-02")),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", 1, TBool.fromText("False@2019-09-02")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", 2, TBool.fromText("True@2019-09-03"))
        );
    }


    static Stream<Arguments> TBool_startmstp() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", utc(2019, 9, 1)),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",utc(2019, 9, 1)),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", utc(2019, 9, 1)),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", utc(2019, 9, 1))
        );
    }


    static Stream<Arguments> TBool_endtmstp() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", utc(2019, 9, 1)),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",utc(2019, 9, 2)),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", utc(2019, 9, 2)),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", utc(2019, 9, 5))
        );
    }


    static Stream<Arguments> TBool_hash() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", 440045318),
//                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",2385901957l),
//                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", 2385901957l),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet",1190925880)
        );
    }


    static Stream<Arguments> TBool_instant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("{True@2019-09-01}"), TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("[True@2019-09-01]"), TBool.fromText("True@2019-09-01")),
                Arguments.of(TBool.fromText("{[True@2019-09-01]}"), TBool.fromText("True@2019-09-01"))
        );
    }


    static Stream<Arguments> TBool_tosequence() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), interpType.INTERP_NONE, TBool.fromText("[True@2019-09-01]")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), interpType.DISCRETE , TBool.fromText("{True@2019-09-01, False@2019-09-02}")),
//                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), interpType.STEP, TBool.fromText("[True@2019-09-01, False@2019-09-02]")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02]}"), interpType.INTERP_NONE, TBool.fromText("[True@2019-09-01, False@2019-09-02]"))
        );
    }


    static Stream<Arguments> TBool_tosequenceset() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), interpType.INTERP_NONE, TBool.fromText("{[True@2019-09-01]}")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), interpType.INTERP_NONE , TBool.fromText("{[True@2019-09-01], [False@2019-09-02]}"))
//                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), interpType.STEP, TBool.fromText("{[True@2019-09-01, False@2019-09-02]}")),
//                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02]}"), interpType.INTERP_NONE, TBool.fromText("{[True@2019-09-01, False@2019-09-02]}"))
        );
    }

    static Stream<Arguments> TBool_insert() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), TBool.fromText("{True@2019-09-03}"), TBool.fromText("{True@2019-09-01, True@2019-09-03}"), "TBoolInst"),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), TBool.fromText("{True@2019-09-03}") , TBool.fromText("{True@2019-09-01, False@2019-09-02, True@2019-09-03}"), "TBoolSeq"),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), TBool.fromText("{True@2019-09-06}"), TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-06]}"), "TBoolSeqSet")
        );
    }


    static Stream<Arguments> TBool_update() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), TBool.fromText("False@2019-09-01"), TBool.fromText("False@2019-09-01"), "TBoolInst"),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), TBool.fromText("False@2019-09-01") , TBool.fromText("{False@2019-09-01, False@2019-09-02}"), "TBoolSeq"),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), TBool.fromText("False@2019-09-01"), TBool.fromText("{[False@2019-09-01], (True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet")
        );
    }

    static Stream<Arguments> TBool_appendseq() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), TBool.fromText("{True@2019-09-03}") , TBool.fromText("{True@2019-09-01, False@2019-09-02, True@2019-09-03}"), "TBoolSeq"),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), TBool.fromText("[True@2019-09-06]"), TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05],[True@2019-09-06]}"), "TBoolSeqSet")
        );
    }



    static Stream<Arguments> TBool_whentrue() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01]}")),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq" , TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01]}")),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02)}")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02),[2019-09-03, 2019-09-05]}"))
        );
    }

    static Stream<Arguments> TBool_whenfalse() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq" , TsTzSpanSet.fromText("{[2019-09-02, 2019-09-02]}")),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", TsTzSpanSet.fromText("{[2019-09-02, 2019-09-02]}")),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", TsTzSpanSet.fromText("{[2019-09-02, 2019-09-02]}"))
        );
    }


    static Stream<Arguments> TBool_alwaystrue() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", true),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",false),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", false),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", false)
        );
    }


    static Stream<Arguments> TBool_alwaysfalse() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", false),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",false),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", false),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", false)
        );
    }


    static Stream<Arguments> TBool_evertrue() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", true),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",true),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", true),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", true)
        );
    }


    static Stream<Arguments> TBool_everfalse() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", false),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",true),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", true),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", true)
        );
    }


    static Stream<Arguments> TBool_nevertrue() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", false),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",false),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", false),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", false)
        );
    }


    static Stream<Arguments> TBool_neverfalse() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TBool.fromText("True@2019-09-01"), "TBoolInst", true),
                Arguments.of(TBool.fromText("{True@2019-09-01, False@2019-09-02}"), "TBoolSeq",false),
                Arguments.of(TBool.fromText("[True@2019-09-01, False@2019-09-02]"), "TBoolSeq", false),
                Arguments.of(TBool.fromText("{[True@2019-09-01, False@2019-09-02],[True@2019-09-03, True@2019-09-05]}"), "TBoolSeqSet", false)
        );
    }





    /* --------------------------------------------------------------------------------- */
    /* --------------------------------------------------------------------------------- */
    /* --------------------------------------------------------------------------------- */


    @ParameterizedTest(name = "value={0}, type={1}, interp={2}, repr={3}")
    @MethodSource("TBool_string_constructor")
    public void testFromStringConstructor(String value, String type, interpType interp, String repr) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            TBool tb = TBool.fromText(value);
            System.out.println(tb.toString());
            assertTrue(tb instanceof TBoolInst);
            assertEquals(tb.toString(), repr);
            assertEquals(interpName(interp), tb.interp());
        } else if (type == "TBoolSeq") {
            TBool tb = TBool.fromText(value);
            System.out.println(tb.toString());
            assertTrue(tb instanceof TBoolSeq);
            assertEquals(tb.toString(), repr);
            assertEquals(interpName(interp), tb.interp());
        } else if (type == "TBoolSeqSet") {
            TBool tb = TBool.fromText(value);
            System.out.println(tb.toString());
            assertTrue(tb instanceof TBoolSeqSet);
            assertEquals(tb.toString(), repr);
            assertEquals(interpName(interp), tb.interp());
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, interp={2}")
    @MethodSource("TBool_base_time_constructor")
    public void testFromBaseTimeConstructor(MeosObject base, String type, interpType interp) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            Temporal tb = fromBaseTime(true, base);
            System.out.println(tb.toString());
            assertTrue(tb instanceof TBoolInst);
            assertEquals(interpName(interp), tb.interp());
        } else if (type == "TBoolSeq") {
            Temporal tb = fromBaseTime(true, base);
            System.out.println(tb.toString());
            assertTrue(tb instanceof TBoolSeq);
            assertEquals(interpName(interp), tb.interp());
        } else if (type == "TBoolSeqSet") {
            Temporal tb = fromBaseTime(true, base);
            System.out.println(tb.toString());
            assertTrue(tb instanceof TBoolSeqSet);
            assertEquals(interpName(interp), tb.interp());
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}")
    @MethodSource("TBool_copy_constructor")
    public void testCopyConstructor(Temporal base, String type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            TBoolInst tb = (TBoolInst) base.copy();
            assertEquals(tb.toString(),(((TBoolInst) base).toString()));
        } else if (type == "TBoolSeq") {
            TBoolSeq tb = (TBoolSeq) base.copy();
            assertEquals(tb.toString(),(((TBoolSeq) base).toString()));
        } else if (type == "TBoolSeqSet") {
            TBoolSeqSet tb = (TBoolSeqSet) base.copy();
            assertEquals(tb.toString(),(((TBoolSeqSet) base).toString()));
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_string")
    public void testString(Temporal base, String type, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals(expected,(((TBoolInst) base).toString()));
        } else if (type == "TBoolSeq") {
            assertEquals(expected,(((TBoolSeq) base).toString()));
        } else if (type == "TBoolSeqSet") {
            assertEquals(expected,(((TBoolSeqSet) base).toString()));
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_bounding")
    public void testBoundingBox(Temporal base, String type, TsTzSpan expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.toTstzspan().toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_interp")
    public void testInterpolation(Temporal base, String type, interpType expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.interp(),interpName(expected));
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_start")
    public void testStartValues(Temporal base, String type, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TBool) base).startValue() ,expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_end")
    public void testEndValues(Temporal base, String type, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TBool) base).endValue() ,expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_time")
    public void testTime(Temporal base, String type, TsTzSpanSet expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.time().toString() ,expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_bounding")
    public void testtstzspan(Temporal base, String type, TsTzSpan expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.toTstzspan().toString() ,expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_bounding")
    public void testSpan(Temporal base, String type, TsTzSpan expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.toTstzspan().toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_numinst")
    public void testNumInst(Temporal base, String type, int expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.numInstants(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_startinst")
    public void testStartInst(Temporal base, String type, TBoolInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TBoolInst)base.startInstant()).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_endinst")
    public void testEndInst(Temporal base, String type, TBoolInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TBoolInst)base.endInstant()).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_mininst")
    public void testMinInst(Temporal base, String type, TBoolInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TBoolInst)base.minInstant()).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_maxinst")
    public void testMaxInst(Temporal base, String type, TBoolInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TBoolInst)base.maxInstant()).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_instn")
    public void testInstN(Temporal base, String type, int n, TBoolInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TBoolInst)base.instantN(n + 1)).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_numinst")
    public void testNumtmstmp(Temporal base, String type, int expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.numTimestamps(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_startmstp")
    public void testStarttmstmp(Temporal base, String type, OffsetDateTime expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.startTimestamptz(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_endtmstp")
    public void testEndtmstmp(Temporal base, String type, OffsetDateTime expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.endTimestamptz(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_hash")
    public void testHash(Temporal base, String type, long expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals((long) base.hash(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}")
    @MethodSource("TBool_instant")
    public void testInstant(Temporal base, TBoolInst type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = base.asTinstant();
        assertTrue(tmp instanceof TBoolInst);
        assertEquals(((TBoolInst) tmp).toString(), type.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, tseq={2}")
    @MethodSource("TBool_tosequence")
    public void testSequence(Temporal base, interpType type, TBoolSeq tseq) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = base.asTsequence(GeneratedFunctions.interptype_name(type.getValue()));
        assertTrue(tmp instanceof TBoolSeq);
        assertEquals(((TBoolSeq) tmp).toString(), tseq.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, tseqset={2}")
    @MethodSource("TBool_tosequenceset")
    public void testSequenceSet(Temporal base, interpType type, TBoolSeqSet tseqset) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = base.asTsequenceset(GeneratedFunctions.interptype_name(type.getValue()));
        assertTrue(tmp instanceof TBoolSeqSet);
        assertEquals(((TBoolSeqSet) tmp).toString(), tseqset.toString());
    }


    @ParameterizedTest(name = "base={0}, base2={1}, type={2}")
    @MethodSource("TBool_insert")
    public void testInsert(Temporal base, Temporal base2, Temporal tseq, String type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals(base.insert(base2, true).toString(), tseq.toString());
        } else if (type == "TBoolSeq") {
            assertEquals(base.insert(base2, true).toString(), tseq.toString());
        } else if (type == "TBoolSeqSet") {
            assertEquals(base.insert(base2, true).toString(), tseq.toString());
        }
    }


    @ParameterizedTest(name = "base={0}, base2={1}, type={2}")
    @MethodSource("TBool_update")
    public void testUpdate(Temporal base, Temporal base2, Temporal tseq, String type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals(base.update(base2, true).toString(), tseq.toString());
        } else if (type == "TBoolSeq") {
            assertEquals(base.update(base2, true).toString(), tseq.toString());
        } else if (type == "TBoolSeqSet") {
            assertEquals(base.update(base2, true).toString(), tseq.toString());
        }
    }


    @ParameterizedTest(name = "base={0}, base2={1}, tseq={2}, type={3}")
    @MethodSource("TBool_appendseq")
    public void testAppendSeq(Temporal base, Temporal base2, Temporal tseq, String type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolSeq") {
            assertEquals(base.appendTsequence(base2, false).toString(), tseq.toString());
        } else if (type == "TBoolSeqSet") {
            assertEquals(base.appendTsequence(base2, false).toString(), tseq.toString());
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, pset={2}")
    @MethodSource("TBool_whentrue")
    public void testWhentrue(Temporal base, String type, TsTzSpanSet pset) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals( ((TBoolInst) base).whenTrue().toString(), pset.toString());
        } else if (type == "TBoolSeq") {
            assertEquals( ((TBoolSeq) base).whenTrue().toString(), pset.toString());
        } else if (type == "TBoolSeqSet") {
            assertEquals( ((TBoolSeqSet) base).whenTrue().toString(), pset.toString());
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, pset={2}")
    @MethodSource("TBool_whenfalse")
    public void testWhenfalse(Temporal base, String type, TsTzSpanSet pset) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolSeq") {
            System.out.println(((TBool) ((TBoolSeq) base).tNot()).whenTrue().toString());
            System.out.println(pset.toString());
            assertEquals( ((TBool) ((TBoolSeq) base).tNot()).whenTrue().toString(), pset.toString());
        } else if (type == "TBoolSeqSet") {
            System.out.println(((TBool) ((TBoolSeqSet) base).tNot()).whenTrue().toString());
            System.out.println(pset.toString());
            assertEquals( ((TBool) ((TBoolSeqSet) base).tNot()).whenTrue().toString(), pset.toString());
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_alwaystrue")
    public void testAlwaystrue(Temporal base, String type, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals( ((TBoolInst) base).aEqual(true) > 0, expected);
        } else if (type == "TBoolSeq") {
            assertEquals( ((TBoolSeq) base).aEqual(true) > 0, expected);
        } else if (type == "TBoolSeqSet") {
            assertEquals( ((TBoolSeqSet) base).aEqual(true) > 0, expected);
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_alwaysfalse")
    public void testAlwaysfalse(Temporal base, String type, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals( ((TBoolInst) base).aEqual(false) > 0, expected);
        } else if (type == "TBoolSeq") {
            assertEquals( ((TBoolSeq) base).aEqual(false) > 0, expected);
        } else if (type == "TBoolSeqSet") {
            assertEquals( ((TBoolSeqSet) base).aEqual(false) > 0, expected);
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_evertrue")
    public void testEvertrue(Temporal base, String type, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals( ((TBoolInst) base).eEqual(true) > 0, expected);
        } else if (type == "TBoolSeq") {
            assertEquals( ((TBoolSeq) base).eEqual(true) > 0, expected);
        } else if (type == "TBoolSeqSet") {
            assertEquals( ((TBoolSeqSet) base).eEqual(true) > 0, expected);
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_everfalse")
    public void testEverfalse(Temporal base, String type, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals( ((TBoolInst) base).eEqual(false) > 0, expected);
        } else if (type == "TBoolSeq") {
            assertEquals( ((TBoolSeq) base).eEqual(false) > 0, expected);
        } else if (type == "TBoolSeqSet") {
            assertEquals( ((TBoolSeqSet) base).eEqual(false) > 0, expected);
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_nevertrue")
    public void testNevertrue(Temporal base, String type, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals( !(((TBoolInst) base).eEqual(true) > 0), expected);
        } else if (type == "TBoolSeq") {
            assertEquals( !(((TBoolSeq) base).eEqual(true) > 0), expected);
        } else if (type == "TBoolSeqSet") {
            assertEquals( !(((TBoolSeqSet) base).eEqual(true) > 0), expected);
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TBool_neverfalse")
    public void testNeverfalse(Temporal base, String type, boolean expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TBoolInst") {
            assertEquals( !(((TBoolInst) base).eEqual(false) > 0), expected);
        } else if (type == "TBoolSeq") {
            assertEquals( !(((TBoolSeq) base).eEqual(false) > 0), expected);
        } else if (type == "TBoolSeqSet") {
            assertEquals( !(((TBoolSeqSet) base).eEqual(false) > 0), expected);
        }
    }
}
