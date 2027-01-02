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
package org.apache.struts2.util;

import org.aopalliance.intercept.MethodInterceptor;
import org.apache.commons.lang3.reflect.MethodUtils;
import org.apache.struts2.ognl.StrutsProxyCacheFactory;
import org.junit.Before;
import org.junit.Test;
import org.springframework.aop.MethodBeforeAdvice;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.SpringProxy;
import org.springframework.aop.support.DelegatingIntroductionInterceptor;
import org.springframework.aop.TargetSource;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link StrutsProxyService} with Spring AOP proxies.
 * These tests verify the proxy service correctly handles various Spring proxy scenarios.
 */
public class StrutsProxyServiceSpringIntegrationTest {

    private StrutsProxyService proxyService;

    @Before
    public void setUp() {
        StrutsProxyCacheFactory<?, ?> factory = new StrutsProxyCacheFactory<>("1000", "basic");
        proxyService = new StrutsProxyService(factory);
    }

    @Test
    public void testJdkDynamicProxyIsDetectedAsProxy() {
        SimpleService proxy = createJdkDynamicProxy(new SimpleServiceImpl());

        assertThat(proxyService.isProxy(proxy)).isTrue();
        assertThat(proxy).isInstanceOf(SpringProxy.class);
        assertThat(proxy).isInstanceOf(Advised.class);
    }

