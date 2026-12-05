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

package types.basic.tint;
import functions.GeneratedFunctions;
import jnr.ffi.Memory;
import jnr.ffi.Pointer;
import jnr.ffi.Runtime;
import jnr.ffi.annotations.In;
import types.basic.tfloat.TFloat;
import types.basic.tnumber.TNumber;
import types.collections.number.IntSpan;
import types.collections.number.IntSpanSet;
import types.collections.time.tstzset;
import types.collections.time.tstzspan;
import types.collections.time.Time;
import types.collections.time.tstzspanset;
import types.temporal.*;
import utils.ConversionUtils;
import types.collections.number.IntSet;

import java.lang.reflect.InvocationTargetException;
import java.time.LocalDateTime;


/**
 * Class that represents the MobilityDB type TInt used for {@link TIntInst}, {@link TIntSeq} and {@link TIntSeqSet}
 *
 * @author ARIJIT SAMAL
 */
public interface TInt extends TNumber {
	String customType = "Integer";
	Pointer getNumberInner();
	String getCustomType();
	TemporalType getTemporalType();



	/* ------------------------- Constructors ---------------------------------- */


	/**
	 * Returns a new temporal int with the value "value" and the temporal
	 *         frame of "base".
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_from_base_temp</li>
	 *
	 * @param value Value of the temporal float.
	 * @param base Temporal object to get the temporal frame from.
	 * @param interp Interpolation of the temporal int.
	 * @return A new {@link Float} object.
	 */
	default TInt from_base_temporal(int value, Temporal base, TInterpolation interp){
		return (TInt) Factory.create_temporal(GeneratedFunctions.tint_from_base_temp(value,base.getInner()),getCustomType(),getTemporalType());
	}

	/**
	 * Returns a new temporal int with the value "value" and the temporal
	 *         frame of "base".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *         <ul>
	 *             <li>tintinst_make</li>
	 *             <li>tintseq_from_base_tstzspanset</li>
	 *             <li>tintseq_from_base_time</li>
	 *             <li>tintseqset_from_base_time</li>
	 *         </ul>
	 * @param value Value of the temporal float.
	 * @param base Time object to get the temporal frame from.
	 * @param interpolation Interpolation of the temporal int.
	 * @return A new temporal float.
	 */
	static TInt from_base_time(int value, Object base, TInterpolation interpolation) throws InvocationTargetException, NoSuchMethodException, InstantiationException, IllegalAccessException {
		if (base instanceof LocalDateTime){
			return new TIntInst(GeneratedFunctions.tintinst_make(value, ConversionUtils.datetimeToTimestampTz((LocalDateTime) base)));
		}
		if (base instanceof tstzspanset) {
			return new TIntSeqSet(GeneratedFunctions.tintseqset_from_base_tstzspanset(value, ((tstzspanset) base).get_inner()));
		} else if (base instanceof tstzset) {
			return new TIntSeq(GeneratedFunctions.tintseq_from_base_tstzset(value, ((tstzset) base).get_inner()));
		} else if (base instanceof tstzspan) {
			tstzspanset ss= new tstzspanset(((tstzspan) base).to_spanset(tstzspanset.class).get_inner());
			return new TIntSeq(GeneratedFunctions.tintseqset_from_base_tstzspanset(value, ss.get_inner()));
		}
		throw new UnsupportedOperationException("Operation not supported with type " + base.getClass());
	}

/*
        Returns a temporal object from a MF-JSON string.

        Args:
            mfjson: The MF-JSON string.

        Returns:
            A temporal object from a MF-JSON string.

        MEOS Functions:
            tint_from_mfjson
*/

	static TInt from_mfjson(String mfjson){
		return (TInt) Factory.create_temporal(GeneratedFunctions.tint_from_mfjson(mfjson));
	}


    /* ------------------------- Output ---------------------------------------- */


	/**
	 * Returns a string representation of "this".
	 *
	 * <p>
	 *         MEOS Functions:
	 *             <li>temporal_out</li>
	 * @return A string representation of "this".
	 */
	default String to_string(){
		return GeneratedFunctions.temporal_out(getNumberInner(), 0);
	}

	/**
	 * Returns the text of "this", as MobilityDB's asText writes it.
	 * <p>
	 *         MEOS Functions:
	 *             <li>temporal_out</li>
	 * @return A new {@link String} instance
	 */
	default String as_text(){
		return GeneratedFunctions.temporal_out(getNumberInner(), 0);
	}

