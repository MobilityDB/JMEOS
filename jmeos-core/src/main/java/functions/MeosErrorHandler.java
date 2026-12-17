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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MeosErrorHandler implements error_handler_fn {

    private static final Logger logger = LoggerFactory.getLogger(MeosErrorHandler.class);

    /**
     * The last error MEOS reported to the calling thread, as {@code {code, level}}.
     *
     * <p>MEOS raises an error on the thread that made the call and keeps its own error number in
     * thread-local storage, so this mirror is per-thread too. One slot shared across threads lets a
     * thread consume or clear an error raised on another, which loses the exception its caller was
     * owed and hands it to whichever thread asks next.
     */
    private static final ThreadLocal<int[]> LAST_ERROR = ThreadLocal.withInitial(() -> new int[2]);
    private static final ThreadLocal<String> LAST_MESSAGE = new ThreadLocal<>();

    @Override
    public void apply(int errorLevel, int errorCode, String errorMessage) {
        int[] last = LAST_ERROR.get();
        last[0] = errorCode;
        last[1] = errorLevel;
        LAST_MESSAGE.set(errorMessage);
    }

    private static void reportMeosException(int level, int code, String message) {
        MeosException exception = MeosErrors.exceptionFor(code, message);

        if (level == errorLevel.MEOS_INFO.getValue()) {
            logger.info("MEOS INFO: {}", exception.toString());
        } else if (level == errorLevel.MEOS_NOTICE.getValue()) {
            logger.info("MEOS NOTICE: {}", exception.toString());
        } else if (level == errorLevel.MEOS_WARNING.getValue()) {
            logger.warn("MEOS WARNING: {}", exception.toString());
        } else if (level == errorLevel.MEOS_ERROR.getValue()) {
            logger.error("MEOS ERROR: {}", exception.toString());
            throw exception;
        } else {
            logger.error("Error raised with unknown level {}: {}", level, exception.toString());
            throw exception;
        }
    }

    public static void checkError() {
        int[] last = LAST_ERROR.get();
        if (last[0] != 0) {
            int    code    = last[0];
            int    level   = last[1];
            String message = LAST_MESSAGE.get();
            last[0] = 0;
            last[1] = 0;
            LAST_MESSAGE.remove();
            reportMeosException(level, code, message);
        }
    }
}