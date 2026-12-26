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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Member;
import java.lang.reflect.Method;

/**
 * Service interface for proxy detection and resolution operations.
 * Replaces static {@link ProxyUtil} methods with an injectable service.
 *
 * @since 7.2.0
 */
public interface ProxyService {

    /**
     * Determine the ultimate target class of the given instance, traversing
     * not only a top-level proxy but any number of nested proxies as well &amp;mdash;
     * as long as possible without side effects.
     *
     * @param candidate the instance to check (might be a proxy)
     * @return the ultimate target class (or the plain class of the given
     * object as fallback; never {@code null})
     */
    Class<?> ultimateTargetClass(Object candidate);

    /**
     * Determine the user-defined class behind a proxy class, for when no instance is at hand.
     *
     * @param candidateClass the class to check (might be a proxy class)
     * @return the user-defined class, or the given class if it is not a proxy class
     * @since 7.6.0
     */
    default Class<?> ultimateTargetClassOf(Class<?> candidateClass) {
        return candidateClass;
    }

    /**
     * Determine the class to look up the methods of the given instance on. A JDK dynamic proxy exposes only the
     * interfaces of its target, so this is the class behind it, if that is known; a proxy that extends its target
     * class has the methods itself. A method that the instance does not have is invoked with
     * {@link #invokeTargetMethod(Object, Method)}.
     *
     * @param candidate the instance to check (might be a proxy)
     * @return the class behind a JDK dynamic proxy, if known, otherwise the class of the given instance
     * @since 7.6.0
     */
    default Class<?> methodLookupClass(Object candidate) {
        return candidate.getClass();
    }

    /**
     * Invoke a method without parameters of the class behind a JDK dynamic proxy, which the proxy is no instance of.
     * The call goes through the proxy, so its advice applies whether or not an interface declares the method.
     *
     * @param proxy        the proxy
     * @param targetMethod the method to invoke, found on the {@link #methodLookupClass(Object)} of the proxy
     * @return the result of the method
     * @throws IllegalAccessException    if the method is not accessible
     * @throws InvocationTargetException if the method, or the advice of the proxy, throws an exception
     * @since 7.6.0
     */
    default Object invokeTargetMethod(Object proxy, Method targetMethod) throws IllegalAccessException, InvocationTargetException {
        return targetMethod.invoke(proxy);
    }

    /**
     * Check whether the given object is a proxy.
     *
     * @param object the object to check
     * @return true if the object is a Spring AOP or Hibernate proxy
     */
    boolean isProxy(Object object);

    /**
     * Check whether the given member is a proxy member of a proxy object or is a static proxy member.
     *
     * @param member the member to check
     * @param object the object to check
     * @return true if the member is a proxy member
     */
    boolean isProxyMember(Member member, Object object);

    /**
     * Check whether the given object is a Hibernate proxy.
     *
     * @param object the object to check
     * @return true if the object is a Hibernate proxy
     */
    boolean isHibernateProxy(Object object);

    /**
     * Check whether the given member is a member of a Hibernate proxy.
     *
     * @param member the member to check
     * @return true if the member is a Hibernate proxy member
     */
    boolean isHibernateProxyMember(Member member);

    /**
     * Get the target instance of the given object if it is a Hibernate proxy object,
     * otherwise return the given object.
     *
     * @param object the object to check
     * @return the target instance or the original object
     */
    Object getHibernateProxyTarget(Object object);

    /**
     * Resolve matching member on target class.
     *
     * @param proxyMember the proxy member
     * @param targetClass the target class
     * @return matching member on target object if one exists, otherwise the same member
     */
    Member resolveTargetMember(Member proxyMember, Class<?> targetClass);

    /**
     * @param proxyMember the proxy member
     * @param target      the target object
     * @return matching member on target object if one exists, otherwise the same member
     * @deprecated since 7.1, use {@link #resolveTargetMember(Member, Class)} instead.
     */
    @Deprecated
    Member resolveTargetMember(Member proxyMember, Object target);
}
