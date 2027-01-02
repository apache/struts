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
package org.apache.struts2.dispatcher.mapper;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.apache.struts2.ServletActionContext;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.test.LogCapture;
import org.apache.struts2.views.jsp.StrutsMockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletRequest;

import org.apache.struts2.ActionContext;
import org.apache.struts2.config.Configuration;
import org.apache.struts2.config.ConfigurationManager;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.PackageConfig;
import org.apache.struts2.config.entities.ResultConfig;
import org.apache.struts2.config.impl.DefaultConfiguration;
import org.apache.struts2.config.StrutsXmlConfigurationProvider;
import org.apache.struts2.inject.Container;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DefaultActionMapper test case.
 */
public class DefaultActionMapperTest extends StrutsInternalTestCase {

    private static final String EXTENSION_CONFIG = "org/apache/struts2/config/providers/struts-extension.xml";
    private static final String EXTENSION_RELOAD_CONFIG = "org/apache/struts2/config/providers/struts-extension-reload.xml";
    private static final String EXTENSION_DEFAULT_ACTION_CONFIG = "org/apache/struts2/config/providers/struts-extension-default-action.xml";
    private static final String EXTENSION_BANG_CONFIG = "org/apache/struts2/config/providers/struts-extension-bang.xml";

    private MockHttpServletRequest req;
    private ConfigurationManager configManager;
    private Configuration config;

    @SuppressWarnings("rawtypes")
    protected void setUp() throws Exception {
        super.setUp();
        req = new MockHttpServletRequest();
        req.setParameters(new HashMap());
        req.setContextPath("/my/namespace");

        config = new DefaultConfiguration();
        PackageConfig pkg = new PackageConfig.Builder("myns")
            .namespace("/my/namespace").build();
        PackageConfig pkg2 = new PackageConfig.Builder("my").namespace("/my").build();
        config.addPackageConfig("mvns", pkg);
        config.addPackageConfig("my", pkg2);
        configManager = new ConfigurationManager(Container.DEFAULT_NAME) {
            public Configuration getConfiguration() {
                return config;
            }
        };
    }

    public void testSupportsDeclaredExtensions() {
        assertTrue(new DefaultActionMapper().supportsDeclaredExtensions());
    }

    public void testGetMapping() {
        req.setRequestURI("/my/namespace/actionName.action");
        req.setServletPath("/my/namespace/actionName.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/my/namespace", mapping.getNamespace());
        assertEquals("actionName", mapping.getName());
        assertNull(mapping.getMethod());
    }

    @SuppressWarnings("rawtypes")
    public void testGetMappingWithMethod() {
        req.setParameters(new HashMap());
        req.setRequestURI("/my/namespace/actionName!add.action");
        req.setServletPath("/my/namespace/actionName!add.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/my/namespace", mapping.getNamespace());
        assertEquals("actionName", mapping.getName());
        assertEquals("add", mapping.getMethod());
    }

