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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A writer of an array of values answers one text for each value, the one the writer of a single
 * value answers, with the length of the list it takes, as #ArrayConstructorTest reads a list.
 */
public class ArrayWriterTest {

    @Test
    void temporalPoints() {
        TGeomPoint a = (TGeomPoint) TGeomPoint.fromText("SRID=5676;Point(1.123456 2)@2001-01-01");
        TGeomPoint b = (TGeomPoint) TGeomPoint.fromText(
                "SRID=5676;[Point(0 0)@2001-01-01, Point(1 1)@2001-01-02]");
        assertEquals(List.of(a.asText(3), b.asText(3)), TSpatial.asTextArray(List.of(a, b), 3));
        assertEquals(List.of(a.asEWKT(3), b.asEWKT(3)), TSpatial.asEWKTArray(List.of(a, b), 3));
    }

    @Test
    void circularBuffers() {
        CBuffer a = CBuffer.fromText("Cbuffer(Point(1 1),0.5)");
        CBuffer b = CBuffer.fromText("Cbuffer(Point(2 2),1)");
        assertEquals(List.of(a.asText(6), b.asText(6)), CBuffer.asTextArray(List.of(a, b), 6));
    }
}
