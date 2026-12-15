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

import org.apache.struts2.ActionContext;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.StubValueStack;
import org.apache.struts2.ognl.DefaultOgnlBeanInfoCacheFactory;
import org.apache.struts2.ognl.DefaultOgnlExpressionCacheFactory;
import org.apache.struts2.ognl.OgnlUtil;
import org.apache.struts2.ognl.StrutsOgnlGuard;
import org.apache.struts2.ognl.StrutsProxyCacheFactory;
import org.apache.struts2.text.DefaultTextProvider;
import org.apache.struts2.util.StrutsProxyService;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.proxy.LazyInitializer;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.aop.framework.ProxyFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.apache.struts2.ognl.OgnlCacheFactory.CacheType.LRU;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link StrutsParameterAuthorizer} — verifies that the extracted authorization logic works correctly
 * without any OGNL ThreadAllowlist side effects.
 */
public class ParameterAuthorizerTest {

    private StrutsParameterAuthorizer authorizer;
    private OgnlUtil ognlUtil;

    @Before
    public void setUp() {
        authorizer = new StrutsParameterAuthorizer();
        authorizer.setRequireAnnotations(Boolean.TRUE.toString());

        ognlUtil = new OgnlUtil(
                new DefaultOgnlExpressionCacheFactory<>(String.valueOf(1000), LRU.toString()),
                new DefaultOgnlBeanInfoCacheFactory<>(String.valueOf(1000), LRU.toString()),
                new StrutsOgnlGuard());
        authorizer.setOgnlUtil(ognlUtil);

        var proxyService = new StrutsProxyService(new StrutsProxyCacheFactory<>("1000", "basic"));
        authorizer.setProxyService(proxyService);
    }

    @After
    public void tearDown() {
        ActionContext.clear();
    }

    // --- requireAnnotations=false (backward compat) ---

    @Test
    public void requireAnnotationsDisabled_allAuthorized() {
        authorizer.setRequireAnnotations(Boolean.FALSE.toString());
        assertThat(authorizer.isAuthorized("anything", new SecureAction(), new SecureAction())).isTrue();
        assertThat(authorizer.isAuthorized("unannotatedProp", new SecureAction(), new SecureAction())).isTrue();
    }

    // --- Simple property (depth 0) ---

