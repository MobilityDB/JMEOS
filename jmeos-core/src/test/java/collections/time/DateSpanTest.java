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

import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import types.DateSet;
import types.DateSpan;
import types.DateSpanSet;
import types.Span;
import types.TsTzSpan;

import java.util.List;

import functions.*;
import utils.ConversionUtils;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(TestLogger.class)
class DateSpanTest {
    private final DateSpan dspan;
    private final DateSpan dspan2;

    DateSpanTest() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        dspan = DateSpan.fromText("[2019-09-25, 2019-09-27]");
        dspan2 = DateSpan.fromText("[2019-09-08, 2019-09-10)");
    }

    static error_handler_fn errorHandler = new error_handler();

    /** The MEOS {@code DateADT} of a date, the representation of a date in the generated classes. */
    private static int date(int year, int month, int day) {
        return ConversionUtils.date_to_date_adt(LocalDate.of(year, month, day));
    }

    public void assert_datespan_equality(DateSet vset, List<LocalDate> timestamps){
        assertEquals(vset.numValues(), timestamps.size());
    }

    @Test
    public void testStringConstructor(){
        System.out.println(dspan.toString());
        assertEquals("[2019-09-25, 2019-09-28)", dspan.toString());
    }

    @Test
    public void testLowerUpper(){
        assertEquals(date(2019, 9, 25), dspan.lower());
        assertEquals(date(2019, 9, 28), dspan.upper());
    }

    @Test
    public void testFromAsConstructor() {
        assertEquals(dspan.toString(), DateSpan.fromText(dspan.toString()).toString());
        String wkb= DateSpan.fromWKB(dspan.asWKB((byte) 0)).toString();
        System.out.println(wkb);
        String hexwkb= Span.fromHexWKB(dspan.asHexWKB((byte) 0)).toString();
        System.out.println(hexwkb);
        assertEquals(dspan.toString(), wkb);
        assertEquals(dspan.toString(), hexwkb);
    }

    // Collection Conversion Tests
    @Test
    public void testToSpanSet() {
        DateSpanSet expectedSpan = DateSpanSet.fromText("{[2019-09-25, 2019-09-28)}");
        System.out.println(dspan.toSpanset().toString());
        assertEquals(expectedSpan.toString(), dspan.toSpanset().toString());
    }

    @Test
    public void testTstzspan() {
        TsTzSpan expectedSpan = TsTzSpan.fromText("[2019-09-25 00:00:00+00, 2019-09-28 00:00:00+00)");
        System.out.println(dspan.toTstzspan().toString());
        assertEquals(expectedSpan.toString(), dspan.toTstzspan().toString());
    }

    // Accessor Tests
    @Test
    public void testDuration() {
        Duration expectedDuration = Duration.ofDays(3);  // Assuming duration counts days between the start and end date.
        assertEquals(expectedDuration, dspan.duration());
    }

    @Test
    public void testStartElement() {
        assertEquals(date(2019, 9, 25), ((DateSpanSet) dspan.toSpanset()).startDate());
    }

    @Test
    public void testEndElement() {
        assertEquals(date(2019, 9, 28), ((DateSpanSet) dspan.toSpanset()).endDate());
    }

    // Transformation tests
    @Test
    public void testScale() {
        DateSpan expected_datespan = DateSpan.fromText("[2019-09-25, 2019-10-11)");
        System.out.println(dspan.scale(15).toString());
        assertEquals(expected_datespan.toString(), dspan.scale(15).toString());
    }

    @Test
    public void testShift() {
        DateSpan expected_datespan = DateSpan.fromText("[2019-10-10, 2019-10-13)");
        System.out.println(dspan.shift(15).toString());
        assertEquals(expected_datespan.toString(), dspan.shift(15).toString());
    }

    @Test
    public void testShiftScale() {
        DateSpan expected_datespan = DateSpan.fromText("[2019-10-10, 2019-10-26)");
        System.out.println(dspan.shiftScale(15, 15).toString());
        assertEquals(expected_datespan.toString(), dspan.shiftScale(15, 15).toString());
    }

    // Position Functions Tests
    @ParameterizedTest(name="otherDateSetStr={0}, expected={1}")
    @CsvSource({
            "'[2020-01-01, 2020-01-31)', false"
    })
    public void testIsContainedIn(String otherDateSetStr, boolean expected) throws Exception {
        DateSpan otherDateSpan = DateSpan.fromText(otherDateSetStr);
        System.out.println(otherDateSpan.toString());
        assertEquals(expected, dspan.contained(otherDateSpan));
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "2019-09-26, true",
            "'[2020-01-01, 2020-01-31]', false"
    })
    public void testContains(Object other, boolean expected) throws Exception {
        if (other instanceof String) {
            System.out.println(other);
            if (((String) other).length() <= 10) {
                LocalDate date = LocalDate.parse((CharSequence) other);
                assertEquals(expected, dspan.contains(ConversionUtils.date_to_date_adt(date)));
            } else {
                DateSpan otherDateSpan = DateSpan.fromText(String.valueOf(other));
                assertEquals(expected, dspan.contains(otherDateSpan));
            }
        } else if (other instanceof LocalDate) {
            assertEquals(expected, dspan.contains(ConversionUtils.date_to_date_adt((LocalDate) other)));
        }
    }

    @Test
    public void testAdjacent() throws Exception {
        String otherDateSpanStr= "[2019-09-28, 2020-01-31]";
        DateSpan otherDateSpan= DateSpan.fromText(otherDateSpanStr);
        assertTrue(dspan.adjacent(otherDateSpan));
    }

    @Test
    public void testOverlaps() throws Exception {
        String otherDateSpanStr= "[2019-09-26, 2020-01-31]";
        DateSpan otherDateSpan= DateSpan.fromText(otherDateSpanStr);
        assertTrue(dspan.overlaps(otherDateSpan));
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "'[2018-01-01, 2018-01-31]', false",
            "'[2020-01-01, 2020-01-31]', true"
    })
    public void testIsBefore(Object other, boolean expected) throws Exception {
        if (other instanceof String) {
            DateSpan otherDateSpan = DateSpan.fromText(String.valueOf(other));
            assertEquals(expected, dspan.left(otherDateSpan));
        } else if (other instanceof LocalDate) {
            assertEquals(expected, dspan.before(ConversionUtils.date_to_date_adt((LocalDate) other)));
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "'[2018-01-01, 2018-01-31]', false",
            "'[2020-01-01, 2020-01-31]', true"
    })
    public void testIsOverOrBefore(Object other, boolean expected) throws Exception {
        if (other instanceof LocalDate) {
            assertEquals(expected, dspan.overbefore(ConversionUtils.date_to_date_adt((LocalDate) other)));
        } else if (other instanceof String) {
            DateSpan otherDateSet = DateSpan.fromText(String.valueOf(other));
            assertEquals(expected, dspan.overleft(otherDateSet));
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "'[2018-01-01, 2018-01-31]', true",
            "'[2020-01-01, 2020-01-31]', false"
    })
    public void testIsAfter(Object other, boolean expected) throws Exception {
        if (other instanceof LocalDate) {
            assertEquals(expected, dspan.after(ConversionUtils.date_to_date_adt((LocalDate) other)));
        } else if (other instanceof String) {
            DateSpan otherDateSet = DateSpan.fromText(String.valueOf(other));
            assertEquals(expected, dspan.right(otherDateSet));
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "'[2018-01-01, 2018-01-31]', true",
            "'[2020-01-01, 2020-01-31]', false"
    })
    public void testIsOverOrAfter(Object other, boolean expected) throws Exception {
        if (other instanceof LocalDate) {
            assertEquals(expected, dspan.overafter(ConversionUtils.date_to_date_adt((LocalDate) other)));
        } else if (other instanceof String) {
            DateSpan otherDateSet = DateSpan.fromText(String.valueOf(other));
            assertEquals(expected, dspan.overright(otherDateSet));
        }
    }

    @Test
    public void testDistance() throws Exception {
        DateSpan datespan1 = DateSpan.fromText("[2019-09-25, 2019-09-29]");
        DateSpanSet datespanset1 = DateSpanSet.fromText("{(2019-01-01, 2019-04-28), (2019-07-05, 2019-12-31)}");
        DateSet dateset1 = DateSet.fromText("{2019-09-25, 2019-09-26}");
        int dateValue = date(2019, 9, 26);

        System.out.println(dspan.distance(datespan1));
        dspan.distance(datespan1);
        System.out.println(datespanset1.distance(dspan));
        datespanset1.distance(dspan);
        System.out.println(((DateSpanSet) dateset1.toSpanset()).distance(dspan));
        ((DateSpanSet) dateset1.toSpanset()).distance(dspan);
        System.out.println(dspan.distance(dateValue));
        dspan.distance(dateValue);
    }

    // Set Functions Tests
    @Test
    public void testIntersection() throws Exception {
        DateSpan datespan1 = DateSpan.fromText("[2019-09-25, 2019-09-29]");
        DateSpanSet datespanset1 = DateSpanSet.fromText("{(2019-01-01, 2019-04-28), (2019-07-05, 2019-12-31)}");
        DateSet dateset1 = DateSet.fromText("{2019-09-25, 2019-09-26}");
        int dateValue = date(2019, 9, 25);

        System.out.println(dspan.intersection(datespan1).toString());
        dspan.intersection(datespan1);
        System.out.println(datespanset1.intersection(dspan).toString());
        datespanset1.intersection(dspan);
        System.out.println(dateset1.toSpanset().intersection(dspan).toString());
        dateset1.toSpanset().intersection(dspan);
        System.out.println(dspan.intersection(dateValue).toString());
        dspan.intersection(dateValue);
    }

    @Test
    public void testUnion() throws Exception {
        DateSpan datespan = DateSpan.fromText("(2020-01-01, 2020-01-31)");
        DateSpanSet datespanset = DateSpanSet.fromText("{(2020-01-01, 2020-01-31), (2021-01-01, 2021-01-31)}");
        DateSet dateset = DateSet.fromText("{2020-01-01, 2020-01-31}");
        int dateValue = date(2020, 1, 1);

        dspan.union(datespan);
        datespanset.union(dspan);
        dateset.toSpanset().union(dspan);
        dspan.union(dateValue);
    }

    @Test
    public void testMinus() throws Exception {
        DateSpan datespan = DateSpan.fromText("(2020-01-01, 2020-01-31)");
        DateSpanSet datespanset = DateSpanSet.fromText("{(2020-01-01, 2020-01-31), (2021-01-01, 2021-01-31)}");
        DateSet dateset = DateSet.fromText("{2020-01-01, 2020-01-31}");
        int dateValue = date(2020, 1, 1);

        System.out.println(dspan.minus(datespan));
        dspan.minus(datespan);
        System.out.println(dspan.minus(datespanset));
        dspan.minus(datespanset);
        System.out.println(dateset.toSpanset().minus(dspan));
        dateset.toSpanset().minus(dspan);
        System.out.println(dspan.minus(dateValue));
        dspan.minus(dateValue);
    }

    // Comparison Functions Tests
    @Test
    public void testCompareFunctions() throws Exception {
        DateSpan otherSet = DateSpan.fromText("(2020-01-01, 2020-01-31)");

        assertTrue(dspan.left(otherSet));
        assertTrue(dspan.overleft(otherSet));
        assertFalse(dspan.overright(otherSet));
        assertFalse(dspan.right(otherSet));
    }
}
