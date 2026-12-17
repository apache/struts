/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.struts2.views.tiles;

import com.opensymphony.xwork2.ActionContext;
import com.opensymphony.xwork2.ActionInvocation;
import com.opensymphony.xwork2.util.ValueStack;
import com.opensymphony.xwork2.util.ValueStackFactory;
import org.apache.struts2.dispatcher.Dispatcher;
import org.apache.struts2.tiles.TilesTestActionSingleAnnotation;
import org.apache.struts2.util.StrutsTestCaseHelper;
import org.apache.tiles.api.TilesContainer;
import org.apache.tiles.api.access.TilesAccess;
import org.apache.tiles.request.ApplicationAccess;
import org.apache.tiles.request.ApplicationContext;
import org.apache.tiles.request.Request;
import org.apache.tiles.request.servlet.ServletApplicationContext;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InOrder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import javax.servlet.http.HttpServletResponse;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class TilesResultTest {

    private Dispatcher dispatcher;
    private ValueStack stack;
    private TilesContainer tilesContainer;
    private ActionInvocation invocation;

    @Before
    public void setUp() {
        MockServletContext servletContext = new MockServletContext();
        dispatcher = StrutsTestCaseHelper.initDispatcher(servletContext, Collections.emptyMap());
        stack = dispatcher.getContainer().getInstance(ValueStackFactory.class).createValueStack();
        ActionContext context = ActionContext.of(stack.getContext())
            .withValueStack(stack)
            .withContainer(dispatcher.getContainer())
            .withServletContext(servletContext)
            .withServletRequest(new MockHttpServletRequest(servletContext))
            .withServletResponse(mock(HttpServletResponse.class))
            .withActionName("report")
            .bind();

        tilesContainer = mock(TilesContainer.class);
        when(tilesContainer.isValidDefinition(anyString(), any(Request.class))).thenReturn(true);
        ApplicationContext applicationContext = new ServletApplicationContext(servletContext);
        servletContext.setAttribute(ApplicationAccess.APPLICATION_CONTEXT_ATTRIBUTE, applicationContext);
        TilesAccess.setContainer(applicationContext, tilesContainer, null);

        invocation = mock(ActionInvocation.class);
        when(invocation.getStack()).thenReturn(stack);
        when(invocation.getInvocationContext()).thenReturn(context);
        when(invocation.getAction()).thenReturn(new TilesTestActionSingleAnnotation());
    }

    @After
    public void tearDown() {
        StrutsTestCaseHelper.tearDown(dispatcher);
    }

    @Test
    public void locationIsEvaluatedFromConfigurationOnEachExecution() throws Exception {
        TilesResult result = new TilesResult("${page}");

        stack.set("page", "first");
        result.execute(invocation);
        stack.set("page", "second");
        result.execute(invocation);

        InOrder inOrder = inOrder(tilesContainer);
        inOrder.verify(tilesContainer).render(eq("first"), any(Request.class));
        inOrder.verify(tilesContainer).render(eq("second"), any(Request.class));
        assertThat(result.getLocation()).isEqualTo("${page}");
    }

    @Test
    public void locationStaysUnsetWhenTheDefinitionNameComesFromTheAnnotation() throws Exception {
        TilesResult result = new TilesResult();

        result.execute(invocation);
        result.execute(invocation);

        assertThat(result.getLocation()).isNull();
        verify(tilesContainer, times(2)).render(eq("definition-name"), any(Request.class));
    }
}
