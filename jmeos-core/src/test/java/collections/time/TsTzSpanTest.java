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
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import types.MeosObject;
import types.STBox;
import types.Span;
import types.SpanSet;
import types.TBox;
import types.TFloat;
import types.Temporal;
import types.TsTzSpan;
import types.TsTzSpanSet;

import static org.junit.jupiter.api.Assertions.*;

import functions.*;
import utils.TestLogger;


@ExtendWith(TestLogger.class)
class TsTzSpanTest {
	private TsTzSpan tstzspan = TsTzSpan.fromText("(2019-09-08 00:00:00+00, 2019-09-10 00:00:00+00)");
	private TsTzSpan tstzspan2 = TsTzSpan.fromText("[2019-09-08 02:03:00+0, 2019-09-10 02:03:00+0]");
	private TsTzSpan p = TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)");

	static error_handler_fn errorHandler= new error_handler();

	TsTzSpanTest() throws SQLException {
	}

	/** A UTC timestamp, the representation of a timestamptz in the generated classes. */
	private static OffsetDateTime utc(int year, int month, int day, int hour, int minute) {
		return LocalDateTime.of(year, month, day, hour, minute).atOffset(ZoneOffset.UTC);
	}


	static Stream<Arguments> tstzspan_constructor() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of("(2019-09-08 00:00:00+0, 2019-09-10 00:00:00+0)",utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0), false,false),
				Arguments.of("[2019-09-08 00:00:00+0, 2019-09-10 00:00:00+0]", utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0), true,true)
		);
	}

	static Stream<Arguments> tstzspan_constructor2() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of("2019-09-08 00:00:00+0", "2019-09-10 00:00:00+0",utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0))
				);
	}

	static Stream<Arguments> tstzspan_constructor3() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0), utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0))
		);
	}

	static Stream<Arguments> tstzspan_constructor4() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of("2019-09-08 00:00:00+0", utc(2019, 9, 10, 0, 0),utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0))
		);
	}


	static Stream<Arguments> tstzspan_constructor5() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(true,true),
				Arguments.of(true,false),
				Arguments.of(false,true),
				Arguments.of(false,false)
		);
	}

	private static Stream<Arguments> temporals_adjacent() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), true),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), false),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), false),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), false),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_iscontained() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), true),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), true),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), true),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), true),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_contains() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true),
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
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), true),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), true),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), true),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), true),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_same() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true),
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
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), false),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), false),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), false),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_after() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), false),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), false),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), true),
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
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), false),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), true),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), true),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), true),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), false)
		);
	}


	private static Stream<Arguments> temporals_overafter() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), true),
				Arguments.of(TFloat.fromText("1.0@2020-01-01"), true),
				Arguments.of(TFloat.fromText("(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31]"), true),
				Arguments.of(TFloat.fromText("{(1.0@2020-01-01, 3.0@2020-01-10, 10.0@2020-01-20, 0.0@2020-01-31], (1.0@2021-01-01, 3.0@2021-01-10, 10.0@2021-01-20, 0.0@2021-01-31]}"), true),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), true),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), true)
		);
	}


	private static Stream<Arguments> temporals_distance() {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), Duration.ZERO),
				Arguments.of(TsTzSpanSet.fromText("{(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0), (2021-01-01 00:00:00+0, 2021-01-31 00:00:00+0)}"), Duration.ZERO),
				Arguments.of(TBox.fromText("TBOXFLOAT XT([0, 10),[2020-01-01, 2020-01-31])"), Duration.ZERO),
				Arguments.of(STBox.fromText("STBOX ZT(((1.0,2.0,3.0),(4.0,5.0,6.0)),[2001-01-01, 2001-01-02])"), Duration.ofSeconds(599443200))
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
				Arguments.of(TsTzSpan.fromText("(2020-01-01 00:00:00+0, 2020-01-31 00:00:00+0)"), true)
		);
	}







	public void assert_tstzspan_equality(TsTzSpan intsp, OffsetDateTime lower, OffsetDateTime upper, Boolean lower_inc, Boolean upper_inc){
		if (lower != null) {
			assertEquals(intsp.lower(), lower);
		}
		if (upper != null) {
			assertEquals(intsp.upper(), upper);
		}
		if (lower_inc != null) {
			assertEquals(intsp.lowerInc(), lower_inc);
		}
		if (upper_inc != null) {
			assertEquals(intsp.upperInc(), upper_inc);
		}
	}

	/** The timestamptz MEOS reads from a text. */
	private static OffsetDateTime timestamptz(String text) {
		return GeneratedFunctions.timestamptz_in(text, -1);
	}


	@ParameterizedTest(name = "source={0}, lower={1}, upper={2}, lower_inc={3}, upper_inc={4}")
	@MethodSource("tstzspan_constructor")
	public void testtstzspanConstructor(String source, OffsetDateTime lower, OffsetDateTime upper, boolean lower_inc, boolean upper_inc) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		TsTzSpan p = TsTzSpan.fromText(source);
		assert_tstzspan_equality(p,lower,upper,lower_inc,upper_inc);
	}

	@ParameterizedTest(name = "lower={0}, upper={1}, lowerv={2}, upperv={3}")
	@MethodSource("tstzspan_constructor2")
	public void testtstzspanConstructor2(String lower, String upper, OffsetDateTime lowerv, OffsetDateTime upperv) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		TsTzSpan p = (TsTzSpan) TsTzSpan.make(timestamptz(lower),timestamptz(upper),true,false);
		assert_tstzspan_equality(p,lowerv,upperv,true,false);
	}

	@ParameterizedTest(name = "lower={0}, upper={1}, lowerv={2}, upperv={3}")
	@MethodSource("tstzspan_constructor3")
	public void testtstzspanConstructor3(OffsetDateTime lower, OffsetDateTime upper, OffsetDateTime lowerv, OffsetDateTime upperv) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		TsTzSpan p = (TsTzSpan) TsTzSpan.make(lower,upper,true,false);
		assert_tstzspan_equality(p,lowerv,upperv,true,false);
	}

	@ParameterizedTest(name = "lower={0}, upper={1}, lowerv={2}, upperv={3}")
	@MethodSource("tstzspan_constructor4")
	public void testtstzspanConstructor4(String lower, OffsetDateTime upper, OffsetDateTime lowerv, OffsetDateTime upperv) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		TsTzSpan p = (TsTzSpan) TsTzSpan.make(timestamptz(lower),upper,true,false);
		assert_tstzspan_equality(p,lowerv,upperv,true,false);
	}

	@Test
	public void testtstzspanBounds() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		TsTzSpan p = (TsTzSpan) TsTzSpan.make(timestamptz("2019-09-08 00:00:00+0"), timestamptz("2019-09-10 00:00:00+0"),true,false);
		assert_tstzspan_equality(p, utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0),true,false);
	}

	@ParameterizedTest(name="lower={0}, upper={1}")
	@MethodSource("tstzspan_constructor5")
	public void testtstzspanIncluBounds(boolean lower,boolean upper) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		TsTzSpan p = (TsTzSpan) TsTzSpan.make(timestamptz("2019-09-08 00:00:00+0"), timestamptz("2019-09-10 00:00:00+0"),lower,upper);
		assert_tstzspan_equality(p, utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0),lower,upper);
	}


	@Test
	public void testHexwkbConstructor() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		String hexwkb_string= tstzspan.asHexWKB((byte) 0);
		TsTzSpan p = (TsTzSpan) Span.fromHexWKB(hexwkb_string);
		assert_tstzspan_equality(p, utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0),false,false);
	}

	@Test
	public void testFromAsConstructor() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertNotEquals(this.tstzspan,TsTzSpan.fromText("(2019-09-08 00:00:00+00, 2019-09-10 00:00:00+00)"));
	}

	@Test
	public void testCopyConstructor() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		Span other = this.tstzspan.copy();
		assertNotEquals(this.tstzspan, other);
		assertEquals(other.toString(), this.tstzspan.toString());
	}

	@Test
	public void testtstzspanOut() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.tstzspan.toString(), "(2019-09-08 00:00:00+00, 2019-09-10 00:00:00+00)");
	}

	@Test
	public void testTotstzspanSet() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		SpanSet pset = tstzspan.toSpanset();
		System.out.println(pset.toString());
		String spanset_string= pset.toString();
		assertTrue(pset != null);
		assertEquals(pset.numSpans(),1);
		assertEquals(pset.startSpan().toString(),this.tstzspan.toString());
		assert_tstzspan_equality(tstzspan, utc(2019, 9, 8, 0, 0), utc(2019, 9, 10, 0, 0),false,false);
	}

	@Test
	public void testUpperAccessors() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.tstzspan.lower(), utc(2019, 9, 8, 0, 0));
		assertEquals(this.tstzspan2.lower(), utc(2019, 9, 8, 2, 3));
	}

	@Test
	public void testLowerAccessors() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertEquals(this.tstzspan.upper(), utc(2019, 9, 10, 0, 0));
		assertEquals(this.tstzspan2.upper(), utc(2019, 9, 10, 2, 3));
	}

	@Test
	public void testLowerIncAccessors() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertFalse(this.tstzspan.lowerInc());
		assertTrue(this.tstzspan2.lowerInc());
	}

	@Test
	public void testUpperIncAccessors() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertFalse(this.tstzspan.upperInc());
		assertTrue(this.tstzspan2.upperInc());
	}

	@Test
	public void testDurationInSeconds() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		TsTzSpan tst= TsTzSpan.fromText("(2019-09-08 00:00:00+00, 2022-10-25 00:05:00+00)");
		assertEquals(this.tstzspan.duration().toSeconds(), 172800);
		assertEquals(this.tstzspan2.duration().toSeconds(), 172800);
	}


	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_adjacent")
	public void testAdjacency(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		STBox st= p.toStbox();
		System.out.println(st.toString());
		boolean answer = switch (other) {
			case Span s -> this.p.adjacent(s);
			case SpanSet ss -> this.p.adjacent(ss);
			case Temporal t -> this.p.adjacent(t);
			case TBox b -> this.p.adjacent(b);
			case STBox b -> this.p.adjacent(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_iscontained")
	public void testIsContainedIn(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.p.contained(s);
			case SpanSet ss -> this.p.contained(ss);
			case Temporal t -> this.p.contained(t);
			case TBox b -> this.p.contained(b);
			case STBox b -> this.p.contained(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_contains")
	public void testContains(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.p.contains(s);
			case SpanSet ss -> this.p.contains(ss);
			case Temporal t -> this.p.contains(t);
			case TBox b -> this.p.contains(b);
			case STBox b -> this.p.contains(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_overlaps")
	public void testOverlaps(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.p.overlaps(s);
			case SpanSet ss -> this.p.overlaps(ss);
			case Temporal t -> this.p.overlaps(t);
			case TBox b -> this.p.overlaps(b);
			case STBox b -> this.p.overlaps(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_same")
	public void testIsSame(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.p.eq(s);
			case SpanSet ss -> this.p.eq(ss.span());
			case Temporal t -> this.p.same(t);
			case TBox b -> this.p.same(b);
			case STBox b -> this.p.eq(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_before")
	public void testIsBefore(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.p.left(s);
			case SpanSet ss -> this.p.left(ss);
			case Temporal t -> this.p.before(t);
			case TBox b -> this.p.before(b);
			case STBox b -> this.p.left(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_after")
	public void testIsAfter(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.p.right(s);
			case SpanSet ss -> this.p.right(ss);
			case Temporal t -> this.p.after(t);
			case TBox b -> this.p.after(b);
			case STBox b -> this.p.right(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_overbefore")
	public void testIsOverOrBefore(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		boolean answer = switch (other) {
			case Span s -> this.p.overleft(s);
			case SpanSet ss -> this.p.overleft(ss);
			case Temporal t -> this.p.overbefore(t);
			case TBox b -> this.p.overbefore(b);
			case STBox b -> this.p.overleft(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_overafter")
	public void testIsOverOrAfter(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		STBox st= p.toStbox();
		System.out.println(st.toString());
		boolean answer = switch (other) {
			case Span s -> this.p.overright(s);
			case SpanSet ss -> this.p.overright(ss);
			case Temporal t -> this.p.overafter(t);
			case TBox b -> this.p.overafter(b);
			case STBox b -> this.p.overright(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("temporals_distance")
	public void testDistance(MeosObject other, Duration expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		STBox st= STBox.fromText("STBOX ZT(((1.0, 2.0, 3.0),(4.0, 5.0, 6.0)),[2001-01-01, 2001-01-02])");
		Duration dist= p.distance(st.toTstzspan());
		System.out.println(dist);
		Duration answer = switch (other) {
			case Span s -> this.p.distance(s);
			case TsTzSpanSet ss -> ss.distance(this.p);
			case TBox b -> this.p.distance(b.toTstzspan());
			case STBox b -> this.p.distance(b.toTstzspan());
			default -> fail("Operation not supported with " + other.getClass());
		};
		assertEquals(answer, expected);
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("intersection")
	public void testIntersection(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		switch (other) {
			case Span s -> this.p.intersection(s);
			case SpanSet ss -> this.p.intersection(ss);
			default -> fail("Operation not supported with " + other.getClass());
		}
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("intersection")
	public void testMinus(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		switch (other) {
			case Span s -> this.p.minus(s);
			case SpanSet ss -> this.p.minus(ss);
			default -> fail("Operation not supported with " + other.getClass());
		}
	}

	@ParameterizedTest(name="other={0}, expected={1}")
	@MethodSource("intersection")
	public void testUnion(MeosObject other, boolean expected) throws Exception {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		switch (other) {
			case Span s -> this.p.union(s);
			case SpanSet ss -> this.p.union(ss);
			default -> fail("Operation not supported with " + other.getClass());
		}
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testEqual(Span t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertFalse(this.tstzspan.equals(t));
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testNotEqual(Span t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertTrue(this.tstzspan.ne(t));
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testLessThan(Span t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertTrue(this.tstzspan.lt(t));
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testLessThanOrEqual(Span t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertTrue(this.tstzspan.le(t));
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testGreaterThan(Span t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertFalse(this.tstzspan.gt(t));
	}

	@ParameterizedTest(name="t={0}")
	@MethodSource("other")
	public void testGreaterThanOrEqual(Span t) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		assertFalse(this.tstzspan.ge(t));
	}

	/** A span built from a pointer is the span it points to, also to the methods of Span. */
	@Test
	public void testFromPointer(){
		TsTzSpan span = TsTzSpan.fromText("[2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00]");
		TsTzSpan copy = new TsTzSpan(span.getInner());
		assertEquals(span.toString(), copy.toString());
		assertEquals(span.asHexWKB((byte) 0), copy.asHexWKB((byte) 0));
	}
}
