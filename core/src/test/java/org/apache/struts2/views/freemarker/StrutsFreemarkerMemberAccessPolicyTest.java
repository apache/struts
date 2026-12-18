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

import freemarker.core.InvalidReferenceException;
import freemarker.core.TemplateClassResolver;
import freemarker.ext.beans.ClassMemberAccessPolicy;
import freemarker.ext.beans.DefaultMemberAccessPolicy;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import org.apache.struts2.ActionContext;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.dispatcher.StrutsRequestWrapper;
import org.apache.struts2.ognl.SecurityMemberAccessConfig;
import org.apache.struts2.util.StrutsUtil;
import org.apache.struts2.util.ValueStack;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;

import java.io.File;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class StrutsFreemarkerMemberAccessPolicyTest extends StrutsJUnit4InternalTestCase {

    public static class SampleBean {
        public static final String STATIC_TOKEN = "static-secret";
        private final String name;

        public SampleBean(String name) {
            this.name = name;
        }

        public String getName() {
            return name;
        }
    }

    public interface SecretInterface {
        String getSecret();
    }

    public static class SecretInterfaceImpl implements SecretInterface {
        @Override
        public String getSecret() {
            return "interface-secret";
        }
    }

    public static class CustomThread extends Thread {
        public String getCustomLabel() {
            return "thread-label";
        }
    }

    @Test
    public void defaultConfigurationEnablesMemberAccessPolicy() {
        FreemarkerManager manager = container.getInstance(FreemarkerManager.class);
        MockServletContext servletContext = new MockServletContext();

        Configuration config = manager.getConfiguration(servletContext);

        assertThat(config.getNewBuiltinClassResolver()).isSameAs(TemplateClassResolver.SAFER_RESOLVER);
        assertThat(config.getObjectWrapper()).isInstanceOf(StrutsBeanWrapper.class);
        StrutsBeanWrapper wrapper = (StrutsBeanWrapper) config.getObjectWrapper();
        assertThat(wrapper.getMemberAccessPolicy()).isInstanceOf(StrutsFreemarkerMemberAccessPolicy.class);
    }

    @Test
    public void memberAccessPolicyCanBeDisabledAndBlankStaysEnabled() {
        SecurityMemberAccessConfig config = container.getInstance(SecurityMemberAccessConfig.class);
        MockServletContext servletContext = new MockServletContext();

        FreemarkerManager manager = new FreemarkerManager();
        manager.setSecurityMemberAccessConfig(config);

        manager.setMemberAccessPolicyEnabled(" ");
        StrutsBeanWrapper blankWrapper = (StrutsBeanWrapper) manager.createObjectWrapper(servletContext);
        assertThat(blankWrapper.getMemberAccessPolicy()).isInstanceOf(StrutsFreemarkerMemberAccessPolicy.class);

        manager.setMemberAccessPolicyEnabled("false");
        StrutsBeanWrapper disabledWrapper = (StrutsBeanWrapper) manager.createObjectWrapper(servletContext);
        assertThat(disabledWrapper.getMemberAccessPolicy()).isInstanceOf(DefaultMemberAccessPolicy.class);
    }

    @Test
    public void blocksDangerousNewBuiltinClasses() throws Exception {
        Configuration config = createDefaultConfiguration();

        assertThatThrownBy(() -> render(config, "${'freemarker.template.utility.Execute'?new()}", Map.of()))
                .isInstanceOf(TemplateException.class);
    }

    @Test
    public void allowsReadOnlyServletContextAccessOnWrappedRequestsWhileBlockingDangerousMethods() throws Exception {
        Configuration config = createDefaultConfiguration();
        MockHttpServletRequest rawRequest = new MockHttpServletRequest();
        rawRequest.setContextPath("/app");
        StrutsRequestWrapper wrappedRequest = new StrutsRequestWrapper(rawRequest);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockHttpSession session = new MockHttpSession();
        Map<String, Object> model = Map.of(
                "req", wrappedRequest,
                "res", response,
                "session", session
        );

        assertThat(render(config, "${req.contextPath}", model)).isEqualTo("/app");
        assertThat(render(config, "${res.encodeURL('/home')}", model)).isEqualTo("/home");
        assertThat(render(config, "${session.id}", model)).isEqualTo(session.getId());

        assertThatThrownBy(() -> render(config, "${req.servletContext}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${req.getSession()}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${res.getWriter()}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${session.invalidate()}", model))
                .isInstanceOf(InvalidReferenceException.class);
    }

    @Test
    public void blocksExcludedClassesAndPackagesInTemplates() throws Exception {
        Configuration config = createDefaultConfiguration();
        Map<String, Object> model = new HashMap<>();
        model.put("bean", new SampleBean("ok"));
        model.put("file", new File("test.txt"));
        model.put("actionContext", ActionContext.getContext());
        model.put("container", container);
        model.put("customThread", new CustomThread());

        assertThat(render(config, "${bean.name}", model)).isEqualTo("ok");

        assertThatThrownBy(() -> render(config, "${file.getPath()}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${actionContext.getContainer()}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${container.getInstanceNames(bean)}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${customThread.getCustomLabel()}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${bean.getClass().forName('java.lang.Runtime')}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${bean.getClass().getClassLoader()}", model))
                .isInstanceOf(InvalidReferenceException.class);
    }

    @Test
    public void blocksClassesImplementingExcludedInterfaces() throws Exception {
        initDispatcher(Map.of(
                "struts.excludedClasses", SecretInterface.class.getName()
        ));
        Configuration config = createDefaultConfiguration();
        Map<String, Object> model = Map.of("secret", new SecretInterfaceImpl());

        assertThatThrownBy(() -> render(config, "${secret.getSecret()}", model))
                .isInstanceOf(InvalidReferenceException.class);
    }

    @Test
    public void narrowsStrutsUtilToSafeViewHelpers() throws Exception {
        Configuration config = createDefaultConfiguration();
        ValueStack stack = ActionContext.getContext().getValueStack();
        StrutsUtil strutsUtil = new StrutsUtil(stack, new MockHttpServletRequest(), new MockHttpServletResponse());
        Map<String, Object> model = Map.of("struts", strutsUtil);

        assertThat(render(config, "${struts.toStringSafe('hello')}", model)).isEqualTo("hello");
        assertThat(render(config, "${struts.urlEncode('a b')}", model)).isEqualTo("a+b");

        assertThatThrownBy(() -> render(config, "${struts.bean('java.lang.String')}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${struts.include('/secret.jsp')}", model))
                .isInstanceOf(InvalidReferenceException.class);
    }

    @Test
    public void narrowsValueStackAndOgnlContextToRequiredTemplateMethods() throws Exception {
        Configuration config = createDefaultConfiguration();
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.set("greeting", "hi");
        Map<String, Object> model = Map.of("stack", stack);

        assertThat(render(config, "${stack.findString('greeting')}", model)).isEqualTo("hi");
        assertThat(render(config, "${stack.context.containsKey('com.opensymphony.xwork2.util.ValueStack.ValueStack')?c}", model))
                .isIn("true", "false");

        assertThatThrownBy(() -> render(config, "${stack.getActionContext()}", model))
                .isInstanceOf(InvalidReferenceException.class);
        assertThatThrownBy(() -> render(config, "${stack.context.clear()}", model))
                .isInstanceOf(InvalidReferenceException.class);
    }

    @Test
    public void enforcesStaticFieldAndPackagePatternSettings() throws Exception {
        initDispatcher(Map.of(
                "struts.allowStaticFieldAccess", "false",
                "struts.excludedPackageNamePatterns", "org\\.apache\\.struts2\\.views\\.freemarker"
        ));
        SecurityMemberAccessConfig smaConfig = container.getInstance(SecurityMemberAccessConfig.class);

        StrutsFreemarkerMemberAccessPolicy policy =
                new StrutsFreemarkerMemberAccessPolicy(smaConfig, Configuration.VERSION_2_3_34);

        Method getName = SampleBean.class.getMethod("getName");
        assertThat(policy.forClass(SampleBean.class).isMethodExposed(getName)).isFalse();

        initDispatcher(Map.of(
                "struts.allowStaticFieldAccess", "false",
                "struts.excludedPackageNamePatterns", "org\\.apache\\.struts2\\.views\\.freemarker",
                "struts.excludedPackageExemptClasses", SampleBean.class.getName()
        ));
        SecurityMemberAccessConfig exemptConfig = container.getInstance(SecurityMemberAccessConfig.class);
        StrutsFreemarkerMemberAccessPolicy exemptPolicy =
                new StrutsFreemarkerMemberAccessPolicy(exemptConfig, Configuration.VERSION_2_3_34);
        ClassMemberAccessPolicy sampleBeanPolicy = exemptPolicy.forClass(SampleBean.class);

        assertThat(sampleBeanPolicy.isMethodExposed(getName)).isTrue();
        Field staticField = SampleBean.class.getField("STATIC_TOKEN");
        assertThat(sampleBeanPolicy.isFieldExposed(staticField)).isFalse();
    }

    private Configuration createDefaultConfiguration() {
        FreemarkerManager manager = container.getInstance(FreemarkerManager.class);
        return manager.getConfiguration(new MockServletContext());
    }

    private String render(Configuration config, String templateSource, Map<String, Object> model) throws Exception {
        Template template = new Template("test", new StringReader(templateSource), config);
        StringWriter out = new StringWriter();
        template.process(model, out);
        return out.toString();
    }
}
