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
import org.junit.jupiter.params.provider.Arguments;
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
public class FloatSpanSetTest {
    public FloatSpanSet floatSpanSet = FloatSpanSet.fromText("{[8, 9], [11, 12]}");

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


    public void assert_floatspan_equality(FloatSpan floatsp, Float lower, Float upper, Boolean lower_inc, Boolean upper_inc){
        if (lower != null) {
            assertEquals(floatsp.lower(), lower.intValue());
        }
        if (upper != null) {
            assertEquals(floatsp.upper(), upper.intValue());
        }
        if (lower_inc != null) {
            assertEquals(floatsp.lowerInc(), lower_inc.booleanValue());
        }
        if (upper_inc != null) {
            assertEquals(floatsp.upperInc(), upper_inc.booleanValue());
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

    @Test
    public void testToSpan(){
        FloatSpan floatSpan= (FloatSpan) floatSpanSet.span();
        System.out.println(floatSpan.asText(15));
        assert_floatspan_equality(floatSpan, 8.0f, 12.0f, true, true);
    }

    @Test
    public void testToIntSpanSet(){
        IntSpanSet intSpanSet= (IntSpanSet) floatSpanSet.toIntspanset();
        System.out.println(intSpanSet.toString());
        System.out.println(((IntSpan) intSpanSet.startSpan()).upper()==10);
        assert_intspanset_equality(intSpanSet, 8, 10, 11, 13, true, false, true, false);
    }

    @Test
    public void testWidthFloatSpanSet(){
        assertEquals(4.0, floatSpanSet.width(true));
        assertEquals(2.0, floatSpanSet.width(false));
    }

    @Test
    public void testStartSpan(){
        assertEquals("[8, 9]", floatSpanSet.startSpan().out(15));
    }

    @Test
    public void testEndSpan(){
        assertEquals("[11, 12]", floatSpanSet.endSpan().out(15));
    }

    @Test
    public void testSpanN(){
        assertEquals(floatSpanSet.startSpan().out(15), floatSpanSet.spanN(1).out(15));
    }

    @Test
    public void testShift(){
        FloatSpanSet floatSpanSet1= (FloatSpanSet) floatSpanSet.shift(2);
        System.out.println(floatSpanSet1.asText(15));
        assert_floatspanset_equality(floatSpanSet1, 10.0f, 11.0f, 13.0f, 14.0f, true, true, true, true);
    }

    @Test
    public void testScale(){
        FloatSpanSet floatSpanSet1= (FloatSpanSet) floatSpanSet.scale(2);
        System.out.println(floatSpanSet1.asText(15));
        assert_floatspanset_equality(floatSpanSet1, 8.0f, 8.5f, 9.5f, 10.0f, true, true, true, true);
    }

    @Test
    public void testShiftScale(){
        FloatSpanSet floatSpanSet1= (FloatSpanSet) floatSpanSet.shiftScale(2, 2);
        System.out.println(floatSpanSet1.asText(15));
        assert_floatspanset_equality(floatSpanSet1, 10.0f, 10.5f, 11.5f, 12.0f, true, true, true, true);
    }

    @Test
    public void testIntSpanSetOutput(){
        assertEquals("{[8, 9], [11, 12]}",floatSpanSet.asText(15));
    }

    @Test
    public void IntSpanTopologicalPositionFunctions() throws Exception {
        double value = 10.0;
        FloatSpan floatSpan1 = FloatSpan.fromText("(12.0, 15.32]");
        FloatSpanSet floatSpanSet1 = FloatSpanSet.fromText("{(1, 20), (31, 41)}");

        assertFalse(floatSpanSet.adjacent(value));
        assertTrue(floatSpanSet.adjacent(floatSpan1));
        assertFalse(floatSpanSet.adjacent(floatSpanSet1));

        assertFalse(floatSpanSet.contained(floatSpan1));
        assertTrue(floatSpanSet.contained(floatSpanSet1));

        assertFalse(floatSpanSet.contains(value));
        assertFalse(floatSpanSet.contains(floatSpan1));
        assertFalse(floatSpanSet.contains(floatSpanSet1));

        assertFalse(floatSpanSet.overlaps(floatSpan1));
        assertTrue(floatSpanSet.overlaps(floatSpanSet1));

        assertFalse(floatSpanSet.eq(FloatSpanSet.fromFloat(value)));
        assertFalse(floatSpanSet.eq(floatSpan1.toSpanset()));
        assertFalse(floatSpanSet.eq(floatSpanSet1));

        assertFalse(floatSpanSet.left(value));
        assertTrue(floatSpanSet.left(floatSpan1));
        assertFalse(floatSpanSet.left(floatSpanSet1));

        assertFalse(floatSpanSet.overleft(value));
        assertTrue(floatSpanSet.overleft(floatSpan1));
        assertTrue(floatSpanSet.overleft(floatSpanSet1));

        assertFalse(floatSpanSet.right(value));
        assertFalse(floatSpanSet.right(floatSpan1));
        assertFalse(floatSpanSet.right(floatSpanSet1));

        assertFalse(floatSpanSet.overright(value));
        assertFalse(floatSpanSet.overright(floatSpan1));
        assertTrue(floatSpanSet.overright(floatSpanSet1));
    }

    @Test
    public void testIntSpanSetFunctions() throws Exception {
        Double value = 1.0;
        FloatSpan floatSpan2 = FloatSpan.fromText("(1.2, 20.2)");
        FloatSpanSet floatSpanSet2 = FloatSpanSet.fromText("{(1.2, 20.2), (31.3, 41.32)}");

        floatSpanSet.union(value);
        floatSpanSet.union(floatSpan2);
        floatSpanSet.union(floatSpanSet2);

        floatSpanSet.minus(value);
        floatSpanSet.minus(floatSpan2);
        floatSpanSet.minus(floatSpanSet2);

        floatSpanSet.intersection(value);
        floatSpanSet.intersection(floatSpan2);
        floatSpanSet.intersection(floatSpanSet2);

    }
}
