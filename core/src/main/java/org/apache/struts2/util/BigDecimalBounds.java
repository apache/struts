/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.struts2.util;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * Bounds the size of a {@link BigDecimal}: the number of integer digits, so the length of formatted output follows
 * the precision of the value rather than its scale, the number of fraction digits, so the cost of arithmetic on the
 * value does too, and the length of the text a value is parsed from.
 * The integer-digit bound applies when a value is converted from text as well as when it is formatted, the other two
 * when it is converted from text.
 * {@link #parseBoundedBigInteger(String)} applies the text-length bound to a {@link BigInteger}.
 *
 * @since 7.5.0
 */
public final class BigDecimalBounds {

    /**
     * Covers every {@code double} value in full - the widest is {@link Double#MAX_VALUE} at 309 integer digits.
     */
    public static final int MAX_INTEGER_DIGITS = 340;

    /**
     * Covers every {@code double} as {@link Double#toString(double)} writes it - the longest is
     * {@link Double#MIN_VALUE} at 325 fraction digits.
     *
     * @since 7.6.0
     */
    public static final int MAX_FRACTION_DIGITS = 340;

    /**
     * Longest accepted numeric text; parsing it as a {@link BigDecimal} or {@link java.math.BigInteger} is quadratic
     * in its length.
     *
     * @since 7.6.0
     */
    public static final int MAX_NUMBER_LENGTH = 1000;

    private BigDecimalBounds() {
    }

    /**
     * @return {@code true} when the value is a {@link BigDecimal} that would format to more than
     * {@link #MAX_INTEGER_DIGITS} integer digits and should be rendered with {@link BigDecimal#toString()} instead
     */
    public static boolean exceedsMaxIntegerDigits(Object value) {
        return value instanceof BigDecimal decimal && integerDigits(decimal) > MAX_INTEGER_DIGITS;
    }

    /**
     * @return {@code true} when the value is a {@link BigDecimal} with more than {@link #MAX_FRACTION_DIGITS}
     * fraction digits
     * @since 7.6.0
     */
    public static boolean exceedsMaxFractionDigits(Object value) {
        return value instanceof BigDecimal decimal && decimal.scale() > MAX_FRACTION_DIGITS;
    }

    /**
     * @return the number of digits left of the decimal point when the value is written out in full; zero or negative
     * for a value below one
     * @since 7.6.0
     */
    public static long integerDigits(BigDecimal value) {
        // long: precision - scale overflows int at the edge of the scale range
        return (long) value.precision() - value.scale();
    }

    /**
     * Parses the text as {@link BigDecimal#BigDecimal(String)} does, within {@link #MAX_NUMBER_LENGTH},
     * {@link #MAX_INTEGER_DIGITS} and {@link #MAX_FRACTION_DIGITS}.
     *
     * @throws NumberFormatException when the text is malformed, longer than {@link #MAX_NUMBER_LENGTH} or the value
     *                               has more than {@link #MAX_INTEGER_DIGITS} integer digits or more than
     *                               {@link #MAX_FRACTION_DIGITS} fraction digits
     * @since 7.6.0
     */
    public static BigDecimal parseBounded(String text) {
        if (text.length() > MAX_NUMBER_LENGTH) {
            throw new NumberFormatException(tooLongMessage(text.length()));
        }
        BigDecimal value = new BigDecimal(text);
        if (exceedsMaxIntegerDigits(value)) {
            throw new NumberFormatException(tooManyIntegerDigitsMessage(value));
        }
        if (exceedsMaxFractionDigits(value)) {
            throw new NumberFormatException(tooManyFractionDigitsMessage(value));
        }
        return value;
    }

    /**
     * Parses the text as {@link BigInteger#BigInteger(String)} does, within {@link #MAX_NUMBER_LENGTH}.
     *
     * @throws NumberFormatException when the text is malformed or longer than {@link #MAX_NUMBER_LENGTH}
     * @since 7.6.0
     */
    public static BigInteger parseBoundedBigInteger(String text) {
        if (text.length() > MAX_NUMBER_LENGTH) {
            throw new NumberFormatException(tooLongMessage(text.length()));
        }
        return new BigInteger(text);
    }

    /**
     * @since 7.6.0
     */
    public static String tooLongMessage(int length) {
        return "Number too long: " + length + " characters, the maximum is " + MAX_NUMBER_LENGTH;
    }

    /**
     * @since 7.6.0
     */
    public static String tooManyIntegerDigitsMessage(BigDecimal value) {
        return "Number has too many integer digits: " + integerDigits(value) + ", the maximum is " + MAX_INTEGER_DIGITS;
    }

    /**
     * @since 7.6.0
     */
    public static String tooManyFractionDigitsMessage(BigDecimal value) {
        return "Number has too many fraction digits: " + value.scale() + ", the maximum is " + MAX_FRACTION_DIGITS;
    }
}
