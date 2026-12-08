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
package org.apache.struts2.rest.handler.jackson;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.KeyDeserializer;
import com.fasterxml.jackson.databind.deser.std.NumberDeserializers;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.apache.struts2.util.BigDecimalBounds;

import java.io.IOException;
import java.math.BigDecimal;

/**
 * Deserializes a {@link BigDecimal} as Jackson does and rejects a value with more than
 * {@link BigDecimalBounds#MAX_INTEGER_DIGITS} integer digits or more than
 * {@link BigDecimalBounds#MAX_FRACTION_DIGITS} fraction digits. Jackson's own read constraints already bound the
 * length of a number. Map keys, which Jackson reads as names, are parsed within
 * {@link BigDecimalBounds#MAX_NUMBER_LENGTH}, {@link BigDecimalBounds#MAX_INTEGER_DIGITS} and
 * {@link BigDecimalBounds#MAX_FRACTION_DIGITS}.
 *
 * @since 7.6.0
 */
public class StrutsBoundedBigDecimalDeserializer extends NumberDeserializers.BigDecimalDeserializer {

    public static SimpleModule module() {
        return new SimpleModule()
                .addDeserializer(BigDecimal.class, new StrutsBoundedBigDecimalDeserializer())
                .addKeyDeserializer(BigDecimal.class, new BoundedKeyDeserializer());
    }

    @Override
    public BigDecimal deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        BigDecimal value = super.deserialize(parser, context);
        if (BigDecimalBounds.exceedsMaxIntegerDigits(value)) {
            throw context.weirdNumberException(value, BigDecimal.class, BigDecimalBounds.tooManyIntegerDigitsMessage(value));
        }
        if (BigDecimalBounds.exceedsMaxFractionDigits(value)) {
            throw context.weirdNumberException(value, BigDecimal.class, BigDecimalBounds.tooManyFractionDigitsMessage(value));
        }
        return value;
    }

    private static final class BoundedKeyDeserializer extends KeyDeserializer {

        @Override
        public Object deserializeKey(String key, DeserializationContext context) throws IOException {
            try {
                return BigDecimalBounds.parseBounded(key);
            } catch (NumberFormatException e) {
                throw context.weirdKeyException(BigDecimal.class, key, e.getMessage());
            }
        }
    }
}
