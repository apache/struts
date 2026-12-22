/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.tiles.core.definition.dao;

import org.apache.tiles.api.Definition;
import org.apache.tiles.core.definition.pattern.PatternDefinitionResolver;
import org.apache.tiles.core.definition.pattern.PatternDefinitionResolverAware;
import org.apache.tiles.request.ApplicationContext;
import org.apache.tiles.request.ApplicationResource;
import org.apache.tiles.request.locale.LocaleUtil;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * <p>
 * A definitions DAO (loading URLs and using Locale as a customization key) that
 * caches definitions that have been loaded in a raw way (i.e. with inheritance
 * that is not resolved).
 * </p>
 * <p>
 * It can check if the URLs change, but by default this feature is turned off.
 * </p>
 *
 * @since 2.1.0
 */
public class CachingLocaleUrlDefinitionDAO extends BaseLocaleUrlDefinitionDAO implements PatternDefinitionResolverAware<Locale> {

    /**
     * Initialization parameter to set whether we want to refresh URLs when they
     * change.
     *
     * @since 2.1.0
     */
    public static final String CHECK_REFRESH_INIT_PARAMETER = "org.apache.tiles.definition.dao.LocaleUrlDefinitionDAO.CHECK_REFRESH";

    /**
     * Default upper bound on the number of customization keys (locales) whose definitions are cached at once. Since the
     * customization key is derived from the request locale, this bounds the cache so it cannot grow without limit as
     * distinct locales are encountered.
     */
    public static final int DEFAULT_MAX_CACHED_LOCALES = 1000;

    /**
     * Default upper bound on the number of dynamically pattern-resolved definitions cached per locale.
     * Static definitions loaded from configuration files are never evicted.
     *
     * @since 7.6.0
     */
    public static final int DEFAULT_MAX_CACHED_DEFINITIONS_PER_LOCALE = 1000;

    /**
     * The locale-specific set of definitions objects.
     *
     * @since 2.1.0
     */
    protected Map<Locale, Map<String, Definition>> locale2definitionMap;

    /** @since 7.6.0 */
    private final Map<Locale, LocaleCache> localeCaches = new ConcurrentHashMap<>();

    /** @since 7.6.0 */
    private final ArrayDeque<Locale> localeOrder = new ArrayDeque<>();

    /**
     * Maximum number of customization keys (locales) retained in {@link #locale2definitionMap}. When exceeded, the
     * eldest entry is evicted (and reloaded on demand if requested again).
     */
    protected int maxCachedLocales = DEFAULT_MAX_CACHED_LOCALES;

    /**
     * Maximum number of dynamically pattern-resolved definitions retained per locale.
     *
     * @since 7.6.0
     */
    protected volatile int maxCachedDefinitionsPerLocale = DEFAULT_MAX_CACHED_DEFINITIONS_PER_LOCALE;

    /**
     * Flag that, when <code>true</code>, enables automatic checking of URLs
     * changing.
     *
     * @since 2.1.0
     */
    protected boolean checkRefresh = false;

    /**
     * Resolves definitions using patterns.
     *
     * @since 2.2.0
     */
    protected PatternDefinitionResolver<Locale> definitionResolver;

    /**
     * Constructor.
     *
     * @since 2.1.0
     */
    public CachingLocaleUrlDefinitionDAO(ApplicationContext applicationContext) {
        super(applicationContext);
        locale2definitionMap = new ConcurrentHashMap<>();
    }

    /**
     * Sets the maximum number of customization keys (locales) whose definitions are cached. When more distinct keys are
     * requested, the eldest cached entry is evicted so the cache cannot grow without bound. Evicted entries are reloaded
     * on demand if requested again, so eviction never changes rendering, only re-incurs a load.
     *
     * @param maxCachedLocales the maximum number of cached customization keys; values below 1 are treated as 1
     */
    public void setMaxCachedLocales(int maxCachedLocales) {
        this.maxCachedLocales = Math.max(1, maxCachedLocales);
    }

    /**
     * Sets the maximum number of dynamically pattern-resolved definitions cached per locale.
     * Static definitions loaded from configuration files are never evicted.
     *
     * @param maxCachedDefinitionsPerLocale the maximum number of dynamically cached definitions per locale; values below 1 are treated as 1
     * @since 7.6.0
     */
    public void setMaxCachedDefinitionsPerLocale(int maxCachedDefinitionsPerLocale) {
        this.maxCachedDefinitionsPerLocale = Math.max(1, maxCachedDefinitionsPerLocale);
    }

