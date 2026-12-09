/*
 * $Id$
 *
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
package org.apache.struts2.views.java.simple;

import org.apache.struts2.ActionContext;
import org.apache.struts2.components.Token;
import org.apache.struts2.components.UIBean;
import org.apache.struts2.interceptor.csp.CspNonceSource;
import org.apache.struts2.interceptor.csp.StrutsCspNonceReader;

import java.util.HashMap;
import java.util.regex.Pattern;

public class TokenTest extends AbstractTest {

    private static final String UNSAFE_TOKEN_NAME = "a \"b\" <c>";
    private static final String ESCAPED_TOKEN_NAME = "a &quot;b&quot; &lt;c&gt;";
    private static final String FIXED_TOKEN = "test-token";

    private Token tag;

    public void testRenderTokenTag() {
        tag.setName("name");
        tag.setValue("val1");

        String output = render();

        //token id is random
        String pattern = s("<input type='hidden' name='struts.token.name' value='name'></input><input type='hidden' name='name' value='.*?'></input>");
        assertTrue(Pattern.matches(pattern, output));
    }

    public void testTokenNameIsHtmlEscaped() {
        tag.setName(UNSAFE_TOKEN_NAME);
        holdToken(UNSAFE_TOKEN_NAME, FIXED_TOKEN);

        assertEquals(expectedMarkup(), render());
    }

    private static String expectedMarkup() {
        return s("<input type='hidden' name='struts.token.name' value='" + ESCAPED_TOKEN_NAME + "'></input>"
                + "<input type='hidden' name='" + ESCAPED_TOKEN_NAME + "' value='" + FIXED_TOKEN + "'></input>");
    }

    private String render() {
        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        return writer.getBuffer().toString();
    }

    private void holdToken(String name, String token) {
        stackContext.put(name, token);
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        this.tag = new Token(stack, request, response);
        this.tag.setCspNonceReader(new StrutsCspNonceReader(CspNonceSource.SESSION.name()));
        this.tag.setScopedConstantProvider(name -> null);

        ActionContext.of()
            .withSession(new HashMap<>())
            .bind();
    }

    @Override
    protected UIBean getUIBean() {
        return tag;
    }

    @Override
    protected String getTagName() {
        return "token";
    }
}
