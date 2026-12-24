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
package org.apache.struts2.interceptor.parameter;

import org.apache.struts2.util.ValueStack;

/**
 * Binds one parameter under the {@link ParameterAuthorizer#memberGuard guard} of the authorizer, so that
 * {@link StrutsParameter} is also checked on the member OGNL actually resolves. Shared by the interceptors that bind
 * request values through a value stack.
 * <p>
 * This interface is internal. To customise the check, provide a {@link ParameterAuthorizer} with its own
 * {@link ParameterAuthorizer#memberGuard memberGuard}.
 *
 * @since 7.6.0
 */
public interface GuardedParameterBinding {

    /**
     * Runs {@code binding} exactly once. The guard applies to {@code stack} only while it runs, also when it throws.
     * Afterwards the guard is cleared, an earlier one is not restored, so do not nest bindings on one stack.
     * A stack that cannot apply the guard is reported once and the parameter is bound without it.
     *
     * @param stack         the value stack {@code binding} binds against
     * @param parameterName the parameter name about to be bound
     * @param target        the object returned by {@link ParameterAuthorizer#resolveTarget} for this action
     * @param action        the action instance
     * @param binding       binds the parameter on {@code stack}
     */
    void bind(ValueStack stack, String parameterName, Object target, Object action, Runnable binding);
}
