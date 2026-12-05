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

package types.basic.tbool;

import jnr.ffi.Memory;
import jnr.ffi.Pointer;
import jnr.ffi.Runtime;
import jnr.ffi.annotations.In;
import org.locationtech.jts.io.ParseException;
import types.collections.base.Set;
import types.collections.number.FloatSet;
import types.collections.time.tstzset;
import types.collections.time.tstzspan;
import types.collections.time.Time;
import types.collections.time.tstzspanset;
import types.temporal.*;
import functions.GeneratedFunctions;
import utils.ConversionUtils;

import java.time.LocalDateTime;


/**
 * Class that represents the MobilityDB type TBool used for {@link TBoolInst}, {@link TBoolSeq} and {@link TBoolSeqSet}
 *
 * @author ARIJIT SAMAL
 */
public interface TBool {
    String customType = "Boolean";
    Pointer getBoolInner();
    String getCustomType();
    TemporalType getTemporalType();


    /* ------------------------- Constructors ---------------------------------- */


    /**
     * Create a temporal Boolean from a Boolean value and the time frame of
     *         another temporal object.
     *
     *  <p>
     *
     *         MEOS Functions:
     *             <li>tbool_from_base_temp</li>
     *
     * @param value Boolean value.
     * @param base Temporal object to use as time frame.
     * @return A new :class:`TBool` object.
     */
    default TBool from_base_temporal(boolean value, Temporal base){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tbool_from_base_temp(value, base.getInner()),customType,base.getTemporalType());
    }

    /**
     * Create a temporal boolean from a boolean value and a time object.
     *
     *  <p>
     *         MEOS Functions:
     *         <ul>
     *             <li>tboolinst_make</li>
     *             <li>tboolseq_from_base_timestampset</li>
     *             <li>tboolseq_from_base_period</li>
     *             <li>tboolseqset_from_base_periodset</li>
     *         </ul>
     *
     * @param value Boolean value.
     * @param base Time object to use as temporal dimension.
     * @return A new temporal boolean.
     */
    static Temporal from_base_time(boolean value, Time base){
        if (base instanceof tstzspanset){
            return new TBoolSeq(GeneratedFunctions.tboolseqset_from_base_tstzspanset(value,((tstzspanset) base).get_inner()));

        } else if (base instanceof tstzset) {
            return new TBoolSeq(GeneratedFunctions.tboolseq_from_base_tstzset(value,((tstzset) base).get_inner()));

        } else if (base instanceof tstzspan) {
            return new TBoolSeqSet(GeneratedFunctions.tboolseq_from_base_tstzspan(value,((tstzspan) base).get_inner()));
        }

        return null;
    }
/**
        Returns a temporal object from a MF-JSON string.

        Args:
            mfjson: The MF-JSON string.

        Returns:
            A temporal object from a MF-JSON string.

        MEOS Functions:
            tbool_from_mfjson
*/
    static TBool from_mfjson(String mfjson){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tbool_from_mfjson(mfjson));
    }


    /* ------------------------- Output ---------------------------------- */


    /**
     * Returns the string representation of "this".
     * <p>
     *         MEOS Function:
     *             <li>temporal_out</li>
     * @return Returns the string representation of "this"
     */
    default String to_string(){
        return GeneratedFunctions.temporal_out(getBoolInner(), 0);
    }

	/**
	 * Returns the text of "this", as MobilityDB's asText writes it.
	 * <p>
	 *         MEOS Functions:
	 *             <li>temporal_out</li>
	 * @return A new {@link String} instance
	 */
	default String as_text(){
		return GeneratedFunctions.temporal_out(getBoolInner(), 0);
	}

    /**
     * Returns the string representation of "this" in WKT format.
     * <p>
     *         MEOS Function:
     *             <li>temporal_out</li>
     * @return Returns the string representation of "this"
     */
    default String as_wkt(){
        return GeneratedFunctions.temporal_out(getBoolInner(), 0);
    }


    /* ------------------------- Accessors ---------------------------------- */
