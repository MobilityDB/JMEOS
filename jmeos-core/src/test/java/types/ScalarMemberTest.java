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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * The members ObjectClassGenerator generates over a 16-bit integer, a Java {@code short}, and over
 * the identifier of a collation, the {@code int} the flat layer takes.
 */
public class ScalarMemberTest {

    /** The identifier PostgreSQL gives its default collation, {@code DEFAULT_COLLATION_OID}. */
    private static final int DEFAULT_COLLATION = 100;

    @Test
    void aSixteenBitIntegerIsAShort() {
        short least = Jsonb.fromText("-32768").toInt16();
        assertEquals(Short.MIN_VALUE, least);
        assertEquals((short) 5, Jsonb.fromText("5").toInt16());
    }

    @Test
    void aTextIsHashedUnderACollation() {
        Text a = Text.fromCstring("abc");
        assertEquals(a.hash(DEFAULT_COLLATION), Text.fromCstring("abc").hash(DEFAULT_COLLATION));
        assertNotEquals(a.hash(DEFAULT_COLLATION), Text.fromCstring("abd").hash(DEFAULT_COLLATION));
        assertEquals(a.hashExtended(7L, DEFAULT_COLLATION),
                Text.fromCstring("abc").hashExtended(7L, DEFAULT_COLLATION));
        assertNotEquals(a.hashExtended(7L, DEFAULT_COLLATION), a.hashExtended(8L, DEFAULT_COLLATION));
    }
}
