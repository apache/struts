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
package org.apache.struts2.interceptor.parameter;

import org.apache.commons.lang3.BooleanUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.ognl.OgnlUtil;
import org.apache.struts2.ognl.ParameterMemberGuard;
import org.apache.struts2.util.ProxyService;

import java.beans.BeanInfo;
import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.MethodDescriptor;
import java.beans.PropertyDescriptor;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.lang.String.format;
import static java.util.Comparator.comparingInt;
import static org.apache.struts2.util.DebugUtils.notifyDeveloperOfError;

/**
 * Default implementation of {@link ParameterAuthorizer} that checks {@link StrutsParameter} annotations on the target
 * object's members to determine whether a parameter is authorized for injection.
 *
 * <p>This implementation extracts the authorization logic from {@link ParametersInterceptor} so that it can be shared
 * with other input channels (JSON plugin, REST plugin) without duplicating code.</p>
 *
 * <p>Unlike {@link ParametersInterceptor}, this implementation does NOT perform OGNL ThreadAllowlist side effects.
 * Those remain specific to the OGNL-based parameter injection path.</p>
 *
 * @since 7.2.0
 */
public class StrutsParameterAuthorizer implements ParameterAuthorizer {

    private static final Logger LOG = LogManager.getLogger(StrutsParameterAuthorizer.class);

    /**
     * {@link OgnlUtil#getBeanInfo(Class)} introspects with {@link Object} as the stop class, so this one never
     * appears among the property descriptors and cannot be told apart from a genuinely unknown name by evidence
     * alone. It is not unknown, though: it resolves to {@link Object#getClass()} on every object alike.
     */
    private static final String CLASS_PROPERTY = "class";

    private boolean requireAnnotations = false;
    private boolean requireAnnotationsTransitionMode = false;
    private boolean devMode = false;

    private OgnlUtil ognlUtil;
    private ProxyService proxyService;

    @Inject
    public void setOgnlUtil(OgnlUtil ognlUtil) {
        this.ognlUtil = ognlUtil;
    }

    @Inject
    public void setProxyService(ProxyService proxyService) {
        this.proxyService = proxyService;
    }

    @Inject(StrutsConstants.STRUTS_DEVMODE)
    public void setDevMode(String mode) {
        this.devMode = BooleanUtils.toBoolean(mode);
    }

    @Inject(value = StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS, required = false)
    public void setRequireAnnotations(String requireAnnotations) {
        this.requireAnnotations = BooleanUtils.toBoolean(requireAnnotations);
    }

    @Inject(value = StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS_TRANSITION, required = false)
    public void setRequireAnnotationsTransitionMode(String transitionMode) {
        this.requireAnnotationsTransitionMode = BooleanUtils.toBoolean(transitionMode);
    }

    @Override
    public Object resolveTarget(Object action) {
        if (action instanceof ModelDriven<?>) {
            Object stackTop = ActionContext.getContext().getValueStack().peek();
            if (!stackTop.equals(action)) {
                return stackTop;
            }
        }
        return action;
    }

    @Override
    public boolean isAuthorized(String parameterName, Object target, Object action) {
        if (parameterName == null || parameterName.isEmpty()) {
            return false;
        }
        return isAuthorized(parameterName, ParameterPath.fromText(parameterName), target, action);
    }

    @Override
    public boolean isPathAuthorized(ParameterPath path, Object target, Object action) {
        return isAuthorized(path.getName(), path, target, action);
    }

    private boolean isAuthorized(String parameterName, ParameterPath path, Object target, Object action) {
        if (!requireAnnotations) {
            return true;
        }

        if (path == null) {
            LOG.debug("Parameter [{}] begins with a nesting character, so it names no root property to authorize; rejecting",
                    parameterName);
            return false;
        }
        long paramDepth = path.getDepth();
        String normalisedRootProperty = Introspector.decapitalize(path.getRootProperty());

        if (isDeclaredOnlyByProxy(target, normalisedRootProperty)) {
            LOG.debug("Parameter [{}] names a property of the proxy around [{}] and not of the class behind it; rejecting",
                    parameterName, ultimateClass(target).getName());
            return false;
        }

        // Transition mode: depth-0 (non-nested) parameters are exempt. Checked before the ModelDriven
        // exemption so that it also covers a ModelDriven action's own members, which would otherwise
        // have no migration path once the exemption is scoped to the model.
        if (requireAnnotationsTransitionMode && paramDepth == 0) {
            LOG.debug("Annotation transition mode enabled, exempting non-nested parameter [{}] from @StrutsParameter annotation requirement",
                    parameterName);
            return true;
        }

        // ModelDriven exemption: only exempt when the action explicitly implements ModelDriven
        // and the target is its model object. This prevents non-ModelDriven root objects
        // (e.g. JSONInterceptor's configurable rootObject) from bypassing annotation checks.
        if (target != action && action instanceof ModelDriven) {
            return isAuthorizedOnModelDrivenAction(normalisedRootProperty, target, action, paramDepth);
        }

        return hasValidAnnotatedMember(normalisedRootProperty, target, paramDepth);
    }

