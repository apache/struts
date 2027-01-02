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

import org.apache.commons.lang3.reflect.ConstructorUtils;
import org.apache.commons.lang3.reflect.FieldUtils;
import org.apache.commons.lang3.reflect.MethodUtils;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.ognl.OgnlCache;
import org.apache.struts2.ognl.ProxyCacheFactory;
import org.hibernate.Hibernate;
import org.hibernate.proxy.HibernateProxy;
import org.springframework.aop.TargetClassAware;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.AdvisedSupport;
import org.springframework.aop.framework.AopProxy;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aop.framework.DefaultAopProxyFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.SpringProxy;
import org.springframework.util.ClassUtils;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import static java.lang.reflect.Modifier.isPublic;
import static java.lang.reflect.Modifier.isStatic;

/**
 * Default implementation of {@link ProxyService}.
 * Provides proxy detection and resolution for Spring AOP and Hibernate proxies.
 *
 * @since 7.2.0
 */
public class StrutsProxyService implements ProxyService {

    private static final boolean HIBERNATE_AVAILABLE = isHibernateAvailable();

    private static boolean isHibernateAvailable() {
        try {
            Class.forName("org.hibernate.proxy.HibernateProxy");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private final OgnlCache<Class<?>, Boolean> isProxyCache;
    private final OgnlCache<Member, Boolean> isProxyMemberCache;

    @Inject
    @SuppressWarnings("unchecked")
    public StrutsProxyService(ProxyCacheFactory<?, ?> proxyCacheFactory) {
        this.isProxyCache = (OgnlCache<Class<?>, Boolean>) proxyCacheFactory.buildOgnlCache();
        this.isProxyMemberCache = (OgnlCache<Member, Boolean>) proxyCacheFactory.buildOgnlCache();
    }

    @Override
    public Class<?> ultimateTargetClass(Object candidate) {
        Class<?> result = null;
        if (isSpringAopProxy(candidate)) {
            result = springUltimateTargetClass(candidate);
        } else if (isHibernateProxy(candidate)) {
            result = getHibernateProxyTarget(candidate).getClass();
        }
        if (result == null) {
            result = candidate.getClass();
        }
        return result;
    }

    @Override
    public Class<?> ultimateTargetClassOf(Class<?> candidateClass) {
        try {
            return ClassUtils.getUserClass(candidateClass);
        } catch (LinkageError ignored) {
            return candidateClass;
        }
    }

    @Override
    public Class<?> methodLookupClass(Object candidate) {
        if (!isSpringJdkProxy(candidate)) {
            return candidate.getClass();
        }
        return ultimateTargetClassOf(((Advised) innermostSpringJdkProxy(candidate)).getTargetClass());
    }

    @Override
    public Object invokeTargetMethod(Object proxy, Method targetMethod) throws IllegalAccessException, InvocationTargetException {
        Method exposedMethod = MethodUtils.getAccessibleMethod(proxy.getClass(), targetMethod.getName());
        if (exposedMethod != null) {
            return exposedMethod.invoke(proxy);
        }
        return invokeThroughHandler(innermostSpringJdkProxy(proxy), targetMethod);
    }

    /**
     * The handler of a Spring proxy applies the advice to any method of the target, exposed by the proxy or not.
     */
    private Object invokeThroughHandler(Object jdkProxy, Method targetMethod) throws InvocationTargetException {
        try {
            return Proxy.getInvocationHandler(jdkProxy).invoke(jdkProxy, targetMethod, null);
        } catch (Throwable e) {
            throw new InvocationTargetException(e);
        }
    }

    private Object innermostSpringJdkProxy(Object jdkProxy) {
        Object target = AopProxyUtils.getSingletonTarget(jdkProxy);
        return isSpringJdkProxy(target) ? innermostSpringJdkProxy(target) : jdkProxy;
    }

    /**
     * Check whether the given object is a JDK dynamic proxy of Spring that tells the class of its target. The handler
     * of any other JDK dynamic proxy might not accept a method that the proxy does not expose.
     */
    private boolean isSpringJdkProxy(Object object) {
        if (object == null || !Proxy.isProxyClass(object.getClass())) {
            return false;
        }
        try {
            return Proxy.getInvocationHandler(object) instanceof AopProxy && object instanceof Advised advised
                    && advised.getTargetClass() != null && exposesOwnConfiguration(object);
        } catch (LinkageError | RuntimeException ignored) {
            // the advice of an opaque proxy runs around these calls and can refuse them
            return false;
        }
    }

    /**
     * Check whether the given Spring proxy exposes its own configuration. An opaque proxy around another Spring proxy
     * passes the calls to {@link Advised} on, so it exposes the configuration of that proxy. Spring proxies are equal
     * if their configuration is.
     * <p>
     * The parameter is not of a Spring type, because the container lists the methods of this class also when Spring is
     * not on the class path.
     */
    private boolean exposesOwnConfiguration(Object springProxy) {
        Advised advised = (Advised) springProxy;
        AdvisedSupport configuration = new AdvisedSupport(advised.getProxiedInterfaces());
        configuration.addAdvisors(advised.getAdvisors());
        configuration.setTargetSource(advised.getTargetSource());
        return Proxy.getInvocationHandler(springProxy)
                .equals(new DefaultAopProxyFactory().createAopProxy(configuration));
    }

    @Override
    public boolean isProxy(Object object) {
        if (object == null) return false;
        return isProxyCache.computeIfAbsent(object.getClass(),
                k -> isSpringAopProxy(object) || isHibernateProxy(object));
    }

    @Override
    public boolean isProxyMember(Member member, Object object) {
        if (!isStatic(member.getModifiers()) && !isProxy(object)) {
            return false;
        }
        return isProxyMemberCache.computeIfAbsent(member,
                k -> isSpringProxyMember(member) || isHibernateProxyMember(member));
    }

    @Override
    public boolean isHibernateProxy(Object object) {
        if (!HIBERNATE_AVAILABLE || object == null) {
            return false;
        }
        try {
            return HibernateProxy.class.isAssignableFrom(object.getClass());
        } catch (LinkageError ignored) {
            return false;
        }
    }

    @Override
    public boolean isHibernateProxyMember(Member member) {
        if (!HIBERNATE_AVAILABLE) {
            return false;
        }
        try {
            return hasMember(HibernateProxy.class, member);
        } catch (LinkageError ignored) {
            return false;
        }
    }

    @Override
    public Object getHibernateProxyTarget(Object object) {
        if (!HIBERNATE_AVAILABLE) {
            return object;
        }
        try {
            return Hibernate.unproxy(object);
        } catch (LinkageError ignored) {
            return object;
        }
    }

    @Override
    public Member resolveTargetMember(Member proxyMember, Class<?> targetClass) {
        int mod = proxyMember.getModifiers();
        if (proxyMember instanceof Method) {
            if (isPublic(mod)) {
                return MethodUtils.getMatchingAccessibleMethod(targetClass, proxyMember.getName(), ((Method) proxyMember).getParameterTypes());
            } else {
                return MethodUtils.getMatchingMethod(targetClass, proxyMember.getName(), ((Method) proxyMember).getParameterTypes());
            }
        } else if (proxyMember instanceof Field) {
            return FieldUtils.getField(targetClass, proxyMember.getName(), isPublic(mod));
        } else if (proxyMember instanceof Constructor && isPublic(mod)) {
            return ConstructorUtils.getMatchingAccessibleConstructor(targetClass, ((Constructor<?>) proxyMember).getParameterTypes());
        }
        return proxyMember;
    }

    @Override
    @Deprecated
    public Member resolveTargetMember(Member proxyMember, Object target) {
        return resolveTargetMember(proxyMember, target.getClass());
    }

    /**
     * Determine the ultimate target class of the given spring bean instance.
     */
    private Class<?> springUltimateTargetClass(Object candidate) {
        try {
            return AopProxyUtils.ultimateTargetClass(candidate);
        } catch (LinkageError ignored) {
            return candidate.getClass();
        }
    }

    /**
     * Check whether the given object is a Spring proxy.
     */
    private boolean isSpringAopProxy(Object object) {
        try {
            return AopUtils.isAopProxy(object);
        } catch (LinkageError ignored) {
            return false;
        }
    }

    /**
     * Check whether the given member is a member of a spring proxy.
     */
    private boolean isSpringProxyMember(Member member) {
        try {
            if (hasMember(Advised.class, member))
                return true;
            if (hasMember(TargetClassAware.class, member))
                return true;
            if (hasMember(SpringProxy.class, member))
                return true;
        } catch (LinkageError ignored) {
        }
        return false;
    }

    /**
     * Check whether the given class has a given member.
     */
    private boolean hasMember(Class<?> clazz, Member member) {
        if (member instanceof Method method) {
            return null != MethodUtils.getMatchingMethod(clazz, member.getName(), method.getParameterTypes());
        }
        if (member instanceof Field) {
            return null != FieldUtils.getField(clazz, member.getName(), true);
        }
        if (member instanceof Constructor<?> constructor) {
            return null != ConstructorUtils.getMatchingAccessibleConstructor(clazz, constructor.getParameterTypes());
        }
        return false;
    }
}
