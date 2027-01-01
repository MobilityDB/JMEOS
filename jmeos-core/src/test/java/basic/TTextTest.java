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
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import types.MeosObject;
import types.Set;
import types.Span;
import types.SpanSet;
import types.TText;
import types.TTextInst;
import types.TTextSeq;
import types.TTextSeqSet;
import types.Temporal;
import types.Text;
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
public class TTextTest {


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

    /** The temporal text of value "value" on the time frame of "base", a set, span or span set of timestamps. */
    private static Temporal fromBaseTime(String value, MeosObject base) {
        if (base instanceof TsTzSpanSet) {
            return TTextSeqSet.fromBaseTstzspanset(Text.fromCstring(value), (SpanSet) base);
        } else if (base instanceof TsTzSet) {
            return TTextSeq.fromBaseTstzset(Text.fromCstring(value), (Set) base);
        } else if (base instanceof TsTzSpan) {
            return TTextSeq.fromBaseTstzspan(Text.fromCstring(value), (Span) base);
        }
        return null;
    }
    
    static Stream<Arguments> TText_string_constructor() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of("AAA@2019-09-01", "TTextInst", interpType.INTERP_NONE, "\"AAA\"@2019-09-01 00:00:00+00"),
                Arguments.of("{AAA@2019-09-01, BBB@2019-09-02}", "TTextSeq", interpType.DISCRETE, "{\"AAA\"@2019-09-01 00:00:00+00, \"BBB\"@2019-09-02 00:00:00+00}"),
                Arguments.of("[AAA@2019-09-01, BBB@2019-09-02]", "TTextSeq", interpType.STEP, "[\"AAA\"@2019-09-01 00:00:00+00, \"BBB\"@2019-09-02 00:00:00+00]"),
                Arguments.of("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}", "TTextSeqSet", interpType.STEP, "{[\"AAA\"@2019-09-01 00:00:00+00, \"BBB\"@2019-09-02 00:00:00+00], [\"AAA\"@2019-09-03 00:00:00+00, \"AAA\"@2019-09-05 00:00:00+00]}")
        );
    }

    static Stream<Arguments> TText_base_time_constructor() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TsTzSet.fromText("{2019-09-01, 2019-09-02}"), "TTextSeq", interpType.DISCRETE),
                Arguments.of(TsTzSpan.fromText("[2019-09-01, 2019-09-02]"), "TTextSeq", interpType.STEP),
                Arguments.of(TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02],[2019-09-03, 2019-09-05]}"), "TTextSeqSet", interpType.STEP)
        );
    }


    static Stream<Arguments> TText_copy_constructor() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", interpType.INTERP_NONE),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", interpType.DISCRETE),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq", interpType.STEP),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", interpType.STEP)
        );
    }


    static Stream<Arguments> TText_string() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", "\"AAA\"@2019-09-01 00:00:00+00"),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq","{\"AAA\"@2019-09-01 00:00:00+00, \"BBB\"@2019-09-02 00:00:00+00}"),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",  "[\"AAA\"@2019-09-01 00:00:00+00, \"BBB\"@2019-09-02 00:00:00+00]"),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", "{[\"AAA\"@2019-09-01 00:00:00+00, \"BBB\"@2019-09-02 00:00:00+00], [\"AAA\"@2019-09-03 00:00:00+00, \"AAA\"@2019-09-05 00:00:00+00]}")
        );
    }


    static Stream<Arguments> TText_bounding() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst",TsTzSpan.fromText("[2019-09-01, 2019-09-01]")),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", TsTzSpan.fromText("[2019-09-01, 2019-09-02]")),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",  TsTzSpan.fromText("[2019-09-01, 2019-09-02]")),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", TsTzSpan.fromText("[2019-09-01, 2019-09-05]"))
        );
    }


    static Stream<Arguments> TText_interp() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", interpType.INTERP_NONE),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", interpType.DISCRETE),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",  interpType.STEP),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", interpType.STEP)
        );
    }

    static Stream<Arguments> TText_start() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", "AAA"),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", "AAA"),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq", "AAA"),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", "AAA")
        );
    }


    static Stream<Arguments> TText_end() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", "AAA"),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", "BBB"),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",  "BBB"),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", "AAA")
        );
    }


    static Stream<Arguments> TText_time() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01]}")),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01], [2019-09-02, 2019-09-02]}")),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",  TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02]}")),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02], [2019-09-03, 2019-09-05]}"))
        );
    }


    static Stream<Arguments> TText_numinst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", 1),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", 2),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq", 2),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", 4)
        );
    }



    static Stream<Arguments> TText_startinst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq", TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", TText.fromText("AAA@2019-09-01"))
        );
    }


    static Stream<Arguments> TText_endinst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", TText.fromText("BBB@2019-09-02")),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq", TText.fromText("BBB@2019-09-02")),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", TText.fromText("AAA@2019-09-05"))
        );
    }



    static Stream<Arguments> TText_mininst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq", TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", TText.fromText("AAA@2019-09-01"))
        );
    }


    static Stream<Arguments> TText_maxinst() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq", TText.fromText("BBB@2019-09-02")),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq", TText.fromText("BBB@2019-09-02")),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", TText.fromText("BBB@2019-09-02"))
        );
    }

    static Stream<Arguments> TText_instn() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", 0, TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq",1, TText.fromText("BBB@2019-09-02")),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",1, TText.fromText("BBB@2019-09-02")),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet",2, TText.fromText("AAA@2019-09-03"))
        );
    }


    static Stream<Arguments> TText_numtmstp() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", 1),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq",2),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",2),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet",4)
        );
    }


    static Stream<Arguments> TText_starttmstp() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", utc(2019, 9, 1)),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq",utc(2019, 9, 1)),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",utc(2019, 9, 1)),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet",utc(2019, 9, 1))
        );
    }

    static Stream<Arguments> TText_endtmstp() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", utc(2019, 9, 1)),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq",utc(2019, 9, 2)),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",utc(2019, 9, 2)),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet",utc(2019, 9, 5))
        );
    }


    static Stream<Arguments> TText_hash() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), "TTextInst", 1893808856),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), "TTextSeq",-1842072483),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), "TTextSeq",-1842072483)
