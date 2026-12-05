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
import types.IntSpan;
import types.IntSpanSet;
import types.Span;
import types.SpanSet;
import functions.*;
import utils.TestLogger;

import java.sql.SQLException;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(TestLogger.class)
public class IntSpanTest {
    public IntSpan intspan = IntSpan.fromText("[7, 10)");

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

    @ParameterizedTest(name = "source={0}, lower={1}, upper={2}, lower_inc={3}, upper_inc={4}")
    @MethodSource("IntSpan_sources")
    public void testStringConstructor(String source, int lower, int upper, boolean lower_inc, boolean upper_inc){
        IntSpan intsp = IntSpan.fromText(source);
        assert_intspan_equality(intsp,lower,upper,lower_inc,upper_inc);
    }

    @Test
    public void testStrStrConstructor(){
        String input_lower = "7" ;
        String input_upper = "10";
        int lower = 7;
        int upper = 10;
        IntSpan intsp = (IntSpan) IntSpan.make(Integer.parseInt(input_lower),Integer.parseInt(input_upper),true,false);
        assert_intspan_equality(intsp,lower,upper,true,false);
    }

    @Test
    public void testIntIntConstructor(){
        int input_lower = 7 ;
        int input_upper = 10;
        int lower = 7;
        int upper = 10;
        IntSpan intsp = (IntSpan) IntSpan.make(input_lower,input_upper,true,false);
        assert_intspan_equality(intsp,lower,upper,true,false);
    }

    @Test
    public void testIntStrConstructor(){
        int input_lower = 7 ;
        String input_upper = "10";
        int lower = 7;
        int upper = 10;
        IntSpan intsp = (IntSpan) IntSpan.make(input_lower,Integer.parseInt(input_upper),true,false);
        assert_intspan_equality(intsp,lower,upper,true,false);
    }

    @Test
    public void testConstructorBoundInclusivityDefaults(){
        IntSpan intsp = (IntSpan) IntSpan.make(Integer.parseInt("7"),Integer.parseInt("10"),true,false);
        assert_intspan_equality(intsp,null,null,true,false);
    }

    @ParameterizedTest(name = "lower={0}, upper={1}")
    @MethodSource("Bound_sources")
    public void testConstructorBoundInclusivity(boolean lower, boolean upper){
        IntSpan intsp = (IntSpan) IntSpan.make(Integer.parseInt("7"),Integer.parseInt("10"),lower,upper);
        assert_intspan_equality(intsp,null,null,true,false);
    }


    @Test
    public void testCopyConstructor(){
        Span tt = intspan.copy();
        assertNotEquals(tt,intspan);
        assertEquals(tt.toString(),intspan.toString());
    }


    @Test
    public void testIntSpanOutput(){
        assertEquals("[7, 10)",intspan.toString());
    }

    @Test
    public void testIntSpanConversions(){
        SpanSet intset = intspan.toSpanset();
        assertTrue(intset instanceof IntSpanSet);
        assertEquals(intset.numSpans(), 1);
    }

    @Test
    public void testIntSpanAccessors(){
        IntSpan intspan2 = IntSpan.fromText("[8, 11]");
        assertEquals(intspan.lower(),7);
        assertEquals(intspan2.lower(),8);
        assertEquals(intspan.upper(),10);
        assertEquals(intspan2.upper(),12);
        assertTrue(intspan.lowerInc());
        assertTrue(intspan2.lowerInc());
        assertFalse(intspan.upperInc());
        assertFalse(intspan2.upperInc());
        assertEquals(intspan.width(),3);
        assertEquals(intspan2.width(),4);

    }


    @Test
    public void IntSpanTopologicalPositionFunctions() throws Exception {
        int value = 5 ;
        IntSpan intspan2 = IntSpan.fromText("(1, 20)");
        IntSpanSet intspanset = IntSpanSet.fromText("{(1, 20), (31, 41)}");

        assertFalse(intspan.adjacent(value));
        assertFalse(intspan.adjacent(intspan2));
        assertFalse(intspan.adjacent(intspanset));

        assertTrue(intspan.contained(intspan2));
        assertTrue(intspan.contained(intspanset));

        assertFalse(intspan.contains(value));
        assertFalse(intspan.contains(intspan2));
        assertFalse(intspan.contains(intspanset));

        assertTrue(intspan.overlaps(intspan2));
        assertTrue(intspan.overlaps(intspanset));

        assertFalse(intspan.eq(IntSpan.fromInt(value)));
        assertFalse(intspan.eq(intspan2));
        assertFalse(intspan.eq(intspanset.span()));

        assertFalse(intspan.left(value));
        assertFalse(intspan.left(intspan2));
        assertFalse(intspan.left(intspanset));

        assertFalse(intspan.overleft(value));
        assertTrue(intspan.overleft(intspan2));
        assertTrue(intspan.overleft(intspanset));

        assertTrue(intspan.right(value));
        assertFalse(intspan.right(intspan2));
        assertFalse(intspan.right(intspanset));

        assertTrue(intspan.overright(value));
        assertTrue(intspan.overright(intspan2));
        assertTrue(intspan.overright(intspanset));


    }

    @Test
    public void testIntSpanSetFunctions() throws Exception {
        int value = 1;
        IntSpan intspan2 = IntSpan.fromText("(1, 20)");
        IntSpanSet intspanset = IntSpanSet.fromText("{(1, 20), (31, 41)}");

        intspan.union(value);
        intspan.union(intspan2);
        intspan.union(intspanset);

        intspan.minus(value);
        intspan.minus(intspan2);
        intspan.minus(intspanset);

    }

    @Test
    public void testIntSpanComparisons() throws Exception {
        IntSpan intspan2 = IntSpan.fromText("(1, 20)");
        IntSpan other = IntSpan.fromText("[5, 20)");


        assertFalse(intspan2.eq(other));
        assertTrue(intspan2.ne(other));
        assertTrue(intspan2.lt(other));
        assertTrue(intspan2.le(other));
        assertFalse(intspan2.gt(other));
        assertFalse(intspan2.ge(other));
    }

    @Test
    public void testShiftScale() {
        // [7, 10) shifted by 2 and scaled to a width of 5, measured on the integers it holds, 9 to 14
        assert_intspan_equality((IntSpan) intspan.shiftScale(2, 5), 9, 15, true, false);
        assertTrue(intspan.shiftScale(2, 5).eq(((IntSpan) intspan.shift(2)).scale(5)));
        // A zero delta scales only
        assertTrue(intspan.shiftScale(0, 5).eq(intspan.scale(5)));
    }

}
