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

package types.basic.tfloat;

import jnr.ffi.Memory;
import jnr.ffi.Pointer;
import jnr.ffi.Runtime;
import types.basic.tbool.TBoolInst;
import types.basic.tbool.TBoolSeq;
import types.basic.tbool.TBoolSeqSet;
import types.basic.tint.TInt;
import types.basic.tnumber.TNumber;
import types.collections.number.FloatSet;
import types.collections.number.FloatSpan;
import types.collections.number.FloatSpanSet;
import types.collections.time.tstzset;
import types.collections.time.tstzspan;
import types.collections.time.Time;
import types.collections.time.tstzspanset;
import types.temporal.*;
import functions.GeneratedFunctions;
import utils.ConversionUtils;

import java.time.LocalDateTime;


/**
 * Class that represents the MobilityDB type TFloat used for {@link TFloatInst}, {@link TFloatSeq} and {@link TFloatSeqSet}
 *
 * @author ARIJIT SAMAL
 */
public interface TFloat extends TNumber {
	String customType = "Float";
	Pointer getNumberInner();
	String getCustomType();
	TemporalType getTemporalType();

	
	/* ------------------------- Constructors ---------------------------------- */


	/**
	 * Returns a new temporal float with the value "value" and the temporal
	 *         frame of "base".
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_from_base_temp</li>
	 *
	 * @param value Value of the temporal float.
	 * @param base Temporal object to get the temporal frame from.
	 * @param interp Interpolation of the temporal float.
	 * @return A new {@link Float} object.
	 */
	default TFloat from_base_temporal(float value, Temporal base, TInterpolation interp){
		return (TFloat) Factory.create_temporal(GeneratedFunctions.tfloat_from_base_temp(value,base.getInner()),getCustomType(),getTemporalType());
	}

	/**
	 * Returns a new temporal float with the value "value" and the temporal
	 *         frame of "base".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *         <ul>
	 *             <li>tfloatinst_make</li>
	 *             <li>tfloatseq_from_base_timestampset</li>
	 *             <li>tfloatseq_from_base_time</li>
	 *             <li>tfloatseqset_from_base_time</li>
	 *         </ul>
	 * @param value Value of the temporal float.
	 * @param base Time object to get the temporal frame from.
	 * @param interpolation Interpolation of the temporal float.
	 * @return A new temporal float.
	 */
	static TFloat from_base_time(float value, Time base, TInterpolation interpolation){
		if (base instanceof tstzspanset) {
			return new TFloatSeq(GeneratedFunctions.tfloatseqset_from_base_tstzspanset((double) value, ((tstzspanset) base).get_inner(), interpolation.getValue()));
		} else if (base instanceof tstzset) {
			return new TFloatSeq(GeneratedFunctions.tfloatseq_from_base_tstzset(value, ((tstzset) base).get_inner()));
		} else if (base instanceof tstzspan) {
			return new TFloatSeqSet(GeneratedFunctions.tfloatseq_from_base_tstzspan(value, ((tstzspan) base).get_inner(), interpolation.getValue()));
		}
		throw new UnsupportedOperationException("Operation not supported with type " + base.getClass());
	}

/**
        Returns a temporal object from a MF-JSON string.

        Args:
            mfjson: The MF-JSON string.

        Returns:
            A temporal object from a MF-JSON string.

        MEOS Functions:
            tfloat_from_mfjson
*/
	static TFloat from_mfjson(String mfjson){
		return (TFloat) Factory.create_temporal(GeneratedFunctions.tfloat_from_mfjson(mfjson));
	}
		


    /* ------------------------- Output ---------------------------------------- */


	/**
	 * Returns a string representation of "this".
	 *
	 * <p>
	 *         MEOS Functions:
	 *             <li>temporal_out</li>
	 * @param max_decimals
	 * @return A string representation of "this".
	 */
	default String to_string(int max_decimals){
		return GeneratedFunctions.temporal_out(getNumberInner(), max_decimals);
	}

