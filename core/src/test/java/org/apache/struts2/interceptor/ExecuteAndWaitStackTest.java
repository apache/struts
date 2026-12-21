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
package org.apache.struts2.interceptor;

import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.action.Action;
import org.apache.struts2.dispatcher.HttpParameters;
import org.apache.struts2.interceptor.httpmethod.HttpPost;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Requests to an action on the bundled {@code executeAndWaitStack} pass through {@code defaultStack} before the
 * action starts.
 */
public class ExecuteAndWaitStackTest extends StrutsJUnit4InternalTestCase {

    @Override
    @Before
    public void setUp() throws Exception {
        initDispatcher(Map.of("config", "struts-default.xml,struts-execute-and-wait-stack.xml"));
        PostOnlyAction.RUNS.set(0);
        PostOnlyAction.release = new CountDownLatch(1);
    }

    @Override
    @After
    public void tearDown() throws Exception {
        PostOnlyAction.release.countDown();
        super.tearDown();
    }

    @Test
    public void getToPostOnlyActionIsRefusedAndActionDoesNotRun() throws Exception {
        Outcome outcome = execute("GET", "same-origin", new HashMap<>());

        assertThat(outcome.status()).isEqualTo(405);
        assertActionNeverRuns();
    }

    @Test
    public void crossSitePostIsRefusedAndActionDoesNotRun() throws Exception {
        Outcome outcome = execute("POST", "cross-site", new HashMap<>());

        assertThat(outcome.status()).isEqualTo(403);
        assertActionNeverRuns();
    }

    @Test
    public void sameOriginPostStartsActionAndLaterRequestServesResult() throws Exception {
        Map<String, Object> session = new HashMap<>();

        Outcome start = execute("POST", "same-origin", session);
        PostOnlyAction.release.countDown();
        await().atMost(5, TimeUnit.SECONDS).until(() -> PostOnlyAction.RUNS.get() == 1);
        Outcome poll = execute("POST", "same-origin", session);

        assertThat(start.result()).isEqualTo(ExecuteAndWaitInterceptor.WAIT);
        assertThat(poll.result()).isEqualTo(Action.SUCCESS);
        assertThat(PostOnlyAction.RUNS.get()).isEqualTo(1);
    }

    @Test
    public void requestWhileActionRunsIsCheckedByDefaultStack() throws Exception {
        Map<String, Object> session = new HashMap<>();

        Outcome start = execute("POST", "same-origin", session);
        Outcome poll = execute("GET", "cross-site", session);

        assertThat(start.result()).isEqualTo(ExecuteAndWaitInterceptor.WAIT);
        assertThat(poll.status()).isEqualTo(405);
    }

    private Outcome execute(String method, String fetchSite, Map<String, Object> session) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/postOnly");
        request.addHeader("Sec-Fetch-Site", fetchSite);
        request.addHeader("Sec-Fetch-Mode", "navigate");
        request.addHeader("Sec-Fetch-Dest", "document");
        MockHttpServletResponse response = new MockHttpServletResponse();
        Map<String, Object> context = ActionContext.of()
            .withSession(session)
            .withParameters(HttpParameters.create().build())
            .withServletRequest(request)
            .withServletResponse(response)
            .getContextMap();
        ActionProxy proxy = actionProxyFactory.createActionProxy("", "postOnly", null, context, false, true);
        String result = proxy.execute();
        return new Outcome(result, response.getStatus());
    }

    private void assertActionNeverRuns() {
        await().during(300, TimeUnit.MILLISECONDS).atMost(1, TimeUnit.SECONDS)
            .until(() -> PostOnlyAction.RUNS.get() == 0);
    }

    private record Outcome(String result, int status) {
    }

    @HttpPost
    public static class PostOnlyAction extends ActionSupport {

        static final AtomicInteger RUNS = new AtomicInteger();

        static volatile CountDownLatch release;

        @Override
        public String execute() throws InterruptedException {
            release.await(5, TimeUnit.SECONDS);
            RUNS.incrementAndGet();
            return SUCCESS;
        }
    }
}
