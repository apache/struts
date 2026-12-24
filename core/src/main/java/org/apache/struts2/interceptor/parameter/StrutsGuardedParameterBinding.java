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

import org.apache.commons.lang3.BooleanUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.ognl.ParameterMemberGuard;
import org.apache.struts2.util.MemberAccessValueStack;
import org.apache.struts2.util.ValueStack;

import static org.apache.struts2.util.DebugUtils.logWarningForFirstOccurrence;

/**
 * Default implementation, controlled by
 * {@link StrutsConstants#STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS_RESOLVED_MEMBER}.
 *
 * @since 7.6.0
 */
public class StrutsGuardedParameterBinding implements GuardedParameterBinding {

    private static final Logger LOG = LogManager.getLogger(StrutsGuardedParameterBinding.class);

    private ParameterAuthorizer parameterAuthorizer;
    private boolean enforceOnResolvedMember = false;

    @Inject
    public void setParameterAuthorizer(ParameterAuthorizer parameterAuthorizer) {
        this.parameterAuthorizer = parameterAuthorizer;
    }

    @Inject(value = StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS_RESOLVED_MEMBER, required = false)
    public void setEnforceOnResolvedMember(String enforceOnResolvedMember) {
        this.enforceOnResolvedMember = BooleanUtils.toBoolean(enforceOnResolvedMember);
    }

    @Override
    public void bind(ValueStack stack, String parameterName, Object target, Object action, Runnable binding) {
        ParameterMemberGuard guard = enforceOnResolvedMember
                ? parameterAuthorizer.memberGuard(parameterName, target, action, stack.getRoot())
                : ParameterMemberGuard.PERMIT_ALL;
        if (guard == ParameterMemberGuard.PERMIT_ALL) {
            binding.run();
        } else if (stack instanceof MemberAccessValueStack guardedStack && guardedStack.useParameterMemberGuard(guard)) {
            try {
                binding.run();
            } finally {
                guardedStack.useParameterMemberGuard(null);
            }
        } else {
            logWarningForFirstOccurrence("strutsParameterMemberGuard", LOG,
                    "[{}] is enabled, but value stack [{}] cannot apply the parameter member guard, so parameters are bound without it",
                    StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS_RESOLVED_MEMBER, stack.getClass().getName());
            binding.run();
        }
    }
}