	/**
	 * Returns the text of "this", as MobilityDB's asText writes it, the values with at most 15 decimal digits.
	 * <p>
	 *         MEOS Functions:
	 *             <li>temporal_out</li>
	 * @return A new {@link String} instance
	 */
	default String as_text(){
		return as_text(15);
	}

	/**
	 * Returns the text of "this", as MobilityDB's asText writes it, the values.
	 * <p>
	 *         MEOS Functions:
	 *             <li>temporal_out</li>
	 * @param max_decimals The maximum number of decimal digits
	 * @return A new {@link String} instance
	 */
	default String as_text(int max_decimals){
		return GeneratedFunctions.temporal_out(getNumberInner(), max_decimals);
	}

	/**
	 * Returns a string representation of "this".
	 *
	 * <p>
	 *         MEOS Functions:
	 *             <li>temporal_out</li>
	 * @param max_decimals
	 * @return A string representation of "this".
	 */
	default String as_wkt(int max_decimals){
		return GeneratedFunctions.temporal_out(getNumberInner(),max_decimals);
	}

	/* ------------------------- Conversions ---------------------------------- */


	/**
	  Returns a new temporal integer with the values of "this" floored.
	          This operation can only be performed when the interpolation is stepwise
	          or discrete.
	  <p>

	          MEOS Functions:
	              <li>tfloat_to_tint</li>

	          Raises:
	              ValueError: If the interpolation is linear.
	  @return A new temporal integer.
	 */
	default TInt to_tint(){
		return (TInt) Factory.create_temporal(GeneratedFunctions.tfloat_to_tint(getNumberInner()),"Integer",getTemporalType());
	}




	/**
	 * Returns value span of "this".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tnumber_to_span</li>
	 *
	 * @return An {@link FloatSpan} with the value span of "this".
	 */
	default FloatSpan to_floatrange(){
		return new FloatSpan(GeneratedFunctions.tnumber_to_span(getNumberInner()));
	}


    /* ------------------------- Accessors ------------------------------------- */


	/**
	 * Returns the value span of "this".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tnumber_to_span</li>
	 * @return An {@link FloatSpan} with the value span of `self`.
	 */
	default FloatSpan value_span(){
		return to_floatrange();
	}

	/**
	 * Returns the value spans of `self` taking into account gaps.
	 *
	 *         Returns:
	 *             A :class:`FloatSpanSet` with the value spans of `self`.
	 *
	 *         MEOS Functions:
	 *             tnumber_valuespans
	 * @return
	 */
	default FloatSpanSet value_spans(){
		return new FloatSpanSet(GeneratedFunctions.tnumber_valuespans(getNumberInner()));
	}

	/**
	 * Returns the start value of "this".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_start_value</li>
	 * @return A {@link Float} with the start value.
	 */
	default float start_value(){
		return (float) GeneratedFunctions.tfloat_start_value(getNumberInner());
	}

	/**
	 * Returns the end value of "this".
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_end_value</li>
	 * @return A {@link Float} with the end value.
	 */
	default float end_value(){
		return (float) GeneratedFunctions.tfloat_end_value(getNumberInner());
	}
/**
        Returns the set of values of `self`.
        Note that when the interpolation is linear, the set will contain only
        the waypoints.

        Returns:
            A :class:`set` with the values of `self`.

        MEOS Functions:
            tint_values
*/
	default FloatSet value_set(){
		Pointer countPointer = Memory.allocate(Runtime.getSystemRuntime(), Integer.BYTES);
		Pointer values = GeneratedFunctions.tfloat_values(this.getNumberInner(), countPointer);
		return new FloatSet(GeneratedFunctions.floatset_make(values, countPointer.getInt(0)));
	}

	/**
	 * Returns the minimum value of the "this".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_min_value</li>
	 * @return A {@link Float} with the minimum value.
	 */
	default float min_value(){
		return (float) GeneratedFunctions.tfloat_min_value(getNumberInner());
	}

