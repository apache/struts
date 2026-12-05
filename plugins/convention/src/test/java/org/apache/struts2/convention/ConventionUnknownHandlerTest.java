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
package org.apache.struts2.convention;

import org.apache.struts2.ActionContext;
import org.apache.struts2.config.Configuration;
import org.apache.struts2.config.RuntimeConfiguration;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.PackageConfig;
import org.apache.struts2.config.entities.ResultConfig;
import org.apache.struts2.config.entities.ResultTypeConfig;
import org.apache.struts2.convention.actions.NoAnnotationAction;
import org.apache.struts2.convention.forwardtarget.OptedAction;
import org.apache.struts2.ObjectFactory;
import org.apache.struts2.inject.Container;
import org.apache.struts2.ognl.StrutsProxyCacheFactory;
import org.apache.struts2.util.ProxyService;
import org.apache.struts2.util.StrutsProxyService;
import junit.framework.TestCase;
import org.apache.struts2.result.ServletDispatcherResult;

import jakarta.servlet.ServletContext;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.easymock.Capture;
import org.easymock.IAnswer;
import org.springframework.aop.framework.ProxyFactory;

import static org.easymock.EasyMock.*;

public class ConventionUnknownHandlerTest extends TestCase {

    private static final String DEFAULT_PARENT = "convention-default";

    private PackageConfig packageConfiguration;

    public void testCanonicalizeShouldReturnNullWhenPathIsNull() throws Exception {
        final ConventionUnknownHandler handler = conventionUnknownHandler();

        assertEquals(null, handler.canonicalize(null));
    }

    public void testCanonicalizeShouldCollapseMultipleConsecutiveSlashesIntoJustOne() throws Exception {
        final ConventionUnknownHandler handler = conventionUnknownHandler();

        assertEquals("/should/condense/multiple/consecutive/slashes/into/just-one.ext",
                handler.canonicalize("//should///condense////multiple/////consecutive////slashes///into//just-one.ext"));
    }

    public void testCanonicalizeShouldNotModifySingleSlashes() throws Exception {
        final ConventionUnknownHandler handler = conventionUnknownHandler();

        assertEquals("/should/not/modify/single/slashes.ext",
                handler.canonicalize("/should/not/modify/single/slashes.ext"));
    }

    public void testHandleUnknownActionPointToIndex() throws Exception {
        // given
        ServletContext servletContext = createStrictMock(ServletContext.class);
        expect(servletContext.getResource("/does-not-exist.jsp")).andReturn(null);
        expect(servletContext.getResource("/does-not-exist/index.jsp")).andReturn(null);
        replay(servletContext);

        ConventionUnknownHandler handler = conventionUnknownHandler(servletContext);

        // when
        ActionConfig config = handler.handleUnknownAction("", "/does-not-exist");

        // then
        assertNotNull(config);
        assertEquals("", config.getPackageName());
        assertEquals("index", config.getName());
    }

    public void testFindResourceShouldReturnNullAfterTryingEveryExtensionWithoutSuccess() throws Exception {
        final ServletContext servletContext = createStrictMock(ServletContext.class);  // Verifies method call order

        expect(servletContext.getResource("/some/path/which/does/not/exist/for/any/file/with.default_extension"))
                .andReturn(null);
        expect(servletContext.getResource("/some/path/which/does/not/exist/for/any/file/with.non_default_extension"))
                .andReturn(null);
        expect(servletContext.getResource("/some/path/which/does/not/exist/for/any/file/with.some_other_extension"))
                .andReturn(null);

        replay(servletContext);

        final ConventionUnknownHandler handler = conventionUnknownHandler(servletContext);

        final ConventionUnknownHandler.Resource resource = handler.findResource(defaultResultsByExtension(), "/",
                "/some/path/which/does/not/exist/for/any/file/with");

        verify(servletContext);

        assertNull(resource);
    }

    public void testFindResourceShouldLookupResourceWithCanonicalPath() throws Exception {
        final ServletContext servletContext = createStrictMock(ServletContext.class);  // Verifies method call order

        final URL url = new URL("http://localhost");
        expect(servletContext.getResource("/canonicalized/path.default_extension")).andReturn(url);

        replay(servletContext);

        final ConventionUnknownHandler handler = conventionUnknownHandler(servletContext);
        handler.findResource(defaultResultsByExtension(), "/", "///canonicalized//path");

        verify(servletContext);
    }

