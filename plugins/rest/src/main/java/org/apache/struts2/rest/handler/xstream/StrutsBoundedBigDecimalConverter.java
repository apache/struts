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
package org.apache.struts2.rest.handler.xstream;

import com.thoughtworks.xstream.converters.basic.BigDecimalConverter;
import org.apache.struts2.util.BigDecimalBounds;

/**
 * Converts a {@link java.math.BigDecimal} as XStream does, within {@link BigDecimalBounds#MAX_NUMBER_LENGTH},
 * {@link BigDecimalBounds#MAX_INTEGER_DIGITS} and {@link BigDecimalBounds#MAX_FRACTION_DIGITS}.
 *
 * @since 7.6.0
 */
public class StrutsBoundedBigDecimalConverter extends BigDecimalConverter {

    @Override
    public Object fromString(String str) {
        return BigDecimalBounds.parseBounded(str);
    }
}
