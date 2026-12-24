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
package org.apache.struts2.interceptor;

import org.apache.struts2.ActionContext;
import org.apache.struts2.dispatcher.HttpParameters;
import org.apache.struts2.mock.MockActionInvocation;
import org.apache.struts2.mock.MockActionProxy;
import org.apache.struts2.util.ValueStack;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

public class ScopeInterceptorTest {

    @Before
    public void setUp() {
        ScopeInterceptor.clearLocks();
        ActionContext.clear();
    }

    @After
    public void tearDown() {
        ScopeInterceptor.clearLocks();
        ActionContext.clear();
    }

    @Test
    public void testConcurrentLockAndUnlockLeavesNoEntries() throws Exception {
        int threads = 8;
        int iterations = 500;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    MockActionInvocation invocation = new MockActionInvocation();
                    for (int i = 0; i < iterations; i++) {
                        Object session = new Object();
                        ScopeInterceptor.lock(session, invocation);
                        ScopeInterceptor.unlock(session, invocation);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            executor.shutdownNow();
        }

        assertEquals(0, ScopeInterceptor.lockCount());
    }

    @Test
    public void testLockReleasedWhenBeforeThrowsAfterAcquiringLock() {
        Map<String, Object> session = new HashMap<>();
        Map<String, Object> application = new HashMap<>();
        application.put("testKeyprop", "value");

        ValueStack stack = mock(ValueStack.class);
        doThrow(new IllegalStateException("before failed")).when(stack).setValue(anyString(), any());

        bindActionContext(session, application, stack);

        ScopeInterceptor interceptor = new ScopeInterceptor();
        interceptor.setKey("testKey");
        interceptor.setApplication("prop");

        MockActionInvocation invocation = buildInvocation();

        assertThrows(IllegalStateException.class, () -> interceptor.intercept(invocation));
        assertEquals(0, ScopeInterceptor.lockCount());
    }

    @Test
    public void testAutoCreatedSessionUnlockedWhenInvocationThrows() {
        ValueStack stack = mock(ValueStack.class);
        bindActionContext(null, new HashMap<>(), stack);

        ScopeInterceptor interceptor = new ScopeInterceptor();
        interceptor.setKey("testKey");
        interceptor.setAutoCreateSession("true");

        MockActionInvocation invocation = new MockActionInvocation() {
            @Override
            public String invoke() {
                throw new IllegalStateException("action failed");
            }
        };
        configureProxy(invocation);

        assertThrows(IllegalStateException.class, () -> interceptor.intercept(invocation));
        assertEquals(0, ScopeInterceptor.lockCount());
    }

    @Test
    public void testAutoCreatedSessionUnlockedWhenBeforeThrowsAfterLocking() {
        Map<String, Object> application = new HashMap<>();
        application.put("testKeyprop", "value");

        ValueStack stack = mock(ValueStack.class);
        doThrow(new IllegalStateException("before failed")).when(stack).setValue(anyString(), any());

        bindActionContext(null, application, stack);

        ScopeInterceptor interceptor = new ScopeInterceptor();
        interceptor.setKey("testKey");
        interceptor.setAutoCreateSession("true");
        interceptor.setApplication("prop");

        MockActionInvocation invocation = buildInvocation();

        assertThrows(IllegalStateException.class, () -> interceptor.intercept(invocation));
        assertEquals(0, ScopeInterceptor.lockCount());
    }

    @Test
    public void testAutoCreatedSessionReplacedDuringInvocationStillUnlocksOriginalSession() {
        ValueStack stack = mock(ValueStack.class);
        bindActionContext(null, new HashMap<>(), stack);

        ScopeInterceptor interceptor = new ScopeInterceptor();
        interceptor.setKey("testKey");
        interceptor.setAutoCreateSession("true");

        MockActionInvocation invocation = new MockActionInvocation() {
            @Override
            public String invoke() {
                ActionContext.getContext().withSession(new HashMap<>());
                throw new IllegalStateException("action failed after replacing session");
            }
        };
        configureProxy(invocation);

        assertThrows(IllegalStateException.class, () -> interceptor.intercept(invocation));
        assertEquals(0, ScopeInterceptor.lockCount());
    }