	/**
	 * Returns a string representation of "this".
	 *
	 * <p>
	 *         MEOS Functions:
	 *             <li>temporal_out</li>
	 * @return A string representation of "this".
	 */
	default String as_wkt(){
		return GeneratedFunctions.temporal_out(getNumberInner(), 0);
	}


	/* ------------------------- Conversions ---------------------------------- */


	/**
	 * Returns a new temporal float with the values of "this" floored.
	 *         This operation can only be performed when the interpolation is stepwise
	 *         or discrete.
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_to_tfloat</li>
	 *
	 *         Raises:
	 *             ValueError: If the interpolation is linear.
	 * @return A new temporal float.
	 */
	default TFloat to_tfloat(){
		return (TFloat) Factory.create_temporal(GeneratedFunctions.tint_to_tfloat(getNumberInner()),"Float",getTemporalType());
	}




	/**
	 * Returns value span of "this".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tnumber_to_span</li>
	 *
	 * @return An {@link IntSpan} with the value span of "this".
	 */
	default IntSpan to_intspan(){
		return new IntSpan(GeneratedFunctions.tnumber_to_span(getNumberInner()));
	}


    /* ------------------------- Accessors ------------------------------------- */


	/**
	 * Returns the value span of "this".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tnumber_to_span</li>
	 * @return An {@link IntSpan} with the value span of `self`.
	 */
	default IntSpan value_span(){
		return to_intspan();
	}

	/**
	 * Returns the value spans of "this" taking into account gaps.
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tnumber_valuespans</li>
	 * @return A {@link IntSpanSet} with the value spans of "this".
	 */
	default IntSpanSet value_spans(){
		return new IntSpanSet(GeneratedFunctions.tnumber_valuespans(getNumberInner()));
	}

	/**
	 * Returns the start value of "this".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_start_value</li>
	 * @return A {@link Integer} with the start value.
	 */
	default int start_value(){
		return GeneratedFunctions.tint_start_value(getNumberInner());
	}

	/**
	 * Returns the end value of "this".
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_end_value</li>
	 * @return A {@link Integer} with the end value.
	 */
	default int end_value(){
		return GeneratedFunctions.tint_end_value(getNumberInner());
	}

/**
 * Returns the set of values of `self`.
 * <br>
 *         Returns:
 *             A :class:`set` with the values of `self`.
 * <p>
 *         MEOS Functions:
 *             <li>tint_values</li>
 *  @return A {@link IntSet}.
 */
	default IntSet value_set(){
		// Create a JNR-FFI runtime instance
		Runtime runtime = Runtime.getSystemRuntime();
		// Allocate memory for an integer (4 bytes) but do not set a value
		Pointer intPointer = Memory.allocate(runtime, 4);
		Pointer res= GeneratedFunctions.tint_values(this.getNumberInner(), intPointer);
		int count= intPointer.getInt(0);
		StringBuilder sb = new StringBuilder();
		sb.append("{");
		for(int i=0;i<count;i++){
			int num = res.getInt((long) i *Integer.BYTES);
			sb.append(num);
			if(i<count-1){
				sb.append(",");
			}
		}
		sb.append("}");
        return new IntSet(sb.toString());
	}

	/**
	 * Returns the minimum value of the "this".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_min_value</li>
	 * @return A {@link Integer} with the minimum value.
	 */
	default int min_value(){
		return GeneratedFunctions.tint_min_value(getNumberInner());
	}

	/**
	 * Returns the maximum value of the "this".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_max_value</li>
	 * @return A {@link Integer} with the maximum value.
	 */
	default int max_value(){
		return GeneratedFunctions.tint_max_value(getNumberInner());
	}

/*
        Returns the value that `self` takes at a certain moment.

        Args:
            timestamp: The moment to get the value.

        Returns:
            An :class:`int` with the value of `self` at `timestamp`.

        MEOS Functions:
            tint_value_at_timestamp
*/

	default int value_at_timestamp(LocalDateTime timestamp){
		Pointer value = GeneratedFunctions.tint_value_at_timestamptz(
				this.getNumberInner(), ConversionUtils.datetimeToTimestampTz(timestamp), true);
		return value.getInt(0);
	}

    /* ------------------------- Ever and Always Comparisons ------------------- */


