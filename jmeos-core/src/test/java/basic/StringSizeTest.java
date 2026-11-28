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

package basic;

import functions.GeneratedFunctions;
import functions.JmeosVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import utils.TestLogger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A string MEOS answers comes with its size, written through a size_t *, so its wrapper takes no
 * such argument and copies the string for that size. The size counts bytes, its terminator
 * included, and the string holds characters.
 */
@ExtendWith(TestLogger.class)
public class StringSizeTest {

    @Test
    public void aValueHoldingTwoByteCharactersReadsBackWhole() {
        String text = "{\"Zürich\"@2001-01-01 00:00:00+00, \"Liège\"@2001-01-02 00:00:00+00}";
        assertEquals(text, GeneratedFunctions.temporal_out(GeneratedFunctions.ttext_in(text), 0));
    }

    @Test
    public void aLongStringReadsBackWhole() {
        String text = "\"" + "x".repeat(200000) + "\"@2001-01-01 00:00:00+00";
        assertEquals(text, GeneratedFunctions.temporal_out(GeneratedFunctions.ttext_in(text), 0));
    }

    @Test
    public void aFunctionWhoseOnlyParameterIsTheSizeTakesNoArgument() {
        assertTrue(GeneratedFunctions.meos_version().startsWith("MEOS "));
    }

    @Test
    public void jmeosAnswersItsOwnVersionUnderItsOwnName() {
        assertTrue(JmeosVersion.jmeos_version().startsWith("JMEOS "));
        assertFalse(JmeosVersion.jmeos_version().contains("${"));
    }

    @Test
    public void jmeosIsVersionedOnTheLineOfTheMeosItLinks() {
        // "JMEOS 1.4.0" and "MEOS 1.4.0": a binding's version is the MEOS line it implements
        String[] jmeos = JmeosVersion.jmeos_version().substring("JMEOS ".length()).split("\\.");
        String[] meos = GeneratedFunctions.meos_version().substring("MEOS ".length()).split("\\.");
        assertEquals(meos[0] + "." + meos[1], jmeos[0] + "." + jmeos[1]);
    }

    @Test
    public void theFullVersionOfJmeosNamesTheMeosItLinks() {
        assertEquals(JmeosVersion.jmeos_version() + ", " + GeneratedFunctions.meos_full_version(),
            JmeosVersion.jmeos_full_version());
    }
}
