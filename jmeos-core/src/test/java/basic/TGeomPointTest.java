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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;
import org.locationtech.jts.io.ParseException;
import functions.*;
import java.time.OffsetDateTime;
import types.TGeomPoint;
import types.Text;
import types.PointTPoint;
import types.PointTimeTPoint;
import types.TGeomPointInst;
import types.TGeomPointSeq;
import types.TGeomPointSeqSet;
import types.Geometry;
import types.GeomSet;
import types.GeoSet;
import types.STBox;
import types.TFloat;
import types.TFloatSeq;
import types.TPoint;
import types.Temporal;
import types.TsTzSet;
import types.TsTzSpan;
import types.TsTzSpanSet;
import types.MeosObject;
import functions.MeosConvert;
import utils.TestLogger;

import static java.lang.Math.round;
import static java.lang.Math.sqrt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(TestLogger.class)
public class TGeomPointTest {



    private static Stream<Arguments> fromtemporal() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1.5 1.5)@2019-09-01"), "TGeomPointInst","None", "POINT(1 1)@2019-09-01 00:00:00+00"),
                Arguments.of(TGeomPoint.fromText("{Point(1.5 1.5)@2019-09-01, Point(2.5 2.5)@2019-09-02}"), "TGeomPointSeq","Discrete", "{POINT(1 1)@2019-09-01 00:00:00+00, POINT(2 2)@2019-09-02 00:00:00+00}"),
                Arguments.of(TGeomPoint.fromText("[Point(1.5 1.5)@2019-09-01, Point(2.5 2.5)@2019-09-02]"), "TGeomPointSeq","Linear", "[POINT(1 1)@2019-09-01 00:00:00+00, POINT(2 2)@2019-09-02 00:00:00+00]"),
                Arguments.of(TGeomPoint.fromText("{[Point(1.5 1.5)@2019-09-01, Point(2.5 2.5)@2019-09-02], [Point(1.5 1.5)@2019-09-03, Point(1.5 1.5)@2019-09-05]}"), "TGeomPointSeqSet","Linear", "{[POINT(1 1)@2019-09-01 00:00:00+00, POINT(2 2)@2019-09-02 00:00:00+00], [POINT(1 1)@2019-09-03 00:00:00+00, POINT(1 1)@2019-09-05 00:00:00+00]}")
        );
    }



    static Stream<Arguments> from_time() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TsTzSet.fromText("{2019-09-01, 2019-09-02}"), "TGeomPointSeq", interpType.DISCRETE),
                Arguments.of(TsTzSpan.fromText("[2019-09-01, 2019-09-02]"), "TGeomPointSeq", interpType.LINEAR),
                Arguments.of(TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02],[2019-09-03, 2019-09-05]}"), "TGeomPointSeqSet", interpType.LINEAR)
        );
    }



    private static Stream<Arguments> fromstring() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst","None", "POINT(1 1)@2019-09-01 00:00:00+00"),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq","Discrete", "{POINT(1 1)@2019-09-01 00:00:00+00, POINT(2 2)@2019-09-02 00:00:00+00}"),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq","Linear", "[POINT(1 1)@2019-09-01 00:00:00+00, POINT(2 2)@2019-09-02 00:00:00+00]"),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02],[Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet","Linear", "{[POINT(1 1)@2019-09-01 00:00:00+00, POINT(2 2)@2019-09-02 00:00:00+00], [POINT(1 1)@2019-09-03 00:00:00+00, POINT(1 1)@2019-09-05 00:00:00+00]}")
        );
    }


    private static Stream<Arguments> bounding() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", STBox.fromText("STBOX XT(((1, 1),(1, 1)),[2019-09-01, 2019-09-01])")    ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq", STBox.fromText("STBOX XT(((1, 1),(2, 2)),[2019-09-01, 2019-09-02])")  ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq", STBox.fromText("STBOX XT(((1, 1),(2, 2)),[2019-09-01, 2019-09-02])") ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", STBox.fromText("STBOX XT(((1, 1),(2, 2)),[2019-09-01, 2019-09-05])")  )
        );
    }


    private static Stream<Arguments> fromstart() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", "POINT (1 1)"    ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq", "POINT (1 1)" ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq", "POINT (1 1)" ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", "POINT (1 1)"  )
        );
    }


    private static Stream<Arguments> endstart() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", "POINT (1 1)"    ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq", "POINT (2 2)" ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq", "POINT (2 2)" ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", "POINT (1 1)"  )
        );
    }


    private static Stream<Arguments> test_time() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01]}") ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-01], [2019-09-02, 2019-09-02]}") ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02]}") ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", TsTzSpanSet.fromText("{[2019-09-01, 2019-09-02], [2019-09-03, 2019-09-05]}") )
        );
    }


    private static Stream<Arguments> period() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", TsTzSpan.fromText("[2019-09-01, 2019-09-01]") ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq", TsTzSpan.fromText("[2019-09-01, 2019-09-02]") ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq", TsTzSpan.fromText("[2019-09-01, 2019-09-02]") ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", TsTzSpan.fromText("[2019-09-01, 2019-09-05]") )
        );
    }

    private static Stream<Arguments> num_instant() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", 1 ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq", 2 ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq", 2 ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", 4 )
        );
    }


    private static Stream<Arguments> start_instant() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of("Point(1 1)@2019-09-01", "TGeomPointInst", TGeomPoint.fromText("Point(1 1)@2019-09-01") ),
                Arguments.of("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}", "TGeomPointSeq", TGeomPoint.fromText("Point(1 1)@2019-09-01") ),
                Arguments.of("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]", "TGeomPointSeq", TGeomPoint.fromText("Point(1 1)@2019-09-01") ),
                Arguments.of("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}", "TGeomPointSeqSet", TGeomPoint.fromText("Point(1 1)@2019-09-01") )
        );
    }




    private static Stream<Arguments> end_instant() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of("Point(1 1)@2019-09-01", "TGeomPointInst", TGeomPoint.fromText("Point(1 1)@2019-09-01") ),
                Arguments.of("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}", "TGeomPointSeq", TGeomPoint.fromText("Point(2 2)@2019-09-02") ),
                Arguments.of("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]", "TGeomPointSeq", TGeomPoint.fromText("Point(2 2)@2019-09-02") ),
                Arguments.of("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}", "TGeomPointSeqSet", TGeomPoint.fromText("Point(1 1)@2019-09-05") )
        );
    }


    private static Stream<Arguments> asmfjson() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        String jsonString1 = "{\n" +
                "  \"type\": \"MovingGeomPoint\",\n" +
                "  \"bbox\": [\n" +
                "    [\n" +
                "      1,\n" +
                "      1\n" +
                "    ],\n" +
                "    [\n" +
                "      1,\n" +
                "      1\n" +
                "    ]\n" +
                "  ],\n" +
                "  \"period\": {\n" +
                "    \"begin\": \"2019-09-01T00:00:00+00\",\n" +
                "    \"end\": \"2019-09-01T00:00:00+00\",\n" +
                "    \"lower_inc\": true,\n" +
                "    \"upper_inc\": true\n" +
                "  },\n" +
                "  \"coordinates\": [\n" +
                "    [\n" +
                "      1,\n" +
                "      1\n" +
                "    ]\n" +
                "  ],\n" +
                "  \"datetimes\": [\n" +
                "    \"2019-09-01T00:00:00+00\"\n" +
                "  ],\n" +
                "  \"interpolation\": \"None\"\n" +
                "}";


        String jsonString2 =
                "{\n" +
                        "  \"type\": \"MovingGeomPoint\",\n" +
                        "  \"bbox\": [\n" +
                        "    [\n" +
                        "      1,\n" +
                        "      1\n" +
                        "    ],\n" +
                        "    [\n" +
                        "      2,\n" +
                        "      2\n" +
                        "    ]\n" +
                        "  ],\n" +
                        "  \"period\": {\n" +
                        "    \"begin\": \"2019-09-01T00:00:00+00\",\n" +
                        "    \"end\": \"2019-09-02T00:00:00+00\",\n" +
                        "    \"lower_inc\": true,\n" +
                        "    \"upper_inc\": true\n" +
                        "  },\n" +
                        "  \"coordinates\": [\n" +
                        "    [\n" +
                        "      1,\n" +
                        "      1\n" +
                        "    ],\n" +
                        "    [\n" +
                        "      2,\n" +
                        "      2\n" +
                        "    ]\n" +
                        "  ],\n" +
                        "  \"datetimes\": [\n" +
                        "    \"2019-09-01T00:00:00+00\",\n" +
                        "    \"2019-09-02T00:00:00+00\"\n" +
                        "  ],\n" +
                        "  \"lower_inc\": true,\n" +
                        "  \"upper_inc\": true,\n" +
                        "  \"interpolation\": \"Discrete\"\n" +
                        "}";

        String jsonString3 = "{\n" +
                "  \"type\": \"MovingGeomPoint\",\n" +
                "  \"bbox\": [\n" +
                "    [\n" +
                "      1,\n" +
                "      1\n" +
                "    ],\n" +
                "    [\n" +
                "      2,\n" +
                "      2\n" +
                "    ]\n" +
                "  ],\n" +
                "  \"period\": {\n" +
                "    \"begin\": \"2019-09-01T00:00:00+00\",\n" +
                "    \"end\": \"2019-09-02T00:00:00+00\",\n" +
                "    \"lower_inc\": true,\n" +
                "    \"upper_inc\": true\n" +
                "  },\n" +
                "  \"coordinates\": [\n" +
                "    [\n" +
                "      1,\n" +
                "      1\n" +
                "    ],\n" +
                "    [\n" +
                "      2,\n" +
                "      2\n" +
                "    ]\n" +
                "  ],\n" +
                "  \"datetimes\": [\n" +
                "    \"2019-09-01T00:00:00+00\",\n" +
                "    \"2019-09-02T00:00:00+00\"\n" +
                "  ],\n" +
                "  \"lower_inc\": true,\n" +
                "  \"upper_inc\": true,\n" +
                "  \"interpolation\": \"Linear\"\n" +
                "}";

        String jsonString4 = "{\n" +
                "  \"type\": \"MovingGeomPoint\",\n" +
                "  \"bbox\": [\n" +
                "    [\n" +
                "      1,\n" +
                "      1\n" +
                "    ],\n" +
                "    [\n" +
                "      2,\n" +
                "      2\n" +
                "    ]\n" +
                "  ],\n" +
                "  \"period\": {\n" +
                "    \"begin\": \"2019-09-01T00:00:00+00\",\n" +
                "    \"end\": \"2019-09-05T00:00:00+00\",\n" +
                "    \"lower_inc\": true,\n" +
                "    \"upper_inc\": true\n" +
                "  },\n" +
                "  \"sequences\": [\n" +
                "    {\n" +
                "      \"coordinates\": [\n" +
                "        [\n" +
                "          1,\n" +
                "          1\n" +
                "        ],\n" +
                "        [\n" +
                "          2,\n" +
                "          2\n" +
                "        ]\n" +
                "      ],\n" +
                "      \"datetimes\": [\n" +
                "        \"2019-09-01T00:00:00+00\",\n" +
                "        \"2019-09-02T00:00:00+00\"\n" +
                "      ],\n" +
                "      \"lower_inc\": true,\n" +
                "      \"upper_inc\": true\n" +
                "    },\n" +
                "    {\n" +
                "      \"coordinates\": [\n" +
                "        [\n" +
                "          1,\n" +
                "          1\n" +
                "        ],\n" +
                "        [\n" +
                "          1,\n" +
                "          1\n" +
                "        ]\n" +
                "      ],\n" +
                "      \"datetimes\": [\n" +
                "        \"2019-09-03T00:00:00+00\",\n" +
                "        \"2019-09-05T00:00:00+00\"\n" +
                "      ],\n" +
                "      \"lower_inc\": true,\n" +
                "      \"upper_inc\": true\n" +
                "    }\n" +
                "  ],\n" +
                "  \"interpolation\": \"Linear\"\n" +
                "}";


        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", jsonString1 ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq", jsonString2 ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq", jsonString3 ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", jsonString4 )
        );
    }




    private static Stream<Arguments> min_instant() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", TGeomPoint.fromText("Point(1 1)@2019-09-01") ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq", TGeomPoint.fromText("Point(1 1)@2019-09-01") ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq", TGeomPoint.fromText("Point(1 1)@2019-09-01") ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", TGeomPoint.fromText("Point(1 1)@2019-09-01") )
        );
    }


    private static Stream<Arguments> max_instant() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", TGeomPoint.fromText("Point(1 1)@2019-09-01") ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq", TGeomPoint.fromText("Point(2 2)@2019-09-02") ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), "TGeomPointSeq", TGeomPoint.fromText("Point(2 2)@2019-09-02") ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", TGeomPoint.fromText("Point(2 2)@2019-09-02") )
        );
    }


    private static Stream<Arguments> instantn() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), 0, TGeomPoint.fromText("Point(1 1)@2019-09-01") ),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), 1, TGeomPoint.fromText("Point(2 2)@2019-09-02") ),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), 1, TGeomPoint.fromText("Point(2 2)@2019-09-02") ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), 2, TGeomPoint.fromText("Point(1 1)@2019-09-03") )
        );
    }


    private static Stream<Arguments> num_timestamps() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), 1),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), 2),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), 2),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), 4)
        );
    }



    private static Stream<Arguments> start_timestamps() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), LocalDateTime.of(2019, 9, 1, 0, 0,0)),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), LocalDateTime.of(2019, 9, 1, 0, 0,0)),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), LocalDateTime.of(2019, 9, 1, 0, 0,0)),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), LocalDateTime.of(2019, 9, 1, 0, 0,0))
        );
    }


    private static Stream<Arguments> end_timestamps() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), LocalDateTime.of(2019, 9, 1, 0, 0,0)),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), LocalDateTime.of(2019, 9, 2, 0, 0,0)),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), LocalDateTime.of(2019, 9, 2, 0, 0,0)),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), LocalDateTime.of(2019, 9, 5, 0, 0,0))
        );
    }



    private static Stream<Arguments> hash() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), 1946086145),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), -807053188),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), -807053188)
