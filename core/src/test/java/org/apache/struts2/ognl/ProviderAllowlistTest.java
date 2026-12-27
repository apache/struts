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

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnit;
import org.mockito.junit.MockitoRule;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class ProviderAllowlistTest {

    @Rule
    public final MockitoRule mockito = MockitoJUnit.rule();

    private ProviderAllowlist providerAllowlist;

    @Mock
    private Object key1;

    @Mock
    private Object key2;

    @Before
    public void setUp() throws Exception {
        providerAllowlist = new ProviderAllowlist();
    }

    @Test
    public void registerAllowlist() {
        providerAllowlist.registerAllowlist(key1, new HashSet<>(asList(String.class, Integer.class)));
        providerAllowlist.registerAllowlist(key2, new HashSet<>(asList(Double.class, Integer.class)));

        assertThat(providerAllowlist.getProviderAllowlist()).containsExactlyInAnyOrder(String.class, Integer.class, Double.class);
    }

    @Test
    public void registerAllowlist_twice() {
        providerAllowlist.registerAllowlist(key1, new HashSet<>(asList(String.class, Integer.class)));
        providerAllowlist.registerAllowlist(key1, new HashSet<>(asList(Double.class, Integer.class)));

        assertThat(providerAllowlist.getProviderAllowlist()).containsExactlyInAnyOrder(Integer.class, Double.class);
    }

    @Test
    public void clearAllowlist() {
        providerAllowlist.registerAllowlist(key1, new HashSet<>(asList(String.class, Integer.class)));
        providerAllowlist.registerAllowlist(key2, new HashSet<>(asList(Double.class, Integer.class)));

        providerAllowlist.clearAllowlist(key1);

        assertThat(providerAllowlist.getProviderAllowlist()).containsExactlyInAnyOrder(Integer.class, Double.class);
    }

    @Test
    public void clearAllowlist_both() {
        providerAllowlist.registerAllowlist(key1, new HashSet<>(asList(String.class, Integer.class)));
        providerAllowlist.registerAllowlist(key2, new HashSet<>(asList(Double.class, Integer.class)));

        providerAllowlist.clearAllowlist(key1);
        providerAllowlist.clearAllowlist(key2);

        assertThat(providerAllowlist.getProviderAllowlist()).isEmpty();
    }

    @Test
    public void getProviderAllowlist_returnsUnmodifiableSnapshotIsolatedFromSubsequentUpdates() {
        providerAllowlist.registerAllowlist(key1, Set.of(String.class));
        Set<Class<?>> snapshot = providerAllowlist.getProviderAllowlist();

        assertThatThrownBy(() -> snapshot.add(Long.class))
                .isInstanceOf(UnsupportedOperationException.class);

        providerAllowlist.registerAllowlist(key2, Set.of(Integer.class));
        providerAllowlist.registerAllowlist(key1, Set.of(Double.class));

        assertThat(snapshot).containsExactly(String.class);
        assertThat(providerAllowlist.getProviderAllowlist()).containsExactlyInAnyOrder(Integer.class, Double.class);
    }

    @Test
    public void registerAllowlist_nullSetPreservesPreviousAllowlist() {
        providerAllowlist.registerAllowlist(key1, Set.of(String.class, Integer.class));
        providerAllowlist.registerAllowlist(key2, Set.of(Double.class));

        assertThatThrownBy(() -> providerAllowlist.registerAllowlist(key1, null))
                .isInstanceOf(NullPointerException.class);

        assertThat(providerAllowlist.getProviderAllowlist())
                .containsExactlyInAnyOrder(String.class, Integer.class, Double.class);
    }

    @Test
    public void registerAllowlist_mutatingInputSetAfterRegistrationDoesNotAffectAllowlist() {
        Set<Class<?>> input = new HashSet<>(asList(String.class));
        providerAllowlist.registerAllowlist(key1, input);

        input.add(Long.class);
        providerAllowlist.registerAllowlist(key2, Set.of(Integer.class));

        assertThat(providerAllowlist.getProviderAllowlist()).containsExactlyInAnyOrder(String.class, Integer.class);
    }

    @Test
    public void registerAllowlist_sameContentKeepsPublishedSnapshot() {
        providerAllowlist.registerAllowlist(key1, Set.of(String.class, Integer.class));
        Set<Class<?>> before = providerAllowlist.getProviderAllowlist();

        providerAllowlist.registerAllowlist(key1, new HashSet<>(asList(String.class, Integer.class)));

        assertThat(providerAllowlist.getProviderAllowlist()).isSameAs(before);
    }

    @Test
    public void clearAllowlist_unknownKeyKeepsPublishedSnapshot() {
        providerAllowlist.registerAllowlist(key1, Set.of(String.class));
        Set<Class<?>> before = providerAllowlist.getProviderAllowlist();

        providerAllowlist.clearAllowlist(key2);

        assertThat(providerAllowlist.getProviderAllowlist()).isSameAs(before);
        assertThat(providerAllowlist.getProviderAllowlist()).containsExactly(String.class);
    }

    @Test
    public void concurrentReadsAndUpdates_observeAtomicImmutableSnapshots() throws Exception {
        Object stableKey = new Object();
        Object updatedKey = new Object();
        Object transientKey = new Object();

        Set<Class<?>> variantA = Set.of(
                String.class, Integer.class, Long.class, Short.class, Byte.class, Number.class);
        Set<Class<?>> variantB = Set.of(
                String.class, Float.class, Boolean.class, Character.class, BigDecimal.class, BigInteger.class);
        Set<Class<?>> transientClasses = Set.of(
                List.class, Map.class, Set.class, Object.class, CharSequence.class, Comparable.class,
                StringBuilder.class, StringBuffer.class, Exception.class, RuntimeException.class);

        providerAllowlist.registerAllowlist(stableKey, Set.of(Double.class));
        providerAllowlist.registerAllowlist(updatedKey, variantA);

        int readerCount = 4;
        int writerIterations = 2000;
        CountDownLatch ready = new CountDownLatch(readerCount + 2);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch writersDone = new CountDownLatch(2);
        AtomicBoolean running = new AtomicBoolean(true);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        ExecutorService pool = Executors.newFixedThreadPool(readerCount + 2);
        try {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    for (int i = 0; i < writerIterations && failure.get() == null; i++) {
                        providerAllowlist.registerAllowlist(updatedKey, (i & 1) == 0 ? variantB : variantA);
                    }
                } catch (Throwable t) {
                    failure.compareAndSet(null, t);
                } finally {
                    writersDone.countDown();
                }
            });

            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    for (int i = 0; i < writerIterations && failure.get() == null; i++) {
                        providerAllowlist.registerAllowlist(transientKey, transientClasses);
                        providerAllowlist.clearAllowlist(transientKey);
                    }
                } catch (Throwable t) {
                    failure.compareAndSet(null, t);
                } finally {
                    writersDone.countDown();
                }
            });

            for (int r = 0; r < readerCount; r++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        while (running.get() && failure.get() == null) {
                            Set<Class<?>> snapshot = providerAllowlist.getProviderAllowlist();
                            if (!snapshot.contains(Double.class)) {
                                throw new AssertionError("Stable allowlist class disappeared during concurrent update");
                            }
                            if (!snapshot.contains(String.class)) {
                                throw new AssertionError("Retained class disappeared during re-registration of updatedKey");
                            }
                            int count = 0;
                            for (Class<?> ignored : snapshot) {
                                count++;
                            }
                            if (count < 2) {
                                throw new AssertionError("Unexpected snapshot size during concurrent iteration: " + count);
                            }
                        }
                    } catch (Throwable t) {
                        failure.compareAndSet(null, t);
                    }
                });
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(writersDone.await(30, TimeUnit.SECONDS)).isTrue();
        } finally {
            shutdownPool(pool, running);
        }

        assertThat(failure.get()).isNull();
        assertThat(providerAllowlist.getProviderAllowlist()).contains(Double.class, String.class);
    }

    @Test
    public void concurrentIterationDuringNewKeyRegistrations_doesNotThrowConcurrentModification() throws Exception {
        Object baseKey = new Object();
        providerAllowlist.registerAllowlist(baseKey, Set.of(String.class));

        List<Class<?>> classes = List.of(
                Integer.class, Long.class, Short.class, Byte.class, Float.class, Double.class,
                Boolean.class, Character.class, Number.class, BigDecimal.class, BigInteger.class,
                List.class, Map.class, Set.class, CharSequence.class, Comparable.class,
                StringBuilder.class, StringBuffer.class, Exception.class, RuntimeException.class,
                IllegalArgumentException.class, IllegalStateException.class, NullPointerException.class,
                UnsupportedOperationException.class);
        Object[] batchKeys = new Object[classes.size()];
        for (int i = 0; i < batchKeys.length; i++) {
            batchKeys[i] = new Object();
        }

        int readerCount = 4;
        int rounds = 200;
        CountDownLatch ready = new CountDownLatch(readerCount + 1);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch writerDone = new CountDownLatch(1);
        AtomicBoolean running = new AtomicBoolean(true);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        ExecutorService pool = Executors.newFixedThreadPool(readerCount + 1);
        try {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    for (int round = 0; round < rounds && failure.get() == null; round++) {
                        for (int i = 0; i < classes.size() && failure.get() == null; i++) {
                            providerAllowlist.registerAllowlist(batchKeys[i], Set.of(classes.get(i)));
                        }
                        for (int i = 0; i < batchKeys.length && failure.get() == null; i++) {
                            providerAllowlist.clearAllowlist(batchKeys[i]);
                        }
                    }
                } catch (Throwable t) {
                    failure.compareAndSet(null, t);
                } finally {
                    writerDone.countDown();
                }
            });

            for (int r = 0; r < readerCount; r++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        while (running.get() && failure.get() == null) {
                            Set<Class<?>> snapshot = providerAllowlist.getProviderAllowlist();
                            int count = 0;
                            for (Class<?> ignored : snapshot) {
                                count++;
                            }
                            if (count < 1) {
                                throw new AssertionError("Expected at least one allowlisted class");
                            }
                        }
                    } catch (Throwable t) {
                        failure.compareAndSet(null, t);
                    }
                });
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(writerDone.await(30, TimeUnit.SECONDS)).isTrue();
        } finally {
            shutdownPool(pool, running);
        }

        assertThat(failure.get()).isNull();
        assertThat(providerAllowlist.getProviderAllowlist()).containsExactly(String.class);
    }

    private static void shutdownPool(ExecutorService pool, AtomicBoolean running) throws InterruptedException {
        running.set(false);
        pool.shutdown();
        if (!pool.awaitTermination(10, TimeUnit.SECONDS)) {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }
}
