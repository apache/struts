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
package org.apache.struts2.interceptor;

import org.apache.struts2.action.Action;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.AliasAuthorizationTestAction;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.SimpleAction;
import org.apache.struts2.SimpleFooAction;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.config.providers.XmlConfigurationProvider;
import org.apache.struts2.inject.ContainerBuilder;
import org.apache.struts2.interceptor.parameter.StrutsParameter;
import org.apache.struts2.mock.MockActionInvocation;
import org.apache.struts2.mock.MockActionProxy;
import org.apache.struts2.config.StrutsXmlConfigurationProvider;
import org.apache.struts2.dispatcher.HttpParameters;
import org.apache.struts2.test.LogCapture;
import org.apache.struts2.test.StubConfigurationProvider;
import org.apache.struts2.util.location.LocatableProperties;

import java.util.HashMap;
import java.util.Map;

import static org.apache.struts2.security.DefaultAcceptedPatternsCheckerTest.ACCEPT_ALL_PATTERNS_CHECKER;
import static org.apache.struts2.security.DefaultExcludedPatternsCheckerTest.NO_EXCLUSION_PATTERNS_CHECKER;
import static org.junit.Assert.assertNotEquals;


/**
 * AliasInterceptorTest
 *
 * <p>
 * Test of aliasInterceptor specifically depends on actionTest test defined in /test/xwork.xml
 * stack.getContext().putAll(params);
 * </p>
 * e.g.
 * <pre>
 * <action name="aliasTest" class="org.apache.struts2.SimpleAction">
 *    <param name="aliases">#{ "aliasSource" : "aliasDest", "bar":"baz" }</param>
 *    <interceptor-ref name="defaultStack"/>
 *    <interceptor-ref name="alias"/>
 * </action>
 * </pre>
 *
 * @author Matthew Payne
 */
public class AliasInterceptorTest extends XWorkTestCase {

