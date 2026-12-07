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

package functions;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import types.TFloat;
import types.TGeomPoint;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The exception a failing MEOS call raises is the one of the code MEOS raised the error with: an
 * exception class per code of the catalog's error contract, each directly a {@link MeosException}.
 */
@DisplayName("MEOS error taxonomy")
@ExtendWith(TestLogger.class)
class MeosErrorTaxonomyTest {

    @BeforeAll
    static void initMeos() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
    }

    @BeforeEach
    void resetHandlerState() {
        try { MeosErrorHandler.checkError(); } catch (MeosException ignored) {}
    }

    @Test
    @DisplayName("the exception of a code carries its message and code, and prints its class")
    void exceptionCarriesMessageAndCode() {
        MeosException ex = new MeosInvalidArgValueException("bad value", 12);
        assertEquals("bad value", ex.getMessage());
        assertEquals(12, ex.getCode());
        assertEquals("MeosInvalidArgValueException (12): bad value", ex.toString());
        assertInstanceOf(RuntimeException.class, ex);
    }

    @Test
    @DisplayName("success raises nothing")
    void successRaisesNothing() {
        assertNull(MeosErrors.exceptionFor(errorCode.MEOS_SUCCESS.getValue(), "ok"));
    }

    @Nested
    @DisplayName("Native MEOS trigger")
    class NativeTrigger {

        @Test
        @DisplayName("intspan_make with a lower bound above the upper: MeosInvalidArgValueException")
        void invalidArgValue() {
            assertThrows(MeosInvalidArgValueException.class,
                    () -> GeneratedFunctions.intspan_make(300, 100, true, true));
        }

        @Test
        @DisplayName("tsequence_make of no instant: MeosInvalidArgException")
        void invalidArg() {
            assertThrows(MeosInvalidArgException.class,
                    () -> GeneratedFunctions.tsequence_make(null, 0, true, true,
                            GeneratedFunctions.interptype_from_string("linear"), false));
        }

        @Test
        @DisplayName("a temporal point of a malformed timestamp: MeosInternalTypeErrorException")
        void internalTypeError() {
            assertThrows(MeosInternalTypeErrorException.class,
                    () -> TGeomPoint.fromText("POINT(181.0 91.0@not-a-date"));
        }

        @Test
        @DisplayName("div_tfloat_float(x, 0.0): MeosDivisionByZeroException")
        void divisionByZero() {
            TFloat sog = TFloat.fromText("12.5@2024-06-01 08:00:00+00");
            assertThrows(MeosDivisionByZeroException.class,
                    () -> GeneratedFunctions.div_tfloat_float(sog.getInner(), 0.0));
        }

        @Test
        @DisplayName("a temporal point of text that is no WKT: MeosTextInputException")
        void textInput() {
            assertThrows(MeosTextInputException.class, () -> TGeomPoint.fromText("not-a-wkt"));
        }

        @Test
        @DisplayName("a truncated MF-JSON document: MeosMFJSONInputException")
        void mfjsonInput() {
            assertThrows(MeosMFJSONInputException.class,
                    () -> GeneratedFunctions.tgeompoint_from_mfjson(
                            "{\"type\":\"MovingPoint\",\"coordinates\":[[1.0,2.0"));
        }

        @Test
        @DisplayName("a corrupt hex-encoded WKB: MeosWKBInputException")
        void wkbInput() {
            assertThrows(MeosWKBInputException.class,
                    () -> GeneratedFunctions.temporal_from_hexwkb("DEADBEEFCAFE0123456789ABCDEF"));
        }

        @Test
        @DisplayName("a truncated GeoJSON document: MeosGEOJSONInputException")
        void geojsonInput() {
            assertThrows(MeosGEOJSONInputException.class,
                    () -> GeneratedFunctions.geo_from_geojson("{\"type\":\"Point\",\"coord"));
        }
    }
}
