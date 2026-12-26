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

package types;

import functions.GeneratedFunctions;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A search and a join of the in-memory trees write the identifiers they find into the MeosArray the
 * caller hands over and answer how many entries or pairs those are. Each call replaces what the
 * array held, so one array serves the searches of a loop.
 */
public class IndexSearchTest {

    private static final STBox NEAR = STBox.fromText("STBOX X((1,1),(2,2))");
    private static final STBox FAR = STBox.fromText("STBOX X((9,9),(10,10))");

    /** The array of identifiers MEOS makes for the searches of its trees. */
    private static MeosArray result() {
        return new MeosArray(GeneratedFunctions.index_result_create());
    }

    private static Set<Long> ids(MeosArray found) {
        Set<Long> ids = new TreeSet<>();
        for (int i = 0; i < found.count(); i++) {
            ids.add(GeneratedFunctions.index_result_id(found.getInner(), i).getLong(0));
        }
        return ids;
    }

    @Test
    void searchOfAnRTreeFillsTheArrayItIsGiven() {
        RTree tree = RTree.createStbox();
        assertTrue(tree.insertStbox(NEAR, 1));
        assertTrue(tree.insertStbox(FAR, 2));
        MeosArray found = result();
        assertEquals(1, tree.searchStbox("overlaps", NEAR, found));
        assertEquals(Set.of(1L), ids(found));
        assertEquals(1, tree.searchStbox("overlaps", FAR, found));
        assertEquals(Set.of(2L), ids(found));
        found.destroy();
        tree.free();
    }

    @Test
    void searchOfAnSPTreeFillsTheArrayItIsGiven() {
        SPTree tree = SPTree.createStbox("quadtree");
        assertTrue(tree.insertStbox(NEAR, 1));
        assertTrue(tree.insertStbox(FAR, 2));
        MeosArray found = result();
        STBox all = STBox.fromText("STBOX X((0,0),(20,20))");
        assertEquals(2, tree.searchStbox("overlaps", all, found));
        assertEquals(Set.of(1L, 2L), ids(found));
        found.destroy();
        tree.free();
    }

    @Test
    void joinFillsTheArrayWithThePairs() {
        RTree one = RTree.createStbox();
        RTree two = RTree.createStbox();
        assertTrue(one.insertStbox(NEAR, 1));
        assertTrue(one.insertStbox(FAR, 2));
        assertTrue(two.insertStbox(FAR, 3));
        MeosArray found = result();
        assertEquals(1, one.join(two, "overlaps", found));
        assertEquals(Set.of(2L, 3L), ids(found));
        found.destroy();
        one.free();
        two.free();
    }

    @Test
    void anOperatorMEOSDoesNotKnowIsRefused() {
        RTree tree = RTree.createStbox();
        MeosArray found = result();
        assertThrows(RuntimeException.class, () -> tree.searchStbox("beside", NEAR, found));
        found.destroy();
        tree.free();
    }
}
