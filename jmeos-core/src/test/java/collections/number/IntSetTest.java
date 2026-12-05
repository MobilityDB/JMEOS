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

import java.sql.SQLException;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

import functions.*;
import types.IntSet;
import types.Set;
import utils.TestLogger;

@ExtendWith(TestLogger.class)
public class IntSetTest {
    public IntSet intset = IntSet.fromText("{1, 2, 3}");
    public int value = 5;
    public IntSet other = IntSet.fromText("{5, 10}");
    public IntSet other2 = IntSet.fromText("{1, 10}");


    static Stream<Arguments> IntSet_sources() throws SQLException {
        error_handler_fn errorHandler = new error_handler();
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(5, false ),
                Arguments.of(IntSet.fromText("{5, 10}"), false )
        );
    }

    static Stream<Arguments> IntSet_distances() throws SQLException {
        error_handler_fn errorHandler = new error_handler();
        GeneratedFunctions.meos_initialize_timezone("UTC");
        return Stream.of(
                Arguments.of(5, 2 ),
                Arguments.of(IntSet.fromText("{5, 10}"), 2 )
        );
    }


    public static void assertIntsetEquality(IntSet intset, List<Integer> values){
        assertEquals(intset.numValues(),values.size());
    }

    @Test
    public void testStringConstructor(){
        assertIntsetEquality(intset, List.of(1,2,3));
    }

    @Test
    public void testListConstructor(){}

    @Test
    public void testToString(){
        assertEquals(intset.toString(),"{1, 2, 3}");
    }

    @Test
    public void testNumElements(){
        assertEquals(3, intset.numValues());
    }

    @Test
    public void testStartElements(){
        assertEquals(1, intset.startValue());
    }

    @Test
    public void testEndElements(){
        assertEquals(3, intset.endValue());
    }

    @Test
    public void testElementN() throws Exception {
        assertEquals(2, intset.valueN(2));
    }


    @Test
    public void testIsContainedIn() throws Exception {
        assertFalse(this.intset.contained(other));
    }


    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("IntSet_sources")
    public void testContains(Object arg,boolean result) throws Exception {
        boolean answer = arg instanceof Integer i ? this.intset.contains(i) : this.intset.contains((Set) arg);
        assertEquals(answer,result);
    }

    @Test
    public void testOverlaps() throws Exception {
        assertFalse(this.intset.overlaps(other));
    }

    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("IntSet_sources")
    public void testIsLeft(Object arg,boolean result) throws Exception {
        assertTrue(arg instanceof Integer i ? this.intset.left(i) : this.intset.left((Set) arg));
    }


    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("IntSet_sources")
    public void testIsOverOrLeft(Object arg,boolean result) throws Exception {
        assertTrue(arg instanceof Integer i ? this.intset.overleft(i) : this.intset.overleft((Set) arg));
    }

    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("IntSet_sources")
    public void testIsRight(Object arg,boolean result) throws Exception {
        assertFalse(arg instanceof Integer i ? this.intset.right(i) : this.intset.right((Set) arg));
    }


    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("IntSet_sources")
    public void testIsOverOrRight(Object arg,boolean result) throws Exception {
        assertFalse(arg instanceof Integer i ? this.intset.overright(i) : this.intset.overright((Set) arg));
    }


    @ParameterizedTest(name = "arg={0}, result={1}")
    @MethodSource("IntSet_distances")
    public void testDistance(Object arg, int result) throws Exception {
        int answer = arg instanceof Integer i ? this.intset.distance(i) : this.intset.distance((Set) arg);
        assertEquals(answer,result);
    }

    @Test
    public void testIntersection() throws Exception {
        IntSet fl = IntSet.fromText("{1}");
        assertEquals(this.intset.intersection(this.other2).toString(),fl.toString());
    }

    @Test
    public void testUnion() throws Exception {
        IntSet fl = IntSet.fromText("{1, 2, 3, 10}");
        assertEquals(this.intset.union(this.other2).toString(),fl.toString());
    }

    @Test
    public void testMinus() throws Exception {
        IntSet fl = IntSet.fromText("{2, 3}");
        assertEquals(this.intset.minus(this.other2).toString(),fl.toString());
    }

    @Test
    public void testComparisons() throws Exception {
        assertFalse(intset.eq(other));
        assertTrue(intset.ne(other));
        assertTrue(intset.lt(other));
        assertTrue(intset.le(other));
        assertFalse(intset.gt(other));
        assertFalse(intset.ge(other));
    }

}