    public void testFindResourceShouldSetCanonicalizedPathOnResource() throws Exception {
        final ServletContext servletContext = createMock(ServletContext.class);

        final URL url = new URL("http://localhost");
        expect(servletContext.getResource("/canonicalized/path.default_extension")).andReturn(url);

        replay(servletContext);

        final ConventionUnknownHandler handler = conventionUnknownHandler(servletContext);

        final ConventionUnknownHandler.Resource resource = handler.findResource(defaultResultsByExtension(), "/",
                "///canonicalized//path");

        assertEquals("/canonicalized/path.default_extension", resource.path);
    }

    public void testUnknownActionUsesScopedResultPathOfDefaultParentPackage() throws Exception {
        List<String> requested = new ArrayList<>();
        ConventionUnknownHandler handler = scopedHandler(recordingServletContext(requested),
                packageWithResultPath(DEFAULT_PARENT, "", "/WEB-INF/scoped/"), null);

        handler.handleUnknownAction("", "does-not-exist");

        assertFalse(requested.isEmpty());
        for (String path : requested) {
            assertTrue(path, path.startsWith("/WEB-INF/scoped/does-not-exist"));
        }
    }

    public void testUnknownActionWithoutOverrideUsesGlobalResultPath() throws Exception {
        List<String> requested = new ArrayList<>();
        ConventionUnknownHandler handler = scopedHandler(recordingServletContext(requested),
                new PackageConfig.Builder(DEFAULT_PARENT).build(), null);

        handler.handleUnknownAction("", "does-not-exist");

        assertFalse(requested.isEmpty());
        for (String path : requested) {
            assertTrue(path, path.startsWith("/WEB-INF/content/does-not-exist"));
        }
    }

    /**
     * reports2/paths.md F1 / reports2/verify-path.md: a request whose servlet path carries a
     * container-stripped {@code ;param} suffix survives into {@link DefaultActionMapper}'s
     * namespace with literal {@code ..} segments intact when {@code alwaysSelectFullNamespace}
     * is on (the shipped default). Reproduces the confirmed PoC namespace
     * ({@code "/a/../../.."}) directly against the unknown handler: before the fix, {@code
     * canonicalize} only collapsed repeated slashes, so {@code servletContext.getResource} was
     * asked for {@code /WEB-INF/content/a/../../../a.jspx}, which both Tomcat's real
     * {@code ServletContext.getResource} and this test's manual resolution below confirm escapes
     * the configured result root ({@code /WEB-INF/content}) to a plain {@code /a.jspx} at the
     * webapp root. After the fix, every path handed to {@code getResource} must still resolve
     * under the configured root.
     */
    public void testUnknownActionNamespaceDotSegmentsCannotEscapeResultRoot() throws Exception {
        List<String> requested = new ArrayList<>();
        ConventionUnknownHandler handler = scopedHandler(recordingServletContext(requested),
                new PackageConfig.Builder(DEFAULT_PARENT).build(), null);

        // Mirrors the confirmed PoC: raw namespace "/a/../../.." from a request like
        // "/x/y/a/../../../a;p", actionName "a" from the final uri segment.
        handler.handleUnknownAction("/a/../../..", "a");

        for (String path : requested) {
            assertFalse("dot segment leaked into a resource lookup: " + path, path.contains(".."));
            assertTrue("escaped the configured result root /WEB-INF/content/: " + path,
                    path.startsWith("/WEB-INF/content/"));
        }
    }

    /**
     * Sibling vector found while mapping every consumer of the same raw value (reports2/deep-path.md
     * task 1): {@link DefaultActionMapper#allowedActionNames} (and the matching pattern on
     * {@link org.apache.struts2.rest.RestActionMapper}/{@link
     * org.apache.struts2.dispatcher.mapper.RestfulActionMapper}) permits {@code .} and {@code /}
     * just like {@code allowedNamespaceNames} does, so the *action name* can carry dot segments
     * into the same unknown-handler sinks, independently of the namespace. Proven directly against
     * the unknown handler, regardless of what any particular upstream mapper happens to strip.
     */
    public void testUnknownActionNameDotSegmentsCannotEscapeResultRoot() throws Exception {
        List<String> requested = new ArrayList<>();
        ConventionUnknownHandler handler = scopedHandler(recordingServletContext(requested),
                new PackageConfig.Builder(DEFAULT_PARENT).build(), null);

        handler.handleUnknownAction("", "../../../a");

        for (String path : requested) {
            assertFalse("dot segment leaked into a resource lookup: " + path, path.contains(".."));
            assertTrue("escaped the configured result root /WEB-INF/content/: " + path,
                    path.startsWith("/WEB-INF/content/"));
        }
    }

