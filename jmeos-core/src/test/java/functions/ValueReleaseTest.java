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

package functions;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Map;

import jnr.ffi.Pointer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Isolated;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The wrappers release each value the caller owns when the Pointer holding it is collected, and
 * hand over an argument a call frees or replaces, so no value is released twice.
 */
@DisplayName("Release of the values the caller owns")
@Isolated
@ExtendWith(TestLogger.class)
class ValueReleaseTest {

    @BeforeAll
    static void initMeos() {
        GeneratedFunctions.meos_initialize_timezone("UTC");
    }

    /** The values Java owns, by address, as the wrappers keep them. */
    private static Map<?, ?> owned() throws ReflectiveOperationException {
        Field f = GeneratedFunctions.class.getDeclaredField("_OWNED");
        f.setAccessible(true);
        return (Map<?, ?>) f.get(null);
    }

    /** Runs the collector until the referent of a weak reference is gone, or gives up. */
    private static void collect(WeakReference<?> ref) {
        for (int i = 0; i < 50 && ref.get() != null; i++) {
            byte[][] garbage = new byte[1000][];
            for (int k = 0; k < garbage.length; k++) {
                garbage[k] = new byte[1024];
            }
            System.gc();
        }
    }

    @Test
    @DisplayName("a value the caller owns is released once its Pointer is collected")
    void ownedValueReleased() throws Exception {
        Pointer value = GeneratedFunctions.tfloat_in("1.5@2001-01-01");
        long address = value.address();
        assertTrue(owned().containsKey(address), "the result is not owned by Java");
        WeakReference<Pointer> ref = new WeakReference<>(value);
        value = null;
        collect(ref);
        assertNull(ref.get(), "the Pointer was never collected");
        for (int i = 0; i < 50 && owned().containsKey(address); i++) {
            Thread.sleep(20);
        }
        assertFalse(owned().containsKey(address), "the collected value was not released");
    }

    @Test
    @DisplayName("a value MEOS writes through a pointer is released once its Pointer is collected")
    void writtenValueReleased() throws Exception {
        Pointer set = GeneratedFunctions.geomset_in("{\"Point(1 1)\", \"Point(2 2)\"}");
        Pointer value = GeneratedFunctions.geoset_value_n(set, 2);
        assertEquals("POINT(2 2)", GeneratedFunctions.geo_as_text(value, 0));
        assertNull(GeneratedFunctions.geoset_value_n(set, 3), "the set holds two values");
        long address = value.address();
        assertTrue(owned().containsKey(address), "the value is not owned by Java");
        WeakReference<Pointer> ref = new WeakReference<>(value);
        value = null;
        collect(ref);
        assertNull(ref.get(), "the Pointer was never collected");
        for (int i = 0; i < 50 && owned().containsKey(address); i++) {
            Thread.sleep(20);
        }
        assertFalse(owned().containsKey(address), "the collected value was not released");
    }

    @Test
    @DisplayName("a value released at once is no longer released by the cleaner")
    void releasedValueLeavesTheCleaner() throws Exception {
        Pointer value = GeneratedFunctions.tfloat_in("1.5@2001-01-01");
        long address = value.address();
        GeneratedFunctions.release(value);
        assertFalse(owned().containsKey(address), "the released value is still owned by Java");
        WeakReference<Pointer> ref = new WeakReference<>(value);
        value = null;
        collect(ref);
        assertNull(ref.get(), "the Pointer was never collected");
        // a second release of the address would abort in free (double free detected)
        for (int i = 0; i < 20; i++) {
            GeneratedFunctions.release(GeneratedFunctions.tfloat_in("2.5@2001-01-02"));
        }
    }

    @Test
    @DisplayName("a state the transition function replaces and the final function frees is released once")
    void aggregateStateHandedOver() throws Exception {
        Pointer state = null;
        for (String span : new String[] {"[1, 2)", "[2, 4)"}) {
            state = GeneratedFunctions.span_union_transfn(state, GeneratedFunctions.intspan_in(span));
            System.gc();
        }
        long address = state.address();
        Pointer union = GeneratedFunctions.spanset_union_finalfn(state);
        assertFalse(owned().containsKey(address) && address != union.address(),
                "the state the final function frees is still owned by Java");
        WeakReference<Pointer> ref = new WeakReference<>(state);
        state = null;
        collect(ref);
        assertEquals("{[1, 4)}", GeneratedFunctions.spanset_out(union, 15));
    }

    /** The append of an instant to a sequence of floats, expanding it or not. */
    private static Pointer append(Pointer seq, String inst, boolean expand) {
        return GeneratedFunctions.temporal_append_tinstant(seq, GeneratedFunctions.tfloat_in(inst),
                GeneratedFunctions.interptype_from_string("linear"), 0.0, null, expand);
    }

    @Test
    @DisplayName("an append takes its sequence over when it expands it, and leaves it to Java otherwise")
    void appendTakesOverTheSequenceItExpands() throws Exception {
        for (boolean expand : new boolean[] {false, true}) {
            Pointer seq = GeneratedFunctions.tfloat_in("[1@2001-01-01, 2@2001-01-02]");
            Object release = owned().get(seq.address());
            Pointer longer = append(seq, "3@2001-01-04", expand);
            assertEquals("[1@2001-01-01 00:00:00+00, 2@2001-01-02 00:00:00+00, 3@2001-01-04 00:00:00+00]",
                    GeneratedFunctions.temporal_out(longer, 15));
            // MEOS may answer at the address it freed, so the release, not the address, is compared
            assertEquals(!expand, owned().containsValue(release), "expand " + expand);
            assertTrue(owned().containsKey(longer.address()), "the result is not owned by Java");
        }
    }

    @Test
    @DisplayName("an append that fails leaves its sequence to Java")
    void failedAppendLeavesTheSequence() throws Exception {
        Pointer seq = GeneratedFunctions.tfloat_in("[1@2001-01-01, 2@2001-01-02]");
        Object release = owned().get(seq.address());
        assertThrows(RuntimeException.class, () -> append(seq, "3@2000-01-01", true));
        assertSame(release, owned().get(seq.address()), "the sequence is no longer released by Java");
        assertEquals("[1@2001-01-01 00:00:00+00, 2@2001-01-02 00:00:00+00]", GeneratedFunctions.temporal_out(seq, 15));
    }
}