    public void testUsingDefaultInterceptorThatAliasPropertiesAreCopied() throws Exception {
        Map<String, Object> params = new HashMap<>();
        params.put("aliasSource", "source here");

        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("xwork-sample.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);
        ActionProxy proxy = actionProxyFactory.createActionProxy("", "aliasTest", null, params);
        SimpleAction actionOne = (SimpleAction) proxy.getAction();
        actionOne.setAliasSource("name to be copied");
        actionOne.setFoo(17);
        actionOne.setBar(23);
        proxy.execute();
        assertEquals("name to be copied", actionOne.getAliasSource());
        assertEquals(actionOne.getAliasSource(), actionOne.getAliasDest());
        assertNull(actionOne.getBlah());    //  WW-5087
    }

    // WW-3427: a conversion error thrown while binding an aliased property must not be swallowed;
    // it must be reported through the ConversionErrorInterceptor / conversion errors, exactly as it
    // would be for a non-aliased property.
    public void testConversionErrorOnAliasedPropertyIsReported() throws Exception {
        Map<String, Object> params = new HashMap<>();
        params.put("aliasSource", "not a number");

        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("xwork-alias-conversion.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);

        ActionProxy proxy = actionProxyFactory.createActionProxy("", "aliasConversionTest", null, params);
        AliasConversionAction action = (AliasConversionAction) proxy.getAction();

        proxy.execute();

        // The custom converter throws TypeConversionException while setting the aliased 'aliasDest'.
        assertTrue("conversion error for aliased property was swallowed",
                proxy.getInvocation().getInvocationContext().getConversionErrors().containsKey("aliasDest"));
        assertTrue("ConversionErrorInterceptor did not register a field error for the aliased property",
                action.getFieldErrors().containsKey("aliasDest"));
        assertNull("aliasDest must remain unset after a failed conversion", action.getAliasDest());
    }

    // WW-3226: there is no 'overwrite' flag; whichever of 'alias' and 'params' runs last wins when the
    // request carries both the source name and the alias target. The docs promise exactly this.
    public void testDirectParameterWinsWhenAliasRunsBeforeParams() throws Exception {
        SimpleAction action = executeWithBothNamesSubmitted("aliasBeforeParams");

        assertEquals("from-source", action.getAliasSource());
        assertEquals("direct", action.getAliasDest());
    }

    public void testAliasOverridesDirectParameterWhenAliasRunsAfterParams() throws Exception {
        SimpleAction action = executeWithBothNamesSubmitted("aliasAfterParams");

        assertEquals("from-source", action.getAliasSource());
        assertEquals("from-source", action.getAliasDest());
    }

    private SimpleAction executeWithBothNamesSubmitted(String actionName) throws Exception {
        Map<String, Object> params = new HashMap<>();
        params.put("aliasSource", "from-source");
        params.put("aliasDest", "direct");
        ActionContext extraContext = ActionContext.of().withParameters(HttpParameters.create(params).build());

        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("struts-alias-ordering.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);

        ActionProxy proxy = actionProxyFactory.createActionProxy("", actionName, null, extraContext.getContextMap());
        proxy.execute();
        return (SimpleAction) proxy.getAction();
    }

    public void testUnannotatedAliasTargetIsRejected() throws Exception {
        Map<String, Object> httpParams = new HashMap<>();
        httpParams.put("rawSourceAnnotated", "allowed-value");
        httpParams.put("rawSourceUnannotated", "value-from-request");
        ActionContext extraContext = ActionContext.of().withParameters(HttpParameters.create(httpParams).build());

        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("struts-alias-authorization.xml");
        container.inject(provider);
        // loadConfigurationProviders rebuilds the whole configuration each call, so this property has to
        // be registered in the same call as the XML provider, not a separate loadButSet() call before it.
        StubConfigurationProvider requireAnnotationsOn = new StubConfigurationProvider() {
            @Override
            public void register(ContainerBuilder builder, LocatableProperties props) throws ConfigurationException {
                props.setProperty(StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS, "true");
            }
        };
        loadConfigurationProviders(provider, requireAnnotationsOn);

        ActionProxy proxy = actionProxyFactory.createActionProxy("", "aliasAuthorizationTest", null, extraContext.getContextMap());
        proxy.execute();
        AliasAuthorizationTestAction action = (AliasAuthorizationTestAction) proxy.getAction();

        assertEquals("allowed-value", action.getAnnotatedTarget());
        assertEquals("untouched", action.getUnannotatedTarget());
        assertEquals("preset-value", action.getStackToStackTarget());
    }

    public void testUnannotatedStackToStackAliasTargetIsRejectedWhenChainingAnnotationsRequired() throws Exception {
        ActionContext extraContext = ActionContext.of().withParameters(HttpParameters.create(Map.of()).build());

        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("struts-alias-authorization.xml");
        container.inject(provider);
        StubConfigurationProvider requireAnnotationsOn = new StubConfigurationProvider() {
            @Override
            public void register(ContainerBuilder builder, LocatableProperties props) throws ConfigurationException {
                props.setProperty(StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS, "true");
                props.setProperty(StrutsConstants.STRUTS_CHAINING_REQUIRE_ANNOTATIONS, "true");
            }
        };
        loadConfigurationProviders(provider, requireAnnotationsOn);

        ActionProxy proxy = actionProxyFactory.createActionProxy("", "aliasAuthorizationTest", null, extraContext.getContextMap());
        proxy.execute();
        AliasAuthorizationTestAction action = (AliasAuthorizationTestAction) proxy.getAction();

        assertEquals("untouched", action.getStackToStackTarget());
    }

    // unannotatedTarget's source (rawSourceUnannotated) never resolves at all here: not on the stack, and
    // no matching HTTP parameter either. The authorization check must not run for it, so it must not be
    // warned about - only stackToStackTarget's source actually resolves and is legitimately rejected.
    public void testNoWarningWhenAliasSourceNeverResolvesAtAll() throws Exception {
        ActionContext extraContext = ActionContext.of().withParameters(HttpParameters.create(Map.of()).build());

        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("struts-alias-authorization.xml");
        container.inject(provider);
        StubConfigurationProvider requireAnnotationsOn = new StubConfigurationProvider() {
            @Override
            public void register(ContainerBuilder builder, LocatableProperties props) throws ConfigurationException {
                props.setProperty(StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS, "true");
                props.setProperty(StrutsConstants.STRUTS_CHAINING_REQUIRE_ANNOTATIONS, "true");
            }
        };
        loadConfigurationProviders(provider, requireAnnotationsOn);

        ActionProxy proxy = actionProxyFactory.createActionProxy("", "aliasAuthorizationTest", null, extraContext.getContextMap());
        try (LogCapture logCapture = new LogCapture(AliasInterceptor.class)) {
            proxy.execute();
            for (String message : logCapture.messages()) {
                assertFalse("unannotatedTarget's source never resolved, so it must not be warned about: " + message,
                        message.contains("unannotatedTarget"));
            }
        }
    }

    public void testAliasFromARequestParameterIsCheckedOnTheBoundMember() throws Exception {
        DashboardAction action = executeDashboard("aliasFromRequestTest",
                Map.of("ownerParameter", "other", "titleParameter", "other"), Map.of());

        assertEquals("alice", action.owner);
        assertEquals("other", action.bottom.getTitle());
    }

    public void testAliasFromARequestParameterBindsAsBeforeWithoutTheResolvedMemberCheck() throws Exception {
        DashboardAction action = executeDashboard("aliasFromRequestTest", Map.of("ownerParameter", "other"),
                Map.of(StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS_RESOLVED_MEMBER, "false"));

        assertEquals("other", action.owner);
    }

    public void testAliasFromAStackValueBindsAsBefore() throws Exception {
        DashboardAction action = executeDashboard("aliasFromStackTest", Map.of(), Map.of());

        assertEquals("other", action.owner);
        assertEquals("other", action.bottom.getTitle());
    }

    public void testAliasFromAStackValueIsCheckedWithChainingAnnotations() throws Exception {
        DashboardAction action = executeDashboard("aliasFromStackTest", Map.of(),
                Map.of(StrutsConstants.STRUTS_CHAINING_REQUIRE_ANNOTATIONS, "true"));

        assertEquals("alice", action.owner);
        assertEquals("other", action.bottom.getTitle());
    }

    public void testAnnotatedAliasBinds() throws Exception {
        DashboardAction action = executeDashboard("aliasFromRequestTest", Map.of("titleParameter", "other"), Map.of());

        assertEquals("other", action.bottom.getTitle());
    }

    public void testAliasFromARequestParameterBindsToAnUnannotatedModelProperty() throws Exception {
        OrderAction action = executeAlias("aliasToModelTest", Map.of("customerParameter", "anna"), Map.of());

        assertEquals("anna", action.getModel().customer);
        assertEquals("guest", action.customer);
    }

    public void testFailingAliasFromARequestParameterIsReportedInDevMode() throws Exception {
        DashboardAction action = executeDashboard("aliasFromRequestTest", Map.of("failingParameter", "other"),
                Map.of(StrutsConstants.STRUTS_DEVMODE, "true"));

        assertEquals(1, action.getActionMessages().size());
        assertTrue(action.getActionMessages().iterator().next().contains("failingParameter"));
        assertEquals(1, action.failures);
    }

    public void testFailingAliasFromAStackValueIsReportedInDevMode() throws Exception {
        DashboardAction action = executeDashboard("failingAliasFromStackTest", Map.of(),
                Map.of(StrutsConstants.STRUTS_DEVMODE, "true"));

        assertEquals(1, action.getActionMessages().size());
        assertTrue(action.getActionMessages().iterator().next().contains("source"));
    }

    private DashboardAction executeDashboard(String actionName, Map<String, String> request, Map<String, String> settings)
            throws Exception {
        return executeAlias(actionName, request, settings);
    }

    @SuppressWarnings("unchecked")
    private <T> T executeAlias(String actionName, Map<String, String> request, Map<String, String> settings)
            throws Exception {
        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("struts-alias-authorization.xml");
        container.inject(provider);
        loadConfigurationProviders(provider, new StubConfigurationProvider() {
            @Override
            public void register(ContainerBuilder builder, LocatableProperties props) throws ConfigurationException {
                props.setProperty(StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS, "true");
                props.setProperty(StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS_RESOLVED_MEMBER, "true");
                settings.forEach(props::setProperty);
            }
        });
        ActionContext extraContext = ActionContext.of().withParameters(HttpParameters.create(request).build());

        ActionProxy proxy = actionProxyFactory.createActionProxy("", actionName, null, extraContext.getContextMap());
        proxy.execute();
        return (T) proxy.getAction();
    }

    public void testAdditionalExcludeParamsKeepExcludedPatternsOfTheFramework() {
        AliasInterceptor interceptor = new AliasInterceptor();
        container.inject(interceptor);

        interceptor.setAdditionalExcludeParams("submit");

        assertTrue(interceptor.isNotAcceptableExpression("submit"));
        assertTrue(interceptor.isNotAcceptableExpression("session.user"));
        assertFalse(interceptor.isNotAcceptableExpression("aliasDest"));
    }

    /**
     * What {@code additionalExcludeParams} is for: {@code excludeParams} replaces the excluded patterns of the
     * framework.
     */
    @SuppressWarnings("removal")
    public void testExcludeParamsReplaceExcludedPatternsOfTheFramework() {
        AliasInterceptor interceptor = new AliasInterceptor();
        container.inject(interceptor);

        interceptor.setExcludeParams("submit");

        assertTrue(interceptor.isNotAcceptableExpression("submit"));
        assertFalse(interceptor.isNotAcceptableExpression("session.user"));
    }

    @SuppressWarnings("removal")
    public void testAdditionalExcludeParamsAreKeptWhateverTheOrderOfTheParams() {
        AliasInterceptor additionalFirst = new AliasInterceptor();
        container.inject(additionalFirst);
        additionalFirst.setAdditionalExcludeParams("submit");
        additionalFirst.setExcludeParams("blockedKey");

        AliasInterceptor additionalLast = new AliasInterceptor();
        container.inject(additionalLast);
        additionalLast.setExcludeParams("blockedKey");
        additionalLast.setAdditionalExcludeParams("submit");

        for (AliasInterceptor interceptor : new AliasInterceptor[]{additionalFirst, additionalLast}) {
            assertTrue(interceptor.isNotAcceptableExpression("submit"));
            assertTrue(interceptor.isNotAcceptableExpression("blockedKey"));
            assertFalse(interceptor.isNotAcceptableExpression("aliasDest"));
        }
    }

    public void testNameNotAccepted() throws Exception {
        Map<String, Object> params = new HashMap<>();
        params.put("aliasSource", "source here");

        Map<String, String> httpParams = new HashMap<>();
        httpParams.put("name", "getAliasSource()");
        httpParams.put("value", "aliasDest");
        params.put("parameters", HttpParameters.create(httpParams).build());


        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("xwork-sample.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);
        ActionProxy proxy = actionProxyFactory.createActionProxy("", "dynamicAliasTest", null, params);
        SimpleAction actionOne = (SimpleAction) proxy.getAction();
        actionOne.setAliasSource("name to be copied");

        // prevent ERROR result
        actionOne.setFoo(-1);
        actionOne.setBar(1);

        proxy.execute();
        assertEquals("name to be copied", actionOne.getAliasSource());
        assertNotEquals(actionOne.getAliasSource(), actionOne.getAliasDest());

        proxy = actionProxyFactory.createActionProxy("", "dynamicAliasTest", null, params);
        ((AliasInterceptor)proxy.getConfig().getInterceptors().get(1).getInterceptor())
                .setExcludedPatterns(NO_EXCLUSION_PATTERNS_CHECKER);
        ((AliasInterceptor)proxy.getConfig().getInterceptors().get(1).getInterceptor())
                .setAcceptedPatterns(ACCEPT_ALL_PATTERNS_CHECKER);

        actionOne = (SimpleAction) proxy.getAction();
        actionOne.setAliasSource("name to be copied");

        // prevent ERROR result
        actionOne.setFoo(-1);
        actionOne.setBar(1);

        proxy.execute();
        assertEquals("name to be copied", actionOne.getAliasSource());
        assertEquals(actionOne.getAliasSource(), actionOne.getAliasDest());
    }

    public void testValueNotAccepted() throws Exception {
        Map<String, Object> params = new HashMap<>();
        params.put("aliasSource", "source here");

        Map<String, String> httpParams = new HashMap<>();
        httpParams.put("name", "aliasSource");
        httpParams.put("value", "[0].aliasDest");
        params.put("parameters", HttpParameters.create(httpParams).build());


        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("xwork-sample.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);
        ActionProxy proxy = actionProxyFactory.createActionProxy("", "dynamicAliasTest", null, params);
        SimpleAction actionOne = (SimpleAction) proxy.getAction();
        actionOne.setAliasSource("name to be copied");

        // prevent ERROR result
        actionOne.setFoo(-1);
        actionOne.setBar(1);

        proxy.execute();
        assertEquals("name to be copied", actionOne.getAliasSource());
        assertNotEquals(actionOne.getAliasSource(), actionOne.getAliasDest());

        proxy = actionProxyFactory.createActionProxy("", "dynamicAliasTest", null, params);
        ((AliasInterceptor) proxy.getConfig().getInterceptors().get(1).getInterceptor())
                .setExcludedPatterns(NO_EXCLUSION_PATTERNS_CHECKER);
        ((AliasInterceptor) proxy.getConfig().getInterceptors().get(1).getInterceptor())
                .setAcceptedPatterns(ACCEPT_ALL_PATTERNS_CHECKER);

        actionOne = (SimpleAction) proxy.getAction();
        actionOne.setAliasSource("name to be copied");

        // prevent ERROR result
        actionOne.setFoo(-1);
        actionOne.setBar(1);

        proxy.execute();
        assertEquals("name to be copied", actionOne.getAliasSource());
        assertEquals(actionOne.getAliasSource(), actionOne.getAliasDest());
    }

    public void testNotExisting() throws Exception {
        Map<String, Object> httpParams = new HashMap<>();
        httpParams.put("notExisting", "from http parameter");
        ActionContext context = ActionContext.of()
            .withParameters(HttpParameters.create(httpParams).build());

        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("xwork-sample.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);
        ActionProxy proxy = actionProxyFactory.createActionProxy("", "aliasTest", null, context.getContextMap());
        SimpleAction actionOne = (SimpleAction) proxy.getAction();

        // prevent ERROR result
        actionOne.setFoo(-1);
        actionOne.setBar(1);

        proxy.execute();
        assertEquals("from http parameter", actionOne.getBlah());
        assertNull(actionOne.getAliasDest());    //  WW-5087
    }

    public void testInvalidAliasExpression() throws Exception {
        Action action = new SimpleFooAction();
        MockActionInvocation mai = new MockActionInvocation();

        MockActionProxy map = new MockActionProxy();

        ActionConfig cfg = new ActionConfig.Builder("", "", "")
            .addParam("aliases", "invalid alias expression")
            .build();
        map.setConfig(cfg);

        mai.setProxy(map);
        mai.setAction(action);
        mai.setInvocationContext(ActionContext.getContext());

        AliasInterceptor ai = new AliasInterceptor();
        ai.init();

        ai.intercept(mai);

        ai.destroy();
    }

    public void testSetAliasKeys() throws Exception {
        Action action = new SimpleFooAction();
        MockActionInvocation mai = new MockActionInvocation();

        MockActionProxy map = new MockActionProxy();

        ActionConfig cfg = new ActionConfig.Builder("", "", "")
            .addParam("hello", "invalid alias expression")
            .build();
        map.setConfig(cfg);

        mai.setProxy(map);
        mai.setAction(action);
        mai.setInvocationContext(ActionContext.getContext());

        AliasInterceptor ai = new AliasInterceptor();
        ai.init();
        ai.setAliasesKey("hello");

        ai.intercept(mai);

        ai.destroy();
    }

    public void testSetInvalidAliasKeys() throws Exception {
        Action action = new SimpleFooAction();
        MockActionInvocation mai = new MockActionInvocation();

        MockActionProxy map = new MockActionProxy();

        ActionConfig cfg = new ActionConfig.Builder("", "", "")
            .addParam("hello", "invalid alias expression")
            .build();
        map.setConfig(cfg);

        mai.setProxy(map);
        mai.setAction(action);
        mai.setInvocationContext(ActionContext.getContext());

        AliasInterceptor ai = new AliasInterceptor();
        ai.init();
        ai.setAliasesKey("iamnotinconfig");

        ai.intercept(mai);

        ai.destroy();
    }

    public static class Panel {
        private String title = "title";

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }
    }

    public static class DashboardAction extends ActionSupport {
        private final Panel top = new Panel();
        private final Panel bottom = new Panel();
        private String owner = "alice";
        private int failures;

        @StrutsParameter(depth = 1)
        public Panel getTop() {
            return top;
        }

        @StrutsParameter(depth = 1)
        public Panel getBottom() {
            return bottom;
        }

        public String getOwner() {
            return owner;
        }

        public void setOwner(String owner) {
            this.owner = owner;
        }

        public String getSource() {
            return "other";
        }

        public String getTitleSource() {
            return "other";
        }

        @StrutsParameter
        public void setFailing(String failing) {
            failures++;
            throw new IllegalStateException("cannot set " + failing);
        }
    }

    public static class Order {
        public String customer;
    }

    public static class OrderAction extends ActionSupport implements ModelDriven<Order> {
        private final Order model = new Order();
        private String customer = "guest";

        public void setCustomer(String customer) {
            this.customer = customer;
        }

        @Override
        public Order getModel() {
            return model;
        }
    }

}
