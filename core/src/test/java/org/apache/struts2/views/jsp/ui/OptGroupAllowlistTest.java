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
package org.apache.struts2.views.jsp.ui;

import org.apache.struts2.StrutsConstants;
import org.apache.struts2.dispatcher.Dispatcher;
import org.apache.struts2.ognl.ThreadAllowlist;
import org.apache.struts2.views.jsp.AbstractUITagTest;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The optgroup tag with {@code struts.allowlist.enable=true}, the shipped default (WW-5890).
 * <p>
 * The select tag here iterates a list of strings, so nothing before the optgroup allowlists a Map entry class for
 * the thread; the optgroup has to do that itself.
 */
public class OptGroupAllowlistTest extends AbstractUITagTest {

    @Override
    protected Dispatcher initDispatcher(Map<String, String> params) {
        Map<String, String> withAllowlist = params == null ? new HashMap<>() : new HashMap<>(params);
        withAllowlist.put(StrutsConstants.STRUTS_ALLOWLIST_ENABLE, "true");
        return super.initDispatcher(withAllowlist);
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        threadAllowlist().clearAllowlist();
    }

    @Override
    protected void tearDown() throws Exception {
        threadAllowlist().clearAllowlist();
        super.tearDown();
    }

    public void testHashMapList() throws Exception {
        assertRendersMap(new HashMap<>());
    }

    public void testLinkedHashMapList() throws Exception {
        assertRendersMap(new LinkedHashMap<>());
    }

    public void testTreeMapList() throws Exception {
        assertRendersMap(new TreeMap<>());
    }

    public void testOgnlMapLiteralList() throws Exception {
        renderSelectWithOptGroup("%{#{'AAA':'aaa','BBB':'bbb','CCC':'ccc'}}");

        String output = normalize(writer.toString());
        assertTrue(output, output.contains("<optionvalue=\"AAA\">aaa</option>"));
        assertTrue(output, output.contains("<optionvalue=\"BBB\">bbb</option>"));
        assertTrue(output, output.contains("<optionvalue=\"CCC\">ccc</option>"));
    }

    public void testOnlyElementClassesAreAllowlisted() throws Exception {
        renderSelectWithOptGroup("%{#{'AAA':'aaa'}}");

        assertTrue(threadAllowlist().getAllowlist().contains(Map.Entry.class));
        assertFalse(threadAllowlist().getAllowlist().contains(Map.class));
    }

    // normalize(..) drops all whitespace, so <option value="AAA">aaa</option> reads as below
    private void assertRendersMap(Map<String, String> map) throws Exception {
        map.put("AAA", "aaa");
        map.put("BBB", "bbb");
        stack.getContext().put("groupMap", map);

        renderSelectWithOptGroup("#groupMap");

        String output = normalize(writer.toString());
        assertTrue(output, output.contains("<optionvalue=\"AAA\">aaa</option>"));
        assertTrue(output, output.contains("<optionvalue=\"BBB\">bbb</option>"));
    }

    private void renderSelectWithOptGroup(String optGroupList) throws Exception {
        stack.getContext().put("selectList", List.of("ONE", "TWO"));

        SelectTag selectTag = new SelectTag();
        selectTag.setName("mySelection");
        selectTag.setLabel("My Selection");
        selectTag.setList("#selectList");

        OptGroupTag optGroupTag = new OptGroupTag();
        optGroupTag.setLabel("My Label");
        optGroupTag.setList(optGroupList);

        selectTag.setPageContext(pageContext);
        selectTag.doStartTag();
        optGroupTag.setPageContext(pageContext);
        optGroupTag.doStartTag();
        optGroupTag.doEndTag();
        selectTag.doEndTag();
    }

    private ThreadAllowlist threadAllowlist() {
        return container.getInstance(ThreadAllowlist.class);
    }
}
