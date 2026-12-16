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
package org.apache.struts2.rest;

import org.apache.struts2.ognl.BeanInfoCacheFactory;
import org.apache.struts2.ognl.ExpressionCacheFactory;
import org.apache.struts2.ognl.OgnlGuard;
import org.apache.struts2.ognl.OgnlUtil;
import org.apache.struts2.ognl.ThreadAllowlist;

import java.beans.BeanInfo;

/**
 * An {@link OgnlUtil} built outside a container, with its own {@link ThreadAllowlist}.
 */
class StandaloneOgnlUtil extends OgnlUtil {

    @SuppressWarnings("removal")
    StandaloneOgnlUtil(ExpressionCacheFactory<String, Object> expressionCacheFactory,
                       BeanInfoCacheFactory<Class<?>, BeanInfo> beanInfoCacheFactory,
                       OgnlGuard ognlGuard) {
        super(expressionCacheFactory, beanInfoCacheFactory, ognlGuard);
        setThreadAllowlist(new ThreadAllowlist());
    }
}
