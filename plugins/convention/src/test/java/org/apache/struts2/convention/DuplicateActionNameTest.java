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

import duplicatename.current.ListAction;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configurator;
import org.apache.logging.log4j.core.config.Property;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.PackageConfig;
import org.apache.struts2.junit.StrutsJUnit4TestCase;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class DuplicateActionNameTest extends StrutsJUnit4TestCase<Object> {

    private final List<String> warnings = new ArrayList<>();
    private final Logger logger = (Logger) LogManager.getLogger(PackageBasedActionConfigBuilder.class);
    private final Level previousLevel = logger.getLevel();
    private final AbstractAppender appender = new AbstractAppender("warnings", null, null, false, Property.EMPTY_ARRAY) {
        @Override
        public void append(LogEvent event) {
            if (event.getLevel() == Level.WARN) {
                warnings.add(event.getMessage().getFormattedMessage());
            }
        }
    };

    @Before
    @Override
    public void setUp() throws Exception {
        Configurator.setLevel(logger.getName(), Level.WARN);
        appender.start();
        logger.addAppender(appender);
        super.setUp();
    }

    @After
    @Override
    public void tearDown() throws Exception {
        super.tearDown();
        logger.removeAppender(appender);
        appender.stop();
        Configurator.setLevel(logger.getName(), previousLevel);
    }

    @Test
    public void duplicateIsLoggedAtStartup() {
        assertEquals(1, warnings.stream().filter(warning -> warning.startsWith("Action [list] in namespace [/orders]")).count());
    }

    @Test
    public void actionOfTheLastPackageByNameIsUsed() {
        assertEquals(ListAction.class.getName(),
                configuration.getRuntimeConfiguration().getActionConfig("/orders", "list").getClassName());
    }

    @Test
    public void duplicateIsDescribedWithAllClassesAndTheUsedOne() {
        assertEquals(
                List.of("Action [list] in namespace [/orders] is declared by [app.A, app.B, app.C]."
                        + " [app.C] is used, its package name sorts last."),
                PackageBasedActionConfigBuilder.describeDuplicateActions(List.of(
                        packageWithListAction("a", "/orders", "app.A"),
                        packageWithListAction("b", "/orders", "app.B"),
                        packageWithListAction("c", "/orders", "app.C"))));
    }

    @Test
    public void sameNameInDifferentNamespacesIsNoDuplicate() {
        assertEquals(List.of(), PackageBasedActionConfigBuilder.describeDuplicateActions(List.of(
                packageWithListAction("a", "/orders", "app.A"),
                packageWithListAction("b", "/invoices", "app.B"))));
    }

    private static PackageConfig packageWithListAction(String name, String namespace, String className) {
        return new PackageConfig.Builder(name)
                .namespace(namespace)
                .addActionConfig("list", new ActionConfig.Builder(name, "list", className).build())
                .build();
    }

    @Override
    protected String getConfigPath() {
        return "struts-plugin.xml,struts-convention-duplicate-action-names.xml";
    }
}
