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
import java.util.ArrayList;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import types.DateSet;
import types.DateSpan;
import types.DateSpanSet;
import types.Span;
import types.SpanSet;
import types.TsTzSpanSet;
import java.util.List;

import functions.*;
import utils.ConversionUtils;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(TestLogger.class)
class DateSpanSetTest {
    private final DateSpanSet dsset;
    private final DateSpanSet dsset2;

    DateSpanSetTest() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        dsset = DateSpanSet.fromText("{[2019-09-08, 2019-09-10], [2019-09-11, 2019-09-12]}");
        dsset2 = DateSpanSet.fromText("{[2020-09-08, 2020-09-10], [2020-09-11, 2020-09-12]}");
    }

    static error_handler_fn errorHandler = new error_handler();

    /** The MEOS {@code DateADT} of a date, the representation of a date in the generated classes. */
    private static int date(int year, int month, int day) {
        return ConversionUtils.date_to_date_adt(LocalDate.of(year, month, day));
    }

    public void assert_datespanset_equality(DateSet vset, List<LocalDate> timestamps){
        assertEquals(vset.numValues(), timestamps.size());
    }

    @Test
    public void testStringConstructor(){
        System.out.println(dsset.toString());
        assertEquals("{[2019-09-08, 2019-09-13)}", dsset.toString());
    }

    @Test
    public void testStringListConstructor(){
        System.out.println(dsset.toString());
        List<String> dspanStringList= new ArrayList<String>();
        dspanStringList.add("[2019-09-08, 2019-09-10]");
        dspanStringList.add("[2019-09-11, 2019-09-12]");
        SpanSet dssetList= SpanSet.make(dspanStringList.stream().map(DateSpan::fromText).toList());
        System.out.println(dssetList.toString());
        assertEquals(dsset.toString(), dssetList.toString());
    }

    @Test
    public void testDateSpanListConstructor(){
        System.out.println(dsset.toString());
        List<DateSpan> dspanList= new ArrayList<DateSpan>();
        dspanList.add(DateSpan.fromText("[2019-09-08, 2019-09-10]"));
        dspanList.add(DateSpan.fromText("[2019-09-11, 2019-09-12]"));
        SpanSet dssetList= SpanSet.make(dspanList);
        System.out.println(dssetList.toString());
        assertEquals(dsset.toString(), dssetList.toString());
    }


    @Test
    public void testFromAsConstructor() {
        assertEquals(dsset.toString(), DateSpanSet.fromText(dsset.toString()).toString());
        String wkb= DateSpanSet.fromWKB(dsset.asWKB((byte) 0)).toString();
        System.out.println(wkb);
        String hexwkb= SpanSet.fromHexWKB(dsset.asHexWKB((byte) 0)).toString();
        System.out.println(hexwkb);
        assertEquals(dsset.toString(), wkb);
        assertEquals(dsset.toString(), hexwkb);
    }

    // Collection Conversion Tests
    @Test
    public void testToSpan() {
        DateSpan expectedSpan = DateSpan.fromText("[2019-09-08, 2019-09-13)");
        System.out.println(dsset.span().toString());
        assertEquals(expectedSpan.toString(), dsset.span().toString());
    }

    @Test
    public void testToTsTzSpanSet() {
        TsTzSpanSet expectedSpan = TsTzSpanSet.fromText("{[2019-09-08 00:00:00+00, 2019-09-13 00:00:00+00)}");
        System.out.println(dsset.toTstzspanset().toString());
        assertEquals(expectedSpan.toString(), dsset.toTstzspanset().toString());
    }

    // Accessor Tests
    @Test
    public void testDuration() {
        Duration expectedDuration = Duration.ofDays(5);  // Assuming duration counts days between the start and end date.
        assertEquals(expectedDuration, dsset.duration(true));
        assertEquals(expectedDuration, dsset.duration(false));
    }

    @Test
    public void testNumDates() {
        assertEquals(2, dsset.numDates());
    }

    @Test
    public void testStartElement() {
        System.out.println(dsset.startSpan().toString());
//        assertEquals(LocalDate.of(2019, 9, 28), dsset.startSpan());
    }

    @Test
    public void testEndElement() {
        System.out.println(dsset.endSpan().toString());
//        assertEquals(LocalDate.of(2019, 9, 28), dsset.endSpan());
    }

    @Test
    public void testStartDate() {
        System.out.println(dsset.startDate());
        assertEquals(date(2019, 9, 8), dsset.startDate());
    }

    @Test
    public void testEndDate() {
        System.out.println(dsset.endDate());
        assertEquals(date(2019, 9, 13), dsset.endDate());
    }


    // element retrieval test
    @Test
    public void testSpanN() {
        String expected = "[2019-09-08, 2019-09-13)";
        System.out.println(dsset.spanN(1).toString());
        assertEquals(expected, dsset.spanN(1).toString());
    }

    //@Test
    //public void testElements() throws Exception {
    //    dsset.elements();
    //}

    // Transformation tests
