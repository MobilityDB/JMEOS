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

package collections.number;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import types.FloatSpan;
import types.FloatSpanSet;
import types.IntSpan;
import types.IntSpanSet;
import functions.*;
import utils.TestLogger;

import java.sql.SQLException;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(TestLogger.class)
public class IntSpanSetTest {
    public IntSpanSet intSpanSet = IntSpanSet.fromText("{[8, 9], [11, 12]}");

    static Stream<Arguments> IntSpan_sources() throws SQLException {
        error_handler_fn errorHandler = new error_handler();
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of("(7, 10)", 8, 10, true, false),
                Arguments.of("[7, 10]", 7, 11, true, false)
        );
    }

    static Stream<Arguments> IntSpan_mulsources() throws SQLException {
        error_handler_fn errorHandler = new error_handler();
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of("7", "10", 7, 10),
                Arguments.of(7, 10, 7, 10),
                Arguments.of(7, "10", 7, 10)
        );
    }

    static Stream<Arguments> Bound_sources() throws SQLException {
        error_handler_fn errorHandler = new error_handler();
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(true,true),
                Arguments.of(true,false),
                Arguments.of(false,true),
                Arguments.of(false,false)
        );
    }


    public void assert_intspan_equality(IntSpan intsp, Integer lower, Integer upper, Boolean lower_inc, Boolean upper_inc){
        if (lower != null) {
            assertEquals(intsp.lower(), lower.intValue());
        }
        if (upper != null) {
            assertEquals(intsp.upper(), upper.intValue());
        }
        if (lower_inc != null) {
            assertEquals(intsp.lowerInc(), lower_inc.booleanValue());
        }
        if (upper_inc != null) {
            assertEquals(intsp.upperInc(), upper_inc.booleanValue());
        }
    }

    public void assert_floatspanset_equality(FloatSpanSet fss, Float start_lower, Float start_upper, Float end_lower, Float end_upper, Boolean start_lower_inc, Boolean start_upper_inc, Boolean end_lower_inc, Boolean end_upper_inc){
        FloatSpan start = (FloatSpan) fss.startSpan();
        FloatSpan end = (FloatSpan) fss.endSpan();
        if (start_lower != null) {
            assertEquals(start.lower(), start_lower.floatValue());
        }
        if (start_upper != null) {
            assertEquals(start.upper(), start_upper.floatValue());
        }
        if (end_lower != null) {
            assertEquals(end.lower(), end_lower.floatValue());
        }
        if (end_upper != null) {
            assertEquals(end.upper(), end_upper.floatValue());
        }
        if (start_lower_inc != null) {
            assertEquals(start.lowerInc(), start_lower_inc.booleanValue());
        }
        if (start_upper_inc != null) {
            assertEquals(start.upperInc(), start_upper_inc.booleanValue());
        }
        if (end_lower_inc != null) {
            assertEquals(end.lowerInc(), end_lower_inc.booleanValue());
        }
        if (end_upper_inc != null) {
            assertEquals(end.upperInc(), end_upper_inc.booleanValue());
        }
    }

    public void assert_intspanset_equality(IntSpanSet fss, Integer start_lower, Integer start_upper, Integer end_lower, Integer end_upper, Boolean start_lower_inc, Boolean start_upper_inc, Boolean end_lower_inc, Boolean end_upper_inc){
        IntSpan start = (IntSpan) fss.startSpan();
        IntSpan end = (IntSpan) fss.endSpan();
        if (start_lower != null) {
            assertEquals(start.lower(), start_lower.intValue());
        }
        if (start_upper != null) {
            assertEquals(start.upper(), start_upper.intValue());
        }
        if (end_lower != null) {
            assertEquals(end.lower(), end_lower.intValue());
        }
        if (end_upper != null) {
            assertEquals(end.upper(), end_upper.intValue());
        }
        if (start_lower_inc != null) {
            assertEquals(start.lowerInc(), start_lower_inc.booleanValue());
        }
        if (start_upper_inc != null) {
            assertEquals(start.upperInc(), start_upper_inc.booleanValue());
        }
        if (end_lower_inc != null) {
            assertEquals(end.lowerInc(), end_lower_inc.booleanValue());
        }
        if (end_upper_inc != null) {
            assertEquals(end.upperInc(), end_upper_inc.booleanValue());
        }
    }

    @ParameterizedTest(name = "source={0}, lower={1}, upper={2}, lower_inc={3}, upper_inc={4}")
    @MethodSource("IntSpan_sources")
    public void testStringConstructor(String source, int lower, int upper, boolean lower_inc, boolean upper_inc){
        IntSpan intsp = IntSpan.fromText(source);
        assert_intspan_equality(intsp,lower,upper,lower_inc,upper_inc);
    }

    @Test
    public void testToSpan(){
        IntSpan intSpan= (IntSpan) intSpanSet.span();
        System.out.println(intSpan.toString());
        assert_intspan_equality(intSpan, 8, 13, true, false);
    }

    @Test
    public void testToFloatSpanSet(){
        FloatSpanSet floatSpanSet= (FloatSpanSet) intSpanSet.toFloatspanset();
        System.out.println(floatSpanSet.asText(15));
        System.out.println(((FloatSpan) floatSpanSet.startSpan()).upper()==9.0f);
        assert_floatspanset_equality(floatSpanSet, 8.0f, 9.0f, 11.0f, 12.0f, true, true, true, true);
    }

    @Test
    public void testWidthFloatSpanSet(){
        assertEquals(5, intSpanSet.width(true));
        assertEquals(4, intSpanSet.width(false));
    }

    @Test
    public void testStartSpan(){
        assertEquals("[8, 10)", intSpanSet.startSpan().toString());
    }

    @Test
    public void testEndSpan(){
        assertEquals("[11, 13)", intSpanSet.endSpan().toString());
    }

    @Test
    public void testSpanN(){
        assertEquals(intSpanSet.startSpan().toString(), intSpanSet.spanN(1).toString());
    }

    @Test
    public void testShift(){
        IntSpanSet intSpanSet1= (IntSpanSet) intSpanSet.shift(2);
        assert_intspanset_equality(intSpanSet1, 10, 12, 13, 15, true, false, true, false);
    }

    @Test
    public void testScale(){
        // Let's try to transform our 4-distance interval into a new 8-distance interval
        // Starting intspanset : {[8, 9], [11, 12]}
        IntSpanSet intSpanSet1 = (IntSpanSet) intSpanSet.scale(8);
        // What we should expect : {[8, 10], [14, 16]}
        assert_intspanset_equality(intSpanSet1, 8, 11, 14, 17, true, false, true, false);
    }

    @Test
    public void testShiftScale(){
        IntSpanSet intSpanSet1= (IntSpanSet) intSpanSet.shiftScale(2, 8);
        System.out.println(intSpanSet1.toString());
        assert_intspanset_equality(intSpanSet1, 10, 13, 16, 19, true, false, true, false);
    }

    @Test
    public void testIntSpanSetOutput(){
        assertEquals("{[8, 10), [11, 13)}",intSpanSet.toString());
    }

    @Test
    public void IntSpanTopologicalPositionFunctions() throws Exception {
        int value = 10 ;
        IntSpan intspan2 = IntSpan.fromText("[13, 15]");
        IntSpanSet intspanset = IntSpanSet.fromText("{(1, 20), (31, 41)}");

        assertFalse(intSpanSet.adjacent(value));
        assertTrue(intSpanSet.adjacent(intspan2));
        assertFalse(intSpanSet.adjacent(intspanset));

        assertFalse(intSpanSet.contained(intspan2));
        assertTrue(intSpanSet.contained(intspanset));

        assertFalse(intSpanSet.contains(value));
        assertFalse(intSpanSet.contains(intspan2));
        assertFalse(intSpanSet.contains(intspanset));

        assertFalse(intSpanSet.overlaps(intspan2));
        assertTrue(intSpanSet.overlaps(intspanset));

        assertFalse(intSpanSet.eq(IntSpanSet.fromInt(value)));
        assertFalse(intSpanSet.eq(intspan2.toSpanset()));
        assertFalse(intSpanSet.eq(intspanset));

        assertFalse(intSpanSet.left(value));
        assertTrue(intSpanSet.left(intspan2));
        assertFalse(intSpanSet.left(intspanset));

        assertFalse(intSpanSet.overleft(value));
        assertTrue(intSpanSet.overleft(intspan2));
        assertTrue(intSpanSet.overleft(intspanset));

        assertFalse(intSpanSet.right(value));
        assertFalse(intSpanSet.right(intspan2));
        assertFalse(intSpanSet.right(intspanset));

        assertFalse(intSpanSet.overright(value));
        assertFalse(intSpanSet.overright(intspan2));
        assertTrue(intSpanSet.overright(intspanset));
    }

    @Test
    public void testIntSpanSetFunctions() throws Exception {
        int value = 1;
        IntSpan intspan2 = IntSpan.fromText("(1, 20)");
        IntSpanSet intspanset = IntSpanSet.fromText("{(1, 20), (31, 41)}");

        intSpanSet.union(value);
        intSpanSet.union(intspan2);
        intSpanSet.union(intspanset);

        intSpanSet.minus(value);
        intSpanSet.minus(intspan2);
        intSpanSet.minus(intspanset);

        intSpanSet.intersection(value);
        intSpanSet.intersection(intspan2);
        intSpanSet.intersection(intspanset);

    }
}
