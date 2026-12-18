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

import org.apache.logging.log4j.Level;
import org.apache.struts2.test.LogCapture;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import static org.assertj.core.api.Assertions.assertThat;

public class StrutsContextPathProviderTest {

    private final StrutsContextPathProvider provider = new StrutsContextPathProvider();

    @Test
    public void requestContextPathIsUsedWhenItIsAllowed() {
        assertThat(provider.getContextPath(request("/shop", "/other"))).isEqualTo("/shop");
    }

    @Test
    public void rootContextPathIsAllowed() {
        assertThat(provider.getContextPath(request("", "/other"))).isEmpty();
    }

    @Test
    public void missingContextPathIsTheRootContext() {
        assertThat(provider.getContextPath(request(null, "/other"))).isEmpty();
    }

    @Test
    public void nestedContextPathIsAllowed() {
        assertThat(provider.getContextPath(request("/app/shop-2.0_a", "/other"))).isEqualTo("/app/shop-2.0_a");
    }

    @Test
    public void deployedContextPathIsUsedWhenTheRequestOneIsNotAllowed() {
        assertThat(provider.getContextPath(request("/shop;x=1", "/shop"))).isEqualTo("/shop");
    }

    @Test
    public void onlyTheCharactersOfNamespaceNamesAreAllowedByDefault() {
        for (String other : new String[]{";", "'", "\"", "{", "}", "%", "$", " ", "\\", "\n", "?", "#", "<"}) {
            assertThat(provider.getContextPath(request("/shop" + other, "/deployed")))
                    .as("context path ending with [%s]", other)
                    .isEqualTo("/deployed");
        }
    }

    @Test
    public void configuredFallbackIsUsedBeforeTheDeployedContextPath() {
        provider.setFallbackContextPath("/app/shop");

        assertThat(provider.getContextPath(request("/shop;x=1", "/shop"))).isEqualTo("/app/shop");
    }

    @Test
    public void configuredFallbackIsNotUsedWhenTheRequestContextPathIsAllowed() {
        provider.setFallbackContextPath("/app/shop");

        assertThat(provider.getContextPath(request("/shop", "/other"))).isEqualTo("/shop");
    }

    @Test
    public void configuredFallbackLosesItsTrailingSlash() {
        provider.setFallbackContextPath("/app/shop/");
        assertThat(provider.getContextPath(request("/shop;x=1", "/shop"))).isEqualTo("/app/shop");

        provider.setFallbackContextPath("/");
        assertThat(provider.getContextPath(request("/shop;x=1", "/shop"))).isEmpty();
    }

    @Test
    public void blankFallbackIsIgnored() {
        provider.setFallbackContextPath(" ");

        assertThat(provider.getContextPath(request("/shop;x=1", "/shop"))).isEqualTo("/shop");
    }

    @Test
    public void allowedPatternIsConfigurable() {
        provider.setAllowedContextPath("[a-z/;=0-9]*");

        assertThat(provider.getContextPath(request("/shop;x=1", "/other"))).isEqualTo("/shop;x=1");
    }

    @Test
    public void warningIsLoggedOncePerRequest() {
        MockHttpServletRequest first = request("/shop;x=1", "/deployed");
        MockHttpServletRequest second = request("/shop;x=2", "/deployed");

        try (LogCapture log = new LogCapture(StrutsContextPathProvider.class)) {
            provider.getContextPath(first);
            provider.getContextPath(first);
            provider.getContextPath(second);

            assertThat(log.messages(Level.WARN)).hasSize(2);
            assertThat(log.messages(Level.WARN).get(0)).contains("[/shop;x=1]").contains("[/deployed]");
        }
    }

    @Test
    public void nothingIsLoggedForAnAllowedContextPath() {
        try (LogCapture log = new LogCapture(StrutsContextPathProvider.class)) {
            provider.getContextPath(request("/shop", "/shop"));

            assertThat(log.messages()).isEmpty();
        }
    }

    private static MockHttpServletRequest request(String requestContextPath, String deployedContextPath) {
        MockServletContext servletContext = new MockServletContext();
        servletContext.setContextPath(deployedContextPath);
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        request.setContextPath(requestContextPath);
        return request;
    }
}