    public void testGetMappingWithSlashedName() {

        req.setRequestURI("/my/foo/actionName.action");
        req.setServletPath("/my/foo/actionName.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setSlashesInActionNames("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/my", mapping.getNamespace());
        assertEquals("foo/actionName", mapping.getName());
        assertNull(mapping.getMethod());
    }

    public void testGetMappingWithSlashedNameAtRootButNoSlashPackage() {

        req.setRequestURI("/foo/actionName.action");
        req.setServletPath("/foo/actionName.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setSlashesInActionNames("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("", mapping.getNamespace());
        assertEquals("foo/actionName", mapping.getName());
        assertNull(mapping.getMethod());
    }

    public void testGetMappingWithSlashedNameAtRoot() {
        config = new DefaultConfiguration();
        PackageConfig pkg = new PackageConfig.Builder("myns")
            .namespace("/my/namespace").build();
        PackageConfig pkg2 = new PackageConfig.Builder("my").namespace("/my").build();
        PackageConfig pkg3 = new PackageConfig.Builder("root").namespace("/").build();
        config.addPackageConfig("mvns", pkg);
        config.addPackageConfig("my", pkg2);
        config.addPackageConfig("root", pkg3);
        configManager = new ConfigurationManager(Container.DEFAULT_NAME) {
            public Configuration getConfiguration() {
                return config;
            }
        };

        req.setRequestURI("/foo/actionName.action");
        req.setServletPath("/foo/actionName.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setSlashesInActionNames("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/", mapping.getNamespace());
        assertEquals("foo/actionName", mapping.getName());
        assertNull(mapping.getMethod());
    }


    public void testGetMappingWithNamespaceSlash() {

        req.setRequestURI("/my-hh/abc.action");
        req.setServletPath("/my-hh/abc.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("", mapping.getNamespace());
        assertEquals("abc", mapping.getName());



        mapper = new DefaultActionMapper();
        mapper.setSlashesInActionNames("true");
        mapping = mapper.getMapping(req, configManager);

        assertEquals("", mapping.getNamespace());
        assertEquals("my-hh/abc", mapping.getName());
    }

    public void testGetMappingWithUnknownNamespace() {
        req.setRequestURI("/bo/foo/actionName.action");
        req.setServletPath("/bo/foo/actionName.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("", mapping.getNamespace());
        assertEquals("actionName", mapping.getName());
        assertNull(mapping.getMethod());
    }

    public void testGetMappingWithUnknownNamespaceButFullNamespaceSelect() {
        req.setRequestURI("/bo/foo/actionName.action");
        req.setServletPath("/bo/foo/actionName.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAlwaysSelectFullNamespace("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/bo/foo", mapping.getNamespace());
        assertEquals("actionName", mapping.getName());
        assertNull(mapping.getMethod());
    }

    public void testGetMappingWithActionName_methodAndName() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping mapping = mapper.getMappingFromActionName("actionName!add");
        assertEquals("actionName", mapping.getName());
        assertEquals("add", mapping.getMethod());
    }

    public void testGetMappingWithActionName_name() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping mapping = mapper.getMappingFromActionName("actionName");
        assertEquals("actionName", mapping.getName());
        assertNull(mapping.getMethod());
    }

    public void testGetMappingWithActionName_noDynamicMethod() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("false");
        ActionMapping mapping = mapper.getMappingFromActionName("actionName!add");
        assertEquals("actionName!add", mapping.getName());
        assertNull(mapping.getMethod());
    }

    public void testGetMappingWithActionName_noDynamicMethodColonPrefix() {

        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put(DefaultActionMapper.METHOD_PREFIX + "someMethod", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(parameterMap);
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setAllowDynamicMethodCalls("false");
        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertEquals("someServletPath", actionMapping.getName());
        assertNull(actionMapping.getMethod());
    }

    public void testGetMappingWithActionName_null() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping mapping = mapper.getMappingFromActionName(null);
        assertNull(mapping);
    }

    @SuppressWarnings("rawtypes")
    public void testGetUri() {
        req.setParameters(new HashMap());
        req.setRequestURI("/my/namespace/actionName.action");
        req.setServletPath("/my/namespace/actionName.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping mapping = mapper.getMapping(req, configManager);
        assertEquals("/my/namespace/actionName.action", mapper.getUriFromActionMapping(mapping));
    }

    @SuppressWarnings("rawtypes")
    public void testGetUriWithPathParametersStrippedByTheContainer() {
        req.setParameters(new HashMap());
        req.setRequestURI("/my/namespace/actionName.action;abc=123rty56");
        req.setServletPath("/my/namespace/actionName.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping mapping = mapper.getMapping(req, configManager);
        assertEquals("/my/namespace/actionName.action", mapper.getUriFromActionMapping(mapping));
    }

    @SuppressWarnings("rawtypes")
    public void testSemicolonInTheServletPathIsNotSpecial() {
        req.setParameters(new HashMap());
        req.setRequestURI("/my/namespace/actionName.action;abc=123rty56");
        req.setServletPath("/my/namespace/actionName.action;abc=123rty56");

        DefaultActionMapper mapper = new DefaultActionMapper();
        assertNull(mapper.getMapping(req, configManager));
    }

    @SuppressWarnings("rawtypes")
    public void testGetUriWithMethod() {
        req.setParameters(new HashMap());
        req.setRequestURI("/my/namespace/actionName!add.action");
        req.setServletPath("/my/namespace/actionName!add.action");



        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/my/namespace/actionName!add.action", mapper.getUriFromActionMapping(mapping));
    }

    public void testGetUriWithOriginalExtension() {
        ActionMapping mapping = new ActionMapping("actionName", "/ns", null, new HashMap<>());

        ActionMapping orig = new ActionMapping();
        orig.setExtension("foo");
        ActionContext.getContext().put(ServletActionContext.ACTION_MAPPING, orig);

        DefaultActionMapper mapper = new DefaultActionMapper();
        assertEquals("/ns/actionName.foo", mapper.getUriFromActionMapping(mapping));
    }

    @SuppressWarnings("rawtypes")
    public void testGetMappingWithNoExtension() {
        req.setParameters(new HashMap());
        req.setRequestURI("/my/namespace/actionName");
        req.setServletPath("/my/namespace/actionName");



        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions("");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/my/namespace", mapping.getNamespace());
        assertEquals("actionName", mapping.getName());
        assertNull(mapping.getMethod());
    }

    @SuppressWarnings("rawtypes")
    public void testGetMappingWithNoExtensionButUriHasExtension() {
        req.setParameters(new HashMap());
        req.setRequestURI("/my/namespace/actionName.html");
        req.setServletPath("/my/namespace/actionName.html");



        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions("");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/my/namespace", mapping.getNamespace());
        assertEquals("actionName.html", mapping.getName());
        assertNull(mapping.getMethod());
    }

    // =============================
    // === test name & namespace ===
    // =============================

    public void testParseNameAndNamespace1() {
        ActionMapping actionMapping = new ActionMapping();

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.parseNameAndNamespace("someAction", actionMapping, configManager);

        assertEquals(actionMapping.getName(), "someAction");
        assertEquals(actionMapping.getNamespace(), "");
    }

    public void testParseNameAndNamespace2() {
        ActionMapping actionMapping = new ActionMapping();

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.parseNameAndNamespace("/someAction", actionMapping, configManager);

        assertEquals(actionMapping.getName(), "someAction");
        assertEquals(actionMapping.getNamespace(), "/");
    }

    public void testParseNameAndNamespace3() {
        ActionMapping actionMapping = new ActionMapping();

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.parseNameAndNamespace("/my/someAction", actionMapping, configManager);

        assertEquals(actionMapping.getName(), "someAction");
        assertEquals(actionMapping.getNamespace(), "/my");
    }

    public void testParseNameAndNamespace_NoSlashes() {
        ActionMapping actionMapping = new ActionMapping();

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setSlashesInActionNames("false");
        defaultActionMapper.parseNameAndNamespace("/foo/someAction", actionMapping, configManager);

        assertEquals(actionMapping.getName(), "someAction");
        assertEquals(actionMapping.getNamespace(), "");
    }

    public void testParseNameAndNamespace_AllowSlashes() {
        ActionMapping actionMapping = new ActionMapping();

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setSlashesInActionNames("true");
        defaultActionMapper.parseNameAndNamespace("/foo/someAction", actionMapping, configManager);

        assertEquals(actionMapping.getName(), "foo/someAction");
        assertEquals(actionMapping.getNamespace(), "");
    }


    // ===========================
    // === test special prefix ===
    // ===========================

    public void testActionPrefixWhenDisabled() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "myAction", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(parameterMap);
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertEquals("someServletPath", actionMapping.getName());
    }

    public void testActionPrefixWhenEnabled() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "myAction", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(parameterMap);
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setAllowActionPrefix("true");
        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertEquals("myAction", actionMapping.getName());
    }

    public void testActionPrefixWhenSlashesAndCrossNamespaceDisabled() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "my/Action", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(parameterMap);
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setAllowActionPrefix("true");
        defaultActionMapper.setSlashesInActionNames("true");
        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertEquals("my/Action", actionMapping.getName());
    }

    public void testActionPrefixWhenSlashesButSlashesDisabledAndCrossNamespaceDisabled() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "my/Action", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(parameterMap);
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setAllowActionPrefix("true");
        defaultActionMapper.setSlashesInActionNames("false");
        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertEquals("Action", actionMapping.getName());
    }

    public void testActionPrefix_fromImageButton() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "myAction", "");
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "myAction.x", "");
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "myAction.y", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(parameterMap);
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setAllowActionPrefix("true");
        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertEquals("myAction", actionMapping.getName());
    }

    public void testActionPrefix_fromIEImageButton() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "myAction.x", "");
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "myAction.y", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(parameterMap);
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setAllowActionPrefix("true");
        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertEquals("myAction", actionMapping.getName());
    }

    public void testActionPrefix() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put("action:" + "next", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setServletPath("/index.action");
        request.setParameterMap(parameterMap);

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setContainer(container);
        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertNotNull(actionMapping);
        assertEquals("/", actionMapping.getNamespace());
        assertEquals("index", actionMapping.getName());
        assertNull(actionMapping.getMethod());
    }

    public void testActionPrefixWhenAllowed() {
        config = new DefaultConfiguration();
        PackageConfig pkg = new PackageConfig.Builder("test")
            .namespace("/test")
            .addActionConfig("execute", new ActionConfig.Builder("test", "index", "org.test.TestAction")
                .methodName("execute")
                .addAllowedMethod("execute")
                .build())
            .addActionConfig("next", new ActionConfig.Builder("test", "next", "org.test.TestAction")
                .methodName("next")
                .addAllowedMethod("next")
                .addResultConfig(new ResultConfig.Builder("next", "org.test.TestResult")
                    .build())
                .build())
            .build();

        config.addPackageConfig("test", pkg);


        configManager = new ConfigurationManager(Container.DEFAULT_NAME) {
            public Configuration getConfiguration() {
                return config;
            }
        };

        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put("action:" + "next", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setServletPath("/test/index.action");
        request.setParameterMap(parameterMap);

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setContainer(container);
        defaultActionMapper.setAllowActionPrefix("true");

        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertNotNull(actionMapping);
        assertEquals("/test", actionMapping.getNamespace());
        assertEquals("next", actionMapping.getName());
        assertEquals("next", actionMapping.getMethod());
    }

    public void testActionPrefixWithBangWhenAllowed() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put("action:" + "next!another", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setServletPath("/index.action");
        request.setParameterMap(parameterMap);

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setContainer(container);
        defaultActionMapper.setAllowActionPrefix("true");
        defaultActionMapper.setAllowDynamicMethodCalls("true");

        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertNotNull(actionMapping);
        assertEquals("/", actionMapping.getNamespace());
        assertEquals("next", actionMapping.getName());
        assertEquals("another", actionMapping.getMethod());
    }

    public void testMethodPrefixWhenAllowed() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put("method:" + "another", "");

        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setServletPath("/index.action");
        request.setParameterMap(parameterMap);

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.setContainer(container);
        defaultActionMapper.setAllowDynamicMethodCalls("true");

        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertNotNull(actionMapping);
        assertEquals("/", actionMapping.getNamespace());
        assertEquals("index", actionMapping.getName());
        assertEquals("another", actionMapping.getMethod());
    }

    public void testCustomActionPrefix() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put("foo:myAction", "");

        final StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(parameterMap);
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper defaultActionMapper = new DefaultActionMapper();
        defaultActionMapper.addParameterAction("foo", (key, mapping) -> mapping.setName("myAction"));
        ActionMapping actionMapping = defaultActionMapper.getMapping(request, configManager);

        assertEquals(actionMapping.getName(), "myAction");
    }

    public void testDropExtension() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        String name = mapper.dropExtension("foo.action", new ActionMapping());
        assertEquals("Name not right: " + name, "foo", name);

        name = mapper.dropExtension("foo.action.action", new ActionMapping());
        assertEquals("Name not right: " + name, "foo.action", name);

    }

    public void testDropExtensionWhenBlank() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions("action,,");
        String name = mapper.dropExtension("foo.action", new ActionMapping());
        assertEquals("Name not right: " + name, "foo", name);
        name = mapper.dropExtension("foo", new ActionMapping());
        assertEquals("Name not right: " + name, "foo", name);
        assertNull(mapper.dropExtension("foo.bar", new ActionMapping()));
        assertNull(mapper.dropExtension("foo.", new ActionMapping()));
    }

    public void testDropExtensionEmbeddedDot() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions("action,,");

        String name = mapper.dropExtension("/foo/bar-1.0/baz.action", new ActionMapping());
        assertEquals("Name not right: " + name, "/foo/bar-1.0/baz", name);

        name = mapper.dropExtension("/foo/bar-1.0/baz", new ActionMapping());
        assertEquals("Name not right: " + name, "/foo/bar-1.0/baz", name);
    }

    public void testGetUriFromActionMapper1() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setMethod("myMethod");
        actionMapping.setName("myActionName");
        actionMapping.setNamespace("/myNamespace");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myNamespace/myActionName!myMethod.action", uri);
    }

    public void testGetUriFromActionMapper2() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setMethod("myMethod");
        actionMapping.setName("myActionName");
        actionMapping.setNamespace("/");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName!myMethod.action", uri);
    }

    public void testGetUriFromActionMapper3() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setMethod("myMethod");
        actionMapping.setName("myActionName");
        actionMapping.setNamespace("");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName!myMethod.action", uri);
    }

    public void testGetUriFromActionMapper4() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setName("myActionName");
        actionMapping.setNamespace("");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName.action", uri);
    }

    public void testGetUriFromActionMapper5() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setName("myActionName");
        actionMapping.setNamespace("/");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName.action", uri);
    }

    public void testGetUriFromActionMapper6() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setMethod("myMethod");
        actionMapping.setName("myActionName?test=bla");
        actionMapping.setNamespace("/myNamespace");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myNamespace/myActionName!myMethod.action?test=bla", uri);
    }

    public void testGetUriFromActionMapper7() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setMethod("myMethod");
        actionMapping.setName("myActionName?test=bla");
        actionMapping.setNamespace("/");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName!myMethod.action?test=bla", uri);
    }

    public void testGetUriFromActionMapper8() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setMethod("myMethod");
        actionMapping.setName("myActionName?test=bla");
        actionMapping.setNamespace("");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName!myMethod.action?test=bla", uri);
    }

    public void testGetUriFromActionMapperWithDisabledDMI() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setMethod("myMethod");
        actionMapping.setName("myActionName?test=bla");
        actionMapping.setNamespace("");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName.action?test=bla", uri);
    }

    public void testGetUriFromActionMapper9() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setName("myActionName?test=bla");
        actionMapping.setNamespace("");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName.action?test=bla", uri);
    }

    public void testGetUriFromActionMapper10() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setName("myActionName?test=bla");
        actionMapping.setNamespace("/");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName.action?test=bla", uri);
    }

    public void testGetUriFromActionMapper11() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setName("myActionName.action");
        actionMapping.setNamespace("/");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName.action", uri);
    }

    public void testGetUriFromActionMapper12() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setName("myActionName.action");
        actionMapping.setNamespace("/");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myActionName.action", uri);
    }

    public void testGetUriFromActionMapper_justActionAndMethod() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setMethod("myMethod");
        actionMapping.setName("myActionName");
        actionMapping.setExtension("");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("myActionName!myMethod", uri);
    }

    public void testGetUriFromActionMapperWhenBlankExtension() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions(",");
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping actionMapping = new ActionMapping();
        actionMapping.setMethod("myMethod");
        actionMapping.setName("myActionName");
        actionMapping.setNamespace("/myNamespace");
        String uri = mapper.getUriFromActionMapping(actionMapping);

        assertEquals("/myNamespace/myActionName!myMethod", uri);
    }

    public void testSetExtension() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions("");
        assertNull(mapper.extensions);
        mapper.setExtensions(null);
        assertNull(mapper.extensions);

        mapper.setExtensions(",xml");
        assertEquals(Arrays.asList("", "xml"), mapper.extensions);

        mapper.setExtensions("html,xml,");
        assertEquals(Arrays.asList("html", "xml", ""), mapper.extensions);

        mapper.setExtensions("html,,xml");
        assertEquals(Arrays.asList("html", "", "xml"), mapper.extensions);

        mapper.setExtensions("xml");
        assertEquals(Collections.singletonList("xml"), mapper.extensions);

        mapper.setExtensions(",");
        assertEquals(Collections.singletonList(""), mapper.extensions);


    }

    public void testAllowedNamespaceNames() {
        DefaultActionMapper mapper = new DefaultActionMapper();

        String namespace = "/";
        assertEquals(namespace, mapper.cleanupNamespaceName(namespace));

        namespace = "${namespace}";
        assertNull(mapper.cleanupNamespaceName(namespace));

        namespace = "${${%{namespace}}}";
        assertNull(mapper.cleanupNamespaceName(namespace));

        namespace = "${#foo='namespace',#foo}";
        assertNull(mapper.cleanupNamespaceName(namespace));

        namespace = "/test-namespace/namespace/";
        assertEquals("/test-namespace/namespace/", mapper.cleanupNamespaceName(namespace));

        namespace = "/test_namespace/namespace-test/";
        assertEquals("/test_namespace/namespace-test/", mapper.cleanupNamespaceName(namespace));

        namespace = "/test_namespace/namespace.test/";
        assertEquals("/test_namespace/namespace.test/", mapper.cleanupActionName(namespace));
    }

    public void testRejectedNamesDoNotInjectLineBreaksIntoLog() {
        DefaultActionMapper mapper = new DefaultActionMapper();

        try (LogCapture logs = new LogCapture(DefaultActionMapper.class)) {
            mapper.cleanupNamespaceName("/ns\n12:00:00 ERROR forged");
            mapper.cleanupActionName("action\r\n12:00:00 ERROR forged");
            mapper.cleanupMethodName("method\n12:00:00 ERROR forged");

            assertEquals(3, logs.messages().size());
            for (String message : logs.messages()) {
                assertTrue(message, message.contains("12:00:00 ERROR forged"));
                assertFalse(message, message.contains("\n") || message.contains("\r"));
            }
        }
    }

    public void testAllowedActionNames() {
        DefaultActionMapper mapper = new DefaultActionMapper();

        String actionName = "action";
        assertEquals(actionName, mapper.cleanupActionName(actionName));

        actionName = "${action}";
        assertEquals(mapper.defaultActionName, mapper.cleanupActionName(actionName));

        actionName = "${${%{action}}}";
        assertEquals(mapper.defaultActionName, mapper.cleanupActionName(actionName));

        actionName = "${#foo='action',#foo}";
        assertEquals(mapper.defaultActionName, mapper.cleanupActionName(actionName));

        actionName = "test-action";
        assertEquals("test-action", mapper.cleanupActionName(actionName));

        actionName = "test_action";
        assertEquals("test_action", mapper.cleanupActionName(actionName));

        actionName = "test!bar.action";
        assertEquals("test!bar.action", mapper.cleanupActionName(actionName));
    }

    public void testAllowedMethodNames() {
        DefaultActionMapper mapper = new DefaultActionMapper();

        assertEquals("", mapper.cleanupMethodName(""));
        assertEquals("test", mapper.cleanupMethodName("test"));
        assertEquals("test_method", mapper.cleanupMethodName("test_method"));
        assertEquals("_test", mapper.cleanupMethodName("_test"));
        assertEquals("test1", mapper.cleanupMethodName("test1"));

        assertEquals(mapper.defaultMethodName, mapper.cleanupMethodName("2test"));
        assertEquals(mapper.defaultMethodName, mapper.cleanupMethodName("%{exp}"));
        assertEquals(mapper.defaultMethodName, mapper.cleanupMethodName("${%{foo}}"));
        assertEquals(mapper.defaultMethodName, mapper.cleanupMethodName("${#foo='method',#foo}"));
    }

    public void testTestAllowedNamespaceName() {
        // give
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowedNamespaceNames("[a-z/]*");

        // when
        String result = mapper.cleanupNamespaceName("/ns");

        // then
        assertEquals("/ns", result);
    }

    @SuppressWarnings("removal")
    public void testNamespaceNotAllowedIsRefusedWhateverTheDefaultNamespaceName() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowedNamespaceNames("[a-z/]*");
        mapper.setDefaultNamespaceName("/ns");

        assertNull(mapper.cleanupNamespaceName("/ns2"));
    }

    public void testParseNameAndNamespaceLeavesMappingUntouchedWhenNamespaceIsNotAllowed() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAlwaysSelectFullNamespace("true");
        ActionMapping mapping = new ActionMapping();

        mapper.parseNameAndNamespace("/my/a~b/actionName", mapping, configManager);

        assertNull(mapping.getNamespace());
        assertNull(mapping.getName());
    }

    public void testGetMappingWithNamespaceNotAllowedGivesNoMapping() {
        req.setRequestURI("/my/a~b/actionName.action");
        req.setServletPath("/my/a~b/actionName.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAlwaysSelectFullNamespace("true");

        assertNull(mapper.getMapping(req, configManager));
    }

    public void testGetMappingWithDeclaredNamespaceNotAllowedGivesNoMapping() {
        config.addPackageConfig("tilde", new PackageConfig.Builder("tilde").namespace("/a~b").build());
        req.setRequestURI("/a~b/actionName.action");
        req.setServletPath("/a~b/actionName.action");

        DefaultActionMapper mapper = new DefaultActionMapper();

        assertNull(mapper.getMapping(req, configManager));
    }

    public void testGetMappingWithNamespaceNotAllowedGivesNoMappingForActionPrefix() {
        Map<String, Object> parameterMap = new HashMap<>();
        parameterMap.put(DefaultActionMapper.ACTION_PREFIX + "myAction", "");
        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(parameterMap);
        request.setServletPath("/my/a~b/actionName.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAlwaysSelectFullNamespace("true");
        mapper.setAllowActionPrefix("true");

        assertNull(mapper.getMapping(request, configManager));
    }

    public void testTestAllowedActionName() {
        // give
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowedActionNames("[a-z]*");

        // when
        String result = mapper.cleanupActionName("action");

        // then
        assertEquals("action", result);
    }

    public void testTestAllowedActionNameAndFallbackToDefault() {
        // give
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowedActionNames("[a-z]*");
        mapper.setDefaultActionName("error");

        // when
        String result = mapper.cleanupActionName("action2");

        // then
        assertEquals("error", result);
    }

    public void testNotAllowedActionNameIsRefusedWhenEnabled() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowedActionNames("[a-z]*");
        mapper.setDefaultActionName("error");
        mapper.setRefuseNotAllowedActionNames("true");

        try (LogCapture logs = new LogCapture(DefaultActionMapper.class)) {
            assertNull(mapper.cleanupActionName("action2"));

            assertEquals(1, logs.messages().size());
            assertTrue(logs.messages().get(0), logs.messages().get(0).contains("will not be mapped to an action"));
        }
        assertEquals("action", mapper.cleanupActionName("action"));
    }

    public void testGetMappingWithNotAllowedActionNameUsesDefaultActionByDefault() {
        req.setRequestURI("/my/namespace/a~b.action");
        req.setServletPath("/my/namespace/a~b.action");

        ActionMapping mapping = new DefaultActionMapper().getMapping(req, configManager);

        assertEquals("/my/namespace", mapping.getNamespace());
        assertEquals("index", mapping.getName());
    }

    public void testGetMappingWithNotAllowedActionNameGivesNoMappingWhenEnabled() {
        req.setRequestURI("/my/namespace/a~b.action");
        req.setServletPath("/my/namespace/a~b.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setRefuseNotAllowedActionNames("true");

        assertNull(mapper.getMapping(req, configManager));
    }

    public void testGetMappingWithNotAllowedActionNameGivesNoMappingWhenEnabledWithAlwaysSelectFullNamespace() {
        req.setRequestURI("/my/other/a~b.action");
        req.setServletPath("/my/other/a~b.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAlwaysSelectFullNamespace("true");
        mapper.setRefuseNotAllowedActionNames("true");

        assertNull(mapper.getMapping(req, configManager));
    }

    public void testGetMappingWithAllowedActionNameIsUnchangedWhenEnabled() {
        req.setRequestURI("/my/namespace/actionName.action");
        req.setServletPath("/my/namespace/actionName.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setRefuseNotAllowedActionNames("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/my/namespace", mapping.getNamespace());
        assertEquals("actionName", mapping.getName());
        assertNull(mapping.getMethod());
    }

    public void testGetMappingWithEmptyActionNameIsUnchangedWhenEnabled() {
        req.setRequestURI("/my/namespace/");
        req.setServletPath("/my/namespace/");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setRefuseNotAllowedActionNames("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/my/namespace", mapping.getNamespace());
        assertEquals("", mapping.getName());
    }

    public void testGetMappingWithBangAndAllowedActionNameIsUnchangedWhenEnabled() {
        req.setRequestURI("/my/namespace/actionName!add.action");
        req.setServletPath("/my/namespace/actionName!add.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowDynamicMethodCalls("true");
        mapper.setRefuseNotAllowedActionNames("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("actionName", mapping.getName());
        assertEquals("add", mapping.getMethod());
    }

    public void testActionPrefixWithNotAllowedActionNameUsesDefaultActionByDefault() {
        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(Map.of(DefaultActionMapper.ACTION_PREFIX + "a~b", ""));
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowActionPrefix("true");
        ActionMapping mapping = mapper.getMapping(request, configManager);

        assertEquals("index", mapping.getName());
    }

    public void testActionPrefixWithNotAllowedActionNameGivesNoMappingWhenEnabled() {
        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(Map.of(DefaultActionMapper.ACTION_PREFIX + "a~b", ""));
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowActionPrefix("true");
        mapper.setRefuseNotAllowedActionNames("true");

        assertNull(mapper.getMapping(request, configManager));
    }

    public void testActionPrefixWithAllowedActionNameIsUnchangedWhenEnabled() {
        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(Map.of(DefaultActionMapper.ACTION_PREFIX + "myAction", ""));
        request.setServletPath("/someServletPath.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowActionPrefix("true");
        mapper.setRefuseNotAllowedActionNames("true");
        ActionMapping mapping = mapper.getMapping(request, configManager);

        assertEquals("myAction", mapping.getName());
    }

    public void testNotAllowedActionNameInPathGivesNoMappingWhenEnabledEvenWithAllowedActionPrefix() {
        StrutsMockHttpServletRequest request = new StrutsMockHttpServletRequest();
        request.setParameterMap(Map.of(DefaultActionMapper.ACTION_PREFIX + "myAction", ""));
        request.setServletPath("/a~b.action");

        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowActionPrefix("true");
        mapper.setRefuseNotAllowedActionNames("true");

        assertNull(mapper.getMapping(request, configManager));
    }

    public void testRefuseNotAllowedActionNamesIsOffInDefaultConfiguration() {
        req.setRequestURI("/my/namespace/a~b.action");
        req.setServletPath("/my/namespace/a~b.action");

        ActionMapper mapper = container.getInstance(ActionMapper.class);

        assertEquals("index", mapper.getMapping(req, configManager).getName());
    }

    public void testRefuseNotAllowedActionNamesIsReadFromConfiguration() {
        initDispatcher(Map.of(StrutsConstants.STRUTS_MAPPER_REFUSE_NOT_ALLOWED_ACTION_NAMES, "true"));
        req.setRequestURI("/my/namespace/a~b.action");
        req.setServletPath("/my/namespace/a~b.action");

        ActionMapper mapper = container.getInstance(ActionMapper.class);

        assertNull(mapper.getMapping(req, configManager));
    }

    public void testTestAllowedMethodName() {
        // give
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowedMethodNames("[a-z]*");

        // when
        String result = mapper.cleanupMethodName("execute");

        // then
        assertEquals("execute", result);
    }

    public void testTestAllowedMethodNameAndFallbackToDefault() {
        // give
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setAllowedMethodNames("[a-z]*");
        mapper.setDefaultMethodName("error");

        // when
        String result = mapper.cleanupMethodName("execute2");

        // then
        assertEquals("error", result);
    }

    public void testDeclaredExtensionClaimedForResolvingAction() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));

        ActionMapping mapping = mapDeclared(declaredMapper(), "/child/inherits.html");

        assertThat(mapping.getName()).isEqualTo("inherits");
        assertThat(mapping.getNamespace()).isEqualTo("/child");
        assertThat(mapping.getExtension()).isEqualTo("html");
    }

    public void testDeclaredExtensionNotClaimedForStaticFile() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));

        assertThat(mapDeclared(declaredMapper(), "/index.html")).isNull();
    }

    public void testDeclaredOnlyExtensionNotClaimedForUndeclaredAction() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));

        assertThat(mapDeclared(declaredMapper(), "/plain/undeclared.html")).isNull();
    }

    public void testDeclaredActionClaimsOtherDeclaredExtension() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));

        ActionMapping mapping = mapDeclared(declaredMapper(), "/child/inherits.json");

        assertThat(mapping.getName()).isEqualTo("inherits");
        assertThat(mapping.getExtension()).isEqualTo("json");
    }

    public void testGlobalExtensionUnchanged() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));

        ActionMapping mapping = mapDeclared(declaredMapper(), "/plain/undeclared.action");

        assertThat(mapping.getName()).isEqualTo("undeclared");
        assertThat(mapping.getExtension()).isEqualTo("action");
    }

    public void testDmiNameWithDeclaredExtension() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));
        DefaultActionMapper mapper = declaredMapper();
        mapper.setAllowDynamicMethodCalls("true");

        ActionMapping mapping = mapDeclared(mapper, "/child/inherits!foo.html");

        assertThat(mapping.getName()).isEqualTo("inherits");
        assertThat(mapping.getMethod()).isEqualTo("foo");
        assertThat(mapping.getExtension()).isEqualTo("html");
    }

    public void testNamespaceFallbackWithDeclaredExtension() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));
        assertThat(configurationManager.getConfiguration().getRuntimeConfiguration().getActionConfig("/other", "thing")).isNotNull();

        ActionMapping mapping = mapDeclared(declaredMapper(), "/other/thing.html");

        assertThat(mapping.getName()).isEqualTo("thing");
        assertThat(mapping.getExtension()).isEqualTo("html");
    }

    public void testWildcardWithDeclaredExtension() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));

        ActionMapping mapping = mapDeclared(declaredMapper(), "/wild/edit_user.html");

        assertThat(mapping.getName()).isEqualTo("edit_user");
        assertThat(mapping.getExtension()).isEqualTo("html");
    }

    public void testGlobalNullStillStripsDeclared() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions("");

        ActionMapping declared = mapDeclared(mapper, "/child/inherits.html");
        assertThat(declared.getName()).isEqualTo("inherits");
        assertThat(declared.getExtension()).isEqualTo("html");

        ActionMapping literal = mapDeclared(mapper, "/plain/foo.bar");
        assertThat(literal.getName()).isEqualTo("foo.bar");
        assertThat(literal.getExtension()).isNull();
    }

    public void testCacheFollowsReload() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));
        DefaultActionMapper mapper = declaredMapper();
        assertThat(mapDeclared(mapper, "/child/inherits.html")).isNotNull();

        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_RELOAD_CONFIG));

        assertThat(mapDeclared(mapper, "/child/inherits.html")).isNull();
        assertThat(mapDeclared(mapper, "/child/inherits.json").getExtension()).isEqualTo("json");
    }

    public void testDeclaringDefaultActionDoesNotClaimStaticFile() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_DEFAULT_ACTION_CONFIG));

        assertThat(mapDeclared(declaredMapper(), "/docs/manual.html")).isNull();
        assertThat(mapDeclared(declaredMapper(), "/manual.html")).isNull();
    }

    public void testDeclaringDefaultActionClaimsItsOwnName() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_DEFAULT_ACTION_CONFIG));

        ActionMapping mapping = mapDeclared(declaredMapper(), "/index.html");

        assertThat(mapping.getName()).isEqualTo("index");
        assertThat(mapping.getExtension()).isEqualTo("html");
    }

    public void testWildcardBesideDeclaringDefaultActionStillClaimed() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_DEFAULT_ACTION_CONFIG));

        ActionMapping mapping = mapDeclared(declaredMapper(), "/edit_user.html");

        assertThat(mapping.getName()).isEqualTo("edit_user");
        assertThat(mapping.getExtension()).isEqualTo("html");
    }

    public void testDeclaredEmptyExtensionReachableWhenGlobalListLacksIt() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions("action");

        ActionMapping mapping = mapDeclared(mapper, "/plain/none");

        assertThat(mapping.getName()).isEqualTo("none");
        assertThat(mapping.getNamespace()).isEqualTo("/plain");
        assertThat(mapping.getExtension()).isNull();
    }

    public void testUndeclaredActionStaysUnreachableWithoutExtensionWhenGlobalListLacksEmpty() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_CONFIG));
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions("action");

        assertThat(mapDeclared(mapper, "/plain/undeclared")).isNull();
        assertThat(mapDeclared(mapper, "/plain/undeclared.action").getName()).isEqualTo("undeclared");
    }

    public void testDeclaringDefaultActionDoesNotClaimDisallowedName() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_DEFAULT_ACTION_CONFIG));

        assertThat(mapDeclared(declaredMapper(), "/manual(1).html")).isNull();
    }

    public void testDeclaringDefaultActionDoesNotClaimDisallowedNameWithSlashes() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_DEFAULT_ACTION_CONFIG));
        DefaultActionMapper mapper = declaredMapper();
        mapper.setSlashesInActionNames("true");

        assertThat(mapDeclared(mapper, "/x(1)/index.html")).isNull();
    }

    public void testDeclaringDefaultActionClaimsItsOwnNameWithSlashes() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_DEFAULT_ACTION_CONFIG));
        DefaultActionMapper mapper = declaredMapper();
        mapper.setSlashesInActionNames("true");

        ActionMapping mapping = mapDeclared(mapper, "/index.html");

        assertThat(mapping.getName()).isEqualTo("index");
        assertThat(mapping.getExtension()).isEqualTo("html");
    }

    public void testDeclaredExtensionClaimedForLiteralBangNameWithoutDmi() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_BANG_CONFIG));

        ActionMapping mapping = mapDeclared(declaredMapper(), "/bang-only/report!daily.html");

        assertThat(mapping.getName()).isEqualTo("report!daily");
        assertThat(mapping.getMethod()).isNull();
        assertThat(mapping.getExtension()).isEqualTo("html");
    }

    public void testDeclaredExtensionClaimedForDmiName() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_BANG_CONFIG));
        DefaultActionMapper mapper = declaredMapper();
        mapper.setAllowDynamicMethodCalls("true");

        ActionMapping mapping = mapDeclared(mapper, "/dmi/report!daily.html");

        assertThat(mapping.getName()).isEqualTo("report");
        assertThat(mapping.getMethod()).isEqualTo("daily");
        assertThat(mapping.getExtension()).isEqualTo("html");
    }

    public void testDeclaredExtensionProbeSplitsDmiNameAtLastBang() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(EXTENSION_BANG_CONFIG));
        DefaultActionMapper mapper = declaredMapper();
        mapper.setAllowDynamicMethodCalls("true");

        assertThat(mapDeclared(mapper, "/dmi/report!x!daily.html")).isNull();
    }

    private DefaultActionMapper declaredMapper() {
        DefaultActionMapper mapper = new DefaultActionMapper();
        mapper.setExtensions("action,");
        return mapper;
    }

    private ActionMapping mapDeclared(DefaultActionMapper mapper, String uri) {
        req.setRequestURI(uri);
        req.setServletPath(uri);
        return mapper.getMapping(req, configurationManager);
    }

}