//                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet", 2199213310l)
        );
    }


    static Stream<Arguments> TText_toinstant() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"),TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{AAA@2019-09-01}"), TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{AAA@2019-09-01}"), TText.fromText("AAA@2019-09-01")),
                Arguments.of(TText.fromText("{[AAA@2019-09-01]}"), TText.fromText("AAA@2019-09-01"))
        );
    }


    static Stream<Arguments> TText_tosequence() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), interpType.STEP, TText.fromText("[AAA@2019-09-01]")),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), interpType.DISCRETE,  TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}")),
//                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), interpType.STEP, TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]")),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02]}"), interpType.STEP, TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"))
        );
    }


    static Stream<Arguments> TText_tosequenceset() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), interpType.STEP, TText.fromText("{[AAA@2019-09-01]}")),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), interpType.STEP,  TText.fromText("{[AAA@2019-09-01], [BBB@2019-09-02]}"))
//                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), interpType.STEP, TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02]}")),
//                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02]}"), interpType.STEP, TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02]}"))
        );
    }



    static Stream<Arguments> TText_insert() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), TText.fromText("{AAA@2019-09-03}"), TText.fromText("{AAA@2019-09-01, AAA@2019-09-03}"), "TTextInst"),
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), TText.fromText("{AAA@2019-09-03}"), TText.fromText("{AAA@2019-09-01, BBB@2019-09-02, AAA@2019-09-03}"), "TTextSeq"),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), TText.fromText("{AAA@2019-09-06}"), TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-06]}"), "TTextSeqSet")
        );
    }



    static Stream<Arguments> TText_update() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("AAA@2019-09-01"), TText.fromText("BBB@2019-09-01"), TText.fromText("BBB@2019-09-01"), "TTextInst" ),
                Arguments.of(TText.fromText("[AAA@2019-09-01, BBB@2019-09-02]"), TText.fromText("BBB@2019-09-01"), TText.fromText("{[BBB@2019-09-01], (AAA@2019-09-01, BBB@2019-09-02]}"), "TTextSeq"),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), TText.fromText("BBB@2019-09-01"), TText.fromText("{[BBB@2019-09-01], (AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), "TTextSeqSet")
        );
    }



    static Stream<Arguments> TText_appendseq() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TText.fromText("{AAA@2019-09-01, BBB@2019-09-02}"), TText.fromText("{AAA@2019-09-03}"),  TText.fromText("{AAA@2019-09-01, BBB@2019-09-02, AAA@2019-09-03}"), "TTextSeq"),
                Arguments.of(TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05]}"), TText.fromText("[AAA@2019-09-06]"), TText.fromText("{[AAA@2019-09-01, BBB@2019-09-02],[AAA@2019-09-03, AAA@2019-09-05],[AAA@2019-09-06]}"), "TTextSeqSet")
        );
    }









    /* ----------------------------------------------------------------------------- */
    /* ----------------------------------------------------------------------------- */
    /* ----------------------------------------------------------------------------- */



    @ParameterizedTest(name = "value={0}, type={1}, interp={2}, repr={3}")
    @MethodSource("TText_string_constructor")
    public void testFromStringConstructor(String value, String type, interpType interp, String repr) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TTextInst") {
            TText tb = TText.fromText(value);
            assertTrue(tb instanceof TTextInst);
            assertEquals(tb.toString(), repr);
            assertEquals(interpName(interp), tb.interp());
        } else if (type == "TTextSeq") {
            TText tb = TText.fromText(value);
            assertTrue(tb instanceof TTextSeq);
            assertEquals(tb.toString(), repr);
            assertEquals(interpName(interp), tb.interp());
        } else if (type == "TTextSeqSet") {
            TText tb = TText.fromText(value);
            assertTrue(tb instanceof TTextSeqSet);
            assertEquals(tb.toString(), repr);
            assertEquals(interpName(interp), tb.interp());
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, interp={2}")
    @MethodSource("TText_base_time_constructor")
    public void testFromBaseTimeConstructor(MeosObject base, String type, interpType interp) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TTextInst") {
            Temporal tb = fromBaseTime("AAA", base);
            assertTrue(tb instanceof TTextInst);
            assertEquals(interpName(interp), tb.interp());
        } else if (type == "TTextSeq") {
            Temporal tb = fromBaseTime("AAA", base);
            assertTrue(tb instanceof TTextSeq);
            assertEquals(interpName(interp), tb.interp());
        } else if (type == "TTextSeqSet") {
            Temporal tb = fromBaseTime("AAA", base);
            assertTrue(tb instanceof TTextSeqSet);
            assertEquals(interpName(interp), tb.interp());
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, interp={2}")
    @MethodSource("TText_copy_constructor")
    public void testCopyConstructor(Temporal base, String type, interpType interp) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TTextInst") {
            TTextInst tb = (TTextInst) base.copy();
            assertEquals(tb.toString(),(((TTextInst) base).toString()));
        } else if (type == "TTextSeq") {
            TTextSeq tb = (TTextSeq) base.copy();
            assertEquals(tb.toString(),(((TTextSeq) base).toString()));
        } else if (type == "TTextSeqSet") {
            TTextSeqSet tb = (TTextSeqSet) base.copy();
            assertEquals(tb.toString(),(((TTextSeqSet) base).toString()));
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_string")
    public void testString(Temporal base, String type, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TTextInst") {
            TTextInst tb = (TTextInst) base.copy();
            assertEquals(tb.toString(),expected);
        } else if (type == "TTextSeq") {
            TTextSeq tb = (TTextSeq) base.copy();
            assertEquals(tb.toString(),expected);
        } else if (type == "TTextSeqSet") {
            TTextSeqSet tb = (TTextSeqSet) base.copy();
            assertEquals(tb.toString(),expected);
        }
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_bounding")
    public void testBoundingBox(Temporal base, String type, TsTzSpan expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.toTstzspan().toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_interp")
    public void testInterpolation(Temporal base, String type, interpType expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.interp(),interpName(expected));
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_start")
    public void testStartValues(Temporal base, String type, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TText) base).startValue().toString() ,expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_end")
    public void testEndValues(Temporal base, String type, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TText) base).endValue().toString() ,expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_time")
    public void testTime(Temporal base, String type, TsTzSpanSet expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.time().toString() ,expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_bounding")
    public void testtstzspan(Temporal base, String type, TsTzSpan expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.toTstzspan().toString() ,expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_bounding")
    public void testSpan(Temporal base, String type, TsTzSpan expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.toTstzspan().toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_numinst")
    public void testNumInst(Temporal base, String type, int expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.numInstants(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_startinst")
    public void testStartInst(Temporal base, String type, TTextInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TTextInst)base.startInstant()).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_endinst")
    public void testEndInst(Temporal base, String type, TTextInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TTextInst)base.endInstant()).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_mininst")
    public void testMinInst(Temporal base, String type, TTextInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TTextInst)base.minInstant()).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_maxinst")
    public void testMaxInst(Temporal base, String type, TTextInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TTextInst)base.maxInstant()).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_instn")
    public void testInstN(Temporal base, String type, int n, TTextInst expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TTextInst)base.instantN(n + 1)).toString(),expected.toString());
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_numtmstp")
    public void testNumtmstmp(Temporal base, String type, int expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.numTimestamps(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_starttmstp")
    public void testStarttmstmp(Temporal base, String type, OffsetDateTime expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.startTimestamptz(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_endtmstp")
    public void testEndtmstmp(Temporal base, String type, OffsetDateTime expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(base.endTimestamptz(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}, expected={2}")
    @MethodSource("TText_hash")
    public void testHash(Temporal base, String type, long expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals((long) base.hash(),expected);
    }


    @ParameterizedTest(name = "base={0}, type={1}")
    @MethodSource("TText_toinstant")
    public void testToInstant(Temporal base, TTextInst type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = base.asTinstant();
        assertTrue(tmp instanceof TTextInst);
        assertEquals(((TTextInst) tmp).toString(), type.toString());
    }


    @ParameterizedTest(name = "base={0}, interp={1}, type={2}")
    @MethodSource("TText_tosequence")
    public void testToSequence(Temporal base, interpType interp, TTextSeq type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = base.asTsequence(GeneratedFunctions.interptype_name(interp.getValue()));
        assertTrue(tmp instanceof TTextSeq);
        assertEquals(((TTextSeq) tmp).toString(), type.toString());
    }


    @ParameterizedTest(name = "base={0}, interp={1}, type={2}")
    @MethodSource("TText_tosequenceset")
    public void testToSequenceSet(Temporal base, interpType interp, TTextSeqSet type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        Temporal tmp = base.asTsequenceset(GeneratedFunctions.interptype_name(interp.getValue()));
        assertTrue(tmp instanceof TTextSeqSet);
        assertEquals(((TTextSeqSet) tmp).toString(), type.toString());
    }


    @ParameterizedTest(name = "base={0}, base2={1}, tseq={2}, type={3}")
    @MethodSource("TText_insert")
    public void testInsert(Temporal base, Temporal base2, Temporal tseq, String type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TTextInst") {
            assertEquals(base.insert(base2, true).toString(), tseq.toString());
        } else if (type == "TTextSeq") {
            assertEquals(base.insert(base2, true).toString(), tseq.toString());
        } else if (type == "TTextSeqSet") {
            assertEquals(base.insert(base2, true).toString(), tseq.toString());
        }
    }


    @ParameterizedTest(name = "base={0}, base2={1}, tseq={2}, type={3}")
    @MethodSource("TText_update")
    public void testUpdate(Temporal base, Temporal base2, Temporal tseq, String type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TTextInst") {
            assertEquals(base.update(base2, true).toString(), tseq.toString());
        } else if (type == "TTextSeq") {
            assertEquals(base.update(base2, true).toString(), tseq.toString());
        } else if (type == "TTextSeqSet") {
            assertEquals(base.update(base2, true).toString(), tseq.toString());
        }
    }


    @ParameterizedTest(name = "base={0}, base2={1}, tseq={2}, type={3}")
    @MethodSource("TText_appendseq")
    public void testAppendSeq(Temporal base, Temporal base2, Temporal tseq, String type) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TTextSeq") {
            assertEquals(base.appendTsequence(base2, false).toString(), tseq.toString());
        } else if (type == "TTextSeqSet") {
            assertEquals(base.appendTsequence(base2, false).toString(), tseq.toString());
        }
    }


    @org.junit.jupiter.api.Test
    void testValueSet() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals("{\"AAA\", \"BBB\"}",
            TText.fromText("[BBB@2019-09-01, AAA@2019-09-02, BBB@2019-09-03]").valueset().toString());
    }
}
