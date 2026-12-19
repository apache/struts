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
package org.apache.struts2.components.template;

import java.io.File;
import java.net.URL;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReferenceArray;

import junit.framework.TestCase;
import org.apache.struts2.ActionContext;

import static org.junit.Assert.assertThrows;

/**
 * Test case for BaseTemplateEngine
 */
public class BaseTemplateEngineTest extends TestCase {

public void testGetThemePropsThroughFileSystem() throws Exception {

        URL dummyResourceUrl = getClass().getResource("dummy.properties");
        File dummyResourceFile = new File(dummyResourceUrl.getFile().replaceAll("%20", " "));
        String themePropertiesDir = dummyResourceFile.getParent();

        System.out.println("dummy resource url="+dummyResourceUrl);
        System.out.println("resource file="+dummyResourceFile);
        System.out.println("theme properties dir="+themePropertiesDir);

        assertTrue(dummyResourceFile.exists());
        assertNotNull(themePropertiesDir);

        Template template = new Template(themePropertiesDir, "theme1", "template1");

        TemplateEngine templateEngine = new InnerBaseTemplateEngine("themeThroughFileSystem.properties");
        Map propertiesMap = templateEngine.getThemeProps(template);

        assertNotNull(propertiesMap);
        assertTrue(propertiesMap.size() > 0);

    }

    public void testGetThemePropsThroughClasspath() throws Exception {

        Template template = new Template("org/apache/struts2/components/template", "theme1", "template2");
        TemplateEngine templateEngine = new InnerBaseTemplateEngine("themeThroughClassPath.properties");
        Map propertiesMap = templateEngine.getThemeProps(template);

        assertNotNull(propertiesMap);
        assertTrue(propertiesMap.size() > 0);
    }

    public void testConcurrentGetThemePropsLoadsOnce() throws Exception {
        AtomicInteger loadCount = new AtomicInteger();
        CountDownLatch loadStarted = new CountDownLatch(1);
        CountDownLatch releaseLoad = new CountDownLatch(1);

        TemplateEngine templateEngine = new BaseTemplateEngine() {
            @Override
            protected String getSuffix() {
                return "ftl";
            }

            @Override
            public void renderTemplate(TemplateRenderingContext templateContext) {
            }

            @Override
            protected String getThemePropertiesFileName() {
                if (loadCount.incrementAndGet() == 1) {
                    loadStarted.countDown();
                    try {
                        releaseLoad.await(10, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
                return "themeThroughClassPath.properties";
            }
        };

        Template template = new Template("org/apache/struts2/components/template", "theme1", "template2");
        int threadCount = 4;
        AtomicReferenceArray<Map> results = new AtomicReferenceArray<>(threadCount);
        AtomicReferenceArray<Throwable> errors = new AtomicReferenceArray<>(threadCount);
        Thread[] threads = new Thread[threadCount];

        try {
            for (int i = 0; i < threadCount; i++) {
                final int index = i;
                threads[i] = new Thread(() -> {
                    try {
                        results.set(index, templateEngine.getThemeProps(template));
                    } catch (Throwable t) {
                        errors.set(index, t);
                    }
                });
            }

            threads[0].start();
            assertTrue("First caller should enter theme properties load", loadStarted.await(10, TimeUnit.SECONDS));

            for (int i = 1; i < threadCount; i++) {
                threads[i].start();
            }

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            for (int i = 1; i < threadCount; i++) {
                while (threads[i].getState() != Thread.State.BLOCKED && System.nanoTime() < deadline) {
                    Thread.yield();
                }
                assertEquals("Concurrent caller should block on cache lock after cache miss",
                        Thread.State.BLOCKED, threads[i].getState());
            }
        } finally {
            releaseLoad.countDown();
        }

        for (Thread thread : threads) {
            thread.join(10_000);
            assertFalse("Worker thread should have completed", thread.isAlive());
        }

        for (int i = 0; i < threadCount; i++) {
            assertNull("Unexpected worker failure", errors.get(i));
            assertNotNull("Expected cached theme properties map", results.get(i));
        }

        assertEquals("Theme properties should be loaded once despite concurrent cache misses", 1, loadCount.get());
        for (int i = 1; i < threadCount; i++) {
            assertSame("All concurrent callers should observe the same cached map", results.get(0), results.get(i));
        }
        assertEquals("xhtml", results.get(0).get("parent"));
    }

    @SuppressWarnings("unchecked")
    public void testGetThemePropsReturnsUnmodifiableMap() {
        Template template = new Template("org/apache/struts2/components/template", "theme1", "template2");
        TemplateEngine templateEngine = new InnerBaseTemplateEngine("themeThroughClassPath.properties");

        Map propertiesMap = templateEngine.getThemeProps(template);

        assertEquals("xhtml", propertiesMap.get("parent"));
        assertThrows(UnsupportedOperationException.class, () -> propertiesMap.put("parent", "mutated"));
        assertThrows(UnsupportedOperationException.class, propertiesMap::clear);
        assertEquals("xhtml", templateEngine.getThemeProps(template).get("parent"));
    }

    @SuppressWarnings("unchecked")
    public void testGetThemePropsCachesEmptyUnmodifiableMapWhenMissing() {
        AtomicInteger loadCount = new AtomicInteger();
        TemplateEngine templateEngine = new BaseTemplateEngine() {
            @Override
            protected String getSuffix() {
                return "ftl";
            }

            @Override
            public void renderTemplate(TemplateRenderingContext templateContext) {
            }

            @Override
            protected String getThemePropertiesFileName() {
                loadCount.incrementAndGet();
                return "nonexistent-theme.properties";
            }
        };

        Template template = new Template("org/apache/struts2/components/template", "missingTheme", "template2");
        ActionContext.of().bind();
        try {
            Map first = templateEngine.getThemeProps(template);
            Map second = templateEngine.getThemeProps(template);

            assertTrue(first.isEmpty());
            assertSame(first, second);
            assertEquals(1, loadCount.get());
            assertThrows(UnsupportedOperationException.class, () -> first.put("parent", "injected"));
        } finally {
            ActionContext.clear();
        }
    }

    public class InnerBaseTemplateEngine extends BaseTemplateEngine {

        private String themePropertiesFileName;

        public InnerBaseTemplateEngine(String themePropertiesFileName) {
            this.themePropertiesFileName = themePropertiesFileName;
        }

        protected String getSuffix() {
            return "ftl";
        }

        public void renderTemplate(TemplateRenderingContext templateContext) throws Exception {
        }

        protected String getThemePropertiesFileName() {
            return this.themePropertiesFileName;
        }
    }
}
