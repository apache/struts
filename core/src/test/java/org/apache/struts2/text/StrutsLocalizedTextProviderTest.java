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
package org.apache.struts2.text;

import com.mockobjects.dynamic.Mock;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.SimpleAction;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.action.Action;
import org.apache.struts2.config.StrutsXmlConfigurationProvider;
import org.apache.struts2.config.providers.XmlConfigurationProvider;
import org.apache.struts2.interceptor.parameter.StrutsParameter;
import org.apache.struts2.test.ModelDrivenAction2;
import org.apache.struts2.test.TestBean2;
import org.apache.struts2.text.template.StrutsMessageTemplateParserFactory;
import org.apache.struts2.text.template.StrutsMessageTemplateRenderer;
import org.apache.struts2.util.Bar;
import org.apache.struts2.util.ValueStack;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.DateFormat;
import java.text.MessageFormat;
import java.text.ParseException;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class StrutsLocalizedTextProviderTest extends XWorkTestCase {

    private LocalizedTextProvider localizedTextProvider;

    public void testNpeWhenClassIsPrimitive() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new MyObject());
        String result = localizedTextProvider.findText(MyObject.class, "someObj.someI18nKey", Locale.ENGLISH, "default message", null, stack);
        System.out.println(result);
    }

    public static class MyObject extends ActionSupport {
        public boolean getSomeObj() {
            return true;
        }
    }

    public void testActionGetTextWithNullObject() {
        MyAction action = new MyAction();
        container.inject(action);

        Mock mockActionInvocation = new Mock(ActionInvocation.class);
        mockActionInvocation.expectAndReturn("getAction", action);
        ActionContext.getContext()
                .withActionInvocation((ActionInvocation) mockActionInvocation.proxy())
                .getValueStack().push(action);

        String message = action.getText("barObj.title");
        assertEquals("Title:", message);
    }


    public static class MyAction extends ActionSupport {
        private Bar testBean2;

        @StrutsParameter(depth = 1)
        public Bar getBarObj() {
            return testBean2;
        }

        public void setBarObj(Bar testBean2) {
            this.testBean2 = testBean2;
        }
    }

    public void testActionGetText() {
        ModelDrivenAction2 action = new ModelDrivenAction2();
        container.inject(action);

        TestBean2 bean = action.getModel();
        Bar bar = new Bar();
        bean.setBarObj(bar);

        Mock mockActionInvocation = new Mock(ActionInvocation.class);
        mockActionInvocation.expectAndReturn("getAction", action);
        ActionContext.getContext().withActionInvocation((ActionInvocation) mockActionInvocation.proxy());
        ActionContext.getContext().getValueStack().push(action);
        ActionContext.getContext().getValueStack().push(action.getModel());

        String message = action.getText("barObj.title");
        assertEquals("Title:", message);
    }

    public void testNullKeys() {
        localizedTextProvider.findText(this.getClass(), null, Locale.getDefault());
    }

    public void testActionGetTextXXX() {
        localizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/FindMe");

        SimpleAction action = new SimpleAction();
        container.inject(action);

        Mock mockActionInvocation = new Mock(ActionInvocation.class);
        mockActionInvocation.expectAndReturn("getAction", action);
        ActionContext.getContext()
                .withActionInvocation((ActionInvocation) mockActionInvocation.proxy())
                .getValueStack().push(action);

        String message = action.getText("bean.name");
        String foundBean2 = action.getText("bean2.name");

        assertEquals("Okay! You found Me!", foundBean2);
        assertEquals("Haha you cant FindMe!", message);
    }

    public void testAddDefaultResourceBundle() {
        String text = localizedTextProvider.findDefaultText("foo.range", Locale.getDefault());
        assertNull("Found message when it should not be available.", text);

        localizedTextProvider.addDefaultResourceBundle("org/apache/struts2/SimpleAction");

        String message = localizedTextProvider.findDefaultText("foo.range", Locale.US);
        assertEquals("Foo Range Message", message);
    }

    public void testAddDefaultResourceBundle2() throws Exception {
        localizedTextProvider.addDefaultResourceBundle("org/apache/struts2/SimpleAction");

        ActionProxy proxy = actionProxyFactory.createActionProxy("/", "packagelessAction", null, new HashMap<>(), false, true);
        proxy.execute();
    }

    public void testDefaultMessage() {
        String message = localizedTextProvider.findDefaultText("xwork.error.action.execution", Locale.getDefault());
        assertEquals("Error during Action invocation", message);
    }

    public void testDefaultMessageOverride() {
        String message = localizedTextProvider.findDefaultText("xwork.error.action.execution", Locale.getDefault());
        assertEquals("Error during Action invocation", message);

        localizedTextProvider.addDefaultResourceBundle("org/apache/struts2/test");

        message = localizedTextProvider.findDefaultText("xwork.error.action.execution", Locale.getDefault());
        assertEquals("Testing resource bundle override", message);
    }

    public void testFindTextInChildProperty() {
        ModelDriven<?> action = new ModelDrivenAction2();
        TestBean2 bean = (TestBean2) action.getModel();
        Bar bar = new Bar();
        bean.setBarObj(bar);

        Mock mockActionInvocation = new Mock(ActionInvocation.class);
        mockActionInvocation.expectAndReturn("hashCode", 0);
        mockActionInvocation.expectAndReturn("getAction", action);
        ActionContext.getContext().withActionInvocation((ActionInvocation) mockActionInvocation.proxy());
        ActionContext.getContext().getValueStack().push(action);
        ActionContext.getContext().getValueStack().push(action.getModel());

        String message = localizedTextProvider.findText(ModelDrivenAction2.class, "invalid.fieldvalue.barObj.title", Locale.getDefault());
        assertEquals("Title is invalid!", message);
    }

    public void testFindTextReadsChildPropertyNamedByKey() {
        ValueStack stack = stackWithModelDrivenAction();

        String message = localizedTextProvider.findText(ModelDrivenAction2.class, "invalid.fieldvalue.barObj.title", Locale.getDefault(), "Default", null, stack);

        assertEquals("Title is invalid!", message);
        verify(stack).findValue("barObj");
    }

    public void testFindTextDoesNotReadKeySegmentThatIsNotAProperty() {
        ValueStack stack = stackWithModelDrivenAction();

        String message = localizedTextProvider.findText(ModelDrivenAction2.class, "missing.title", Locale.getDefault(), "Default", null, stack);

        assertEquals("Default", message);
        verify(stack, never()).findValue("missing");
    }

    public void testFindTextDoesNotReadNestedKeySegmentThatIsNotAProperty() {
        ValueStack stack = stackWithModelDrivenAction();

        String message = localizedTextProvider.findText(ModelDrivenAction2.class, "barObj.missing.title", Locale.getDefault(), "Default", null, stack);

        assertEquals("Default", message);
        verify(stack).findValue("barObj");
        verify(stack, never()).findValue("missing");
    }

    public void testFindTextDoesNotReadFieldValueKeySegmentThatIsNotAProperty() {
        ValueStack stack = stackWithModelDrivenAction();

        String message = localizedTextProvider.findText(ModelDrivenAction2.class, "invalid.fieldvalue.missing.title", Locale.getDefault(), "Default", null, stack);

        assertEquals("Default", message);
        verify(stack, never()).findValue("missing");
    }

    public void testFindTextDoesNotReadNestedFieldValueKeySegmentThatIsNotAProperty() {
        ValueStack stack = stackWithModelDrivenAction();

        String message = localizedTextProvider.findText(ModelDrivenAction2.class, "invalid.fieldvalue.barObj.missing.title", Locale.getDefault(), "Default", null, stack);

        assertEquals("Default", message);
        verify(stack).findValue("barObj");
        verify(stack, never()).findValue("missing");
    }

    private ValueStack stackWithModelDrivenAction() {
        ModelDrivenAction2 action = new ModelDrivenAction2();
        action.getModel().setBarObj(new Bar());

        ActionInvocation invocation = mock(ActionInvocation.class);
        when(invocation.getAction()).thenReturn(action);

        ValueStack stack = spy(ActionContext.getContext().getValueStack());
        ActionContext.getContext().withActionInvocation(invocation).withValueStack(stack);
        stack.push(action);
        stack.push(action.getModel());
        return stack;
    }

    public void testFindTextInInterface() {
        Action action = new ModelDrivenAction2();
        Mock mockActionInvocation = new Mock(ActionInvocation.class);
        mockActionInvocation.expectAndReturn("getAction", action);
        ActionContext.getContext().withActionInvocation((ActionInvocation) mockActionInvocation.proxy());

        String message = localizedTextProvider.findText(ModelDrivenAction2.class, "test.foo", Locale.getDefault());
        assertEquals("Foo!", message);
    }

    public void testFindTextInPackage() {
        ModelDriven<?> action = new ModelDrivenAction2();

        Mock mockActionInvocation = new Mock(ActionInvocation.class);
        mockActionInvocation.expectAndReturn("getAction", action);
        ActionContext.getContext().withActionInvocation((ActionInvocation) mockActionInvocation.proxy());

        String message = localizedTextProvider.findText(ModelDrivenAction2.class, "package.properties", Locale.getDefault());
        assertEquals("It works!", message);
    }

    public void testParameterizedDefaultMessage() {
        String message = localizedTextProvider.findDefaultText("xwork.exception.missing-action", Locale.getDefault(), new String[]{"AddUser"});
        assertEquals("There is no Action mapped for action name AddUser.", message);
    }

    public void testParameterizedDefaultMessageWithPackage() {
        String message = localizedTextProvider.findDefaultText("xwork.exception.missing-package-action", Locale.getDefault(), new String[]{"blah", "AddUser"});
        assertEquals("There is no Action mapped for namespace blah and action name AddUser.", message);
    }

    public void testLocalizedDateFormatIsUsed() throws ParseException {
        localizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/LocalizedTextUtilTest");
        Date date = DateFormat.getDateInstance(DateFormat.SHORT, Locale.US).parse("01/01/2015");
        Object[] params = new Object[]{date};
        String usDate = localizedTextProvider.findDefaultText("test.format.date", Locale.US, params);
        String germanDate = localizedTextProvider.findDefaultText("test.format.date", Locale.GERMANY, params);
        assertEquals(usDate, "1/1/15");
        assertEquals(germanDate, "01.01.15");
    }

    public void testXW377() {
        localizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/LocalizedTextUtilTest");

        String text = localizedTextProvider.findText(Bar.class, "xw377", ActionContext.getContext().getLocale(), "xw377", null, ActionContext.getContext().getValueStack());
        assertEquals("xw377", text); // should not log

        String text2 = localizedTextProvider.findText(StrutsLocalizedTextProviderTest.class, "notinbundle", ActionContext.getContext().getLocale(), "hello", null, ActionContext.getContext().getValueStack());
        assertEquals("hello", text2); // should log WARN

        String text3 = localizedTextProvider.findText(StrutsLocalizedTextProviderTest.class, "notinbundle.key", ActionContext.getContext().getLocale(), "notinbundle.key", null, ActionContext.getContext().getValueStack());
        assertEquals("notinbundle.key", text3); // should log WARN

        String text4 = localizedTextProvider.findText(StrutsLocalizedTextProviderTest.class, "xw377", ActionContext.getContext().getLocale(), "hello", null, ActionContext.getContext().getValueStack());
        assertEquals("xw377", text4); // should not log

        String text5 = localizedTextProvider.findText(StrutsLocalizedTextProviderTest.class, "username", ActionContext.getContext().getLocale(), null, null, ActionContext.getContext().getValueStack());
        assertEquals("Santa", text5); // should not log
    }

    public void testXW404() {
        // This tests will try to load bundles from the 3 locales but we only have files for France and Germany.
        // Before this fix loading the bundle for Germany failed since Italy have previously failed and thus the misses cache
        // contained a false entry

        ResourceBundle rbFrance = localizedTextProvider.findResourceBundle("org/apache/struts2/util/XW404", Locale.FRANCE);
        ResourceBundle rbItaly = localizedTextProvider.findResourceBundle("org/apache/struts2/util/XW404", Locale.ITALY);
        ResourceBundle rbGermany = localizedTextProvider.findResourceBundle("org/apache/struts2/util/XW404", Locale.GERMANY);

        assertNotNull(rbFrance);
        assertEquals("Bonjour", rbFrance.getString("hello"));

        assertNull(rbItaly);

        assertNotNull(rbGermany);
        assertEquals("Hallo", rbGermany.getString("hello"));
    }

    /**
     * Unit test to confirm expected behaviour of "clearing methods" provided to
     * StrutsLocalizedTextProvider (from AbstractLocalizedTextProvider).
     *
     * @since 6.0.0
     */
    public void testLocalizedTextProviderClearingMethods() {
        TestStrutsLocalizedTextProvider testStrutsLocalizedTextProvider = new TestStrutsLocalizedTextProvider();
        assertEquals("testStrutsLocalizedTextProvider starting default bundle map size not 0 before any retrievals ?",
                0, testStrutsLocalizedTextProvider.currentBundlesMapSize());

        // Access the two default bundles to populate their cache entries and test bundle map size.
        ResourceBundle tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                TestStrutsLocalizedTextProvider.XWORK_MESSAGES_BUNDLE, Locale.ENGLISH);
        assertNotNull("XWORK_MESSAGES_BUNDLE retrieval null ?", tempBundle);
        tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                TestStrutsLocalizedTextProvider.STRUTS_MESSAGES_BUNDLE, Locale.ENGLISH);
        assertNotNull("STRUTS_MESSAGES_BUNDLE retrieval null ?", tempBundle);
        assertEquals("testStrutsLocalizedTextProvider bundle map size not 2 after retrievals ?",
                2, testStrutsLocalizedTextProvider.currentBundlesMapSize());

        // Add and then access four test bundles to populate their cache entries and test bundle map size.
        testStrutsLocalizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/LocalizedTextUtilTest");
        testStrutsLocalizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/FindMe");
        testStrutsLocalizedTextProvider.addDefaultResourceBundle("org/apache/struts2/SimpleAction");
        testStrutsLocalizedTextProvider.addDefaultResourceBundle("org/apache/struts2/test");
        tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                "org/apache/struts2/util/LocalizedTextUtilTest", Locale.ENGLISH);
        assertNotNull("org/apache/struts2/util/LocalizedTextUtilTest retrieval null ?", tempBundle);
        tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                "org/apache/struts2/util/FindMe", Locale.ENGLISH);
        assertNotNull("org/apache/struts2/util/FindMe retrieval null ?", tempBundle);
        tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                "org/apache/struts2/SimpleAction", Locale.ENGLISH);
        assertNotNull("org/apache/struts2/SimpleAction retrieval null ?", tempBundle);
        tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                "org/apache/struts2/test", Locale.ENGLISH);
        assertNotNull("org/apache/struts2/test retrieval null ?", tempBundle);
        assertEquals("testStrutsLocalizedTextProvider bundle map size not 6 after retrievals ?",
                6, testStrutsLocalizedTextProvider.currentBundlesMapSize());

        // Expect the call to function with bundle name + locale.  Remove all four of the non-default
        //   bundles and confirm the bundle map size changes.
        testStrutsLocalizedTextProvider.callClearBundleWithLocale("org/apache/struts2/test", Locale.ENGLISH);
        assertEquals("testStrutsLocalizedTextProvider bundle map size not 5 after locale clear call ?",
                5, testStrutsLocalizedTextProvider.currentBundlesMapSize());
        testStrutsLocalizedTextProvider.callClearBundleWithLocale("org/apache/struts2/SimpleAction", Locale.ENGLISH);
        assertEquals("testStrutsLocalizedTextProvider bundle map size not 4 after locale clear call ?",
                4, testStrutsLocalizedTextProvider.currentBundlesMapSize());
        testStrutsLocalizedTextProvider.callClearBundleWithLocale("org/apache/struts2/util/FindMe", Locale.ENGLISH);
        assertEquals("testStrutsLocalizedTextProvider bundle map size not 3 after locale clear call ?",
                3, testStrutsLocalizedTextProvider.currentBundlesMapSize());
        testStrutsLocalizedTextProvider.callClearBundleWithLocale("org/apache/struts2/util/LocalizedTextUtilTest", Locale.ENGLISH);
        assertEquals("testStrutsLocalizedTextProvider bundle map size not 2 after locale clear call ?",
                2, testStrutsLocalizedTextProvider.currentBundlesMapSize());

        // Confirm the missing bundles cache clearing method does not produce any Exceptions or failures.
        testStrutsLocalizedTextProvider.callClearMissingBundlesCache();
    }

    /**
     * Unit test to confirm the basic behaviour of bundle reload methods provided to
     * StrutsLocalizedTextProvider (from AbstractLocalizedTextProvider).
     *
     * @since 6.0.0
     */
    public void testLocalizedTextProviderReloadMethods() {
        TestStrutsLocalizedTextProvider testStrutsLocalizedTextProvider = new TestStrutsLocalizedTextProvider();
        assertEquals("testStrutsLocalizedTextProvider starting default bundle map size not 0 before any retrievals ?",
                0, testStrutsLocalizedTextProvider.currentBundlesMapSize());

        // Access the two default bundles to populate their cache entries and test bundle map size.
        ResourceBundle tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                TestStrutsLocalizedTextProvider.XWORK_MESSAGES_BUNDLE, Locale.ENGLISH);
        assertNotNull("XWORK_MESSAGES_BUNDLE retrieval null ?", tempBundle);
        tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                TestStrutsLocalizedTextProvider.STRUTS_MESSAGES_BUNDLE, Locale.ENGLISH);
        assertNotNull("STRUTS_MESSAGES_BUNDLE retrieval null ?", tempBundle);
        assertEquals("testStrutsLocalizedTextProvider bundle map size not 2 after retrievals ?",
                2, testStrutsLocalizedTextProvider.currentBundlesMapSize());

        // Force a bundle reload call for code coverage and to confirm it causes the bundle map to be emptied.
        assertNotNull("ActionContext is somehow null ?", ActionContext.getContext());
        boolean bundlesReloadedBeforeCall = testStrutsLocalizedTextProvider.getBundlesReloadedIndicatorValue();
        assertFalse("Bundles reload value true before forced reload ?", bundlesReloadedBeforeCall);
        testStrutsLocalizedTextProvider.callReloadBundlesForceReload();
        boolean bundlesReloadedAfterCall = testStrutsLocalizedTextProvider.getBundlesReloadedIndicatorValue();
        assertTrue("Bundles reload value false after forced reload ?", bundlesReloadedAfterCall);
        assertEquals("testStrutsLocalizedTextProvider bundle map size not 0 after reload (which should clear it) ?",
                0, testStrutsLocalizedTextProvider.currentBundlesMapSize());

        // Access the two default bundles again (after reload) to populate their cache entries and test bundle map size.
        tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                TestStrutsLocalizedTextProvider.XWORK_MESSAGES_BUNDLE, Locale.ENGLISH);
        assertNotNull("XWORK_MESSAGES_BUNDLE retrieval null ?", tempBundle);
        tempBundle = testStrutsLocalizedTextProvider.findResourceBundle(
                TestStrutsLocalizedTextProvider.STRUTS_MESSAGES_BUNDLE, Locale.ENGLISH);
        assertNotNull("STRUTS_MESSAGES_BUNDLE retrieval null ?", tempBundle);
        assertEquals("testStrutsLocalizedTextProvider bundle map size not 2 after retrievals ?",
                2, testStrutsLocalizedTextProvider.currentBundlesMapSize());
    }

    /**
     * Test the {@link StrutsLocalizedTextProvider#searchDefaultBundlesFirst} flag behaviour for basic correctness.
     */
    public void testSetSearchDefaultBundlesFirst() {
        TestStrutsLocalizedTextProvider testStrutsLocalizedTextProvider = new TestStrutsLocalizedTextProvider();
        assertFalse("Default setSearchDefaultBundlesFirst state is not false ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
        testStrutsLocalizedTextProvider.setSearchDefaultBundlesFirst(Boolean.TRUE.toString());
        assertTrue("The setSearchDefaultBundlesFirst state is not true after explicit set ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
        testStrutsLocalizedTextProvider.setSearchDefaultBundlesFirst(Boolean.FALSE.toString());
        assertFalse("The setSearchDefaultBundlesFirst state is not false after explicit set ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
        testStrutsLocalizedTextProvider.setSearchDefaultBundlesFirst("invalidstring");
        assertFalse("The setSearchDefaultBundlesFirst state is not false after set with invalid value ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
    }

    /**
     * Test the {@link StrutsLocalizedTextProvider#getDefaultMessageWithAlternateKey(java.lang.String, java.lang.String, java.util.Locale, org.apache.struts2.util.ValueStack, java.lang.Object[], java.lang.String)}
     * method for basic correctness.
     */
    public void testGetDefaultMessageWithAlternateKey() {
        final String DEFAULT_MESSAGE = "This is the default message.";
        final String DEFAULT_MESSAGE_WITH_PARAMS = DEFAULT_MESSAGE + "  We provide a couple of parameter placeholders: -{0}- and -{1}- for fun.";
        final String param1 = "param1_String";
        final String param2 = "param2_String";
        final String[] paramArray = {param1, param2};
        TestStrutsLocalizedTextProvider testStrutsLocalizedTextProvider = new TestStrutsLocalizedTextProvider();

        // Load some specific default bundles already provided and used by other tests within this module.
        testStrutsLocalizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/LocalizedTextUtilTest");
        testStrutsLocalizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/Bar");
        testStrutsLocalizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/FindMe");

        // Perform some standard checks on message retrieval using null or nonexistent keys and various default message combinations.
        ValueStack valueStack = ActionContext.getContext().getValueStack();
        AbstractLocalizedTextProvider.GetDefaultMessageReturnArg getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey(null, null, Locale.ENGLISH, valueStack, null, null);
        assertNull("GetDefaultMessageReturnArg result not null with null keys and null default message ?", getDefaultMessageReturnArg);
        getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey("key_does_not_exist", "alternateKey_does_not_exist", Locale.ENGLISH, valueStack, null, null);
        assertNull("GetDefaultMessageReturnArg result not null with nonexistent keys and null default message ?", getDefaultMessageReturnArg);
        getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey("key_does_not_exist", "alternateKey_does_not_exist", Locale.ENGLISH, valueStack, null, DEFAULT_MESSAGE);
        assertNotNull("GetDefaultMessageReturnArg result is null with nonexistent keys and non-null default message ?", getDefaultMessageReturnArg);
        assertFalse("GetDefaultMessageReturnArg result with nonexistent keys indicates message found in bundle ?", getDefaultMessageReturnArg.foundInBundle);
        assertEquals("GetDefaultMessageReturnArg result with nonexistent keys indicates message found in bundle ?", DEFAULT_MESSAGE, getDefaultMessageReturnArg.message);
        getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey("key_does_not_exist", "alternateKey_does_not_exist", Locale.ENGLISH, valueStack, paramArray, DEFAULT_MESSAGE_WITH_PARAMS);
        assertNotNull("GetDefaultMessageReturnArg result is null with nonexistent keys and non-null default message ?", getDefaultMessageReturnArg);
        assertFalse("GetDefaultMessageReturnArg result with nonexistent keys indicates message found in bundle ?", getDefaultMessageReturnArg.foundInBundle);
        assertNotNull("GetDefaultMessageReturnArg result message is null ?", getDefaultMessageReturnArg.message);
        assertTrue("GetDefaultMessageReturnArg result message does not contain deafult message ?", getDefaultMessageReturnArg.message.contains(DEFAULT_MESSAGE));
        assertTrue("GetDefaultMessageReturnArg result message does not contain param1 ?", getDefaultMessageReturnArg.message.contains(param1));
        assertTrue("GetDefaultMessageReturnArg result message does not contain param2 ?", getDefaultMessageReturnArg.message.contains(param2));

        // Perform some checks where the initial key is null or does not exist in the default bundles, but the alternate key does.
        getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey(null, "username", Locale.ENGLISH, valueStack, paramArray, null);
        assertNotNull("GetDefaultMessageReturnArg result is null with alternate key that exists ?", getDefaultMessageReturnArg);
        assertTrue("GetDefaultMessageReturnArg result with alternate key that exists indicates message not found in bundle ?", getDefaultMessageReturnArg.foundInBundle);
        assertTrue("GetDefaultMessageReturnArg result with alternate key that exists indicates message is null or empty ?", (getDefaultMessageReturnArg.message != null && !getDefaultMessageReturnArg.message.isEmpty()));
        assertEquals("GetDefaultMessageReturnArg result with alternate key 'username' not as expected ?", "Santa", getDefaultMessageReturnArg.message);
        getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey("key_does_not_exist", "invalid.fieldvalue.title", Locale.ENGLISH, valueStack, paramArray, null);
        assertNotNull("GetDefaultMessageReturnArg result is null with alternate key that exists ?", getDefaultMessageReturnArg);
        assertTrue("GetDefaultMessageReturnArg result with alternate key that exists indicates message not found in bundle ?", getDefaultMessageReturnArg.foundInBundle);
        assertTrue("GetDefaultMessageReturnArg result with alternate key that exists indicates message is null or empty ?", (getDefaultMessageReturnArg.message != null && !getDefaultMessageReturnArg.message.isEmpty()));
        assertEquals("GetDefaultMessageReturnArg result with alternate key 'invalid.fieldvalue.title' not as expected ?", "Title is invalid!", getDefaultMessageReturnArg.message);

        // Perform some checks where the initial key exists, but the alternate key is null or nonexistent.
        getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey("username", null, Locale.ENGLISH, valueStack, paramArray, null);
        assertNotNull("GetDefaultMessageReturnArg result is null with key that exists ?", getDefaultMessageReturnArg);
        assertTrue("GetDefaultMessageReturnArg result with key that exists indicates message not found in bundle ?", getDefaultMessageReturnArg.foundInBundle);
        assertTrue("GetDefaultMessageReturnArg result with key that exists indicates message is null or empty ?", (getDefaultMessageReturnArg.message != null && !getDefaultMessageReturnArg.message.isEmpty()));
        assertEquals("GetDefaultMessageReturnArg result with key 'username' not as expected ?", "Santa", getDefaultMessageReturnArg.message);
        getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey("invalid.fieldvalue.title", "key_does_not_exist", Locale.ENGLISH, valueStack, paramArray, null);
        assertNotNull("GetDefaultMessageReturnArg result is null with key that exists ?", getDefaultMessageReturnArg);
        assertTrue("GetDefaultMessageReturnArg result with key that exists indicates message not found in bundle ?", getDefaultMessageReturnArg.foundInBundle);
        assertTrue("GetDefaultMessageReturnArg result with key that exists indicates message is null or empty ?", (getDefaultMessageReturnArg.message != null && !getDefaultMessageReturnArg.message.isEmpty()));
        assertEquals("GetDefaultMessageReturnArg result with key 'invalid.fieldvalue.title' not as expected ?", "Title is invalid!", getDefaultMessageReturnArg.message);

        // Perform some checks where the initial key exists, and the alternate key exists.  The result found for the initial key should be returned (not the alternate).
        getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey("username", "invalid.fieldvalue.title", Locale.ENGLISH, valueStack, paramArray, null);
        assertNotNull("GetDefaultMessageReturnArg result is null with key that exists ?", getDefaultMessageReturnArg);
        assertTrue("GetDefaultMessageReturnArg result with key that exists indicates message not found in bundle ?", getDefaultMessageReturnArg.foundInBundle);
        assertTrue("GetDefaultMessageReturnArg result with key that exists indicates message is null or empty ?", (getDefaultMessageReturnArg.message != null && !getDefaultMessageReturnArg.message.isEmpty()));
        assertEquals("GetDefaultMessageReturnArg result with key 'username' not as expected ?", "Santa", getDefaultMessageReturnArg.message);
        getDefaultMessageReturnArg = testStrutsLocalizedTextProvider.getDefaultMessageWithAlternateKey("invalid.fieldvalue.title", "username", Locale.ENGLISH, valueStack, paramArray, null);
        assertNotNull("GetDefaultMessageReturnArg result is null with key that exists ?", getDefaultMessageReturnArg);
        assertTrue("GetDefaultMessageReturnArg result with key that exists indicates message not found in bundle ?", getDefaultMessageReturnArg.foundInBundle);
        assertTrue("GetDefaultMessageReturnArg result with key that exists indicates message is null or empty ?", (getDefaultMessageReturnArg.message != null && !getDefaultMessageReturnArg.message.isEmpty()));
        assertEquals("GetDefaultMessageReturnArg result with key 'invalid.fieldvalue.title' not as expected ?", "Title is invalid!", getDefaultMessageReturnArg.message);
    }

    /**
     * Test the {@link StrutsLocalizedTextProvider#findText(java.lang.Class, java.lang.String, java.util.Locale, java.lang.String, java.lang.Object[], org.apache.struts2.util.ValueStack) }
     * method for basic correctness.
     * <p>
     * It is the version of the method that will search the class hierarchy resource bundles first, unless {@link StrutsLocalizedTextProvider#searchDefaultBundlesFirst}
     * is true (in which case it will search the default resource bundles first).  No matter the flag setting, it should search until it finds a match, or fails to find
     * a match and returns the default message parameter that was passed.
     */
    public void testFindText_FullParameterSet_FirstParameterIsClass() {
        final String DEFAULT_MESSAGE = "This is the default message.";
        final String INDEXED_COLLECTION_ONLYGENERALFORM_EXISTS = "title.indexed[20]";  // Only title.indexed[*] exists.
        final String EXISTS_IN_DEFAULT_AND_CLASS_BUNDLES = "compare.sameproperty.differentbundles";  // Exists in LocalizedTextUtilTest properties (default bundles), and Bar properties (class bundles only).
        final String DEFAULT_MESSAGE_WITH_PARAMS = DEFAULT_MESSAGE + "  We provide a couple of parameter placeholders: -{0}- and -{1}- for fun.";
        final String param1 = "param1_String";
        final String param2 = "param2_String";
        final String[] paramArray = {param1, param2};
        TestStrutsLocalizedTextProvider testStrutsLocalizedTextProvider = new TestStrutsLocalizedTextProvider();

        // Load some specific default bundles already provided and used by other tests within this module.
        // Note: Intentionally not including the Bar properties file as a default bundle so that we can test retrievals of items that are only available via the class
        //       or the default bundles.
        testStrutsLocalizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/LocalizedTextUtilTest");
        testStrutsLocalizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/FindMe");

        // Perform some standard checks on message retrieval both for correctness checks and code coverage (such as the NONEXISTENT_INDEXED_COLLECTION,
        // which exercises the indexed name logic in findText())
        ValueStack valueStack = ActionContext.getContext().getValueStack();
        Bar bar = new Bar();
        assertFalse("Initial setSearchDefaultBundlesFirst state is not false ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
        String messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "title", Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Bar class title property lookup result does not match expectations (missing or different) ?", "Title:", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), INDEXED_COLLECTION_ONLYGENERALFORM_EXISTS, Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Bar class general indexed collection lookup result does not match expectations (missing or different) ?", "Indexed title text for test!", messageResult);

        // Test lookup with search default bundles first set true.  For properties that exist only with the class bundle, there should be no change.
        // Repeat the tests with properties only in the class bundle.
        testStrutsLocalizedTextProvider.setSearchDefaultBundlesFirst(Boolean.TRUE.toString());
        assertTrue("Updated setSearchDefaultBundlesFirst state is not true ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "title", Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Bar class title property lookup result does not match expectations (missing or different) ?", "Title:", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), INDEXED_COLLECTION_ONLYGENERALFORM_EXISTS, Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Bar class general indexed collection lookup result does not match expectations (missing or different) ?", "Indexed title text for test!", messageResult);

        // Test with a property that is in both the class bundle and default bundles, with search default bundles first true.
        // The property match from the default bundles should be returned.
        testStrutsLocalizedTextProvider.setSearchDefaultBundlesFirst(Boolean.TRUE.toString());
        assertTrue("Updated setSearchDefaultBundlesFirst state is not true ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), EXISTS_IN_DEFAULT_AND_CLASS_BUNDLES, Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Result is not the property from the default bundles ?", "This is the value in the LocalizedTextUtilTest properties!", messageResult);

        // Test with a property that is in both the class bundle and default bundles, with search default bundles first false.
        // The property match from the Bar class bundle should be returned.
        testStrutsLocalizedTextProvider.setSearchDefaultBundlesFirst(Boolean.FALSE.toString());
        assertFalse("Updated setSearchDefaultBundlesFirst state is not false ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), EXISTS_IN_DEFAULT_AND_CLASS_BUNDLES, Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Result is not the property from the Bar bundle ?", "This is the value in the Bar properties!", messageResult);

        // Test with some different properties (including null and nonexistent ones), with search default bundles first false.
        testStrutsLocalizedTextProvider.setSearchDefaultBundlesFirst(Boolean.FALSE.toString());
        assertFalse("Updated setSearchDefaultBundlesFirst state is not false ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), null, Locale.ENGLISH, null, paramArray, valueStack);
        assertNull("Result with null key and null default message is not null ?", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "key_does_not_exist", Locale.ENGLISH, null, paramArray, valueStack);
        assertNull("Result with nonexistent key and null default message is not null ?", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), null, Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Result with null key and non-null default message is not the default message ?", DEFAULT_MESSAGE, messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "key_does_not_exist", Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Result with nonexistent key and non-null default message is not the default message ?", DEFAULT_MESSAGE, messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "key_does_not_exist", Locale.ENGLISH, DEFAULT_MESSAGE_WITH_PARAMS, paramArray, valueStack);
        assertNotNull("Result with nonexistent key and non-null default message is null ?", messageResult);
        assertTrue("Result with parameterized default message does not contain deafult message ?", messageResult.contains(DEFAULT_MESSAGE));
        assertTrue("Result with parameterized default message does not contain param1 ?", messageResult.contains(param1));
        assertTrue("Result with parameterized default message does not contain param2 ?", messageResult.contains(param2));
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "username", Locale.ENGLISH, null, paramArray, valueStack);
        assertEquals("Result of username lookup not as expected ?", "Santa", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "bean.name", Locale.ENGLISH, null, paramArray, valueStack);
        assertEquals("Result of bean.name lookup not as expected ?", "Haha you cant FindMe!", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "bean2.name", Locale.ENGLISH, null, paramArray, valueStack);
        assertEquals("Result of bean2.name lookup not as expected ?", "Okay! You found Me!", messageResult);

        // Test with some different properties (including null and nonexistent ones), with search default bundles first true.
        testStrutsLocalizedTextProvider.setSearchDefaultBundlesFirst(Boolean.TRUE.toString());
        assertTrue("Updated setSearchDefaultBundlesFirst state is not true ?", testStrutsLocalizedTextProvider.searchDefaultBundlesFirst);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), null, Locale.ENGLISH, null, paramArray, valueStack);
        assertNull("Result with null key and null default message is not null ?", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "key_does_not_exist", Locale.ENGLISH, null, paramArray, valueStack);
        assertNull("Result with nonexistent key and null default message is not null ?", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), null, Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Result with null key and non-null default message is not the default message ?", DEFAULT_MESSAGE, messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "key_does_not_exist", Locale.ENGLISH, DEFAULT_MESSAGE, paramArray, valueStack);
        assertEquals("Result with nonexistent key and non-null default message is not the default message ?", DEFAULT_MESSAGE, messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "key_does_not_exist", Locale.ENGLISH, DEFAULT_MESSAGE_WITH_PARAMS, paramArray, valueStack);
        assertNotNull("Result with nonexistent key and non-null default message is null ?", messageResult);
        assertTrue("Result with parameterized default message does not contain deafult message ?", messageResult.contains(DEFAULT_MESSAGE));
        assertTrue("Result with parameterized default message does not contain param1 ?", messageResult.contains(param1));
        assertTrue("Result with parameterized default message does not contain param2 ?", messageResult.contains(param2));
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "username", Locale.ENGLISH, null, paramArray, valueStack);
        assertEquals("Result of username lookup not as expected ?", "Santa", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "bean.name", Locale.ENGLISH, null, paramArray, valueStack);
        assertEquals("Result of bean.name lookup not as expected ?", "Haha you cant FindMe!", messageResult);
        messageResult = testStrutsLocalizedTextProvider.findText(bar.getClass(), "bean2.name", Locale.ENGLISH, null, paramArray, valueStack);
        assertEquals("Result of bean2.name lookup not as expected ?", "Okay! You found Me!", messageResult);
    }

    public void testClassHierarchyCacheReusesFoundPattern() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        assertEquals("Cache not empty before first lookup ?", 0, provider.classHierarchyCacheSize());
        String first = provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Static cached value", first);
        assertEquals("Cache not populated after found lookup ?", 1, provider.classHierarchyCacheSize());

        String second = provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Second lookup differs from first ?", first, second);
        assertEquals("Cache grew on repeated lookup ?", 1, provider.classHierarchyCacheSize());
    }

    public void testClassHierarchyCacheStoresMisses() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        String first = provider.findText(CacheFixture.class, "cache.missing", Locale.ENGLISH, "Fallback", null, valueStack);
        assertEquals("Fallback", first);
        assertEquals("Miss not cached ?", 1, provider.classHierarchyCacheSize());

        String second = provider.findText(CacheFixture.class, "cache.missing", Locale.ENGLISH, "Fallback", null, valueStack);
        assertEquals("Fallback", second);
        assertEquals("Miss cache grew on repeat ?", 1, provider.classHierarchyCacheSize());
    }

    public void testMessageShowingAValueIsPreparedOnce() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        for (int i = 0; i < 50; i++) {
            valueStack.set("typed", "value " + i + " {0}");

            assertEquals("Wrong value value " + i + " {0}", provider.findText(CacheFixture.class, "cache.missing",
                    Locale.ENGLISH, "Wrong value ${typed}", null, valueStack));
        }

        assertEquals("one message prepared once per value ?", 1, provider.preparedMessagesSize());
    }

    public void testMessageDoesNotRepeatAnArgumentForAValue() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();
        valueStack.set("typed", "{0}".repeat(1_000));

        String text = provider.findText(CacheFixture.class, "cache.missing", Locale.ENGLISH,
                "${typed} does not match {0}", new Object[]{"x".repeat(100)}, valueStack);

        assertEquals("{0}".repeat(1_000) + " does not match " + "x".repeat(100), text);
    }

    public void testMessageEvaluatesBothKindsOfExpressionInAnyOrder() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();
        valueStack.set("first", "one");
        valueStack.set("second", "two");

        assertEquals("one-two", provider.findText(CacheFixture.class, "cache.missing", Locale.ENGLISH,
                "%{first}-${second}", null, valueStack));
        assertEquals("one-two", provider.findText(CacheFixture.class, "cache.missing", Locale.ENGLISH,
                "${first}-%{second}", null, valueStack));
    }

    public void testMessageEvaluatesTheExpressionAfterAnEmptyValue() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();
        valueStack.set("empty", "");
        valueStack.set("second", "two");

        assertEquals("two", provider.findText(CacheFixture.class, "cache.missing", Locale.ENGLISH,
                "${empty}${second}", null, valueStack));
    }

    public void testMessageRenderedAsTheTextNullIsNoMessage() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();

        assertNull(provider.formatMessage("{0}", Locale.ENGLISH, null, new Object[]{null}));
        assertEquals("null and void", provider.formatMessage("{0} and void", Locale.ENGLISH, null, new Object[]{null}));
    }

    @SuppressWarnings({"removal", "java:S5738"}) // deliberate: the deprecated hook stays covered until WW-6006 removes it
    public void testBuildMessageFormatDoesNotHandOutTheCachedInstance() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();

        MessageFormat first = provider.buildMessageFormat("{0,date,short}", Locale.US);
        MessageFormat second = provider.buildMessageFormat("{0,date,short}", Locale.US);

        assertNotSame("cached MessageFormat shared between callers ?", first, second);
        assertEquals("pattern not cached once ?", 1, provider.messageFormatsSize());
    }

    public void testConcurrentDateFormattingDoesNotMixArguments() throws Exception {
        localizedTextProvider.addDefaultResourceBundle("org/apache/struts2/util/LocalizedTextUtilTest");
        Date[] dates = {
                DateFormat.getDateInstance(DateFormat.SHORT, Locale.US).parse("01/01/2015"),
                DateFormat.getDateInstance(DateFormat.SHORT, Locale.US).parse("02/02/2020"),
        };
        String[] expected = {"1/1/15", "2/2/20"};
        assertEquals(expected[0], localizedTextProvider.findDefaultText("test.format.date", Locale.US, new Object[]{dates[0]}));
        assertEquals(expected[1], localizedTextProvider.findDefaultText("test.format.date", Locale.US, new Object[]{dates[1]}));

        int threads = 4;
        int iterations = 20000;
        AtomicInteger wrong = new AtomicInteger();
        AtomicReference<String> sample = new AtomicReference<>();
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        CountDownLatch start = new CountDownLatch(1);
        Thread[] workers = new Thread[threads];
        for (int t = 0; t < threads; t++) {
            final int which = t % 2;
            workers[t] = new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < iterations; i++) {
                        String out = localizedTextProvider.findDefaultText("test.format.date", Locale.US, new Object[]{dates[which]});
                        if (!expected[which].equals(out)) {
                            wrong.incrementAndGet();
                            sample.compareAndSet(null, "expected <" + expected[which] + "> but was <" + out + ">");
                        }
                    }
                } catch (Throwable e) {
                    thrown.compareAndSet(null, e);
                }
            });
        }
        for (Thread worker : workers) {
            worker.start();
        }
        start.countDown();
        for (Thread worker : workers) {
            worker.join();
        }

        assertNull("formatting threw under concurrency ?", thrown.get());
        assertEquals("another caller's argument rendered: " + sample.get(), 0, wrong.get());
    }

    public void testFormattingIsPerCallNotCached() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        String x = provider.findText(CacheFixture.class, "cache.withparam", Locale.ENGLISH, null, new Object[]{"X"}, valueStack);
        String y = provider.findText(CacheFixture.class, "cache.withparam", Locale.ENGLISH, null, new Object[]{"Y"}, valueStack);
        assertEquals("Value with param X", x);
        assertEquals("Value with param Y", y);
        assertEquals("Raw pattern should be cached once, not per format ?", 1, provider.classHierarchyCacheSize());
    }

    public void testOgnlTranslationIsPerCall() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        valueStack.push(new CacheFixture("World"));
        String world = provider.findText(CacheFixture.class, "cache.withognl", Locale.ENGLISH, null, null, valueStack);
        valueStack.pop();
        valueStack.push(new CacheFixture("Mars"));
        String mars = provider.findText(CacheFixture.class, "cache.withognl", Locale.ENGLISH, null, null, valueStack);
        valueStack.pop();

        assertEquals("Hello World", world);
        assertEquals("Hello Mars", mars);
        assertEquals("Raw pattern should be cached once across value stacks ?", 1, provider.classHierarchyCacheSize());
    }

    public void testNullFormattingFallsThroughToDefault() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        // "{0}" with a null arg formats to the literal "null"; findText must fall through to the default.
        String first = provider.findText(CacheFixture.class, "cache.nullformat", Locale.ENGLISH, "Fallback", new Object[]{null}, valueStack);
        assertEquals("Fallback", first);
        // Repeat after the pattern is cached — still falls through.
        String second = provider.findText(CacheFixture.class, "cache.nullformat", Locale.ENGLISH, "Fallback", new Object[]{null}, valueStack);
        assertEquals("Fallback", second);
    }

    public void testReloadClearsClassHierarchyCache() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Cache not populated ?", 1, provider.classHierarchyCacheSize());

        provider.callReloadBundlesForceReload();
        assertEquals("Reload did not clear class hierarchy cache ?", 0, provider.classHierarchyCacheSize());
    }

    public void testClearBundleAndClearMissingCacheEmptyClassHierarchyCache() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Cache not populated ?", 1, provider.classHierarchyCacheSize());
        provider.callClearBundleWithLocale("org/apache/struts2/text/CacheFixture", Locale.ENGLISH);
        assertEquals("clearBundle did not empty class hierarchy cache ?", 0, provider.classHierarchyCacheSize());

        provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Cache not repopulated ?", 1, provider.classHierarchyCacheSize());
        provider.callClearMissingBundlesCache();
        assertEquals("clearMissingBundlesCache did not empty class hierarchy cache ?", 0, provider.classHierarchyCacheSize());
    }

    public void testPackageHierarchyCacheReusesFoundPattern() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        // ModelDrivenAction2 lives in a package that provides "package.properties" = "It works!".
        assertEquals("Package cache not empty before lookup ?", 0, provider.packageHierarchyCacheSize());
        String first = provider.findText(org.apache.struts2.test.ModelDrivenAction2.class, "package.properties", Locale.getDefault(), null, null, valueStack);
        assertEquals("It works!", first);
        assertEquals("Package cache not populated after found lookup ?", 1, provider.packageHierarchyCacheSize());

        String second = provider.findText(org.apache.struts2.test.ModelDrivenAction2.class, "package.properties", Locale.getDefault(), null, null, valueStack);
        assertEquals("Second package lookup differs ?", first, second);
        assertEquals("Package cache grew on repeat ?", 1, provider.packageHierarchyCacheSize());
    }

    public void testReloadClearsPackageHierarchyCache() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        provider.findText(org.apache.struts2.test.ModelDrivenAction2.class, "package.properties", Locale.getDefault(), null, null, valueStack);
        assertEquals("Package cache not populated ?", 1, provider.packageHierarchyCacheSize());

        provider.callReloadBundlesForceReload();
        assertEquals("Reload did not clear package hierarchy cache ?", 0, provider.packageHierarchyCacheSize());
    }

    public void testClearBundleAndClearMissingCacheEmptyPackageHierarchyCache() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        provider.findText(org.apache.struts2.test.ModelDrivenAction2.class, "package.properties", Locale.getDefault(), null, null, valueStack);
        assertEquals("Package cache not populated ?", 1, provider.packageHierarchyCacheSize());
        provider.callClearBundleWithLocale("org/apache/struts2/test/package", Locale.getDefault());
        assertEquals("clearBundle did not empty package hierarchy cache ?", 0, provider.packageHierarchyCacheSize());

        provider.findText(org.apache.struts2.test.ModelDrivenAction2.class, "package.properties", Locale.getDefault(), null, null, valueStack);
        assertEquals("Package cache not repopulated ?", 1, provider.packageHierarchyCacheSize());
        provider.callClearMissingBundlesCache();
        assertEquals("clearMissingBundlesCache did not empty package hierarchy cache ?", 0, provider.packageHierarchyCacheSize());
    }

    public void testDeprecatedFindMessageStillDelegates() {
        // findMessage leaves findText's hot path in this task; this locks the deprecated delegator.
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        assertEquals("Static cached value", provider.callFindMessage(CacheFixture.class, "cache.static", Locale.ENGLISH, valueStack));
        assertNull(provider.callFindMessage(CacheFixture.class, "cache.missing", Locale.ENGLISH, valueStack));
    }

    public void testModelDrivenTierUsesClassHierarchyCache() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();

        ModelDrivenAction2 action = new ModelDrivenAction2();
        Mock mockActionInvocation = new Mock(ActionInvocation.class);
        mockActionInvocation.matchAndReturn("getAction", action);
        ActionContext.getContext().withActionInvocation((ActionInvocation) mockActionInvocation.proxy());
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        // "invalid.count" resolves only via the model's hierarchy (TestBean2 -> TestBean.properties),
        // not via the action class hierarchy, so it exercises the ModelDriven tier.
        String first = provider.findText(ModelDrivenAction2.class, "invalid.count", Locale.ENGLISH, null, null, valueStack);
        assertNotNull("Model-tier lookup found nothing ?", first);
        assertTrue("Model-tier lookup did not resolve via the TestBean bundle ?", first.startsWith("TestBean model:"));
        // Two entries: a miss for the action class hierarchy plus a hit for the model class hierarchy.
        assertEquals("Class-hierarchy cache should hold action miss + model hit ?", 2, provider.classHierarchyCacheSize());

        String second = provider.findText(ModelDrivenAction2.class, "invalid.count", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Warm model-tier lookup differs from cold ?", first, second);
        assertEquals("Cache grew on repeated model-tier lookup ?", 2, provider.classHierarchyCacheSize());
    }

    public void testLocaleIsPartOfCacheKey() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        String english = provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        String german = provider.findText(CacheFixture.class, "cache.static", Locale.GERMAN, null, null, valueStack);
        assertEquals("Static cached value", english);
        assertEquals("Statischer Wert", german);
        assertEquals("Each locale should have its own cache entry ?", 2, provider.classHierarchyCacheSize());

        assertEquals("Warm English lookup differs ?", english,
                provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack));
        assertEquals("Warm German lookup differs ?", german,
                provider.findText(CacheFixture.class, "cache.static", Locale.GERMAN, null, null, valueStack));
        assertEquals("Cache grew on warm per-locale lookups ?", 2, provider.classHierarchyCacheSize());
    }

    public void testIndexedKeyResolvesThroughCache() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        // "cache.indexed[20]" falls back to the general form "cache.indexed[*]" during raw resolution.
        String first = provider.findText(CacheFixture.class, "cache.indexed[20]", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Indexed cached value", first);
        assertEquals("Indexed lookup not cached ?", 1, provider.classHierarchyCacheSize());

        String second = provider.findText(CacheFixture.class, "cache.indexed[20]", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Warm indexed lookup differs from cold ?", first, second);
        assertEquals("Cache grew on warm indexed lookup ?", 1, provider.classHierarchyCacheSize());

        // A different index is a distinct cache key (the cache is keyed on the full textKey),
        // resolving to the same general form.
        String other = provider.findText(CacheFixture.class, "cache.indexed[7]", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Indexed cached value", other);
        assertEquals("A different index should create its own cache entry ?", 2, provider.classHierarchyCacheSize());
    }

    public void testCachesAreBoundedByConfiguredMaxSize() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        provider.setI18nCacheMaxSize("100");
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        for (int i = 0; i < 20000; i++) {
            Locale locale = Locale.forLanguageTag("en-US-x" + String.format("%05d", i));
            provider.findText(CacheFixture.class, "cache.missing", locale, "Fallback", null, valueStack);
        }

        assertTrue("classHierarchyCache not bounded ?", provider.classHierarchyCacheSize() <= 2000);
        assertTrue("packageHierarchyCache not bounded ?", provider.packageHierarchyCacheSize() <= 2000);
        assertTrue("bundlesMap not bounded ?", provider.bundlesMapSize() <= 2000);
        assertTrue("missingBundles not bounded ?", provider.missingBundlesSize() <= 2000);
        assertTrue("preparedMessages not bounded ?", provider.preparedMessagesSize() <= 2000);
    }

    public void testCorrectTextStillReturnedUnderEviction() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        provider.setI18nCacheMaxSize("50");
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        // Force heavy eviction with many distinct locales.
        for (int i = 0; i < 5000; i++) {
            Locale locale = Locale.forLanguageTag("en-US-x" + String.format("%05d", i));
            provider.findText(CacheFixture.class, "cache.missing", locale, "Fallback", null, valueStack);
        }

        // A real key in a real locale still resolves correctly after eviction pressure.
        String result = provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Static cached value", result);
    }

    public void testReloadClearsBoundedCaches() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();

        provider.findText(CacheFixture.class, "cache.missing", Locale.ENGLISH, "Fallback", null, valueStack);
        assertTrue("missingBundles not populated ?", provider.missingBundlesSize() > 0);

        provider.callReloadBundlesForceReload();
        assertEquals("reload did not clear bundlesMap ?", 0, provider.bundlesMapSize());
    }

    public void testProviderIsUsableAfterDeserialization() throws Exception {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();
        provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);

        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        try (java.io.ObjectOutputStream oos = new java.io.ObjectOutputStream(baos)) {
            oos.writeObject(provider);
        }
        Object restored;
        try (java.io.ObjectInputStream ois = new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(baos.toByteArray()))) {
            restored = ois.readObject();
        }
        TestStrutsLocalizedTextProvider deserialized = (TestStrutsLocalizedTextProvider) restored;
        // Caches were transient (null right after defaultReadObject) but readObject rebuilds them:
        assertEquals("Deserialized caches not rebuilt empty", 0, deserialized.classHierarchyCacheSize());
        String result = deserialized.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Static cached value", result);
    }

    /**
     * A stream written before the i18n cache settings existed carries no value for them, and field
     * initialisers do not run during deserialization, so they arrive as null/0. The provider must still
     * come back usable rather than failing while rebuilding its caches.
     */
    public void testProviderIsUsableAfterDeserializingLegacyStream() throws Exception {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        ValueStack valueStack = ActionContext.getContext().getValueStack();
        provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);

        // Simulate the absent-field state an older stream produces.
        java.lang.reflect.Field cacheType = AbstractLocalizedTextProvider.class.getDeclaredField("i18nCacheType");
        cacheType.setAccessible(true);
        cacheType.set(provider, null);
        java.lang.reflect.Field maxSize = AbstractLocalizedTextProvider.class.getDeclaredField("i18nCacheMaxSize");
        maxSize.setAccessible(true);
        maxSize.setInt(provider, 0);

        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        try (java.io.ObjectOutputStream oos = new java.io.ObjectOutputStream(baos)) {
            oos.writeObject(provider);
        }
        Object restored;
        try (java.io.ObjectInputStream ois = new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(baos.toByteArray()))) {
            restored = ois.readObject();
        }

        TestStrutsLocalizedTextProvider deserialized = (TestStrutsLocalizedTextProvider) restored;
        String result = deserialized.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Static cached value", result);
    }

    public void testCacheTypeSelectionKeepsProviderWorking() {
        TestStrutsLocalizedTextProvider provider = new TestStrutsLocalizedTextProvider();
        provider.setI18nCacheType("basic");
        ValueStack valueStack = ActionContext.getContext().getValueStack();
        String result = provider.findText(CacheFixture.class, "cache.static", Locale.ENGLISH, null, null, valueStack);
        assertEquals("Static cached value", result);
        assertTrue("class hierarchy cache should populate", provider.classHierarchyCacheSize() >= 1);
    }

    public void testBigDecimalArgumentWithinBoundIsUnchanged() {
        BigDecimal withinBound = new BigDecimal(BigInteger.ONE, -339);
        Date date = new Date(0);
        Object[] args = {withinBound, "text", date};
        String pattern = "{0} {0,number} {0,number,#,##0.00} {1} {2} {2,date,short} {0,choice,0#none|1#{0} items}";

        assertEquals(new MessageFormat(pattern, Locale.US).format(args), formatMessage(pattern, args));
    }

    public void testBigDecimalArgumentIntegerDigitsAreBounded() {
        BigDecimal overBound = new BigDecimal(BigInteger.ONE, -340);

        assertEquals("v=1E+340", formatMessage("v={0}", overBound));
        assertEquals("v=1E+340", formatMessage("v={0,number}", overBound));
        assertEquals("v=1E+340", formatMessage("v={0,number,currency}", overBound));
        assertEquals("v=1E+2147483647", formatMessage("v={0}", new BigDecimal(BigInteger.ONE, Integer.MIN_VALUE + 1)));
    }

    public void testOtherArgumentsAreUnchangedWhenOneIsOverTheBound() {
        BigDecimal overBound = new BigDecimal(BigInteger.ONE, -340);
        Date date = new Date(0);
        String pattern = "{1} {1,number,#,##0.00} {2} {3} {3,date,short} {4}";
        Object[] args = {overBound, new BigDecimal("1234.5"), "text", date, null};

        assertEquals("1E+340 " + new MessageFormat(pattern, Locale.US).format(args),
                formatMessage("{0} " + pattern, args));
    }

    public void testBigDecimalArgumentInNestedChoiceIsBounded() {
        BigDecimal overBound = new BigDecimal(BigInteger.ONE, -340);

        assertEquals("1E+340 items", formatMessage("{0,choice,0#none|1#{0} items}", overBound));
        assertEquals("3 of 1E+340", formatMessage("{0,choice,0#none|1#{0} of {1}}", 3, overBound));
        String twoLevels = "{0,choice,0#none|1#{1,choice,0'#'zero'|'1'#'{1} deep}}";
        assertEquals("7 deep", new MessageFormat(twoLevels, Locale.US).format(new Object[]{1, 7}));
        assertEquals("1E+340 deep", formatMessage(twoLevels, 1, overBound));
        assertEquals("none", formatMessage("{0,choice,0#none|1#{1}}", 0, overBound));
    }

    private String formatMessage(String pattern, Object... args) {
        ValueStack stack = ActionContext.getContext().getValueStack();
        return localizedTextProvider.findText(StrutsLocalizedTextProviderTest.class, "not.in.any.bundle", Locale.US, pattern, args, stack);
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("xwork-sample.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);

        localizedTextProvider = container.getInstance(LocalizedTextProvider.class);

        ActionContext.getContext().withLocale(Locale.US);
    }

    @Override
    protected void tearDown() throws Exception {
        super.tearDown();
        localizedTextProvider = null;
    }

    /**
     * Basic test class to allow specific testing of StrutsLocalizedTextProvider.
     *
     * @since 6.0.0
     */
    static class TestStrutsLocalizedTextProvider extends StrutsLocalizedTextProvider {

        /**
         * Some test correctness depends on this {@link #RELOADED} value matching that of the private ancestor
         * field {@link AbstractLocalizedTextProvider#RELOADED}. If the ancestor field value changes, ensure this
         * field's value is updated to match it exactly.
         */
        private static final String RELOADED = "org.apache.struts2.util.LocalizedTextProvider.reloaded";

        TestStrutsLocalizedTextProvider() {
            setMessageTemplateParserFactory(new StrutsMessageTemplateParserFactory());
            setMessageTemplateRenderer(new StrutsMessageTemplateRenderer());
        }

        public void callClearBundleWithLocale(String bundleName, Locale locale) {
            super.clearBundle(bundleName, locale);
        }

        public void callClearMissingBundlesCache() {
            super.clearMissingBundlesCache();
        }

        public int currentBundlesMapSize() {
            return super.bundlesMap.size();
        }

        /**
         * Attempt to force the resource bundles to be reloaded, even if configuration would otherwise prevent it.
         * It will preserve the current reloadBundles state, attempt to force a reload and then restore the
         * original reloadBundles value.
         */
        public void callReloadBundlesForceReload() {
            final boolean originalReloadState = super.reloadBundles;
            try {
                super.setReloadBundles(Boolean.TRUE.toString());
                super.reloadBundles();
            } finally {
                super.setReloadBundles(Boolean.toString(originalReloadState));
            }
        }

        /**
         * Returns the value of the resource bundles reloaded state from the context, provided that one was
         * previously set.  If no value is found, the result will be false (same as if bundles had not been reloaded).
         *
         * @return true if resource bundles reloaded indicator is true, false otherwise (including if value was never set).
         */
        public boolean getBundlesReloadedIndicatorValue() {
            final Object reloadedObject = ActionContext.getContext().get(RELOADED);
            return reloadedObject instanceof Boolean && (Boolean) reloadedObject;
        }

        @Override
        public int classHierarchyCacheSize() {
            return super.classHierarchyCacheSize();
        }

        @Override
        public int packageHierarchyCacheSize() {
            return super.packageHierarchyCacheSize();
        }

        @SuppressWarnings("removal") // deliberately exercises the deprecated delegator
        public String callFindMessage(Class<?> clazz, String key, Locale locale, ValueStack valueStack) {
            return super.findMessage(clazz, key, null, locale, null, null, valueStack);
        }
    }
}
