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
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.dispatcher.HttpParameters;
import org.apache.struts2.interceptor.parameter.MemberBindingFixtures.AccountAction;
import org.apache.struts2.interceptor.parameter.MemberBindingFixtures.DashboardAction;
import org.apache.struts2.interceptor.parameter.MemberBindingFixtures.Invoice;
import org.apache.struts2.interceptor.parameter.MemberBindingFixtures.InvoiceAction;
import org.apache.struts2.interceptor.parameter.MemberBindingFixtures.Order;
import org.apache.struts2.interceptor.parameter.MemberBindingFixtures.OrderAction;
import org.apache.struts2.interceptor.parameter.MemberBindingFixtures.Panel;
import org.apache.struts2.interceptor.parameter.MemberBindingFixtures.PlainOrderAction;
import org.apache.struts2.interceptor.parameter.MemberBindingFixtures.SanityAction;
import org.apache.struts2.util.CreateIfNull;
import org.apache.struts2.util.KeyProperty;
import org.apache.struts2.util.MemberAccessValueStack;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.apache.struts2.interceptor.parameter.MemberBindingFixtures.proxyOf;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.withSettings;

/**
 * Binds parameters with the settings Struts ships, and checks which member received the value.
 */
public class ResolvedMemberBindingTest extends StrutsJUnit4InternalTestCase {

    @Override
    protected Class<?>[] allowlistedFixtureClasses() {
        return new Class<?>[]{SanityAction.class, Person.class, PageAction.class, PersonPageAction.class,
                MapPageAction.class, Order.class, OrderAction.class, Invoice.class, InvoiceAction.class,
                PlainOrderAction.class, AccountAction.class, Seat.class, BookingAction.class, Panel.class,
                DashboardAction.class, Contact.class, ContactsAction.class, LabelsAction.class};
    }

    @Test
    public void resolvedMemberIsCheckedByDefault() {
        assertEquals("true", container.getInstance(String.class,
                StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS_RESOLVED_MEMBER));
    }

    @Test
    public void nestedNameDoesNotReplaceASetterOnlyProperty() {
        var action = new PersonPageAction();

        apply(action, "currentUser.name", "other");

        assertEquals("guest", action.currentUser.getName());
        assertEquals("bound", action.sanity);
    }

    @Test
    public void nestedNameWithNullModelMapEntryDoesNotReachTheAction() {
        var action = new MapPageAction();

        apply(action, "currentUser.name", "other");

        assertEquals("guest", action.currentUser.getName());
        assertArrayEquals(new String[]{"bound"}, (String[]) action.getModel().get("sanity"));
    }

    @Test
    public void capitalisedNameDoesNotReachTheAction() {
        var action = new OrderAction();

        apply(action, "Customer", "anna");

        assertEquals("guest", action.customer);
        assertEquals("bound", action.sanity);

        var twin = new OrderAction();

        apply(twin, "customer", "anna");

        assertEquals("anna", twin.getModel().customer);
        assertEquals("guest", twin.customer);
    }

    @Test
    public void nameRefusedByAnUnmodifiableMapDoesNotReachTheAction() {
        var action = new AccountAction(Map.of("currency", "EUR"));

        apply(action, "owner", "other");

        assertEquals("alice", action.owner);
        assertEquals("bound", action.sanity);

        var twin = new AccountAction(new HashMap<>(Map.of("currency", "EUR")));

        apply(twin, "owner", "other");

        assertArrayEquals(new String[]{"other"}, (String[]) twin.getModel().get("owner"));
        assertEquals("alice", twin.owner);
    }

    @Test
    public void indexedGetterIsNotReachedAfterAPageEvaluatedIt() {
        assertEquals("alice", stackOf(new BookingAction()).findValue("getSeat(0).holder"));
        var action = new BookingAction();

        apply(action, "getSeat(0).holder", "other");

        assertEquals("alice", action.getSeat(0).getHolder());
        assertEquals("bound", action.sanity);
    }

    @Test
    public void topNamesTheAnnotatedGetterOnly() {
        var action = new DashboardAction();

        apply(action, "top['owner']", "other");

        assertEquals("alice", action.owner);
        assertEquals("bound", action.sanity);

        var twin = new DashboardAction();

        apply(twin, "bottom['title']", "other");

        assertEquals("other", twin.bottom.getTitle());
    }

    @Test
    public void nameOfAProxiedModelDoesNotReachTheAction() {
        var action = new InvoiceAction(proxyOf(new Invoice()));

        apply(action, "customer", "bob");

        assertEquals("guest", action.customer);
        assertEquals("bound", action.sanity);

        var twin = new InvoiceAction(new Invoice());

        apply(twin, "customer", "bob");

        assertEquals("bob", twin.getModel().getCustomer());
        assertEquals("guest", twin.customer);
    }