    @Test
    public void testAfterAndFinallyDoNotReleaseAnotherInvocationsLock() throws Exception {
        Map<String, Object> sharedSession = new HashMap<>();
        ScopeInterceptor interceptor = new ScopeInterceptor();
        interceptor.setKey("testKey");

        CountDownLatch inv1UnlockedInBeforeResult = new CountDownLatch(1);
        CountDownLatch inv2AcquiredLock = new CountDownLatch(1);
        CountDownLatch inv1Completed = new CountDownLatch(1);
        CountDownLatch inv2Release = new CountDownLatch(1);
        AtomicBoolean inv3EnteredWhileInv2HeldLock = new AtomicBoolean(false);

        MockActionInvocation inv1 = new MockActionInvocation() {
            @Override
            public String invoke() throws Exception {
                String result = super.invoke();
                inv1UnlockedInBeforeResult.countDown();
                assertTrue("inv2 did not acquire lock in time", inv2AcquiredLock.await(5, TimeUnit.SECONDS));
                return result;
            }
        };
        configureProxy(inv1);
        inv1.setResultCode("success");

        MockActionInvocation inv2 = new MockActionInvocation() {
            @Override
            public String invoke() throws Exception {
                inv2AcquiredLock.countDown();
                assertTrue("inv1 did not complete in time", inv1Completed.await(5, TimeUnit.SECONDS));
                assertTrue("release latch timed out", inv2Release.await(5, TimeUnit.SECONDS));
                return super.invoke();
            }
        };
        configureProxy(inv2);
        inv2.setResultCode("success");

        MockActionInvocation inv3 = buildInvocation();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        Thread inv3Thread = null;
        try {
            Future<String> f1 = executor.submit(() -> {
                try {
                    bindActionContext(sharedSession, new HashMap<>(), mock(ValueStack.class));
                    return interceptor.intercept(inv1);
                } finally {
                    inv1Completed.countDown();
                    ActionContext.clear();
                }
            });

            Future<String> f2 = executor.submit(() -> {
                try {
                    assertTrue("inv1 did not reach beforeResult in time",
                            inv1UnlockedInBeforeResult.await(5, TimeUnit.SECONDS));
                    bindActionContext(sharedSession, new HashMap<>(), mock(ValueStack.class));
                    return interceptor.intercept(inv2);
                } finally {
                    ActionContext.clear();
                }
            });

            assertTrue("inv1 did not finish in time", inv1Completed.await(5, TimeUnit.SECONDS));
            assertEquals("success", f1.get(5, TimeUnit.SECONDS));

            assertEquals("inv2 lock must remain intact after inv1 after()/finally", 1, ScopeInterceptor.lockCount());

            CountDownLatch inv3Started = new CountDownLatch(1);
            CountDownLatch inv3Acquired = new CountDownLatch(1);
            AtomicReference<Throwable> inv3Error = new AtomicReference<>();
            inv3Thread = new Thread(() -> {
                try {
                    inv3Started.countDown();
                    ScopeInterceptor.lock(sharedSession, inv3);
                    try {
                        if (inv2Release.getCount() > 0) {
                            inv3EnteredWhileInv2HeldLock.set(true);
                        }
                        inv3Acquired.countDown();
                    } finally {
                        ScopeInterceptor.unlock(sharedSession, inv3);
                    }
                } catch (Throwable t) {
                    inv3Error.set(t);
                }
            });

            inv3Thread.start();
            assertTrue(inv3Started.await(5, TimeUnit.SECONDS));

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (inv3Thread.getState() != Thread.State.TIMED_WAITING
                    && inv3Acquired.getCount() > 0
                    && System.nanoTime() < deadline) {
                Thread.yield();
            }
            assertEquals("inv3 must wait while inv2 holds lock", Thread.State.TIMED_WAITING, inv3Thread.getState());
            assertEquals("inv3 must not acquire lock while inv2 holds it", 1, inv3Acquired.getCount());

            inv2Release.countDown();
            assertEquals("success", f2.get(5, TimeUnit.SECONDS));
            inv3Thread.join(5000);
            assertFalse("inv3 thread did not exit", inv3Thread.isAlive());
            if (inv3Error.get() != null) {
                throw new AssertionError("inv3 failed unexpectedly", inv3Error.get());
            }
            assertEquals("inv3 should have acquired and released the lock after inv2 finished", 0, inv3Acquired.getCount());

            assertFalse("inv3 entered critical section while inv2 held lock", inv3EnteredWhileInv2HeldLock.get());
            assertEquals(0, ScopeInterceptor.lockCount());
        } finally {
            inv2Release.countDown();
            if (inv3Thread != null && inv3Thread.isAlive()) {
                inv3Thread.interrupt();
                inv3Thread.join(5000);
            }
            executor.shutdownNow();
        }
    }

