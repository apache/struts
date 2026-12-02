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
package org.apache.struts2.result.forward;

import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ServletActionContext;
import org.apache.struts2.result.Result;

import java.util.ArrayList;
import java.util.List;

public class RecordingResult implements Result {

    public record Render(ActionInvocation invocation, Object requestValueStack) {
    }

    private final List<Render> renders = new ArrayList<>();

    @Override
    public void execute(ActionInvocation invocation) {
        Object requestValueStack = invocation.getInvocationContext().getServletRequest()
                .getAttribute(ServletActionContext.STRUTS_VALUESTACK_KEY);
        renders.add(new Render(invocation, requestValueStack));
    }

    public List<Render> getRenders() {
        return renders;
    }
}