    @Test
    public void annotatedMemberOfTheActionBinds() {
        var actions = List.of(new PersonPageAction(), new OrderAction(),
                new InvoiceAction(proxyOf(new Invoice())), new AccountAction(Map.of("currency", "EUR")),
                new BookingAction(), new DashboardAction());

        for (SanityAction action : actions) {
            apply(action, Map.of("sanity", "bound"), interceptor());

            assertEquals(action.getClass().getSimpleName(), "bound", action.sanity);
        }
    }

    @Test
    public void keyPropertyNameBindsThroughTheAnnotatedGetter() {
        for (var interceptor : List.of(interceptorWithoutResolvedMemberCheck(), interceptor())) {
            for (var property : List.of("contactList", "contactSet")) {
                var action = new ContactsAction();

                apply(action, Map.of(property + "(1).name", "other"), interceptor);
                apply(action, Map.of(property + "(2).name", "created"), interceptor);

                assertEquals(property, Map.of(1, "other", 2, "created"), action.namesById(property));
            }
        }
    }

    @Test
    public void keyPropertyNameThroughAnUnannotatedGetterDoesNotBind() {
        var action = new ContactsAction();

        apply(action, "plainContactList(1).name", "other");
        apply(action, "plainContactList(2).name", "created");

        assertEquals(Map.of(1, "existing"), action.namesById("plainContactList"));
        assertEquals("bound", action.sanity);
    }

    @Test
    public void setterOnlyCollectionBindsAsAWhole() {
        var action = new LabelsAction();

        apply(action, "labels", "new");

        assertEquals(List.of("new"), action.labels);
    }

    @Test
    public void setterOnlyCollectionCannotBeReadByKeyProperty() {
        var withoutAnnotations = interceptor();
        withoutAnnotations.setRequireAnnotations("false");
        for (var interceptor : List.of(withoutAnnotations, interceptor())) {
            var action = new ContactsAction();

            apply(action, Map.of("setterOnlyContactList(1).name", "other", "sanity", "bound"), interceptor);

            assertEquals(Map.of(1, "existing"), action.namesById("setterOnlyContactList"));
            assertEquals("bound", action.sanity);
        }
    }

    @Test
    public void flagOffBindsAsBefore() {
        var action = new PersonPageAction();

        apply(action, Map.of("currentUser.name", "other"), interceptorWithoutResolvedMemberCheck());

        assertEquals("other", action.currentUser.getName());
    }

    @Test
    public void interceptorWithoutRequireAnnotationsBindsUnannotatedMembers() {
        var interceptor = interceptor();
        interceptor.setRequireAnnotations("false");
        var action = new PlainOrderAction();

        apply(action, Map.of("customer", "anna"), interceptor);

        assertEquals("anna", action.customer);
    }

    @Test
    public void stackWithoutGuardSupportStillBinds() {
        var runs = new AtomicInteger();
        var action = new PlainOrderAction();

        container.getInstance(GuardedParameterBinding.class)
                .bind(mock(ValueStack.class), "customer", action, action, runs::incrementAndGet);

        assertEquals(1, runs.get());
    }

    @Test
    public void stackDecliningTheGuardStillBinds() {
        var runs = new AtomicInteger();
        var action = new PlainOrderAction();
        var stack = mock(ValueStack.class, withSettings().extraInterfaces(MemberAccessValueStack.class));

        container.getInstance(GuardedParameterBinding.class)
                .bind(stack, "customer", action, action, runs::incrementAndGet);

        verify((MemberAccessValueStack) stack).useParameterMemberGuard(isA(StrutsParameterMemberGuard.class));
        assertEquals(1, runs.get());
    }

    @Test
    public void guardIsRemovedWhenBindingThrows() {
        var binding = container.getInstance(GuardedParameterBinding.class);
        var action = new PlainOrderAction();
        var stack = stackOf(action);
        var failure = new IllegalStateException("binding failed");

        var thrown = assertThrows(IllegalStateException.class,
                () -> binding.bind(stack, "customer", action, action, () -> {
                    throw failure;
                }));

        assertSame(failure, thrown);
        stack.setValue("customer", "anna");
        assertEquals("anna", action.customer);
    }

    private ParametersInterceptor interceptor() {
        return container.inject(ParametersInterceptor.class);
    }