    public void testUnknownResultDotSegmentsCannotEscapeResultRoot() throws Exception {
        List<String> requested = new ArrayList<>();
        ConventionUnknownHandler handler = scopedHandler(recordingServletContext(requested),
                new PackageConfig.Builder(DEFAULT_PARENT).build(),
                new PackageConfig.Builder("pkg").namespace("/").build());
        ActionConfig actionConfig = new ActionConfig.Builder("pkg", "foo", NoAnnotationAction.class.getName()).build();

        handler.handleUnknownResult(null, "../../../a", actionConfig, "../../../b");

        for (String path : requested) {
            assertFalse("dot segment leaked into a resource lookup: " + path, path.contains(".."));
            assertTrue("escaped the configured result root /WEB-INF/content/: " + path,
                    path.startsWith("/WEB-INF/content/"));
        }
    }

    public void testCanonicalizeAcceptsUnnormalisedResultRoot() {
        ConventionUnknownHandler handler = scopedHandler(null, new PackageConfig.Builder(DEFAULT_PARENT).build(), null);

        assertEquals("/WEB-INF/content/a.jsp", handler.canonicalize("/WEB-INF//content/./a.jsp", "/WEB-INF/./content//"));
        assertNull(handler.canonicalize("/WEB-INF/content/../a.jsp", "/WEB-INF/content/"));
    }

    public void testUnknownResultUsesScopedResultPathOfActionPackage() throws Exception {
        List<String> requested = new ArrayList<>();
        PackageConfig actionPackage = packageWithResultPath("admin", "/admin", "/WEB-INF/scoped/");
        ConventionUnknownHandler handler = scopedHandler(recordingServletContext(requested),
                new PackageConfig.Builder(DEFAULT_PARENT).build(), actionPackage);
        ActionConfig actionConfig = new ActionConfig.Builder("admin", "foo", NoAnnotationAction.class.getName()).build();

        handler.handleUnknownResult(null, "foo", actionConfig, "success");

        assertFalse(requested.isEmpty());
        for (String path : requested) {
            assertTrue(path, path.startsWith("/WEB-INF/scoped/admin/"));
        }
    }

    public void testDeterminePathAppendsSlashToScopedResultPath() {
        PackageConfig parent = packageWithResultPath(DEFAULT_PARENT, "", "/WEB-INF/scoped");
        ConventionUnknownHandler handler = scopedHandler(null, parent, null);

        assertEquals("/WEB-INF/scoped/admin/", handler.determinePath(null, parent, "/admin"));
    }

    public void testImplicitTransferToOptedInActionIsForward() throws Exception {
        ActionConfig target = new ActionConfig.Builder("pkg", "foo-bar", "").forwardTarget().build();
        Capture<ResultConfig> built = implicitTransfer(target, true);

        assertEquals("forward-class", built.getValue().getClassName());
        assertEquals("foo-bar", built.getValue().getParams().get("actionName"));
    }

    public void testImplicitTransferToAnnotatedActionIsForward() throws Exception {
        ActionConfig target = new ActionConfig.Builder("pkg", "foo-bar", OptedAction.class.getName()).build();
        Capture<ResultConfig> built = implicitTransfer(target, true);

        assertEquals("forward-class", built.getValue().getClassName());
        assertEquals("foo-bar", built.getValue().getParams().get("actionName"));
    }

    public void testImplicitTransferToProxiedAnnotatedActionIsForward() throws Exception {
        ActionConfig target = new ActionConfig.Builder("pkg", "foo-bar", OptedAction.class.getName()).build();
        Capture<ResultConfig> built = implicitTransfer(target, true, () -> cglibProxyClassOf(OptedAction.class));

        assertEquals("forward-class", built.getValue().getClassName());
    }

