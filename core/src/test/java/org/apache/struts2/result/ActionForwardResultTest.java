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
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.ServletActionContext;
import org.apache.struts2.ObjectFactory;
import org.apache.struts2.StrutsException;
import org.apache.struts2.StrutsInternalTestCase;
import jakarta.servlet.jsp.PageContext;
import org.apache.struts2.StrutsStatics;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.config.entities.ResultConfig;
import org.apache.struts2.dispatcher.mapper.ActionMapping;
import org.apache.struts2.mock.MockResult;
import org.apache.struts2.ognl.ProxyCacheFactory;
import org.apache.struts2.result.forward.BoundContextProbeInterceptor;
import org.apache.struts2.result.forward.CountingTargetAction;
import org.apache.struts2.result.forward.ForwardSourceAction;
import org.apache.struts2.result.forward.ForwardTargetAction;
import org.apache.struts2.result.forward.HandoffSourceAction;
import org.apache.struts2.result.forward.HandoffTargetAction;
import org.apache.struts2.result.forward.MappingProbeInterceptor;
import org.apache.struts2.result.forward.NoneTargetAction;
import org.apache.struts2.result.forward.NotForwardableAction;
import org.apache.struts2.result.forward.RecordingResult;
import org.apache.struts2.util.StrutsProxyService;
import org.apache.struts2.util.TokenHelper;
import org.apache.struts2.util.ValueStack;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

public class ActionForwardResultTest extends StrutsInternalTestCase {