/**
        Returns the unique values in `self`.

        MEOS Function:
            tbool_values
 */
    default Set<Boolean> value_set(){
        // Create a JNR-FFI runtime instance
        Runtime runtime = Runtime.getSystemRuntime();
        // Allocate memory for an integer (4 bytes) but do not set a value
        Pointer intPointer = Memory.allocate(runtime, 4);
        Pointer resPointer = GeneratedFunctions.tbool_values(this.getBoolInner(), intPointer);
        StringBuilder sb = null;
        sb.append("{");
        int count= intPointer.getInt(0);
        for (int i=0;i<count;i++){
            boolean boolRes= false;
            int res= resPointer.getInt((long) i *Integer.BYTES);
            if(res>0){
                boolRes= true;
            }
            sb.append(boolRes);
            if(i<count-1){
                sb.append(", ");
            }
        }
        sb.append("}");
        System.out.println(sb.toString());
        return new Set<Boolean>(sb.toString()) {
            @Override
            public Pointer get_inner() {
                return resPointer;
            }

            @Override
            public Pointer createInner(Pointer inner) {
                return inner;
            }

            @Override
            public Pointer createStringInner(String str) {
                return GeneratedFunctions.tbool_in(str);
            }

            @Override
            public Boolean start_element() throws ParseException {
                return GeneratedFunctions.tbool_start_value(this.get_inner());
            }

            @Override
            public Boolean end_element() throws ParseException {
                return GeneratedFunctions.tbool_end_value(this.get_inner());
            }
        };
    }

    /**
     * Returns the starting value of "this".
     *
     *         MEOS Function:
     *            <li>tbool_start_value</li>
     * @return Returns the starting value of "this".
     */
    default boolean start_value(){
        return GeneratedFunctions.tbool_start_value(getBoolInner());
    }

    /**
     * Returns the ending value of "this".
     *
     *         MEOS Function:
     *             <li>tbool_end_value</li>
     * @return Returns the ending value of "this".
     */
    default boolean end_value(){
        return GeneratedFunctions.tbool_end_value(getBoolInner());
    }

/**
        Returns the value that `self` takes at a certain moment.

        Args:
            timestamp: Timestamp to get the value at.

        Returns:
            The value at the given timestamp.

        MEOS Function:
            tbool_value_at_timestamptz
*/

