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

import jakarta.servlet.http.HttpServletRequest;
import org.apache.struts2.ActionContext;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.dispatcher.StrutsRequestWrapper;
import org.apache.struts2.dispatcher.mapper.ActionMapping;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A page and the actions it runs write into one response, so all their tags have to carry the nonce of its CSP header.
 */
public class CspNoncePerRequestTest extends StrutsJUnit4InternalTestCase {

    private static final Pattern HEADER_NONCE = Pattern.compile("'nonce-([^']+)'");
    private static final Pattern TAG_NONCE = Pattern.compile(" nonce=\"([^\"]+)\"");

    private final MockHttpSession session = new MockHttpSession();

    @Test
    public void nestedActionsKeepTheNonceOfThePageWithSessionSource() throws Exception {
        initDispatcher("session");

        MockHttpServletResponse page = getPage();

        assertThat(nonces(TAG_NONCE, page.getContentAsString())).hasSize(4).containsOnly(headerNonce(page));
    }

    @Test
    public void nestedActionsKeepTheNonceOfThePageWithRequestSource() throws Exception {
        initDispatcher("request");

        MockHttpServletResponse page = getPage();

        assertThat(nonces(TAG_NONCE, page.getContentAsString())).hasSize(4).containsOnly(headerNonce(page));
    }

    @Test
    public void nestedActionsKeepTheNonceOfThePageWhenTheResponseIsCommitted() throws Exception {
        initDispatcher("session");

        MockHttpServletResponse page = getPage(new MockHttpServletResponse() {
            @Override
            public void setHeader(String name, String value) {
                if (!isCommitted()) {
                    super.setHeader(name, value);
                }
            }
        });

        assertThat(page.isCommitted()).isTrue();
        assertThat(nonces(TAG_NONCE, page.getContentAsString())).hasSize(4).containsOnly(headerNonce(page));
    }

    @Test
    public void nextRequestGetsAnotherNonce() throws Exception {
        initDispatcher("session");

        assertThat(headerNonce(getPage())).isNotEqualTo(headerNonce(getPage()));
    }

    @Test
    public void nonceIsNeverTakenFromTheValueStack() {
        ActionContext.getContext().getValueStack()
                .push(Map.of("nonce", "chosen", "struts", Map.of("csp", Map.of("nonce", "chosen"))));
        HttpServletRequest request = new StrutsRequestWrapper(new MockHttpServletRequest());
        assertThat(request.getAttribute("struts.csp.nonce")).isEqualTo("chosen");
        MockHttpServletResponse response = new MockHttpServletResponse();
        DefaultCspSettings settings = new DefaultCspSettings();
        settings.setNonceSource("request");

        settings.addCspHeaders(request, response);

        assertThat(headerNonce(response)).isNotEqualTo("chosen");
    }

    private void initDispatcher(String nonceSource) {
        initDispatcher(Map.of(
                "config", "struts-default.xml,struts-csp-nested-action.xml",
                StrutsConstants.STRUTS_CSP_NONCE_SOURCE, nonceSource));
    }

    private MockHttpServletResponse getPage() throws Exception {
        return getPage(new MockHttpServletResponse());
    }

    private MockHttpServletResponse getPage(MockHttpServletResponse response) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        request.setSession(session);
        dispatcher.serviceAction(dispatcher.wrapRequest(request), response,
                new ActionMapping("page", "/csp", null, new HashMap<>()));
        return response;
    }

    private static String headerNonce(MockHttpServletResponse response) {
        return nonces(HEADER_NONCE, response.getHeader(CspSettings.CSP_REPORT_HEADER)).get(0);
    }

    private static List<String> nonces(Pattern pattern, String text) {
        return pattern.matcher(text).results().map(match -> match.group(1)).toList();
    }
}
