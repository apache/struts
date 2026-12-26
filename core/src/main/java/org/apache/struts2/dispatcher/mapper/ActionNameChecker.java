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

/**
 * Checks an action name and a namespace against the patterns of
 * {@link org.apache.struts2.StrutsConstants#STRUTS_ALLOWED_ACTION_NAMES} and
 * {@link org.apache.struts2.StrutsConstants#STRUTS_ALLOWED_NAMESPACE_NAMES}.
 *
 * @since 7.6.0
 */
public interface ActionNameChecker {

    /**
     * @param name an action name, may be {@code null}
     * @return {@code true} when the whole name matches the allowed pattern, {@code false} for {@code null}
     */
    boolean isAllowedActionName(String name);

    /**
     * @param namespace a namespace, may be {@code null}
     * @return {@code true} when the whole namespace matches the allowed pattern, {@code false} for {@code null}
     */
    boolean isAllowedNamespace(String namespace);
}
