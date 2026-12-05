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
import types.SpanSet;
import functions.*;
import utils.TestLogger;

import java.sql.SQLException;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(TestLogger.class)
public class FloatSpanTest {
    public FloatSpan floatSpan = FloatSpan.fromText("(2.5, 5.21]");

    static Stream<Arguments> IntSpan_sources() throws SQLException {
        error_handler_fn errorHandler = new error_handler();
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of("(2.5, 5.21)", 2.5f, 5.21f, false, false),
                Arguments.of("[2.5, 5.21]", 2.5f, 5.21f, true, true)
        );
    }

    static Stream<Arguments> IntSpan_mulsources() throws SQLException {
        error_handler_fn errorHandler = new error_handler();
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of("2.5", "5.21", 2.5f, 5.21f),
                Arguments.of(2.5f, 5.21f, 2.5f, 5.21f),
                Arguments.of(2.5f, "5.21", 2.5f, 5.21f)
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


    public void assert_floatSpan_equality(FloatSpan floatsp, Float lower, Float upper, Boolean lower_inc, Boolean upper_inc){
        if (lower != null) {
            assertEquals((float)floatsp.lower(), lower.floatValue());
        }
        if (upper != null) {
            assertEquals((float)floatsp.upper(), upper.floatValue());
        }
        if (lower_inc != null) {
            assertEquals(floatsp.lowerInc(), lower_inc.booleanValue());
        }
        if (upper_inc != null) {
            assertEquals(floatsp.upperInc(), upper_inc.booleanValue());
        }
    }

    @ParameterizedTest(name = "source={0}, lower={1}, upper={2}, lower_inc={3}, upper_inc={4}")
    @MethodSource("IntSpan_sources")
    public void testStringConstructor(String source, Float lower, Float upper, boolean lower_inc, boolean upper_inc){
        FloatSpan floatsp = FloatSpan.fromText(source);
        assert_floatSpan_equality(floatsp,lower,upper,lower_inc,upper_inc);
    }

    @Test
    public void testStrStrConstructor(){
        String input_lower = "2.5" ;
        String input_upper = "5.21";
        Float lower = 2.5f;
        Float upper = 5.21f;
        FloatSpan floatSpan1 = (FloatSpan) FloatSpan.make(Double.parseDouble(input_lower),Double.parseDouble(input_upper),true,false);
        assert_floatSpan_equality(floatSpan1,lower,upper,true,false);
    }

    @Test
    public void testIntIntConstructor(){
        float input_lower = 2.5f;
        float input_upper = 5.21f;
        Float lower = 2.5f;
        Float upper = 5.21f;
        FloatSpan floatSpan1 = (FloatSpan) FloatSpan.make(input_lower,input_upper,true,false);
        assert_floatSpan_equality(floatSpan1,lower,upper,true,false);
    }

    @Test
    public void testIntStrConstructor(){
        float input_lower = 2.5f;
        String input_upper = "5.21";
        float lower = 2.5f;
        float upper = 5.21f;
        FloatSpan floatSpan1 = (FloatSpan) FloatSpan.make(input_lower,Double.parseDouble(input_upper),false,true);
        assert_floatSpan_equality(floatSpan1,lower,upper,false,true);
    }

    @Test
    public void testConstructorBoundInclusivityDefaults(){
        FloatSpan floatSpan1 = (FloatSpan) FloatSpan.make(Double.parseDouble("2.5"),Double.parseDouble("5.21"),true,false);
        assert_floatSpan_equality(floatSpan1,null,null,true,false);
    }

    @ParameterizedTest(name = "lower={0}, upper={1}")
    @MethodSource("Bound_sources")
    public void testConstructorBoundInclusivity(boolean lower, boolean upper){
        FloatSpan floatSpan1 = (FloatSpan) FloatSpan.make(Double.parseDouble("2.5"),Double.parseDouble("5.21"),lower,upper);
        assert_floatSpan_equality(floatSpan1,null,null,lower,upper);
    }


    @Test
    public void testIntSpanOutput(){
        assertEquals("(2.5, 5.21]",floatSpan.asText(15));
    }

    @Test
    public void testIntSpanConversions(){
        SpanSet floatSpanSet = floatSpan.toSpanset();
        assertInstanceOf(FloatSpanSet.class, floatSpanSet);
        assertEquals(floatSpanSet.numSpans(), 1);
    }

    @Test
    public void testIntSpanAccessors(){
        FloatSpan floatSpan2  = FloatSpan.fromText("[3.5, 11.23]");
        assertEquals(floatSpan.lower(),2.5);
        assertEquals(floatSpan2.lower(),3.5);
        assertEquals(floatSpan.upper(),5.21);
        assertEquals(floatSpan2.upper(),11.23);
        assertFalse(floatSpan.lowerInc());
        assertTrue(floatSpan2.lowerInc());
        assertTrue(floatSpan.upperInc());
        assertTrue(floatSpan2.upperInc());
        assertEquals((float)floatSpan.width(),2.71f);
        assertEquals((float)floatSpan2.width(),7.73f);
    }


    @Test
    public void IntSpanTopologicalPositionFunctions() throws Exception {
        double value = 2.5;
        FloatSpan floatSpan2 = FloatSpan.fromText("(5.21, 21.5]");
        FloatSpan floatSpan3 = FloatSpan.fromText("[2.5, 21.5]");
        FloatSpanSet floatSpanSet = FloatSpanSet.fromText("{(1.1, 5.5], (11.23, 41.56]}");

        assertTrue(floatSpan.adjacent(value));
        assertTrue(floatSpan.adjacent(floatSpan2));
        assertFalse(floatSpan.adjacent(floatSpanSet));

        assertTrue(floatSpan.contained(floatSpan3));
        assertTrue(floatSpan.contained(floatSpanSet));

        assertFalse(floatSpan.contains(value));
        assertFalse(floatSpan.contains(floatSpan2));
        assertFalse(floatSpan.contains(floatSpanSet));

        assertTrue(floatSpan.overlaps(floatSpan3));
        assertTrue(floatSpan.overlaps(floatSpanSet));

        assertFalse(floatSpan.eq(FloatSpan.fromFloat(value)));
        assertFalse(floatSpan.eq(floatSpan2));
        assertFalse(floatSpan.eq(floatSpanSet.span()));

        assertFalse(floatSpan.left(value));
        assertTrue(floatSpan.left(floatSpan2));
        assertFalse(floatSpan.left(floatSpanSet));

        assertFalse(floatSpan.overleft(value));
        assertTrue(floatSpan.overleft(floatSpan2));
        assertTrue(floatSpan.overleft(floatSpanSet));

        assertTrue(floatSpan.right(value));
        assertFalse(floatSpan.right(floatSpan2));
        assertFalse(floatSpan.right(floatSpanSet));

        assertTrue(floatSpan.overright(value));
        assertFalse(floatSpan.overright(floatSpan2));
        assertTrue(floatSpan.overright(floatSpanSet));
    }

    @Test
    public void testIntSpanSetFunctions() throws Exception {
        Double value = 1.3;
        FloatSpan floatSpan2 = FloatSpan.fromText("(1.1, 20.23)");
        FloatSpanSet floatSpanSet = FloatSpanSet.fromText("{(1.1, 20.23), (31.23, 41.56)}");

        floatSpan.union(value);
        floatSpan.union(floatSpan2);
        floatSpan.union(floatSpanSet);

        floatSpan.minus(value);
        floatSpan.minus(floatSpan2);
        floatSpan.minus(floatSpanSet);

    }

    @Test
    public void testIntSpanComparisons() throws Exception {
        FloatSpan floatSpan2 = FloatSpan.fromText("(1.1, 20.23)");
        FloatSpan other = FloatSpan.fromText("[5.2, 21.35)");


        assertFalse(floatSpan2.eq(other));
        assertTrue(floatSpan2.ne(other));
        assertTrue(floatSpan2.lt(other));
        assertTrue(floatSpan2.le(other));
        assertFalse(floatSpan2.gt(other));
        assertFalse(floatSpan2.ge(other));
    }

}
