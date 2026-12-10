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
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.text.DefaultTextProvider;
import org.apache.struts2.text.ReadOnlyTextProvider;
import org.apache.struts2.text.TextProvider;
import org.apache.struts2.util.StrutsUtil;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The value stack's fallback to the {@code system} text provider with {@code struts.allowlist.enable=true}, the
 * shipped default (WW-5891).
 */
public class DefaultTextProviderAllowlistTest extends StrutsJUnit4InternalTestCase {

    private static final String KEY = "xwork.error.action.execution";
    private static final String MESSAGE = "Error during Action invocation";

    @Test
    public void getTextFallsThroughToSystemTextProvider() {
        ValueStack stack = newStack();

        assertThat(stack.findValue("getText('" + KEY + "')")).isEqualTo(MESSAGE);
        assertThat(stack.findValue("getText('" + KEY + "', 'fallback')")).isEqualTo(MESSAGE);
        assertThat(stack.findValue("getText('no.such.key', 'fallback')")).isEqualTo("fallback");
        assertThat(stack.findValue("hasKey('" + KEY + "')")).isEqualTo(Boolean.TRUE);
    }

    @Test
    public void strutsUtilGetText() {
        ValueStack stack = newStack();
        StrutsUtil strutsUtil = new StrutsUtil(stack, new MockHttpServletRequest(), new MockHttpServletResponse());

        assertThat(strutsUtil.getText(KEY)).isEqualTo(MESSAGE);
    }

    @Test
    public void onlyTheReadOnlyWrapperIsAllowlisted() {
        assertThat(container.getInstance(TextProvider.class, "system")).isInstanceOf(DefaultTextProvider.class);
        assertThat(newStack().getRoot().get(0)).isInstanceOf(ReadOnlyTextProvider.class);

        assertThat(container.getInstance(ProviderAllowlist.class).getProviderAllowlist())
                .contains(ReadOnlyTextProvider.class)
                .doesNotContain(DefaultTextProvider.class);
    }

    @Test
    public void systemTextProviderCannotBeChangedFromAnExpression() {
        ValueStack stack = newStack();

        stack.setValue("localizedTextProvider", null);
        stack.setValue("delegate.localizedTextProvider", null);

        assertThat(stack.findValue("delegate")).isNull();
        assertThat(newStack().findValue("getText('" + KEY + "')")).isEqualTo(MESSAGE);
        assertThat(container.getInstance(TextProvider.class, "system").getText(KEY)).isEqualTo(MESSAGE);
    }

    @Test
    public void allowlistStillAppliesToOtherObjectsOnTheStack() {
        ValueStack stack = newStack();
        stack.push(new NotAllowlisted());

        assertThat(stack.findValue("secret")).isNull();
        assertThat(stack.findValue("getText('" + KEY + "')")).isEqualTo(MESSAGE);
    }

    private ValueStack newStack() {
        ValueStack stack = container.getInstance(ValueStackFactory.class).createValueStack();
        ActionContext.of(stack.getContext()).bind();
        return stack;
    }

    public static class NotAllowlisted {
        public String getSecret() {
            return "secret";
        }
    }
}