    @Test
    public void testInterruptedWaiterDoesNotReleaseLockHoldersLock() throws Exception {
        Map<String, Object> sharedSession = new HashMap<>();
        MockActionInvocation owner = buildInvocation();
        ScopeInterceptor.lock(sharedSession, owner);

        ScopeInterceptor interceptor = new ScopeInterceptor();
        interceptor.setKey("testKey");
        MockActionInvocation waiterInvocation = buildInvocation();

        CountDownLatch waiterStarted = new CountDownLatch(1);
        AtomicBoolean caughtInterrupted = new AtomicBoolean(false);
        Thread waiter = new Thread(() -> {
            try {
                bindActionContext(sharedSession, new HashMap<>(), mock(ValueStack.class));
                waiterStarted.countDown();
                interceptor.intercept(waiterInvocation);
            } catch (InterruptedException e) {
                caughtInterrupted.set(true);
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                ActionContext.clear();
            }
        });

        try {
            waiter.start();
            assertTrue(waiterStarted.await(5, TimeUnit.SECONDS));

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (waiter.getState() != Thread.State.TIMED_WAITING && System.nanoTime() < deadline) {
                Thread.yield();
            }
            assertEquals(Thread.State.TIMED_WAITING, waiter.getState());

            waiter.interrupt();
            waiter.join(5000);
            assertFalse("waiter thread did not exit", waiter.isAlive());
            assertTrue("waiter should have thrown InterruptedException", caughtInterrupted.get());
            assertEquals("owner lock must remain held after waiter interruption", 1, ScopeInterceptor.lockCount());
        } finally {
            ScopeInterceptor.unlock(sharedSession, owner);
        }

        assertEquals(0, ScopeInterceptor.lockCount());
    }

    @Test
    public void testUnlockIgnoresNonOwnerAndNullInvocation() throws Exception {
        Object session = new Object();
        MockActionInvocation owner = buildInvocation();
        MockActionInvocation other = buildInvocation();

        ScopeInterceptor.lock(session, owner);
        assertEquals(1, ScopeInterceptor.lockCount());

        ScopeInterceptor.unlock(session, other);
        assertEquals(1, ScopeInterceptor.lockCount());

        ScopeInterceptor.unlock(session, null);
        assertEquals(1, ScopeInterceptor.lockCount());

        ScopeInterceptor.unlock(session, owner);
        assertEquals(0, ScopeInterceptor.lockCount());
    }

    @Test
    public void testActionClearingActionContextStillUnlocksLockedSession() {
        ValueStack stack = mock(ValueStack.class);
        bindActionContext(null, new HashMap<>(), stack);

        ScopeInterceptor interceptor = new ScopeInterceptor();
        interceptor.setKey("testKey");
        interceptor.setAutoCreateSession("true");

        MockActionInvocation invocation = new MockActionInvocation() {
            @Override
            public String invoke() {
                ActionContext.clear();
                throw new IllegalStateException("action cleared context and failed");
            }
        };
        configureProxy(invocation);

        assertThrows(IllegalStateException.class, () -> interceptor.intercept(invocation));
        assertEquals(0, ScopeInterceptor.lockCount());
    }

    private static void bindActionContext(Map<String, Object> session, Map<String, Object> application, ValueStack stack) {
        ActionContext.of()
                .withSession(session)
                .withApplication(application)
                .withValueStack(stack)
                .withParameters(HttpParameters.create().build())
                .withServletRequest(new MockHttpServletRequest())
                .bind();
    }

    private static MockActionInvocation buildInvocation() {
        MockActionInvocation invocation = new MockActionInvocation();
        configureProxy(invocation);
        return invocation;
    }

    private static void configureProxy(MockActionInvocation invocation) {
        MockActionProxy proxy = new MockActionProxy();
        proxy.setAction(new Object());
        proxy.setActionName("testAction");
        proxy.setNamespace("/");
        invocation.setProxy(proxy);
    }
}