    private MockHttpServletRequest request;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        initDispatcherWithConfigs("struts-default.xml,org/apache/struts2/result/struts-forward.xml");
        request = new MockHttpServletRequest();
    }

    public void testForwardRunsTargetAndRendersItsResult() throws Exception {
        ActionProxy source = createProxy("source");

        source.execute();

        ActionInvocation targetInvocation = targetInvocation(source);
        assertTrue(((ForwardTargetAction) targetInvocation.getAction()).isExecuted());
        assertEquals("target", targetInvocation.getProxy().getActionName());
        assertEquals("/forward", targetInvocation.getProxy().getNamespace());
        assertSame(source.getInvocation(), source.getInvocation().getInvocationContext().getActionInvocation());
    }

    public void testTargetDoesNotSeeSourceOnItsStack() throws Exception {
        ActionProxy source = createProxy("source");

        source.execute();

        ValueStack targetStack = targetInvocation(source).getStack();
        assertNotSame(source.getInvocation().getStack(), targetStack);
        assertTrue(targetStack.getRoot().stream().noneMatch(ForwardSourceAction.class::isInstance));
    }

    public void testRequestParametersAreBoundOnTarget() throws Exception {
        request.addParameter("name", "fromRequest");
        ActionProxy source = createProxy("source");

        source.execute();

        assertEquals("fromRequest", targetAction(source).getName());
    }

    public void testSourceErrorsAndMessagesAreNotCarried() throws Exception {
        ActionProxy source = createProxy("source");

        source.execute();

        ForwardSourceAction sourceAction = (ForwardSourceAction) source.getAction();
        assertTrue(sourceAction.hasActionErrors());
        assertTrue(sourceAction.hasFieldErrors());
        assertTrue(sourceAction.hasActionMessages());
        ForwardTargetAction target = targetAction(source);
        assertFalse(target.hasActionErrors());
        assertFalse(target.hasFieldErrors());
        assertFalse(target.hasActionMessages());
    }

    public void testChainInterceptorOnTargetCopiesNothing() throws Exception {
        ActionProxy source = createProxy("source");

        source.execute();

        assertTrue(targetInvocation(source).getProxy().getConfig().getInterceptors().stream()
                .anyMatch(mapping -> "chain".equals(mapping.getName())));
        assertEquals("fromSource", ((ForwardSourceAction) source.getAction()).getName());
        assertNull(targetAction(source).getName());
    }

    public void testForwardToNonOptedTargetThrows() throws Exception {
        ActionProxy source = createProxy("toNotForwardable");

        try {
            source.execute();
            fail("forward to an action that has not opted in must fail");
        } catch (StrutsException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("/forward/NotForwardable"));
        }
    }

    public void testDepthLimitThrows() throws Exception {
        ActionProxy source = createProxy("LoopA");

        try {
            source.execute();
            fail("forward loop must hit the depth limit");
        } catch (StrutsException e) {
            assertEquals("Forward depth limit [5] exceeded forwarding to /forward/LoopA", e.getMessage());
        }
    }

    public void testForwardThenChainCycleHitsForwardDepthLimit() {
        ActionProxy source = createProxy("MixedForward");

        assertThatThrownBy(source::execute)
                .isExactlyInstanceOf(StrutsException.class)
                .hasMessage("Forward depth limit [5] exceeded forwarding to /forward/MixedChain");
    }

    public void testChainThenForwardCycleHitsForwardDepthLimit() {
        ActionProxy source = createProxy("MixedChain");

        assertThatThrownBy(source::execute)
                .isExactlyInstanceOf(StrutsException.class)
                .hasMessage("Forward depth limit [5] exceeded forwarding to /forward/MixedChain");
    }

    public void testDefaultNamespaceIsSourcePackageNotRequestNamespace() throws Exception {
        Map<String, Object> extraContext = dispatcher.createContextMap(request, new MockHttpServletResponse(), null);
        ActionProxy source = actionProxyFactory.createActionProxy("/", "fallbackSource", null, extraContext, true, true);

        source.execute();

        assertEquals("forward-root", targetInvocation(source).getProxy().getConfig().getPackageName());
    }

    public void testMissingTargetDoesNotFallBackToDefaultAction() {
        Map<String, Object> extraContext = dispatcher.createContextMap(request, new MockHttpServletResponse(), null);
        ActionProxy source = actionProxyFactory.createActionProxy("/withDefault", "toMissingTarget", null, extraContext, true, true);

        assertThatThrownBy(source::execute)
                .isExactlyInstanceOf(StrutsException.class)
                .hasMessageContaining("missingTarget")
                .hasMessageContaining("/withDefault");
        assertNull(request.getAttribute(CountingTargetAction.EXECUTIONS));
    }

    public void testDynamicTargetIsRejectedAtRunTime() throws Exception {
        ActionForwardResult result = container.inject(ActionForwardResult.class);
        result.setActionName("${next}");
        ActionProxy source = createProxy("source");

        try {
            result.execute(source.getInvocation());
            fail("an expression in actionName must be rejected");
        } catch (ConfigurationException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("actionName"));
        }
        assertNull(result.getProxy());
    }

    public void testRequestValueStackIsTargetsDuringAndSourcesAfter() throws Exception {
        ActionProxy source = createProxy("source");
        ValueStack sourceStack = source.getInvocation().getStack();
        request.setAttribute(ServletActionContext.STRUTS_VALUESTACK_KEY, sourceStack);

        source.execute();

        ForwardTargetAction target = targetAction(source);
        assertSame(targetInvocation(source).getStack(), target.getOwnStack());
        assertSame(target.getOwnStack(), target.getRequestValueStack());
        assertSame(sourceStack, request.getAttribute(ServletActionContext.STRUTS_VALUESTACK_KEY));
    }

    public void testGetResultUnwindsToTargetsResult() throws Exception {
        ActionProxy source = createProxy("source");

        source.execute();

        Result result = source.getInvocation().getResult();
        assertTrue(String.valueOf(result), result instanceof MockResult);
        ActionInvocation renderedBy = ((MockResult) result).getInvocation();
        assertNotSame(source.getInvocation(), renderedBy);
        assertTrue(renderedBy.getAction() instanceof ForwardTargetAction);
    }

    public void testProxiedTargetIsRecognisedAsForwardTarget() throws Exception {
        ActionForwardResult result = container.inject(ActionForwardResult.class);
        result.setProxyService(new StrutsProxyService(container.getInstance(ProxyCacheFactory.class)) {
            @Override
            public Class<?> ultimateTargetClass(Object candidate) {
                return candidate instanceof NotForwardableAction ? ForwardTargetAction.class : super.ultimateTargetClass(candidate);
            }
        });
        result.setActionName("Proxied");
        ActionProxy source = createProxy("source");

        result.execute(source.getInvocation());

        assertTrue(((NotForwardableAction) result.getProxy().getAction()).isExecuted());
        assertTrue(result.getProxy().getInvocation().getResult() instanceof MockResult);
    }

    public void testTokenSessionReplayRendersForwardTargetAgainstItsStack() throws Exception {
        setToken("forward-replay");
        ActionProxy first = createProxy("tokenForwardSource");
        first.execute();

        createProxy("tokenForwardSource").execute();

        List<RecordingResult.Render> renders = ((RecordingResult) first.getInvocation().getResult()).getRenders();
        assertEquals(2, renders.size());
        ActionInvocation targetInvocation = renders.get(0).invocation();
        assertTrue(targetInvocation.getAction() instanceof ForwardTargetAction);
        RecordingResult.Render replay = renders.get(1);
        assertSame(targetInvocation, replay.invocation());
        assertSame(targetInvocation.getStack(), replay.requestValueStack());
    }

    public void testTokenSessionReplayOfForwardRestoresBoundContext() throws Exception {
        setToken("forward-replay-context");
        ActionProxy first = createProxy("tokenForwardSourceProbed");
        first.execute();

        createProxy("tokenForwardSourceProbed").execute();

        ActionInvocation targetInvocation = ((RecordingResult) first.getInvocation().getResult()).getRenders().get(0).invocation();
        Object boundAfterReplay = request.getAttribute(BoundContextProbeInterceptor.BOUND_AFTER);
        assertNotSame("the forward target's context is left bound", targetInvocation.getInvocationContext().getContextMap(), boundAfterReplay);
        assertSame("the saved source context is bound", first.getInvocation().getInvocationContext().getContextMap(), boundAfterReplay);
    }

    public void testTokenSessionReplayDoesNotRerunTargetThatRenderedNothing() throws Exception {
        setToken("forward-replay-none");
        createProxy("tokenForwardToNone").execute();

        createProxy("tokenForwardToNone").execute();

        assertEquals(1, request.getAttribute(NoneTargetAction.EXECUTIONS));
    }

    public void testTokenSessionReplayOfChainKeepsSourceInvocationAndStack() throws Exception {
        setToken("chain-replay");
        ActionProxy first = createProxy("tokenChainSource");
        first.execute();

        createProxy("tokenChainSource").execute();

        List<RecordingResult.Render> renders = ((RecordingResult) first.getInvocation().getResult()).getRenders();
        assertEquals(2, renders.size());
        RecordingResult.Render replay = renders.get(1);
        assertSame(first.getInvocation(), replay.invocation());
        assertSame(first.getInvocation().getStack(), replay.requestValueStack());
    }

    public void testOnlyNamesOnBothSidesCross() throws Exception {
        ActionProxy source = createProxy("handoffSource");

        source.execute();

        HandoffTargetAction target = (HandoffTargetAction) targetInvocation(source).getAction();
        assertEquals(Long.valueOf(7L), target.getUserId());
        assertNull(target.getSecret());
    }

    public void testHandoffWinsOverRequestParameter() throws Exception {
        request.addParameter("userId", "1");
        ActionProxy source = createProxy("handoffSource");

        source.execute();

        HandoffTargetAction target = (HandoffTargetAction) targetInvocation(source).getAction();
        assertEquals(Long.valueOf(7L), target.getUserId());
    }

    public void testHandoffToStackWithoutForwardParamsThrows() throws Exception {
        ActionProxy source = createProxy("handoffToBareStack");

        try {
            source.execute();
            fail("a hand-off to a stack without forwardParams must fail");
        } catch (StrutsException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("forwardParams"));
            assertTrue(e.getMessage(), e.getMessage().contains("/forward/bareStackTarget"));
        }
    }

    public void testHandoffOfUnknownSourcePropertyThrows() throws Exception {
        ActionProxy source = createProxy("handoffOfUnknownProperty");

        try {
            source.execute();
            fail("passing a property the source does not have must fail");
        } catch (StrutsException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("missing"));
            assertTrue(e.getMessage(), e.getMessage().contains(HandoffSourceAction.class.getName()));
        }
    }

    public void testHandoffOfOgnlKeywordIsReadAsAPropertyAndThrows() throws Exception {
        ActionProxy source = createProxy("handoffOfKeyword");

        try {
            source.execute();
            fail("passing a name the source has no property for must fail, even an OGNL keyword");
        } catch (StrutsException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("[null]"));
            assertTrue(e.getMessage(), e.getMessage().contains(HandoffSourceAction.class.getName()));
        }
    }

    public void testPassWithInvalidNameFailsConfiguration() {
        ActionForwardResult result = new ActionForwardResult();

        try {
            result.setPass("userId, user.id");
            fail("a nested name in pass must be rejected");
        } catch (ConfigurationException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("user.id"));
        }
    }

    public void testFactoryRejectsInvalidPassName() {
        ResultConfig config = new ResultConfig.Builder("success", ActionForwardResult.class.getName())
                .addParam(ActionForwardResult.DEFAULT_PARAM, "target")
                .addParam("pass", "userId, user.id")
                .build();
        ObjectFactory objectFactory = container.getInstance(ObjectFactory.class);
        Map<String, Object> contextMap = ActionContext.getContext().getContextMap();

        assertThatThrownBy(() -> objectFactory.buildResult(config, contextMap))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("pass")
                .hasMessageContaining("user.id");
    }

    public void testIsFinal() {
        assertTrue(Modifier.isFinal(ActionForwardResult.class.getModifiers()));
    }

    public void testTargetSeesSourceActionMappingAndPageContext() throws Exception {
        ActionMapping mapping = new ActionMapping("source", "/forward", null, Map.of());
        mapping.setExtension("do");
        PageContext pageContext = mock(PageContext.class);
        Map<String, Object> extraContext = dispatcher.createContextMap(request, new MockHttpServletResponse(), mapping);
        extraContext.put(StrutsStatics.PAGE_CONTEXT, pageContext);
        ActionProxy source = actionProxyFactory.createActionProxy("/forward", "source", null, extraContext, true, true);

        source.execute();

        ForwardTargetAction target = targetAction(source);
        assertSame(mapping, target.getActionMapping());
        assertSame(pageContext, target.getPageContext());
    }

    public void testTargetInterceptorCanReadActionMapping() throws Exception {
        ActionMapping mapping = new ActionMapping("toMappingAwareTarget", "/forward", "update", Map.of());
        Map<String, Object> extraContext = dispatcher.createContextMap(request, new MockHttpServletResponse(), mapping);
        ActionProxy source = actionProxyFactory.createActionProxy("/forward", "toMappingAwareTarget", null, extraContext, true, true);

        source.execute();

        assertTrue(targetAction(source).isExecuted());
        assertEquals("update", request.getAttribute(MappingProbeInterceptor.SEEN_METHOD));
    }

    private void setToken(String token) {
        request.addParameter(TokenHelper.TOKEN_NAME_FIELD, TokenHelper.DEFAULT_TOKEN_NAME);
        request.addParameter(TokenHelper.DEFAULT_TOKEN_NAME, token);
        request.getSession().setAttribute(TokenHelper.buildTokenSessionAttributeName(TokenHelper.DEFAULT_TOKEN_NAME), token);
    }

    private ActionProxy createProxy(String actionName) {
        Map<String, Object> extraContext = dispatcher.createContextMap(request, new MockHttpServletResponse(), null);
        return actionProxyFactory.createActionProxy("/forward", actionName, null, extraContext, true, true);
    }

    private ActionInvocation targetInvocation(ActionProxy source) throws Exception {
        return ((MockResult) source.getInvocation().getResult()).getInvocation();
    }

    private ForwardTargetAction targetAction(ActionProxy source) throws Exception {
        return (ForwardTargetAction) targetInvocation(source).getAction();
    }
}
