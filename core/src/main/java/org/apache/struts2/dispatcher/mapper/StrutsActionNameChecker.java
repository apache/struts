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
package org.apache.struts2.dispatcher.mapper;

import org.apache.struts2.StrutsConstants;
import org.apache.struts2.inject.Inject;

import java.util.regex.Pattern;

/**
 * Default {@link ActionNameChecker}, with the same default patterns as {@link DefaultActionMapper}.
 *
 * @since 7.6.0
 */
public class StrutsActionNameChecker implements ActionNameChecker {

    private Pattern allowedActionNames = Pattern.compile("[a-zA-Z0-9._!/\\-]*");
    private Pattern allowedNamespaceNames = Pattern.compile("[a-zA-Z0-9._/\\-]*");

    @Inject(value = StrutsConstants.STRUTS_ALLOWED_ACTION_NAMES, required = false)
    public void setAllowedActionNames(String allowedActionNames) {
        this.allowedActionNames = Pattern.compile(allowedActionNames);
    }

    @Inject(value = StrutsConstants.STRUTS_ALLOWED_NAMESPACE_NAMES, required = false)
    public void setAllowedNamespaceNames(String allowedNamespaceNames) {
        this.allowedNamespaceNames = Pattern.compile(allowedNamespaceNames);
    }

    @Override
    public boolean isAllowedActionName(String name) {
        return name != null && allowedActionNames.matcher(name).matches();
    }

    @Override
    public boolean isAllowedNamespace(String namespace) {
        return namespace != null && allowedNamespaceNames.matcher(namespace).matches();
    }
}
