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
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import types.MeosObject;
import types.STBox;
import types.Span;
import types.SpanSet;
import types.TBox;
import types.TFloat;
import types.Temporal;
import types.TsTzSet;
import types.TsTzSpan;
import types.TsTzSpanSet;
import functions.*;
import utils.TestLogger;


import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(TestLogger.class)
class TsTzSpanSetTest {
	TsTzSpanSet pset = TsTzSpanSet.fromText("{[2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00], [2019-09-03 00:00:00+00, 2019-09-04 00:00:00+00]}");
	TsTzSpanSet pset2 = TsTzSpanSet.fromText("{[2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00), (2019-09-02 00:00:00+00, 2019-09-04 00:00:00+00]}");

    TsTzSpanSetTest() throws SQLException {
    }

	/** A UTC timestamp, the representation of a timestamptz in the generated classes. */
	private static OffsetDateTime utc(int year, int month, int day, int hour, int minute, int second) {
		return LocalDateTime.of(year, month, day, hour, minute, second).atOffset(ZoneOffset.UTC);
	}

	/** The time span of a temporal value or a box, as the predicates of a span set read it. */
	private static Span period(MeosObject other) {
		return switch (other) {
			case Temporal t -> t.toTstzspan();
			case TBox b -> b.toTstzspan();
			case STBox b -> b.toTstzspan();
			default -> fail("Operation not supported with " + other.getClass());
		};
	}

	static error_handler_fn errorHandler= new error_handler();
	
