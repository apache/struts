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
package org.apache.struts2.conversion.impl;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.conversion.TypeConversionException;
import org.apache.struts2.util.BigDecimalBounds;

import java.lang.reflect.Member;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.text.ParsePosition;
import java.util.Locale;
import java.util.Map;

public class NumberConverter extends DefaultTypeConverter {

    private static final Logger LOG = LogManager.getLogger(NumberConverter.class);

    public Object convertValue(Map<String, Object> context, Object target, Member member, String propertyName, Object value, Class toType) {
        if (value instanceof String) {
            String stringValue = String.valueOf(value);

            if (stringValue.length() > BigDecimalBounds.MAX_NUMBER_LENGTH) {
                throw new TypeConversionException(BigDecimalBounds.tooLongMessage(stringValue.length()));
            }

            if (toType == BigDecimal.class) {
                Object decimal = convertToBigDecimal(context, stringValue);
                if (BigDecimalBounds.exceedsMaxIntegerDigits(decimal)) {
                    throw new TypeConversionException(BigDecimalBounds.tooManyIntegerDigitsMessage((BigDecimal) decimal));
                }
                if (BigDecimalBounds.exceedsMaxFractionDigits(decimal)) {
                    throw new TypeConversionException(BigDecimalBounds.tooManyFractionDigitsMessage((BigDecimal) decimal));
                }
                return decimal;
            } else if (toType == BigInteger.class) {
                return new BigInteger(stringValue);
            } else if (toType == Double.class || toType == double.class) {
                return convertToDouble(context, stringValue);
            } else if (toType == Float.class || toType == float.class) {
                return convertToFloat(context, stringValue);
            } else if (toType.isPrimitive()) {
                Object convertedValue = super.convertValue(context, value, toType);

                // super parsed the trimmed string as a long, so this parses too; check it before the narrowing cast
                if (!isInRange(new BigDecimal(stringValue.trim()), stringValue, toType))
                    throw new TypeConversionException("Overflow or underflow casting: \"" + stringValue + "\" into class " + convertedValue.getClass().getName());

                return convertedValue;
            } else {
                if (stringValue.isEmpty()) {
                    return null;
                }
                NumberFormat numFormat = NumberFormat.getInstance(getLocale(context));
                ParsePosition parsePos = new ParsePosition(0);
                if (isIntegerType(toType)) {
                    numFormat.setParseIntegerOnly(true);
                }
                numFormat.setGroupingUsed(true);
                Number number = numFormat.parse(stringValue, parsePos);

                if (parsePos.getIndex() != stringValue.length()) {
                    throw new TypeConversionException("Unparseable number: \"" + stringValue + "\" at position "
                        + parsePos.getIndex());
                } else {
                    if (!isInRange(number, stringValue, toType))
                        throw new TypeConversionException("Overflow or underflow casting: \"" + stringValue + "\" into class " + number.getClass().getName());

                    value = super.convertValue(context, number, toType);
                }
            }
        } else if (value instanceof Object[] objArray) {

            if (objArray.length == 1) {
                return convertValue(context, null, null, null, objArray[0], toType);
            }
        }

        // pass it through DefaultTypeConverter
        return super.convertValue(context, value, toType);
    }

    protected Object convertToBigDecimal(Map<String, Object> context, String stringValue) {
        Locale locale = getLocale(context);

        NumberFormat format = getNumberFormat(locale);
        if (format instanceof DecimalFormat) {
            ((DecimalFormat) format).setParseBigDecimal(true);
            char separator = ((DecimalFormat) format).getDecimalFormatSymbols().getGroupingSeparator();
            stringValue = normalize(stringValue, separator);
        }

        LOG.debug("Trying to convert a value {} with locale {} to BigDecimal", stringValue, locale);
        ParsePosition parsePosition = new ParsePosition(0);
        Number number = format.parse(stringValue, parsePosition);

        if (parsePosition.getIndex() != stringValue.length()) {
            throw new TypeConversionException("Unparseable number: \"" + stringValue + "\" at position " + parsePosition.getIndex());
        }

        return number;
    }

    protected Object convertToDouble(Map<String, Object> context, String stringValue) {
        Locale locale = getLocale(context);

        NumberFormat format = getNumberFormat(locale);
        if (format instanceof DecimalFormat) {
            char separator = ((DecimalFormat) format).getDecimalFormatSymbols().getGroupingSeparator();
            stringValue = normalize(stringValue, separator);
        }

        LOG.debug("Trying to convert a value {} with locale {} to Double", stringValue, locale);
        ParsePosition parsePosition = new ParsePosition(0);
        Number number = format.parse(stringValue, parsePosition);

        if (parsePosition.getIndex() != stringValue.length()) {
            throw new TypeConversionException("Unparseable number: \"" + stringValue + "\" at position " + parsePosition.getIndex());
        }

        if (!isInRange(number, stringValue, Double.class)) {
            throw new TypeConversionException("Overflow or underflow converting: \"" + stringValue + "\" into class " + number.getClass().getName());
        }

        if (number != null) {
            return number.doubleValue();
        }

        return null;
    }