    private ParametersInterceptor interceptorWithoutResolvedMemberCheck() {
        var interceptor = interceptor();
        interceptor.setGuardedParameterBinding(MemberBindingFixtures.bindingWithoutResolvedMemberCheck(container));
        return interceptor;
    }

    private void apply(SanityAction action, String name, String value) {
        apply(action, Map.of(name, value, "sanity", "bound"), interceptor());
    }

    private void apply(SanityAction action, Map<String, String> parameters, ParametersInterceptor interceptor) {
        var request = new HashMap<String, String[]>();
        parameters.forEach((name, value) -> request.put(name, new String[]{value}));
        interceptor.applyParameters(action, stackOf(action), HttpParameters.create(request).build());
    }

    private ValueStack stackOf(SanityAction action) {
        var stack = container.getInstance(ValueStackFactory.class).createValueStack();
        stack.push(action);
        if (action instanceof ModelDriven<?> modelDriven) {
            stack.push(modelDriven.getModel());
        }
        ActionContext.of(stack.getContext()).withContainer(container).withValueStack(stack).withLocale(Locale.US).bind();
        return stack;
    }

    public static class Person {
        private String name;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }

    public abstract static class PageAction extends SanityAction {
        Person currentUser = new Person();

        protected PageAction() {
            currentUser.setName("guest");
        }

        public void setCurrentUser(Person currentUser) {
            this.currentUser = currentUser;
        }
    }

    public static class PersonPageAction extends PageAction implements ModelDriven<Person> {
        private final Person model = new Person();

        @Override
        public Person getModel() {
            return model;
        }
    }

    public static class MapPageAction extends PageAction implements ModelDriven<Map<String, Object>> {
        private final Map<String, Object> model = new HashMap<>();

        public MapPageAction() {
            model.put("currentUser", null);
        }

        @Override
        public Map<String, Object> getModel() {
            return model;
        }
    }

    public static class Seat {
        private String holder;

        public String getHolder() {
            return holder;
        }

        public void setHolder(String holder) {
            this.holder = holder;
        }
    }

    public static class BookingAction extends SanityAction implements ModelDriven<Seat> {
        private final Seat model = new Seat();
        private final Seat reserved = new Seat();

        public BookingAction() {
            reserved.setHolder("alice");
        }

        @Override
        public Seat getModel() {
            return model;
        }

        public Seat getSeat(int number) {
            return List.of(reserved).get(number);
        }
    }

    public static class Contact {
        private Integer id;
        private String name;

        public Integer getId() {
            return id;
        }

        public void setId(Integer id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }

    public static class LabelsAction extends SanityAction {
        private List<String> labels = List.of("existing");

        @StrutsParameter
        public void setLabels(List<String> labels) {
            this.labels = labels;
        }
    }

    public static class ContactsAction extends SanityAction {
        private List<Contact> contactList = new ArrayList<>(List.of(existingContact()));
        private Set<Contact> contactSet = new HashSet<>(Set.of(existingContact()));
        private List<Contact> plainContactList = new ArrayList<>(List.of(existingContact()));
        private List<Contact> setterOnlyContactList = new ArrayList<>(List.of(existingContact()));

        @StrutsParameter(depth = 2)
        @KeyProperty("id")
        @CreateIfNull
        public List<Contact> getContactList() {
            return contactList;
        }

        public void setContactList(List<Contact> contactList) {
            this.contactList = contactList;
        }

        @StrutsParameter(depth = 2)
        @KeyProperty("id")
        @CreateIfNull
        public Set<Contact> getContactSet() {
            return contactSet;
        }

        public void setContactSet(Set<Contact> contactSet) {
            this.contactSet = contactSet;
        }

        @KeyProperty("id")
        @CreateIfNull
        public List<Contact> getPlainContactList() {
            return plainContactList;
        }

        public void setPlainContactList(List<Contact> plainContactList) {
            this.plainContactList = plainContactList;
        }

        @StrutsParameter(depth = 2)
        @KeyProperty("id")
        public void setSetterOnlyContactList(List<Contact> setterOnlyContactList) {
            this.setterOnlyContactList = setterOnlyContactList;
        }

        Map<Integer, String> namesById(String property) {
            var contacts = Map.of("contactList", contactList, "contactSet", contactSet,
                    "plainContactList", plainContactList, "setterOnlyContactList", setterOnlyContactList).get(property);
            return contacts.stream().collect(Collectors.toMap(Contact::getId, Contact::getName));
        }

        private static Contact existingContact() {
            var contact = new Contact();
            contact.setId(1);
            contact.setName("existing");
            return contact;
        }
    }
}
