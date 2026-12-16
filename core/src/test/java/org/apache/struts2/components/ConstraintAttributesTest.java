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
package org.apache.struts2.components;

import org.apache.struts2.action.Action;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.TestConfigurationProvider;
import org.apache.struts2.mock.MockActionProxy;
import org.apache.struts2.views.jsp.AbstractUITagTest;
import org.apache.struts2.views.jsp.ui.FormTag;
import org.apache.struts2.views.jsp.ui.TextFieldTag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConstraintAttributesTest extends AbstractUITagTest {

    private FormTag form;

    private Action actionOverride;

    @Override
    public Action getAction() {
        return actionOverride != null ? actionOverride : new ConstraintAction();
    }

    private String theme = "html5";
    private String fieldName = "username";
    private String actionName = "constraintAction";
    private final Map<String, String> dynamicAttributes = new HashMap<>();
    private String declaredMaxlength;

    public void testNoConstraintsWhenTheConstantIsOff() throws Exception {
        initDispatcherWith("false");

        assertNull(renderFieldAndReturnConstraints(null));
    }

    public void testConstraintsWhenTheConstantIsOn() throws Exception {
        initDispatcherWith("true");

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);
        assertNotNull("expected constraints to be populated", constraints);
        assertEquals("3", constraints.get("minlength"));
    }

    /**
     * Only the html5 theme renders the derived map, so under any other theme the derivation is
     * wasted work per field — validator resolution plus a {@code getMessage()} call each.
     */
    public void testNoConstraintsUnderAThemeThatDoesNotRenderThem() throws Exception {
        initDispatcherWith("true");
        theme = "xhtml";

        assertNull(renderFieldAndReturnConstraints(null));
    }

    /**
     * A custom theme declares {@code parent = html5} in its theme.properties and inherits the
     * templates that render the map, so the gate has to walk the ancestry, not match the name.
     */
    public void testConstraintsUnderAThemeInheritingFromHtml5() throws Exception {
        initDispatcherWith("true");
        theme = "html5child";

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);
        assertNotNull("expected constraints under a child of html5", constraints);
        assertEquals("3", constraints.get("minlength"));
    }

    /**
     * The message key lives in the visited class's own bundle ({@code ConstraintUser.properties}),
     * which is where {@code VisitorFieldValidator} resolves it during validation — through a
     * composite text provider over the visited object and the action. Rendering must use the same.
     */
    public void testVisitorValidatedNestedFieldGetsTheConcreteConstraint() throws Exception {
        initDispatcherWith("true");
        fieldName = "user.name";

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);
        assertNotNull("expected constraints for a visitor-validated field", constraints);
        assertEquals("required", constraints.get("required"));
        assertEquals("Name is required", constraints.get("data-msg-requiredstring"));
        assertFalse(constraints.containsKey("data-msg-field-visitor"));
    }

    /**
     * Validation pushes the visited instance before resolving the message, so {@code ${label}} in a
     * visited message reads the visited bean, not the action. Same at render time when the instance
     * exists.
     */
    public void testVisitorValidatedMessageResolvesExpressionsAgainstTheVisitedInstance() throws Exception {
        initDispatcherWith("true");
        fieldName = "user.email";
        ConstraintUser user = new ConstraintUser();
        user.setLabel("Account");
        ((ConstraintAction) action).setUser(user);

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertNotNull(constraints);
        assertEquals("Account: e-mail is required", constraints.get("data-msg-requiredstring"));
    }

    /**
     * HTML attribute names are ASCII case-insensitive, and the documented rule is that the developer's
     * own value always wins — including one typed as {@code MAXLENGTH}.
     */
    public void testADynamicAttributeSuppressesTheDerivedOneRegardlessOfCase() throws Exception {
        initDispatcherWith("true");
        fieldName = "bio";
        dynamicAttributes.put("MAXLENGTH", "5");

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertTrue("expected the derived maxlength to yield to the developer's MAXLENGTH",
            constraints == null || !constraints.containsKey("maxlength"));
    }

    /**
     * A {@code min} becomes the step base, so on a field with {@code step="7"} it would move the
     * developer's grid and block values the server accepts.
     */
    public void testADeveloperStepSuppressesTheDerivedMinButKeepsTheMax() throws Exception {
        initDispatcherWith("true");
        fieldName = "startDate";
        dynamicAttributes.put("STEP", "7");

        Map<String, String> constraints = renderFieldAndReturnConstraints("date");

        assertFalse(constraints.containsKey("min"));
        assertEquals("2026-12-31", constraints.get("max"));
    }

    /**
     * {@code html5/text.ftl} has already emitted a hardcoded {@code type} by the time the constraint
     * map renders, so a {@code type} from a provider would be a duplicate attribute the browser drops.
     */
    public void testATypeOrADeclaredAttributeFromTheProviderIsDiscardedRegardlessOfCase() throws Exception {
        initDispatcherWith("true");

        declaredMaxlength = "5";
        TextFieldTag field = startField(null);
        ((UIBean) field.getComponent()).setHtmlConstraintProvider((validators, control, derivedFrom, value) ->
            new java.util.LinkedHashMap<>(Map.of("Type", "email", "Maxlength", "9", "required", "required")));
        Map<String, Object> attributes = ((UIBean) field.getComponent()).getAttributes();

        finishField(field);

        @SuppressWarnings("unchecked")
        Map<String, String> constraints = (Map<String, String>) attributes.get("constraints");
        assertNotNull(constraints);
        assertFalse("type must never reach the template, whatever its case", constraints.containsKey("Type"));
        assertFalse("a declared maxlength wins over a provider's Maxlength", constraints.containsKey("Maxlength"));
        assertEquals("required", constraints.get("required"));
    }

    /**
     * Validation chains the providers and the stack through every visited level, so a message key in
     * the intermediate class's bundle, and a {@code ${...}} reading the intermediate object, both
     * resolve for a doubly-nested field.
     */
    public void testDoublyNestedVisitorMessageResolvesThroughTheIntermediateObject() throws Exception {
        initDispatcherWith("true");
        fieldName = "user.address.street";
        ConstraintUser user = new ConstraintUser();
        user.setLabel("Account");
        user.setAddress(new ConstraintAddress());
        ((ConstraintAction) action).setUser(user);

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertNotNull(constraints);
        assertEquals("Account: street is required", constraints.get("data-msg-requiredstring"));
    }

    /**
     * Validation resolves the visited object from the action. At render time an {@code <s:iterator>}
     * or {@code <s:push>} frame above the action may expose the same property, and must not win.
     */
    public void testVisitedObjectIsResolvedFromTheActionNotTheTopOfTheStack() throws Exception {
        initDispatcherWith("true");
        fieldName = "user.email";
        ConstraintUser actionsUser = new ConstraintUser();
        actionsUser.setLabel("Account");
        ((ConstraintAction) action).setUser(actionsUser);
        ConstraintAction shadow = new ConstraintAction();
        ConstraintUser shadowsUser = new ConstraintUser();
        shadowsUser.setLabel("Shadow");
        shadow.setUser(shadowsUser);
        stack.push(shadow);

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertNotNull(constraints);
        assertEquals("Account: e-mail is required", constraints.get("data-msg-requiredstring"));
    }

    /**
     * ModelDrivenInterceptor pushes the model above the action before validation runs, so a property
     * both declare is validated off the model. Rendering must read it off the same instance.
     */
    public void testVisitedObjectIsResolvedFromTheModelWhenTheModelDrivenInterceptorIsConfigured() throws Exception {
        actionOverride = new ModelDrivenConstraintAction();
        actionName = "modelDrivenConstraintAction";
        initDispatcherWith("true");
        fieldName = "user.email";
        ConstraintAction model = userLabelled("Action", "Model");
        ((ModelDrivenConstraintAction) action).setModel(model);
        stack.push(model);

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertNotNull(constraints);
        assertEquals("Model: e-mail is required", constraints.get("data-msg-requiredstring"));
    }

    /**
     * modelDriven is in the default stack, so the interceptor being configured says nothing about
     * whether it pushed: for an action that is not ModelDriven the frame above it is a page frame.
     */
    public void testAPageFrameAboveANonModelDrivenActionIsIgnoredEvenWithTheInterceptorConfigured() throws Exception {
        actionName = "modelDrivenConstraintAction";
        initDispatcherWith("true");
        fieldName = "user.email";
        stack.push(userLabelled("Action", "Shadow"));

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertNotNull(constraints);
        assertEquals("Action: e-mail is required", constraints.get("data-msg-requiredstring"));
    }

    /**
     * The interceptor pushes nothing for a null model, so the frame above the action is a page frame.
     */
    public void testAPageFrameAboveAModelDrivenActionWithANullModelIsIgnored() throws Exception {
        actionOverride = new ModelDrivenConstraintAction();
        actionName = "modelDrivenConstraintAction";
        initDispatcherWith("true");
        fieldName = "user.email";
        stack.push(userLabelled("Action", "Shadow"));

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertNotNull(constraints);
        assertEquals("Action: e-mail is required", constraints.get("data-msg-requiredstring"));
    }

    /**
     * Without the interceptor configured, whatever sits above the action at render time is a page
     * frame, not the model validation saw — so it must not win.
     */
    public void testAnObjectAboveTheActionIsIgnoredWithoutTheModelDrivenInterceptor() throws Exception {
        actionOverride = new ModelDrivenConstraintAction();
        initDispatcherWith("true");
        fieldName = "user.email";
        ConstraintAction model = userLabelled("Action", "Model");
        ((ModelDrivenConstraintAction) action).setModel(model);
        stack.push(model);

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertNotNull(constraints);
        assertEquals("Action: e-mail is required", constraints.get("data-msg-requiredstring"));
    }

    /**
     * The interceptor pushes the model it saw; a model that only came into existence later was never
     * pushed, so the frame above the action is still a page frame.
     */
    public void testAModelCreatedAfterTheInterceptorRanIsNotMistakenForAPushedOne() throws Exception {
        actionOverride = new ModelDrivenConstraintAction();
        actionName = "modelDrivenConstraintAction";
        initDispatcherWith("true");
        fieldName = "user.email";
        ConstraintAction shadow = userLabelled("Action", "Shadow");
        ((ModelDrivenConstraintAction) action).setModel(new ConstraintAction());
        stack.push(shadow);

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertNotNull(constraints);
        assertEquals("Action: e-mail is required", constraints.get("data-msg-requiredstring"));
    }

    /**
     * Validation builds the visited provider from the instance's runtime class, so a subclass's own
     * bundle wins over the declared type's.
     */
    public void testVisitedProviderUsesTheRuntimeClassOfTheVisitedInstance() throws Exception {
        initDispatcherWith("true");
        fieldName = "user.email";
        ConstraintUser admin = new AdminConstraintUser();
        admin.setLabel("Root");
        ((ConstraintAction) action).setUser(admin);

        Map<String, String> constraints = renderFieldAndReturnConstraints(null);

        assertNotNull(constraints);
        assertEquals("Admin Root: e-mail is required", constraints.get("data-msg-requiredstring"));
    }

    /** Sets the action's user label and returns another action whose user carries the other label. */
    private ConstraintAction userLabelled(String actionsLabel, String othersLabel) {
        ConstraintUser actionsUser = new ConstraintUser();
        actionsUser.setLabel(actionsLabel);
        ((ConstraintAction) action).setUser(actionsUser);
        ConstraintAction other = new ConstraintAction();
        ConstraintUser othersUser = new ConstraintUser();
        othersUser.setLabel(othersLabel);
        other.setUser(othersUser);
        return other;
    }

    /**
     * With {@code user} set but {@code user.address} still null there is no Address to validate
     * against; the provider gets the action, as for any field whose visited object does not exist,
     * rather than the User one level up — and {@code ${...}} agrees with that, so the User's label
     * does not leak into an Address message.
     */
    public void testAPartialVisitedChainHandsTheProviderTheAction() throws Exception {
        initDispatcherWith("true");
        fieldName = "user.address.street";
        ConstraintUser user = new ConstraintUser();
        user.setLabel("Account");
        ((ConstraintAction) action).setUser(user);

        TextFieldTag field = startField(null);
        List<Object> captured = new ArrayList<>();
        ((UIBean) field.getComponent()).setHtmlConstraintProvider((validators, control, derivedFrom, value) -> {
            captured.add(derivedFrom);
            captured.add(validators.get(0).getMessage(derivedFrom));
            return Collections.emptyMap();
        });

        finishField(field);

        assertSame(action, captured.get(0));
        assertEquals(": street is required", captured.get(1));
    }

    /**
     * Pins the hook to running after {@code evaluateExtraParams()}. A {@code stringlength} validator on
     * a control the browser treats as numeric must not emit {@code minlength} at all — that attribute
     * is not legal there. This can only resolve correctly if the control type ({@code type="number"},
     * resolved by {@code TextField.evaluateExtraParams()}) is already known when the constraint hook
     * fires. Untyped text fields resolve to {@code TEXT} either way, so
     * {@link #testConstraintsWhenTheConstantIsOn()} alone cannot distinguish a correctly-placed hook
     * from one hoisted up to the {@code tagNames} block.
     */
    public void testConstraintsRespectAnExplicitInputType() throws Exception {
        initDispatcherWith("true");

        Map<String, String> constraints = renderFieldAndReturnConstraints("number");

        assertTrue("expected minlength to be suppressed for a numeric control",
            constraints == null || !constraints.containsKey("minlength"));
    }

    /**
     * The action handed to the provider must be the one server-side validation ran against —
     * {@code ValidationInterceptor} validates {@code invocation.getAction()} — because
     * {@code ValidatorSupport.getMessage} builds its {@code DelegatingValidatorContext} from that
     * object, and the context decides which resource bundle a {@code data-msg-*} key resolves in.
     * The top of the value stack is not that action whenever something has been pushed over it:
     * {@code ModelDrivenInterceptor} pushes the model, an {@code <s:iterator>} around the field
     * pushes the current element. The marker pushed here stands in for both.
     */
    public void testActionComesFromTheInvocationNotTheTopOfTheStack() throws Exception {
        initDispatcherWith("true");

        TextFieldTag field = startField(null);
        List<Object> captured = new ArrayList<>();
        // not named `action`: that would shadow the inherited field this test asserts against
        ((UIBean) field.getComponent()).setHtmlConstraintProvider((validators, control, derivedFrom, value) -> {
            captured.add(derivedFrom);
            return Collections.emptyMap();
        });
        Object pushedOverTheAction = new Object();
        stack.push(pushedOverTheAction);

        finishField(field);

        assertEquals("expected the provider to be consulted once", 1, captured.size());
        assertNotSame("messages must not resolve against whatever sits on top of the stack",
            pushedOverTheAction, captured.get(0));
        assertSame(action, captured.get(0));
    }

    /**
     * Derivation runs against the request-scoped value stack — {@code
     * DefaultActionValidatorManager.getValidators} hands each validator {@code
     * ActionContext.getValueStack()} — and {@code ValidatorSupport.getMessage} pushes the action and
     * the validator onto it with the matching pops outside any {@code finally}. A message that fails
     * to resolve therefore leaves frames behind, and since the failure is deliberately swallowed,
     * every tag rendered afterwards would silently resolve its OGNL against the wrong root. The
     * provider below stands in for that, failing the same way at the same point.
     */
    public void testTheValueStackIsRestoredWhenDerivationFails() throws Exception {
        initDispatcherWith("true");

        TextFieldTag field = startField(null);
        ((UIBean) field.getComponent()).setHtmlConstraintProvider((validators, control, derivedFrom, value) -> {
            stack.push(new Object());
            throw new IllegalStateException("message resolution failed midway");
        });
        int depthBeforeRendering = stack.getRoot().size();

        finishField(field);

        assertEquals("a swallowed failure must not leave the stack dirty for later tags",
            depthBeforeRendering, stack.getRoot().size());
    }

    public void testTheProviderReceivesTheDeclaredTypeOfTheBoundProperty() throws Exception {
        initDispatcherWith("true");
        fieldName = "birthday";

        assertEquals(java.util.Date.class, propertyTypeHandedToTheProvider());
    }

    /**
     * Parameter binding creates the missing {@code user} and {@code address}, so their being null at
     * render time must not hide the type of the property the field ends up in.
     */
    public void testANestedPropertyTypeIsResolvedThroughNullIntermediateObjects() throws Exception {
        initDispatcherWith("true");
        fieldName = "user.address.street";

        assertEquals(String.class, propertyTypeHandedToTheProvider());
    }

    public void testThePropertyTypeIsReadFromTheModelWhenTheModelDrivenInterceptorPushedIt() throws Exception {
        actionOverride = new TemporalModelDrivenAction();
        actionName = "modelDrivenConstraintAction";
        initDispatcherWith("true");
        fieldName = "startDate";
        stack.push(((TemporalModelDrivenAction) action).getModel());

        assertEquals(java.time.LocalDate.class, propertyTypeHandedToTheProvider());
    }

    public void testThePropertyTypeIsReadFromTheSubmissionActionWhenAnotherActionRendersTheForm() throws Exception {
        actionOverride = new RenderingAction();
        initDispatcherWith("true");
        fieldName = "birthday";

        assertEquals(java.util.Date.class, propertyTypeHandedToTheProvider());
    }

    public void testAModelDrivenSubmissionActionRenderedByAnotherActionHandsTheProviderNoType() throws Exception {
        actionName = "modelDrivenConstraintAction";
        initDispatcherWith("true");
        fieldName = "birthday";

        assertNull(propertyTypeHandedToTheProvider());
    }

    public void testAnIndexedFieldHandsTheProviderNoType() throws Exception {
        initDispatcherWith("true");
        fieldName = "user.address[0].street";

        assertNull(propertyTypeHandedToTheProvider());
    }

    public void testAnUnknownFieldHandsTheProviderNoType() throws Exception {
        initDispatcherWith("true");
        fieldName = "user.nothing";

        assertNull(propertyTypeHandedToTheProvider());
    }

    public void testExpressionReadsButDoesNotChangeDerivedConstraints() throws Exception {
        initDispatcherWith("true");
        TextFieldTag field = startField(null);
        UIBean component = (UIBean) field.getComponent();
        finishField(field);
        stack.push(component);

        assertEquals("3", stack.findValue("attributes.constraints['minlength']"));

        stack.setValue("attributes.constraints['minlength']", "99");

        assertEquals("3", ((Map<?, ?>) component.getAttributes().get("constraints")).get("minlength"));
    }

    private Class<?> propertyTypeHandedToTheProvider() throws Exception {
        List<Class<?>> received = new ArrayList<>();
        TextFieldTag field = startField(null);
        ((UIBean) field.getComponent()).setHtmlConstraintProvider(new HtmlConstraintProvider() {
            @Override
            public Map<String, String> constraintsFor(List<org.apache.struts2.validator.Validator> validators,
                                                      HtmlControlType control, Object action, Object value) {
                throw new AssertionError("the framework must call the overload carrying the property type");
            }

            @Override
            public Map<String, String> constraintsFor(List<org.apache.struts2.validator.Validator> validators,
                                                      HtmlControlType control, Object action, Object value,
                                                      Class<?> propertyType) {
                received.add(propertyType);
                return Collections.emptyMap();
            }
        });

        finishField(field);

        assertEquals("the provider must be called exactly once", 1, received.size());
        return received.get(0);
    }

    public static class TemporalModelDrivenAction extends ModelDrivenConstraintAction {

        private final TemporalModel model = new TemporalModel();

        @Override
        public ConstraintAction getModel() {
            return model;
        }
    }

    public static class RenderingAction extends org.apache.struts2.ActionSupport {

        private String birthday;

        public String getBirthday() {
            return birthday;
        }

        public void setBirthday(String birthday) {
            this.birthday = birthday;
        }
    }

    public static class TemporalModel extends ConstraintAction {

        private java.time.LocalDate startDate;

        public java.time.LocalDate getStartDate() {
            return startDate;
        }

        public void setStartDate(java.time.LocalDate startDate) {
            this.startDate = startDate;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> renderFieldAndReturnConstraints(String type) throws Exception {
        TextFieldTag field = startField(type);

        Map<String, Object> attributes =
            ((UIBean) field.getComponent()).getAttributes();

        finishField(field);

        return (Map<String, String>) attributes.get("constraints");
    }

    private TextFieldTag startField(String type) throws Exception {
        form = new FormTag();
        form.setPageContext(pageContext);
        form.setAction(actionName);
        form.setNamespace("");
        form.setTheme(theme);
        form.doStartTag();

        TextFieldTag field = new TextFieldTag();
        field.setPageContext(pageContext);
        field.setName(fieldName);
        if (type != null) {
            field.setType(type);
        }
        if (declaredMaxlength != null) {
            field.setMaxlength(declaredMaxlength);
        }
        for (Map.Entry<String, String> dynamic : dynamicAttributes.entrySet()) {
            field.setDynamicAttribute(null, dynamic.getKey(), dynamic.getValue());
        }
        field.doStartTag();
        return field;
    }

    private void finishField(TextFieldTag field) throws Exception {
        field.doEndTag();
        form.doEndTag();
    }

    private void initDispatcherWith(String constraintsEnabled) {
        initDispatcher(new HashMap<String, String>() {{
            put("configProviders", TestConfigurationProvider.class.getName());
            put(StrutsConstants.STRUTS_UI_HTML5_CONSTRAINTS, constraintsEnabled);
        }});
        createMocks();
        // createMocks() never sets a config on the MockActionProxy it builds; without one,
        // AnnotationActionValidatorManager.buildValidatorKey NPEs dereferencing proxy.getConfig().
        ((MockActionProxy) actionProxy).setConfig(
            configuration.getRuntimeConfiguration().getActionConfig("", actionName));
    }
}
