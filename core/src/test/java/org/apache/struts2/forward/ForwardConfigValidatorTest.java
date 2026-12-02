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
package org.apache.struts2.forward;

import org.apache.logging.log4j.Level;
import org.apache.struts2.ObjectFactory;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.config.StrutsXmlConfigurationProvider;
import org.apache.struts2.config.impl.DefaultConfiguration;
import org.apache.struts2.test.LogCapture;
import org.apache.struts2.util.ProxyService;
import org.springframework.aop.framework.ProxyFactory;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ForwardConfigValidatorTest extends StrutsInternalTestCase {

    private static final String FIXTURES = "org/apache/struts2/forward/struts-forward-";

    public void testValidConfigurationLogsNothing() {
        try (LogCapture log = new LogCapture(DefaultConfiguration.class)) {
            load("valid");

            assertThat(log.messages(Level.WARN)).isEmpty();
        }
        assertThat(validate()).isEmpty();
        loadInDevMode("valid");
    }

    public void testValidatorReturnsProblemsInsteadOfThrowing() {
        load("cycle");

        assertThat(validate()).hasSize(2)
                .anyMatch(problem -> problem.contains("/A -> /B -> /A"))
                .anyMatch(problem -> problem.contains("/C -> /D -> /E -> /C"));
    }

    public void testDollarExpressionTargetFailsEvenOutsideDevMode() {
        assertThatThrownBy(() -> load("dynamic"))
                .isInstanceOf(ConfigurationException.class)
                .hasStackTraceContaining("[/DynamicSource]")
                .hasStackTraceContaining("${target}");
    }

    public void testWildcardPlaceholderTargetFailsEvenOutsideDevMode() {
        assertThatThrownBy(() -> load("wildcard"))
                .isInstanceOf(ConfigurationException.class)
                .hasStackTraceContaining("[/go-*]")
                .hasStackTraceContaining("'{1}'");
    }

    public void testNamedPlaceholderTargetFailsUnderRegexMatcher() {
        assertThatThrownBy(() -> load("regex-placeholder"))
                .isInstanceOf(ConfigurationException.class)
                .hasStackTraceContaining("[/go/{a}]")
                .hasStackTraceContaining("'{a}'");
    }

    public void testMultiCharacterPlaceholderTargetFailsUnderRegexMatcher() {
        assertThatThrownBy(() -> load("named-placeholder"))
                .isInstanceOf(ConfigurationException.class)
                .hasStackTraceContaining("[/Go]")
                .hasStackTraceContaining("'{target}'");
    }

    public void testInvalidPassNameFailsEvenOutsideDevMode() {
        assertThatThrownBy(() -> load("invalid-pass"))
                .isInstanceOf(ConfigurationException.class)
                .hasStackTraceContaining("[nested]")
                .hasStackTraceContaining("[/Source]")
                .hasStackTraceContaining("[user.id]");
    }

    public void testSeparatorOnlyPassIsNotAHandoff() {
        load("blank-pass");

        assertThat(validate()).isEmpty();
        loadInDevMode("blank-pass");
    }

    public void testCycleThroughEmptyNamespaceFallbackIsReported() {
        load("fallback-cycle");

        assertThat(validate()).anyMatch(problem -> problem.contains("/admin/a -> /b -> /admin/a"));
    }

    public void testMissingTargetWarns() {
        assertWarnsThenFailsInDevMode("missing-target", "[/Nowhere], which does not exist");
    }

    public void testNotOptedTargetWarns() {
        assertWarnsThenFailsInDevMode("not-opted", "[/Plain], which is not a forward target");
    }

    public void testPassToTargetWithoutForwardParamsWarns() {
        assertWarnsThenFailsInDevMode("no-interceptor", "[/HandoffTarget], whose interceptors do not include forwardParams");
    }

    public void testCycleWarnsWithPath() {
        assertWarnsThenFailsInDevMode("cycle", "/A -> /B -> /A");
    }

    public void testEachCycleReportedOnce() {
        try (LogCapture log = new LogCapture(DefaultConfiguration.class)) {
            load("cycle");

            List<String> cycles = log.messages().stream().filter(message -> message.contains("cycle")).toList();
            assertThat(cycles).hasSize(2);
            assertThat(cycles).filteredOn(message -> message.contains("/A -> /B -> /A")).hasSize(1);
            assertThat(cycles).filteredOn(message -> message.contains("/C -> /D -> /E -> /C")).hasSize(1);
        }
    }

    public void testClassLookupFailureFallsBackToConfigurationFlag() throws Exception {
        load("valid");
        ObjectFactory objectFactory = mock(ObjectFactory.class);
        when(objectFactory.getClassInstance(anyString())).thenThrow(new IllegalStateException("request scope is not active"));

        List<String> problems = validate(objectFactory);

        assertThat(problems).noneMatch(problem -> problem.contains("[/Flagged]"));
        assertThat(problems).anyMatch(problem -> problem.contains("[/Target], which is not a forward target"));
    }

    public void testProxySubclassOfForwardTargetIsAccepted() throws Exception {
        load("valid");
        ObjectFactory objectFactory = mock(ObjectFactory.class);
        when(objectFactory.getClassInstance(anyString()))
                .thenAnswer(invocation -> cglibProxyClassOf(invocation.getArgument(0)));

        assertThat(validate(objectFactory)).isEmpty();
    }

    private void assertWarnsThenFailsInDevMode(String fixture, String expected) {
        try (LogCapture log = new LogCapture(DefaultConfiguration.class)) {
            load(fixture);

            assertThat(log.messages(Level.WARN)).anyMatch(message -> message.contains(expected));
        }
        assertThatThrownBy(() -> loadInDevMode(fixture))
                .isInstanceOf(ConfigurationException.class)
                .hasStackTraceContaining(expected);
    }

    private void load(String fixture) {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(FIXTURES + fixture + ".xml"));
    }

    private void loadInDevMode(String fixture) {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(FIXTURES + fixture + ".xml"),
                new StrutsXmlConfigurationProvider(FIXTURES + "devmode.xml"));
    }

    private List<String> validate() {
        return validate(container.getInstance(ObjectFactory.class));
    }

    private List<String> validate(ObjectFactory objectFactory) {
        return new ForwardConfigValidator(objectFactory, container.getInstance(ProxyService.class), configuration)
                .validate(configuration.getRuntimeConfiguration());
    }

    private static Class<?> cglibProxyClassOf(String className) throws Exception {
        ProxyFactory proxyFactory = new ProxyFactory(Class.forName(className).getDeclaredConstructor().newInstance());
        proxyFactory.setProxyTargetClass(true);
        return proxyFactory.getProxy().getClass();
    }
}