default boolean value_at_timestamp(LocalDateTime ts){
    Pointer value = GeneratedFunctions.tbool_value_at_timestamptz(
            this.getBoolInner(), ConversionUtils.datetimeToTimestampTz(ts), true);
    return value.getByte(0) != 0;
}


    /* ------------------------- Ever and Always Comparisons ------------------- */


    /**
     * Returns whether "this" is always equal to "value".
     *
     * <p>
     *
     *         MEOS Function:
     *             <li>tbool_always_eq</li>
     * @param value Value to check for.
     * @return True if "this" is always equal to "value", False otherwise.
     */
    default boolean always_eq(boolean value){
        int result= GeneratedFunctions.always_eq_tbool_bool(getBoolInner(), value);
        return result > 0;
    }


    /**
     * Returns whether "this" is ever equal to "value".
     *
     * <p>
     *
     *         MEOS Function:
     *             <li>tbool_ever_eq</li>
     * @param value Value to check for.
     * @return True if "this" is ever equal to "value", False otherwise.
     */
    default boolean ever_eq(boolean value){
        int result= GeneratedFunctions.ever_eq_tbool_bool(getBoolInner(), value);
        return result > 0;
    }

    /**
     * Returns whether "this" is never equal to "value".
     *
     * <p>
     *
     *         MEOS Function:
     *             <li>tbool_ever_eq</li>
     * @param value Value to check for.
     * @return True if "this" is never equal to "value", False otherwise.
     */
    default boolean never_eq(boolean value){
        return !(this.ever_eq(value));
    }




    /* ------------------------- Temporal Comparisons -------------------------- */

    /** @deprecated Use {@link #tEqual}, the name chapter 18 gives it. */
    @Deprecated
    default TBool temporal_equal(boolean other){
    	return tEqual(other);
    }

    /**
     * Returns the temporal equality relation between "this" and "other".
     *
     *  <p>
     *         MEOS Functions:
     *         <ul>
     *             <li>teq_tbool_tbool</li>
     *             <li>teq_temporal_temporal</li>
     *         </ul>
     *
     * @param other A temporal or boolean object to compare to "this".
     * @return A {@link TBool} with the result of the temporal equality relation.
     */
    default TBool tEqual(boolean other){
        return (TBool) Factory.create_temporal(GeneratedFunctions.teq_tbool_bool(getBoolInner(),other), getCustomType(),getTemporalType());
    }




    /** @deprecated Use {@link #tNotEqual}, the name chapter 18 gives it. */
    @Deprecated
    default TBool temporal_not_equal(boolean other){
    	return tNotEqual(other);
    }

    /**
     * Returns the temporal inequality relation between "this" and "other".
     *
     *  <p>
     *         MEOS Functions:
     *         <ul>
     *             <li>teq_tbool_tbool</li>
     *             <li>teq_temporal_temporal</li>
     *         </ul>
     *
     * @param other A temporal or boolean object to compare to "this".
     * @return A {@link TBool} with the result of the temporal inequality relation.
     */
    default TBool tNotEqual(boolean other){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tne_tbool_bool(getBoolInner(),other), getCustomType(),getTemporalType());
    }


    /* ------------------------- Restrictions ---------------------------------- */


    /**
     * Returns a new temporal boolean with the values of "this" restricted to
     *         the time or value "other".
     *
     *  <p>
     *         MEOS Functions:
     *         <ul>
     *             <li>tbool_at_value</li>
     *             <li>temporal_at_timestamp</li>
     *             <li>temporal_at_timestampset</li>
     *             <li>temporal_at_period</li>
     *             <li>temporal_at_periodset</li>
     *         </ul>
     * @param other Time or value to restrict to.
     * @return A new temporal boolean.
     */
    default TBool at(boolean other){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tbool_at_value(getBoolInner(),other), getCustomType(),getTemporalType());
    }


    /**
     * Returns a new temporal boolean with the values of "this" restricted to
     *         the complement of the time or value
     *          "other".
     *
     * <p>
     *
     *         MEOS Functions:
     *         <ul>
     *             <li>tbool_minus_value</li>
     *             <li>temporal_minus_timestamp</li>
     *             <li>temporal_minus_timestampset</li>
     *             <li>temporal_minus_period</li>
     *             <li>temporal_minus_periodset</li>
     *        </ul>
     * @param other Time or value to restrict to the complement of.
     * @return A new temporal boolean.
     */
    default TBool minus(boolean other){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tbool_minus_value(getBoolInner(),other), getCustomType(),getTemporalType());
    }

    /* ------------------------- Boolean Operations ---------------------------- */


    /**
     * Returns the temporal conjunction of "this" and "other".
     *
     *  <p>
     *
     *         MEOS Functions:
     *             <li>tand_tbool_bool</li>
     *             <li>tand_tbool_tbool</li>
     *
     * @param other A temporal or boolean object to combine with "this".
     * @return A {@link TBool} with the temporal conjunction of "this" and
     *      *             "other".
     */
    default TBool temporal_and(TBool other){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tand_tbool_tbool(getBoolInner(),other.getBoolInner()), getCustomType(),getTemporalType());
    }

