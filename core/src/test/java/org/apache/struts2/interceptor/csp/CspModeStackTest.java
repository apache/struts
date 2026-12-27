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
package org.apache.struts2.interceptor.csp;

import org.apache.struts2.ActionContext;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.dispatcher.HttpParameters;
import org.apache.struts2.dispatcher.SessionMap;
import org.apache.struts2.mock.MockActionInvocation;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Map;

import static org.apache.struts2.interceptor.csp.CspSettings.CSP_ENFORCE_HEADER;
import static org.apache.struts2.interceptor.csp.CspSettings.CSP_REPORT_HEADER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class CspModeStackTest extends StrutsJUnit4InternalTestCase {

    private static final String CONFIG = "struts-default.xml,struts-csp-mode.xml";

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    public void policyIsOnlyReportedByDefault() throws Exception {
        initDispatcher(Map.of("config", CONFIG));

        execute("plain");

        assertPolicyIsOnlyReported();
    }

    @Test
    public void enforceSendsTheEnforcingHeader() throws Exception {
        initDispatcherWithMode("enforce");

        execute("plain");

        assertPolicyIsEnforced();
    }

    @Test
    public void disabledSendsNoHeader() throws Exception {
        initDispatcherWithMode("disabled");

        execute("plain");

        assertNoPolicy();
    }

    @Test
    public void reportingStackWinsOverEnforce() throws Exception {
        initDispatcherWithMode("enforce");

        execute("reporting");

        assertPolicyIsOnlyReported();
    }

    @Test
    public void enforcingStackWinsOverDisabled() throws Exception {
        initDispatcherWithMode("disabled");

        execute("enforcing");

        assertPolicyIsEnforced();
    }

    @Test
    public void switchedOffStackWinsOverEnforce() throws Exception {
        initDispatcherWithMode("enforce");

        execute("switchedOff");

        assertNoPolicy();
    }

    @Test
    public void switchedOnStackWinsOverDisabled() throws Exception {
        initDispatcherWithMode("disabled");

        execute("switchedOn");

        assertPolicyIsOnlyReported();
    }

    @Test
    public void switchedOnStackKeepsEnforce() throws Exception {
        initDispatcherWithMode("enforce");

        execute("switchedOn");

        assertPolicyIsEnforced();
    }

    @Test
    public void interceptorConfiguredBeforeInjectionKeepsEnforcing() throws Exception {
        initDispatcher(Map.of("config", CONFIG));
        CspInterceptor interceptor = new CspInterceptor();
        interceptor.setEnforcingMode(true);
        container.inject(interceptor);
        MockActionInvocation invocation = new MockActionInvocation();
        invocation.setInvocationContext(createContext().withContainer(container));

        interceptor.intercept(invocation);

        assertPolicyIsEnforced();
    }

    @Test
    public void unknownModeStopsStartup() {
        assertThatThrownBy(() -> initDispatcherWithMode("enforced"))
                .hasStackTraceContaining("CSP mode [enforced] is not one of: report, enforce, disabled");
    }

    private void initDispatcherWithMode(String mode) {
        initDispatcher(Map.of("config", CONFIG, StrutsConstants.STRUTS_CSP_MODE, mode));
    }

    private void execute(String action) throws Exception {
        actionProxyFactory.createActionProxy("", action, null, createContext().getContextMap(), false, true).execute();
    }

    private ActionContext createContext() {
        request.getSession(true);
        return ActionContext.of()
                .withSession(new SessionMap(request))
                .withParameters(HttpParameters.create().build())
                .withServletRequest(request)
                .withServletResponse(response);
    }

    private void assertPolicyIsEnforced() {
        assertThat(response.getHeader(CSP_ENFORCE_HEADER)).contains("script-src 'nonce-");
        assertThat(response.getHeader(CSP_REPORT_HEADER)).isNull();
    }

    private void assertPolicyIsOnlyReported() {
        assertThat(response.getHeader(CSP_REPORT_HEADER)).contains("script-src 'nonce-");
        assertThat(response.getHeader(CSP_ENFORCE_HEADER)).isNull();
    }

    private void assertNoPolicy() {
        assertThat(response.getHeader(CSP_REPORT_HEADER)).isNull();
        assertThat(response.getHeader(CSP_ENFORCE_HEADER)).isNull();
    }
}
