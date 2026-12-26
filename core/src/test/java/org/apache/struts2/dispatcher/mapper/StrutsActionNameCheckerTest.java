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
package org.apache.struts2.dispatcher.mapper;

import org.apache.struts2.StrutsException;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class StrutsActionNameCheckerTest {

    private StrutsActionNameChecker checker;

    @Before
    public void setUp() {
        checker = new StrutsActionNameChecker();
    }

    @Test
    public void acceptsNamesOfTheDefaultPattern() {
        assertTrue(checker.isAllowedActionName("item-books"));
        assertTrue(checker.isAllowedActionName("a/b_c.d"));
        assertTrue(checker.isAllowedActionName("edit!save"));
        assertTrue(checker.isAllowedActionName(""));
    }

    @Test
    public void refusesNamesOutsideTheDefaultPattern() {
        assertFalse(checker.isAllowedActionName("%{1 + 1}"));
        assertFalse(checker.isAllowedActionName("${kind}"));
        assertFalse(checker.isAllowedActionName("item books"));
        assertFalse(checker.isAllowedActionName("zażółć"));
        assertFalse(checker.isAllowedActionName(null));
    }

    @Test
    public void acceptsNamespacesOfTheDefaultPattern() {
        assertTrue(checker.isAllowedNamespace(""));
        assertTrue(checker.isAllowedNamespace("/"));
        assertTrue(checker.isAllowedNamespace("/items/old-ones"));
    }

    @Test
    public void refusesNamespacesOutsideTheDefaultPattern() {
        assertFalse(checker.isAllowedNamespace("/it ems"));
        assertFalse(checker.isAllowedNamespace("%{ns}"));
        assertFalse(checker.isAllowedNamespace("/a!b"));
        assertFalse(checker.isAllowedNamespace(null));
    }

    @Test
    public void requiringAnAllowedValueReturnsIt() {
        assertEquals("item-books", checker.requireAllowedActionName("Chain target", "item-books"));
        assertEquals("/items", checker.requireAllowedNamespace("Chain target", "/items"));
    }

    @Test
    public void requiringARefusedActionNameNamesTheSettingAndTheNameOnOneLine() {
        StrutsException refused = assertThrows(StrutsException.class,
                () -> checker.requireAllowedActionName("Chain target", "item\nbooks"));

        assertEquals("Chain target action name [item books] does not match struts.allowed.action.names", refused.getMessage());
    }

    @Test
    public void requiringARefusedNamespaceNamesTheSettingAndTheNamespaceOnOneLine() {
        StrutsException refused = assertThrows(StrutsException.class,
                () -> checker.requireAllowedNamespace("Action tag target", "/it\nems"));

        assertEquals("Action tag target namespace [/it ems] does not match struts.allowed.namespace.names", refused.getMessage());
    }

    @Test
    public void widenedPatternsAcceptWhatTheDefaultsRefuse() {
        checker.setAllowedActionNames("[\\p{L}0-9 ._!/\\-]*");
        checker.setAllowedNamespaceNames("[a-zA-Z0-9 ._/\\-]*");

        assertTrue(checker.isAllowedActionName("zażółć"));
        assertTrue(checker.isAllowedActionName("item books"));
        assertFalse(checker.isAllowedActionName("%{1 + 1}"));
        assertTrue(checker.isAllowedNamespace("/it ems"));
    }
}
