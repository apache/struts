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
package org.apache.struts2.url;

import com.opensymphony.xwork2.ActionContext;
import com.opensymphony.xwork2.config.ConfigurationException;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class ContextPathProviderSelectionTest extends StrutsJUnit4InternalTestCase {

    @Test
    public void frameworkProviderIsRegistered() {
        assertThat(container.getInstance(ContextPathProvider.class)).isInstanceOf(StrutsContextPathProvider.class);
    }

    @Test
    public void configuredSettingsReachTheFrameworkProvider() {
        Map<String, String> settings = new HashMap<>();
        settings.put(StrutsConstants.STRUTS_ALLOWED_CONTEXT_PATH, "/[a-z]+");
        settings.put(StrutsConstants.STRUTS_FALLBACK_CONTEXT_PATH, "/public/shop");
        initDispatcher(settings);
        ContextPathProvider provider = container.getInstance(ContextPathProvider.class);

        assertThat(provider.getContextPath(request("/shop"))).isEqualTo("/shop");
        assertThat(provider.getContextPath(request("/shop-2"))).isEqualTo("/public/shop");
    }

    @Test
    public void missingActionMessageNamesTheProvidedContextPath() {
        initDispatcher(Collections.singletonMap(StrutsConstants.STRUTS_FALLBACK_CONTEXT_PATH, "/public/shop"));
        ActionContext.getContext().withServletRequest(request("/shop;x=1"));

        assertThatThrownBy(() -> actionProxyFactory.createActionProxy("/unknown", "missing", null, new HashMap<>()))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("context path [/public/shop]");
    }

    private static MockHttpServletRequest request(String contextPath) {
        MockServletContext servletContext = new MockServletContext();
        servletContext.setContextPath("/deployed");
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        request.setContextPath(contextPath);
        return request;
    }
}
