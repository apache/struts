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
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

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

        try (CapturedWarnings log = new CapturedWarnings()) {
            provider.getContextPath(first);
            provider.getContextPath(first);
            provider.getContextPath(second);

            assertThat(log.messages).hasSize(2);
            assertThat(log.messages.get(0)).contains("[/shop;x=1]").contains("[/deployed]");
        }
    }

    @Test
    public void nothingIsLoggedForAnAllowedContextPath() {
        try (CapturedWarnings log = new CapturedWarnings()) {
            provider.getContextPath(request("/shop", "/shop"));

            assertThat(log.messages).isEmpty();
        }
    }

    private static MockHttpServletRequest request(String requestContextPath, String deployedContextPath) {
        MockServletContext servletContext = new MockServletContext();
        servletContext.setContextPath(deployedContextPath);
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        request.setContextPath(requestContextPath);
        return request;
    }

    private static class CapturedWarnings implements AutoCloseable {
        final List<String> messages = new CopyOnWriteArrayList<>();
        private final Logger logger = (Logger) LogManager.getLogger(StrutsContextPathProvider.class);
        private final AbstractAppender appender;

        CapturedWarnings() {
            appender = new AbstractAppender("StrutsContextPathProviderTest", null, null, false, Property.EMPTY_ARRAY) {
                @Override
                public void append(LogEvent event) {
                    if (event.getLevel() == Level.WARN) {
                        messages.add(event.getMessage().getFormattedMessage());
                    }
                }
            };
            appender.start();
            logger.addAppender(appender);
        }

        @Override
        public void close() {
            logger.removeAppender(appender);
            appender.stop();
        }
    }
}