    /**
     * The nesting depth of a parameter name as OGNL parses it or, if it does not parse to a path, as derived from its
     * text, the same fallback the interceptors use for authorization. {@link Long#MAX_VALUE} (the most restrictive
     * depth) if neither gives a path.
     */
    private long parameterDepth(String parameterName) {
        ParameterPath path = ParameterPath.parse(parameterName, ognlUtil);
        if (path == null) {
            path = ParameterPath.fromText(parameterName);
        }
        return path == null ? Long.MAX_VALUE : path.getDepth();
    }

    /**
     * Applies the same rule as {@link #isAuthorized} to the members OGNL resolves, see
     * {@link StrutsParameterMemberGuard}.
     */
    @Override
    public ParameterMemberGuard memberGuard(String parameterName, Object target, Object action, Collection<?> root) {
        if (!requireAnnotations || parameterName == null) {
            return ParameterMemberGuard.PERMIT_ALL;
        }
        long paramDepth = parameterDepth(parameterName);
        if (requireAnnotationsTransitionMode && paramDepth == 0) {
            return ParameterMemberGuard.PERMIT_ALL;
        }
        Object exemptModel = target != action && action instanceof ModelDriven ? target : null;
        return new StrutsParameterMemberGuard(this, paramDepth, exemptModel, root, devMode);
    }

    /**
     * Decides authorization for a {@link ModelDriven} action, whose model is on top of the value stack.
     * <p>
     * {@code CompoundRootAccessor} binds a parameter to the first object in the value stack root that would take
     * it - the first with a matching accessor, or, failing that, the first modifiable {@code Map} - so this walks
     * the root in that same order and judges the object that actually absorbs the write, see
     * {@link #takesParameter} and {@link #findFirstObjectTakingParameterBelow}.
     * <p>
     * The model is on top, and returning it from {@code getModel()} declares it request surface, so when the model
     * takes the parameter it is exempt from the {@link StrutsParameter} requirement. The exemption stops there: when
     * the write instead lands on the action or on anything below it in the root, that object is held to the
     * annotation requirement. Without that distinction a ModelDriven action would silently expose its own members,
     * and a {@code Map} left in the root by a chain result would absorb any name unchecked. A {@code Map} below the
     * action carries no annotated member, so a parameter that lands there is rejected.
     * <p>
     * When no object in the root takes the parameter it is allowed: typically it is bound by a custom OGNL property
     * accessor on the model that introspection here cannot see. That fallback guarantees only that the name reaches
     * no object this code can model, which is no more permissive than the blanket exemption this scoping replaces.
     * <p>
     * {@code class} is rejected up front, before the model is even consulted: it is invisible to introspection here
     * rather than absent, so it would otherwise slip through either the custom-accessor fallback or a Map-backed
     * model's catch-all (a {@code Map} model takes any depth-0 name). Rejecting it first keeps a ModelDriven action
     * from handing OGNL a {@code class} path that the ordinary non-ModelDriven path would have rejected for want of
     * an annotation, matching main's behaviour exactly whatever the model is.
     */
    protected boolean isAuthorizedOnModelDrivenAction(String rootProperty, Object model, Object action, long paramDepth) {
        if (CLASS_PROPERTY.equals(rootProperty)) {
            LOG.debug("Property [class] is not an unknown property but Object.getClass() on every object alike, so neither the custom-accessor fallback nor a Map-backed model's catch-all applies; rejecting");
            return false;
        }
        if (takesParameter(model, rootProperty, paramDepth)) {
            LOG.debug("Property [{}] is taken by the ModelDriven model, exempting from @StrutsParameter annotation requirement",
                    rootProperty);
            return true;
        }
        if (takesParameter(action, rootProperty, paramDepth)) {
            LOG.debug("Property [{}] is taken by the ModelDriven action itself, applying the @StrutsParameter annotation requirement",
                    rootProperty);
            return hasValidAnnotatedMember(rootProperty, action, paramDepth);
        }
        Object taker = findFirstObjectTakingParameterBelow(rootProperty, model, action, paramDepth);
        if (taker != null) {
            LOG.debug("Property [{}] is taken by [{}] further down the value stack, applying the @StrutsParameter annotation requirement to it",
                    rootProperty, taker.getClass().getName());
            return hasValidAnnotatedMember(rootProperty, taker, paramDepth);
        }
        LOG.debug("Property [{}] is taken by no object in the value stack root, exempting from @StrutsParameter annotation requirement",
                rootProperty);
        return true;
    }

