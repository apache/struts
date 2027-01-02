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

import org.apache.struts2.interceptor.annotations.After;
import org.apache.struts2.interceptor.annotations.Before;
import org.apache.struts2.interceptor.annotations.BeforeResult;

/**
 * No interface declares the annotated methods of this action, so a JDK dynamic proxy does not have them.
 */
public class WorkflowAnnotationsAction extends BaseWorkflowAnnotationsAction {

    @Before(priority = 5)
    public String before() throws Exception {
        getCalls().add("before");
        return null;
    }

    @Override
    public String execute() {
        getCalls().add("execute");
        return SUCCESS;
    }

    @BeforeResult
    public void beforeResult() throws Exception {
        getCalls().add("beforeResult");
    }

    @After
    public void after() {
        getCalls().add("after");
    }

    public static class Stopping extends WorkflowAnnotationsAction {
        @Override
        @Before(priority = 5)
        public String before() throws Exception {
            super.before();
            return "stopped";
        }
    }

    public static class Failing extends WorkflowAnnotationsAction {
        @Override
        @Before(priority = 5)
        public String before() throws Exception {
            super.before();
            throw new Exception("thrown by before");
        }
    }

    public static class FailingBeforeResult extends WorkflowAnnotationsAction {
        @Override
        @BeforeResult
        public void beforeResult() throws Exception {
            super.beforeResult();
            throw new Exception("thrown by beforeResult");
        }
    }
}