	/** @deprecated Use {@link #aEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_equal(int value){
		return aEqual(value);
	}

	/**
	 * Returns whether the values of "this" are always equal to "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_always_eq</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are always equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean aEqual(int value){
		return GeneratedFunctions.always_eq_tint_int(getNumberInner(),value) > 0;
	}

	/** @deprecated Use {@link #aNotEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_not_equal(int value){
		return aNotEqual(value);
	}

	/**
	 * Returns whether the values of "this" are always not equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_ever_eq</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are always not equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean aNotEqual(int value){
		return (GeneratedFunctions.ever_ne_tint_int(getNumberInner(),value)) > 0;
	}


	/** @deprecated Use {@link #aLessThan}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_less(int value){
		return aLessThan(value);
	}

	/**
	 * Returns whether the values of "this" are always less than "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_always_lt</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are always less than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean aLessThan(int value){
		return GeneratedFunctions.always_lt_tint_int(getNumberInner(),value) > 0;
	}


	/** @deprecated Use {@link #aLessEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_less_or_equal(int value){
		return aLessEqual(value);
	}

	/**
	 * Returns whether the values of "this" are always less than or equal to
	 *         "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_always_le</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are always less than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean aLessEqual(int value){
		return GeneratedFunctions.always_le_tint_int(getNumberInner(),value) > 0;
	}

	/** @deprecated Use {@link #aGreaterEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_greater_or_equal(int value){
		return aGreaterEqual(value);
	}

	/**
	 * Returns whether the values of "this" are always greater than or equal
	 *         to "value".
	 *
	 *   <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_ever_lt</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are always greater than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean aGreaterEqual(int value){
		return (GeneratedFunctions.ever_lt_tint_int(getNumberInner(),value)) > 0;
	}

	/** @deprecated Use {@link #aGreaterThan}, the name chapter 18 gives it. */
	@Deprecated
	default boolean always_greater(int value){
		return aGreaterThan(value);
	}

	/**
	 * Returns whether the values of "this" are always greater than "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_ever_le</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are always greater than "value",
	 * 	 *            " `False`" otherwise.
	 */
	default boolean aGreaterThan(int value){
		return (GeneratedFunctions.always_gt_tint_int(getNumberInner(),value)) > 0;
	}

	/** @deprecated Use {@link #eLessThan}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_less(int value){
		return eLessThan(value);
	}

	/**
	 * Returns whether the values of `self` are ever less than "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_ever_lt</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are ever less than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean eLessThan(int value){
		return GeneratedFunctions.ever_lt_tint_int(getNumberInner(),value) > 0;
	}


	/** @deprecated Use {@link #eLessEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_less_or_equal(int value){
		return eLessEqual(value);
	}

	/**
	 * Returns whether the values of "this" are ever less than or equal to
	 *         "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_ever_le</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are ever less than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean eLessEqual(int value){
		return GeneratedFunctions.ever_le_tint_int(getNumberInner(),value) > 0;
	}


	/** @deprecated Use {@link #eEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_equal(int value){
		return eEqual(value);
	}

	/**
	 * Returns whether the values of "this" are ever equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_ever_eq</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are ever equal to "value", "False"
	 * 	 *             otherwise.
	 */
	default boolean eEqual(int value){
		return GeneratedFunctions.ever_eq_tint_int(getNumberInner(),value) > 0;
	}

	/** @deprecated Use {@link #eNotEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_not_equal(int value){
		return eNotEqual(value);
	}

	/**
	 * Returns whether the values of "this" are ever not equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_always_eq</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are ever not equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean eNotEqual(int value){
		return (GeneratedFunctions.ever_ne_tint_int(getNumberInner(),value)) > 0;
	}

	/** @deprecated Use {@link #eGreaterEqual}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_greater_or_equal(int value){
		return eGreaterEqual(value);
	}

	/**
	 * Returns whether the values of "this" are ever greater than or equal to
	 *         "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_always_lt</li>
	 *
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are ever greater than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean eGreaterEqual(int value){
		return (GeneratedFunctions.ever_ge_tint_int(getNumberInner(),value)) > 0;
	}

	/** @deprecated Use {@link #eGreaterThan}, the name chapter 18 gives it. */
	@Deprecated
	default boolean ever_greater(int value){
		return eGreaterThan(value);
	}