    /**
     * Whether {@code property} is a property of the proxy wrapped around {@code target} and not of the class behind
     * it: the proxy's class has a setter or getter for it that the class behind the proxy does not have, or that is
     * a {@link ProxyService#isProxyMember proxy member}. Every other check here looks at the class behind the proxy,
     * which is what the developer wrote; a binder working on the object itself sees the proxy's class, so such a
     * name is rejected before any exemption is considered.
     */
    protected boolean isDeclaredOnlyByProxy(Object target, String property) {
        if (!proxyService.isProxy(target)) {
            return false;
        }
        Set<String> accessorNames = accessorNames(property);
        try {
            List<Method> accessorsBehindProxy = findAccessors(ultimateClass(target), accessorNames);
            return findAccessors(target.getClass(), accessorNames).stream()
                    .anyMatch(accessor -> proxyService.isProxyMember(accessor, target)
                            || accessorsBehindProxy.stream().noneMatch(behind -> haveSameSignature(accessor, behind)));
        } catch (IntrospectionException e) {
            LOG.warn("Error introspecting proxy {} for parameter authorization, rejecting [{}]",
                    target.getClass(), property, e);
            return true;
        }
    }

    private static Set<String> accessorNames(String property) {
        return accessorBaseNames(property).stream()
                .flatMap(baseName -> Stream.of("set" + baseName, "get" + baseName, "is" + baseName))
                .collect(Collectors.toSet());
    }

    private List<Method> findAccessors(Class<?> type, Set<String> accessorNames) throws IntrospectionException {
        return Arrays.stream(ognlUtil.getBeanInfo(type).getMethodDescriptors())
                .map(MethodDescriptor::getMethod)
                .filter(method -> accessorNames.contains(method.getName())
                        && method.getParameterCount() == (method.getName().startsWith("set") ? 1 : 0)
                        && !Modifier.isStatic(method.getModifiers()))
                .toList();
    }

    private static boolean haveSameSignature(Method first, Method second) {
        return first.getName().equals(second.getName())
                && Arrays.equals(first.getParameterTypes(), second.getParameterTypes());
    }

    /**
     * Whether {@code candidate} would absorb this parameter the way {@code CompoundRootAccessor} binds it: either it
     * {@link #declaresProperty declares the property} through a bindable accessor or public field, or it is a
     * {@code Map}, into which the accessor puts a terminal parameter under any name and through which it traverses a
     * nested parameter whose key the map already holds. A {@code Map} cannot be told apart from an unmodifiable one
     * without writing to it, so a modifiable {@code Map} is assumed for a terminal parameter, matching that
     * accessor's own default of attempting the put and only moving on when it throws.
     */
    protected boolean takesParameter(Object candidate, String property, long paramDepth) {
        if (declaresProperty(candidate, property, paramDepth)) {
            return true;
        }
        return candidate instanceof Map && (paramDepth == 0 || ((Map<?, ?>) candidate).containsKey(property));
    }

