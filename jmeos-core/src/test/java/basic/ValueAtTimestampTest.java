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
import functions.error_handler;
import functions.error_handler_fn;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import types.TBool;
import types.TFloat;
import types.TInt;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Value at timestamp")
class ValueAtTimestampTest {

    static error_handler_fn errorHandler = new error_handler();

    @BeforeAll
    static void init() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
    }

    private static OffsetDateTime day(int d) {
        return OffsetDateTime.of(2019, 9, d, 0, 0, 0, 0, ZoneOffset.UTC);
    }

    @Test
    @DisplayName("tint reports the integer it holds")
    void tintValueAtTimestamp() {
        TInt seq = TInt.fromText("[25@2019-09-01, 35@2019-09-02]");
        assertEquals(25, seq.valueAtTimestamptz(day(1), true));
    }

    @Test
    @DisplayName("tfloat reports the double it holds")
    void tfloatValueAtTimestamp() {
        TFloat seq = TFloat.fromText("[1.5@2019-09-01, 2.5@2019-09-02]");
        assertEquals(1.5, seq.valueAtTimestamptz(day(1), true), 1e-6);
    }

    @Test
    @DisplayName("tbool reports the boolean it holds")
    void tboolValueAtTimestamp() {
        TBool seq = TBool.fromText("[true@2019-09-01, true@2019-09-02]");
        assertTrue(seq.valueAtTimestamptz(day(1), true));
    }
}
