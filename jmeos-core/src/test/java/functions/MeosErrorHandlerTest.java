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

import functions.GeneratedFunctions;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for {@link MeosErrorHandler}.
 *
 * These tests call {@code apply()} directly (simulating what MEOS does natively)
 * then call {@code checkError()} to verify that the right exception subclass
 * is thrown, that error levels are respected, and that the handler's state
 * is correctly reset after each event.
 *
 * MEOS must be initialized before running these tests because checkError()
 * is designed to be called after native MEOS function wrappers.
 */
@DisplayName("MeosErrorHandler")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@ExtendWith(TestLogger.class)
class MeosErrorHandlerTest {

    private static final error_handler_fn HANDLER = new MeosErrorHandler();

    // MEOS lifecycle

    @BeforeAll
    static void initMeos() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
    }

    /*
     meos_finalize() is intentionally NOT called here.

     From what I understand: Surefire runs all test classes in the same forked JVM. If another test class
     has already called meos_finalize() before this one, calling it again causes
     a double-free of MEOS global resources, which triggers a native SIGABRT
     (exit code 134) and then crashes the forked JVM.

    @AfterAll
    static void finalizeMeos() {
        GeneratedFunctions.meos_finalize();
    }

    */

    // Reset handler state between tests (in case a previous test left dirty state)
    @BeforeEach
    void resetState() {
        // Consume any leftover error silently
        try { MeosErrorHandler.checkError(); } catch (MeosException ignored) {}
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    /** Simulates MEOS calling the error callback, then triggers checkError(). */
    private static MeosException triggerAndCheck(int level, int code, String message) {
        HANDLER.apply(level, code, message);
        return assertThrows(MeosException.class, MeosErrorHandler::checkError);
    }

    /** Simulates MEOS calling the error callback at ERROR level. */
    private static MeosException error(int code, String message) {
        return triggerAndCheck(errorLevel.MEOS_ERROR.getValue(), code, message);
    }

    // =========================================================================
    // 1. Error levels
    // =========================================================================

    @Nested
    @DisplayName("Error levels")
    class ErrorLevelTest {

        @Test
        @Order(0)
        @DisplayName("INFO level does not throw")
        void infoLevelDoesNotThrow() {
            HANDLER.apply(errorLevel.MEOS_INFO.getValue(), errorCode.MEOS_ERR_TEXT_INPUT.getValue(), "info msg");
            assertDoesNotThrow(MeosErrorHandler::checkError);
        }

        @Test
        @Order(1)
        @DisplayName("NOTICE level does not throw")
        void noticeLevelDoesNotThrow() {
            HANDLER.apply(errorLevel.MEOS_NOTICE.getValue(), errorCode.MEOS_ERR_TEXT_INPUT.getValue(), "notice msg");
            assertDoesNotThrow(MeosErrorHandler::checkError);
        }

        @Test
        @Order(2)
        @DisplayName("WARNING level does not throw")
        void warningLevelDoesNotThrow() {
            HANDLER.apply(errorLevel.MEOS_WARNING.getValue(), errorCode.MEOS_ERR_TEXT_INPUT.getValue(), "warning msg");
            assertDoesNotThrow(MeosErrorHandler::checkError);
        }

        @Test
        @Order(3)
        @DisplayName("ERROR level throws")
        void errorLevelThrows() {
            HANDLER.apply(errorLevel.MEOS_ERROR.getValue(), errorCode.MEOS_ERR_TEXT_INPUT.getValue(), "error msg");
            assertThrows(MeosException.class, MeosErrorHandler::checkError);
        }

        @Test
        @Order(4)
        @DisplayName("Unknown level throws as fallback")
        void unknownLevelThrows() {
            HANDLER.apply(99, errorCode.MEOS_ERR_TEXT_INPUT.getValue(), "unknown level");
            assertThrows(MeosException.class, MeosErrorHandler::checkError);
        }
    }

    // =========================================================================
    // 2. No error state
    // =========================================================================

    @Test
    @Order(10)
    @DisplayName("checkError() with no pending error does not throw")
    void checkErrorWithNoPendingError() {
        assertDoesNotThrow(MeosErrorHandler::checkError);
    }

    // =========================================================================
    // 3. State reset after throw
    // =========================================================================

    @Test
    @Order(11)
    @DisplayName("State is reset after checkError() throws (no double exception)")
    void stateResetAfterThrow() {
        HANDLER.apply(errorLevel.MEOS_ERROR.getValue(), errorCode.MEOS_ERR_TEXT_INPUT.getValue(), "first error");
        assertThrows(MeosException.class, MeosErrorHandler::checkError);
        // Second call must not throw: state was cleared by the first throw
        assertDoesNotThrow(MeosErrorHandler::checkError);
    }

    // =========================================================================
    // 4. Message and code forwarding
    // =========================================================================

    @Test
    @Order(12)
    @DisplayName("Exception carries the original message and code")
    void exceptionCarriesMessageAndCode() {
        MeosException ex = error(errorCode.MEOS_ERR_TEXT_INPUT.getValue(), "my specific message");
        assertEquals("my specific message", ex.getMessage());
        assertEquals(errorCode.MEOS_ERR_TEXT_INPUT.getValue(), ex.getCode());
    }

    // =========================================================================
    // 5. Code → exception class mapping
    // =========================================================================

    @Nested
    @DisplayName("Code → exception class mapping")
    class CodeMappingTest {

        @Test
        @DisplayName("every code but success raises an exception of its own, directly a MeosException")
        void everyCodeHasItsOwnException() {
            java.util.Set<Class<?>> seen = new java.util.HashSet<>();
            for (errorCode c : errorCode.values()) {
                if (c.getValue() == 0) {
                    continue;
                }
                MeosException ex = error(c.getValue(), c.name());
                assertEquals(MeosException.class, ex.getClass().getSuperclass(), c.name());
                assertEquals(c.getValue(), ex.getCode(), c.name());
                assertEquals(c.name(), ex.getMessage());
                assertTrue(seen.add(ex.getClass()), c.name() + " shares its exception with another code");
            }
        }

        @Test
        @DisplayName("an exception is named after its code, acronyms in capitals")
        void exceptionNamedAfterItsCode() {
            assertInstanceOf(MeosInternalErrorException.class,
                    error(errorCode.MEOS_ERR_INTERNAL_ERROR.getValue(), "internal"));
            assertInstanceOf(MeosInvalidArgValueException.class,
                    error(errorCode.MEOS_ERR_INVALID_ARG_VALUE.getValue(), "bad arg value"));
            assertInstanceOf(MeosFeatureNotSupportedException.class,
                    error(errorCode.MEOS_ERR_FEATURE_NOT_SUPPORTED.getValue(), "not supported"));
            assertInstanceOf(MeosMFJSONInputException.class,
                    error(errorCode.MEOS_ERR_MFJSON_INPUT.getValue(), "bad mfjson"));
            assertInstanceOf(MeosTextInputException.class,
                    error(errorCode.MEOS_ERR_TEXT_INPUT.getValue(), "bad text"));
            assertInstanceOf(MeosWKBInputException.class,
                    error(errorCode.MEOS_ERR_WKB_INPUT.getValue(), "bad wkb"));
            assertInstanceOf(MeosGEOJSONOutputException.class,
                    error(errorCode.MEOS_ERR_GEOJSON_OUTPUT.getValue(), "geojson out error"));
        }

        @Test
        @DisplayName("a code the catalog does not name raises the unspecified internal error")
        void unknownCodeFallback() {
            MeosException ex = error(999, "unknown error code");
            assertEquals(MeosInternalErrorException.class, ex.getClass());
            assertEquals(999, ex.getCode());
            assertEquals("unknown error code", ex.getMessage());
        }
    }
}
