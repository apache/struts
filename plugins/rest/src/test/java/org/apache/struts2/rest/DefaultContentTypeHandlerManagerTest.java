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
package org.apache.struts2.rest;

import org.apache.struts2.ActionInvocation;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.inject.Container;
import org.apache.struts2.inject.Scope;
import org.apache.struts2.rest.handler.ContentTypeHandler;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class DefaultContentTypeHandlerManagerTest extends XWorkTestCase {

    public void testObtainingHandlerForRequestWithEncoding() throws Exception {
        // given
        DefaultContentTypeHandlerManager handlerManager = new DefaultContentTypeHandlerManager();
        handlerManager.setContainer(new DummyContainer("application/json;charset=UTF-8", null));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContentType("application/json;charset=UTF-8");

        // when
        ContentTypeHandler handler = handlerManager.getHandlerForRequest(request);

        // then
        assertNotNull(handler);
        assertEquals("application/json;charset=UTF-8", handler.getContentType());
    }

    public void testObtainingHandlerForRequestWithoutEncoding() throws Exception {
        // given
        DefaultContentTypeHandlerManager handlerManager = new DefaultContentTypeHandlerManager();
        handlerManager.setContainer(new DummyContainer("application/json", null));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContentType("application/json;charset=UTF-8");

        // when
        ContentTypeHandler handler = handlerManager.getHandlerForRequest(request);

        // then
        assertNotNull(handler);
        assertEquals("application/json", handler.getContentType());
    }

    public void testObtainingHandlerForRequestByExtension() throws Exception {
        // given
        DefaultContentTypeHandlerManager handlerManager = new DefaultContentTypeHandlerManager();
        handlerManager.setContainer(new DummyContainer("text/html", "json"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContentType("application/json;charset=UTF-8");
        request.setRequestURI("/index.json");

        // when
        ContentTypeHandler handler = handlerManager.getHandlerForRequest(request);

        // then
        assertNotNull(handler);
        assertEquals("text/html", handler.getContentType());
        assertEquals("json", handler.getExtension());
    }

    public void testObtainingHandlerForRequestByContentType() throws Exception {
        // given
        DefaultContentTypeHandlerManager handlerManager = new DefaultContentTypeHandlerManager();
        handlerManager.setContainer(new DummyContainer("application/json", ""));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContentType("application/json;charset=UTF-8");
        request.setRequestURI("/index");

        // when
        ContentTypeHandler handler = handlerManager.getHandlerForRequest(request);

        // then
        assertNotNull(handler);
        assertEquals("application/json", handler.getContentType());
        assertEquals("", handler.getExtension());
    }

    public void testObtainingHandlerForResponseByAcceptHeader() throws Exception {

        // given
        final DefaultContentTypeHandlerManager handlerManager = new DefaultContentTypeHandlerManager();
        handlerManager.setContainer(new DummyContainer("application/json", "json"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContentType("application/json;charset=UTF-8");
        request.addHeader("accept","application/json;charset=UTF-8");
        request.setRequestURI("/index");

        final MockHttpServletResponse response = new MockHttpServletResponse();
        response.setContentType("application/json;charset=UTF-8");

        // when
        ContentTypeHandler handler = handlerManager.getHandlerForResponse(request,response);

        // then
        assertNotNull(handler);
        assertEquals("application/json", handler.getContentType());
        assertEquals("json", handler.getExtension());
    }

    public void testObtainingHandlerForResponseByAcceptHeaderWithLeadingSpace() throws Exception {
        ContentTypeHandler handler = resolveHandlerForAcceptHeader("html", Map.of(
                "json", DummyContainer.handler("application/json", "json"),
                "html", DummyContainer.handler("text/html", "html")),
                "application/xml, application/json");

        assertNotNull(handler);
        assertEquals("application/json", handler.getContentType());
        assertEquals("json", handler.getExtension());
    }

    public void testObtainingHandlerForResponseByAcceptHeaderWithTrailingSpace() throws Exception {
        ContentTypeHandler handler = resolveHandlerForAcceptHeader("json", Map.of(
                "xml", DummyContainer.handler("application/xml", "xml"),
                "json", DummyContainer.handler("application/json", "json")),
                "application/xml , application/json");

        assertNotNull(handler);
        assertEquals("application/xml", handler.getContentType());
        assertEquals("xml", handler.getExtension());
    }

    public void testObtainingHandlerForResponseByAcceptHeaderWithSpacesAndParameters() throws Exception {
        ContentTypeHandler handler = resolveHandlerForAcceptHeader("html", Map.of(
                "json", DummyContainer.handler("application/json", "json"),
                "html", DummyContainer.handler("text/html", "html")),
                "application/xml, application/json ; charset=UTF-8");

        assertNotNull(handler);
        assertEquals("application/json", handler.getContentType());
        assertEquals("json", handler.getExtension());
    }

    public void testObtainingHandlerForResponseByAcceptHeaderWithoutSpaces() throws Exception {
        ContentTypeHandler handler = resolveHandlerForAcceptHeader("html", Map.of(
                "json", DummyContainer.handler("application/json", "json"),
                "html", DummyContainer.handler("text/html", "html")),
                "application/xml,application/json");

        assertNotNull(handler);
        assertEquals("application/json", handler.getContentType());
        assertEquals("json", handler.getExtension());
    }

    public void testObtainingHandlerForResponseByAcceptHeaderWithEmptyAndWhitespaceTokens() throws Exception {
        Map<String, ContentTypeHandler> handlers = Map.of(
                "json", DummyContainer.handler("application/json", "json"),
                "html", DummyContainer.handler("text/html", "html"));

        ContentTypeHandler matched = resolveHandlerForAcceptHeader("html", handlers, " , , application/json");
        assertNotNull(matched);
        assertEquals("application/json", matched.getContentType());
        assertEquals("json", matched.getExtension());

        ContentTypeHandler fallback = resolveHandlerForAcceptHeader("html", handlers, "   ");
        assertNotNull(fallback);
        assertEquals("text/html", fallback.getContentType());
        assertEquals("html", fallback.getExtension());
    }

    private ContentTypeHandler resolveHandlerForAcceptHeader(
            String defaultExtension, Map<String, ContentTypeHandler> handlers, String acceptHeader) {
        final DefaultContentTypeHandlerManager handlerManager = new DefaultContentTypeHandlerManager();
        handlerManager.setDefaultExtension(defaultExtension);
        handlerManager.setContainer(new DummyContainer(handlers));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("accept", acceptHeader);
        request.setRequestURI("/index");

        return handlerManager.getHandlerForResponse(request, new MockHttpServletResponse());
    }

}

class DummyContainer implements Container {

    private final Map<String, ContentTypeHandler> handlers;

    DummyContainer(final String contentType, final String extension) {
        this(Map.of("handler", handler(contentType, extension)));
    }

    DummyContainer(final Map<String, ContentTypeHandler> handlers) {
        this.handlers = handlers;
    }

    static ContentTypeHandler handler(final String contentType, final String extension) {
        return new ContentTypeHandler() {

            public void toObject(ActionInvocation invocation, Reader in, Object target) throws IOException {
            }

            public String fromObject(ActionInvocation invocation, Object obj, String resultCode, Writer stream) throws IOException {
                return null;
            }

            public String getContentType() {
                return contentType;
            }

            public String getExtension() {
                return extension;
            }
        };
    }

    public void inject(Object o) {

    }

    public <T> T inject(Class<T> implementation) {
        return null;
    }

    public <T> T getInstance(Class<T> type, String name) {
        if (name.startsWith(DefaultContentTypeHandlerManager.STRUTS_REST_HANDLER_OVERRIDE_PREFIX)) {
            return null;
        }
        return (T) handlers.get(name);
    }

    public <T> T getInstance(Class<T> type) {
        return null;
    }

    public Set<String> getInstanceNames(Class<?> type) {
        return new HashSet<>(handlers.keySet());
    }

    public void setScopeStrategy(Scope.Strategy scopeStrategy) {

    }

    public void removeScopeStrategy() {

    }

    @Override
    public void destroy() {
        // no-op in test mock
    }
}
