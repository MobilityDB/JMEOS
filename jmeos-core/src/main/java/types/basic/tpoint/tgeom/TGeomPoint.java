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

package types.basic.tpoint.tgeom;


import functions.GeneratedFunctions;
import jnr.ffi.Memory;
import jnr.ffi.Pointer;
import jnr.ffi.Runtime;
import org.locationtech.jts.io.ParseException;
import types.basic.tbool.TBool;
import types.basic.tpoint.tgeog.TGeogPoint;
import types.basic.tpoint.tgeog.TGeogPointInst;
import types.basic.tpoint.tgeog.TGeogPointSeq;
import types.basic.tpoint.tgeog.TGeogPointSeqSet;
import types.collections.geo.GeographySet;
import types.collections.geo.GeometrySet;
import types.collections.time.tstzset;
import types.collections.time.tstzspan;
import types.collections.time.Time;
import types.collections.time.tstzspanset;
import types.temporal.Factory;
import types.temporal.TInterpolation;
import types.temporal.Temporal;
import types.basic.tpoint.TPoint;
import types.temporal.TemporalType;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;
import utils.ConversionUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Class that represents the MobilityDB type TGeomPoint used for {@link TGeomPointInst}, {@link TGeomPointSeq} and {@link TGeomPointSeqSet}
 * @author ARIJIT SAMAL
 */
public interface TGeomPoint extends TPoint {
	String customType = "Geom";
	Pointer getPointInner();
	String getCustomType();

	/**
	 * Returns the temporal point an MF-JSON string writes, of the class of its subtype.
	 * <p>
	 *         MEOS Functions:
	 *             <li>tgeompoint_from_mfjson</li>
	 * @param mfjson The MF-JSON string
	 * @return A new {@link TGeomPoint} instance
	 */
	static TGeomPoint from_mfjson(String mfjson){
		return (TGeomPoint) Factory.create_temporal(GeneratedFunctions.tgeompoint_from_mfjson(mfjson));
	}
	TemporalType getTemporalType();

    /*  ------------------------- Output ---------------------------------------- */


	/**
	 * Creates a temporal geometric point from a base geometry and the time
	 *         frame of another temporal object.
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tpoint_from_base_temp</li>
	 * @param value The base geometry.
	 * @param base The temporal object defining the time frame
	 * @return A new {@link TGeomPoint} object.
	 */
	default TGeomPoint from_base_temporal(Geometry value, Temporal base){
		return (TGeomPoint) Factory.create_temporal(GeneratedFunctions.tpoint_from_base_temp(ConversionUtils.geometry_to_gserialized(value),base.getInner()),getCustomType(),getTemporalType());
	}


	/**
	 * Creates a temporal geometric point from a base geometry and a time value.
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tpointinst_make</li>
	 *             <li>tpointseq_from_base_tstzspanset</li>
	 *             <li>tpointseq_from_base_tstzset</li>
	 *             <li>tpointseqset_from_base_tstzspan</li>
	 *
	 * @param value The base geometry.
	 * @param base The time value.
	 * @param interp  The interpolation method.
	 * @return A new {@link TGeogPoint} object.
	 */
	static TGeomPoint from_base_time(Geometry value, Time base, TInterpolation interp){
		if (base instanceof tstzset){
			return new TGeomPointSeq(GeneratedFunctions.tpointseq_from_base_tstzset(ConversionUtils.geometry_to_gserialized(value), ((tstzset) base).get_inner()));
		} else if (base instanceof tstzspan) {
			return new TGeomPointSeqSet(GeneratedFunctions.tpointseq_from_base_tstzspan(ConversionUtils.geometry_to_gserialized(value), ((tstzspan) base).get_inner(), interp.getValue()));
		} else if (base instanceof tstzspanset) {
			return new TGeomPointSeqSet(GeneratedFunctions.tpointseqset_from_base_tstzspanset(ConversionUtils.geometry_to_gserialized(value), ((tstzspanset) base).get_inner(), interp.getValue()));
		}
		else{
			throw new UnsupportedOperationException("Operation not supported with type " + base.getClass());
		}
	}



    /* ------------------------- Conversions ---------------------------------- */


	/**
	 * Returns a copy of "this" converted to geographic coordinates.
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tgeompoint_to_tgeogpoint</li>
	 * @return A new {@link TGeogPoint} object.
	 */
	default TGeogPoint to_geographic(){
		return (TGeogPoint) Factory.create_temporal(GeneratedFunctions.tgeometry_to_tgeography(getPointInner()),getCustomType(),getTemporalType());

	}

    /* ------------------------- Ever and Always Comparisons ------------------- */


