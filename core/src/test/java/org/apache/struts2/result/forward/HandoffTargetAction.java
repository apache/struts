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

import org.apache.struts2.ActionSupport;
import org.apache.struts2.forward.ForwardParameter;
import org.apache.struts2.forward.ForwardTarget;
import org.apache.struts2.interceptor.parameter.StrutsParameter;

@ForwardTarget
public class HandoffTargetAction extends ActionSupport {

    private Long userId;
    private String secret;

    public Long getUserId() {
        return userId;
    }

    @StrutsParameter
    @ForwardParameter
    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }
}