    public void testImplicitTransferFallsBackToFlagWhenClassLookupFails() throws Exception {
        ActionConfig target = new ActionConfig.Builder("pkg", "foo-bar", OptedAction.class.getName()).forwardTarget().build();
        Capture<ResultConfig> built = implicitTransfer(target, true, () -> {
            throw new IllegalStateException("request scope is not active");
        });

        assertEquals("forward-class", built.getValue().getClassName());
    }

    public void testImplicitTransferToNotOptedActionIsChain() throws Exception {
        ActionConfig target = new ActionConfig.Builder("pkg", "foo-bar", "").build();
        Capture<ResultConfig> built = implicitTransfer(target, true);

        assertEquals("chain-class", built.getValue().getClassName());
        assertEquals("foo-bar", built.getValue().getParams().get("actionName"));
    }

    public void testImplicitTransferToOptedInActionChainsWhenForwardTypeNotRegistered() throws Exception {
        ActionConfig target = new ActionConfig.Builder("pkg", "foo-bar", "").forwardTarget().build();
        Capture<ResultConfig> built = implicitTransfer(target, false);

        assertEquals("chain-class", built.getValue().getClassName());
    }

    private Capture<ResultConfig> implicitTransfer(ActionConfig target, boolean forwardTypeRegistered) throws Exception {
        return implicitTransfer(target, forwardTypeRegistered, () -> Class.forName((String) getCurrentArguments()[0]));
    }

    private Capture<ResultConfig> implicitTransfer(ActionConfig target, boolean forwardTypeRegistered,
                                                   IAnswer<Class> classLookup) throws Exception {
        PackageConfig.Builder pkgBuilder = new PackageConfig.Builder("pkg").namespace("")
                .addActionConfig("foo-bar", target)
                .addResultTypeConfig(new ResultTypeConfig.Builder("chain", "chain-class")
                        .defaultResultParam("actionName").build());
        if (forwardTypeRegistered) {
            pkgBuilder.addResultTypeConfig(new ResultTypeConfig.Builder("forward", "forward-class")
                    .defaultResultParam("actionName").build());
        }
        PackageConfig pkg = pkgBuilder.build();

        Capture<ResultConfig> built = newCapture();
        ObjectFactory objectFactory = createNiceMock(ObjectFactory.class);
        expect(objectFactory.buildResult(capture(built), anyObject())).andReturn(null);
        expect(objectFactory.getClassInstance(anyString())).andAnswer(classLookup).anyTimes();
        replay(objectFactory);

        ConventionUnknownHandler handler = scopedHandler(recordingServletContext(new ArrayList<>()),
                new PackageConfig.Builder(DEFAULT_PARENT).build(), pkg, objectFactory);
        ActionConfig source = new ActionConfig.Builder("pkg", "foo", NoAnnotationAction.class.getName()).build();

        handler.handleUnknownResult(ActionContext.of(new HashMap<>()), "foo", source, "bar");

        verify(objectFactory);
        return built;
    }

    private static Class<?> cglibProxyClassOf(Class<?> targetClass) throws Exception {
        ProxyFactory proxyFactory = new ProxyFactory(targetClass.getDeclaredConstructor().newInstance());
        proxyFactory.setProxyTargetClass(true);
        return proxyFactory.getProxy().getClass();
    }

    private ServletContext recordingServletContext(List<String> requested) throws Exception {
        ServletContext servletContext = createNiceMock(ServletContext.class);
        expect(servletContext.getResource(anyString())).andAnswer(() -> {
            requested.add((String) getCurrentArguments()[0]);
            return null;
        }).anyTimes();
        replay(servletContext);
        return servletContext;
    }

    private static PackageConfig packageWithResultPath(String name, String namespace, String resultPath) {
        PackageConfig parent = new PackageConfig.Builder(name + "-base")
                .addScopedConstant(ConventionConstants.CONVENTION_RESULT_PATH, resultPath)
                .build();
        return new PackageConfig.Builder(name).namespace(namespace).addParent(parent).build();
    }

    private ConventionUnknownHandler scopedHandler(ServletContext servletContext, PackageConfig defaultParent,
                                                   PackageConfig actionPackage) {
        return scopedHandler(servletContext, defaultParent, actionPackage, null);
    }