//    @Test
//    public void testScale() {
////        datespan expected_datespan = DateSpan.fromText("[2019-09-25, 2019-10-11)");
//        System.out.println(dsset.scale(5).toString());
////        assertEquals(expected_datespan.toString(), dsset.scale(15).toString());
//    }

    @Test
    public void testShift() {
        DateSpanSet expected_datespan = DateSpanSet.fromText("{[2019-09-23, 2019-09-28)}");
        System.out.println(dsset.shift(15).toString());
        assertEquals(expected_datespan.toString(), dsset.shift(15).toString());
    }

    @Test
    public void testShiftScale() {
        DateSpanSet expected_datespan = DateSpanSet.fromText("{[2019-09-23, 2019-10-09)}");
        System.out.println(dsset.shiftScale(15, 15).toString());
        assertEquals(expected_datespan.toString(), dsset.shiftScale(15, 15).toString());
    }


    // Position Functions Tests
    @ParameterizedTest(name="otherDateSetStr={0}, expected={1}")
    @CsvSource({
            "'{[2019-03-23, 2019-05-09), [2019-09-23, 2019-10-09]}', false",
            "'{[2019-03-23, 2019-05-09), [2019-09-07, 2019-10-09]}', true"
    })
    public void testIsContainedIn(String otherDateSetStr, boolean expected) throws Exception {
        DateSpanSet otherDateSpan = DateSpanSet.fromText(otherDateSetStr);
        System.out.println(otherDateSpan.toString());
        assertEquals(expected, dsset.contained(otherDateSpan));
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "2019-09-26, false",
            "'[2020-01-01, 2020-01-31]', false",
            "'{[2019-03-23, 2019-05-09), [2019-09-07, 2019-10-09]}', false"
    })
    public void testContains(Object other, boolean expected) throws Exception {
        if (other instanceof String) {
            System.out.println(other);
            if (((String) other).length() <= 10) {
                LocalDate date = LocalDate.parse((CharSequence) other);
                assertEquals(expected, dsset.contains(ConversionUtils.date_to_date_adt(date)));
            }
            else if (((String) other).length() <=25){
                DateSpan otherDateSpan = DateSpan.fromText(String.valueOf(other));
                assertEquals(expected, dsset.contains(otherDateSpan));
            }
            else {
                DateSpanSet otherDateSpan = DateSpanSet.fromText(String.valueOf(other));
                assertEquals(expected, dsset.contains(otherDateSpan));
            }
        } else if (other instanceof LocalDate) {
            assertEquals(expected, dsset.contains(ConversionUtils.date_to_date_adt((LocalDate) other)));
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "2019-09-13, true",
            "'[2020-01-01, 2020-01-31]', false",
            "'{[2019-03-23, 2019-05-09), [2019-09-07, 2019-10-09]}', false"
    })
    public void testAdjacent(Object other, boolean expected) throws Exception {
        if (other instanceof String) {
            System.out.println(other);
            if (((String) other).length() <= 10) {
                LocalDate date = LocalDate.parse((CharSequence) other);
                assertEquals(expected, dsset.adjacent(ConversionUtils.date_to_date_adt(date)));
            }
            else if (((String) other).length() <=25){
                DateSpan otherDateSpan = DateSpan.fromText(String.valueOf(other));
                assertEquals(expected, dsset.adjacent(otherDateSpan));
            }
            else {
                DateSpanSet otherDateSpan = DateSpanSet.fromText(String.valueOf(other));
                assertEquals(expected, dsset.adjacent(otherDateSpan));
            }
        } else if (other instanceof LocalDate) {
            assertEquals(expected, dsset.adjacent(ConversionUtils.date_to_date_adt((LocalDate) other)));
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "2019-09-13, false",
            "'[2020-01-01, 2020-01-31]', false",
            "'{[2019-03-23, 2019-05-09), [2019-09-07, 2019-10-09]}', true"
    })
    public void testOverlaps(Object other, boolean expected) throws Exception {
        if (other instanceof String) {
            System.out.println(other);
            if (((String) other).length() <= 10) {
                LocalDate date = LocalDate.parse((CharSequence) other);
                assertEquals(expected, dsset.contains(ConversionUtils.date_to_date_adt(date)));
            }
            else if (((String) other).length() <=25){
                DateSpan otherDateSpan = DateSpan.fromText(String.valueOf(other));
                assertEquals(expected, dsset.overlaps(otherDateSpan));
            }
            else {
                DateSpanSet otherDateSpan = DateSpanSet.fromText(String.valueOf(other));
                assertEquals(expected, dsset.overlaps(otherDateSpan));
            }
        } else if (other instanceof LocalDate) {
            assertEquals(expected, dsset.contains(ConversionUtils.date_to_date_adt((LocalDate) other)));
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "'[2020-01-01, 2020-01-31]', true",
            "'{[2019-03-23, 2019-05-09), [2019-09-07, 2019-10-09]}', false"
    })
    public void testIsBefore(Object other, boolean expected) throws Exception {
        if (other instanceof String) {
            System.out.println(other);
            if (((String) other).length() <= 10) {
                LocalDate date = LocalDate.parse((CharSequence) other);
                assertEquals(expected, dsset.before(ConversionUtils.date_to_date_adt(date)));
            }
            else if (((String) other).length() <=25){
                DateSpan otherDateSpan = DateSpan.fromText(String.valueOf(other));
                assertEquals(expected, dsset.left(otherDateSpan));
            }
            else {
                DateSpanSet otherDateSpan = DateSpanSet.fromText(String.valueOf(other));
                assertEquals(expected, dsset.left(otherDateSpan));
            }
        } else if (other instanceof LocalDate) {
            assertEquals(expected, dsset.before(ConversionUtils.date_to_date_adt((LocalDate) other)));
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "'[2020-01-01, 2020-01-31]', true",
            "'{[2019-03-23, 2019-05-09), [2019-09-07, 2019-10-09]}', true"
    })
    public void testIsOverBefore(Object other, boolean expected) throws Exception {
        if (other instanceof String) {
            System.out.println(other);
            if (((String) other).length() <= 10) {
                LocalDate date = LocalDate.parse((CharSequence) other);
                assertEquals(expected, dsset.overbefore(ConversionUtils.date_to_date_adt(date)));
            }
            else if (((String) other).length() <=25){
                DateSpan otherDateSpan = DateSpan.fromText(String.valueOf(other));
                assertEquals(expected, dsset.overleft(otherDateSpan));
            }
            else {
                DateSpanSet otherDateSpan = DateSpanSet.fromText(String.valueOf(other));
                assertEquals(expected, dsset.overleft(otherDateSpan));
            }
        } else if (other instanceof LocalDate) {
            assertEquals(expected, dsset.overbefore(ConversionUtils.date_to_date_adt((LocalDate) other)));
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "'[2020-01-01, 2020-01-31]', false",
            "'{[2019-03-23, 2019-05-09), [2019-09-07, 2019-10-09]}', false"
    })
    public void testIsAfter(Object other, boolean expected) throws Exception {
        if (other instanceof String) {
            System.out.println(other);
            if (((String) other).length() <= 10) {
                LocalDate date = LocalDate.parse((CharSequence) other);
                assertEquals(expected, dsset.after(ConversionUtils.date_to_date_adt(date)));
            }
            else if (((String) other).length() <=25){
                DateSpan otherDateSpan = DateSpan.fromText(String.valueOf(other));
                assertEquals(expected, dsset.right(otherDateSpan));
            }
            else {
                DateSpanSet otherDateSpan = DateSpanSet.fromText(String.valueOf(other));
                assertEquals(expected, dsset.right(otherDateSpan));
            }
        } else if (other instanceof LocalDate) {
            assertEquals(expected, dsset.after(ConversionUtils.date_to_date_adt((LocalDate) other)));
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @CsvSource({
            "'[2020-01-01, 2020-01-31]', false",
            "'{[2019-03-23, 2019-05-09), [2019-09-07, 2019-10-09]}', true"
    })
    public void testIsOverAfter(Object other, boolean expected) throws Exception {
        if (other instanceof String) {
            System.out.println(other);
            if (((String) other).length() <= 10) {
                LocalDate date = LocalDate.parse((CharSequence) other);
                assertEquals(expected, dsset.overafter(ConversionUtils.date_to_date_adt(date)));
            }
            else if (((String) other).length() <=25){
                DateSpan otherDateSpan = DateSpan.fromText(String.valueOf(other));
                assertEquals(expected, dsset.overright(otherDateSpan));
            }
            else {
                DateSpanSet otherDateSpan = DateSpanSet.fromText(String.valueOf(other));
                assertEquals(expected, dsset.overright(otherDateSpan));
            }
        } else if (other instanceof LocalDate) {
            assertEquals(expected, dsset.overafter(ConversionUtils.date_to_date_adt((LocalDate) other)));
        }
    }

    @Test
    public void testDistance() throws Exception {
        DateSpan datespan1 = DateSpan.fromText("[2019-09-25, 2019-09-29]");
        DateSpanSet datespanset1 = DateSpanSet.fromText("{(2019-01-01, 2019-04-28), (2019-07-05, 2019-12-31)}");
        DateSet dateset1 = DateSet.fromText("{2019-09-25, 2019-09-26}");
        int dateValue = date(2019, 9, 26);

        System.out.println(dsset.distance(datespan1));
        dsset.distance(datespan1);
        System.out.println(dsset.distance(datespanset1));
        dsset.distance(datespanset1);
        System.out.println(dsset.distance(dateset1.toSpanset()));
        dsset.distance(dateset1.toSpanset());
        System.out.println(dsset.distance(dateValue));
        dsset.distance(dateValue);
    }

    // Set Functions Tests
    @Test
    public void testIntersection() throws Exception {
        DateSpan datespan1 = DateSpan.fromText("[2019-09-09, 2019-09-13]");
        DateSpanSet datespanset1 = DateSpanSet.fromText("{(2019-01-01, 2019-04-28), (2019-07-05, 2019-12-31)}");
        DateSet dateset1 = DateSet.fromText("{2019-09-09, 2019-09-13}");
        int dateValue = date(2019, 9, 9);

        System.out.println(dsset.intersection(datespan1).toString());
        dsset.intersection(datespan1);
        System.out.println(dsset.intersection(datespanset1).toString());
        dsset.intersection(datespanset1);
        System.out.println(dsset.intersection(dateset1.toSpanset()).toString());
        dsset.intersection(dateset1.toSpanset());
        System.out.println(dsset.intersection(dateValue).toString());
        dsset.intersection(dateValue);
    }

    @Test
    public void testUnion() throws Exception {
        DateSpan datespan = DateSpan.fromText("(2020-01-01, 2020-01-31)");
        DateSpanSet datespanset = DateSpanSet.fromText("{(2020-01-01, 2020-01-31), (2021-01-01, 2021-01-31)}");
        DateSet dateset = DateSet.fromText("{2020-01-01, 2020-01-31}");
        int dateValue = date(2020, 1, 1);

        dsset.union(datespan);
        dsset.union(datespanset);
        dsset.union(dateset.toSpanset());
        dsset.union(dateValue);
    }

    @Test
    public void testMinus() throws Exception {
        DateSpan datespan = DateSpan.fromText("(2020-01-01, 2020-01-31)");
        DateSpanSet datespanset = DateSpanSet.fromText("{(2020-01-01, 2020-01-31), (2021-01-01, 2021-01-31)}");
        DateSet dateset = DateSet.fromText("{2019-09-09, 2019-09-11}");
        int dateValue = date(2019, 9, 9);

        System.out.println(dsset.minus(datespan));
        dsset.minus(datespan);
        System.out.println(dsset.minus(datespanset));
        dsset.minus(datespanset);
        System.out.println(dsset.minus(dateset.toSpanset()));
        dsset.minus(dateset.toSpanset());
        System.out.println(dsset.minus(dateValue));
        dsset.minus(dateValue);
    }

    // Comparison Functions Tests
    @Test
    public void testCompareFunctions() throws Exception {
        DateSpan otherSet = DateSpan.fromText("(2020-01-01, 2020-01-31)");

        assertTrue(dsset.left(otherSet));
        assertTrue(dsset.overleft(otherSet));
        assertFalse(dsset.overright(otherSet));
        assertFalse(dsset.right(otherSet));
    }
}