	/**
	 * Returns the maximum value of the "this".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_max_value</li>
	 * @return A {@link Float} with the maximum value.
	 */
	default float max_value(){
		return (float) GeneratedFunctions.tfloat_max_value(getNumberInner());
	}


    /* ------------------------- Ever and Always Comparisons ------------------- */


	/** @deprecated Use {@link #aEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_equal(float value){
		return aEqual(value);
	}

	/**
	 * Returns whether the values of "this" are always equal to "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_always_eq</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are always equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean aEqual(float value){
		return GeneratedFunctions.always_eq_tfloat_float(getNumberInner(),value) > 0;
	}

	/** @deprecated Use {@link #aNotEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_not_equal(float value){
		return aNotEqual(value);
	}

	/**
	 * Returns whether the values of "this" are always not equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_ever_eq</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are always not equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean aNotEqual(float value){
		return (GeneratedFunctions.always_ne_tfloat_float(getNumberInner(),value)) > 0;
	}


	/** @deprecated Use {@link #aLessThan}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_less(float value){
		return aLessThan(value);
	}

	/**
	 * Returns whether the values of "this" are always less than "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_always_lt</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are always less than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean aLessThan(float value){
		return GeneratedFunctions.always_lt_tfloat_float(getNumberInner(),value) > 0;
	}


	/** @deprecated Use {@link #aLessEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_less_or_equal(float value){
		return aLessEqual(value);
	}

	/**
	 * Returns whether the values of "this" are always less than or equal to
	 *         "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_always_le</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are always less than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean aLessEqual(float value){
		return GeneratedFunctions.always_le_tfloat_float(getNumberInner(),value) > 0;
	}

	/** @deprecated Use {@link #aGreaterEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_greater_or_equal(float value){
		return aGreaterEqual(value);
	}

	/**
	 * Returns whether the values of "this" are always greater than or equal
	 *         to "value".
	 *
	 *   <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_ever_lt</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are always greater than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean aGreaterEqual(float value){
		return (GeneratedFunctions.always_ge_tfloat_float(getNumberInner(),value)) > 0;
	}

	/** @deprecated Use {@link #aGreaterThan}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_greater(float value){
		return aGreaterThan(value);
	}

	/**
	 * Returns whether the values of "this" are always greater than "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_ever_le</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are always greater than "value",
	 * 	 *            " `False`" otherwise.
	 */
	default boolean aGreaterThan(float value){
		return (GeneratedFunctions.always_gt_tfloat_float(getNumberInner(),value)) > 0;
	}

	/** @deprecated Use {@link #eLessThan}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_less(float value){
		return eLessThan(value);
	}

	/**
	 * Returns whether the values of `self` are ever less than "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_ever_lt</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are ever less than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean eLessThan(float value){
		return GeneratedFunctions.ever_lt_tfloat_float(getNumberInner(),value) > 0;
	}


	/** @deprecated Use {@link #eLessEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_less_or_equal(float value){
		return eLessEqual(value);
	}

	/**
	 * Returns whether the values of "this" are ever less than or equal to
	 *         "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_ever_le</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are ever less than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean eLessEqual(float value){
		return GeneratedFunctions.ever_le_tfloat_float(getNumberInner(),value) > 0;
	}


	/** @deprecated Use {@link #eEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_equal(float value){
		return eEqual(value);
	}

	/**
	 * Returns whether the values of "this" are ever equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_ever_eq</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are ever equal to "value", "False"
	 * 	 *             otherwise.
	 */
	default boolean eEqual(float value){
		return GeneratedFunctions.ever_eq_tfloat_float(getNumberInner(),value) > 0;
	}

