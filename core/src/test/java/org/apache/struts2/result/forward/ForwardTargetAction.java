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

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.jsp.PageContext;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.ServletActionContext;
import org.apache.struts2.dispatcher.mapper.ActionMapping;
import org.apache.struts2.forward.ForwardTarget;
import org.apache.struts2.interceptor.parameter.StrutsParameter;
import org.apache.struts2.util.ValueStack;

@ForwardTarget
public class ForwardTargetAction extends ActionSupport {

    private String name;
    private boolean executed;
    private ValueStack ownStack;
    private Object requestValueStack;
    private ActionMapping actionMapping;
    private PageContext pageContext;

    @Override
    public String execute() {
        executed = true;
        ownStack = ActionContext.getContext().getValueStack();
        actionMapping = ActionContext.getContext().getActionMapping();
        pageContext = ActionContext.getContext().getPageContext();
        HttpServletRequest request = ServletActionContext.getRequest();
        if (request != null) {
            requestValueStack = request.getAttribute(ServletActionContext.STRUTS_VALUESTACK_KEY);
        }
        return SUCCESS;
    }

    public String getName() {
        return name;
    }

    @StrutsParameter
    public void setName(String name) {
        this.name = name;
    }

    public boolean isExecuted() {
        return executed;
    }

    public ValueStack getOwnStack() {
        return ownStack;
    }

    public Object getRequestValueStack() {
        return requestValueStack;
    }

    public ActionMapping getActionMapping() {
        return actionMapping;
    }

    public PageContext getPageContext() {
        return pageContext;
    }
}