	private static Stream<Arguments> temporals_adjacent() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), false),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), false),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), false),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_iscontained() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), false),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), false),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), false),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_contains() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), false),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), false),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), false),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_overlaps() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), false),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), false),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), false),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_same() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), false),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), false),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), false),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_before() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), true),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), true),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), true),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), true),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), true),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_after() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), false),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), false),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), false),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), true)
		);
	}


	private static Stream<Arguments> temporals_overbefore() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), true),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), true),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), true),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), true),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), true),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_overafter() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), false),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), false),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), false),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), true)
		);
	}


	private static Stream<Arguments> intersection() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), true)
		);
	}

	private static Stream<Arguments> other() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), true)
		);
	}




	public void assert_tstzspanset_equality(TsTzSpanSet pset, List<TsTzSet> plist){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(pset.numSpans(), 2);
	}

	@Test
	public void testStringConstructor(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		System.out.println(pset.toString());
		assert_tstzspanset_equality(this.pset,null);
	}

	@Test
	public void testtstzspansetListConstructor(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		List<TsTzSpan> lst = new ArrayList<TsTzSpan>();
		lst.add(TsTzSpan.fromText("[2019-09-01, 2019-09-02]"));
		lst.add(TsTzSpan.fromText("[2019-09-03, 2019-09-04]"));
		SpanSet pset = SpanSet.make(lst);
		System.out.println(pset.toString());
		assertEquals(pset.startSpan().toString(), TsTzSpan.fromText("[2019-09-01, 2019-09-02]").toString());
		assertEquals(pset.endSpan().toString(), TsTzSpan.fromText("[2019-09-03, 2019-09-04]").toString());
	}

	@Test
	public void testCopyConstructor(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		SpanSet new_pset = pset.copy();
		assertEquals(this.pset.toString(),new_pset.toString());
	}

	@Test
	public void testTotstzset(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.pset.span().toString(), TsTzSpan.fromText("[2019-09-01, 2019-09-04]").toString());
	}

	@Test
	public void testNumTimestamps(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.pset.numTimestamps(),4);
		assertEquals(this.pset2.numTimestamps(),3);
	}

	@Test
	public void testStartTimestamps(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.pset.startTimestamptz(), utc(2019,9,1,0,0,0));
		assertEquals(this.pset2.startTimestamptz(),utc(2019,9,1,0,0,0));
	}

	@Test
	public void testEndTimestamps(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.pset.endTimestamptz(),utc(2019,9,4,0,0,0));
		assertEquals(this.pset2.endTimestamptz(),utc(2019,9,4,0,0,0));
	}

	@Test
	public void testNumtstzsets(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.pset.numSpans(),2);
		assertEquals(this.pset2.numSpans(),2);
	}

	@Test
	public void testStarttstzset(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.pset.startSpan().toString(),TsTzSpan.fromText("[2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00]").toString());
	}

	@Test
	public void testEndtstzset(){
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.pset.endSpan().toString(),TsTzSpan.fromText("[2019-09-03 00:00:00+00, 2019-09-04 00:00:00+00]").toString());
	}


	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_adjacent")
	public void testAdjacency(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.pset.adjacent(s);
			case SpanSet ss -> this.pset.adjacent(ss);
			default -> this.pset.adjacent(period(other));
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_iscontained")
	public void testIsContainedIn(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.pset.contained(s);
			case SpanSet ss -> this.pset.contained(ss);
			default -> this.pset.contained(period(other));
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_contains")
	public void testContains(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.pset.contains(s);
			case SpanSet ss -> this.pset.contains(ss);
			default -> this.pset.contains(period(other));
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_overlaps")
	public void testOverlaps(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.pset.overlaps(s);
			case SpanSet ss -> this.pset.overlaps(ss);
			default -> this.pset.overlaps(period(other));
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_same")
	public void testIsSame(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		Span span = this.pset.span();
		boolean answer = switch (other) {
			case Span s -> span.eq(s);
			case SpanSet ss -> span.eq(ss.span());
			default -> span.eq(period(other));
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_before")
	public void testIsBefore(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.pset.left(s);
			case SpanSet ss -> this.pset.left(ss);
			default -> this.pset.left(period(other));
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_after")
	public void testIsAfter(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.pset.right(s);
			case SpanSet ss -> this.pset.right(ss);
			default -> this.pset.right(period(other));
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_overbefore")
	public void testIsOverOrBefore(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.pset.overleft(s);
			case SpanSet ss -> this.pset.overleft(ss);
			default -> this.pset.overleft(period(other));
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_overafter")
	public void testIsOverOrAfter(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.pset.overright(s);
			case SpanSet ss -> this.pset.overright(ss);
			default -> this.pset.overright(period(other));
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("intersection")
	public void testIntersection(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		switch (other) {
			case Span s -> this.pset.intersection(s);
			case SpanSet ss -> this.pset.intersection(ss);
			default -> fail("Operation not supported with " + other.getClass());
		}
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("intersection")
	public void testMinus(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		switch (other) {
			case Span s -> this.pset.minus(s);
			case SpanSet ss -> this.pset.minus(ss);
			default -> fail("Operation not supported with " + other.getClass());
		}
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("intersection")
	public void testUnion(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		switch (other) {
			case Span s -> this.pset.union(s);
			case SpanSet ss -> this.pset.union(ss);
			default -> fail("Operation not supported with " + other.getClass());
		}
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testEqual(SpanSet t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
        assertNotEquals(this.pset, t);
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testNotEqual(SpanSet t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertTrue(this.pset.ne(t));
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testLessThan(SpanSet t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertTrue(this.pset.lt(t));
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testLessThanOrEqual(SpanSet t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertTrue(this.pset.le(t));
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testGreaterThan(SpanSet t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertFalse(this.pset.gt(t));
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testGreaterThanOrEqual(SpanSet t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertFalse(this.pset.ge(t));
	}

	/** A span set built from a pointer is the span set it points to, also to the methods of SpanSet. */
	@Test
	public void testFromPointer(){
		TsTzSpanSet copy = new TsTzSpanSet(pset.getInner());
		assertEquals(pset.toString(), copy.toString());
		assertEquals(pset.asHexWKB((byte) 0), copy.asHexWKB((byte) 0));
	}
}
