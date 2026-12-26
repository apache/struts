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
package org.apache.struts2.rest;

import org.apache.struts2.config.Configuration;
import org.apache.struts2.config.ConfigurationManager;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.PackageConfig;
import org.apache.struts2.config.impl.DefaultConfiguration;
import org.apache.struts2.inject.Container;
import org.junit.Before;
import org.junit.Test;
import org.apache.struts2.dispatcher.mapper.ActionMapping;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class RestActionMapperTest {

    private RestActionMapper mapper;
    private ConfigurationManager configManager;
    private Configuration config;
    private MockHttpServletRequest req;
    private String allowDynamicMethodInvocation = "true";

    @Before
    public void setUp() throws Exception {
        req = new MockHttpServletRequest();
        req.setContextPath("/myapp");
        req.setMethod("GET");

        mapper = new RestActionMapper();

        config = new DefaultConfiguration();
        PackageConfig pkg = new PackageConfig.Builder("myns").namespace("/animals").build();
        PackageConfig pkg2 = new PackageConfig.Builder("my").namespace("/my").build();
        config.addPackageConfig("mvns", pkg);
        config.addPackageConfig("my", pkg2);
        configManager = new ConfigurationManager(Container.DEFAULT_NAME) {
            public Configuration getConfiguration() {
                return config;
            }
        };
    }

    @Test
    public void testDoesNotSupportDeclaredExtensions() {
        assertFalse(mapper.supportsDeclaredExtensions());
    }

    @Test
    public void testRootMapping() throws Exception {
        req.setRequestURI("/myapp/");
        req.setServletPath("/");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertNotNull(mapping);
    }

    @Test
    public void testDeclaredNamespaceNotAllowedGivesNoMapping() {
        config.addPackageConfig("tilde", new PackageConfig.Builder("tilde").namespace("/a~b").build());
        req.setRequestURI("/myapp/a~b/dog");
        req.setServletPath("/a~b/dog");

        assertNull(mapper.getMapping(req, configManager));
    }

    @Test
    public void testDeclaredNamespaceNotAllowedGivesNoMappingForActionPrefix() {
        config.addPackageConfig("tilde", new PackageConfig.Builder("tilde").namespace("/a~b").build());
        req.setRequestURI("/myapp/a~b/dog");
        req.setServletPath("/a~b/dog");
        req.addParameter("action:cat", "");
        mapper.setAllowActionPrefix("true");

        assertNull(mapper.getMapping(req, configManager));
    }

    @Test
    public void testNotAllowedActionNameUsesDefaultActionByDefault() {
        req.setRequestURI("/myapp/animals/d~g");
        req.setServletPath("/animals/d~g");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("index", mapping.getName());
    }

    @Test
    public void testNotAllowedActionNameGivesNoMappingWhenEnabled() {
        req.setRequestURI("/myapp/animals/d~g");
        req.setServletPath("/animals/d~g");
        mapper.setRefuseNotAllowedActionNames("true");

        assertNull(mapper.getMapping(req, configManager));
    }

    @Test
    public void testNotAllowedActionNameWithIdGivesNoMappingWhenEnabled() {
        req.setRequestURI("/myapp/animals/d~g/123");
        req.setServletPath("/animals/d~g/123");
        mapper.setRefuseNotAllowedActionNames("true");

        assertNull(mapper.getMapping(req, configManager));
    }

    @Test
    public void testIdIsNotCheckedAsActionNameWhenEnabled() {
        req.setRequestURI("/myapp/animals/dog/a~b");
        req.setServletPath("/animals/dog/a~b");
        mapper.setRefuseNotAllowedActionNames("true");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("dog", mapping.getName());
        assertEquals("a~b", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testNotAllowedActionPrefixGivesNoMappingWhenEnabled() {
        req.setRequestURI("/myapp/animals/dog");
        req.setServletPath("/animals/dog");
        req.addParameter("action:c~t", "");
        mapper.setAllowActionPrefix("true");
        mapper.setRefuseNotAllowedActionNames("true");

        assertNull(mapper.getMapping(req, configManager));
    }

    @Test
    public void testAllowedActionNameIsUnchangedWhenEnabled() {
        req.setRequestURI("/myapp/animals/dog");
        req.setServletPath("/animals/dog");
        mapper.setRefuseNotAllowedActionNames("true");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("index", mapping.getMethod());
    }

    @Test
    public void testGetMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog");
        req.setServletPath("/animals/dog");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("index", mapping.getMethod());
    }

    @Test
    public void testPostMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog");
        req.setServletPath("/animals/dog");
        req.setMethod("POST");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("create", mapping.getMethod());
    }

    @Test
    public void testDeleteMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("DELETE");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("destroy", mapping.getMethod());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testPutMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("PUT");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("update", mapping.getMethod());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testDeleteTunnelAppliesOnPost() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("POST");
        req.setParameter(RestActionMapper.HTTP_METHOD_PARAM, "DELETE");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("destroy", mapping.getMethod());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testDeleteTunnelIsIgnoredOnGet() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("GET");
        req.setParameter(RestActionMapper.HTTP_METHOD_PARAM, "DELETE");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("show", mapping.getMethod());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testDeleteTunnelIsIgnoredOnHead() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("HEAD");
        req.setParameter(RestActionMapper.HTTP_METHOD_PARAM, "DELETE");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("show", mapping.getMethod());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testDeleteTunnelIsIgnoredOnPut() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("PUT");
        req.setParameter(RestActionMapper.HTTP_METHOD_PARAM, "DELETE");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("update", mapping.getMethod());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testPutTunnelIsIgnoredOnGet() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("GET");
        req.setParameter(RestActionMapper.HTTP_METHOD_PARAM, "PUT");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("show", mapping.getMethod());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testGetIdMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("GET");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("show", mapping.getMethod());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testNewMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog/new");
        req.setServletPath("/animals/dog/new");
        req.setMethod("GET");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("editNew", mapping.getMethod());
    }

    @Test
    public void testEditMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido/edit");
        req.setServletPath("/animals/dog/fido/edit");
        req.setMethod("GET");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
        assertEquals("edit", mapping.getMethod());
    }

    @Test
    public void testApplicationMethodInPathIsUnaffected() throws Exception {
        assertPathMethodMapping("GET", null, "deleteConfirm", "deleteConfirm");
    }

    @Test
    public void testCreateInPathIsIgnoredOnGet() throws Exception {
        assertPathMethodMapping("GET", null, "create", "show");
    }

    @Test
    public void testUpdateInPathIsIgnoredOnGet() throws Exception {
        assertPathMethodMapping("GET", null, "update", "show");
    }

    @Test
    public void testDestroyInPathIsIgnoredOnGet() throws Exception {
        assertPathMethodMapping("GET", null, "destroy", "show");
    }

    @Test
    public void testDestroyInPathIsIgnoredOnHead() throws Exception {
        assertPathMethodMapping("HEAD", null, "destroy", "show");
    }

    @Test
    public void testCreateInPathAppliesOnPost() throws Exception {
        assertPathMethodMapping("POST", null, "create", "create");
    }

    @Test
    public void testUpdateInPathAppliesOnPut() throws Exception {
        assertPathMethodMapping("PUT", null, "update", "update");
    }

    @Test
    public void testDestroyInPathAppliesOnDelete() throws Exception {
        assertPathMethodMapping("DELETE", null, "destroy", "destroy");
    }

    @Test
    public void testUpdateInPathAppliesOnTunneledPost() throws Exception {
        assertPathMethodMapping("POST", "PUT", "update", "update");
    }

    @Test
    public void testDestroyInPathAppliesOnTunneledPost() throws Exception {
        assertPathMethodMapping("POST", "DELETE", "destroy", "destroy");
    }

    @Test
    public void testDestroyInPathIsIgnoredOnTunneledPut() throws Exception {
        assertPathMethodMapping("PUT", "DELETE", "destroy", "update");
    }

    @Test
    public void testDestroyInPathAppliesOnPlainPost() throws Exception {
        assertPathMethodMapping("POST", null, "destroy", "destroy");
    }

    @Test
    public void testUpdateInPathAppliesOnPlainPost() throws Exception {
        assertPathMethodMapping("POST", null, "update", "update");
    }

    @Test
    public void testCreateInPathIsIgnoredOnHead() throws Exception {
        assertPathMethodMapping("HEAD", null, "create", "show");
    }

    @Test
    public void testUpdateInPathIsIgnoredOnHead() throws Exception {
        assertPathMethodMapping("HEAD", null, "update", "show");
    }

    @Test
    public void testCreateContinueInPathIsIgnoredOnGet() throws Exception {
        assertPathMethodMapping("GET", null, "createContinue", "show");
    }

    @Test
    public void testUpdateContinueInPathIsIgnoredOnGet() throws Exception {
        assertPathMethodMapping("GET", null, "updateContinue", "show");
    }

    @Test
    public void testCreateContinueInPathAppliesOnPost() throws Exception {
        assertPathMethodMapping("POST", null, "createContinue", "createContinue");
    }

    @Test
    public void testUpdateContinueInPathAppliesOnPut() throws Exception {
        assertPathMethodMapping("PUT", null, "updateContinue", "updateContinue");
    }

    @Test
    public void testUpdateContinueInPathAppliesOnPlainPost() throws Exception {
        assertPathMethodMapping("POST", null, "updateContinue", "updateContinue");
    }

    /*
     * A refused segment leaves the request to the verb convention, so the request method decides the handler
     * and the name in the path does not. These pin that, since it is a consequence of refusing rather than an
     * aim of it.
     */
    @Test
    public void testUpdateInPathOnDeleteFallsBackToDestroy() throws Exception {
        assertPathMethodMapping("DELETE", null, "update", "destroy");
    }

    @Test
    public void testDestroyInPathOnPutFallsBackToUpdate() throws Exception {
        assertPathMethodMapping("PUT", null, "destroy", "update");
    }

    @Test
    public void testCreateInPathOnDeleteFallsBackToDestroy() throws Exception {
        assertPathMethodMapping("DELETE", null, "create", "destroy");
    }

    /**
     * HEAD is defined to be identical to GET apart from the response body, so it selects the same method.
     */
    @Test
    public void testHeadMapsToIndexLikeGet() throws Exception {
        assertHeadMapsLikeGet("/animals/dog", "index");
    }

    @Test
    public void testHeadMapsToIndexLikeGetOnTrailingSlash() throws Exception {
        assertHeadMapsLikeGet("/animals/dog/", "index");
    }

    @Test
    public void testHeadMapsToShowLikeGet() throws Exception {
        assertHeadMapsLikeGet("/animals/dog/fido", "show");
    }

    @Test
    public void testHeadMapsToEditNewLikeGet() throws Exception {
        assertHeadMapsLikeGet("/animals/dog/new", "editNew");
    }

    @Test
    public void testHeadMapsToApplicationMethodLikeGet() throws Exception {
        assertHeadMapsLikeGet("/animals/dog/fido/edit", "edit");
    }

    /**
     * Asserts that a HEAD and a GET of the same URL produce the same mapping, and that it is the expected
     * method, so that the pair cannot agree on a wrong answer.
     */
    private void assertHeadMapsLikeGet(String servletPath, String expectedMethod) {
        ActionMapping get = mappingFor("GET", servletPath);
        ActionMapping head = mappingFor("HEAD", servletPath);

        assertEquals(expectedMethod, get.getMethod());
        assertEquals(expectedMethod, head.getMethod());
        assertEquals(get.getNamespace(), head.getNamespace());
        assertEquals(get.getName(), head.getName());
        assertEquals(idOf(get), idOf(head));
    }

    private ActionMapping mappingFor(String verb, String servletPath) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/myapp");
        request.setMethod(verb);
        request.setRequestURI("/myapp" + servletPath);
        request.setServletPath(servletPath);

        return mapper.getMapping(request, configManager);
    }

    private String idOf(ActionMapping mapping) {
        if (mapping.getParams() == null) {
            return null;
        }
        String[] id = (String[]) mapping.getParams().get("id");
        return id == null ? null : id[0];
    }

    /**
     * Maps /animals/dog/fido/{pathMethod} and asserts which method the mapper selected. The id and the action
     * name are asserted too, because the trailing segment is consumed whether or not it names the method.
     */
    private void assertPathMethodMapping(String verb, String override, String pathMethod, String expectedMethod) {
        req.setRequestURI("/myapp/animals/dog/fido/" + pathMethod);
        req.setServletPath("/animals/dog/fido/" + pathMethod);
        req.setMethod(verb);
        if (override != null) {
            req.setParameter(RestActionMapper.HTTP_METHOD_PARAM, override);
        }

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
        assertEquals(expectedMethod, mapping.getMethod());
    }

    @Test
    public void testSemicolonEditIsNotSpecial() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido;edit");
        req.setServletPath("/animals/dog/fido;edit");
        req.setMethod("GET");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido;edit", ((String[]) mapping.getParams().get("id"))[0]);
        assertEquals("show", mapping.getMethod());
    }

    @Test
    public void testGetJsessionIdSemicolonMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido;jsessionid=29fefpv23do1g");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("GET");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
        assertEquals("show", mapping.getMethod());
    }

    @Test
    public void testGetJsessionIdSemicolonMappingKeepsExclamationInId() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido!update;jsessionid=29fefpv23do1g");
        req.setServletPath("/animals/dog/fido!update");
        req.setMethod("GET");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido!update", ((String[]) mapping.getParams().get("id"))[0]);
        assertEquals("show", mapping.getMethod());
    }

    @Test
    public void testGetJsessionIdSemicolonMappingWithMethodAllowDMI() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido!update;jsessionid=29fefpv23do1g");
        req.setServletPath("/animals/dog/fido!update");
        req.setMethod("GET");

        // allow DMI
        mapper.setAllowDynamicMethodCalls("true");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
        assertEquals("update", mapping.getMethod());
    }

    @Test
    public void testMappingWithMethodAndId() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido/test/some-id!create;jsessionid=29fefpv23do1g");
        req.setServletPath("/animals/dog/fido/test/some-id!create");
        req.setMethod("GET");
        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog/fido/test", mapping.getName());
        assertEquals("some-id", ((String[]) mapping.getParams().get("id"))[0]);
        assertEquals("create", mapping.getMethod());
    }

    @Test
    public void testMappingForStaticFiles() throws Exception {
        req.setRequestURI("/myApp/custom/menu/Yosemite/Vernal_Fall/Vernal_Fall_Image!iframe");
        req.setServletPath("/custom/menu/Yosemite/Vernal_Fall/Vernal_Fall_Image!iframe");
        req.setMethod("GET");
        mapper.setAllowDynamicMethodCalls("true");
        final ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("", mapping.getNamespace());
        assertEquals("custom/menu/Yosemite/Vernal_Fall", mapping.getName());
        assertEquals("Vernal_Fall_Image", ((String[]) mapping.getParams().get("id"))[0]);
        assertEquals("iframe", mapping.getMethod());
    }

    @Test
    public void testMappingForStaticFilesWithJsessionId() throws Exception {
        req.setRequestURI("/myApp/custom/menu/Yosemite/Vernal_Fall/Vernal_Fall_Image!iframe;jsessionid=29fefpv23do1g");
        req.setServletPath("/custom/menu/Yosemite/Vernal_Fall/Vernal_Fall_Image!iframe");
        req.setMethod("GET");
        mapper.setAllowDynamicMethodCalls("true");
        final ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("", mapping.getNamespace());
        assertEquals("custom/menu/Yosemite/Vernal_Fall", mapping.getName());
        assertEquals("Vernal_Fall_Image", ((String[]) mapping.getParams().get("id"))[0]);
        assertEquals("iframe", mapping.getMethod());
    }

    @Test
    public void testParseNameAndNamespace() {
        tryUri("/foo/23", "", "foo/23");
        tryUri("/foo/", "", "foo/");
        tryUri("foo", "", "foo");
        tryUri("/", "/", "");
    }

    @Test
    public void testParseNameAndNamespaceWithNamespaces() {
        tryUri("/my/foo/23", "/my", "foo/23");
        tryUri("/my/foo/", "/my", "foo/");
    }

    /**
     * WW-5688: when a package declares the root namespace, a uri that matches no more specific
     * namespace belongs to that root rather than to the default namespace, so that "/foo" and
     * "/foo/23" agree on where the action lives. Without a root package the default namespace
     * still wins - see {@link #testParseNameAndNamespace()}.
     */
    @Test
    public void testParseNameAndNamespaceWithRootPackage() {
        config.addPackageConfig("root", new PackageConfig.Builder("root").namespace("/").build());

        tryUri("/foo/23", "/", "foo/23");
        tryUri("/foo/", "/", "foo/");
        tryUri("/", "/", "");

        // a longer declared namespace still outranks the root
        tryUri("/my/foo/23", "/my", "foo/23");
    }

    @Test
    public void testShouldAllowExclamation() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido!edit");
        req.setServletPath("/animals/dog/fido!edit");
        req.setMethod("GET");

        mapper.setAllowDynamicMethodCalls("true");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido", ((String[])mapping.getParams().get("id"))[0]);
        assertEquals("edit", mapping.getMethod());
    }

    @Test
    public void testShouldBlockDynamicMethodInvocationAndUseShow() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido!edit");
        req.setServletPath("/animals/dog/fido!edit");
        req.setMethod("GET");

        mapper.setAllowDynamicMethodCalls("false");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido!edit", ((String[])mapping.getParams().get("id"))[0]);
        assertEquals("show", mapping.getMethod());
    }

    @Test
    public void testShouldBlockDynamicMethodInvocationAndUseDestroy() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido!destroy");
        req.setServletPath("/animals/dog/fido!destroy");
        req.setMethod("DELETE");

        mapper.setAllowDynamicMethodCalls("false");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido!destroy", ((String[])mapping.getParams().get("id"))[0]);
        assertEquals("destroy", mapping.getMethod());
    }

    @Test
    public void testShouldBlockDynamicMethodInvocationAndUseUpdate() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido!update");
        req.setServletPath("/animals/dog/fido!update");
        req.setMethod("PUT");

        mapper.setAllowDynamicMethodCalls("false");
        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("fido!update", ((String[])mapping.getParams().get("id"))[0]);
        assertEquals("update", mapping.getMethod());
    }

    @Test
    public void testExclamationIsKeptWhenDynamicMethodInvocationIsDisabled() {
        assertMapping("GET", "/animals/dog!", "dog!", null, "index");
        assertMapping("POST", "/animals/dog!", "dog!", null, "create");
        assertMapping("GET", "/animals/dog!x/y", "dog!x", "y", "show");
        assertMapping("GET", "/animals/dog/fido!", "dog", "fido!", "show");
        assertMapping("GET", "/animals/dog/new!", "dog", "new!", "show");
        assertMapping("GET", "/animals/dog/fido!/edit", "dog", "fido!", "edit");
        assertMapping("GET", "/animals/dog/fido/edit!", "dog", "fido", "edit!");
    }

    @Test
    public void testExtensionIsDroppedAfterExclamation() {
        mapper.setExtensions("xhtml,,xml,json");

        assertMapping("GET", "/animals/dog!.json", "dog!", null, "index");
    }

    @Test
    public void testNameAfterExclamationIsCheckedAgainstAllowedNames() {
        assertMapping("GET", "/animals/dog!{x}", "index", null, "index");
    }

    @Test
    public void testActionPrefixKeepsExclamation() {
        mapper.setAllowActionPrefix("true");
        req.setRequestURI("/myapp/animals/dog");
        req.setServletPath("/animals/dog");
        req.addParameter("action:cat!edit", "");

        assertEquals("cat!edit", mapper.getMapping(req, configManager).getName());
    }

    @Test
    public void testMethodNameWithExclamationIsNotAllowed() {
        ActionConfig strict = new ActionConfig.Builder("myns", "dog", "Dog")
                .addAllowedMethod("edit").build();
        ActionConfig lenient = new ActionConfig.Builder("myns", "dog", "Dog")
                .setStrictMethodInvocation(false).addAllowedMethod("*").build();

        assertTrue(strict.isAllowedMethod("edit"));
        assertFalse(strict.isAllowedMethod("edit!"));
        assertTrue(lenient.isAllowedMethod("edit"));
        assertFalse(lenient.isAllowedMethod("edit!"));
    }

    private void assertMapping(String verb, String path, String name, String id, String method) {
        ActionMapping mapping = mappingFor(verb, path);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals(name, mapping.getName());
        assertEquals(id, idOf(mapping));
        assertEquals(method, mapping.getMethod());
    }

    private void tryUri(String uri, String expectedNamespace, String expectedName) {
        ActionMapping mapping = new ActionMapping();
        mapper.setAllowDynamicMethodCalls(allowDynamicMethodInvocation);
        mapper.parseNameAndNamespace(uri, mapping, configManager);
        assertEquals(expectedName, mapping.getName());
        assertEquals(expectedNamespace, mapping.getNamespace());
    }

    @Test
    public void testOptionsMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog");
        req.setServletPath("/animals/dog");
        req.setMethod("OPTIONS");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("options", mapping.getMethod());
    }

    @Test
    public void testPostContinueMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog");
        req.setServletPath("/animals/dog");
        req.setMethod("POST");
        req.addHeader("Expect", "100-continue");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("createContinue", mapping.getMethod());
    }

    @Test
    public void testPutContinueMapping() throws Exception {
        req.setRequestURI("/myapp/animals/dog/fido");
        req.setServletPath("/animals/dog/fido");
        req.setMethod("PUT");
        req.addHeader("Expect", "100-continue");

        ActionMapping mapping = mapper.getMapping(req, configManager);

        assertEquals("/animals", mapping.getNamespace());
        assertEquals("dog", mapping.getName());
        assertEquals("updateContinue", mapping.getMethod());
        assertEquals("fido", ((String[]) mapping.getParams().get("id"))[0]);
    }

    @Test
    public void testDynamicMethodInvocation() throws Exception {
        // given
        req.setRemoteAddr("/myapp/animals/dog/23!edit");
        req.setServletPath("/animals/dog/23!edit");
        req.setMethod("GET");

        mapper.setAllowDynamicMethodCalls("true");

        // when
        ActionMapping actionMapping = mapper.getMapping(req, configManager);

        // then
        assertEquals("dog", actionMapping.getName());
        assertEquals("edit", actionMapping.getMethod());
        assertEquals("/animals", actionMapping.getNamespace());
        assertEquals("23", ((String[]) actionMapping.getParams().get("id"))[0]);
    }

}