    /**
     * {@inheritDoc}
     */
    public void setPatternDefinitionResolver(
        PatternDefinitionResolver<Locale> definitionResolver) {
        this.definitionResolver = definitionResolver;
    }

    /**
     * {@inheritDoc}
     */
    public Definition getDefinition(String name, Locale customizationKey) {
        Locale locale = customizationKey == null ? Locale.ROOT : customizationKey;
        Map<String, Definition> definitions = getDefinitions(locale);
        if (definitions == null) {
            return null;
        }
        Definition cached = definitions.get(name);
        if (cached != null) {
            return cached;
        }
        LocaleCache cache = localeCaches.get(locale);
        if (cache != null && cache.definitions == definitions) {
            Definition resolved = getDefinitionFromResolver(name, locale);
            synchronized (cache) {
                if (localeCaches.get(locale) == cache && locale2definitionMap.get(locale) == definitions) {
                    return cache.cacheResolved(name, resolved, maxCachedDefinitionsPerLocale);
                }
            }
        }
        return getDefinitionUnderLock(name, locale);
    }

    /**
     * Looks up a definition while no other thread can load, refresh or evict. If there is still no matching
     * {@link LocaleCache}, the cause is not a race: a subclass published the definitions itself. The resolved
     * definition is then returned without caching it.
     */
    private synchronized Definition getDefinitionUnderLock(String name, Locale locale) {
        Map<String, Definition> definitions = getDefinitions(locale);
        if (definitions == null) {
            return null;
        }
        Definition cached = definitions.get(name);
        if (cached != null) {
            return cached;
        }
        Definition resolved = getDefinitionFromResolver(name, locale);
        LocaleCache cache = localeCaches.get(locale);
        if (cache == null || cache.definitions != definitions) {
            return resolved;
        }
        synchronized (cache) {
            return cache.cacheResolved(name, resolved, maxCachedDefinitionsPerLocale);
        }
    }

    /**
     * {@inheritDoc}
     */
    public Map<String, Definition> getDefinitions(Locale customizationKey) {
        Locale locale = customizationKey == null ? Locale.ROOT : customizationKey;
        Map<String, Definition> retValue = locale2definitionMap.get(locale);
        if (retValue == null || (checkRefresh && refreshRequired())) {
            retValue = checkAndloadDefinitions(locale);
        }
        return retValue;
    }

    /**
     * Sets the flag to check source refresh. If not called, the default is
     * <code>false</code>.
     *
     * @param checkRefresh When <code>true</code>, enables automatic checking
     *                     of sources changing.
     * @since 2.1.0
     */
    public void setCheckRefresh(boolean checkRefresh) {
        this.checkRefresh = checkRefresh;
    }

    /**
     * Returns a definition from the definition resolver.
     *
     * @param name             The name of the definition.
     * @param customizationKey The customization key to use.
     * @return The resolved definition.
     */
    protected Definition getDefinitionFromResolver(String name,
                                                   Locale customizationKey) {
        return definitionResolver.resolveDefinition(name,
            customizationKey);
    }

    /**
     * Checks if sources have changed. If yes, it clears the cache. Then continues
     * loading definitions.
     *
     * @param customizationKey The locale to use when loading sources.
     * @return The loaded definitions.
     * @since 2.1.0
     */
    protected synchronized Map<String, Definition> checkAndloadDefinitions(Locale customizationKey) {
        if (checkRefresh && refreshRequired()) {
            if (definitionResolver != null) {
                for (Locale cachedLocale : locale2definitionMap.keySet()) {
                    definitionResolver.removePatternPaths(cachedLocale);
                }
                definitionResolver.clearPatternPaths(customizationKey);
            }
            locale2definitionMap.clear();
            localeCaches.clear();
            localeOrder.clear();
            lastModifiedDates.clear();
        }
        Map<String, Definition> existingDefinitions = locale2definitionMap.get(customizationKey);
        if (existingDefinitions != null) {
            return existingDefinitions;
        }
        loadDefinitions(customizationKey);
        return locale2definitionMap.get(customizationKey);
    }

    /**
     * Tries to load definitions if necessary.
     *
     * @param customizationKey The locale to use when loading sources.
     * @return The loaded definitions.
     * @since 2.1.0
     */
    protected Map<String, Definition> loadDefinitions(Locale customizationKey) {
        Map<String, Definition> localeDefsMap = locale2definitionMap
            .get(customizationKey);
        if (localeDefsMap != null) {
            return localeDefsMap;
        }

        return loadDefinitionsFromResources(customizationKey);
    }

