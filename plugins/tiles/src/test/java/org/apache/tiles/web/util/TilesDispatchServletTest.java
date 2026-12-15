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
package org.apache.tiles.web.util;

import jakarta.servlet.RequestDispatcher;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.Assert.assertEquals;

public class TilesDispatchServletTest {

    @Test
    public void testDefinitionIncludesPathInfoUnderPrefixMapping() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/tiles");
        request.setPathInfo("/main.tiles");

        assertEquals("tiles/main", new TilesDispatchServlet().getDefinitionName(request));
    }

    @Test
    public void testDefinitionUsesFullPathUnderDefaultMapping() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("");
        request.setPathInfo("/main.tiles");

        assertEquals("main", new TilesDispatchServlet().getDefinitionName(request));
    }

    @Test
    public void testDefinitionUnchangedUnderExtensionMapping() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/main.tiles");

        assertEquals("main", new TilesDispatchServlet().getDefinitionName(request));
    }

    @Test
    public void testDefinitionUsesIncludedPath() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/original");
        request.setAttribute(RequestDispatcher.INCLUDE_SERVLET_PATH, "/inc/main.tiles");

        assertEquals("inc/main", new TilesDispatchServlet().getDefinitionName(request));
    }
}
