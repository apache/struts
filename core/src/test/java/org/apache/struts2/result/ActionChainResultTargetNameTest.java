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
package org.apache.struts2.result;

import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.StrutsException;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.interceptor.parameter.StrutsParameter;
import org.junit.Before;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ActionChainResultTargetNameTest extends StrutsJUnit4InternalTestCase {

    private static final String NAMESPACE = "/items";

    @Override
    @Before
    public void setUp() {
        Map<String, String> params = new HashMap<>();
        params.put("config", "struts-default.xml,struts-chain-target-names.xml");
        initDispatcher(params);
        LocationRecordingResult.reset();
    }

    @Override
    protected Class<?>[] allowlistedFixtureClasses() {
        return new Class<?>[]{KindAction.class};
    }

    @Test
    public void chainsToTheWildcardActionForANameOfTheAllowedPattern() throws Exception {
        execute("source", "books");

        assertEquals("/pages/item-books.jsp", LocationRecordingResult.lastLocation());
    }

    @Test
    public void refusesAComputedNameOutsideTheAllowedPattern() {
        StrutsException refused = assertThrows(StrutsException.class, () -> execute("source", "%{1 + 1}"));

        assertTrue(refused.getMessage(), refused.getMessage().contains("struts.allowed.action.names"));
        assertNull(LocationRecordingResult.lastLocation());
    }

    @Test
    public void refusesAStaticNameOutsideTheAllowedPattern() {
        StrutsException refused = assertThrows(StrutsException.class, () -> execute("sourceWithSpace", "books"));

        assertTrue(refused.getMessage(), refused.getMessage().contains("struts.allowed.action.names"));
        assertNull(LocationRecordingResult.lastLocation());
    }

    @Test
    public void refusesAComputedNamespaceOutsideTheAllowedPattern() {
        StrutsException refused = assertThrows(StrutsException.class, () -> execute("sourceWithNamespace", "%{1 + 1}"));

        assertTrue(refused.getMessage(), refused.getMessage().contains("struts.allowed.namespace.names"));
        assertNull(LocationRecordingResult.lastLocation());
    }

    @Test
    public void chainsWhenTheComputedNamespaceIsOfTheAllowedPattern() throws Exception {
        execute("sourceWithNamespace", NAMESPACE);

        assertEquals("/pages/item-books.jsp", LocationRecordingResult.lastLocation());
    }

    @Test
    public void passesANameWithAMethodSeparatorOn() throws Exception {
        execute("sourceWithMethod", "books");

        assertEquals("/pages/item-books!input.jsp", LocationRecordingResult.lastLocation());
    }

    private void execute(String actionName, String kind) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("kind", kind);
        Map<String, Object> context = dispatcher.createContextMap(request, new MockHttpServletResponse(), null);
        ActionContext.of(context).bind();

        actionProxyFactory.createActionProxy(NAMESPACE, actionName, null, context, true, false).execute();
    }

    public static class KindAction extends ActionSupport {

        private String kind;

        public String getKind() {
            return kind;
        }

        @StrutsParameter
        public void setKind(String kind) {
            this.kind = kind;
        }
    }
}