    protected Object convertToFloat(Map<String, Object> context, String stringValue) {
        Locale locale = getLocale(context);

        NumberFormat format = getNumberFormat(locale);
        if (format instanceof DecimalFormat) {
            char separator = ((DecimalFormat) format).getDecimalFormatSymbols().getGroupingSeparator();
            stringValue = normalize(stringValue, separator);
        }

        LOG.debug("Trying to convert a value {} with locale {} to Float", stringValue, locale);
        ParsePosition parsePosition = new ParsePosition(0);
        Number number = format.parse(stringValue, parsePosition);

        if (parsePosition.getIndex() != stringValue.length()) {
            throw new TypeConversionException("Unparseable number: \"" + stringValue + "\" at position " + parsePosition.getIndex());
        }

        if (!isInRange(number, stringValue, Float.class)) {
            throw new TypeConversionException("Overflow or underflow converting: \"" + stringValue + "\" into class " + number.getClass().getName());
        }

        if (number != null) {
            return number.floatValue();
        }

        return null;
    }

    protected NumberFormat getNumberFormat(Locale locale) {
        NumberFormat format = NumberFormat.getNumberInstance(locale);
        format.setGroupingUsed(true);
        return format;
    }

    protected String normalize(String strValue, char separator) {
        // this is a hack as \160 isn't the same as " " (an empty space)
        if (separator == 160) {
            strValue = strValue.replaceAll(" ", String.valueOf(separator));
        }
        return strValue;
    }

    /**
     * Checks a number parsed from the input against the range of the target type, before it is narrowed to that type.
     * A {@code double} or {@code float} target accepts every value that converts to a finite value of that type, so a
     * value that rounds to {@code MAX_VALUE} is in range and one that rounds to infinity is not.
     *
     * @param value       the number parsed from the input, not yet narrowed
     * @param stringValue the input; not used for the check
     * @param toType      the target type
     * @return {@code true} if {@code value} fits {@code toType}
     */
    protected boolean isInRange(Number value, String stringValue, Class toType) {
        if (value == null) {
            return true;
        }
        if (double.class == toType || Double.class == toType) {
            return Double.isFinite(value.doubleValue());
        }
        if (float.class == toType || Float.class == toType) {
            return Float.isFinite(value.floatValue());
        }

        BigDecimal lowerBound;
        BigDecimal upperBound;

        if (byte.class == toType || Byte.class == toType) {
            lowerBound = BigDecimal.valueOf(Byte.MIN_VALUE);
            upperBound = BigDecimal.valueOf(Byte.MAX_VALUE);
        } else if (char.class == toType || Character.class == toType) {
            lowerBound = BigDecimal.valueOf(Character.MIN_VALUE);
            upperBound = BigDecimal.valueOf(Character.MAX_VALUE);
        } else if (short.class == toType || Short.class == toType) {
            lowerBound = BigDecimal.valueOf(Short.MIN_VALUE);
            upperBound = BigDecimal.valueOf(Short.MAX_VALUE);
        } else if (int.class == toType || Integer.class == toType) {
            lowerBound = BigDecimal.valueOf(Integer.MIN_VALUE);
            upperBound = BigDecimal.valueOf(Integer.MAX_VALUE);
        } else if (long.class == toType || Long.class == toType) {
            lowerBound = BigDecimal.valueOf(Long.MIN_VALUE);
            upperBound = BigDecimal.valueOf(Long.MAX_VALUE);
        } else {
            throw new IllegalArgumentException("Unexpected numeric type: " + toType.getName());
        }

        if ((value instanceof Double || value instanceof Float) && !Double.isFinite(value.doubleValue())) {
            return false;
        }
        BigDecimal bigValue = toBigDecimal(value);

        return bigValue.compareTo(lowerBound) >= 0 && bigValue.compareTo(upperBound) <= 0;
    }

    private BigDecimal toBigDecimal(Number value) {
        if (value instanceof BigDecimal bigDecimal) {
            return bigDecimal;
        }
        if (value instanceof BigInteger bigInteger) {
            return new BigDecimal(bigInteger);
        }
        if (value instanceof Double || value instanceof Float) {
            return BigDecimal.valueOf(value.doubleValue());
        }
        return BigDecimal.valueOf(value.longValue());
    }

    private boolean isIntegerType(Class type) {
        return double.class != type && float.class != type && Double.class != type && Float.class != type
                && char.class != type && Character.class != type;
    }

}
