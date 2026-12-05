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

package boxes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import java.sql.SQLException;
import java.util.Objects;
import java.util.stream.Stream;
import functions.*;
import types.Geo;
import types.STBox;
import types.Span;
import types.TsTzSet;
import types.TsTzSpan;
import types.TsTzSpanSet;
import utils.ConversionUtils;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.WKTReader;
import org.locationtech.jts.io.ParseException;
import utils.TestLogger;


import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(TestLogger.class)
public class STBoxTest {
	private STBox stbx;
	private STBox stbz;
	private STBox stbt;
	private STBox stbxt;
	private STBox stbzt;

	static error_handler_fn errorHandler = new error_handler();

    public STBoxTest() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		stbx = STBox.fromText("STBOX X((1, 1),(2, 2))");
		stbz = STBox.fromText("STBOX Z((1, 1, 1),(2, 2, 2))");
		stbt = STBox.fromText("STBOX T([2019-09-01,2019-09-02])");
		stbxt = STBox.fromText("STBOX XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02])");
		stbzt = STBox.fromText("STBOX ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02])");
    }

	static Stream<Arguments> STBox_sources() throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		return Stream.of(
				Arguments.of(STBox.fromText("STBOX X((1, 1),(2, 2))"), "STBOX X((1, 1),(2, 2))" ),
				Arguments.of(STBox.fromText("STBOX Z((1, 1, 1),(2, 2, 2))"), "STBOX Z((1, 1, 1),(2, 2, 2))" ),
				Arguments.of(STBox.fromText("STBOX T([2019-09-01,2019-09-02])"), "STBOX T([2019-09-01,2019-09-02])" ),
				Arguments.of(STBox.fromText("STBOX XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02])"), "STBOX XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02])" ),
				Arguments.of(STBox.fromText("STBOX ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02])"),  "STBOX ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02])")
		);
	}

	@ParameterizedTest(name = "{index} - Parse \"{0}\" to {1} should result in \"{2}\"")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); STBox; STBOX X((1,1),(2,2))",
			"STBox T([2019-09-01,2019-09-02]); STBox; STBOX T([2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); STBox; STBOX XT(((1,1),(2,2)),[2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])"
	}, delimiter = ';')
	@DisplayName("Test String Constructor")
	public void testStringConstructor(String source, String type, String expected) throws SQLException {
		//GeneratedFunctions.meos_initialize("UTC");
		STBox stb = STBox.fromText(source);
		assertEquals(stb.out(15),expected);
		assertEquals(type,stb.getClass().getSimpleName());
	}

	@ParameterizedTest(name = "Test from_geometry_constructor with geometry={0}, expected={1}")
	@CsvSource(value = {
			"POINT (1 1); 'STBOX X((1,1),(1,1))'",
			"LineString(1 1, 2 2); 'STBOX X((1,1),(2,2))'"
	}, delimiter = ';')
	public void testFromGeometryConstructor(String geometryString, String expected) throws ParseException, SQLException {
		Geo pointGeom = Geo.fromText(geometryString, 0);
		STBox stb = pointGeom.toStbox();
		assertEquals("STBox", stb.getClass().getSimpleName());
		assertEquals(expected, stb.out(15));
	}


	@ParameterizedTest(name = "Test from_geometry_constructor with geometry={0}, expected={1}")
	@CsvSource(value = {
			"TSet; {2019-09-01, 2019-09-02}; STBOX T([2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00]))",
			"P; [2019-09-01, 2019-09-02]; STBOX T([2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00]))",
			"PSet; {[2019-09-01, 2019-09-02],[2019-09-03, 2019-09-05]}; STBOX T([2019-09-01 00:00:00+00, 2019-09-05 00:00:00+00])"
	}, delimiter = ';')
	@DisplayName("Test Time Constructor")
	public void testFromTimeConstructor(String type, String source, String expected) throws SQLException {
		//GeneratedFunctions.meos_initialize("UTC");
		if (type == "TSet"){
			STBox stb = TsTzSpanSet.fromText(source).toStbox();
			assertEquals("STBox", stb.getClass().getSimpleName());
			assertEquals(stb.out(15),expected);
		} else if (type == "P") {
			STBox stb = TsTzSet.fromText(source).toStbox();
			assertEquals("STBox", stb.getClass().getSimpleName());
			assertEquals(stb.out(15),expected);
		} else if (type == "PSet") {
			STBox stb = TsTzSpan.fromText(source).toStbox();
			assertEquals("STBox", stb.getClass().getSimpleName());
			assertEquals(stb.out(15),expected);
		}
	}



	@ParameterizedTest(name = "box={0}, str={1}")
	@MethodSource("STBox_sources")
	public void testFromAsConstructor(STBox box, String str) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		STBox stb = STBox.fromText(str);
		assertTrue(stb.eq(box));
	}


	@ParameterizedTest(name = "box={0}, str={1}")
	@MethodSource("STBox_sources")
	public void testCopyConstructor(STBox box, String str) throws SQLException {
		GeneratedFunctions.meos_initialize_timezone("UTC");
		STBox stb = box.copy();
		assertTrue(stb.eq(box));
		assertFalse(stb.getInner() == box.getInner());
	}



	@ParameterizedTest(name = "Test str method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); STBOX X((1,1),(2,2))",
			"STBox Z((1, 1, 1),(2, 2, 2)); STBOX Z((1,1,1),(2,2,2))",
			"STBox T([2019-09-01,2019-09-02]); STBOX T([2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); STBOX XT(((1,1),(2,2)),[2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); STBOX ZT(((1,1,1),(2,2,2)),[2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00])",
	}, delimiter = ';')

	public void testToString(String stbox, String expected) throws SQLException {
		assertEquals(expected, STBox.fromText(stbox).out(15));
	}



	@ParameterizedTest(name = "Test toGeometry method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); Polygon((1 1, 1 2, 2 2, 2 1, 1 1))",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); Polygon((1 1, 1 2, 2 2, 2 1, 1 1))",
	}, delimiter = ';')
	public void testToGeometry(String stbox, String expected) throws SQLException, ParseException {
		STBox stb = STBox.fromText(stbox);
		Geometry geom = ConversionUtils.gserialized_to_shapely_geometry(stb.toGeo().getInner(), 15);
		Polygon poly = (Polygon) geom;
		WKTReader wktReader = new WKTReader();
		Geometry geometry = wktReader.read(expected);
		Polygon poly2 = (Polygon) geometry;
		assertTrue(poly instanceof Polygon);
		assertEquals(poly,poly2);
	}



	@ParameterizedTest(name = "Test toPeriod method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); [2019-09-01 00:00:00+00, 2019-09-02 00:00:00+00]",
	}, delimiter = ';')
	public void testToPeriod(String stbox, String expected) throws SQLException, ParseException {
		//GeneratedFunctions.meos_initialize("UTC");
		STBox stb = STBox.fromText(stbox);
		System.out.println(stb.toTstzspan());
		Span p = stb.toTstzspan();
		assertTrue(p instanceof TsTzSpan);
		assertEquals(expected, p.toString());
	}


	@ParameterizedTest(name = "Test hasXY method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); true",
			"STBox Z((1, 1, 1),(2, 2, 2)); true",
			"STBox T([2019-09-01,2019-09-02]); false",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); true",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); true",
	}, delimiter = ';')
	public void testHasXY(String stbox, String expected) throws SQLException {
		STBox stb = STBox.fromText(stbox);
		String val = String.valueOf(stb.hasX());
		assertEquals(expected,val);
	}


	@ParameterizedTest(name = "Test hasZ method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); false",
			"STBox Z((1, 1, 1),(2, 2, 2)); true",
			"STBox T([2019-09-01,2019-09-02]); false",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); false",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); true",
	}, delimiter = ';')
	public void testHasZ(String stbox, String expected) throws SQLException {
		STBox stb = STBox.fromText(stbox);
		String val = String.valueOf(stb.hasZ());
		assertEquals(expected,val);
	}


	@ParameterizedTest(name = "Test hasT method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); false",
			"STBox Z((1, 1, 1),(2, 2, 2)); false",
			"STBox T([2019-09-01,2019-09-02]); true",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); true",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); true",
	}, delimiter = ';')
	public void testHasT(String stbox, String expected) throws SQLException {
		STBox stb = STBox.fromText(stbox);
		String val = String.valueOf(stb.hasT());
		assertEquals(expected,val);
	}


	@ParameterizedTest(name = "Test Geodetic method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); false",
			"STBox Z((1, 1, 1),(2, 2, 2)); false",
			"STBox T([2019-09-01,2019-09-02]); false",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); false",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); false",
			"GEODSTBOX X((1, 1),(2, 2)); true",
			"GEODSTBOX Z((1, 1, 1),(2, 2, 2)); true",
			"GEODSTBOX T([2019-09-01,2019-09-02]); true",
			"GEODSTBOX XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); true",
			"GEODSTBOX ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); true",
	}, delimiter = ';')
	public void testGeodetic(String stbox, String expected) throws SQLException {
		STBox stb = STBox.fromText(stbox);
		String val = String.valueOf(stb.isGeodetic());
		assertEquals(expected,val);
	}



	@ParameterizedTest(name = "Test SRID method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); 0",
			"STBox Z((1, 1, 1),(2, 2, 2)); 0",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); 0",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); 0",
			"GEODSTBOX X((1, 1),(2, 2)); 4326",
			"GEODSTBOX Z((1, 1, 1),(2, 2, 2)); 4326",
			"GEODSTBOX XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); 4326",
			"GEODSTBOX ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); 4326",
	}, delimiter = ';')
	public void testSrid(String stbox, String expected) throws SQLException {
		STBox stb = STBox.fromText(stbox);
		String val = String.valueOf(stb.SRID());
		assertEquals(expected,val);
	}


	@ParameterizedTest(name = "Test Set SRID method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); 0",
			"STBox Z((1, 1, 1),(2, 2, 2)); 0",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); 0",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); 0",
	}, delimiter = ';')
	public void testSetSrid(String stbox, String expected) throws SQLException {
		STBox stb = STBox.fromText(stbox);
		STBox new_stb = stb.setSRID(5676);
		assertEquals(5676, new_stb.SRID());
	}



	@ParameterizedTest(name = "Test Expand Float method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); STBox X((0, 0),(3, 3))",
			"STBox Z((1, 1, 1),(2, 2, 2)); STBox Z((0, 0, 0),(3, 3, 3))",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); STBox XT(((0, 0),(3, 3)),[2019-09-01,2019-09-02])",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); STBox ZT(((0, 0, 0),(3, 3, 3)),[2019-09-01,2019-09-02])",
	}, delimiter = ';')
	public void testExpandFloat(String stbox, String expected) throws SQLException {
		STBox stb = STBox.fromText(stbox);
		STBox new_stb = stb.expandSpace(1);
		STBox res = STBox.fromText(expected);
		assertEquals(new_stb.out(15),res.out(15));
	}



	@ParameterizedTest(name = "Test Expand STBox method with stbox={0}, other={1}, expected={2}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); STBox X((0, 0),(3, 3)); STBox X((0, 0),(3, 3))",
			"STBox X((1, 1),(2, 2)); STBox X((3, 3),(4, 4)); STBox X((1, 1),(4, 4))",
			"STBox Z((1, 1, 1),(2, 2, 2)); STBox Z((0, 0, 0),(3, 3, 3)); STBox Z((0, 0, 0),(3, 3, 3))",
			"STBox XT(((1, 1),(2, 2)),[2019-09-02,2019-09-03]); STBox XT(((3, 3),(4, 4)),[2019-09-01,2019-09-04]); STBox XT(((1, 1),(4, 4)),[2019-09-01,2019-09-04])",
	}, delimiter = ';')
	public void testExpandStbox(String stbox, String other, String expected) throws SQLException {
		STBox stb = STBox.fromText(stbox);
		STBox new_stb = stb.union(STBox.fromText(other), false);
		STBox res = STBox.fromText(expected);
		assertEquals(new_stb.out(15),res.out(15));
	}



	@ParameterizedTest(name = "Test adjacent method with stbox={0}, expected={1}")
	@CsvSource(value = {
			"STBox X((1, 1),(2, 2)); STBox X((1, 1),(3, 3)); false",
			"STBox X((1, 1),(2, 2)); STBox X((2, 2),(3, 3)); true",
			"STBox Z((1, 1, 1),(2, 2, 2)); STBox Z((1, 1, 1),(3, 3, 3)); false",
			"STBox Z((1, 1, 1),(2, 2, 2)); STBox Z((2, 2, 2),(3, 3, 3)); true",
			"STBox T([2019-09-01,2019-09-02]); STBox T([2019-09-01,2019-09-03]); false",
			"STBox T([2019-09-01,2019-09-02]); STBox T([2019-09-02,2019-09-03]); true",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); STBox XT(((1, 1),(3, 3)),[2019-09-01,2019-09-03]); false",
			"STBox XT(((1, 1),(2, 2)),[2019-09-01,2019-09-02]); STBox XT(((2, 2),(3, 3)),[2019-09-02,2019-09-03]); true",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); STBox ZT(((1, 1, 1),(3, 3, 3)),[2019-09-01,2019-09-03]); false",
			"STBox ZT(((1, 1, 1),(2, 2, 2)),[2019-09-01,2019-09-02]); STBox ZT(((1, 1, 1),(3, 3, 3)),[2019-09-01,2019-09-03]); false",
	}, delimiter = ';')
	public void testAdjacent(String stbox, String stbox2, String expected) throws SQLException {
		STBox stb = STBox.fromText(stbox);
		STBox stb2 = STBox.fromText(stbox2);
		boolean res;
		if(Objects.equals(expected, "false")){
			res= false;
		}
		else{
			res= true;
		}
		assertEquals(stb.adjacent(stb2),res);
	}


	@org.junit.jupiter.api.Test
	public void testQuadSplitFlat() {
		assertEquals(4, STBox.fromText("STBOX X((0,0),(4,4))").quadSplit().size());
	}
}
