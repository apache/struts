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

import java.util.function.Predicate;

/**
 * A value stack that can find a value and decide, from the value it found, whether to convert it, without
 * evaluating the expression a second time.
 *
 * @since 7.6.0
 */
public interface SelectiveConversionValueStack {

    /**
     * Finds the value of the expression, evaluating it once.
     *
     * @param expr        the expression
     * @param asType      the type to convert the value to; without a type every value is returned as found
     * @param keptAsFound tells which values are returned as they were found; every other value is converted
     *                    as {@link ValueStack#findValue(String, Class)} converts it
     * @return the value as found, or converted to the type
     */
    Object findValue(String expr, Class<?> asType, Predicate<Object> keptAsFound);
}
