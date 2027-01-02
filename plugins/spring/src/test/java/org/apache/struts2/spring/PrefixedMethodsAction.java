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
import org.apache.struts2.Preparable;

import java.util.ArrayList;
import java.util.List;

/**
 * No interface declares the prefixed methods of this action, so a JDK dynamic proxy does not have them.
 */
public class PrefixedMethodsAction extends ActionSupport implements Preparable, CallRecorder {

    private final List<String> calls = new ArrayList<>();

    @Override
    public List<String> getCalls() {
        return calls;
    }

    @Override
    public void prepare() {
        calls.add("prepare");
    }

    public void prepareExecute() {
        calls.add("prepareExecute");
    }

    @Override
    public void validate() {
        calls.add("validate");
    }

    public void validateExecute() throws Exception {
        calls.add("validateExecute");
    }

    @Override
    public String execute() {
        calls.add("execute");
        return SUCCESS;
    }

    public static class Rejecting extends PrefixedMethodsAction {
        @Override
        public void validateExecute() throws Exception {
            super.validateExecute();
            addActionError("rejected by validateExecute");
        }
    }

    public static class Failing extends PrefixedMethodsAction {
        @Override
        public void validateExecute() throws Exception {
            super.validateExecute();
            throw new Exception("thrown by validateExecute");
        }
    }
}
