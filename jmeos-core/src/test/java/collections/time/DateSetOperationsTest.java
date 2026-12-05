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

package collections.time;

import functions.GeneratedFunctions;

import functions.error_handler;
import functions.error_handler_fn;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import types.DateSet;
import types.DateSpan;
import types.DateSpanSet;
import types.Span;
import utils.ConversionUtils;
import utils.TestLogger;

import java.sql.SQLException;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@ExtendWith(TestLogger.class)
class DateSetOperationsTest {

    static error_handler_fn errorHandler = new error_handler();

    DateSetOperationsTest() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
    }

    /** The MEOS {@code DateADT} of a date, the representation of a date in the generated classes. */
    private static int date(int year, int month, int day) {
        return ConversionUtils.date_to_date_adt(LocalDate.of(year, month, day));
    }

    @Test
    void spanIntersectionIsASpan() throws Exception {
        DateSpan a = DateSpan.fromText("[2019-09-01, 2019-09-10]");
        DateSpan b = DateSpan.fromText("[2019-09-05, 2019-09-15]");
        Span result = a.intersection(b);
        DateSpan span = assertInstanceOf(DateSpan.class, result);
        assertEquals(date(2019, 9, 5), span.lower());
        assertEquals(date(2019, 9, 11), span.upper());
    }

    @Test
    void setIntersectionIsASet() throws Exception {
        DateSet a = DateSet.fromText("{2019-09-01, 2019-09-03, 2019-09-05}");
        DateSet b = DateSet.fromText("{2019-09-03, 2019-09-05, 2019-09-07}");
        DateSet result = assertInstanceOf(DateSet.class, a.intersection(b));
        assertEquals(2, result.numValues());
    }

    @Test
    void setMinusIsASet() throws Exception {
        DateSet a = DateSet.fromText("{2019-09-01, 2019-09-03, 2019-09-05}");
        DateSet b = DateSet.fromText("{2019-09-03, 2019-09-05, 2019-09-07}");
        DateSet result = assertInstanceOf(DateSet.class, a.minus(b));
        assertEquals(1, result.numValues());
    }

    @Test
    void subtractDateFromSetIsASet() throws Exception {
        DateSet a = DateSet.fromText("{2019-09-01, 2019-09-03, 2019-09-05}");
        DateSet result = assertInstanceOf(DateSet.class, DateSet.minus(date(2019, 9, 2), a));
        assertEquals(1, result.numValues());
    }

    @Test
    void subtractDateFromSpanIsASpanSet() throws Exception {
        DateSpan a = DateSpan.fromText("[2019-09-01, 2019-09-10]");
        assertInstanceOf(DateSpanSet.class, DateSpan.minus(date(2019, 9, 20), a));
    }

    @Test
    void subtractDateFromSpanSetIsASpanSet() throws Exception {
        DateSpanSet a = DateSpanSet.fromText("{[2019-09-01, 2019-09-05], [2019-09-10, 2019-09-15]}");
        assertInstanceOf(DateSpanSet.class, DateSpanSet.minus(date(2019, 9, 20), a));
    }
}
