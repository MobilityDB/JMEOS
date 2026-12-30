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

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The members ObjectClassGenerator gives the classes of a family it is named (#member,
 * #aggregates), as PyMEOS's tools/oo_codegen/classgen.py writes them. The generator runs over a
 * catalog of two classes, as JvmNullableArgumentTest runs the SQL generators over two functions, so
 * no jar and no libmeos: Widget, of the family FAM, and Gadget, of no family named.
 */
class ObjectClassMembersTest {

    private static String slot(String c) {
        return "{\"c\": \"" + c + "\", \"canonical\": \"" + c + "\"}";
    }

    private static String param(String name, String c) {
        return "{\"name\": \"" + name + "\", \"c\": \"" + c + "\", \"canonical\": \"" + c + "\"}";
    }

    private static String fn(String name, String ret, String shape, String... params) {
        return "{\"name\": \"" + name + "\", \"api\": \"public\", \"returnType\": " + slot(ret)
                + ", \"params\": [" + String.join(", ", params) + "], \"shape\": " + shape + "}";
    }

    private static final String CATALOG = "{\"functions\": ["
            + fn("widget_scale", "struct Widget *", "{}", param("w", "const struct Widget *"),
                 param("d", "double")) + ", "
            + fn("add_widget_widget", "struct Widget *", "{}", param("w1", "const struct Widget *"),
                 param("w2", "const struct Widget *")) + ", "
            + fn("sub_float_widget", "struct Widget *", "{}", param("d", "double"),
                 param("w", "const struct Widget *")) + ", "
            + fn("widget_sum", "bool", "{\"outParams\": [\"result\"]}", param("w", "const struct Widget *"),
                 param("result", "double *")) + ", "
            + fn("widget_part_n", "bool", "{\"outParams\": [\"result\"]}", param("w", "const struct Widget *"),
                 param("n", "int"), param("result", "struct Widget **")) + ", "
            + fn("widget_tag", "struct Widget *",
                 "{\"inputArrays\": [{\"param\": \"tags\", \"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                 + " \"element\": {\"c\": \"text *\", \"canonical\": \"text *\"}}]}",
                 param("w", "const struct Widget *"), param("tags", "text **"), param("count", "int")) + ", "
            + fn("widget_untag", "struct Widget *",
                 "{\"inputArrays\": [{\"param\": \"tags\", \"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                 + " \"element\": {\"c\": \"text *\", \"canonical\": \"text *\"}}]}",
                 param("w", "const struct Widget *"),
                 param("tags", "text **").replace("}", ", \"nullableElements\": true}"), param("count", "int")) + ", "
            + fn("widget_merge", "struct Widget *",
                 "{\"inputArrays\": [{\"param\": \"ws\", \"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                 + " \"element\": {\"c\": \"const struct Widget *\", \"canonical\": \"const struct Widget *\"}}]}",
                 param("w", "const struct Widget *"), param("ws", "const struct Widget **"), param("count", "int")) + ", "
            + fn("widget_over", "struct Widget *",
                 "{\"inputArrays\": [{\"param\": \"spans\", \"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                 + " \"element\": {\"c\": \"Span\", \"canonical\": \"Span\"}}]}",
                 param("w", "const struct Widget *"), param("spans", "const Span *"), param("count", "int")) + ", "
            + fn("widget_union_transfn", "WidgetState *", "{}", param("state", "WidgetState *"),
                 param("w", "const struct Widget *"), param("band", "int")) + ", "
            + fn("widget_union_finalfn", "struct Widget *", "{}", param("state", "WidgetState *")) + ", "
            + fn("gadget_scale", "struct Gadget *", "{}", param("g", "const struct Gadget *"),
                 param("d", "double")) + ", "
            + fn("widget_parts", "struct Widget **",
                 "{\"arrayReturn\": {\"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                 + " \"element\": {\"c\": \"struct Widget *\", \"canonical\": \"struct Widget *\"}},"
                 + " \"outParams\": [\"count\"]}",
                 param("w", "const struct Widget *"), param("count", "int *")) + ", "
            + fn("widget_split", "struct Widget **",
                 "{\"arrayReturn\": {\"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                 + " \"element\": {\"c\": \"struct Widget *\", \"canonical\": \"struct Widget *\"}},"
                 + " \"outputArrays\": [{\"param\": \"vbins\"}, {\"param\": \"gbins\"},"
                 + " {\"param\": \"tbins\"}], \"nullable\": [\"vbins\", \"gbins\"],"
                 + " \"outParams\": [\"vbins\", \"gbins\", \"tbins\", \"count\"]}",
                 param("w", "const struct Widget *"), param("vbins", "double **"),
                 param("gbins", "struct Widget ***"), param("tbins", "TimestampTz **"),
                 param("count", "int *")) + ", "
            + fn("widget_coords", "double *",
                 "{\"arrayReturn\": {\"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                 + " \"element\": {\"c\": \"double\", \"canonical\": \"double\"}},"
                 + " \"outputArrays\": [{\"param\": \"zcoords\"}, {\"param\": \"times\"}],"
                 + " \"outParams\": [\"zcoords\", \"times\", \"count\"]}",
                 param("w", "const struct Widget *"), param("zcoords", "double **"),
                 param("times", "TimestampTz **"), param("count", "int *")) + ", "
            + fn("widget_values", "double *",
                 "{\"arrayReturn\": {\"lengthFrom\": {\"kind\": \"param\", \"name\": \"count\"},"
                 + " \"element\": {\"c\": \"double\", \"canonical\": \"double\"}},"
                 + " \"outputArrays\": [{\"param\": \"nodata\"}], \"outParams\": [\"nodata\", \"count\"]},"
                 + " \"sqlSignatures\": [{\"args\": [\"widget\"], \"ret\": \"double precision[]\","
                 + " \"arrayShape\": {\"nulls\": \"nodata\"}}]",
                 param("w", "const struct Widget *"), param("nodata", "bool **"), param("count", "int *"))
            + "], \"aggregates\": [{\"sqlName\": \"widgetUnion\", \"args\": [\"widget\", \"integer\"],"
            + " \"transition\": {\"meos\": \"widget_union_transfn\"}, \"final\": {\"meos\": \"widget_union_finalfn\"}},"
            + " {\"sqlName\": \"widgetMerge\", \"altSqlName\": \"widgetMergeAgg\", \"args\": [\"widget\"],"
            + " \"transition\": {\"meos\": \"widget_union_transfn\"}, \"final\": {\"meos\": \"widget_union_finalfn\"}}],"
            + " \"typeEncodings\": {}, \"enums\": [], \"macros\": [],"
            + " \"structs\": [{\"name\": \"Span\", \"fields\": [" + param("lower", "double") + ", "
            + param("upper", "double") + "]}],"
            + " \"objectModel\": {\"records\": {\"WidgetCoords\": {\"doc\": \"Parallel arrays.\", \"fields\": ["
            + param("xcoords", "double *") + ", " + param("zcoords", "double *") + ", "
            + param("times", "TimestampTz *") + "]}}, \"lattice\": {}, \"companions\": {\"Value\": {\"nodes\": {"
            + "\"Widget\": {\"parent\": null, \"conditional\": \"FAM\"},"
            + " \"Gadget\": {\"parent\": null, \"conditional\": \"OTHER\"}}}},"
            + " \"classes\": {\"Widget\": {\"cType\": \"Widget\", \"methods\": ["
            + "{\"function\": \"widget_scale\", \"ooName\": \"scale\"},"
            + " {\"function\": \"widget_sum\", \"ooName\": \"sum\"},"
            + " {\"function\": \"widget_part_n\", \"ooName\": \"partN\"},"
            + " {\"function\": \"widget_tag\", \"ooName\": \"tag\"},"
            + " {\"function\": \"widget_untag\", \"ooName\": \"untag\"},"
            + " {\"function\": \"widget_over\", \"ooName\": \"over\"},"
            + " {\"function\": \"widget_merge\", \"ooName\": \"merge\"},"
            + " {\"function\": \"widget_parts\", \"ooName\": \"parts\"},"
            + " {\"function\": \"widget_split\", \"ooName\": \"split\"},"
            + " {\"function\": \"widget_values\", \"ooName\": \"values\"},"
            + " {\"function\": \"widget_coords\", \"ooName\": \"coords\", \"record\": {\"name\": \"WidgetCoords\","
            + " \"fields\": [{\"name\": \"xcoords\", \"result\": true}, {\"name\": \"zcoords\", \"param\": \"zcoords\"},"
            + " {\"name\": \"times\", \"param\": \"times\"}]}}], \"operators\": ["
            + "{\"function\": \"add_widget_widget\", \"ooName\": \"add\", \"readableName\": \"plus\","
            + " \"receiver\": \"left\"},"
            + " {\"function\": \"sub_float_widget\", \"ooName\": \"rsub\", \"receiver\": \"right\"}]},"
            + " \"Span\": {\"cType\": \"Span\", \"methods\": []},"
            + " \"Gadget\": {\"cType\": \"Gadget\", \"methods\": ["
            + "{\"function\": \"gadget_scale\", \"ooName\": \"scale\"}]}}}}";

    private static String widget;
    private static String gadget;

    @BeforeAll
    static void generate() throws Exception {
        Path out = Files.createTempDirectory("object-class-members");
        try {
            ObjectClassGenerator g = new ObjectClassGenerator(new ObjectMapper().readTree(CATALOG));
            g.run(out);
            widget = Files.readString(out.resolve("Widget.java"));
            gadget = Files.readString(out.resolve("Gadget.java"));
        } finally {
            try (var stream = Files.walk(out)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
            }
        }
    }

    @Test
    void aMethodTakesItsReceiverAsTheObject() {
        assertTrue(widget.contains("public Widget scale(double d) {"), widget);
        assertTrue(widget.contains("GeneratedFunctions.widget_scale(getInner(), d)"), widget);
    }

    @Test
    void anOperatorReflectedOntoItsRightOperandTakesItThere() {
        assertTrue(widget.contains("public Widget add(Widget w2) {"), widget);
        assertTrue(widget.contains("GeneratedFunctions.add_widget_widget(getInner(), w2.getInner())"), widget);
        assertTrue(widget.contains("public Widget rsub(double d) {"), widget);
        assertTrue(widget.contains("GeneratedFunctions.sub_float_widget(d, getInner())"), widget);
    }

    @Test
    void aMemberWithAReadableNameIsAlsoAMethodOfThatName() {
        // As #anOperatorReflectedOntoItsRightOperandTakesItThere: the readable name calls the
        // function of the member it spells out, and a member without one has a single method.
        assertTrue(widget.contains("public Widget plus(Widget w2) {"), widget);
        assertEquals(2, widget.split("GeneratedFunctions.add_widget_widget\\(", -1).length - 1, widget);
        assertEquals(1, widget.split("GeneratedFunctions.widget_scale\\(", -1).length - 1, widget);
    }

    @Test
    void aSingleOutParameterIsAnsweredBoxed() {
        assertTrue(widget.contains("public Double sum() {"), widget);
        assertTrue(widget.contains("return _r == null ? null : _r.getDouble(0);"), widget);
    }

    @Test
    void aPointerOutParameterIsTheObjectTheFlatLayerAnswers() {
        // As #aSingleOutParameterIsAnsweredBoxed, over a pointer: GeneratedFunctions reads the
        // address the out-parameter holds, so the member wraps that pointer itself; reading through
        // it again takes the value's first bytes for an address.
        assertTrue(widget.contains("public Widget partN(int n) {"), widget);
        assertTrue(widget.contains("return _r == null ? null : new Widget(_r);"), widget);
        assertFalse(widget.contains("_r.getPointer(0)"), widget);
    }

    @Test
    void anArrayTheCatalogStatesIsAListWhoseSizeIsItsCount() {
        assertTrue(widget.contains("public Widget tag(java.util.List<String> tags) {"), widget);
        assertTrue(widget.contains("GeneratedFunctions.cstring_to_text(functions.MeosConvert.element(tags.get(_i)))"), widget);
        assertTrue(widget.contains("(tags == null ? 0 : tags.size())"), widget);
    }

    @Test
    void aNullElementIsPassedWhereTheCatalogStatesOneIsRead() {
        // As #anArrayTheCatalogStatesIsAListWhoseSizeIsItsCount, over a parameter stating
        // nullableElements: a null text is the NULL pointer, which the other list refuses.
        assertTrue(widget.contains("public Widget untag(java.util.List<String> tags) {"), widget);
        assertTrue(widget.contains("_tagsTexts[_i] = tags.get(_i) == null ? null"
                + " : GeneratedFunctions.cstring_to_text(tags.get(_i));"), widget);
    }

    @Test
    void theTextsOfAListStayReachableUntilTheCallReturns() {
        // A C array holds the addresses of the texts only: the cleaner of a text collected before
        // the call returns would release what MEOS reads.
        assertTrue(widget.contains("_tagsTexts[_i] = GeneratedFunctions.cstring_to_text(functions.MeosConvert.element(tags.get(_i)));"), widget);
        assertTrue(widget.contains("_tags.putPointer((long) _i * Long.BYTES, _tagsTexts[_i]);"), widget);
        assertTrue(widget.contains("} finally {\n            java.lang.ref.Reference.reachabilityFence(_tagsTexts);"),
                widget);
    }

    @Test
    void theObjectsOfAListStayReachableUntilTheCallReturns() {
        // As #theTextsOfAListStayReachableUntilTheCallReturns: each object owns the value whose
        // address the C array holds.
        assertTrue(widget.contains("public Widget merge(java.util.List<Widget> ws) {"), widget);
        assertTrue(widget.contains("_ws.putPointer((long) _i * Long.BYTES, functions.MeosConvert.element(ws.get(_i)).getInner());"), widget);
        assertTrue(widget.contains("} finally {\n            java.lang.ref.Reference.reachabilityFence(ws);"),
                widget);
    }

    @Test
    void anArrayOfStructsCopiesEachElementAtItsStride() {
        // As #anArrayTheCatalogStatesIsAListWhoseSizeIsItsCount, over a struct of two doubles.
        assertTrue(widget.contains(
                "public Widget over(java.util.List<? extends Span> spans) {"), widget);
        assertTrue(widget.contains("functions.MeosConvert.element(spans.get(_i)).getInner().get(0, _bytes, 0, 16);"), widget);
        assertTrue(widget.contains("_spans.put((long) _i * 16, _bytes, 0, 16);"), widget);
    }

    @Test
    void anAggregateIsNamedAsTheCatalogNamesIt() {
        assertTrue(widget.contains("public static Widget widgetUnion(java.util.List<Widget> values, int band) {"),
                widget);
        assertTrue(widget.contains("_state = GeneratedFunctions.widget_union_transfn(_state, _v.getInner(), band);"),
                widget);
        assertTrue(widget.contains("public static Widget widgetMergeAgg("), widget);
        assertFalse(widget.contains(" widgetMerge("), widget);
    }

    @Test
    void everyClassCarriesItsMembers() {
        assertTrue(gadget.contains("public Gadget scale(double d) {"), gadget);
    }

    @Test
    void anArrayResultIsAListOfItsElements() {
        assertTrue(widget.contains("public java.util.List<Widget> parts() {"), widget);
        assertTrue(widget.contains("GeneratedFunctions.widget_parts(getInner(), _count)"), widget);
        assertTrue(widget.contains("int _n = _count.getInt(0);"), widget);
        assertTrue(widget.contains("_out.add(new Widget(_r.getPointer((long) _i * Long.BYTES)));"), widget);
        assertTrue(widget.contains("functions.GeneratedFunctions.release(_r);"), widget);
    }

    @Test
    void theArraysAFunctionFillsAreTheListsOfItsRecord() {
        // As #anArrayResultIsAListOfItsElements, each array read over the one count and released;
        // one MEOS leaves NULL is empty.
        assertTrue(widget.contains("public WidgetCoords coords() {"), widget);
        assertTrue(widget.contains("GeneratedFunctions.widget_coords(getInner(), _zcoords, _times, _count)"), widget);
        assertTrue(widget.contains("java.util.List<Double> _c1 = new java.util.ArrayList<>(_n);\n        if (_azcoords != null) {"), widget);
        assertTrue(widget.contains("java.util.List<java.time.OffsetDateTime> _c2 = new java.util.ArrayList<>(_n);"), widget);
        for (String array : new String[] {"_r", "_azcoords", "_atimes"}) {
            assertTrue(widget.contains("            functions.GeneratedFunctions.release(" + array + ");"), widget);
        }
        assertTrue(widget.contains("return new WidgetCoords(_c0, _c1, _c2);"), widget);
    }

    @Test
    void anElementTheCatalogFlagsAbsentIsNull() {
        assertTrue(widget.contains("public java.util.List<Double> values() {"), widget);
        assertTrue(widget.contains("_out.add(_anodata != null && _anodata.getByte(_i) != 0 ? null : "), widget);
    }

    @Test
    void theBinsOfASplitAreNotAnsweredAndFreed() {
        // As #anArrayResultIsAListOfItsElements, the parts answered; bins of scalars read into a
        // slot whose array is freed once the call returns, nullable or not, and nullable bins of
        // pointers NULL.
        assertTrue(widget.contains("public java.util.List<Widget> split() {"), widget);
        assertTrue(widget.contains("GeneratedFunctions.widget_split(getInner(), _vbins, null, _tbins, _count)"),
                widget);
        assertTrue(widget.contains("functions.GeneratedFunctions.release(jnr.ffi.Pointer.wrap(jnr.ffi.Runtime.getSystemRuntime(), _vbins.getLong(0)));"),
                widget);
        assertTrue(widget.contains("functions.GeneratedFunctions.release(jnr.ffi.Pointer.wrap(jnr.ffi.Runtime.getSystemRuntime(), _tbins.getLong(0)));"),
                widget);
    }
}