	/**
	 * Returns whether the values of "this" are ever greater than "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_always_le</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are ever greater than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean eGreaterThan(int value){
		return (GeneratedFunctions.ever_gt_tint_int(getNumberInner(),value)) > 0;
	}

	/**
	 * Returns whether the values of "this" are never equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_ever_eq</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are never equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean never_equal(int value){
		return ! (this.eEqual(value));
	}


	/**
	 * Returns whether the values of "this" are never not equal to "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_always_eq</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are never not equal to "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean never_not_equal(int value){
		return ! (this.eEqual(value));
	}

	/**
	 * Returns whether the values of "this" are never less than "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_ever_lt</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are never less than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean never_less(int value){
		return ! (this.eLessThan(value));
	}


	/**
	 * Returns whether the values of "this" are never less than or equal to
	 *         "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_ever_le</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are never less than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean never_less_or_equal(int value){
		return ! (this.eLessEqual(value));
	}

	/**
	 * Returns whether the values of "this" are never greater than or equal to
	 *         "value".
	 *
	 * <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_always_lt</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this "are never greater than or equal to
	 * 	 *             "value", "False" otherwise.
	 */
	default boolean never_greater_or_equal(int value){
		return !(this.eGreaterEqual(value));
	}

	/**
	 * Returns whether the values of "this" are never greater than "value".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tint_always_le</li>
	 * @param value {@link Integer} to compare.
	 * @return "True" if the values of "this" are never greater than "value",
	 * 	 *             "False" otherwise.
	 */
	default boolean never_greater(int value){
		return !(this.eGreaterThan(value));
	}


    /* ------------------------- Temporal Comparisons -------------------------- */


	/** @deprecated Use {@link #tEqual}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_equal(Object other){
		return tEqual(other);
	}

	/**
	 * Returns the temporal equality relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>teq_tint_int</li>
	 *             <li>teq_temporal_temporal</li>
	 * @param other An {@link Integer} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tEqual(Object other){
		if ((other instanceof Integer)){
			return Factory.create_temporal(GeneratedFunctions.teq_tint_int(getNumberInner(), ((Integer) other)), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}




	/** @deprecated Use {@link #tNotEqual}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_not_equal(Integer other){
		return tNotEqual(other);
	}

	/**
	 * Returns the temporal not equal relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tne_tint_int</li>
	 *             <li>tne_temporal_temporal</li>
	 * @param other An {@link Integer} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tNotEqual(Integer other){
		if ((other != null)){
			return Factory.create_temporal(GeneratedFunctions.tne_tint_int(getNumberInner(), other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}





	/** @deprecated Use {@link #tLessThan}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_less(Integer other){
		return tLessThan(other);
	}

	/**
	 * Returns the temporal less than relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tlt_tint_int</li>
	 *             <li>tlt_temporal_temporal</li>
	 * @param other An {@link Integer} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tLessThan(Integer other){
		if ((other != null)){
			return Factory.create_temporal(GeneratedFunctions.tlt_tint_int(getNumberInner(), other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}





	/** @deprecated Use {@link #tLessEqual}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_less_or_equal(Integer other){
		return tLessEqual(other);
	}

	/**
	 *  Returns the temporal less or equal relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tle_tint_int</li>
	 *             <li>tle_temporal_temporal</li>
	 * @param other An {@link Integer} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tLessEqual(Integer other){
		if ((other != null)){
			return Factory.create_temporal(GeneratedFunctions.tle_tint_int(getNumberInner(), other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}




	/** @deprecated Use {@link #tGreaterEqual}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_greater_or_equal(Integer other){
		return tGreaterEqual(other);
	}

	/**
	 *  Returns the temporal greater or equal relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tge_tint_int</li>
	 *             <li>tge_temporal_temporal</li>
	 * @param other An {@link Integer} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tGreaterEqual(Integer other){
		if ((other != null)){
			return Factory.create_temporal(GeneratedFunctions.tge_tint_int(getNumberInner(), other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}



	/** @deprecated Use {@link #tGreaterThan}, the name chapter 18 gives it. */
	@Deprecated
	default Temporal temporal_greater(Integer other){
		return tGreaterThan(other);
	}

	/**
	 *  Returns the temporal greater than relation between "this" and "other".
	 *
	 *  <p>
	 *
	 *         MEOS Functions:
	 *             <li>tgt_tint_int</li>
	 *             <li>tgt_temporal_temporal</li>
	 * @param other An {@link Integer} or temporal object to
	 * 	 *             compare to `self`.
	 * @return A {@link Temporal} with the result of the temporal equality relation.
	 */
	default Temporal tGreaterThan(Integer other){
		if ((other instanceof Integer)){
			return Factory.create_temporal(GeneratedFunctions.tgt_tint_int(getNumberInner(), other), getCustomType(),getTemporalType());
		}
		else{
			throw new UnsupportedOperationException("Parameter not supported");
		}
	}


    /* ------------------------- Restrictions ---------------------------------- */

}
