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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import types.FloatSet;
import types.Set;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.StringJoiner;
import java.util.stream.Stream;
import functions.*;

import static org.junit.jupiter.api.Assertions.*;


public class FloatSetTest {
    public FloatSet floatset = FloatSet.fromText("{1, 2, 3}");
    public double value = 5.0 ;
    public FloatSet other = FloatSet.fromText("{5, 10}");
    public FloatSet other2 = FloatSet.fromText("{1, 10}");


    static Stream<Arguments> FloatSet_sources() throws SQLException {
        error_handler_fn errorHandler = new error_handler();
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(5.0, false ),
                Arguments.of(FloatSet.fromText("{5, 10}"), false )
          );
    }

    static Stream<Arguments> FloatSet_distances() throws SQLException {
        error_handler_fn errorHandler = new error_handler();
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(5.0, 2.0 ),
                Arguments.of(FloatSet.fromText("{5, 10}"), 2.0 )
        );
    }

    public static void assertIntsetEquality(FloatSet floatset, List<Integer> values){
        assertEquals(floatset.numValues(),values.size());
    }

    @Test
    public void testStringConstructor(){
        assertIntsetEquality(floatset, List.of(1,2,3));
    }

    @Test
    public void testListConstructor(){}

    @Test
    public void testToString(){
        String[] array = {"1", "2", "3"};
        StringJoiner joiner = new StringJoiner(", ", "{", "}");
        Arrays.stream(array).map(s -> "\"" + s + "\"").forEach(joiner::add);
        String result = joiner.toString();
        assertEquals(floatset.asText(15),"{1, 2, 3}");
    }

    @Test
    public void testNumElements(){
        assertEquals(3,floatset.numValues());
    }

    @Test
    public void testStartElements(){
        assertEquals(1.0,floatset.startValue());
    }

    @Test
    public void testEndElements(){
        assertEquals(3.0,floatset.endValue());
    }

    @Test
    public void testElementN() throws Exception {
        System.out.println(floatset.asText(15));
        System.out.println(floatset.values());
        assertEquals(2.0,floatset.values().get(1));
    }


    @Test
    public void testIsContainedIn() throws Exception {
        assertFalse(this.floatset.contained(other));
    }


    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("FloatSet_sources")
    public void testContains(Object arg,boolean result) throws Exception {
        boolean answer = arg instanceof Double d ? this.floatset.contains(d) : this.floatset.contains((Set) arg);
        assertEquals(answer,result);
    }

    @Test
    public void testOverlaps() throws Exception {
        assertFalse(this.floatset.overlaps(other));
    }

    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("FloatSet_sources")
    public void testIsLeft(Object arg,boolean result) throws Exception {
        assertTrue(arg instanceof Double d ? this.floatset.left(d) : this.floatset.left((Set) arg));
    }


    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("FloatSet_sources")
    public void testIsOverOrLeft(Object arg,boolean result) throws Exception {
        assertTrue(arg instanceof Double d ? this.floatset.overleft(d) : this.floatset.overleft((Set) arg));
    }

    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("FloatSet_sources")
    public void testIsRight(Object arg,boolean result) throws Exception {
        assertFalse(arg instanceof Double d ? this.floatset.right(d) : this.floatset.right((Set) arg));
    }


    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("FloatSet_sources")
    public void testIsOverOrRight(Object arg,boolean result) throws Exception {
        assertFalse(arg instanceof Double d ? this.floatset.overright(d) : this.floatset.overright((Set) arg));
    }


    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("FloatSet_distances")
    public void testDistance(Object arg, double result) throws Exception {
        double answer = arg instanceof Double d ? this.floatset.distance(d) : this.floatset.distance((Set) arg);
        assertEquals(answer,result);
    }

    @Test
    public void testIntersection() throws Exception {
        FloatSet fl = FloatSet.fromText("{1}");
        Set fs= this.floatset.intersection(this.other2);
        assertEquals(fs.out(15),fl.asText(15));
    }

    @Test
    public void testUnion() throws Exception {
        FloatSet fl = FloatSet.fromText("{1, 2, 3, 10}");
        FloatSet fu= (FloatSet) this.floatset.union(this.other2);
        assertEquals(fl.asText(15), fu.asText(15));
    }

    @Test
    public void testMinus() throws Exception {
        FloatSet fl = FloatSet.fromText("{2, 3}");
        FloatSet fs= (FloatSet) this.floatset.minus(this.other2);
        assertEquals(fs.asText(15),fl.asText(15));
    }

    @Test
    public void testComparisons() throws Exception {
        assertFalse(floatset.eq(other));
        assertTrue(floatset.ne(other));
        assertTrue(floatset.lt(other));
        assertTrue(floatset.le(other));
        assertFalse(floatset.gt(other));
        assertFalse(floatset.ge(other));
    }

}
