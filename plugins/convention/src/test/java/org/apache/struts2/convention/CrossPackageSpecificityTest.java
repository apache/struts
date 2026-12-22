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
package org.apache.struts2.convention;

import org.apache.struts2.ActionSupport;
import org.apache.struts2.dispatcher.mapper.ActionMapping;
import org.apache.struts2.junit.StrutsJUnit4TestCase;
import org.junit.Test;
import specificity.alpha.EditAction;
import specificity.beta.ColumnsAction;
import specificity.beta.NestedEditAction;
import specificity.beta.SlugAction;

import static org.junit.Assert.assertEquals;

public class CrossPackageSpecificityTest extends StrutsJUnit4TestCase<Object> {

    @Test
    public void literalSegmentBeatsVariable() {
        assertEquals(EditAction.class.getName(), route("/dataset/5/edit.action"));
    }

    @Test
    public void generalPatternStillReachable() {
        assertEquals(SlugAction.class.getName(), route("/dataset/5/foo.action"));
    }

    @Test
    public void ticketExampleReachesColumns() {
        assertEquals(ColumnsAction.class.getName(), route("/dataset/columns/5.action"));
    }

    @Test
    public void nestedLiteralSegmentBeatsVariable() {
        assertEquals(NestedEditAction.class.getName(), route("/dataset/5/a/edit.action"));
    }

    @Test
    public void xmlPatternIsMatchedFirst() {
        assertEquals(ActionSupport.class.getName(), route("/xml/5/edit.action"));
    }

    private String route(String uri) {
        ActionMapping mapping = getActionMapping(uri);
        return configuration.getRuntimeConfiguration()
                .getActionConfig(mapping.getNamespace(), mapping.getName())
                .getClassName();
    }

    @Override
    protected String getConfigPath() {
        return "struts-plugin.xml,struts-convention-cross-package-specificity.xml";
    }
}
