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
package org.apache.struts2.rest.handler.juneau;

import org.apache.juneau.BeanSession;
import org.apache.juneau.ClassMeta;
import org.apache.juneau.swap.StringSwap;
import org.apache.struts2.util.BigDecimalBounds;

import java.math.BigDecimal;

/**
 * Parses a {@link BigDecimal} within {@link BigDecimalBounds#MAX_NUMBER_LENGTH},
 * {@link BigDecimalBounds#MAX_INTEGER_DIGITS} and {@link BigDecimalBounds#MAX_FRACTION_DIGITS}.
 *
 * @since 7.6.0
 */
public class StrutsBoundedBigDecimalSwap extends StringSwap<BigDecimal> {

    @Override
    public BigDecimal unswap(BeanSession session, String text, ClassMeta<?> hint) {
        return BigDecimalBounds.parseBounded(text);
    }
}