	/** @deprecated Use {@link #aEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_equal(Geometry value){
		return aEqual(value);
	}

	/**
	 * Returns whether "this" is always equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tpoint_always_eq</li>
	 * @param value The geometry to compare with.
	 * @return True if "this" is always equal to "value", False otherwise.
	 */
	default boolean aEqual(Geometry value){
		return GeneratedFunctions.always_eq_tgeo_geo(getPointInner(),ConversionUtils.geometry_to_gserialized(value)) > 0;

	}

	/** @deprecated Use {@link #aNotEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_not_equal(Geometry value){
		return aNotEqual(value);
	}

	/**
	 * Returns whether "this" is always different to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tpoint_ever_eq</li>
	 * @param value The geometry to compare with.
	 * @return True if "this" is always different to "value", False otherwise.
	 */
	default boolean aNotEqual(Geometry value){
		return (GeneratedFunctions.always_ne_tgeo_geo((getPointInner()),ConversionUtils.geometry_to_gserialized(value)) > 0);
	}


	/** @deprecated Use {@link #eEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_equal(Geometry value){
		return eEqual(value);
	}

	/**
	 * Returns whether "this" is ever equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tpoint_ever_eq</li>
	 * @param value The geometry to compare with.
	 * @return True if "this" is ever equal to "value", False otherwise.
	 */
	default boolean eEqual(Geometry value){
		return  GeneratedFunctions.ever_eq_tgeo_geo(getPointInner(),ConversionUtils.geometry_to_gserialized(value)) > 0;
	}


	/** @deprecated Use {@link #eNotEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_not_equal(Geometry value){
		return eNotEqual(value);
	}

	/**
	 * Returns whether "this" is ever different to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tpoint_always_eq</li>
	 * @param value The geometry to compare with.
	 * @return True if "this" is ever different to "value", False otherwise.
	 */
	default boolean eNotEqual(Geometry value){
		return GeneratedFunctions.ever_ne_tgeo_geo(getPointInner(),ConversionUtils.geometry_to_gserialized(value)) > 0;

	}


	/**
	 * Returns whether "this" is never equal to "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tpoint_ever_eq</li>
	 * @param value The geometry to compare with.
	 * @return True if "this" is never equal to "value", False otherwise.
	 */
	default boolean never_equal(Geometry value){
		return ! (this.eEqual(value));
	}


	/**
	 * Returns whether "self" is never different to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tpoint_always_eq</li>
	 * @param value The geometry to compare with.
	 * @return True if "self" is never different to "value", False otherwise.
	 */
	default boolean never_not_equal(Geometry value){
		return !(this.eNotEqual(value));
	}


    /* ------------------------- Temporal Comparisons -------------------------- */


	/** @deprecated Use {@link #tEqual}, the name chapter 18 gives it. */
	@Deprecated
	default TBool temporal_equal(Point other){
		return tEqual(other);
	}

	/**
	 * Returns the temporal equality relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>teq_tpoint_point</li>
	 *             <li>teq_temporal_temporal</li>
	 * @param other A temporal object to compare to "this".
	 * @return A {@link TBool} with the result of the temporal equality relation.
	 */
	default TBool tEqual(Point other){
		return (TBool) Factory.create_temporal(GeneratedFunctions.teq_tgeo_geo(getPointInner(), ConversionUtils.geometry_to_gserialized(other)),getCustomType(),getTemporalType());
	}




	/** @deprecated Use {@link #tNotEqual}, the name chapter 18 gives it. */
	@Deprecated
	default TBool temporal_not_equal(Point other){
		return tNotEqual(other);
	}

	/**
	 * Returns the temporal inequality relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tne_tpoint_point</li>
	 *             <li>tne_temporal_temporal</li>
	 * @param other A temporal object to compare to "this".
	 * @return A {@link TBool} with the result of the temporal inequality relation.
	 */
	default TBool tNotEqual(Point other){
		return (TBool) Factory.create_temporal(GeneratedFunctions.tne_tgeo_geo(getPointInner(), ConversionUtils.geometry_to_gserialized(other)),getCustomType(),getTemporalType());
	}

	default GeometrySet value_set(int precision) throws ParseException {
		Pointer countPointer = Memory.allocate(Runtime.getSystemRuntime(), Integer.BYTES);
		Pointer values = GeneratedFunctions.tgeo_values(this.getPointInner(), countPointer);
		return new GeometrySet(GeneratedFunctions.set_round(
			GeneratedFunctions.geoset_make(values, countPointer.getInt(0)), precision));
	}


    /* ------------------------- Database Operations --------------------------- */

}
