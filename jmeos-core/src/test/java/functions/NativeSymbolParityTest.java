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

import com.kenai.jffi.Library;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import utils.TestLogger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Asserts that every native function JMEOS declares is exported by the libmeos it is built
 * against.
 *
 * <p>jnr-ffi binds an interface method lazily, so a declaration naming a symbol that libmeos does
 * not export compiles cleanly and fails only when that one method is first called, with
 * {@code UnsatisfiedLinkError: unknown}. Such a declaration is therefore invisible to every test
 * that does not happen to exercise it.
 *
 * <p>This test resolves each declared FFI method name against the loaded library up front, so a
 * build against a MEOS revision that renamed or dropped a symbol fails immediately and names the
 * symbols concerned.
 *
 * <p>The invariant holds over the symbols MEOS itself declares. MEOS links a vendored library as a
 * static archive, so the linker takes only the objects MEOS references while that library's header
 * goes on declaring the whole of it: pc_api.h declares both pc_patch_uncompress, which libmeos
 * exports, and pc_patch_sort, which it does not. Requiring an export for the second asserts
 * something untrue of a library MEOS deliberately links a part of, and dropping those headers would
 * take the vendored functions that ARE exported with them. The catalog marks each declaration's
 * provenance, and the ones it marks vendored are reported rather than required. A catalog carrying
 * no such mark leaves every declaration required, so the check can only be stricter than the
 * catalog describes, never weaker.
 */
@DisplayName("Declared native symbols exist in libmeos")
@ExtendWith(TestLogger.class)
class NativeSymbolParityTest {

    /** The library the generated surface binds. */
    private static final String LIBRARY_PATH = "libmeos.so";

    /** The FFI interfaces whose methods are 1:1 with C symbols. */
    private static List<Class<?>> ffiInterfaces() {
        List<Class<?>> interfaces = new ArrayList<>();
        for (Class<?> nested : GeneratedFunctions.class.getDeclaredClasses()) {
            if (nested.isInterface()) {
                interfaces.add(nested);
            }
        }
        return interfaces;
    }

    /**
     * The names the catalog marks as declared by a vendored project's header. The catalog is
     * read at codegen/input/meos-idl.json, the CATALOG_DEST of tools/refresh.conf, where
     * tools/regen-from-catalog.sh stages it, as every binding reads its catalog at its own; a
     * run without it fails naming that path rather than checking less.
     */
    private static Set<String> vendoredNames() throws java.io.IOException {
        Path catalog = Paths.get("..", "codegen", "input", "meos-idl.json");
        if (!Files.isReadable(catalog)) {
            throw new IllegalStateException("no catalog at " + catalog.toAbsolutePath().normalize()
                    + ": tools/regen-from-catalog.sh stages the meos-idl.json of the MEOS the jar binds there");
        }
        Set<String> names = new HashSet<>();
        JsonNode root = new ObjectMapper().readTree(catalog.toFile());
        for (JsonNode fn : root.path("functions")) {
            if (fn.path("vendored").asBoolean(false)) {
                names.add(fn.path("name").asText());
            }
        }
        return names;
    }

    @Test
    @DisplayName("every declared FFI method resolves to an exported libmeos symbol")
    void everyDeclaredNativeSymbolIsExported() throws java.io.IOException {
        Library library = Library.getCachedInstance(LIBRARY_PATH,
                Library.LAZY | Library.GLOBAL);
        assertTrue(library != null, "libmeos could not be loaded: " + Library.getLastError());

        Set<String> vendored = vendoredNames();
        TreeSet<String> missing = new TreeSet<>();
        TreeSet<String> vendoredMissing = new TreeSet<>();
        int checked = 0;
        for (Class<?> iface : ffiInterfaces()) {
            for (Method method : iface.getDeclaredMethods()) {
                checked++;
                if (library.getSymbolAddress(method.getName()) == 0L) {
                    (vendored.contains(method.getName()) ? vendoredMissing : missing)
                            .add(method.getName());
                }
            }
        }

        assertTrue(checked > 0, "no FFI methods were discovered");
        if (!vendoredMissing.isEmpty()) {
            System.out.println(vendoredMissing.size() + " vendored declaration(s) name an object "
                    + "the linker did not take from the archive: " + vendoredMissing);
        }
        assertTrue(missing.isEmpty(),
                missing.size() + " of " + checked + " declared native symbols are absent from "
                        + "libmeos: " + missing);
    }
}
