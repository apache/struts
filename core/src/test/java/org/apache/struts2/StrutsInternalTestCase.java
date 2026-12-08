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
package org.apache.struts2;

import org.apache.struts2.ActionProxyFactory;
import org.apache.struts2.XWorkTestCase;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.struts2.dispatcher.Dispatcher;
import org.apache.struts2.dispatcher.PrepareOperations;
import org.apache.struts2.util.StrutsTestCaseHelper;
import org.apache.struts2.views.jsp.StrutsMockServletContext;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Base test case for JUnit testing Struts.
 */
public abstract class StrutsInternalTestCase extends XWorkTestCase {

    protected StrutsMockServletContext servletContext;
    protected Dispatcher dispatcher;

    /**
     * Sets up the configuration settings, XWork configuration, and
     * message resources
     *
     * @throws java.lang.Exception
     */
    @Override
    protected void setUp() throws Exception {
        PrepareOperations.clearDevModeOverride();  // Clear DevMode override every time (consistent ThreadLocal state for tests).
        initDispatcher(null);
    }

    /**
     * Whether this test boots Struts with the OGNL allowlist enforced ({@code struts.allowlist.enable=true}), which is
     * the shipped default. Keep it enabled: a framework class that writes or reads through OGNL but is missing from the
     * allowlist is then caught by the test that exercises it, instead of in production (see WW-5659).
     * <p>
     * Overriding this to return {@code false} is reserved for the test classes listed in WW-5662 that have not been
     * migrated yet. New tests must not do it.
     *
     * @return {@code true} to run with the allowlist enforced
     */
    protected boolean isAllowlistEnabled() {
        return true;
    }

    /**
     * Test fixture classes, such as hand-made beans and actions pushed onto the value stack, that the OGNL expressions
     * in this test read from or write to. In an application the configuration provider allowlists the action classes
     * it loads; fixtures that bypass the configuration have to be declared here instead.
     * <p>
     * Only list test fixtures, and JDK classes a fixture exposes (for example the {@code ArrayList} a test calls a
     * method on). Never list framework classes: a framework class missing from the allowlist is exactly the regression
     * these tests are there to catch.
     *
     * @return the fixture classes to add to {@code struts.allowlist.classes}
     */
    protected Class<?>[] allowlistedFixtureClasses() {
        return new Class<?>[0];
    }

    /**
     * Adds the allowlist settings of a test to the dispatcher parameters: {@code struts.allowlist.enable} unless the
     * test set it explicitly, and the declared fixture classes appended to {@code struts.allowlist.classes}. Shared
     * with {@link StrutsJUnit4InternalTestCase}.
     */
    static Map<String, String> withAllowlist(Map<String, String> params, boolean allowlistEnabled,
                                             Class<?>[] fixtureClasses) {
        Map<String, String> finalParams = params != null ? new HashMap<>(params) : new HashMap<>();
        finalParams.putIfAbsent(StrutsConstants.STRUTS_ALLOWLIST_ENABLE, String.valueOf(allowlistEnabled));
        String fixtures = Arrays.stream(fixtureClasses)
                .map(Class::getName)
                .collect(Collectors.joining(","));
        if (!fixtures.isEmpty()) {
            finalParams.merge(StrutsConstants.STRUTS_ALLOWLIST_CLASSES, fixtures,
                    (configured, added) -> configured + "," + added);
        }
        return finalParams;
    }

    protected Dispatcher initDispatcher(Map<String,String> params) {
        Map<String, String> finalParams = withAllowlist(params, isAllowlistEnabled(), allowlistedFixtureClasses());

        servletContext = new StrutsMockServletContext();
        dispatcher = StrutsTestCaseHelper.initDispatcher(servletContext, finalParams);
        configurationManager = dispatcher.getConfigurationManager();
        configuration = configurationManager.getConfiguration();
        container = configuration.getContainer();
        actionProxyFactory = container.getInstance(ActionProxyFactory.class);
        container.inject(dispatcher);
        return dispatcher;
    }

    /**
     * Init Dispatcher with provided comma delimited list of xml configs to use, ie:
     * initDispatcherWithConfigs("struts-default.xml,test-struts-config.xml")
     *
     * @param configs comma delimited list of config files
     * @return instance of {@see Dispatcher}
     */
    protected Dispatcher initDispatcherWithConfigs(String configs) {
        Map<String, String> params = new HashMap<>();
        params.put("config", configs);
        return initDispatcher(params);
    }

    @Override
    protected void tearDown() throws Exception {
        StrutsTestCaseHelper.tearDown(dispatcher);
    }

    /**
     * Compare if two objects are considered equal according to their fields as accessed
     * via reflection.
     *
     * Utilizes {@link EqualsBuilder#reflectionEquals(java.lang.Object, java.lang.Object, boolean)} to perform
     * the check, and compares transient fields as well.  This may fail when run while a security manager is
     * active, due to a need to user reflection.
     *
     *
     * @param obj1 the first {@link Object} to compare against the other.
     * @param obj2 the second {@link Object} to compare against the other.
     * @return true if the objects are equal based on field comparisons by reflection, false otherwise.
     */
    protected boolean objectsAreReflectionEqual(Object obj1, Object obj2) {
        boolean result = false;
        if (obj1 == obj2) {
            result = true;
        } else if (obj1 != null && obj2 != null) {
            result = EqualsBuilder.reflectionEquals(obj1, obj2, true);
        }
        return result;
    }
}