    @Test
    public void annotatedSetter_authorized() {
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("name", action, action)).isTrue();
    }

    @Test
    public void unannotatedSetter_rejected() {
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("role", action, action)).isFalse();
    }

    // --- Nested property (depth >= 1) ---

    @Test
    public void annotatedGetterDepthOne_nestedParam_authorized() {
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("address.city", action, action)).isTrue();
    }

    @Test
    public void annotatedGetterDepthZero_nestedParam_rejected() {
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("addressShallow.city", action, action)).isFalse();
    }

    @Test
    public void annotatedGetterDepthOne_doubleNested_rejected() {
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("address.city.zip", action, action)).isFalse();
    }

    // --- Public field ---

    @Test
    public void annotatedPublicField_authorized() {
        var action = new FieldAction();
        assertThat(authorizer.isAuthorized("publicStr", action, action)).isTrue();
    }

    @Test
    public void unannotatedPublicField_rejected() {
        var action = new FieldAction();
        assertThat(authorizer.isAuthorized("publicStrNotAnnotated", action, action)).isFalse();
    }

    // --- ModelDriven exemption ---

    @Test
    public void modelDriven_targetIsModel_allAuthorized() {
        var action = new ModelAction();
        var model = action.getModel();
        // target != action AND action instanceof ModelDriven → model is exempt
        assertThat(authorizer.isAuthorized("anyProperty", model, action)).isTrue();
        assertThat(authorizer.isAuthorized("nested.deep", model, action)).isTrue();
    }

    @Test
    public void modelDriven_unannotatedActionMember_rejected() {
        // The exemption covers the model, which is declared request surface by getModel().
        // It must not reach members declared on the action itself.
        var action = new ModelActionWithOwnMembers();
        assertThat(authorizer.isAuthorized("actionSecret", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_annotatedActionMember_authorized() {
        var action = new ModelActionWithOwnMembers();
        assertThat(authorizer.isAuthorized("actionAllowed", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_modelProperty_stillAuthorizedWithoutAnnotation() {
        // The whole point of the exemption: model properties need no annotation.
        var action = new ModelActionWithOwnMembers();
        assertThat(authorizer.isAuthorized("name", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_propertyOnNeitherModelNorAction_authorized() {
        // A model bound through a custom OGNL property accessor (e.g. a Map-backed model) declares no
        // bean property, and such a name cannot be reaching a member of the action either.
        var action = new ModelActionWithOwnMembers();
        assertThat(authorizer.isAuthorized("noSuchPropertyAnywhere", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_modelPropertyShadowingUnannotatedActionProperty_authorized() {
        // Declared on both. OGNL resolves against the stack top, which is the model, so the model's
        // property wins and needs no annotation even though the action's namesake is unannotated.
        var action = new ModelActionWithOwnMembers();
        assertThat(authorizer.isAuthorized("shared", action.getModel(), action)).isTrue();
    }

    @Test
    public void transitionMode_modelDrivenUnannotatedActionMember_exempt() {
        // Transition mode exists so an application can turn requireAnnotations on while it works
        // through annotating. It must reach ModelDriven actions too, or the actions affected by
        // scoping the exemption have no migration path.
        authorizer.setRequireAnnotationsTransitionMode(Boolean.TRUE.toString());
        var action = new ModelActionWithOwnMembers();
        assertThat(authorizer.isAuthorized("actionSecret", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_readOnlyModelPropertyShadowingUnannotatedActionSetter_rejected() {
        // Verified against a real value stack: with the model on top and only a getter for "shadow",
        // OGNL cannot assign to the model and moves on to the action, whose unannotated setter takes
        // the value. Exempting on the name alone would therefore expose the action's own member.
        var action = new ModelActionWithReadOnlyModelProperty();
        assertThat(authorizer.isAuthorized("shadow", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_readOnlyModelProperty_stillAuthorizedForNestedParameter() {
        // A getter is all a nested parameter needs of the root property: OGNL reads "shadow" from the
        // model and assigns further in. The model does absorb this one, so the exemption still applies.
        var action = new ModelActionWithReadOnlyModelProperty();
        assertThat(authorizer.isAuthorized("shadow.anything", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_inheritedPublicFieldOnAction_rejected() {
        // OGNL sets inherited public fields as readily as declared ones, so a field the action inherits
        // is still the action's own member and still needs the annotation.
        var action = new ModelActionInheritingPublicField();
        assertThat(authorizer.isAuthorized("inheritedSecret", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_inheritedPublicFieldOnModel_authorized() {
        // The mirror case: a public field the model inherits is model surface like any other.
        var action = new ModelActionWithInheritingModel();
        assertThat(authorizer.isAuthorized("inheritedModelField", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_staticFieldNamesakeOfUnannotatedActionProperty_rejected() {
        // A constant is not per-instance request surface and cannot absorb the parameter, so it must not
        // stand in for the model the way a real field would.
        var action = new ModelActionWithConstantNamesake();
        assertThat(authorizer.isAuthorized("constant", action.getModel(), action)).isFalse();
    }

    // --- Fluent setters (WW-5709) ---

    @Test
    public void annotatedFluentSetter_authorized() {
        // OGNL binds through any public one-argument setX method, whatever it returns; java.beans only
        // sees void ones. The annotation has to count on the method OGNL will actually call.
        var action = new FluentAction();
        assertThat(authorizer.isAuthorized("name", action, action)).isTrue();
    }

    @Test
    public void unannotatedFluentSetter_rejected() {
        var action = new FluentAction();
        assertThat(authorizer.isAuthorized("role", action, action)).isFalse();
    }

    @Test
    public void modelDriven_unannotatedFluentSetterOnAction_rejected() {
        // Invisible to java.beans, the fluent setter used to look declared on neither the model nor the
        // action and took the custom-accessor fallback, which is the one gap WW-5698 left open.
        var action = new ModelActionWithFluentSetter();
        assertThat(authorizer.isAuthorized("actionSecret", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_annotatedFluentSetterOnAction_authorized() {
        var action = new ModelActionWithFluentSetter();
        assertThat(authorizer.isAuthorized("actionAllowed", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_fluentSetterOnModelShadowingUnannotatedActionSetter_authorized() {
        // The model absorbs the parameter through its fluent setter, so the action's unannotated
        // namesake is never reached.
        var action = new ModelActionWithFluentModel();
        assertThat(authorizer.isAuthorized("shared", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_staticSetterNamesakeOfUnannotatedActionProperty_rejected() {
        // OGNL never invokes static methods on a request path, so a static setX on the model does not
        // absorb the parameter and must not exempt the action's namesake.
        var action = new ModelActionWithStaticSetterNamesake();
        assertThat(authorizer.isAuthorized("constant", action.getModel(), action)).isFalse();
    }

    @Test
    public void annotatedSetterOverridingGenericBaseSetter_authorized() {
        // The base class's erased setModel(Object) is listed alongside the override. The override is the
        // method OGNL invokes and the one the developer annotated, so it must be the one judged.
        var action = new GenericOverrideAction();
        assertThat(authorizer.isAuthorized("model", action, action)).isTrue();
    }

    @Test
    public void annotatedSetterBesideUnannotatedOverload_authorized() {
        // Overloads tie on inheritance depth and the Introspector lists them in type-name order, so
        // setAge(int) comes before setAge(String). Annotating either overload declares the property.
        var action = new OverloadedSetterAction();
        assertThat(authorizer.isAuthorized("age", action, action)).isTrue();
    }

    @Test
    public void modelDriven_classProperty_rejected() {
        // OgnlUtil introspects with Object as the stop class, so "class" shows up on no descriptor list
        // and looks like a name declared nowhere - the shape the custom-accessor fallback exempts. It is
        // not unknown, it is Object.getClass() on everything, and the non-ModelDriven path rejects it for
        // want of an annotation. The exemption must not make a ModelDriven action the exception.
        var action = new ModelActionWithOwnMembers();
        assertThat(authorizer.isAuthorized("class.classLoader.foo", action.getModel(), action)).isFalse();
        assertThat(authorizer.isAuthorized("class", action.getModel(), action)).isFalse();
    }

    @Test
    public void nonModelDrivenAction_classProperty_rejected() {
        // The behaviour the case above is being aligned with.
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("class.classLoader.foo", action, action)).isFalse();
    }

    @Test
    public void parameterNameBeginningWithNestingChar_rejected() {
        // Such a name has no root property to authorize. It used to reach charAt(0) on an empty string.
        var action = new ModelActionWithOwnMembers();
        assertThat(authorizer.isAuthorized(".actionSecret", action.getModel(), action)).isFalse();
        assertThat(authorizer.isAuthorized("[0].actionSecret", action.getModel(), action)).isFalse();
        assertThat(authorizer.isAuthorized("(actionSecret)", action.getModel(), action)).isFalse();
    }

    @Test
    public void parameterNameBeginningWithNestingChar_nonModelDriven_rejected() {
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized(".annotatedProp", action, action)).isFalse();
        assertThat(authorizer.isAuthorized("[0].annotatedProp", action, action)).isFalse();
    }

    @Test
    public void nonModelDrivenAction_differentTarget_notExempt() {
        // Regression test: when target != action but action does NOT implement ModelDriven,
        // the target should NOT be exempt from annotation checks.
        var action = new SecureAction();
        var nonActionTarget = new Pojo(); // different object, but action is not ModelDriven
        // Pojo has no @StrutsParameter annotations, so this should be rejected
        assertThat(authorizer.isAuthorized("name", nonActionTarget, action)).isFalse();
    }

    // --- Transition mode ---

    @Test
    public void transitionMode_depthZeroExempt() {
        authorizer.setRequireAnnotationsTransitionMode(Boolean.TRUE.toString());
        var action = new SecureAction();
        // depth-0 unannotated property should be exempt
        assertThat(authorizer.isAuthorized("role", action, action)).isTrue();
    }

    @Test
    public void transitionMode_depthOneNotExempt() {
        authorizer.setRequireAnnotationsTransitionMode(Boolean.TRUE.toString());
        var action = new SecureAction();
        // depth-1 unannotated property should NOT be exempt
        assertThat(authorizer.isAuthorized("unannotatedNested.prop", action, action)).isFalse();
    }

    // --- No matching member ---

    @Test
    public void nonexistentProperty_rejected() {
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("doesNotExist", action, action)).isFalse();
    }

    // --- Empty/null parameter name ---

    @Test
    public void nullParameterName_rejected() {
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized(null, action, action)).isFalse();
    }

    @Test
    public void emptyParameterName_rejected() {
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("", action, action)).isFalse();
    }

    @Test
    public void emptyParameterName_rejectedEvenWhenAnnotationsNotRequired() {
        authorizer.setRequireAnnotations(Boolean.FALSE.toString());
        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("", action, action)).isFalse();
        assertThat(authorizer.isAuthorized(null, action, action)).isFalse();
    }

    // --- resolveTarget ---

    @Test
    public void resolveTarget_nonModelDriven_returnsAction() {
        var action = new SecureAction();
        assertThat(authorizer.resolveTarget(action)).isSameAs(action);
    }

    @Test
    public void resolveTarget_modelDriven_returnsModelFromValueStack() {
        var action = new ModelAction();
        var model = action.getModel();
        var valueStack = new StubValueStack();
        valueStack.push(model);
        ActionContext.of().withValueStack(valueStack).bind();

        assertThat(authorizer.resolveTarget(action)).isSameAs(model);
    }

    @Test
    public void resolveTarget_modelDriven_stackTopEqualsAction_returnsAction() {
        // Edge case: ModelDriven action where stack top equals the action itself.
        // No exemption applies — target stays as action.
        var action = new ModelAction();
        var valueStack = new StubValueStack();
        valueStack.push(action);
        ActionContext.of().withValueStack(valueStack).bind();

        assertThat(authorizer.resolveTarget(action)).isSameAs(action);
    }

    // --- ModelDriven model behind a proxy ---

    private static final List<String> SPRING_PROXY_ONLY_NAMES = List.of(
            "targetSource", "exposeProxy", "preFiltered", "frozen", "targetSource.target", "advisors[0].order",
            "targetClass.name");

    private static <T> T cglibProxyOf(T target) {
        var factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);
        @SuppressWarnings("unchecked")
        T proxy = (T) factory.getProxy();
        return proxy;
    }

    @Test
    public void modelDriven_cglibProxiedModel_modelProperty_authorized() {
        var action = new SuppliedModelAction<>(cglibProxyOf(new Pojo()));
        assertThat(authorizer.isAuthorized("name", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_cglibProxiedModel_proxyOnlyProperty_rejected() {
        var action = new SuppliedModelAction<>(cglibProxyOf(new Pojo()));
        assertThat(SPRING_PROXY_ONLY_NAMES)
                .allSatisfy(name -> assertThat(authorizer.isAuthorized(name, action.getModel(), action))
                        .as(name).isFalse());
    }

    @Test
    public void modelDriven_cglibProxiedModel_cglibOnlyProperty_rejected() {
        var action = new SuppliedModelAction<>(cglibProxyOf(new Pojo()));
        assertThat(authorizer.isAuthorized("callbacks", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_jdkProxiedModel_modelProperty_authorized() {
        Named model = (Named) new ProxyFactory(new NamedPojo()).getProxy();
        var action = new SuppliedModelAction<>(model);
        assertThat(authorizer.isAuthorized("name", model, action)).isTrue();
    }

    @Test
    public void modelDriven_jdkProxiedModel_proxyOnlyProperty_rejected() {
        Named model = (Named) new ProxyFactory(new NamedPojo()).getProxy();
        var action = new SuppliedModelAction<>(model);
        assertThat(SPRING_PROXY_ONLY_NAMES)
                .allSatisfy(name -> assertThat(authorizer.isAuthorized(name, model, action)).as(name).isFalse());
    }

    @Test
    public void modelDriven_hibernateProxiedModel_proxyOnlyProperty_rejected() {
        var model = new HibernateProxiedPojo(new Pojo());
        var action = new SuppliedModelAction<Pojo>(model);
        assertThat(authorizer.isAuthorized("name", model, action)).isTrue();
        assertThat(authorizer.isAuthorized("hibernateLazyInitializer.session", model, action)).isFalse();
    }

    @Test
    public void modelDriven_proxiedModelWithGetterOfTheSameName_proxyOnlySetter_rejected() {
        var action = new SuppliedModelAction<>(cglibProxyOf(new PojoReadingExposeProxy()));
        assertThat(authorizer.isAuthorized("exposeProxy", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_proxiedModelWithSetterOfAnotherSignature_proxyOnlySetter_rejected() {
        var action = new SuppliedModelAction<>(cglibProxyOf(new PojoWithTwoArgumentPreFilteredSetter()));
        assertThat(authorizer.isAuthorized("preFiltered", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_proxiedMapModel_proxyOnlyProperty_rejected() {
        @SuppressWarnings("unchecked")
        Map<String, Object> model = (Map<String, Object>) new ProxyFactory(new HashMap<String, Object>()).getProxy();
        var action = new SuppliedModelAction<>(model);
        assertThat(authorizer.isAuthorized("exposeProxy", model, action)).isFalse();
        assertThat(authorizer.isAuthorized("anyKey", model, action)).isTrue();
    }

    @Test
    public void modelDriven_jdkProxyWithoutTarget_proxyOnlyProperty_rejected() {
        var factory = new ProxyFactory();
        factory.addInterface(Named.class);
        Named model = (Named) factory.getProxy();
        var action = new SuppliedModelAction<>(model);
        assertThat(authorizer.isAuthorized("exposeProxy", model, action)).isFalse();
        assertThat(authorizer.isAuthorized("name", model, action)).isTrue();
    }

    @Test
    public void transitionMode_proxiedModel_proxyOnlyProperty_rejected() {
        authorizer.setRequireAnnotationsTransitionMode(Boolean.TRUE.toString());
        var action = new SuppliedModelAction<>(cglibProxyOf(new Pojo()));
        assertThat(authorizer.isAuthorized("exposeProxy", action.getModel(), action)).isFalse();
        assertThat(authorizer.isAuthorized("name", action.getModel(), action)).isTrue();
    }

    @Test
    public void transitionMode_proxiedAction_proxyOnlyProperty_rejected() {
        authorizer.setRequireAnnotationsTransitionMode(Boolean.TRUE.toString());
        var action = cglibProxyOf(new SecureAction());
        assertThat(authorizer.isAuthorized("exposeProxy", action, action)).isFalse();
        assertThat(authorizer.isAuthorized("role", action, action)).isTrue();
    }

    @Test
    public void modelDriven_proxiedModelOfGenericInterface_modelProperty_authorized() {
        @SuppressWarnings("unchecked")
        Holder<String> jdkProxy = (Holder<String>) new ProxyFactory(new StringHolder()).getProxy();
        assertThat(authorizer.isAuthorized("value", jdkProxy, new SuppliedModelAction<>(jdkProxy))).isTrue();

        StringHolder cglibProxy = cglibProxyOf(new StringHolder());
        assertThat(authorizer.isAuthorized("value", cglibProxy, new SuppliedModelAction<>(cglibProxy))).isTrue();
    }

    @Test
    public void modelDriven_proxiedModel_nameNoClassDeclares_stillAuthorized() {
        var action = new SuppliedModelAction<>(cglibProxyOf(new Pojo()));
        assertThat(authorizer.isAuthorized("anyProperty", action.getModel(), action)).isTrue();
        assertThat(authorizer.isAuthorized("nested.deep", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_plainModel_namesOfProxyProperties_stillAuthorized() {
        var action = new SuppliedModelAction<>(new Pojo());
        assertThat(SPRING_PROXY_ONLY_NAMES)
                .allSatisfy(name -> assertThat(authorizer.isAuthorized(name, action.getModel(), action))
                        .as(name).isTrue());
    }

    // --- ModelDriven fallback and objects further down the value stack (WW-5820) ---

    private ModelActionWithOwnMembers chainedModelDrivenAction(Object previousAction) {
        // A chain result runs the next action on the same value stack, so the previous action stays in the root
        // below the chained action and its model.
        var action = new ModelActionWithOwnMembers();
        var valueStack = new StubValueStack();
        valueStack.push(previousAction);
        valueStack.push(action);
        valueStack.push(action.getModel());
        ActionContext.of().withValueStack(valueStack).bind();
        return action;
    }

    @Test
    public void modelDriven_propertyOnNeither_declaredUnannotatedBelowInStack_rejected() {
        var action = chainedModelDrivenAction(new PreviousAction());
        assertThat(authorizer.isAuthorized("foo", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_propertyOnNeither_declaredAnnotatedBelowInStack_authorized() {
        var action = chainedModelDrivenAction(new AnnotatedPreviousAction());
        assertThat(authorizer.isAuthorized("foo", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_propertyOnNothingInStack_stillTakesFallback() {
        var action = chainedModelDrivenAction(new PreviousAction());
        assertThat(authorizer.isAuthorized("mapKey", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_modelAndAnnotatedActionMembers_unaffectedByObjectsBelow() {
        var action = chainedModelDrivenAction(new PreviousAction());
        assertThat(authorizer.isAuthorized("name", action.getModel(), action)).isTrue();
        assertThat(authorizer.isAuthorized("actionAllowed", action.getModel(), action)).isTrue();
        assertThat(authorizer.isAuthorized("actionSecret", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_mapModel_namesakeUnannotatedBelowInStack_authorized() {
        // A Map-backed model absorbs the parameter through map.put before the write can reach a namesake setter
        // further down, so the model takes it and the exemption applies. CompoundRootAccessor stops at the model.
        var action = new MapModelAction();
        var valueStack = new StubValueStack();
        valueStack.push(new PreviousAction());
        valueStack.push(action);
        valueStack.push(action.getModel());
        ActionContext.of().withValueStack(valueStack).bind();

        assertThat(authorizer.isAuthorized("foo", action.getModel(), action)).isTrue();
    }

    @Test
    public void modelDriven_propertyOnNothingInStack_previousMapModelBelow_rejected() {
        // A previous action's Map model sitting below the action takes any name through map.put, so the parameter
        // lands there rather than taking the fallback. A Map carries no annotated member, so it is rejected.
        var action = new ModelActionWithOwnMembers();
        var valueStack = new StubValueStack();
        valueStack.push(new PreviousAction());
        valueStack.push(new HashMap<String, Object>());
        valueStack.push(action);
        valueStack.push(action.getModel());
        ActionContext.of().withValueStack(valueStack).bind();

        assertThat(authorizer.isAuthorized("mapKey", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_nonChained_textProviderPropertyBelowInStack_rejected() {
        // A real OgnlValueStack keeps a DefaultTextProvider at the bottom of the root, so even a non-chained
        // ModelDriven request has an object below the action whose own settable properties this scoping now holds
        // to the annotation requirement. localizedTextProvider is one such unannotated property.
        var action = new ModelActionWithOwnMembers();
        var valueStack = new StubValueStack();
        valueStack.push(new DefaultTextProvider());
        valueStack.push(action);
        valueStack.push(action.getModel());
        ActionContext.of().withValueStack(valueStack).bind();

        assertThat(authorizer.isAuthorized("localizedTextProvider", action.getModel(), action)).isFalse();
    }

    @Test
    public void modelDriven_mapModel_classAtDepthZero_rejected() {
        // A Map-backed model takes any depth-0 name through map.put, "class" included, so without checking
        // "class" before the model it would be exempted where the non-ModelDriven path rejects it. "class" is
        // Object.getClass() on everything, never request surface, so it is rejected whatever the model is.
        var action = new MapModelAction();
        var valueStack = new StubValueStack();
        valueStack.push(action);
        valueStack.push(action.getModel());
        ActionContext.of().withValueStack(valueStack).bind();

        assertThat(authorizer.isAuthorized("class", action.getModel(), action)).isFalse();
    }

    // --- Inner test classes ---

    // --- WW-5884: OGNL channels authorize the parsed expression, body channels the text of the path ---

    /** As the OGNL channels do: the parsed path if there is one, otherwise the name. */
    private boolean authorizeParsed(String name, Object target, Object action) {
        ParameterPath path = ParameterPath.parse(name, ognlUtil);
        return path == null
                ? authorizer.isAuthorized(name, target, action)
                : authorizer.isPathAuthorized(path, target, action);
    }

    @Test
    public void parsed_quotedKeyContainingADot_isOneLevel_authorizedAtDepthOne() {
        // The text-based derivation counts the '.' inside the key and asks for depth 2
        var action = new MapHolderAction();
        assertThat(authorizeParsed("settings['a.b']", action, action)).isTrue();
        assertThat(authorizer.isAuthorized("settings['a.b']", action, action)).isFalse();
    }

    @Test
    public void parsed_quotedKeyContainingADot_secondLevel_stillRejectedAtDepthOne() {
        var action = new MapHolderAction();
        assertThat(authorizeParsed("settings['a.b'].c", action, action)).isFalse();
    }

    @Test
    public void parsed_nameWithoutNamedRoot_rejected() {
        var action = new SecureAction();
        assertThat(authorizeParsed("[0].name", action, action)).isFalse();
        assertThat(authorizeParsed("['name']", action, action)).isFalse();
    }

    @Test
    public void parsed_unparsableName_rejected() {
        var action = new SecureAction();
        assertThat(authorizeParsed("address..city", action, action)).isFalse();
    }

    @Test
    public void parsed_stepContainingAFurtherPath_rejected() {
        var mapAction = new MapHolderAction();
        assertThat(authorizeParsed("settings[a.b.c]", mapAction, mapAction)).isFalse();
        assertThat(authorizeParsed("settings.{a.b.c}", mapAction, mapAction)).isFalse();
        assertThat(authorizeParsed("settings.a(b.c.d)", mapAction, mapAction)).isFalse();
        var action = new SecureAction();
        assertThat(authorizeParsed("address[inner.city]", action, action)).isFalse();
    }

    @Test
    public void parsed_requireAnnotationsOff_stillPermitsEverything() {
        authorizer.setRequireAnnotations(Boolean.FALSE.toString());
        var action = new SecureAction();
        assertThat(authorizeParsed("address..city", action, action)).isTrue();
        assertThat(authorizeParsed("address.city", action, action)).isTrue();
    }

    /**
     * The JSON and REST plugins describe where a body value goes with a path they build themselves ({@code prefix + "."
     * + name}). It is not an OGNL expression, so names that are OGNL keywords or not OGNL identifiers must keep binding.
     */
    @Test
    public void bodyPaths_notOgnlExpressions_keepTheTextDerivation() {
        var keywords = new KeywordPropertyAction();
        assertThat(authorizer.isAuthorized("new", keywords, keywords)).isTrue();
        assertThat(authorizer.isAuthorized("in", keywords, keywords)).isTrue();
        assertThat(authorizer.isAuthorized("not", keywords, keywords)).isTrue();

        var action = new SecureAction();
        assertThat(authorizer.isAuthorized("address.new", action, action)).isTrue();
        assertThat(authorizer.isAuthorized("address.city", action, action)).isTrue();

        var mapAction = new MapHolderAction();
        assertThat(authorizer.isAuthorized("settings.in", mapAction, mapAction)).isTrue();
        assertThat(authorizer.isAuthorized("settings.my-key", mapAction, mapAction)).isTrue();
        assertThat(authorizer.isAuthorized("settings.1st", mapAction, mapAction)).isTrue();
        assertThat(authorizer.isAuthorized("settings.@type", mapAction, mapAction)).isTrue();
    }

    @Test
    public void bodyPaths_stillRejectedBeyondTheAnnotatedDepth() {
        var mapAction = new MapHolderAction();
        assertThat(authorizer.isAuthorized("settings.in.deeper", mapAction, mapAction)).isFalse();
        var keywords = new KeywordPropertyAction();
        assertThat(authorizer.isAuthorized("unannotated", keywords, keywords)).isFalse();
    }

    public static class KeywordPropertyAction {
        private boolean isNew;
        private String in;
        private String not;
        private String unannotated;

        @StrutsParameter
        public void setNew(boolean isNew) { this.isNew = isNew; }
        public boolean isNew() { return isNew; }

        @StrutsParameter
        public void setIn(String in) { this.in = in; }
        public String getIn() { return in; }

        @StrutsParameter
        public void setNot(String not) { this.not = not; }
        public String getNot() { return not; }

        public void setUnannotated(String unannotated) { this.unannotated = unannotated; }
        public String getUnannotated() { return unannotated; }
    }

    public static class MapHolderAction {
        private final Map<String, Object> settings = new HashMap<>();

        @StrutsParameter(depth = 1)
        public Map<String, Object> getSettings() {
            return settings;
        }
    }

    public static class PreviousAction {
        private String foo;

        // NO @StrutsParameter
        public void setFoo(String foo) { this.foo = foo; }
        public String getFoo() { return foo; }
    }

    public static class AnnotatedPreviousAction {
        private String foo;

        @StrutsParameter
        public void setFoo(String foo) { this.foo = foo; }
        public String getFoo() { return foo; }
    }

    public static class SecureAction {
        private String name;
        private String role;
        private Address address;
        private Address addressShallow;

        @StrutsParameter
        public void setName(String name) { this.name = name; }
        public String getName() { return name; }

        // NO @StrutsParameter — must be rejected
        public void setRole(String role) { this.role = role; }
        public String getRole() { return role; }

        @StrutsParameter(depth = 1)
        public Address getAddress() { return address; }
        public void setAddress(Address address) { this.address = address; }

        @StrutsParameter
        public Address getAddressShallow() { return addressShallow; }
        public void setAddressShallow(Address address) { this.addressShallow = address; }

        // Unannotated getter for nested param test
        public Object getUnannotatedNested() { return null; }
    }

    public static class Address {
        private String city;
        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
    }

    public static class FieldAction {
        @StrutsParameter
        public String publicStr;

        public String publicStrNotAnnotated;
    }

    public static class ModelAction implements ModelDriven<Pojo> {
        @Override
        public Pojo getModel() { return new Pojo(); }
    }

    public static class ModelActionWithOwnMembers implements ModelDriven<Pojo> {
        private final Pojo model = new Pojo();
        private String actionSecret;
        private String actionAllowed;

        @Override
        public Pojo getModel() { return model; }

        // NO @StrutsParameter — declared on the action, so the model exemption must not cover it
        public void setActionSecret(String actionSecret) { this.actionSecret = actionSecret; }
        public String getActionSecret() { return actionSecret; }

        @StrutsParameter
        public void setActionAllowed(String actionAllowed) { this.actionAllowed = actionAllowed; }
        public String getActionAllowed() { return actionAllowed; }

        // Namesake of a model property, deliberately unannotated
        private String shared;
        public void setShared(String shared) { this.shared = shared; }
        public String getShared() { return shared; }
    }

    public static class MapModelAction implements ModelDriven<Map<String, Object>> {
        private final Map<String, Object> model = new HashMap<>();

        @Override
        public Map<String, Object> getModel() { return model; }
    }

    public static class ReadOnlyShadowModel {
        public String getShadow() { return "read-only"; }
    }

    public static class ModelActionWithReadOnlyModelProperty implements ModelDriven<ReadOnlyShadowModel> {
        private final ReadOnlyShadowModel model = new ReadOnlyShadowModel();
        private String shadow;

        @Override
        public ReadOnlyShadowModel getModel() { return model; }

        // NO @StrutsParameter — the model only reads "shadow", so a depth-0 parameter lands here
        public void setShadow(String shadow) { this.shadow = shadow; }
        public String getShadow() { return shadow; }
    }

    public static class BaseWithPublicField {
        public String inheritedSecret;
    }

    public static class ModelActionInheritingPublicField extends BaseWithPublicField implements ModelDriven<Pojo> {
        private final Pojo model = new Pojo();

        @Override
        public Pojo getModel() { return model; }
    }

    public static class ModelInheritingPublicField extends BaseWithPublicModelField {
    }

    public static class BaseWithPublicModelField {
        public String inheritedModelField;
    }

    public static class ModelActionWithInheritingModel implements ModelDriven<ModelInheritingPublicField> {
        private final ModelInheritingPublicField model = new ModelInheritingPublicField();

        @Override
        public ModelInheritingPublicField getModel() { return model; }
    }

    public static class ModelWithConstant {
        public static final String constant = "not request surface";
    }

    public static class ModelActionWithConstantNamesake implements ModelDriven<ModelWithConstant> {
        private final ModelWithConstant model = new ModelWithConstant();
        private String constant;

        @Override
        public ModelWithConstant getModel() { return model; }

        // NO @StrutsParameter
        public void setConstant(String constant) { this.constant = constant; }
        public String getConstant() { return constant; }
    }

    public static class FluentAction {
        private String name;
        private String role;

        @StrutsParameter
        public FluentAction setName(String name) { this.name = name; return this; }
        public String getName() { return name; }

        // NO @StrutsParameter
        public FluentAction setRole(String role) { this.role = role; return this; }
        public String getRole() { return role; }
    }

    public static class ModelActionWithFluentSetter implements ModelDriven<Pojo> {
        private final Pojo model = new Pojo();
        private String actionSecret;
        private String actionAllowed;

        @Override
        public Pojo getModel() { return model; }

        // NO @StrutsParameter
        public ModelActionWithFluentSetter setActionSecret(String actionSecret) { this.actionSecret = actionSecret; return this; }
        public String getActionSecret() { return actionSecret; }

        @StrutsParameter
        public ModelActionWithFluentSetter setActionAllowed(String actionAllowed) { this.actionAllowed = actionAllowed; return this; }
        public String getActionAllowed() { return actionAllowed; }
    }

    public static class FluentModel {
        private String shared;
        public FluentModel setShared(String shared) { this.shared = shared; return this; }
        public String getShared() { return shared; }
    }

    public static class ModelActionWithFluentModel implements ModelDriven<FluentModel> {
        private final FluentModel model = new FluentModel();
        private String shared;

        @Override
        public FluentModel getModel() { return model; }

        // NO @StrutsParameter
        public void setShared(String shared) { this.shared = shared; }
        public String getShared() { return shared; }
    }

    public static class ModelWithStaticSetter {
        public static void setConstant(String ignored) { }
    }

    public static class ModelActionWithStaticSetterNamesake implements ModelDriven<ModelWithStaticSetter> {
        private final ModelWithStaticSetter model = new ModelWithStaticSetter();
        private String constant;

        @Override
        public ModelWithStaticSetter getModel() { return model; }

        // NO @StrutsParameter
        public void setConstant(String constant) { this.constant = constant; }
        public String getConstant() { return constant; }
    }

    public static class GenericBase<T> {
        public void setModel(T model) { }
    }

    public static class GenericOverrideAction extends GenericBase<String> {
        private String model;

        @StrutsParameter
        @Override
        public void setModel(String model) { this.model = model; }
        public String getModel() { return model; }
    }

    public static class OverloadedSetterAction {
        private String age;

        @StrutsParameter
        public void setAge(String age) { this.age = age; }
        // NO @StrutsParameter - convenience overload
        public void setAge(int age) { this.age = String.valueOf(age); }
        public String getAge() { return age; }
    }

    public static class SuppliedModelAction<T> implements ModelDriven<T> {
        private final T model;

        public SuppliedModelAction(T model) { this.model = model; }

        @Override
        public T getModel() { return model; }
    }

    public static class PojoReadingExposeProxy extends Pojo {
        public boolean isExposeProxy() { return false; }
    }

    public static class PojoWithTwoArgumentPreFilteredSetter extends Pojo {
        public void setPreFiltered(int first, int second) { }
    }

    public interface Holder<T> {
        T getValue();
        void setValue(T value);
    }

    public static class StringHolder implements Holder<String> {
        private String value;
        @Override
        public String getValue() { return value; }
        @Override
        public void setValue(String value) { this.value = value; }
    }

    public interface Named {
        String getName();
        void setName(String name);
    }

    public static class NamedPojo implements Named {
        private String name;
        @Override
        public String getName() { return name; }
        @Override
        public void setName(String name) { this.name = name; }
    }

    public static class HibernateProxiedPojo extends Pojo implements HibernateProxy {
        private final transient LazyInitializer lazyInitializer = mock(LazyInitializer.class);

        public HibernateProxiedPojo(Pojo target) {
            when(lazyInitializer.getImplementation()).thenReturn(target);
        }

        @Override
        public Object writeReplace() { return this; }

        @Override
        public LazyInitializer getHibernateLazyInitializer() { return lazyInitializer; }
    }

    public static class Pojo {
        private String name;
        private String shared;
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getShared() { return shared; }
        public void setShared(String shared) { this.shared = shared; }
    }
}
