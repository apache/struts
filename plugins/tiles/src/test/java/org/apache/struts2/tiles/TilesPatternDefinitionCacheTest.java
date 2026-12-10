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
package org.apache.struts2.tiles;

import org.apache.tiles.api.Definition;
import org.apache.tiles.core.definition.dao.CachingLocaleUrlDefinitionDAO;
import org.apache.tiles.core.definition.dao.ResolvingLocaleUrlDefinitionDAO;
import org.apache.tiles.core.definition.digester.DigesterDefinitionsReader;
import org.apache.tiles.core.definition.pattern.PatternDefinitionResolver;
import org.apache.tiles.request.ApplicationContext;
import org.apache.tiles.request.ApplicationResource;
import org.apache.tiles.request.locale.PostfixedApplicationResource;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Verifies per-locale pattern-resolution cache bounds and concurrent DAO behavior
 * using the {@link StrutsTilesContainerFactory#createPatternDefinitionResolver(Class)}
 * resolver installed by the Struts Tiles plugin.
 */
public class TilesPatternDefinitionCacheTest {

    private static final String XML_HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\" ?>\n"
        + "<!DOCTYPE tiles-definitions PUBLIC "
        + "\"-//Apache Software Foundation//DTD Tiles Configuration 3.0//EN\" "
        + "\"http://tiles.apache.org/dtds/tiles-config_3_0.dtd\">\n";

    private static final String BASE_DEFINITIONS_XML = XML_HEADER
        + "<tiles-definitions>\n"
        + "  <definition name=\"static.home\" template=\"/home.jsp\">\n"
        + "    <put-attribute name=\"title\" value=\"Home\"/>\n"
        + "    <put-attribute name=\"layout\" value=\"main\"/>\n"
        + "  </definition>\n"
        + "  <definition name=\"static.child\" extends=\"static.home\">\n"
        + "    <put-attribute name=\"title\" value=\"Child\"/>\n"
        + "  </definition>\n"
        + "  <definition name=\"plain.page.*\" template=\"/plain/{1}.jsp\"/>\n"
        + "  <definition name=\"WILDCARD:page.*\" template=\"/pages/{1}.jsp\">\n"
        + "    <put-attribute name=\"section\" value=\"{1}\"/>\n"
        + "  </definition>\n"
        + "  <definition name=\"WILDCARD:ext.*\" extends=\"page.{1}\">\n"
        + "    <put-attribute name=\"title\" value=\"Extended {1}\"/>\n"
        + "  </definition>\n"
        + "  <definition name=\"REGEXP:item\\.([0-9]+)\" template=\"/items/{1}.jsp\">\n"
        + "    <put-attribute name=\"itemId\" value=\"{1}\"/>\n"
        + "  </definition>\n"
        + "</tiles-definitions>\n";

    private static final int STATIC_DEFINITION_COUNT = 3;

    @Test
    public void defaultLimitBoundsWildcardResolvedDefinitionsAndIgnoresUnprefixedNames() {
        InMemoryApplicationContext ctx = new InMemoryApplicationContext();
        InMemoryResource base = ctx.putResource("/WEB-INF/tiles.xml", BASE_DEFINITIONS_XML, 100L);
        ResolvingLocaleUrlDefinitionDAO dao = createDao(ctx, base);

        assertNull("Unprefixed wildcard-like definition must not resolve as a pattern",
            dao.getDefinition("plain.page.foo", Locale.US));
        assertNotNull("Literal unprefixed definition remains accessible as a static entry",
            dao.getDefinition("plain.page.*", Locale.US));
        assertEquals(STATIC_DEFINITION_COUNT, dao.getDefinitions(Locale.US).size());

        int total = CachingLocaleUrlDefinitionDAO.DEFAULT_MAX_CACHED_DEFINITIONS_PER_LOCALE + 200;
        for (int i = 0; i < total; i++) {
            Definition def = dao.getDefinition("page." + i, Locale.US);
            assertNotNull(def);
            assertEquals("/pages/" + i + ".jsp", def.getTemplateAttribute().getValue());
        }

        Map<String, Definition> cached = dao.getDefinitions(Locale.US);
        assertEquals(STATIC_DEFINITION_COUNT + CachingLocaleUrlDefinitionDAO.DEFAULT_MAX_CACHED_DEFINITIONS_PER_LOCALE,
            cached.size());
        assertNotNull(cached.get("static.home"));
        assertNotNull(cached.get("static.child"));
        assertNotNull(cached.get("plain.page.*"));
    }

    @Test
    public void customLimitEvictsOldestWildcardDefinitionsAndReResolvesOnDemand() {
        InMemoryApplicationContext ctx = new InMemoryApplicationContext();
        InMemoryResource base = ctx.putResource("/WEB-INF/tiles.xml", BASE_DEFINITIONS_XML, 100L);
        ResolvingLocaleUrlDefinitionDAO dao = createDao(ctx, base);
        dao.setMaxCachedDefinitionsPerLocale(3);

        for (int i = 0; i < 5; i++) {
            Definition def = dao.getDefinition("page." + i, Locale.US);
            assertNotNull(def);
            assertEquals("/pages/" + i + ".jsp", def.getTemplateAttribute().getValue());
        }

        Map<String, Definition> cached = dao.getDefinitions(Locale.US);
        assertEquals(STATIC_DEFINITION_COUNT + 3, cached.size());
        assertNull("Oldest resolved entry should have been evicted", cached.get("page.0"));
        assertNull("Second oldest resolved entry should have been evicted", cached.get("page.1"));
        assertNotNull(cached.get("page.2"));
        assertNotNull(cached.get("page.3"));
        assertNotNull(cached.get("page.4"));
        assertNotNull("Static definition must never be evicted", cached.get("static.home"));
        assertNotNull("Static extending definition must never be evicted", cached.get("static.child"));

        Definition reResolved = dao.getDefinition("page.0", Locale.US);
        assertNotNull("Evicted entry must be re-resolved on demand", reResolved);
        assertEquals("/pages/0.jsp", reResolved.getTemplateAttribute().getValue());
        assertEquals(STATIC_DEFINITION_COUNT + 3, cached.size());
        assertNull("Re-resolving page.0 should evict page.2", cached.get("page.2"));
        assertNotNull(cached.get("page.0"));
    }

    @Test
    public void nonPositiveLimitClampsToOneAndSupportsPatternInheritance() {
        InMemoryApplicationContext ctx = new InMemoryApplicationContext();
        InMemoryResource base = ctx.putResource("/WEB-INF/tiles.xml", BASE_DEFINITIONS_XML, 100L);
        ResolvingLocaleUrlDefinitionDAO dao = createDao(ctx, base);

        dao.setMaxCachedDefinitionsPerLocale(0);
        assertNotNull(dao.getDefinition("page.one", Locale.US));
        assertNotNull(dao.getDefinition("page.two", Locale.US));
        assertEquals(STATIC_DEFINITION_COUNT + 1, dao.getDefinitions(Locale.US).size());
        assertNull(dao.getDefinitions(Locale.US).get("page.one"));

        dao.setMaxCachedDefinitionsPerLocale(-5);
        Definition extended = dao.getDefinition("ext.alpha", Locale.US);
        assertNotNull(extended);
        assertEquals("/pages/alpha.jsp", extended.getTemplateAttribute().getValue());
        assertEquals("alpha", extended.getAttribute("section").getValue());
        assertEquals("Extended alpha", extended.getAttribute("title").getValue());
        assertEquals(STATIC_DEFINITION_COUNT + 1, dao.getDefinitions(Locale.US).size());
    }

    @Test
    public void loweringLimitAfterLoadTrimsOnNextPatternResolution() {
        InMemoryApplicationContext ctx = new InMemoryApplicationContext();
        InMemoryResource base = ctx.putResource("/WEB-INF/tiles.xml", BASE_DEFINITIONS_XML, 100L);
        ResolvingLocaleUrlDefinitionDAO dao = createDao(ctx, base);
        dao.setMaxCachedDefinitionsPerLocale(5);

        for (int i = 0; i < 5; i++) {
            assertNotNull(dao.getDefinition("page." + i, Locale.US));
        }
        assertEquals(STATIC_DEFINITION_COUNT + 5, dao.getDefinitions(Locale.US).size());

        dao.setMaxCachedDefinitionsPerLocale(2);
        assertNotNull(dao.getDefinition("page.5", Locale.US));

        Map<String, Definition> cached = dao.getDefinitions(Locale.US);
        assertEquals(STATIC_DEFINITION_COUNT + 2, cached.size());
        assertNotNull(cached.get("page.4"));
        assertNotNull(cached.get("page.5"));
        assertNull(cached.get("page.3"));
    }

    @Test
    public void regexpResolvedDefinitionsAreBoundedAndReResolvedOnDemand() {
        InMemoryApplicationContext ctx = new InMemoryApplicationContext();
        InMemoryResource base = ctx.putResource("/WEB-INF/tiles.xml", BASE_DEFINITIONS_XML, 100L);
        ResolvingLocaleUrlDefinitionDAO dao = createDao(ctx, base);
        dao.setMaxCachedDefinitionsPerLocale(4);

        assertNull(dao.getDefinition("item.notanumber", Locale.US));
        for (int i = 0; i < 10; i++) {
            Definition def = dao.getDefinition("item." + i, Locale.US);
            assertNotNull(def);
            assertEquals("/items/" + i + ".jsp", def.getTemplateAttribute().getValue());
            assertEquals(String.valueOf(i), def.getAttribute("itemId").getValue());
        }

        Map<String, Definition> cached = dao.getDefinitions(Locale.US);
        assertEquals(STATIC_DEFINITION_COUNT + 4, cached.size());
        assertNull(cached.get("item.0"));
        assertNotNull(cached.get("item.9"));

        Definition reResolved = dao.getDefinition("item.0", Locale.US);
        assertNotNull(reResolved);
        assertEquals("/items/0.jsp", reResolved.getTemplateAttribute().getValue());
        assertEquals(STATIC_DEFINITION_COUNT + 4, cached.size());
    }

    @Test
    public void concurrentLocaleEvictionAndPatternResolutionWithDefaultCheckRefresh() throws Exception {
        InMemoryApplicationContext ctx = new InMemoryApplicationContext();
        InMemoryResource base = ctx.putResource("/WEB-INF/tiles.xml", BASE_DEFINITIONS_XML, 100L);
        ResolvingLocaleUrlDefinitionDAO dao = createDao(ctx, base);
        dao.setMaxCachedLocales(4);
        dao.setMaxCachedDefinitionsPerLocale(16);

        runConcurrentReads(dao, 8, 400);
    }

    @Test
    public void staticDefinitionsAndMapIterationSurviveConcurrentPatternInsertions() throws Exception {
        InMemoryApplicationContext ctx = new InMemoryApplicationContext();
        InMemoryResource base = ctx.putResource("/WEB-INF/tiles.xml", BASE_DEFINITIONS_XML, 100L);
        ResolvingLocaleUrlDefinitionDAO dao = createDao(ctx, base);
        Map<String, Definition> definitions = dao.getDefinitions(Locale.US);
        Iterator<Map.Entry<String, Definition>> iterator = definitions.entrySet().iterator();
        CountDownLatch firstInsertion = new CountDownLatch(1);
        AtomicBoolean writing = new AtomicBoolean(true);
        AtomicInteger writersRemaining = new AtomicInteger(2);
        List<Throwable> errors = new CopyOnWriteArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            List<Future<?>> readers = new ArrayList<>();
            for (int t = 0; t < 4; t++) {
                readers.add(pool.submit(() -> {
                    try {
                        while (writing.get()) {
                            Definition definition = dao.getDefinition("static.home", Locale.US);
                            if (definition == null || !"/home.jsp".equals(definition.getTemplateAttribute().getValue())) {
                                throw new AssertionError("Static definition disappeared during pattern insertion");
                            }
                            for (Map.Entry<String, Definition> entry : definitions.entrySet()) {
                                if (entry.getKey() == null || entry.getValue() == null) {
                                    throw new AssertionError("Invalid concurrent definitions entry");
                                }
                            }
                        }
                    } catch (Throwable ex) {
                        errors.add(ex);
                    }
                }));
            }
            List<Future<?>> writers = new ArrayList<>();
            for (int t = 0; t < 2; t++) {
                final int writerId = t;
                writers.add(pool.submit(() -> {
                    try {
                        for (int i = 0; i < 5000; i++) {
                            int nameIndex = writerId * 5000 + i;
                            if (dao.getDefinition("page." + nameIndex, Locale.US) == null) {
                                throw new AssertionError("Pattern definition missing: " + nameIndex);
                            }
                            if (i == 0) {
                                firstInsertion.countDown();
                            }
                        }
                    } catch (Throwable ex) {
                        errors.add(ex);
                    } finally {
                        if (writersRemaining.decrementAndGet() == 0) {
                            writing.set(false);
                        }
                        firstInsertion.countDown();
                    }
                }));
            }
            assertTrue("No pattern definition was inserted", firstInsertion.await(5, TimeUnit.SECONDS));
            assertNotNull("Static definition disappeared after a pattern insertion",
                dao.getDefinition("static.home", Locale.US));
            while (iterator.hasNext()) {
                iterator.next();
            }
            for (Future<?> writer : writers) {
                writer.get(30, TimeUnit.SECONDS);
            }
            for (Future<?> reader : readers) {
                reader.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertTrue("Concurrent static reads or map iteration failed: " + errors, errors.isEmpty());
        assertNotNull(definitions.get("static.home"));
    }

    @Test
    public void checkRefreshReloadsModifiedResourceClearsAllPatternPathsAndHandlesConcurrency() throws Exception {
        InMemoryApplicationContext ctx = new InMemoryApplicationContext();
        InMemoryResource base = ctx.putResource("/WEB-INF/tiles.xml", BASE_DEFINITIONS_XML, 100L);
        String frenchXml = XML_HEADER
            + "<tiles-definitions>\n"
            + "  <definition name=\"WILDCARD:page.*\" template=\"/fr/v1/{1}.jsp\"/>\n"
            + "</tiles-definitions>\n";
        InMemoryResource french = ctx.putResource("/WEB-INF/tiles_fr.xml", frenchXml, 100L);
        ctx.bindLocaleResource(Locale.FRENCH, french);

        StrutsTilesContainerFactory factory = new StrutsTilesContainerFactory();
        PatternDefinitionResolver<Locale> delegate = factory.createPatternDefinitionResolver(Locale.class);
        List<Locale> removedLocales = new CopyOnWriteArrayList<>();
        AtomicInteger baseReads = new AtomicInteger();
        base.readCounter = baseReads;

        ResolvingLocaleUrlDefinitionDAO dao = new ResolvingLocaleUrlDefinitionDAO(ctx);
        dao.setPatternDefinitionResolver(new PatternDefinitionResolver<>() {
            @Override
            public Definition resolveDefinition(String name, Locale customizationKey) {
                return delegate.resolveDefinition(name, customizationKey);
            }

            @Override
            public Map<String, Definition> storeDefinitionPatterns(Map<String, Definition> localeDefsMap,
                                                                   Locale customizationKey) {
                return delegate.storeDefinitionPatterns(localeDefsMap, customizationKey);
            }

            @Override
            public void clearPatternPaths(Locale customizationKey) {
                delegate.clearPatternPaths(customizationKey);
            }

            @Override
            public void removePatternPaths(Locale customizationKey) {
                removedLocales.add(customizationKey);
                delegate.removePatternPaths(customizationKey);
            }
        });
        dao.setReader(new DigesterDefinitionsReader());
        dao.setSources(List.of(base));
        dao.setCheckRefresh(true);

        assertEquals("/pages/a.jsp", dao.getDefinition("page.a", Locale.US).getTemplateAttribute().getValue());
        assertEquals("/fr/v1/a.jsp", dao.getDefinition("page.a", Locale.FRENCH).getTemplateAttribute().getValue());

        french.update(XML_HEADER
            + "<tiles-definitions>\n"
            + "  <definition name=\"WILDCARD:page.*\" template=\"/fr/v2/{1}.jsp\"/>\n"
            + "</tiles-definitions>\n", 200L);

        assertTrue(dao.refreshRequired());
        int readsBeforeUsRefresh = baseReads.get();
        assertEquals("/pages/a.jsp", dao.getDefinition("page.a", Locale.US).getTemplateAttribute().getValue());
        assertTrue("All cached locales must have their pattern paths removed on refresh",
            removedLocales.containsAll(List.of(Locale.US, Locale.FRENCH)));
        assertFalse("Clearing stale lastModifiedDates must prevent repeated reloads for other locales",
            dao.refreshRequired());
        int readsAfterUsRefresh = baseReads.get();
        assertTrue(readsAfterUsRefresh > readsBeforeUsRefresh);
        assertEquals("/pages/b.jsp", dao.getDefinition("page.b", Locale.US).getTemplateAttribute().getValue());
        assertEquals("Subsequent reads for Locale.US must not trigger another reload",
            readsAfterUsRefresh, baseReads.get());

        assertEquals("/fr/v2/a.jsp", dao.getDefinition("page.a", Locale.FRENCH).getTemplateAttribute().getValue());

        dao.setMaxCachedLocales(4);
        dao.setMaxCachedDefinitionsPerLocale(16);
        runConcurrentReads(dao, 8, 250);
    }

    private static ResolvingLocaleUrlDefinitionDAO createDao(InMemoryApplicationContext ctx, ApplicationResource base) {
        StrutsTilesContainerFactory factory = new StrutsTilesContainerFactory();
        ResolvingLocaleUrlDefinitionDAO dao = new ResolvingLocaleUrlDefinitionDAO(ctx);
        dao.setPatternDefinitionResolver(factory.createPatternDefinitionResolver(Locale.class));
        dao.setReader(new DigesterDefinitionsReader());
        dao.setSources(List.of(base));
        return dao;
    }

    private static void runConcurrentReads(ResolvingLocaleUrlDefinitionDAO dao, int threads, int iterations)
        throws Exception {
        Locale[] locales = new Locale[16];
        for (int i = 0; i < locales.length; i++) {
            locales[i] = Locale.forLanguageTag("en-" + String.format("%03d", i + 100));
        }

        CyclicBarrier barrier = new CyclicBarrier(threads);
        List<Throwable> errors = new CopyOnWriteArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                final int tid = t;
                futures.add(pool.submit(() -> {
                    try {
                        barrier.await(5, TimeUnit.SECONDS);
                        for (int i = 0; i < iterations; i++) {
                            Locale loc = locales[(tid * 7 + i) % locales.length];
                            Definition wildcardDef = dao.getDefinition("page." + (i % 40), loc);
                            if (wildcardDef == null || !("/pages/" + (i % 40) + ".jsp")
                                .equals(wildcardDef.getTemplateAttribute().getValue())) {
                                errors.add(new AssertionError("Unexpected wildcard definition for " + loc));
                                return;
                            }
                            Definition regexpDef = dao.getDefinition("item." + (i % 40), loc);
                            if (regexpDef == null || !("/items/" + (i % 40) + ".jsp")
                                .equals(regexpDef.getTemplateAttribute().getValue())) {
                                errors.add(new AssertionError("Unexpected regexp definition for " + loc));
                                return;
                            }
                            Definition child = dao.getDefinition("static.child", loc);
                            if (child == null || child.getAttribute("layout") == null
                                || !"main".equals(child.getAttribute("layout").getValue())) {
                                errors.add(new AssertionError("Unresolved static inheritance observed for " + loc));
                                return;
                            }
                        }
                    } catch (Throwable ex) {
                        errors.add(ex);
                    }
                }));
            }
            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertTrue("Concurrent DAO access failed with " + errors.size() + " errors; first: "
            + (errors.isEmpty() ? "none" : errors.get(0)), errors.isEmpty());
    }

    private static final class InMemoryApplicationContext implements ApplicationContext {

        private final Map<String, InMemoryResource> byPath = new ConcurrentHashMap<>();
        private final Map<Locale, InMemoryResource> byLocale = new ConcurrentHashMap<>();

        InMemoryResource putResource(String path, String xml, long lastModified) {
            InMemoryResource res = new InMemoryResource(path, xml, lastModified);
            byPath.put(path, res);
            if (Locale.ROOT.equals(res.getLocale())) {
                byLocale.put(Locale.ROOT, res);
            }
            return res;
        }

        void bindLocaleResource(Locale locale, InMemoryResource resource) {
            byLocale.put(locale, resource);
        }

        @Override
        public Object getContext() {
            return null;
        }

        @Override
        public Map<String, Object> getApplicationScope() {
            return Map.of();
        }

        @Override
        public Map<String, String> getInitParams() {
            return Map.of();
        }

        @Override
        public ApplicationResource getResource(String localePath) {
            return byPath.get(localePath);
        }

        @Override
        public ApplicationResource getResource(ApplicationResource base, Locale locale) {
            return byLocale.get(locale);
        }

        @Override
        public Collection<ApplicationResource> getResources(String path) {
            return new ArrayList<>(byPath.values());
        }
    }

    private static final class InMemoryResource extends PostfixedApplicationResource {

        private volatile String xml;
        private volatile long lastModified;
        private volatile AtomicInteger readCounter;

        InMemoryResource(String localePath, String xml, long lastModified) {
            super(localePath);
            this.xml = xml;
            this.lastModified = lastModified;
        }

        void update(String xml, long lastModified) {
            this.xml = xml;
            this.lastModified = lastModified;
        }

        @Override
        public long getLastModified() {
            return lastModified;
        }

        @Override
        public InputStream getInputStream() {
            AtomicInteger counter = readCounter;
            if (counter != null) {
                counter.incrementAndGet();
            }
            return new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
        }
    }
}
