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
package org.apache.struts2.ognl;

import org.apache.struts2.ActionContext;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.dispatcher.Dispatcher;
import org.apache.struts2.text.DefaultTextProvider;
import org.apache.struts2.text.TextProvider;
import org.apache.struts2.util.StrutsUtil;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.HashMap;
import java.util.Map;

/**
 * The value stack's default ({@code system}) text provider with {@code struts.allowlist.enable=true}, the shipped
 * default (WW-5891).
 */
public class DefaultTextProviderAllowlistTest extends StrutsInternalTestCase {

    private static final String KEY = "xwork.error.action.execution";
    private static final String MESSAGE = "Error during Action invocation";

    @Override
    protected Dispatcher initDispatcher(Map<String, String> params) {
        Map<String, String> withAllowlist = params == null ? new HashMap<>() : new HashMap<>(params);
        withAllowlist.put(StrutsConstants.STRUTS_ALLOWLIST_ENABLE, "true");
        return super.initDispatcher(withAllowlist);
    }

    public void testGetTextFallsThroughToSystemTextProvider() {
        ValueStack stack = container.getInstance(ValueStackFactory.class).createValueStack();
        ActionContext.of(stack.getContext()).bind();

        assertEquals(MESSAGE, stack.findValue("getText('" + KEY + "')"));
        assertEquals(MESSAGE, stack.findValue("getText('" + KEY + "', 'fallback')"));
        assertEquals("fallback", stack.findValue("getText('no.such.key', 'fallback')"));
    }

    public void testStrutsUtilGetText() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        StrutsUtil strutsUtil = new StrutsUtil(stack, new MockHttpServletRequest(), new MockHttpServletResponse());

        assertEquals(MESSAGE, strutsUtil.getText(KEY));
    }

    public void testSystemTextProviderClassIsInProviderAllowlist() {
        TextProvider systemTextProvider = container.getInstance(TextProvider.class, "system");
        assertEquals(DefaultTextProvider.class, systemTextProvider.getClass());

        assertTrue(container.getInstance(ProviderAllowlist.class).getProviderAllowlist().contains(DefaultTextProvider.class));
    }

    public void testAllowlistStillAppliesToOtherObjectsOnTheStack() {
        ValueStack stack = container.getInstance(ValueStackFactory.class).createValueStack();
        ActionContext.of(stack.getContext()).bind();
        stack.push(new NotAllowlisted());

        assertNull(stack.findValue("secret"));
        assertEquals(MESSAGE, stack.findValue("getText('" + KEY + "')"));
    }

    public static class NotAllowlisted {
        public String getSecret() {
            return "secret";
        }
    }
}
