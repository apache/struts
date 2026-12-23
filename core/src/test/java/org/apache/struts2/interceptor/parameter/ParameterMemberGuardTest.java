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
import org.apache.struts2.ActionSupport;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.dispatcher.HttpParameters;
import org.apache.struts2.dispatcher.Parameter;
import org.apache.struts2.ognl.ParameterMemberGuard;
import org.apache.struts2.util.CreateIfNull;
import org.apache.struts2.util.KeyProperty;
import org.apache.struts2.util.MemberAccessValueStack;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;
import org.apache.struts2.util.reflection.ReflectionContextState;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Binds through a real OGNL value stack, so these tests see the members OGNL actually resolves. No authorizer
 * pre-check runs here unless a test asks for one: what they pin is that the guard alone holds when the prediction in
 * {@link StrutsParameterAuthorizer#isAuthorized} has drifted from OGNL.
 */
public class ParameterMemberGuardTest extends XWorkTestCase {

    private StrutsParameterAuthorizer authorizer;
    private ValueStack stack;

    @Override
    public void setUp() throws Exception {
        super.setUp();
        authorizer = container.inject(StrutsParameterAuthorizer.class);
        authorizer.setRequireAnnotations(Boolean.TRUE.toString());
        stack = container.getInstance(ValueStackFactory.class).createValueStack();
        ReflectionContextState.setCreatingNullObjects(stack.getContext(), true);
        ReflectionContextState.setDenyMethodExecution(stack.getContext(), true);
        ActionContext.getContext().withValueStack(stack);
    }

    private void bind(Object target, Object action, String name) {
        var guarded = (MemberAccessValueStack) stack;
        guarded.useParameterMemberGuard(authorizer.memberGuard(name, target, action, stack.getRoot()));
        try {
            stack.setParameter(name, "value");
        } catch (RuntimeException ignored) {
            // a rejected member surfaces as a failed property lookup
        } finally {
            guarded.useParameterMemberGuard(null);
        }
    }

    private void bindOn(Object action, String name) {
        stack.push(action);
        bind(action, action, name);
    }

    private void bindWithoutAnnotationsOn(Object action, String name) {
        authorizer.setRequireAnnotations(Boolean.FALSE.toString());
        bindOn(action, name);
        authorizer.setRequireAnnotations(Boolean.TRUE.toString());
    }

    public void testAnnotatedSetterBinds() {
        var action = new GuardedAction();
        bindOn(action, "open");
        assertEquals("value", action.open);
    }

    public void testUnannotatedSetterDoesNotBind() {
        var action = new GuardedAction();
        bindOn(action, "secret");
        assertNull(action.secret);
    }

    public void testUnannotatedFluentSetterDoesNotBind() {
        var action = new GuardedAction();
        bindOn(action, "fluentSecret");
        assertNull(action.fluentSecret);
    }

    public void testAnnotatedFluentSetterBinds() {
        var action = new GuardedAction();
        bindOn(action, "fluentOpen");
        assertEquals("value", action.fluentOpen);
    }

    public void testUnannotatedPublicFieldDoesNotBind() {
        var action = new GuardedAction();
        bindOn(action, "publicSecret");
        assertNull(action.publicSecret);
    }

    public void testAnnotatedPublicFieldBinds() {
        var action = new GuardedAction();
        bindOn(action, "publicOpen");
        assertEquals("value", action.publicOpen);
    }

    public void testAnnotatedPublicFieldAuthorizesItsUnannotatedSetter() {
        var action = new GuardedAction();
        bindOn(action, "fieldBacked");
        assertEquals("value", action.fieldBacked);
    }

    public void testAnnotatedOverloadAuthorizesTheOverloadOgnlPicks() {
        var action = new GuardedAction();
        bindOn(action, "overloaded");
        assertEquals("value", action.overloaded);
    }

    public void testNestedParameterThroughGetterOfEnoughDepthBinds() {
        var action = new GuardedAction();
        action.nested = new Nested();
        bindOn(action, "nested.name");
        assertEquals("value", action.nested.name);
    }

    public void testNestedParameterThroughGetterOfTooLittleDepthDoesNotBind() {
        var action = new GuardedAction();
        action.shallow = new Nested();
        bindOn(action, "shallow.name");
        assertNull(action.shallow.name);
    }

    public void testNestedParameterThroughUnannotatedGetterDoesNotBind() {
        var action = new GuardedAction();
        action.unannotated = new Nested();
        bindOn(action, "unannotated.name");
        assertNull(action.unannotated.name);
    }

    public void testNullHandlerCreatesTheRootThroughItsUnannotatedSetter() {
        var action = new GuardedAction();
        bindOn(action, "nested.name");
        assertNotNull(action.nested);
        assertEquals("value", action.nested.name);
    }

    public void testNullHandlerDoesNotCreateARootWhoseGetterIsUnannotated() {
        var action = new GuardedAction();
        bindOn(action, "unannotated.name");
        assertNull(action.unannotated);
    }

    public void testModelMembersAreExemptButTheActionsAreNot() {
        var action = new GuardedModelAction();
        stack.push(action);
        stack.push(action.getModel());

        bind(action.getModel(), action, "name");
        bind(action.getModel(), action, "secret");

        assertEquals("value", action.getModel().name);
        assertNull(action.secret);
    }

    public void testObjectBelowTheActionIsHeldToTheAnnotation() {
        var previous = new GuardedAction();
        var action = new GuardedModelAction();
        stack.push(previous);
        stack.push(action);
        stack.push(action.getModel());

        bind(action.getModel(), action, "open");
        bind(action.getModel(), action, "fluentSecret");

        assertEquals("value", previous.open);
        assertNull(previous.fluentSecret);
    }

    public void testTransitionModeExemptsDepthZeroOnly() {
        authorizer.setRequireAnnotationsTransitionMode(Boolean.TRUE.toString());
        var action = new GuardedAction();
        action.unannotated = new Nested();

        bindOn(action, "secret");
        bind(action, action, "unannotated.name");

        assertEquals("value", action.secret);
        assertNull(action.unannotated.name);
    }

    public void testGuardPermitsEverythingWithoutRequireAnnotations() {
        authorizer.setRequireAnnotations(Boolean.FALSE.toString());
        var action = new GuardedAction();
        bindOn(action, "secret");
        assertEquals("value", action.secret);
    }

    public void testGuardIsRemovedWhenBindingEnds() {
        var action = new GuardedAction();
        bindOn(action, "secret");
        stack.setValue("secret", "value");
        assertEquals("value", action.secret);
    }

    public void testInterceptorFailsClosedWhenThePredictionHasDrifted() {
        var interceptor = driftedInterceptor(Boolean.TRUE.toString());
        var action = new GuardedAction();
        stack.push(action);

        interceptor.applyParametersOnStack(stack, secretParameter(), action);

        assertNull(action.secret);
    }

    public void testInterceptorBindsAsBeforeWhileTheFlagIsOff() {
        var interceptor = driftedInterceptor(Boolean.FALSE.toString());
        var action = new GuardedAction();
        stack.push(action);

        interceptor.applyParametersOnStack(stack, secretParameter(), action);

        assertEquals("value", action.secret);
    }

    public void testFlagNeedsRequireAnnotations() {
        var interceptor = driftedInterceptor(Boolean.TRUE.toString());
        interceptor.setRequireAnnotations(Boolean.FALSE.toString());
        var action = new GuardedAction();
        stack.push(action);

        interceptor.applyParametersOnStack(stack, secretParameter(), action);

        assertEquals("value", action.secret);
    }

    public void testNestedObjectAlsoInTheRootBindsThroughItsAnnotatedGetter() {
        var action = new GuardedAction();
        action.nested = new Nested();
        stack.push(action);
        stack.push(action.nested);

        bind(action, action, "nested.name");

        assertEquals("value", action.nested.name);
    }

    public void testNestedObjectAlsoInTheRootIsNotReachedThroughAnUnannotatedGetter() {
        var action = new GuardedAction();
        action.unannotated = new Nested();
        stack.push(action);
        stack.push(action.unannotated);

        bind(action, action, "unannotated.name");

        assertNull(action.unannotated.name);
    }

    public void testRefusedParameterIsNotBoundByAMapLowerInTheRoot() {
        var below = new HashMap<String, Object>();
        var action = new GuardedAction();
        stack.push(below);
        stack.push(action);

        bind(action, action, "secret");

        assertNull(action.secret);
        assertFalse(below.containsKey("secret"));
    }

    public void testRefusedRootIsNotTakenFromAMapLowerInTheRoot() {
        var fromMap = new Nested();
        var below = new HashMap<String, Object>(Map.of("unannotated", fromMap));
        var action = new GuardedAction();
        stack.push(below);
        stack.push(action);

        bind(action, action, "unannotated.name");

        assertNull(fromMap.name);
        assertNull(action.unannotated);
    }

    public void testCapitalizedNameOfAnAnnotatedFieldBindsThroughItsSetter() {
        var action = new GuardedAction();
        bindOn(action, "FieldBacked");
        assertEquals("value", action.fieldBacked);
    }

    public void testRefusalIsReportedOnceInDevMode() {
        authorizer.setDevMode(Boolean.TRUE.toString());
        var action = new CountingAction();
        container.inject(action);

        bindOn(action, "secret");

        assertNull(action.secret);
        assertEquals(1, action.notifications);
    }

    public void testRefusalNamesTheSettingInDevMode() {
        authorizer.setDevMode(Boolean.TRUE.toString());
        var action = new CountingAction();
        container.inject(action);

        bindOn(action, "secret");

        assertTrue(action.lastNotification.contains("struts.parameters.requireAnnotations.enforceOnResolvedMember"));
    }

    public void testRefusedRootGetterIsReportedOnceAndNotCreatedInDevMode() {
        authorizer.setDevMode(Boolean.TRUE.toString());
        var action = new CountingAction();
        container.inject(action);

        bindOn(action, "unannotated.name");

        assertNull(action.unannotated);
        assertEquals(1, action.notifications);
    }

    public void testNullHandlerStoreMustBeTheBeanSetterOfWhatTheGetterReturns() throws Exception {
        var action = new StoringAction();
        stack.push(action);

        assertTrue(permitsAfterRootGetter(action, StoringAction.class.getMethod("setNested", Nested.class)));
        assertFalse(permitsAfterRootGetter(action, StoringAction.class.getMethod("putNested", Nested.class)));
        assertFalse(permitsAfterRootGetter(action, StoringAction.class.getMethod("setNested", String.class)));
    }

    public void testCreatedRootIsStoredThroughASetterTakingASubtypeOfWhatTheGetterReturns() {
        var action = new ItemsAction();
        bindOn(action, "items[0].name");
        assertNotNull(action.items);
        assertEquals("value", action.items.get(0).name);
    }

    public void testCreatedRootIsStoredThroughTheOverriddenSetterOfAGenericBase() {
        var action = new NestedItemAction();
        bindOn(action, "item.name");
        assertNotNull(action.stored);
        assertEquals("value", action.stored.name);
    }

    public void testCreatedRootIsStoredThroughThePublicFieldOfTheProperty() {
        var action = new FieldStoringAction();
        bindOn(action, "item.name");
        assertNotNull(action.item);
        assertEquals("value", action.item.name);
    }

    public void testCreatedRootIsNotStoredThroughAnotherPublicField() throws Exception {
        var action = new FieldStoringAction();
        stack.push(action);
        var guard = authorizer.memberGuard("item.name", action, action, stack.getRoot());
        assertTrue(guard.permits(action, FieldStoringAction.class.getMethod("getItem"), "item"));

        assertTrue(guard.permits(action, FieldStoringAction.class.getField("item"), "item"));
        assertFalse(guard.permits(action, FieldStoringAction.class.getField("other"), "other"));
    }

    public void testPublicFieldAloneDoesNotBind() {
        var action = new FieldStoringAction();
        bindOn(action, "label");
        bind(action, action, "other.name");
        assertEquals("existing", action.label);
        assertEquals("existing", action.other.name);

        var twin = new FieldStoringAction();
        bindWithoutAnnotationsOn(twin, "label");
        bindWithoutAnnotationsOn(twin, "other.name");
        assertEquals("value", twin.label);
        assertEquals("value", twin.other.name);
    }

    public void testCreatedRootIsStoredThroughAccessorsOverridingAGenericBase() {
        var action = new OverridingItemAction();
        bindOn(action, "item.name");
        assertNotNull(action.stored);
        assertEquals("value", action.stored.name);
    }

    public void testRootIsCreatedBetweenUnrelatedObjects() {
        var action = new ItemsAction();
        stack.push(new CountingAction());
        stack.push(action);
        stack.push(new CountingAction());

        bind(action, action, "items[0].name");

        assertNotNull(action.items);
        assertEquals("value", action.items.get(0).name);
    }

    public void testGetterOnlyObjectAboveKeepsTheRootFromBeingCreatedWithAndWithoutTheCheck() {
        for (var requireAnnotations : List.of("true", "false")) {
            authorizer.setRequireAnnotations(requireAnnotations);
            var below = new AnnotatedUpperAction();
            stack.push(below);

            bindOn(new GetterOnlyAction(), "nested.name");

            assertNull(below.nested);
        }
    }

    public void testBackReferenceDoesNotReachTheSetterTakingASubtypeOfTheGetter() {
        var action = new CollectionGetterAction();
        var items = action.items;
        bindOn(action, "items[0].owner.items");
        assertSame(items, action.items);

        bindWithoutAnnotationsOn(action, "items[0].owner.items");
        assertNotSame(items, action.items);
    }

    public void testBackReferenceDoesNotReachTheSetterOfTheGettersType() {
        var action = new ListGetterAction();
        var items = action.items;
        bindOn(action, "items[0].owner.items");
        assertSame(items, action.items);

        bindWithoutAnnotationsOn(action, "items[0].owner.items");
        assertNotSame(items, action.items);
    }

    public void testBackReferenceDoesNotReachThePublicField() {
        var action = new ListFieldAction();
        var items = action.items;
        bindOn(action, "items[0].owner.items");
        assertSame(items, action.items);

        bindWithoutAnnotationsOn(action, "items[0].owner.items");
        assertNotSame(items, action.items);
    }

    public void testGetterReturningItsOwnerDoesNotReachANarrowerSetter() {
        var action = new SelfSetterAction();
        bindOn(action, "self.self");
        assertEquals("existing", action.stored);

        bindWithoutAnnotationsOn(action, "self.self");
        assertEquals("value", action.stored);
    }

    public void testGetterReturningItsOwnerDoesNotReachANarrowerPublicField() {
        var action = new SelfFieldAction();
        bindOn(action, "self.self");
        assertEquals("existing", action.self);

        bindWithoutAnnotationsOn(action, "self.self");
        assertEquals("value", action.self);
    }

    public void testRepeatedPropertyNameDoesNotReachThePublicFieldOfAnotherObject() {
        var peer = new PeerFieldAction();
        var action = new PeerAction(peer);
        stack.push(peer);
        bindOn(action, "nested.peer.nested");
        assertEquals("existing", peer.nested);

        bindWithoutAnnotationsOn(action, "nested.peer.nested");
        assertEquals("value", peer.nested);
    }

    public void testRepeatedPropertyNameBindsThroughTheAnnotatedPublicFieldOfAnotherObject() {
        var peer = new AnnotatedPeerFieldAction();
        stack.push(peer);
        bindOn(new PeerAction(peer), "nested.peer.nested");
        assertEquals("value", peer.nested);
    }

    public void testRepeatedPropertyNameBindsThroughAFinalPublicFieldOfAnotherObject() {
        var action = new FinalFieldAction();
        stack.push(action.nested);
        bindOn(action, "nested.nested.name");
        assertEquals("value", action.nested.nested.name);
    }

    public void testKeyPropertyNameThroughAnUnannotatedGetterDoesNotBind() {
        var action = new KeyedAction();
        bindOn(action, "keyed(1).name");
        assertTrue(action.keyed.isEmpty());

        authorizer.setRequireAnnotations(Boolean.FALSE.toString());
        bind(action, action, "keyed(1).name");
        assertEquals("value", action.keyed.get(0).getName());
    }

    public void testCreatedRootIsNotStoredThroughAnUnannotatedSetterOfAnotherObject() {
        var lower = new LowerAction();
        var upper = new UpperAction();
        stack.push(lower);
        stack.push(upper);

        bind(upper, upper, "nested.name");

        assertNull(upper.nested);
    }

    public void testCreatedRootIsStoredThroughAnAnnotatedSetterOfAnotherObject() {
        var lower = new LowerAction();
        var upper = new AnnotatedUpperAction();
        stack.push(lower);
        stack.push(upper);

        bind(upper, upper, "nested.name");

        assertEquals("value", upper.nested.name);
    }

    public void testCreatedRootIsStoredThroughAnUnannotatedSetterOfTheModel() {
        var action = new LowerModelAction();
        stack.push(action);
        stack.push(action.getModel());

        bind(action.getModel(), action, "nested.name");

        assertEquals("value", action.getModel().nested.name);
        assertNull(action.getNested());
    }

    public void testRepeatedPropertyNameBindsThroughANestedObjectAlsoInTheRoot() {
        var action = new DeepAction();
        stack.push(action.nested);
        stack.push(action);

        bind(action, action, "nested.nested.name");

        assertEquals("value", action.nested.nested.name);
    }

    public void testOgnlValueStackAppliesTheGuard() {
        assertTrue(((MemberAccessValueStack) stack).useParameterMemberGuard(null));
    }

    public void testStackNotOverridingTheGuardMethodReportsItCannotApplyIt() {
        MemberAccessValueStack custom = new MemberAccessValueStack() {
            @Override
            public void useExcludeProperties(Set<Pattern> excludeProperties) {
            }

            @Override
            public void useAcceptProperties(Set<Pattern> acceptedProperties) {
            }
        };
        assertFalse(custom.useParameterMemberGuard(ParameterMemberGuard.PERMIT_ALL));
    }

    private boolean permitsAfterRootGetter(StoringAction action, Method candidate) throws Exception {
        var guard = authorizer.memberGuard("nested.name", action, action, stack.getRoot());
        assertTrue(guard.permits(action, StoringAction.class.getMethod("getNested"), "nested"));
        return guard.permits(action, candidate, "nested");
    }

    private ParametersInterceptor driftedInterceptor(String enforceOnResolvedMember) {
        var interceptor = new ParametersInterceptor();
        container.inject(interceptor);
        interceptor.setRequireAnnotations(Boolean.TRUE.toString());
        var drifted = new DriftedAuthorizer(authorizer);
        interceptor.setParameterAuthorizer(drifted);
        var binding = new StrutsGuardedParameterBinding();
        binding.setParameterAuthorizer(drifted);
        binding.setEnforceOnResolvedMember(enforceOnResolvedMember);
        interceptor.setGuardedParameterBinding(binding);
        return interceptor;
    }

    private static Map<String, Parameter> secretParameter() {
        return new TreeMap<>(HttpParameters.create(Map.of("secret", new String[]{"value"})).build());
    }

    /**
     * Stands for an authorizer whose prediction no longer matches OGNL: it approves the name and leaves the decision
     * to the guard.
     */
    private record DriftedAuthorizer(StrutsParameterAuthorizer delegate) implements ParameterAuthorizer {

        @Override
        public boolean isAuthorized(String parameterName, Object target, Object action) {
            return true;
        }

        @Override
        public ParameterMemberGuard memberGuard(String parameterName, Object target, Object action,
                                                Collection<?> root) {
            return delegate.memberGuard(parameterName, target, action, root);
        }
    }

    public static class Nested {
        private String name;

        public void setName(String name) {
            this.name = name;
        }

        public String getName() {
            return name;
        }
    }

    public static class GuardedAction {
        private String open;
        private String secret;
        private String fluentOpen;
        private String fluentSecret;
        private String overloaded;
        private Nested nested;
        private Nested shallow;
        private Nested unannotated;

        @StrutsParameter
        public String publicOpen;

        public String publicSecret;

        @StrutsParameter
        public String fieldBacked;

        @StrutsParameter
        public void setOpen(String open) {
            this.open = open;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        @StrutsParameter
        public GuardedAction setFluentOpen(String fluentOpen) {
            this.fluentOpen = fluentOpen;
            return this;
        }

        public GuardedAction setFluentSecret(String fluentSecret) {
            this.fluentSecret = fluentSecret;
            return this;
        }

        @StrutsParameter
        public void setOverloaded(String[] overloaded) {
            this.overloaded = overloaded[0];
        }

        public void setOverloaded(String overloaded) {
            this.overloaded = overloaded;
        }

        public void setFieldBacked(String fieldBacked) {
            this.fieldBacked = fieldBacked;
        }

        @StrutsParameter(depth = 1)
        public Nested getNested() {
            return nested;
        }

        public void setNested(Nested nested) {
            this.nested = nested;
        }

        @StrutsParameter
        public Nested getShallow() {
            return shallow;
        }

        public Nested getUnannotated() {
            return unannotated;
        }

        public void setUnannotated(Nested unannotated) {
            this.unannotated = unannotated;
        }
    }

    public static class GuardedModel {
        private String name;

        public void setName(String name) {
            this.name = name;
        }
    }

    public static class GuardedModelAction implements ModelDriven<GuardedModel> {
        private final GuardedModel model = new GuardedModel();
        private String secret;

        @Override
        public GuardedModel getModel() {
            return model;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }
    }

    public static class CountingAction extends ActionSupport {
        private String secret;
        private Nested unannotated;
        private int notifications;
        private String lastNotification;

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public Nested getUnannotated() {
            return unannotated;
        }

        public void setUnannotated(Nested unannotated) {
            this.unannotated = unannotated;
        }

        @Override
        public void addActionMessage(String message) {
            notifications++;
            lastNotification = message;
        }
    }

    public static class StoringAction {
        private Nested nested;

        @StrutsParameter(depth = 1)
        public Nested getNested() {
            return nested;
        }

        public void setNested(Nested nested) {
            this.nested = nested;
        }

        public void setNested(String ignored) {
        }

        public void putNested(Nested nested) {
            this.nested = nested;
        }
    }

    public static class LowerAction {
        private Nested nested;

        @StrutsParameter(depth = 1)
        public Nested getNested() {
            return nested;
        }

        public void setNested(Nested nested) {
            this.nested = nested;
        }
    }

    public static class LowerModelAction extends LowerAction implements ModelDriven<UpperAction> {
        private final UpperAction model = new UpperAction();

        @Override
        public UpperAction getModel() {
            return model;
        }
    }

    public static class UpperAction {
        private Nested nested;

        public void setNested(Nested nested) {
            this.nested = nested;
        }
    }

    public static class AnnotatedUpperAction {
        private Nested nested;

        @StrutsParameter(depth = 1)
        public void setNested(Nested nested) {
            this.nested = nested;
        }
    }

    public static class NestedHolder extends Nested {
        private final Nested nested = new Nested();

        public Nested getNested() {
            return nested;
        }
    }

    public static class DeepAction {
        private final NestedHolder nested = new NestedHolder();

        @StrutsParameter(depth = 2)
        public NestedHolder getNested() {
            return nested;
        }
    }

    public static class ItemsAction {
        private List<Nested> items;

        @StrutsParameter(depth = 2)
        public Collection<Nested> getItems() {
            return items;
        }

        public void setItems(List<Nested> items) {
            this.items = items;
        }
    }

    public abstract static class ItemAction<T> {
        T stored;

        @StrutsParameter(depth = 1)
        public T getItem() {
            return stored;
        }

        public void setItem(T item) {
            this.stored = item;
        }
    }

    public static class NestedItemAction extends ItemAction<Nested> {
        @Override
        public void setItem(Nested item) {
            super.setItem(item);
        }
    }

    public static class FieldStoringAction {
        public Nested item;
        public Nested other = existing();
        public String label = "existing";

        @StrutsParameter(depth = 1)
        public Nested getItem() {
            return item;
        }

        private static Nested existing() {
            var nested = new Nested();
            nested.setName("existing");
            return nested;
        }
    }

    public static class OverridingItemAction extends ItemAction<Nested> {
        @Override
        @StrutsParameter(depth = 1)
        public Nested getItem() {
            return super.getItem();
        }

        @Override
        public void setItem(Nested item) {
            super.setItem(item);
        }
    }

    public static class GetterOnlyAction {
        @StrutsParameter(depth = 1)
        public Nested getNested() {
            return null;
        }
    }

    public record OwnedItem(Object holder) {
        public Object getOwner() {
            return holder;
        }
    }

    public static class CollectionGetterAction {
        private List<Object> items = new ArrayList<>(List.of(new OwnedItem(this)));

        @StrutsParameter(depth = 3)
        public Collection<Object> getItems() {
            return items;
        }

        public void setItems(List<Object> items) {
            this.items = items;
        }
    }

    public static class ListGetterAction {
        private List<Object> items = new ArrayList<>(List.of(new OwnedItem(this)));

        @StrutsParameter(depth = 3)
        public List<Object> getItems() {
            return items;
        }

        public void setItems(List<Object> items) {
            this.items = items;
        }
    }

    public static class ListFieldAction {
        public List<Object> items = new ArrayList<>(List.of(new OwnedItem(this)));

        @StrutsParameter(depth = 3)
        public List<Object> getItems() {
            return items;
        }
    }

    public static class SelfSetterAction {
        private String stored = "existing";

        @StrutsParameter(depth = 1)
        public Object getSelf() {
            return this;
        }

        public void setSelf(String self) {
            this.stored = self;
        }
    }

    public static class SelfFieldAction {
        public String self = "existing";

        @StrutsParameter(depth = 1)
        public Object getSelf() {
            return this;
        }
    }

    public static class PeerFieldAction {
        public String nested = "existing";
    }

    public static class AnnotatedPeerFieldAction {
        @StrutsParameter(depth = 2)
        public String nested = "existing";
    }

    public record PeerHolder(Object other) {
        public Object getPeer() {
            return other;
        }
    }

    public static class PeerAction {
        private final PeerHolder nested;

        PeerAction(Object peer) {
            this.nested = new PeerHolder(peer);
        }

        @StrutsParameter(depth = 2)
        public PeerHolder getNested() {
            return nested;
        }
    }

    public static class FinalFieldHolder {
        public final Nested nested = new Nested();
    }

    public static class FinalFieldAction {
        private final FinalFieldHolder nested = new FinalFieldHolder();

        @StrutsParameter(depth = 2)
        public FinalFieldHolder getNested() {
            return nested;
        }
    }

    public static class Keyed extends Nested {
        private Integer id;

        public Integer getId() {
            return id;
        }

        public void setId(Integer id) {
            this.id = id;
        }
    }

    public static class KeyedAction {
        private List<Keyed> keyed = new ArrayList<>();

        @KeyProperty("id")
        @CreateIfNull
        public List<Keyed> getKeyed() {
            return keyed;
        }

        public void setKeyed(List<Keyed> keyed) {
            this.keyed = keyed;
        }
    }
}
