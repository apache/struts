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
package org.apache.struts2.forward;

import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.ConfigurationException;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ForwardTargetsTest {

    @ForwardTarget
    static class Annotated {
    }

    static class Subclass extends Annotated {
    }

    private ActionConfig config(boolean forwardTarget) {
        ActionConfig.Builder builder = new ActionConfig.Builder("pkg", "name", "cls");
        if (forwardTarget) {
            builder.forwardTarget();
        }
        return builder.build();
    }

    @Test
    public void annotatedClassIsForwardTarget() {
        assertTrue(ForwardTargets.isForwardTarget(config(false), Annotated.class));
    }

    @Test
    public void subclassOfAnnotatedClassIsNot() {
        assertFalse(ForwardTargets.isForwardTarget(config(false), Subclass.class));
    }

    @Test
    public void configFlagAloneIsEnough() {
        assertTrue(ForwardTargets.isForwardTarget(config(true), null));
    }

    @Test
    public void dollarExpressionIsNotStatic() {
        assertFalse(ForwardTargets.isStatic("${next}"));
    }

    @Test
    public void wildcardPlaceholderIsNotStatic() {
        assertFalse(ForwardTargets.isStatic("{1}"));
        assertFalse(ForwardTargets.isStatic("step{2}"));
    }

    @Test
    public void namedPlaceholderIsNotStatic() {
        assertFalse(ForwardTargets.isStatic("{a}"));
        assertFalse(ForwardTargets.isStatic("a{b}"));
    }

    @Test
    public void multiCharacterPlaceholderIsNotStatic() {
        assertFalse(ForwardTargets.isStatic("{target}"));
        assertFalse(ForwardTargets.isStatic("step{target}"));
    }

    @Test
    public void percentExpressionIsNotStatic() {
        assertFalse(ForwardTargets.isStatic("%{x}"));
    }

    @Test
    public void passIsTrimmedAndSeparatorOnlyPassIsEmpty() {
        assertEquals(List.of("a", "b"), ForwardTargets.parsePass(" a , ,b "));
        assertTrue(ForwardTargets.parsePass(" , ").isEmpty());
    }

    @Test
    public void passRejectsNestedName() {
        ConfigurationException e = assertThrows(ConfigurationException.class, () -> ForwardTargets.parsePass("userId, user.id"));
        assertTrue(e.getMessage().contains("user.id"));
    }

    @Test
    public void nullAndEmptyAreStatic() {
        assertTrue(ForwardTargets.isStatic(null));
        assertTrue(ForwardTargets.isStatic(""));
    }

    @Test
    public void literalNameIsStatic() {
        assertTrue(ForwardTargets.isStatic("show"));
        assertTrue(ForwardTargets.isStatic("a-b_c"));
    }

    @Test
    public void requireStaticNamesParamAndValue() {
        ConfigurationException e = assertThrows(ConfigurationException.class,
                () -> ForwardTargets.requireStatic("actionName", "${next}"));
        assertTrue(e.getMessage().contains("actionName"));
        assertTrue(e.getMessage().contains("${next}"));
    }
}