    /**
     * The first object in the value stack root below the model and the action that would take this parameter, in the
     * order {@code CompoundRootAccessor} tries them. A name taken by neither the model nor the action can still land
     * further down - on the previous action left in the root by a chain result, or on a {@code Map} standing in the
     * root - and the accessor binds it to the first such object, so that is the object the annotation requirement
     * applies to.
     *
     * @return the object that would take the parameter, or {@code null} if no object below the model and action does
     */
    protected Object findFirstObjectTakingParameterBelow(String rootProperty, Object model, Object action, long paramDepth) {
        ActionContext context = ActionContext.getContext();
        if (context == null || context.getValueStack() == null) {
            return null;
        }
        for (Object candidate : context.getValueStack().getRoot()) {
            if (candidate == null || candidate == model || candidate == action) {
                continue;
            }
            if (takesParameter(candidate, rootProperty, paramDepth)) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * Whether {@code target} can itself take {@code property} at this depth - as a bean property whose relevant
     * accessor exists, the setter for a depth-0 parameter and the getter for a nested one, or as a public instance
     * field. Any {@link StrutsParameter} annotation is irrelevant here; this asks only what the object can absorb.
     * <p>
     * It has to be bindability rather than the name alone, because OGNL walks the stack until an object actually
     * accepts the assignment. A model which merely names the property without being able to take it - a getter-only
     * property under a depth-0 parameter, say - does not absorb that parameter: OGNL moves on to the action, and an
     * exemption granted on the name alone would hand over the action's own member, which is the very thing this
     * scoping exists to prevent. Inherited public fields count for the same reason, that OGNL can set them.
     */
    protected boolean declaresProperty(Object target, String property, long paramDepth) {
        return findBindableAccessor(target, property, paramDepth).isPresent()
                || declaresBindablePublicField(target, property, paramDepth);
    }

    /**
     * The method OGNL would go through to bind {@code property} on {@code target} at this depth: the setter for a
     * depth-0 parameter, the getter for a nested one.
     * <p>
     * The accessor is matched the way OGNL matches it - a public instance method named {@code set}, or {@code is}
     * then {@code get}, plus each of {@link #accessorBaseNames}, taking one argument or none, the first name with a
     * match winning - and not through a {@link PropertyDescriptor}. {@link java.beans.Introspector} only fills in
     * the write method for a {@code void} setter, and names the property of {@code getURL} {@code URL} where OGNL
     * reaches it as {@code uRL} too. A fluent setter returning {@code this} is just as bindable to OGNL, so it has
     * to be just as visible here, both to carry a {@link StrutsParameter} annotation and to count as declared on a
     * {@link ModelDriven} action.
     * <p>
     * Where several methods of the winning name qualify, the one declared furthest down the hierarchy wins - an
     * override is what OGNL invokes and what the developer annotated, while the erased setter of a generic
     * superclass is listed alongside it and carries no annotation - and among overloads declared at that level an
     * annotated one, since annotating any overload declares the property request surface.
     */
    protected Optional<Method> findBindableAccessor(Object target, String property, long paramDepth) {
        BeanInfo beanInfo = getBeanInfo(target);
        if (beanInfo == null) {
            return Optional.empty();
        }
        List<String> prefixes = paramDepth == 0 ? List.of("set") : List.of("is", "get");
        int parameterCount = paramDepth == 0 ? 1 : 0;
        for (String baseName : accessorBaseNames(property)) {
            for (String prefix : prefixes) {
                String accessorName = prefix + baseName;
                Optional<Method> accessor = Arrays.stream(beanInfo.getMethodDescriptors())
                        .map(MethodDescriptor::getMethod)
                        .filter(method -> method.getName().equals(accessorName)
                                && method.getParameterCount() == parameterCount
                                && !Modifier.isStatic(method.getModifiers()))
                        .max(comparingInt((Method method) -> inheritanceDepth(method.getDeclaringClass()))
                                .thenComparing(method -> getParameterAnnotation(method) != null));
                if (accessor.isPresent()) {
                    return accessor;
                }
            }
        }
        return Optional.empty();
    }

    /**
     * The accessor base names OGNL tries for {@code property}, in its order: for a name like {@code uRange} the
     * JavaBeans {@code uRange} before the capitalised {@code URange}, otherwise the capitalised name alone.
     */
    private static List<String> accessorBaseNames(String property) {
        String capitalised = Character.toUpperCase(property.charAt(0)) + property.substring(1);
        if (property.length() > 1 && Character.isLowerCase(property.charAt(0)) && Character.isUpperCase(property.charAt(1))) {
            return List.of(property, capitalised);
        }
        return List.of(capitalised);
    }

    private static int inheritanceDepth(Class<?> type) {
        int depth = 0;
        for (Class<?> ancestor = type.getSuperclass(); ancestor != null; ancestor = ancestor.getSuperclass()) {
            depth++;
        }
        return depth;
    }

    /**
     * Whether {@code target} exposes {@code property} as a public instance field that this parameter could bind
     * through. {@link Class#getFields} covers inherited fields as well as declared ones, an inherited public field
     * being just as settable as a declared one. Static fields are not per-instance request surface, and a final
     * field cannot take a depth-0 assignment, so neither counts as absorbing the parameter.
     * <p>
     * Scanning the fields and matching the name here, rather than looking the name up with {@code getField},
     * keeps the request-derived property name out of a reflection lookup. The two select the same fields.
     */
    protected boolean declaresBindablePublicField(Object target, String property, long paramDepth) {
        return Arrays.stream(ultimateClass(target).getFields())
                .filter(field -> field.getName().equals(property))
                .anyMatch(field -> !Modifier.isStatic(field.getModifiers())
                        && (paramDepth > 0 || !Modifier.isFinal(field.getModifiers())));
    }

    protected boolean hasValidAnnotatedMember(String rootProperty, Object target, long paramDepth) {
        LOG.debug("Checking target [{}] for a matching, correctly annotated member for property [{}]",
                target.getClass().getSimpleName(), rootProperty);
        Optional<Method> accessor = findBindableAccessor(target, rootProperty, paramDepth);
        if (accessor.isPresent() && hasValidAnnotatedMethod(target, accessor.get(), paramDepth)) {
            return true;
        }
        return hasValidAnnotatedField(target, rootProperty, paramDepth);
    }

    /**
     * @deprecated a {@link PropertyDescriptor} cannot describe every setter OGNL binds through; use
     * {@link #findBindableAccessor} with {@link #hasValidAnnotatedMethod} instead
     */
    @Deprecated(since = "7.4.0", forRemoval = true)
    protected boolean hasValidAnnotatedPropertyDescriptor(Object target, PropertyDescriptor propDesc, long paramDepth) {
        Method relevantMethod = paramDepth == 0 ? propDesc.getWriteMethod() : propDesc.getReadMethod();
        return relevantMethod != null && hasValidAnnotatedMethod(target, relevantMethod, paramDepth);
    }

    protected boolean hasValidAnnotatedMethod(Object target, Method method, long paramDepth) {
        if (getPermittedInjectionDepth(method) < paramDepth) {
            String logMessage = format(
                    "Parameter injection for method [%s] on target [%s] rejected. Ensure it is annotated with @StrutsParameter with an appropriate 'depth'.",
                    method.getName(),
                    method.getDeclaringClass().getName());
            if (devMode) {
                notifyDeveloperOfError(LOG, target, logMessage);
            } else {
                LOG.debug(logMessage);
            }
            return false;
        }
        LOG.debug("Success: Matching annotated method [{}] of depth [{}] found on target [{}]",
                method.getName(), paramDepth, ultimateClass(target).getSimpleName());
        return true;
    }

    protected boolean hasValidAnnotatedField(Object target, String fieldName, long paramDepth) {
        Class<?> targetClass = ultimateClass(target);
        LOG.debug("No matching annotated method found for property [{}] of depth [{}] on target [{}], now also checking for public field",
                fieldName, paramDepth, targetClass.getSimpleName());
        Field field;
        try {
            field = targetClass.getDeclaredField(fieldName);
        } catch (NoSuchFieldException e) {
            LOG.debug("Matching field for property [{}] not found on target [{}]", fieldName, targetClass.getSimpleName());
            return false;
        }
        if (!Modifier.isPublic(field.getModifiers())) {
            LOG.debug("Matching field [{}] is not public on target [{}]", field.getName(), targetClass.getSimpleName());
            return false;
        }
        if (getPermittedInjectionDepth(field) < paramDepth) {
            String logMessage = format(
                    "Parameter injection for field [%s] on target [%s] rejected. Ensure it is annotated with @StrutsParameter with an appropriate 'depth'.",
                    field.getName(),
                    targetClass.getName());
            if (devMode) {
                notifyDeveloperOfError(LOG, target, logMessage);
            } else {
                LOG.debug(logMessage);
            }
            return false;
        }
        LOG.debug("Success: Matching annotated public field [{}] found for property of depth [{}] on target [{}]",
                field.getName(), paramDepth, targetClass.getSimpleName());
        return true;
    }

    protected int getPermittedInjectionDepth(AnnotatedElement element) {
        StrutsParameter annotation = getParameterAnnotation(element);
        if (annotation == null) {
            return -1;
        }
        return annotation.depth();
    }

    protected StrutsParameter getParameterAnnotation(AnnotatedElement element) {
        return element.getAnnotation(StrutsParameter.class);
    }

    protected Class<?> ultimateClass(Object target) {
        Objects.requireNonNull(target, "target");
        if (proxyService.isProxy(target)) {
            return proxyService.ultimateTargetClass(target);
        }
        return target.getClass();
    }

    protected BeanInfo getBeanInfo(Object target) {
        Class<?> targetClass = ultimateClass(target);
        try {
            return ognlUtil.getBeanInfo(targetClass);
        } catch (IntrospectionException e) {
            LOG.warn("Error introspecting target {} for parameter authorization", targetClass, e);
            return null;
        }
    }
}