    private ConventionUnknownHandler scopedHandler(ServletContext servletContext, PackageConfig defaultParent,
                                                   PackageConfig actionPackage, ObjectFactory objectFactory) {
        Configuration configuration = createNiceMock(Configuration.class);
        expect(configuration.getPackageConfig(DEFAULT_PARENT)).andStubReturn(defaultParent);
        if (actionPackage != null) {
            expect(configuration.getPackageConfig(actionPackage.getName())).andStubReturn(actionPackage);
        }
        RuntimeConfiguration runtime = createNiceMock(RuntimeConfiguration.class);
        expect(configuration.getRuntimeConfiguration()).andStubReturn(runtime);

        ConventionsServiceImpl service = new ConventionsServiceImpl("/WEB-INF/content/");
        service.setScopedConstantProvider(name -> "/WEB-INF/content/");
        Container container = createNiceMock(Container.class);
        expect(container.getInstance(String.class, ConventionConstants.CONVENTION_CONVENTIONS_SERVICE)).andStubReturn("test");
        expect(container.getInstance(ConventionsService.class, "test")).andStubReturn(service);
        expect(container.getInstance(ProxyService.class))
                .andStubReturn(new StrutsProxyService(new StrutsProxyCacheFactory<>("1000", "basic")));

        replay(configuration, runtime, container);

        return new ConventionUnknownHandler(configuration, objectFactory, servletContext, container, DEFAULT_PARENT,
                "false", "-");
    }

    private Configuration configuration(final String packageName) {
        final Configuration mock = createNiceMock(Configuration.class);

        packageConfiguration = packageConfiguration();
        expect(mock.getPackageConfig(packageName)).andStubReturn(packageConfiguration);
        RuntimeConfiguration runtime = createNiceMock(RuntimeConfiguration.class);
        expect(runtime.getActionConfig("", "index")).andStubReturn(new ActionConfig.Builder("", "index", "").build());
        expect(mock.getRuntimeConfiguration()).andStubReturn(runtime);

        replay(mock, runtime);

        return mock;
    }

    private Container container() {
        final Container mock = createNiceMock(Container.class);
        ConventionsService service = createNiceMock(ConventionsService.class);

        expect(mock.getInstance(String.class, ConventionConstants.CONVENTION_CONVENTIONS_SERVICE)).andReturn("test");
        expect(mock.getInstance(ConventionsService.class, "test")).andStubReturn(service);

        expect(service.determineResultPath((ActionConfig) null, packageConfiguration)).andReturn("");
        Map<String, ResultTypeConfig> results = new HashMap<>();
        results.put("jsp", new ResultTypeConfig.Builder("dispatcher", ServletDispatcherResult.class.getName()).build());
        expect(service.getResultTypesByExtension(packageConfiguration)).andReturn(results);

        replay(mock, service);

        return mock;
    }

    private ConventionUnknownHandler conventionUnknownHandler() {
        return conventionUnknownHandler(null);
    }

    private ConventionUnknownHandler conventionUnknownHandler(final ServletContext servletContext) {
        final String defaultParentPackageName = "DEFAULT PARENT PACKAGE NAME";

        final Configuration configuration = configuration(defaultParentPackageName);
        final Container container = container();

        return new ConventionUnknownHandler(configuration, null, servletContext, container, defaultParentPackageName,
                null, null);
    }

    private Map<String, ResultTypeConfig> defaultResultsByExtension() {
        final Iterator<String> extensions = createMock(Iterator.class);
        final Set<String> keys = createMock(Set.class);
        final Map<String, ResultTypeConfig> mock = createMock(Map.class);

        expect(extensions.hasNext()).andReturn(true).times(3).andReturn(false);
        expect(extensions.next()).andReturn("default_extension").andReturn("non_default_extension")
                .andReturn("some_other_extension");

        expect(keys.iterator()).andReturn(extensions);

        expect(mock.keySet()).andReturn(keys);

        replay(extensions);
        replay(keys);
        replay(mock);

        return mock;
    }

    private PackageConfig packageConfiguration() {
        final PackageConfig mock = createNiceMock(PackageConfig.class);

        replay(mock);

        return mock;
    }
}
