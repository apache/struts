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
package org.apache.struts2.ognl;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class OgnlDefaultCacheTest {

    @Test
    public void computeIfAbsentClearsCacheWhenEvictionLimitExceeded() {
        OgnlDefaultCache<String, String> cache = new OgnlDefaultCache<>(2, 16, 0.75f);

        assertEquals("v1", cache.computeIfAbsent("k1", k -> "v1"));
        assertEquals("v2", cache.computeIfAbsent("k2", k -> "v2"));
        assertEquals(2, cache.size());

        assertEquals("v3", cache.computeIfAbsent("k3", k -> "v3"));
        assertEquals(0, cache.size());
    }

    @Test
    public void computeIfAbsentReturnsExistingValueWithoutInvokingMappingFunction() {
        OgnlDefaultCache<String, String> cache = new OgnlDefaultCache<>(2, 16, 0.75f);
        cache.put("k1", "v1");
        AtomicInteger calls = new AtomicInteger();

        String value = cache.computeIfAbsent("k1", k -> {
            calls.incrementAndGet();
            return "other";
        });

        assertEquals("v1", value);
        assertEquals(0, calls.get());
        assertEquals(1, cache.size());
    }

    @Test
    public void computeIfAbsentRejectsNullMappingFunction() {
        OgnlDefaultCache<String, String> cache = new OgnlDefaultCache<>(2, 16, 0.75f);
        cache.put("k1", "v1");

        assertThrows(NullPointerException.class, () -> cache.computeIfAbsent("k1", null));
        assertThrows(NullPointerException.class, () -> cache.computeIfAbsent("k2", null));
    }

    @Test
    public void computeIfAbsentNullResultDoesNotStoreOrClear() {
        OgnlDefaultCache<String, String> cache = new OgnlDefaultCache<>(2, 16, 0.75f);
        cache.put("k1", "v1");
        cache.put("k2", "v2");

        assertNull(cache.computeIfAbsent("k3", k -> null));
        assertEquals(2, cache.size());
        assertEquals("v1", cache.get("k1"));
        assertEquals("v2", cache.get("k2"));
    }

    @Test
    public void setEvictionLimitBelowCurrentSizeClearsCache() {
        OgnlDefaultCache<String, String> cache = new OgnlDefaultCache<>(5, 16, 0.75f);
        cache.put("k1", "v1");
        cache.put("k2", "v2");
        cache.put("k3", "v3");

        cache.setEvictionLimit(2);

        assertEquals(2, cache.getEvictionLimit());
        assertEquals(0, cache.size());
    }

    @Test
    public void setEvictionLimitAtOrAboveCurrentSizePreservesEntries() {
        OgnlDefaultCache<String, String> cache = new OgnlDefaultCache<>(5, 16, 0.75f);
        cache.put("k1", "v1");
        cache.put("k2", "v2");

        cache.setEvictionLimit(2);

        assertEquals(2, cache.getEvictionLimit());
        assertEquals(2, cache.size());
        assertEquals("v1", cache.get("k1"));
        assertEquals("v2", cache.get("k2"));
    }
}
