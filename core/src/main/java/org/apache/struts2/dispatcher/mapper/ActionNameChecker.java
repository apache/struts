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

import org.apache.commons.lang3.StringUtils;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsException;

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

    /**
     * @param owner what computed the name, as the start of the message, such as {@code "Chain target"}
     * @param name  an action name, may be {@code null}
     * @return the name
     * @throws StrutsException when the name is not allowed
     */
    default String requireAllowedActionName(String owner, String name) {
        if (!isAllowedActionName(name)) {
            throw new StrutsException(owner + " action name [" + StringUtils.normalizeSpace(name)
                    + "] does not match " + StrutsConstants.STRUTS_ALLOWED_ACTION_NAMES);
        }
        return name;
    }

    /**
     * @param owner     what computed the namespace, as the start of the message, such as {@code "Chain target"}
     * @param namespace a namespace, may be {@code null}
     * @return the namespace
     * @throws StrutsException when the namespace is not allowed
     */
    default String requireAllowedNamespace(String owner, String namespace) {
        if (!isAllowedNamespace(namespace)) {
            throw new StrutsException(owner + " namespace [" + StringUtils.normalizeSpace(namespace)
                    + "] does not match " + StrutsConstants.STRUTS_ALLOWED_NAMESPACE_NAMES);
        }
        return namespace;
    }
}
