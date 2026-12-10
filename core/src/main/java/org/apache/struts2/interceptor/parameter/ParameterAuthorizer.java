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

import org.apache.struts2.ognl.ParameterMemberGuard;

import java.util.Collection;

/**
 * Service for determining whether a given parameter name is authorized for injection into a target object, based on
 * {@link StrutsParameter} annotation presence and depth.
 *
 * <p>This service extracts the authorization logic from {@link ParametersInterceptor} so that it can be reused by other
 * input channels (e.g. JSON plugin, REST plugin) that also need to enforce {@code @StrutsParameter} rules.</p>
 *
 * <p>Implementations must NOT perform OGNL ThreadAllowlist side effects — those remain specific to
 * {@link ParametersInterceptor}.</p>
 *
 * @since 7.2.0
 */
public interface ParameterAuthorizer {

    /**
     * Determines whether a parameter with the given name is authorized for injection into the given target object.
     *
     * <p>When {@code struts.parameters.requireAnnotations} is {@code false}, this method always returns {@code true}
     * for backward compatibility.</p>
     *
     * @param parameterName the parameter name (e.g. "name", "address.city", "items[0].name")
     * @param target        the object receiving the parameter value (the action, or the model for ModelDriven actions)
     * @param action        the action instance; used to detect ModelDriven exemption (when {@code target != action},
     *                      the target is the model and is exempt from annotation requirements)
     * @return {@code true} if the parameter is authorized for injection, {@code false} otherwise
     */
    boolean isAuthorized(String parameterName, Object target, Object action);

    /**
     * Same as {@link #isAuthorized(String, Object, Object)}, for a name that OGNL evaluates when it is bound, with its
     * root property and depth taken from the parsed expression ({@link ParameterPath#parse}). The OGNL binding channels
     * ({@code ParametersInterceptor}, {@code CookieInterceptor}) call this method; channels that bind values from a
     * request body describe the target with a path that is not an OGNL expression and keep calling
     * {@link #isAuthorized(String, Object, Object)}.
     * <p>The default implementation delegates to {@link #isAuthorized(String, Object, Object)} with the original name,
     * so existing implementations keep their behaviour.</p>
     *
     * @param path   the parsed parameter name; a name that does not parse to a path is passed to
     *               {@link #isAuthorized(String, Object, Object)} instead
     * @param target the object receiving the parameter value
     * @param action the action instance
     * @return {@code true} if the parameter is authorized for injection, {@code false} otherwise
     * @since 7.6.0
     */
    default boolean isPathAuthorized(ParameterPath path, Object target, Object action) {
        return isAuthorized(path.getName(), target, action);
    }

    /**
     * Resolves the target object whose annotations should be checked for authorization.
     * For {@link org.apache.struts2.ModelDriven} actions, the default implementation returns the action itself;
     * the production implementation ({@link StrutsParameterAuthorizer}) overrides this to return the model from
     * the value stack.
     *
     * <p>Callers that need both authorization checks AND the resolved target (e.g. for downstream OGNL allowlisting)
     * should call this once and reuse the result.</p>
     *
     * <p>This is a {@code default} method to preserve the interface as a functional interface (SAM) for
     * lambda-based test stubs.</p>
     *
     * @param action the action instance
     * @return the resolved target — either the action or its model
     * @since 7.2.0
     */
    default Object resolveTarget(Object action) {
        return action;
    }

    /**
     * Creates the guard that applies while OGNL binds one parameter, so that the authorization decided by
     * {@link #isAuthorized} also holds for the members OGNL actually resolves. Create a new guard per parameter: it
     * may keep state for the duration of that parameter's binding.
     *
     * <p>This is a {@code default} method to preserve the interface as a functional interface (SAM) for
     * lambda-based test stubs.</p>
     *
     * @param parameterName the parameter name about to be bound
     * @param target        the object returned by {@link #resolveTarget} for this action
     * @param action        the action instance
     * @param root          the value stack root the parameter is bound against
     * @return the guard to apply while binding this parameter; never {@code null}
     * @since 7.6.0
     */
    default ParameterMemberGuard memberGuard(String parameterName, Object target, Object action, Collection<?> root) {
        return ParameterMemberGuard.PERMIT_ALL;
    }
}