	/** @deprecated Use {@link #eNotEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_not_equal(float value){
		return eNotEqual(value);
	}

	/**
	 * Returns whether the values of "this" are ever not equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_always_eq</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are ever not equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean eNotEqual(float value){
		return (GeneratedFunctions.ever_ne_tfloat_float(getNumberInner(),value)) > 0;
	}

	/** @deprecated Use {@link #eGreaterEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_greater_or_equal(float value){
		return eGreaterEqual(value);
	}

	/**
	 * Returns whether the values of "this" are ever greater than or equal to
	 *         "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_always_lt</li>
	 *
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are ever greater than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean eGreaterEqual(float value){
		return (GeneratedFunctions.ever_ge_tfloat_float(getNumberInner(),value)) > 0;
	}

	/** @deprecated Use {@link #eGreaterThan}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_greater(float value){
		return eGreaterThan(value);
	}

	/**
	 * Returns whether the values of "this" are ever greater than "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_always_le</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are ever greater than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean eGreaterThan(float value){
		return  (GeneratedFunctions.ever_gt_tfloat_float(getNumberInner(),value)) > 0;
	}

	/**
	 * Returns whether the values of "this" are never equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_ever_eq</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are never equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean never_equal(float value){
		return ! (this.eEqual(value));
	}


	/**
	 * Returns whether the values of "this" are never not equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_always_eq</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are never not equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean never_not_equal(float value){
		return !(this.eNotEqual(value));
	}

	/**
	 * Returns whether the values of "this" are never less than "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_ever_lt</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are never less than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean never_less(float value){
		return ! (this.eLessThan(value));
	}


	/**
	 * Returns whether the values of "this" are never less than or equal to
	 *         "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_ever_le</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are never less than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean never_less_or_equal(float value){
		return ! (eLessEqual(value));
	}

	/**
	 * Returns whether the values of "this" are never greater than or equal to
	 *         "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_always_lt</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this "are never greater than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean never_greater_or_equal(float value){
		return ! (this.eGreaterEqual(value));
	}

	/**
	 * Returns whether the values of "this" are never greater than "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tfloat_always_le</li>
	 * @param value {@link Float} to compare.
	 * @return "True" if the values of "this" are never greater than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean never_greater(float value){
		return ! (this.eGreaterThan(value));
	}


    /* ------------------------- Temporal Comparisons -------------------------- */


