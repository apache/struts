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
package org.apache.struts2.util;

import com.opensymphony.xwork2.ActionContext;
import junit.framework.TestCase;
import org.apache.struts2.dispatcher.HttpParameters;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;


/**
 * TokenHelperTest
 */
public class TokenHelperTest extends TestCase {

    private Map<String, Object> session;

    public void testTokenSessionNameBuilding() {
        String name = "foo";
        String sessionName = TokenHelper.buildTokenSessionAttributeName(name);
        assertEquals(TokenHelper.TOKEN_NAMESPACE + "." + name, sessionName);
    }

    public void testSetToken() {
        String token = TokenHelper.setToken();
        final String defaultSessionTokenName = TokenHelper.buildTokenSessionAttributeName(TokenHelper.DEFAULT_TOKEN_NAME);
        assertEquals(token, session.get(defaultSessionTokenName));
    }

    public void testSetTokenWithName() {
        String tokenName = "myTestToken";
        String token = TokenHelper.setToken(tokenName);
        final String sessionTokenName = TokenHelper.buildTokenSessionAttributeName(tokenName);
        assertEquals(token, session.get(sessionTokenName));
    }

    public void testSetSessionToken() {
        String tokenName = "myOtherTestToken";
        String token = "foobar";
        TokenHelper.setSessionToken(tokenName, token);
        final String sessionTokenName = TokenHelper.buildTokenSessionAttributeName(tokenName);
        assertEquals(token, session.get(sessionTokenName));
    }

    public void testValidToken() {
        String tokenName = "validTokenTest";
        String token = TokenHelper.setToken(tokenName);
        final String sessionTokenName = TokenHelper.buildTokenSessionAttributeName(tokenName);
        assertEquals(token, session.get(sessionTokenName));

        Map<String, String[]> params = new HashMap<>();
        params.put(TokenHelper.TOKEN_NAME_FIELD, new String[]{tokenName});
        params.put(tokenName, new String[]{token});

        ActionContext.getContext().withParameters(HttpParameters.create(params).build());

        assertTrue(TokenHelper.validToken());
    }

    public void testTokensMatchComparesWholeValue() {
        String sessionToken = TokenHelper.generateGUID();
        String lastCharDiffers = sessionToken.substring(0, sessionToken.length() - 1)
                + (sessionToken.endsWith("0") ? "1" : "0");

        assertTrue(TokenHelper.tokensMatch(sessionToken, sessionToken));
        assertTrue(TokenHelper.tokensMatch(new String(sessionToken), sessionToken));
        assertFalse(TokenHelper.tokensMatch(lastCharDiffers, sessionToken));
        assertFalse(TokenHelper.tokensMatch(sessionToken + "0", sessionToken));
        assertFalse(TokenHelper.tokensMatch(sessionToken.substring(1), sessionToken));
        assertFalse(TokenHelper.tokensMatch("", sessionToken));
    }

    public void testTokensMatchRejectsMissingSessionToken() {
        assertFalse(TokenHelper.tokensMatch("any-token", null));
    }

    public void testRestoreValidatedTokenPutsBackTheValidatedToken() {
        String tokenName = "restoreTokenTest";
        String token = TokenHelper.setToken(tokenName);
        final String sessionTokenName = TokenHelper.buildTokenSessionAttributeName(tokenName);
        withTokenParams(tokenName, token);

        assertTrue(TokenHelper.validToken());
        assertNull(session.get(sessionTokenName));

        TokenHelper.restoreValidatedToken();

        assertEquals(token, session.get(sessionTokenName));
    }

    public void testRestoreValidatedTokenAfterRejectedTokenLeavesSessionUnchanged() {
        String tokenName = "rejectedTokenTest";
        String token = TokenHelper.setToken(tokenName);
        final String sessionTokenName = TokenHelper.buildTokenSessionAttributeName(tokenName);
        Map<String, String[]> params = new HashMap<>();
        params.put(TokenHelper.TOKEN_NAME_FIELD, new String[]{tokenName});
        ActionContext.getContext().withParameters(HttpParameters.create(params).build());

        assertFalse(TokenHelper.validToken());
        TokenHelper.restoreValidatedToken();

        assertEquals(token, session.get(sessionTokenName));
    }

    public void testRestoreValidatedTokenWithoutValidationLeavesSessionUnchanged() {
        String tokenName = "unvalidatedTokenTest";
        withTokenParams(tokenName, "request-supplied");

        TokenHelper.restoreValidatedToken();

        assertTrue(session.isEmpty());
    }

    private void withTokenParams(String tokenName, String token) {
        Map<String, String[]> params = new HashMap<>();
        params.put(TokenHelper.TOKEN_NAME_FIELD, new String[]{tokenName});
        params.put(tokenName, new String[]{token});
        ActionContext.getContext().withParameters(HttpParameters.create(params).build());
    }

    public void testGetTokenDoesNotNpe() {
        String token = TokenHelper.getToken(null);
        assertNull(token);

        String token2 = TokenHelper.getToken("");
        assertNull(token2);
    }

    protected void setUp() throws Exception {
        session = new HashMap<>();
        Map<String, Object> ctxMap = new TreeMap<>();
        ActionContext ctx = ActionContext.of(ctxMap)
            .withSession(session)
            .withParameters(HttpParameters.create().build())
            .bind();
    }

    protected void tearDown() {
        ActionContext.clear();
    }
}