/**
        Returns the temporal conjunction of `this` and `other`.

        Args:
            other: A temporal or boolean object to combine with `this`.

        Returns:
            A :class:`TBool` with the temporal conjunction of `this` and `other`.

        MEOS Functions:
            tand_tbool_bool, tand_tbool_tbool
*/
    default TBool and(Object other){
        return this.temporal_and((TBool) other);
    }


    /**
     * Returns the temporal conjunction of "this" and "other".
     *
     *  <p>
     *
     *         MEOS Functions:
     *             <li>tand_tbool_bool</li>
     *             <li>tand_tbool_tbool</li>
     *
     * @param other A temporal or boolean object to combine with "this".
     * @return A {@link TBool} with the temporal conjunction of "this" and
     *      *             "other".
     */
    default TBool temporal_and_bool(boolean other){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tand_tbool_bool(getBoolInner(),other), getCustomType(),getTemporalType());
    }

    /**
     * Returns the temporal disjunction of "this" and "other".
     *
     *  <p>
     *
     *         MEOS Functions:
     *             <li>tor_tbool_bool</li>
     *             <li>tor_tbool_tbool</li>
     *
     * @param other A temporal or boolean object to combine with "this".
     * @return A {@link TBool} with the temporal disjunction of "this" and
     *      *             "other".
     */
    default TBool temporal_or(TBool other){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tor_tbool_tbool(getBoolInner(),other.getBoolInner()), getCustomType(),getTemporalType());
    }

    /**
        Returns the temporal disjunction of `this` and `other`.

        Args:
            other: A temporal or boolean object to combine with `this`.

        Returns:
            A :class:`TBool` with the temporal disjunction of `this` and `other`.

        MEOS Functions:
            tor_tbool_bool, tor_tbool_tbool
*/
    default TBool or(Object other){
        return this.temporal_or((TBool) other);
    }


    /**
     * Returns the temporal disjunction of "this" and "other".
     *
     *  <p>
     *
     *         MEOS Functions:
     *             <li>tor_tbool_bool</li>
     *             <li>tor_tbool_tbool</li>
     *
     * @param other A temporal or boolean object to combine with "this".
     * @return A {@link TBool} with the temporal disjunction of "this" and
     *      *             "other".
     */
    default TBool temporal_or_bool(boolean other){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tor_tbool_bool(getBoolInner(),other), getCustomType(),getTemporalType());
    }


    /**
     * Returns the temporal negation of "this".
     *
     * <p>
     *         MEOS Function:
     *             <li>tnot_tbool</li>
     * @return A {@link TBool} with the temporal negation of "this".
     */
    default TBool temporal_not(){
        return (TBool) Factory.create_temporal(GeneratedFunctions.tnot_tbool(getBoolInner()),getCustomType(),getTemporalType());
    }


    /**
     * Returns a period set with the periods where "this" is True.
     *
     * <p>
     *         MEOS Function:
     *             <li>tbool_when_true</li>
     * @return A {@link tstzspan} with the periods where "this" is True.
     */
    default tstzspanset when_true(){
        return new tstzspanset(GeneratedFunctions.tbool_when_true(getBoolInner()));
    }


    /**
     * Returns a period set with the periods where "this" is False.
     *
     * <p>
     *         MEOS Function:
     *             <li>tbool_when_true</li>
     * @return A {@link tstzspan} with the periods where "this" is False.
     */
    default tstzspanset when_false(){
        return new tstzspanset(GeneratedFunctions.tbool_when_true(GeneratedFunctions.tnot_tbool(getBoolInner())));
    }
/**
        Returns the temporal negation of `this`.

        Returns:
            A :class:`TBool` with the temporal negation of `this`.

        MEOS Function:
            tnot_tbool
*/
    default TBool neg(){
        return this.temporal_not();
    }

/**
        Returns the temporal negation of `self`.

        Returns:
            A :class:`TBool` with the temporal negation of `self`.

        MEOS Function:
            tnot_tbool
*/
    default TBool invert(){
       return this.temporal_not();
    }

    /**
     * Returns the value-timestamp pair of the calling TBool
     *
     * MEOS Function:
     *      temporal_out
     */
    default String asString() {
        return GeneratedFunctions.temporal_out(getBoolInner(), 0);
    }
	
}