	/** @deprecated Use {@link #tEqual}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_equal(Number other){
		return tEqual(other);
	}

	/**
	 * Returns the temporal equality relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>teq_tfloat_float</li>
	 *             <li>teq_temporal_temporal</li>
	 * @param other An {@link Integer}, {@link Float} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tEqual(Number other){
		if ((other instanceof Float) || (other instanceof Integer)){
			return Factory.create_temporal(GeneratedFunctions.teq_tfloat_float(getNumberInner(),(float) other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}




	/** @deprecated Use {@link #tNotEqual}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_not_equal(Number other){
		return tNotEqual(other);
	}

	/**
	 * Returns the temporal not equal relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tne_tfloat_float</li>
	 *             <li>tne_temporal_temporal</li>
	 * @param other An {@link Integer}, {@link Float} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tNotEqual(Number other){
		if ((other instanceof Float) || (other instanceof Integer)){
			return Factory.create_temporal(GeneratedFunctions.tne_tfloat_float(getNumberInner(),(float) other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}





	/** @deprecated Use {@link #tLessThan}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_less(Number other){
		return tLessThan(other);
	}

	/**
	 * Returns the temporal less than relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tlt_tfloat_float</li>
	 *             <li>tlt_temporal_temporal</li>
	 * @param other An {@link Integer}, {@link Float} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tLessThan(Number other){
		if ((other instanceof Float) || (other instanceof Integer)){
			return Factory.create_temporal(GeneratedFunctions.tlt_tfloat_float(getNumberInner(),(float) other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}





	/** @deprecated Use {@link #tLessEqual}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_less_or_equal(Number other){
		return tLessEqual(other);
	}

	/**
	 *  Returns the temporal less or equal relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tle_tfloat_float</li>
	 *             <li>tle_temporal_temporal</li>
	 * @param other An {@link Integer}, {@link Float} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tLessEqual(Number other){
		if ((other instanceof Float) || (other instanceof Integer)){
			return Factory.create_temporal(GeneratedFunctions.tle_tfloat_float(getNumberInner(),(float) other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}




	/** @deprecated Use {@link #tGreaterEqual}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_greater_or_equal(Number other){
		return tGreaterEqual(other);
	}

	/**
	 *  Returns the temporal greater or equal relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tge_tfloat_float</li>
	 *             <li>tge_temporal_temporal</li>
	 * @param other An {@link Integer}, {@link Float} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tGreaterEqual(Number other){
		if ((other instanceof Float) || (other instanceof Integer)){
			return Factory.create_temporal(GeneratedFunctions.tge_tfloat_float(getNumberInner(),(float) other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}



	/** @deprecated Use {@link #tGreaterThan}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_greater(Number other){
		return tGreaterThan(other);
	}

	/**
	 *  Returns the temporal greater than relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tgt_tfloat_float</li>
	 *             <li>tgt_temporal_temporal</li>
	 * @param other An {@link Integer}, {@link Float} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tGreaterThan(Number other){
		if ((other instanceof Float) || (other instanceof Integer)){
			return Factory.create_temporal(GeneratedFunctions.tgt_tfloat_float(getNumberInner(),(float) other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}


    /* ------------------------- Restrictions ---------------------------------- */

/**
        Returns the value that `self` takes at a certain moment.

        Args:
            timestamp: The moment to get the value.

        Returns:
            A class:`float` with the value of `self` at `timestamp`.

        MEOS Functions:
            tfloat_value_at_timestamp
*/
	default float value_at_timestamp(LocalDateTime ts){
		Pointer value = GeneratedFunctions.tfloat_value_at_timestamptz(
				this.getNumberInner(), ConversionUtils.datetimeToTimestampTz(ts), true);
		return (float) value.getDouble(0);
	}
/**
        Returns the derivative of `self`.

        Returns:
            A new :class:`TFloat` instance.

        MEOS Functions:
            temporal_derivative
*/
	default TFloat derivative(){
		return (TFloat) Factory.create_temporal(GeneratedFunctions.temporal_derivative(this.getNumberInner()), getCustomType(), getTemporalType());
	}



	/* ------------------------- Transformations ---------------------------------- */


	/**
	 * Returns a copy of "this" converted from radians to degrees.
	 *
	 *  <p>
	 *         MEOS Functions:
	 *             <li>tfloat_degrees</li>
	 * @param normalize normalize: If True, the result will be normalized to the range [0, 360).
	 * @return A {@link TFloat} instance.
	 */
	default Temporal to_degrees(boolean normalize){
		return Factory.create_temporal(GeneratedFunctions.tfloat_degrees(getNumberInner(),normalize), getCustomType(),getTemporalType());

	}


	/**
	 * Returns a copy of this converted from degrees to radians.
	 *
	 * <p>
	 *         MEOS Functions:
	 *             <li>tfloat_radians</li>
	 * @return A new {@link TFloat} instance.
	 */
	default Temporal to_radians(){
		return Factory.create_temporal(GeneratedFunctions.tfloat_radians(getNumberInner()), getCustomType(),getTemporalType());

	}


	/**
	 * Returns "this" rounded to the given number of decimal digits.
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>temporal_round</li>
	 * @param max_decimals Maximum number of decimal digits.
	 * @return A new {@link TFloat} instance.
	 */
	default Temporal round(int max_decimals){
		return Factory.create_temporal(GeneratedFunctions.temporal_round(getNumberInner(),max_decimals), getCustomType(),getTemporalType());
	}
}
