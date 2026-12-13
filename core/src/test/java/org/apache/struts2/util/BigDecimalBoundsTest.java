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

import org.junit.Test;

import java.math.BigDecimal;
import java.math.BigInteger;

import static org.apache.struts2.util.BigDecimalBounds.exceedsMaxFractionDigits;
import static org.apache.struts2.util.BigDecimalBounds.integerDigits;
import static org.apache.struts2.util.BigDecimalBounds.parseBounded;
import static org.apache.struts2.util.BigDecimalBounds.parseBoundedBigInteger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class BigDecimalBoundsTest {

    private static final String DIGITS_340 = "1" + "0".repeat(339);
    private static final String DIGITS_341 = "1" + "0".repeat(340);
    private static final String FRACTION_340 = "0." + "0".repeat(339) + "1";
    private static final String FRACTION_341 = "0." + "0".repeat(340) + "1";

    @Test
    public void parseBoundedAcceptsMaxIntegerDigits() {
        assertThat(parseBounded(DIGITS_340)).isEqualTo(new BigDecimal(DIGITS_340));
    }

    @Test
    public void parseBoundedAcceptsDoubleMaxValue() {
        String text = new BigDecimal(Double.MAX_VALUE).toPlainString();

        assertThat(parseBounded(text)).isEqualTo(new BigDecimal(text));
    }

    @Test
    public void parseBoundedAcceptsMaxFractionDigits() {
        assertThat(parseBounded(FRACTION_340)).isEqualTo(new BigDecimal(FRACTION_340));
    }

    @Test
    public void parseBoundedAcceptsDoubleMinValue() {
        String text = Double.toString(Double.MIN_VALUE);

        assertThat(parseBounded(text)).isEqualTo(new BigDecimal(text));
    }

    @Test
    public void parseBoundedRejectsOneFractionDigitOverMax() {
        assertThatThrownBy(() -> parseBounded(FRACTION_341))
                .isInstanceOf(NumberFormatException.class)
                .hasMessage("Number has too many fraction digits: 341, the maximum is 340");
    }

    @Test
    public void parseBoundedRejectsLargeNegativeExponent() {
        assertThatThrownBy(() -> parseBounded("1E-100000"))
                .isInstanceOf(NumberFormatException.class)
                .hasMessage("Number has too many fraction digits: 100000, the maximum is 340");
    }

    @Test
    public void exceedsMaxFractionDigitsIsFalseForOtherTypes() {
        assertThat(exceedsMaxFractionDigits(1.0E-300)).isFalse();
        assertThat(exceedsMaxFractionDigits(null)).isFalse();
    }

    @Test
    public void parseBoundedRejectsOneDigitOverMax() {
        assertThatThrownBy(() -> parseBounded(DIGITS_341))
                .isInstanceOf(NumberFormatException.class)
                .hasMessage("Number has too many integer digits: 341, the maximum is 340");
    }

    @Test
    public void parseBoundedRejectsLargeExponent() {
        assertThatThrownBy(() -> parseBounded("1E100000"))
                .isInstanceOf(NumberFormatException.class)
                .hasMessageContaining("100001");
    }

    @Test
    public void parseBoundedRejectsNegativeLargeExponent() {
        assertThatThrownBy(() -> parseBounded("-1E100000"))
                .isInstanceOf(NumberFormatException.class);
    }

    @Test
    public void parseBoundedRejectsOverLongTextBeforeParsing() {
        String overLong = "1".repeat(1001);

        assertThatThrownBy(() -> parseBounded(overLong))
                .isInstanceOf(NumberFormatException.class)
                .hasMessage("Number too long: 1001 characters, the maximum is 1000");
    }

    @Test
    public void parseBoundedBigIntegerAcceptsMaxLength() {
        String maxLength = "1".repeat(1000);

        assertThat(parseBoundedBigInteger(maxLength)).isEqualTo(new BigInteger(maxLength));
    }

    @Test
    public void parseBoundedBigIntegerRejectsOverLongTextBeforeParsing() {
        String overLong = "1".repeat(1001);

        assertThatThrownBy(() -> parseBoundedBigInteger(overLong))
                .isInstanceOf(NumberFormatException.class)
                .hasMessage("Number too long: 1001 characters, the maximum is 1000");
    }

    @Test
    public void parseBoundedBigIntegerRejectsMalformedText() {
        assertThatThrownBy(() -> parseBoundedBigInteger("12.5"))
                .isInstanceOf(NumberFormatException.class);
    }

    @Test
    public void integerDigitsOfScaledValue() {
        assertThat(integerDigits(new BigDecimal("12.50"))).isEqualTo(2);
    }
}
