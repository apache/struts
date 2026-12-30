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
package org.apache.struts2.views.freemarker;

import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import freemarker.template.TemplateExceptionHandler;
import freemarker.template.TemplateMethodModelEx;
import org.apache.logging.log4j.Level;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.dispatcher.StrutsRequestWrapper;
import org.apache.struts2.test.LogCapture;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.location.LocationImpl;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.io.File;
import java.io.StringWriter;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class FreemarkerGuardLevelTest extends StrutsJUnit4InternalTestCase {

    private static final String CONTAINER = "${(stack.actionContext.container)???string('reached', 'refused')}";
    private static final String BEAN_BY_CLASS_NAME = "${struts.bean('java.util.BitSet').size()}";
    private static final String CREATED_BY_NEW = "${'" + Greeting.class.getName() + "'?new()()}";

    @Override
    protected Class<?>[] allowlistedFixtureClasses() {
        return new Class<?>[]{Report.class};
    }

    @Test
    public void compatibleIsTheDefaultAndRefusesNothingMore() throws Exception {
        assertThat(render(CONTAINER)).isEqualTo("reached");
        assertThat(render(BEAN_BY_CLASS_NAME)).isEqualTo("64");
        assertThat(render("${file.name}")).isEqualTo("report.txt");
        assertThat(render(CREATED_BY_NEW)).isEqualTo("hello");
    }

    @Test
    public void hardenedRefusesMembersOfExcludedClassesAndPackages() throws Exception {
        useGuardLevel("hardened", "false");

        assertThat(render(CONTAINER)).isEqualTo("refused");
        assertThat(render("${file.name!'refused'}")).isEqualTo("refused");
        assertThat(render("${worker.name!'refused'}")).isEqualTo("refused");
        assertThat(render("${request.servletContext???string('reached', 'refused')}")).isEqualTo("refused");
        assertThat(render("${request.session???string('reached', 'refused')}")).isEqualTo("refused");
        assertThat(render("${title.class.classLoader???string('reached', 'refused')}")).isEqualTo("refused");
        assertThatThrownBy(() -> render(BEAN_BY_CLASS_NAME)).isInstanceOf(TemplateException.class);
    }

    @Test
    public void hardenedRefusesObjectsReachedThroughTheContextMap() throws Exception {
        useGuardLevel("hardened", "false");

        assertThat(render("${(stack.context.get('org.apache.struts2.ActionContext.container'))???string('present', 'absent')}")).isEqualTo("present");
        assertThat(render("${(stack.context.get('org.apache.struts2.ActionContext.container').getInstance)???string('reached', 'refused')}")).isEqualTo("refused");
    }

    @Test
    public void hardenedRefusesNew() throws Exception {
        useGuardLevel("hardened", "false");

        assertThatThrownBy(() -> render(CREATED_BY_NEW)).isInstanceOf(TemplateException.class);
    }

    @Test
    public void hardenedKeepsWhatAViewNeeds() throws Exception {
        useGuardLevel("hardened", "false");

        assertThat(render("${title} ${items[0]} ${labels.key} ${items?size} ${title?upper_case}")).isEqualTo("Q4 a value 2 Q4");
        assertThat(render("${stack.findString('title')} ${stack.findValue('items').size()}")).isEqualTo("Q4 2");
        assertThat(render("${struts.getText('some.key')} ${struts.toStringSafe(title)} ${struts.urlEncode('a b')}")).isEqualTo("some.key Q4 a+b");
        assertThat(render("${request.contextPath} ${request.getParameter('q')} ${request.getAttribute('note')}")).isEqualTo("/app term noted");
        assertThat(render("${response.encodeURL('/next')} ${session.id} ${session.getAttribute('user')}")).isEqualTo("/next s1 jan");
        assertThat(render("${title.class.name}")).isEqualTo("java.lang.String");
    }

    @Test
    public void hardenedKeepsWhatAnErrorPageNeeds() throws Exception {
        useGuardLevel("hardened", "false");

        assertThat(render("${failure.message} ${failure.stackTrace[0].methodName} ${failure.location.URI} ${failure.location.lineNumber}"))
                .isEqualTo("no such action getFailure struts.xml 7");
    }

    @Test
    public void hardenedKeepsWhatTheShippedTemplatesDoToTheStack() throws Exception {
        useGuardLevel("hardened", "false");

        assertThat(render("${stack.push('top')!}${stack.findString('top')}${stack.pop()}<#assign ignored = stack.setValue('#picked', 'x')!/>${stack.findString('#picked')}"))
                .isEqualTo("toptopx");
    }

    @Test
    public void hardenedKeepsAClassExemptFromPackageExclusion() throws Exception {
        initDispatcher(Map.of(StrutsConstants.STRUTS_FREEMARKER_GUARD_LEVEL, "hardened",
                StrutsConstants.STRUTS_EXCLUDED_PACKAGE_EXEMPT_CLASSES, File.class.getName()));

        assertThat(render("${file.name}")).isEqualTo("report.txt");
    }

    @Test
    public void reportAllowsAndLogsEachRefusedMemberOnce() throws Exception {
        useGuardLevel("hardened", "true");

        try (LogCapture log = new LogCapture(StrutsBeanWrapper.class, Level.WARN)) {
            assertThat(render("${file.name} ${file.name} ${title} ${request.contextPath}")).isEqualTo("report.txt report.txt Q4 /app");

            assertThat(log.messages(Level.WARN)).singleElement().asString()
                    .contains("[getName]").contains("[java.io.File]").contains("[hardened]");
        }
    }

    @Test
    public void reportAllowsAndLogsNew() throws Exception {
        useGuardLevel("hardened", "true");

        try (LogCapture log = new LogCapture(FreemarkerManager.class, Level.WARN)) {
            assertThat(render(CREATED_BY_NEW)).isEqualTo("hello");

            assertThat(log.messages(Level.WARN)).singleElement().asString().contains(Greeting.class.getName()).contains("?new");
        }
    }

    @Test
    public void isSelectedByItsLowerCaseName() {
        assertThat(FreemarkerGuardLevel.of("compatible")).isSameAs(FreemarkerGuardLevel.COMPATIBLE);
        assertThat(FreemarkerGuardLevel.of(" hardened ")).isSameAs(FreemarkerGuardLevel.HARDENED);
    }

    @Test
    public void rejectsUnknownName() {
        assertThatThrownBy(() -> FreemarkerGuardLevel.of("strict"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("strict")
                .hasMessageContaining("compatible, hardened");
    }

    private void useGuardLevel(String level, String report) {
        initDispatcher(Map.of(StrutsConstants.STRUTS_FREEMARKER_GUARD_LEVEL, level,
                StrutsConstants.STRUTS_FREEMARKER_GUARD_LEVEL_REPORT, report));
    }

    private String render(String source) throws Exception {
        ValueStack stack = ActionContext.getContext().getValueStack();
        Report action = new Report();
        stack.push(action);
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext, "GET", "/app/report.action");
        request.setContextPath("/app");
        request.setParameter("q", "term");
        request.setAttribute("note", "noted");
        MockHttpSession session = new MockHttpSession(servletContext, "s1");
        session.setAttribute("user", "jan");
        request.setSession(session);
        StrutsRequestWrapper wrapped = new StrutsRequestWrapper(request);
        MockHttpServletResponse response = new MockHttpServletResponse();
        ActionContext.getContext().withServletRequest(wrapped).withServletResponse(response);

        FreemarkerManager manager = container.getInstance(FreemarkerManager.class);
        Configuration configuration = manager.getConfiguration(servletContext);
        configuration.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        configuration.setLogTemplateExceptions(false);
        StringWriter out = new StringWriter();
        new Template("inline", source, configuration).process(
                manager.buildTemplateModel(stack, action, servletContext, wrapped, response, configuration.getObjectWrapper()), out);
        return out.toString();
    }

    public static class Report extends ActionSupport {
        public String getTitle() {
            return "Q4";
        }

        public List<String> getItems() {
            return List.of("a", "b");
        }

        public Map<String, String> getLabels() {
            return Map.of("key", "value");
        }

        public File getFile() {
            return new File("report.txt");
        }

        public ConfigurationException getFailure() {
            return new ConfigurationException("no such action", new LocationImpl("action", "struts.xml", 7, 1));
        }

        public Thread getWorker() {
            return Thread.currentThread();
        }
    }

    public static class Greeting implements TemplateMethodModelEx {
        @Override
        public Object exec(List arguments) {
            return "hello";
        }
    }
}
