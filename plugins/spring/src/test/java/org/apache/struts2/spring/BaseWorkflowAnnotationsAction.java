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
package org.apache.struts2.spring;

import org.apache.struts2.ActionSupport;
import org.apache.struts2.interceptor.annotations.After;
import org.apache.struts2.interceptor.annotations.Before;

import java.util.ArrayList;
import java.util.List;

/**
 * Has the annotated methods that {@link WorkflowAnnotationsAction} inherits.
 */
public class BaseWorkflowAnnotationsAction extends ActionSupport implements CallRecorder {

    private final List<String> calls = new ArrayList<>();

    @Override
    public List<String> getCalls() {
        return calls;
    }

    @Before
    public String baseBefore() {
        calls.add("baseBefore");
        return null;
    }

    @After(priority = 5)
    public void baseAfter() {
        calls.add("baseAfter");
    }
}