    @Test
    public void testJdkDynamicProxyUltimateTargetClass() {
        SimpleService proxy = createJdkDynamicProxy(new SimpleServiceImpl());

        Class<?> targetClass = proxyService.ultimateTargetClass(proxy);

        assertThat(targetClass).isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testJdkDynamicProxyMemberDetection() throws NoSuchMethodException {
        SimpleService proxy = createJdkDynamicProxy(new SimpleServiceImpl());

        // Advised interface method should be detected as proxy member
        Method isExposeProxy = proxy.getClass().getMethod("isExposeProxy");
        assertThat(proxyService.isProxyMember(isExposeProxy, proxy)).isTrue();

        // Business method should not be detected as proxy member
        Method getValue = proxy.getClass().getMethod("getValue");
        assertThat(proxyService.isProxyMember(getValue, proxy)).isFalse();
    }

    @Test
    public void testJdkDynamicProxyResolveTargetMember() throws NoSuchMethodException {
        SimpleService proxy = createJdkDynamicProxy(new SimpleServiceImpl());
        Method proxyMethod = proxy.getClass().getMethod("getValue");

        // Resolve the method to the target class
        Class<?> targetClass = proxyService.ultimateTargetClass(proxy);
        var resolved = proxyService.resolveTargetMember(proxyMethod, targetClass);

        assertThat(resolved).isNotNull();
        assertThat(resolved.getName()).isEqualTo("getValue");
        assertThat(resolved.getDeclaringClass()).isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testCglibProxyIsDetectedAsProxy() {
        SimpleServiceImpl proxy = createCglibProxy(new SimpleServiceImpl());

        assertThat(proxyService.isProxy(proxy)).isTrue();
    }

    @Test
    public void testCglibProxyUltimateTargetClass() {
        SimpleServiceImpl proxy = createCglibProxy(new SimpleServiceImpl());

        Class<?> targetClass = proxyService.ultimateTargetClass(proxy);

        assertThat(targetClass).isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testCglibProxyClassUltimateTargetClass() {
        Class<?> proxyClass = createCglibProxy(new SimpleServiceImpl()).getClass();

        assertThat(proxyService.ultimateTargetClassOf(proxyClass)).isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testPlainClassUltimateTargetClassIsItself() {
        assertThat(proxyService.ultimateTargetClassOf(SimpleServiceImpl.class)).isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testCglibProxyMemberDetection() throws NoSuchMethodException {
        SimpleServiceImpl proxy = createCglibProxy(new SimpleServiceImpl());

        // Advised interface method should be detected as proxy member
        Method isExposeProxy = proxy.getClass().getMethod("isExposeProxy");
        assertThat(proxyService.isProxyMember(isExposeProxy, proxy)).isTrue();

        // Business method should not be detected as proxy member
        Method getValue = proxy.getClass().getMethod("getValue");
        assertThat(proxyService.isProxyMember(getValue, proxy)).isFalse();
    }

    @Test
    public void testCglibProxyResolveTargetMember() throws NoSuchMethodException {
        SimpleServiceImpl proxy = createCglibProxy(new SimpleServiceImpl());
        Method proxyMethod = proxy.getClass().getMethod("getValue");

        // Resolve the method to the target class
        Class<?> targetClass = proxyService.ultimateTargetClass(proxy);
        var resolved = proxyService.resolveTargetMember(proxyMethod, targetClass);

        assertThat(resolved).isNotNull();
        assertThat(resolved.getName()).isEqualTo("getValue");
        assertThat(resolved.getDeclaringClass()).isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testNestedProxyIsDetectedAsProxy() {
        SimpleService innerProxy = createJdkDynamicProxy(new SimpleServiceImpl());
        SimpleService outerProxy = createJdkDynamicProxy(innerProxy);

        assertThat(proxyService.isProxy(outerProxy)).isTrue();
    }

    @Test
    public void testNestedProxyUltimateTargetClass() {
        SimpleService innerProxy = createJdkDynamicProxy(new SimpleServiceImpl());
        SimpleService outerProxy = createJdkDynamicProxy(innerProxy);

        Class<?> targetClass = proxyService.ultimateTargetClass(outerProxy);

        // Should resolve through all proxy layers to the ultimate target
        assertThat(targetClass).isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testProxyWithMultipleInterfacesIsDetectedAsProxy() {
        MultiInterfaceServiceImpl target = new MultiInterfaceServiceImpl();
        Object proxy = createProxyWithMultipleInterfaces(target);

        assertThat(proxyService.isProxy(proxy)).isTrue();
    }

    @Test
    public void testProxyWithMultipleInterfacesUltimateTargetClass() {
        MultiInterfaceServiceImpl target = new MultiInterfaceServiceImpl();
        Object proxy = createProxyWithMultipleInterfaces(target);

        Class<?> targetClass = proxyService.ultimateTargetClass(proxy);

        assertThat(targetClass).isEqualTo(MultiInterfaceServiceImpl.class);
    }

    @Test
    public void testProxyWithMultipleInterfacesMemberResolution() throws NoSuchMethodException {
        MultiInterfaceServiceImpl target = new MultiInterfaceServiceImpl();
        Object proxy = createProxyWithMultipleInterfaces(target);

        // Get method from FirstInterface
        Method getFirst = proxy.getClass().getMethod("getFirst");
        Class<?> targetClass = proxyService.ultimateTargetClass(proxy);
        var resolved = proxyService.resolveTargetMember(getFirst, targetClass);

        assertThat(resolved).isNotNull();
        assertThat(resolved.getName()).isEqualTo("getFirst");
        assertThat(resolved.getDeclaringClass()).isEqualTo(MultiInterfaceServiceImpl.class);

        // Get method from SecondInterface
        Method getSecond = proxy.getClass().getMethod("getSecond");
        var resolvedSecond = proxyService.resolveTargetMember(getSecond, targetClass);

        assertThat(resolvedSecond).isNotNull();
        assertThat(resolvedSecond.getName()).isEqualTo("getSecond");
    }

    @Test
    public void testNonProxyObjectNotDetectedAsProxy() {
        SimpleServiceImpl nonProxy = new SimpleServiceImpl();

        assertThat(proxyService.isProxy(nonProxy)).isFalse();
    }

    @Test
    public void testNonProxyObjectUltimateTargetClass() {
        SimpleServiceImpl nonProxy = new SimpleServiceImpl();

        Class<?> targetClass = proxyService.ultimateTargetClass(nonProxy);

        assertThat(targetClass).isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testNonProxyObjectMemberNotDetectedAsProxyMember() throws NoSuchMethodException {
        SimpleServiceImpl nonProxy = new SimpleServiceImpl();
        Method getValue = SimpleServiceImpl.class.getMethod("getValue");

        assertThat(proxyService.isProxyMember(getValue, nonProxy)).isFalse();
    }

    @Test
    public void testMethodLookupClassOfJdkDynamicProxyIsTargetClass() {
        SimpleService proxy = createJdkDynamicProxy(new SimpleServiceImpl());

        assertThat(proxyService.methodLookupClass(proxy)).isEqualTo(SimpleServiceImpl.class);
        assertThat(proxyService.methodLookupClass(createJdkDynamicProxy(proxy))).isEqualTo(SimpleServiceImpl.class);
        assertThat(proxyService.methodLookupClass(createJdkDynamicProxy(createCglibProxy(new SimpleServiceImpl()))))
                .isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testMethodLookupClassOfProxyWithIntroductionIsTargetClass() {
        ProxyFactory proxyFactory = new ProxyFactory(new SimpleServiceImpl());
        proxyFactory.addAdvice(new DelegatingIntroductionInterceptor(new MultiInterfaceServiceImpl()));
        Object proxy = proxyFactory.getProxy();

        assertThat(proxy).isInstanceOf(FirstInterface.class);
        assertThat(proxyService.methodLookupClass(proxy)).isEqualTo(SimpleServiceImpl.class);
    }

    @Test
    public void testMethodLookupClassOfOpaqueProxyIsOwnClass() {
        Object opaqueProxy = createOpaqueProxy(new SimpleServiceImpl());
        Object opaqueProxyOfProxy = createOpaqueProxy(createJdkDynamicProxy(new SimpleServiceImpl()));

        assertThat(proxyService.methodLookupClass(opaqueProxy)).isEqualTo(opaqueProxy.getClass());
        assertThat(opaqueProxyOfProxy).isInstanceOf(Advised.class);
        assertThat(proxyService.methodLookupClass(opaqueProxyOfProxy)).isEqualTo(opaqueProxyOfProxy.getClass());
    }

    @Test
    public void testMethodLookupClassOfOpaqueProxyThatRefusesToTellConfigurationIsOwnClass() {
        ProxyFactory proxyFactory = new ProxyFactory(createJdkDynamicProxy(new SimpleServiceImpl()));
        proxyFactory.setOpaque(true);
        proxyFactory.addAdvice((MethodBeforeAdvice) (method, args, target) -> {
            if (method.getName().equals("getTargetSource")) {
                throw new SecurityException("refused");
            }
        });
        Object proxy = proxyFactory.getProxy();

        assertThatThrownBy(((Advised) proxy)::getTargetSource).isInstanceOf(SecurityException.class);
        assertThat(proxyService.methodLookupClass(proxy)).isEqualTo(proxy.getClass());
    }

    @Test
    public void testMethodLookupClassIsOwnClassUnlessSpringJdkDynamicProxy() {
        SimpleServiceImpl nonProxy = new SimpleServiceImpl();
        SimpleServiceImpl cglibProxy = createCglibProxy(nonProxy);
        Object otherProxy = createForwardingProxy(nonProxy);
        Object otherProxyOfSpringProxy = createForwardingProxy(createJdkDynamicProxy(nonProxy));
        Object proxyWithoutTarget = ProxyFactory.getProxy(SimpleService.class, (MethodInterceptor) invocation -> "advice");

        assertThat(proxyService.methodLookupClass(nonProxy)).isEqualTo(SimpleServiceImpl.class);
        assertThat(proxyService.methodLookupClass(cglibProxy)).isEqualTo(cglibProxy.getClass());
        assertThat(proxyService.methodLookupClass(otherProxy)).isEqualTo(otherProxy.getClass());
        assertThat(proxyService.methodLookupClass(otherProxyOfSpringProxy)).isEqualTo(otherProxyOfSpringProxy.getClass());
        assertThat(proxyService.methodLookupClass(proxyWithoutTarget)).isEqualTo(proxyWithoutTarget.getClass());
    }

    @Test
    public void testInvokeTargetMethodAppliesAdviceOnceToMethodHiddenByJdkDynamicProxy() throws Exception {
        List<String> advised = new ArrayList<>();
        Object proxy = createRecordingProxy(new HiddenMethodsServiceImpl(), "advice", advised);

        assertThat(invokeTargetMethod(proxy, "getHidden")).isEqualTo("hidden");
        assertThat(advised).containsExactly("advice:getHidden");
    }

    @Test
    public void testInvokeTargetMethodReachesPackagePrivateMethodBehindJdkDynamicProxy() throws Exception {
        List<String> advised = new ArrayList<>();
        Object proxy = createRecordingProxy(new HiddenMethodsServiceImpl(), "advice", advised);

        assertThat(invokeTargetMethod(proxy, "getPackagePrivate")).isEqualTo("package-private");
        assertThat(advised).containsExactly("advice:getPackagePrivate");
    }

    @Test
    public void testInvokeTargetMethodAppliesAllAdviceToMethodExposedByNestedProxies() throws Exception {
        List<String> advised = new ArrayList<>();
        Object innerProxy = createRecordingProxy(new HiddenMethodsServiceImpl(), "inner", advised);
        Object outerProxy = createRecordingProxy(innerProxy, "outer", advised);

        assertThat(invokeTargetMethod(outerProxy, "getValue")).isEqualTo("value");
        assertThat(advised).containsExactly("outer:getValue", "inner:getValue");
    }

    @Test
    public void testInvokeTargetMethodAppliesInnermostAdviceToMethodHiddenByNestedProxies() throws Exception {
        List<String> advised = new ArrayList<>();
        Object innerProxy = createRecordingProxy(new HiddenMethodsServiceImpl(), "inner", advised);
        Object outerProxy = createRecordingProxy(innerProxy, "outer", advised);

        assertThat(invokeTargetMethod(outerProxy, "getHidden")).isEqualTo("hidden");
        assertThat(advised).containsExactly("inner:getHidden");
    }

    @Test
    public void testInvokeTargetMethodCallsMethodExposedByOtherProxyBehindProxy() throws Exception {
        List<String> advised = new ArrayList<>();
        Object otherProxy = createForwardingProxy(new MultiInterfaceServiceImpl());
        Object outerProxy = createRecordingFirstInterfaceProxy(otherProxy, "outer", advised);

        assertThat(invokeTargetMethod(outerProxy, "getSecond")).isEqualTo("second");
        assertThat(advised).containsExactly("outer:getSecond");
    }

    @Test
    public void testInvokeTargetMethodCallsMethodExposedByOpaqueProxyBehindProxy() throws Exception {
        List<String> advised = new ArrayList<>();
        ProxyFactory opaqueProxyFactory = new ProxyFactory(new MultiInterfaceServiceImpl());
        opaqueProxyFactory.setOpaque(true);
        opaqueProxyFactory.addAdvice(createRecordingAdvice("inner", advised));
        Object outerProxy = createRecordingFirstInterfaceProxy(opaqueProxyFactory.getProxy(), "outer", advised);

        assertThat(invokeTargetMethod(outerProxy, "getSecond")).isEqualTo("second");
        assertThat(advised).containsExactly("outer:getSecond", "inner:getSecond");
    }

    @Test
    public void testInvokeTargetMethodWrapsExceptionOfMethod() {
        Object proxy = createRecordingProxy(new HiddenMethodsServiceImpl(), "advice", new ArrayList<>());

        assertThatThrownBy(() -> invokeTargetMethod(proxy, "failHidden"))
                .isExactlyInstanceOf(InvocationTargetException.class)
                .cause().isExactlyInstanceOf(Exception.class).hasMessage("hidden failure");
    }

    @Test
    public void testInvokeTargetMethodReleasesTargetOfTargetSource() throws Exception {
        CountingTargetSource targetSource = new CountingTargetSource();
        ProxyFactory proxyFactory = new ProxyFactory(SimpleService.class, targetSource);
        Object proxy = proxyFactory.getProxy();

        assertThat(invokeTargetMethod(proxy, "getHidden")).isEqualTo("hidden");
        assertThat(targetSource.created).isEqualTo(1);
        assertThat(targetSource.released).isEqualTo(1);
    }

    private Object invokeTargetMethod(Object proxy, String methodName) throws Exception {
        return proxyService.invokeTargetMethod(proxy, MethodUtils.getMatchingMethod(proxyService.methodLookupClass(proxy), methodName));
    }

    private Object createRecordingProxy(Object target, String name, List<String> advised) {
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.addAdvice(createRecordingAdvice(name, advised));
        return proxyFactory.getProxy();
    }

    private Object createRecordingFirstInterfaceProxy(Object target, String name, List<String> advised) {
        ProxyFactory proxyFactory = new ProxyFactory(FirstInterface.class);
        proxyFactory.setTarget(target);
        proxyFactory.addAdvice(createRecordingAdvice(name, advised));
        return proxyFactory.getProxy();
    }

    private MethodBeforeAdvice createRecordingAdvice(String name, List<String> advised) {
        return (method, args, target) -> advised.add(name + ":" + method.getName());
    }

    private Object createOpaqueProxy(Object target) {
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.setOpaque(true);
        return proxyFactory.getProxy();
    }

    /**
     * A JDK dynamic proxy that is not of Spring.
     */
    private Object createForwardingProxy(Object target) {
        return Proxy.newProxyInstance(getClass().getClassLoader(), target.getClass().getInterfaces(),
                (proxy, method, args) -> method.invoke(target, args));
    }

    private SimpleService createJdkDynamicProxy(SimpleService target) {
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.addAdvice(createNoOpAdvice());
        return (SimpleService) proxyFactory.getProxy();
    }

    private SimpleServiceImpl createCglibProxy(SimpleServiceImpl target) {
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvice(createNoOpAdvice());
        return (SimpleServiceImpl) proxyFactory.getProxy();
    }

    private Object createProxyWithMultipleInterfaces(MultiInterfaceServiceImpl target) {
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.addInterface(FirstInterface.class);
        proxyFactory.addInterface(SecondInterface.class);
        proxyFactory.addAdvice(createNoOpAdvice());
        return proxyFactory.getProxy();
    }

    private MethodBeforeAdvice createNoOpAdvice() {
        return (method, args, target) -> {
            // No-op advice for testing
        };
    }

    public interface SimpleService {
        String getValue();
    }

    public static class SimpleServiceImpl implements SimpleService {
        @Override
        public String getValue() {
            return "value";
        }
    }

    public static class HiddenMethodsServiceImpl extends SimpleServiceImpl {
        public String getHidden() {
            return "hidden";
        }

        String getPackagePrivate() {
            return "package-private";
        }

        public void failHidden() throws Exception {
            throw new Exception("hidden failure");
        }
    }

    private static class CountingTargetSource implements TargetSource {
        private int created;
        private int released;

        @Override
        public Class<?> getTargetClass() {
            return HiddenMethodsServiceImpl.class;
        }

        @Override
        public boolean isStatic() {
            return false;
        }

        @Override
        public Object getTarget() {
            created++;
            return new HiddenMethodsServiceImpl();
        }

        @Override
        public void releaseTarget(Object target) {
            released++;
        }
    }

    public interface FirstInterface {
        String getFirst();
    }

    public interface SecondInterface {
        String getSecond();
    }

    public static class MultiInterfaceServiceImpl implements FirstInterface, SecondInterface {
        @Override
        public String getFirst() {
            return "first";
        }

        @Override
        public String getSecond() {
            return "second";
        }
    }
}
