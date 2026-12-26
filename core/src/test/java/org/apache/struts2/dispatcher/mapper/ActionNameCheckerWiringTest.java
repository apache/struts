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

import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ActionNameCheckerWiringTest extends StrutsJUnit4InternalTestCase {

    @Test
    public void theContainerProvidesTheStrutsChecker() {
        assertEquals(StrutsActionNameChecker.class, container.getInstance(ActionNameChecker.class).getClass());
    }

    @Test
    public void configuredPatternsReachTheChecker() {
        initDispatcher(Map.of(
                StrutsConstants.STRUTS_ALLOWED_ACTION_NAMES, "[a-z ]*",
                StrutsConstants.STRUTS_ALLOWED_NAMESPACE_NAMES, "[a-z/!]*"));
        ActionNameChecker checker = container.getInstance(ActionNameChecker.class);

        assertTrue(checker.isAllowedActionName("item books"));
        assertFalse(checker.isAllowedActionName("/a!b"));
        assertTrue(checker.isAllowedNamespace("/a!b"));
        assertFalse(checker.isAllowedNamespace("item books"));
    }
}