//                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), 2878566103l)
        );
    }


    private static Stream<Arguments> lower_inc() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), true),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), true)
        );
    }



    private static Stream<Arguments> length() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), 0),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), 0),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), 1.4142135381698608),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), 1.4142135381698608)
        );
    }


    private static Stream<Arguments> cumullength() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), TFloat.fromText("0@2019-09-01")),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), TFloat.fromText("[0@2019-09-01, 1.4142135623730951@2019-09-02]")),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), TFloat.fromText("{[0@2019-09-01, 1.4142135623730951@2019-09-02], [1.4142135623730951@2019-09-03, 1.4142135623730951@2019-09-05]}"))
        );
    }


    private static Stream<Arguments> speed() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), null),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), TFloat.fromText("[1.8157@2019-09-01, 1.8157@2019-09-02]")),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), TFloat.fromText("{[1.8157@2019-09-01, 1.8157@2019-09-02],[0@2019-09-03, 0@2019-09-05]}"))
        );
    }


    private static Stream<Arguments> xy() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), TFloat.fromText("1@2019-09-01")),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), TFloat.fromText("[1@2019-09-01, 2@2019-09-02]")),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), TFloat.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"))
        );
    }


    private static Stream<Arguments> xyz() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1 1)@2019-09-01"), TFloat.fromText("1@2019-09-01")),
                Arguments.of(TGeomPoint.fromText("[Point(1 1 1)@2019-09-01, Point(2 2 2)@2019-09-02]"), TFloat.fromText("[1@2019-09-01, 2@2019-09-02]")),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1 1)@2019-09-01, Point(2 2 2)@2019-09-02], [Point(1 1 1)@2019-09-03, Point(1 1 1)@2019-09-05]}"), TFloat.fromText("{[1@2019-09-01, 2@2019-09-02],[1@2019-09-03, 1@2019-09-05]}"))
        );
    }


    private static Stream<Arguments> hasz() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), false),
                Arguments.of(TGeomPoint.fromText("[Point(1 1 1)@2019-09-01, Point(2 2 2)@2019-09-02]"), true),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1 1)@2019-09-01, Point(2 2 2)@2019-09-02], [Point(1 1 1)@2019-09-03, Point(1 1 1)@2019-09-05]}"), true)
        );
    }


    private static Stream<Arguments> is_simple() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), true),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), true),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), true)
        );
    }


    private static Stream<Arguments> angular_difference() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", TFloat.fromText("{0@2019-09-01,0@2019-09-02}"))
        );
    }



    private static Stream<Arguments> togeom() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), TGeomPoint.fromText("Point(1 1)@2019-09-01"))
                //Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}")),
                //Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]")),
                //Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"))
        );
    }


    private static Stream<Arguments> to_instant() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), TGeomPoint.fromText("Point(1 1)@2019-09-01")),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01}"), TGeomPoint.fromText("Point(1 1)@2019-09-01")),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01]"), TGeomPoint.fromText("Point(1 1)@2019-09-01")),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01]}"), TGeomPoint.fromText("Point(1 1)@2019-09-01"))
        );
    }



    private static Stream<Arguments> to_sequence() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), interpType.LINEAR, TGeomPoint.fromText("[Point(1 1)@2019-09-01]")),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), interpType.DISCRETE, TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}")),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), interpType.LINEAR, TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]")),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]}"), interpType.LINEAR, TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"))
        );
    }


    private static Stream<Arguments> to_sequenceset() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), interpType.LINEAR, TGeomPoint.fromText("{[Point(1 1)@2019-09-01]}")),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), interpType.LINEAR, TGeomPoint.fromText("{[Point(1 1)@2019-09-01], [Point(2 2)@2019-09-02]}")),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"), interpType.LINEAR, TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]}")),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]}"), interpType.LINEAR, TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]}"))
        );
    }



    private static Stream<Arguments> set_interp() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1 1)@2019-09-01"), "TGeomPointInst", interpType.DISCRETE, TGeomPoint.fromText("{Point(1 1)@2019-09-01}")),
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"),"TGeomPointSeq", interpType.DISCRETE, TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}")),
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01]"),"TGeomPointSeq", interpType.DISCRETE, TGeomPoint.fromText("{Point(1 1)@2019-09-01}")),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01],[Point(2 2)@2019-09-03]}"), "TGeomPointSeqSet", interpType.DISCRETE, TGeomPoint.fromText("{Point(1 1)@2019-09-01,Point(2 2)@2019-09-03}"))
        );
    }


    private static Stream<Arguments> round() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("Point(1.123456789 1.123456789)@2019-09-01"), "TGeomPointInst", TGeomPoint.fromText("Point(1.12 1.12)@2019-09-01")),
                Arguments.of(TGeomPoint.fromText("{Point(1.123456789 1.123456789)@2019-09-01, Point(2.123456789 2.123456789)@2019-09-02}"),"TGeomPointSeq", TGeomPoint.fromText("{Point(1.12 1.12)@2019-09-01,Point(2.12 2.12)@2019-09-02}")),
                Arguments.of(TGeomPoint.fromText("[Point(1.123456789 1.123456789)@2019-09-01, Point(2.123456789 2.123456789)@2019-09-02]"),"TGeomPointSeq", TGeomPoint.fromText("[Point(1.12 1.12)@2019-09-01,Point(2.12 2.12)@2019-09-02]")),
                Arguments.of(TGeomPoint.fromText("{[Point(1.123456789 1.123456789)@2019-09-01, Point(2.123456789 2.123456789)@2019-09-02], [Point(1.123456789 1.123456789)@2019-09-03, Point(1.123456789 1.123456789)@2019-09-05]}"), "TGeomPointSeqSet", TGeomPoint.fromText("{[Point(1.12 1.12)@2019-09-01,Point(2.12 2.12)@2019-09-02], [Point(1.12 1.12)@2019-09-03,Point(1.12 1.12)@2019-09-05]}"))
        );
    }


    private static Stream<Arguments> insert() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02}"), "TGeomPointSeq",TGeomPoint.fromText("{Point(1 1)@2019-09-03}"), TGeomPoint.fromText("{Point(1 1)@2019-09-01, Point(2 2)@2019-09-02, Point(1 1)@2019-09-03}")  ),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", TGeomPoint.fromText("[Point(1 1)@2019-09-06]"), TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02],[Point(1 1)@2019-09-03, Point(1 1)@2019-09-06]}"))
        );
    }



    private static Stream<Arguments> append_sequence() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]"),"TGeomPointSeq", TGeomPoint.fromText("[Point(1 1)@2019-09-03]"), TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02], [Point(1 1)@2019-09-03]}")),
                Arguments.of(TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02],[Point(1 1)@2019-09-03, Point(1 1)@2019-09-05]}"), "TGeomPointSeqSet", TGeomPoint.fromText("[Point(1 1)@2019-09-06]"), TGeomPoint.fromText("{[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02],[Point(1 1)@2019-09-03, Point(1 1)@2019-09-05],[Point(1 1)@2019-09-06]}"))
        );
    }
















    /* ----------------------------------------------------------------------------- */
    /* ----------------------------------------------------------------------------- */
    /* ----------------------------------------------------------------------------- */





    @ParameterizedTest(name="source={0}, type={1}, interpolation={2}, expected={3}")
    @MethodSource("fromtemporal")
    void testFromTemporalConstructor(TGeomPoint source, String type, String interpolation, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointInst") {
            Geometry point = Geometry.fromEWKT("SRID=4326;POINT (1 1)");
            TGeomPointInst new_tg = (TGeomPointInst) TPoint.fromBaseTemp(point, (Temporal)source);
            assertEquals(new_tg.interp(),interpolation);
            assertTrue(new_tg instanceof TGeomPointInst);
            assertEquals(new_tg.interp(),interpolation);
        } else if (type == "TGeomPointSeq") {
            Geometry point = Geometry.fromEWKT("SRID=4326;POINT (1 1)");
            TGeomPointSeq new_tg = (TGeomPointSeq) TPoint.fromBaseTemp(point, (Temporal)source);
            assertTrue(new_tg instanceof TGeomPointSeq);
        } else if (type == "TGeomPointSeqSet"){
            Geometry point = Geometry.fromEWKT("SRID=4326;POINT (1 1)");
            TGeomPointSeqSet new_tg = (TGeomPointSeqSet) TPoint.fromBaseTemp(point, (Temporal)source);
            assertTrue(new_tg instanceof TGeomPointSeqSet);
        }
    }



    /** The temporal point of a base point over a time value, as the hand {@code from_base_time}. */
    private static Temporal fromBaseTime(Geometry p, MeosObject base, interpType interpolation) {
        if (base instanceof TsTzSet) {
            return TPoint.fromBaseTstzset(p, (TsTzSet) base);
        } else if (base instanceof TsTzSpan) {
            return TPoint.fromBaseTstzspan(p, (TsTzSpan) base, GeneratedFunctions.interptype_name(interpolation.getValue()));
        } else if (base instanceof TsTzSpanSet) {
            return TPoint.fromBaseTstzspanset(p, (TsTzSpanSet) base, GeneratedFunctions.interptype_name(interpolation.getValue()));
        }
        throw new UnsupportedOperationException("Operation not supported with type " + base.getClass());
    }

    @ParameterizedTest(name="source={0}, type={1}, interpolation={2}")
    @MethodSource("from_time")
    void testFromBaseTimeConstructor(MeosObject source, String type, interpType interpolation) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointInst") {
            Geometry p = Geometry.fromEWKT("POINT (1 1)");
            TGeomPointInst tg = (TGeomPointInst) fromBaseTime(p, source, interpolation);
            assertEquals(tg.interp(), switch (interpolation) { case INTERP_NONE -> "None"; case DISCRETE -> "Discrete"; case STEP -> "Step"; case LINEAR -> "Linear"; });
        } else if (type == "TGeomPointSeq") {
            Geometry p = Geometry.fromEWKT("POINT (1 1)");
            TGeomPointSeq tg = (TGeomPointSeq) fromBaseTime(p, source, interpolation);
        } else if (type == "TGeomPointSeqSet"){
            Geometry p = Geometry.fromEWKT("POINT (1 1)");
            TGeomPointSeqSet tg = (TGeomPointSeqSet) fromBaseTime(p, source, interpolation);
        }
    }



    @ParameterizedTest(name="source={0}, type={1}, interpolation={2}, expected={3}")
    @MethodSource("fromstring")
    void testFromStringConstructor(TGeomPoint source, String type, String interpolation, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointInst") {
            TGeomPointInst ti = (TGeomPointInst) TGeomPoint.fromText(expected);
            assertTrue(ti instanceof TGeomPointInst);
            assertEquals(interpolation, ti.interp());
            assertEquals(ti.toString(),expected);
        } else if (type == "TGeomPointSeq") {
            TGeomPointSeq ti = (TGeomPointSeq) TGeomPoint.fromText(expected);
            assertTrue(ti instanceof TGeomPointSeq);
            assertEquals(interpolation, ti.interp());
            assertEquals(ti.toString(),expected);
        } else if (type == "TGeomPointSeqSet"){
            TGeomPointSeqSet ti = (TGeomPointSeqSet) TGeomPoint.fromText(expected);
            assertTrue(ti instanceof TGeomPointSeqSet);
            assertEquals(interpolation, ti.interp());
            assertEquals(ti.toString(),expected);
        }
    }


    @ParameterizedTest(name="source={0}, type={1}, interpolation={2}, expected={3}")
    @MethodSource("fromstring")
    void testCopyConstructor(Temporal source, String type, String interpolation, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointInst") {
            TGeomPointInst ti = (TGeomPointInst) source.copy();
            assertTrue(ti instanceof TGeomPointInst);
            assertEquals(interpolation, ti.interp());
            assertEquals(ti.toString(),((TGeomPointInst)source).toString());
        } else if (type == "TGeomPointSeq") {
            TGeomPointSeq ti = (TGeomPointSeq) source.copy();
            assertTrue(ti instanceof TGeomPointSeq);
            assertEquals(ti.toString(),expected);
            assertEquals(ti.toString(),((TGeomPointSeq)source).toString());
        } else if (type == "TGeomPointSeqSet"){
            TGeomPointSeqSet ti = (TGeomPointSeqSet) source.copy();
            assertTrue(ti instanceof TGeomPointSeqSet);
            assertEquals(ti.toString(),expected);
            assertEquals(ti.toString(),((TGeomPointSeqSet)source).toString());
        }
    }


    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("bounding")
    void testBounding(TGeomPoint source, String type, STBox expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointInst") {
            //assertEquals(source.toStbox().asEWKT(15), expected.asEWKT(15));
        } else if (type == "TGeomPointSeq") {
            assertEquals(source.toStbox().asEWKT(15), expected.asEWKT(15));
        } else if (type == "TGeomPointSeqSet"){
            assertEquals(source.toStbox().asEWKT(15), expected.asEWKT(15));
        }
    }



    @ParameterizedTest(name="source={0}, type={1}, interpolation={2}, expected={3}")
    @MethodSource("fromstring")
    void testInterpolation(Temporal source, String type, String interpolation, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointInst") {
            assertEquals(source.interp(),interpolation);
        } else if (type == "TGeomPointSeq") {
            assertEquals(source.interp(),interpolation);
        } else if (type == "TGeomPointSeqSet"){
            assertEquals(source.interp(),interpolation);
        }
    }



    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("asmfjson")
    void testAsmfjson(Temporal source, String type, String expected) {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        System.out.println(source.asMFJSON(1, 3, 6, null));
    }


    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("fromstart")
    void testStartvalue(TGeomPoint source, String type,  String expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(MeosConvert.toGeometry(source.startValue().getInner(), 15).toString(), expected);
    }


    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("endstart")
    void testEndvalue(TGeomPoint source, String type,  String expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(MeosConvert.toGeometry(source.endValue().getInner(), 15).toString(), expected);
    }


    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("test_time")
    void testTime(TGeomPoint source, String type,  TsTzSpanSet expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((Temporal)source).time().toString(), expected.toString());
    }



    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("period")
    void testtstzspan(TGeomPoint source, String type,  TsTzSpan expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((Temporal)source).toTstzspan().toString(), expected.toString());
    }


    @ParameterizedTest(name="source={0}, type{1}, expected={2}")
    @MethodSource("period")
    void testTimeSpan(TGeomPoint source, String type,  TsTzSpan expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((Temporal)source).toTstzspan().toString(), expected.toString());
    }

    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("num_instant")
    void testNumInst(TGeomPoint source, String type,  int expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((Temporal)source).numInstants(), expected);
    }


    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("start_instant")
    void testStartInstant(String source, String type,  TGeomPoint expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointInst") {
            TGeomPointInst tg = (TGeomPointInst) TGeomPoint.fromText(source);
            TGeomPointInst new_tg = (TGeomPointInst) tg.startInstant();
            assertEquals(new_tg.toString(),expected.toString());
        } else if (type == "TGeomPointSeq") {
            TGeomPointSeq tg = (TGeomPointSeq) TGeomPoint.fromText(source);
            TGeomPointInst new_tg = (TGeomPointInst) tg.startInstant();
            assertEquals(new_tg.toString(),expected.toString());
        } else if (type == "TGeomPointSeqSet"){
            TGeomPointSeqSet tg = (TGeomPointSeqSet) TGeomPoint.fromText(source);
            TGeomPointInst new_tg = (TGeomPointInst) tg.startInstant();
            assertEquals(new_tg.toString(),expected.toString());
        }
    }



    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("end_instant")
    void testEndInstant(String source, String type,  TGeomPoint expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointInst") {
            TGeomPointInst tg = (TGeomPointInst) TGeomPoint.fromText(source);
            TGeomPointInst new_tg = (TGeomPointInst) tg.endInstant();
            assertEquals(new_tg.toString(),expected.toString());
        } else if (type == "TGeomPointSeq") {
            TGeomPointSeq tg = (TGeomPointSeq) TGeomPoint.fromText(source);
            TGeomPointInst new_tg = (TGeomPointInst) tg.endInstant();
            assertEquals(new_tg.toString(),expected.toString());
        } else if (type == "TGeomPointSeqSet"){
            TGeomPointSeqSet tg = (TGeomPointSeqSet) TGeomPoint.fromText(source);
            TGeomPointInst new_tg = (TGeomPointInst) tg.endInstant();
            assertEquals(new_tg.toString(),expected.toString());
        }
    }


    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("min_instant")
    void testMinInst(Temporal source, String type,  TGeomPointInst expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TGeomPointInst)source.minInstant()).toString(), expected.toString());
    }



    @ParameterizedTest(name="source={0}, type={1}, expected={2}")
    @MethodSource("max_instant")
    void testMaxInst(Temporal source, String type,  TGeomPointInst expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TGeomPointInst)source.maxInstant()).toString(), expected.toString());
    }


    @ParameterizedTest(name="source={0}, n={1}, expected={2}")
    @MethodSource("instantn")
    void testInstN(Temporal source, int n,  TGeomPointInst expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(((TGeomPointInst)source.instantN(n + 1)).toString(), expected.toString());
    }


    @ParameterizedTest(name="source={0}, n={1}")
    @MethodSource("num_timestamps")
    void testNumTimestamps(Temporal source, int n) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.numTimestamps(), n);
    }


    @ParameterizedTest(name="source={0}, local={1}")
    @MethodSource("start_timestamps")
    void testStartTimestamps(Temporal source, LocalDateTime local) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.startTimestamptz(), local.atOffset(ZoneOffset.UTC));
    }


    @ParameterizedTest(name="source={0}, local={1}")
    @MethodSource("end_timestamps")
    void testEndTimestamps(Temporal source, LocalDateTime local) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.endTimestamptz(), local.atOffset(ZoneOffset.UTC));
    }


    @ParameterizedTest(name="source={0}, hash={1}")
    @MethodSource("hash")
    void testHash(Temporal source, long hash) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.hash(), hash);
    }


    @ParameterizedTest(name="source={0}, hash={1}")
    @MethodSource("length")
    void testLength(TGeomPoint source, double hash) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals((float) ((TPoint)source).length(true), hash);
    }


    @ParameterizedTest(name="source={0}, tfloat={1}")
    @MethodSource("cumullength")
    void testCumulLength(TGeomPoint source, TFloat tfloat) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.cumulativeLength(true).asText(15), tfloat.asText(15));
    }


    @ParameterizedTest(name="source={0}, tfloat={1}")
    @MethodSource("xy")
    void testXY(TGeomPoint source, TFloat tfloat) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.getX().asText(15), tfloat.asText(15));
        assertEquals(source.getY().asText(15), tfloat.asText(15));
    }


    @ParameterizedTest(name="source={0}, tfloat={1}")
    @MethodSource("xyz")
    void testXYZ(TGeomPoint source, TFloat tfloat) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.getX().asText(15), tfloat.asText(15));
        assertEquals(source.getY().asText(15), tfloat.asText(15));
        assertEquals(source.getZ().asText(15), tfloat.asText(15));
    }


    @ParameterizedTest(name="source={0}, val={1}")
    @MethodSource("hasz")
    void testHasz(TGeomPoint source, boolean val) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.toStbox().hasZ(), val);
    }


    @ParameterizedTest(name="source={0}, val={1}")
    @MethodSource("is_simple")
    void testIsSimple(TGeomPoint source, boolean val) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.isSimple(), val);
    }


    @ParameterizedTest(name="source={0}, val={1}")
    @MethodSource("is_simple")
    void testSRID(TGeomPoint source, boolean val) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(source.SRID(), 0);
    }



    @ParameterizedTest(name="source={0}, type={1}, val={2}")
    @MethodSource("angular_difference")
    void testAngula(TGeomPoint source, String type, TFloat val) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointSeq"){
            TFloatSeq tf = (TFloatSeq) ((TFloat) source.angularDifference()).degrees(true);
            assertEquals(tf.asText(15), val.asText(15));
        } else if (type == "TGeomPointSeqSet") {
            TFloatSeq tf = (TFloatSeq) ((TFloat) source.angularDifference()).degrees(true);
            assertEquals(tf.asText(15), val.asText(15));
        }

    }


    @ParameterizedTest(name="source={0}, TGeom={1}")
    @MethodSource("to_instant")
    void testToInstant(Temporal source, TGeomPointInst TGeom) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TGeomPointInst tmp = (TGeomPointInst) source.asTinstant();
        assertTrue(tmp instanceof TGeomPointInst);
        assertEquals(tmp.toString(),TGeom.toString());
    }


    @ParameterizedTest(name="source={0}, interpolation={1}, TGeom={2}")
    @MethodSource("to_sequence")
    void testToSequence(Temporal source, interpType interpolation, TGeomPointSeq TGeom) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TGeomPointSeq tmp = (TGeomPointSeq) source.asTsequence(GeneratedFunctions.interptype_name(interpolation.getValue()));
        assertTrue(tmp instanceof TGeomPointSeq);
        assertEquals(tmp.toString(),TGeom.toString());
    }


    @ParameterizedTest(name="source={0}, interpolation={1}, TGeom={2}")
    @MethodSource("to_sequenceset")
    void testToSequenceSet(Temporal source, interpType interpolation, TGeomPointSeqSet TGeom) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TGeomPointSeqSet tmp = (TGeomPointSeqSet) source.asTsequenceset(GeneratedFunctions.interptype_name(interpolation.getValue()));
        assertTrue(tmp instanceof TGeomPointSeqSet);
        assertEquals(tmp.toString(),TGeom.toString());
    }


    @ParameterizedTest(name="source={0}, type={1}, interpolation={2}, TGeom={3}")
    @MethodSource("set_interp")
    void testSetInterp(Temporal source, String type, interpType interpolation, TGeomPointSeq TGeom) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointInst"){
            TGeomPointSeq tmp = (TGeomPointSeq) source.setInterp(GeneratedFunctions.interptype_name(interpolation.getValue()));
            assertTrue(tmp instanceof TGeomPointSeq);
            assertEquals(tmp.toString(),TGeom.toString());
        } else if (type == "TGeomPointSeq") {
            TGeomPointSeq tmp = (TGeomPointSeq) source.setInterp(GeneratedFunctions.interptype_name(interpolation.getValue()));
            assertTrue(tmp instanceof TGeomPointSeq);
            assertEquals(tmp.toString(),TGeom.toString());
        } else if (type == "TGeomPointSeqSet"){
            TGeomPointSeq tmp = (TGeomPointSeq) source.setInterp(GeneratedFunctions.interptype_name(interpolation.getValue()));
            assertTrue(tmp instanceof TGeomPointSeq);
            assertEquals(tmp.toString(),TGeom.toString());
        }

    }



    @ParameterizedTest(name="source={0}, type={1}, TGeom={2}")
    @MethodSource("round")
    void testRound(TPoint source, String type, TPoint TGeom) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if(type == "TGeomPointInst" ){
            assertTrue(source instanceof TGeomPointInst);
            assertEquals(source.round(2).toString(),TGeom.toString());
        } else if (type == "TGeomPointSeq" ) {
            assertTrue(source instanceof TGeomPointSeq);
            assertEquals(source.round(2).toString(),TGeom.toString());
        } else if (type == "TGeomPointSeqSet" ) {
            assertTrue(source instanceof TGeomPointSeqSet);
            assertEquals(source.round(2).toString(),TGeom.toString());
        }
    }


    @ParameterizedTest(name="source={0}, type={1}, add={2}, expected={3}")
    @MethodSource("insert")
    void testInsert(Temporal source, String type, Temporal add, Temporal expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        if (type == "TGeomPointSeq"){
            TGeomPointSeq TGeom = (TGeomPointSeq) source.insert(add, true);
            assertEquals(TGeom.toString(), ((TGeomPointSeq) expected).toString());
        } else if (type == "TGeomPointSeqSet") {
            TGeomPointSeqSet TGeom = (TGeomPointSeqSet) source.insert(add, true);
            assertEquals(TGeom.toString(), ((TGeomPointSeqSet) expected).toString());
        }
    }


    @ParameterizedTest(name="source={0}, type={1}, tgeoseq={2}, expected={3}")
    @MethodSource("append_sequence")
    void testAppendSequence(Temporal source, String type, TGeomPointSeq tgeoseq, Temporal expected) throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");

        if (type == "TGeomPointSeq"){
            TGeomPointSeqSet tseq = (TGeomPointSeqSet) source.appendTsequence(tgeoseq, false);
            assertEquals(tseq.toString(), ((TGeomPointSeqSet)expected).toString() );


        } else if (type == "TGeomPointSeqSet") {
            TGeomPointSeqSet tseq = (TGeomPointSeqSet) source.appendTsequence(tgeoseq, false);
            assertEquals(tseq.toString(),  ((TGeomPointSeqSet) expected).toString() );
        }


    }


    @org.junit.jupiter.api.Test
    void testSpaceSplit() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TGeomPoint source = (TGeomPoint) TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(3 1)@2019-09-03]");
        java.util.List<PointTPoint> fragments = source.spaceSplit(2, 2, 2, Geometry.fromEWKT("Point (0 0 0)"),
            false, false);
        assertEquals(2, fragments.size());
        assertEquals("POINT(0 0)", fragments.get(0).point().asText(15));
        assertEquals("{[POINT(1 1)@2019-09-01 00:00:00+00, POINT(2 1)@2019-09-02 00:00:00+00)}",
            fragments.get(0).tpoint().toString());
        assertEquals("POINT(2 0)", fragments.get(1).point().asText(15));
        assertEquals("{[POINT(2 1)@2019-09-02 00:00:00+00, POINT(3 1)@2019-09-03 00:00:00+00]}",
            fragments.get(1).tpoint().toString());
    }

    @org.junit.jupiter.api.Test
    void testSpaceTimeSplit() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TGeomPoint source = (TGeomPoint) TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(3 1)@2019-09-03]");
        java.util.List<PointTimeTPoint> fragments = source.spaceTimeSplit(10, 10, 10, java.time.Duration.ofDays(1),
            Geometry.fromEWKT("Point (0 0 0)"), OffsetDateTime.of(2019, 9, 1, 0, 0, 0, 0, ZoneOffset.UTC), false, false, Text.fromCstring("UTC"));
        assertEquals(2, fragments.size());
        assertEquals("POINT(0 0)", fragments.get(1).point().asText(15));
        assertEquals(OffsetDateTime.of(2019, 9, 2, 0, 0, 0, 0, ZoneOffset.UTC),
            fragments.get(1).time().withOffsetSameInstant(ZoneOffset.UTC));
        assertEquals("{[POINT(1 1)@2019-09-01 00:00:00+00, POINT(2 1)@2019-09-02 00:00:00+00)}",
            fragments.get(0).tpoint().toString());
        assertEquals("{[POINT(2 1)@2019-09-02 00:00:00+00, POINT(3 1)@2019-09-03 00:00:00+00)}",
            fragments.get(1).tpoint().toString());
    }

    @org.junit.jupiter.api.Test
    void testSpaceTimeSplitTimeOrigin() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TGeomPoint source = (TGeomPoint) TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(3 1)@2019-09-03]");
        java.util.List<PointTimeTPoint> fragments = source.spaceTimeSplit(10, 10, 10, java.time.Duration.ofDays(1),
            Geometry.fromEWKT("Point (0 0 0)"), OffsetDateTime.of(2019, 9, 1, 12, 0, 0, 0, ZoneOffset.UTC), false, false, Text.fromCstring("UTC"));
        assertEquals(3, fragments.size());
        assertEquals("{[POINT(1 1)@2019-09-01 00:00:00+00, POINT(1.5 1)@2019-09-01 12:00:00+00)}",
            fragments.get(0).tpoint().toString());
        assertEquals("{[POINT(1.5 1)@2019-09-01 12:00:00+00, POINT(2.5 1)@2019-09-02 12:00:00+00)}",
            fragments.get(1).tpoint().toString());
        assertEquals("{[POINT(2.5 1)@2019-09-02 12:00:00+00, POINT(3 1)@2019-09-03 00:00:00+00]}",
            fragments.get(2).tpoint().toString());
        assertEquals(2, source.spaceTimeSplit(10, 10, 10, java.time.Duration.ofDays(1),
            Geometry.fromEWKT("Point (0 0 0)"), OffsetDateTime.of(2000, 1, 3, 0, 0, 0, 0, ZoneOffset.UTC),
            false, false, Text.fromCstring("UTC")).size());
    }

    @org.junit.jupiter.api.Test
    void testValuesStboxesMakeSimple() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TGeomPointSeq source = (TGeomPointSeq) TGeomPoint.fromText("[Point(1 1)@2019-09-01, Point(2 2)@2019-09-02]");
        java.util.List<Temporal> values = source.instants();
        assertEquals(2, values.size());
        assertEquals("POINT(1 1)@2019-09-01 00:00:00+00", values.get(0).toString());
        assertEquals("POINT(2 2)@2019-09-02 00:00:00+00", values.get(1).toString());
        assertEquals(1, source.stboxes().size());
        java.util.List<Temporal> simple = TGeomPoint.fromText("[Point(0 0)@2019-09-01, Point(2 2)@2019-09-02, "
            + "Point(2 0)@2019-09-03, Point(0 2)@2019-09-04]").makeSimple();
        assertEquals(2, simple.size());
        assertEquals("[POINT(0 0)@2019-09-01 00:00:00+00, POINT(2 2)@2019-09-02 00:00:00+00, "
            + "POINT(2 0)@2019-09-03 00:00:00+00)", simple.get(0).toString());
        assertEquals("[POINT(2 0)@2019-09-03 00:00:00+00, POINT(0 2)@2019-09-04 00:00:00+00]",
            simple.get(1).toString());
    }


    @org.junit.jupiter.api.Test
    void testValueSet() throws ParseException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TGeomPointSeq source = (TGeomPointSeq) TGeomPoint.fromText(
            "SRID=3812;[Point(1.123456 1)@2019-09-01, Point(2 2)@2019-09-02, Point(1.123456 1)@2019-09-03]");
        assertEquals("SRID=3812;{\"POINT(1.12 1)\", \"POINT(2 2)\"}",
            ((GeomSet) GeoSet.make(source.values()).round(2)).asEWKT(6));
    }
}
