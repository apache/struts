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
package org.apache.struts2.result.xslt;

import org.apache.commons.lang3.exception.ExceptionUtils;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.ServletActionContext;
import org.apache.struts2.junit.StrutsJUnit4TestCase;
import org.apache.struts2.mock.MockActionInvocation;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/**
 * @since 7.6.0
 */
public class XSLTResultSecureProcessingTest extends StrutsJUnit4TestCase<ActionSupport> {

    private XSLTResult result;
    private MockActionInvocation invocation;

    @Before
    @Override
    public void setUp() throws Exception {
        super.setUp();

        ActionContext context = ActionContext.getContext();
        context.put(ServletActionContext.HTTP_REQUEST, request);
        context.put(ServletActionContext.HTTP_RESPONSE, response);
        context.put(ServletActionContext.SERVLET_CONTEXT, servletContext);

        ActionSupport action = new ActionSupport();
        context.getValueStack().push(action);

        invocation = new MockActionInvocation();
        invocation.setAction(action);
        invocation.setStack(context.getValueStack());
        invocation.setInvocationContext(context);

        result = new XSLTResult();
        result.setNoCache("true");
    }

    @Test
    public void javaExtensionFunctionIsAllowedByDefault() throws Exception {
        container.inject(result);
        result.setNoCache("true");
        result.setStylesheetLocation("XSLTResultTestJavaExtension.xsl");

        result.execute(invocation);

        assertEquals("max=7", response.getContentAsString());
    }

    @Test
    public void javaExtensionFunctionIsRejectedWhenSecureProcessingEnabled() {
        result.setSecureProcessing("true");
        result.setStylesheetLocation("XSLTResultTestJavaExtension.xsl");

        Exception e = assertThrows(Exception.class, () -> result.execute(invocation));

        assertTrue(e.toString(), ExceptionUtils.getStackTrace(e).contains("java.lang.Math:max"));
    }

    @Test
    public void nodeSetExtensionWorksWhenSecureProcessingEnabled() throws Exception {
        result.setSecureProcessing("true");
        result.setStylesheetLocation("XSLTResultTestNodeSet.xsl");

        result.execute(invocation);

        assertEquals("count=2", response.getContentAsString());
    }
}
