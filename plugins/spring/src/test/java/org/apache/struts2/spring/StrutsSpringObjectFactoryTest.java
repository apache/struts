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

import org.apache.struts2.ActionContext;
import org.apache.struts2.FileManagerFactory;
import org.apache.struts2.inject.Container;
import org.apache.struts2.util.fs.DefaultFileManager;
import junit.framework.TestCase;
import org.easymock.EasyMock;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.context.ConfigurableWebApplicationContext;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.XmlWebApplicationContext;

import jakarta.servlet.ServletContext;
import java.io.File;
import java.nio.file.Files;

/**
 * Unit test for {@link StrutsSpringObjectFactory}.
 *
 */
public class StrutsSpringObjectFactoryTest extends TestCase {

    public void testNoSpringContext() throws Exception {
        // to cover situations where there will be logged an error
        Container container = EasyMock.createNiceMock(Container.class);
        EasyMock.replay(container);

        StrutsSpringObjectFactory fac = new StrutsSpringObjectFactory(null, null, null, null, new MockServletContext(), null, container);

        assertEquals(AutowireCapableBeanFactory.AUTOWIRE_BY_NAME, fac.getAutowireStrategy());
    }

    public void testWithSpringContext() throws Exception {
        Container container = EasyMock.createNiceMock(Container.class);
        EasyMock.replay(container);

        ConfigurableWebApplicationContext ac = new XmlWebApplicationContext();
        ServletContext msc = new MockServletContext();
        msc.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, ac);
        ac.setServletContext(msc);
        ac.setConfigLocations("org/apache/struts2/spring/emptyContext-spring.xml");
        ac.refresh();
        StrutsSpringObjectFactory fac = new StrutsSpringObjectFactory("constructor", null, null, null, msc, null, container);

        assertEquals(AutowireCapableBeanFactory.AUTOWIRE_CONSTRUCTOR, fac.getAutowireStrategy());
    }

    public void testClassReloadingKeepsTheContextActive() throws Exception {
        File watchDir = Files.createTempDirectory("struts-class-reloading").toFile();
        ClassReloadingXMLWebApplicationContext ac = new ClassReloadingXMLWebApplicationContext();
        try {
            StrutsSpringObjectFactory fac = createWithClassReloading(ac, "true", watchDir.getAbsolutePath());

            assertTrue("the reloading context must stay active", ac.isActive());
            assertNotNull(ac.getReloadingClassLoader());
            assertSame(ac, fac.appContext);
            assertNotNull(fac.autoWiringFactory);
        } finally {
            ac.close();
            ActionContext.clear();
            Files.deleteIfExists(watchDir.toPath());
        }
    }

    public void testClassReloadingIsSkippedWithoutDevMode() throws Exception {
        File watchDir = Files.createTempDirectory("struts-class-reloading").toFile();
        ClassReloadingXMLWebApplicationContext ac = new ClassReloadingXMLWebApplicationContext();
        try {
            createWithClassReloading(ac, "false", watchDir.getAbsolutePath());

            assertTrue(ac.isActive());
            assertNull(ac.getReloadingClassLoader());
        } finally {
            ac.close();
            ActionContext.clear();
            Files.deleteIfExists(watchDir.toPath());
        }
    }

    public void testClassReloadingIsSkippedWithoutWatchList() throws Exception {
        ClassReloadingXMLWebApplicationContext ac = new ClassReloadingXMLWebApplicationContext();
        try {
            createWithClassReloading(ac, "true", "");

            assertTrue(ac.isActive());
            assertNull(ac.getReloadingClassLoader());
        } finally {
            ac.close();
            ActionContext.clear();
        }
    }

    private static StrutsSpringObjectFactory createWithClassReloading(ClassReloadingXMLWebApplicationContext ac,
                                                                      String devMode, String watchList) {
        ServletContext msc = new MockServletContext();
        msc.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, ac);
        ac.setServletContext(msc);
        ac.setConfigLocations("org/apache/struts2/spring/emptyContext-spring.xml");
        ac.refresh();

        FileManagerFactory fileManagerFactory = EasyMock.createNiceMock(FileManagerFactory.class);
        EasyMock.expect(fileManagerFactory.getFileManager()).andReturn(new DefaultFileManager()).anyTimes();
        Container container = EasyMock.createNiceMock(Container.class);
        EasyMock.expect(container.getInstance(String.class,
                SpringConstants.STRUTS_OBJECTFACTORY_SPRING_CLASS_RELOADING_WATCH_LIST)).andReturn(watchList).anyTimes();
        EasyMock.expect(container.getInstance(FileManagerFactory.class)).andReturn(fileManagerFactory).anyTimes();
        EasyMock.replay(fileManagerFactory, container);
        ActionContext.of().withContainer(container).bind();

        return new StrutsSpringObjectFactory(null, null, null, null, msc, devMode, container);
    }

}