    /**
     * Loads definitions from the sources.
     *
     * @param customizationKey The locale to use when loading Resources.
     * @return The loaded definitions.
     * @since 2.1.0
     */
    protected Map<String, Definition> loadDefinitionsFromResources(Locale customizationKey) {
        Map<String, Definition> localeDefsMap = loadRawDefinitionsFromResources(customizationKey);
        Map<String, Definition> defsMap = definitionResolver
            .storeDefinitionPatterns(copyDefinitionMap(localeDefsMap),
                customizationKey);
        cacheDefinitions(customizationKey, defsMap);
        return localeDefsMap;
    }

    /**
     * Loads the raw definitions from the sources associated with a locale.
     *
     * @param customizationKey The locale to use when loading Resources.
     * @return The loaded definitions.
     * @since 2.1.3
     */
    protected Map<String, Definition> loadRawDefinitionsFromResources(Locale customizationKey) {
        Map<String, Definition> localeDefsMap;

        Locale parentLocale = LocaleUtil.getParentLocale(customizationKey);
        localeDefsMap = new LinkedHashMap<>();
        if (parentLocale != null) {
            Map<String, Definition> parentDefs = loadRawDefinitionsFromResources(parentLocale);
            if (parentDefs != null) {
                localeDefsMap.putAll(parentDefs);
            }
        }
        // For each source, the resource must be loaded.
        for (ApplicationResource resource : sources) {
            ApplicationResource newResource = applicationContext.getResource(resource, customizationKey);
            if (newResource != null) {
                Map<String, Definition> defsMap = loadDefinitionsFromResource(newResource);
                if (defsMap != null) {
                    localeDefsMap.putAll(defsMap);
                }
            }
        }
        return localeDefsMap;
    }

    /**
     * Loads parent definitions, i.e. definitions mapped to a parent locale.
     *
     * @param parentLocale The locale to use when loading URLs.
     * @return The loaded parent definitions.
     * @since 2.1.0
     */
    protected Map<String, Definition> loadParentDefinitions(Locale parentLocale) {
        return loadDefinitions(parentLocale);
    }

    /**
     * Copies the definition map to be passed to a higher level of customization
     * key.
     *
     * @param localeDefsMap The map of definition to be copied.
     * @return The copy of the definition map. This particular implementation
     * return the <code>localeDefsMap</code> itself.
     * @since 2.1.4
     */
    protected Map<String, Definition> copyDefinitionMap(
        Map<String, Definition> localeDefsMap) {
        return localeDefsMap;
    }

    /**
     * Publishes a loaded locale and evicts the oldest locale when the cache is full.
     *
     * @param locale the loaded locale
     * @param definitions its static definitions
     * @return the concurrent definitions map
     * @since 7.6.0
     */
    protected synchronized Map<String, Definition> cacheDefinitions(Locale locale,
                                                                    Map<String, Definition> definitions) {
        LocaleCache cache = new LocaleCache(definitions);
        localeCaches.put(locale, cache);
        locale2definitionMap.put(locale, cache.definitions);
        localeOrder.addLast(locale);
        while (localeOrder.size() > maxCachedLocales) {
            Locale eldest = localeOrder.removeFirst();
            locale2definitionMap.remove(eldest);
            localeCaches.remove(eldest);
            if (definitionResolver != null) {
                definitionResolver.removePatternPaths(eldest);
            }
        }
        return cache.definitions;
    }

    /**
     * Tracks FIFO eviction for pattern-resolved names while exposing a concurrent map for reads.
     *
     * @since 7.6.0
     */
    private static final class LocaleCache {

        private final Map<String, Definition> definitions;
        private final ArrayDeque<String> dynamicKeyOrder = new ArrayDeque<>();

        LocaleCache(Map<String, Definition> staticDefinitions) {
            definitions = new ConcurrentHashMap<>(staticDefinitions);
        }

        Definition cacheResolved(String name, Definition resolved, int maxDynamicEntries) {
            Definition cached = definitions.get(name);
            if (cached != null || resolved == null) {
                return cached;
            }
            while (dynamicKeyOrder.size() >= maxDynamicEntries) {
                definitions.remove(dynamicKeyOrder.removeFirst());
            }
            dynamicKeyOrder.addLast(name);
            definitions.put(name, resolved);
            return resolved;
        }
    }
}
