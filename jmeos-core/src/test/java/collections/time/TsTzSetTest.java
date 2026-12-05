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
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import functions.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import types.MeosObject;
import types.Set;
import types.Span;
import types.SpanSet;
import types.TsTzSet;
import types.TsTzSpan;
import types.TsTzSpanSet;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(TestLogger.class)
class TsTzSetTest {
    private TsTzSet tset = TsTzSet.fromText("{2019-09-01 00:00:00+0, 2019-09-02 00:00:00+0, 2019-09-03 00:00:00+0}");

    TsTzSetTest() throws SQLException {
    }

    static error_handler_fn errorHandler = new error_handler();

    private static Stream<Arguments> times() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true),
                Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), true),
                Arguments.of(TsTzSet.fromText("{2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0}"), false)
        );
    }

    /** A UTC timestamp, the representation of a timestamptz in the generated classes. */
    private static OffsetDateTime utc(int year, int month, int day, int hour, int minute, int second) {
        return LocalDateTime.of(year, month, day, hour, minute, second).atOffset(ZoneOffset.UTC);
    }

    public void assert_tstzset_equality(TsTzSet vset, List<OffsetDateTime> timestamps){
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(vset.numValues(), timestamps.size());
    }

    @Test
    public void testStringConstructor(){
        GeneratedFunctions.meos_initialize_timezone("UTC");
        List<OffsetDateTime> list = new ArrayList<>();
        list.add(utc(2019, 9, 1, 0, 0,0));
        list.add(utc(2019, 9, 2, 0, 0,0));
        list.add(utc(2019, 9, 3, 0, 0,0));
        assert_tstzset_equality(this.tset,list);
    }

    @Test
    public void testHexwkbConstructor() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        String hexwkb_string= tset.asHexWKB((byte) 0);
		System.out.println(hexwkb_string);
        TsTzSet p = (TsTzSet) Set.fromHexWKB(hexwkb_string);
		System.out.println(p.toString());
        List<OffsetDateTime> list = new ArrayList<>();
        list.add(utc(2019, 9, 1, 0, 0,0));
        list.add(utc(2019, 9, 2, 0, 0,0));
        list.add(utc(2019, 9, 3, 0, 0,0));
        System.out.println(list);
        assert_tstzset_equality(p,list);
    }

    @Test
    public void testFromAsConstructor() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSet newtset = TsTzSet.fromText("{2019-09-01 00:00:00+0, 2019-09-02 00:00:00+0, 2019-09-03 00:00:00+0}");
        assertEquals(tset.toString(), newtset.toString());
    }

    @Test
    public void testCopyConstructor() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSet tsett = tset;
        assertEquals(tset.toString(),tsett.toString());
    }

    @Test
    public void testStrOutput() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(tset.toString(),"{\"2019-09-01 00:00:00+00\", \"2019-09-02 00:00:00+00\", \"2019-09-03 00:00:00+00\"}");
    }

    @Test
    public void testTimestampConversion() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSpanSet pset = TsTzSpanSet.fromText("{[2019-09-01 00:00:00+00, 2019-09-01 00:00:00+00], [2019-09-02 00:00:00+00, 2019-09-02 00:00:00+00], [2019-09-03 00:00:00+00, 2019-09-03 00:00:00+00]}");
        SpanSet converted = tset.toSpanset();
        System.out.println(converted.toString());
        assertEquals(converted.toString(),pset.toString());
    }

    @Test
    public void testtstzsetConversion() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSpan p = TsTzSpan.fromText("[2019-09-01 00:00:00+00, 2019-09-03 00:00:00+00]");
        Span converted = tset.toSpan();
        System.out.println(converted.toString());
        assertEquals(converted.toString(),p.toString());
    }

    @Test
    public void testNumTimestamps() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(tset.numValues(),3);
    }

    @Test
    public void testStartTimestamps() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(tset.startValue(),utc(2019, 9, 1, 0, 0,0));
    }

    @Test
    public void testEndTimestamps() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(tset.endValue(),utc(2019, 9, 3, 0, 0,0));
    }

    @Test
    public void testHash() throws SQLException {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        assertEquals(tset.hash(),527267058);
    }

    @Test
    public void testIsContainedInFunction() throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSet tmp_set = TsTzSet.fromText("{2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0}");
        assertFalse(tset.contained(tmp_set));
    }

    @Test
    public void testOverlapsFunction() throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSet tmp_set = TsTzSet.fromText("{2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0}");
        assertFalse(tset.overlaps(tmp_set));
    }

    @Test
    public void testIsBeforeFunction() throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSet tmp_set = TsTzSet.fromText("{2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0}");
        assertTrue(tset.left(tmp_set));
    }

    @Test
    public void testIsOverOrBeforeFunction() throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSet tmp_set = TsTzSet.fromText("{2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0}");
        assertTrue(tset.overleft(tmp_set));
    }

    @Test
    public void testIsAfterFunction() throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSet tmp_set = TsTzSet.fromText("{2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0}");
        assertFalse(tset.right(tmp_set));
    }

    @Test
    public void testIsOverOrAfterFunction() throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSet tmp_set = TsTzSet.fromText("{2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0}");
        assertFalse(tset.overright(tmp_set));
    }

    @Test
    public void testDistanceFunction() throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        TsTzSet tmp_set = TsTzSet.fromText("{2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0}");
        // From 2019-09-03, the last instant of tset, to 2020-01-01
        assertEquals(Duration.ofDays(120), tset.distance(tmp_set));
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @MethodSource("times")
    public void testIntersection(MeosObject other, boolean expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        switch (other) {
            case Span p -> this.tset.toSpanset().intersection(p);
            case SpanSet ps -> this.tset.toSpanset().intersection(ps);
            case Set ts -> this.tset.intersection(ts);
            default -> fail("Operation not supported with " + other.getClass());
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @MethodSource("times")
    public void testUnion(MeosObject other, boolean expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        switch (other) {
            case Span p -> this.tset.toSpanset().union(p);
            case SpanSet ps -> this.tset.toSpanset().union(ps);
            case Set ts -> this.tset.union(ts);
            default -> fail("Operation not supported with " + other.getClass());
        }
    }

    @ParameterizedTest(name="other={0}, expected={1}")
    @MethodSource("times")
    public void testMinus(MeosObject other, boolean expected) throws Exception {
        GeneratedFunctions.meos_initialize_timezone("UTC");
        switch (other) {
            case Span p -> this.tset.toSpanset().minus(p);
            case SpanSet ps -> this.tset.toSpanset().minus(ps);
            case Set ts -> this.tset.minus(ts);
            default -> fail("Operation not supported with " + other.getClass());
        }
    }

    @Test
    public void testComparisons() throws Exception {
        TsTzSet first = TsTzSet.fromText("{2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0}");
        TsTzSet second = TsTzSet.fromText("{2020-01-02 00:00:00+0, 2020-03-31 00:00:00+0}");
        assertFalse(first.eq(second));
        assertTrue(first.ne(second));
        assertTrue(first.lt(second));
        assertTrue(first.le(second));
        assertFalse(first.gt(second));
        assertFalse(first.ge(second));
    }
}
