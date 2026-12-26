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
package org.apache.struts2.interceptor.exec;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.struts2.StrutsInternalTestCase;
import org.springframework.mock.web.MockHttpServletRequest;

import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.mock.MockActionInvocation;

import static org.awaitility.Awaitility.await;

/**
 * Test case for BackgroundProcessTest.
 */
public class StrutsBackgroundProcessTest extends StrutsInternalTestCase {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public void testSerializeDeserialize() throws Exception {
        final NotSerializableException expectedException = new NotSerializableException(new MockHttpServletRequest());
        final Semaphore lock = new Semaphore(1);
        lock.acquire();
        MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> {
            lock.release();
            throw expectedException;
        });
        invocation.setInvocationContext(ActionContext.getContext());

        StrutsBackgroundProcess bp = (StrutsBackgroundProcess) new StrutsBackgroundProcess(
                invocation,
                "BackgroundProcessTest.testSerializeDeserialize",
                Thread.MIN_PRIORITY
        ).prepare();
        executor.execute(bp);

        if (!lock.tryAcquire(1500L, TimeUnit.MILLISECONDS)) {
            lock.release();
            fail("background thread did not release lock on timeout");
        }
        lock.release();

        bp.result = "BackgroundProcessTest.testSerializeDeserialize";
        bp.done = true;
        Thread.sleep(1000);//give a chance to background thread to set exception
        assertEquals(expectedException, bp.exception);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ObjectOutputStream oos = new ObjectOutputStream(baos);
        oos.writeObject(bp);
        oos.close();
        byte[] b = baos.toByteArray();
        baos.close();

        ByteArrayInputStream bais = new ByteArrayInputStream(b);
        ObjectInputStream ois = new ObjectInputStream(bais);
        StrutsBackgroundProcess deserializedBp = (StrutsBackgroundProcess) ois.readObject();
        ois.close();
        bais.close();

        assertNull("invocation should not be serialized", deserializedBp.invocation);
        assertNull("exception should not be serialized", deserializedBp.exception);
        assertEquals(bp.result, deserializedBp.result);
        assertEquals(bp.done, deserializedBp.done);
    }

    public void testMultipleProcesses() throws InterruptedException {
        Random random = new SecureRandom();
        AtomicInteger mutableState = new AtomicInteger(0);
        MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> {
            Thread.sleep(Math.max(50, random.nextInt(150)));
            mutableState.getAndIncrement();
            return "done";
        });

        List<BackgroundProcess> bps = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            String name = String.format("Order: %s", i);
            BackgroundProcess bp = new LockBackgroundProcess(invocation, name).prepare();
            bps.add(bp);
            executor.execute(bp);
        }

        Thread.sleep(800);

        for (BackgroundProcess bp : bps) {
            assertTrue("Process is still active: " + bp, bp.isDone());
        }
        assertEquals(100, mutableState.get());
    }

    public void testErrorableProcesses1() {
        MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> {
            throw new IllegalStateException("boom");
        });

        BackgroundProcess bp = new ErrorableBackgroundProcess(invocation, null).prepare();
        executor.execute(bp);

        await().atLeast(100, TimeUnit.MILLISECONDS).until(bp::isDone);

        assertTrue("afterInvocation not called in case of exception", ((ErrorableBackgroundProcess) bp).isDoneAfter());
    }

    public void testErrorableProcesses2() {
        MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> "done");

        IllegalStateException expected = new IllegalStateException("after!");
        BackgroundProcess bp = new ErrorableBackgroundProcess(invocation, expected).prepare();
        executor.execute(bp);

        await().atLeast(100, TimeUnit.MILLISECONDS).until(bp::isDone);

        assertEquals(expected, bp.getException());
    }

    public void testUnpreparedProcess() throws ExecutionException, InterruptedException, TimeoutException {
        // given
        MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> "done");
        BackgroundProcess bp = new StrutsBackgroundProcess(invocation, "Unprepared", Thread.NORM_PRIORITY);

        // when
        executor.submit(bp).get(1000, TimeUnit.MILLISECONDS);

        // then
        assertTrue(bp.isDone());
        assertEquals("Background thread Unprepared has not been prepared!", bp.getException().getMessage());
    }

    public void testToStringBeforePrepareAndAfterDeserialization() throws Exception {
        MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> "done");
        StrutsBackgroundProcess bp = new StrutsBackgroundProcess(invocation, "myProcess", Thread.NORM_PRIORITY);

        assertEquals("StrutsBackgroundProcess { name = myProcess }", bp.toString());

        bp.prepare();
        assertEquals("StrutsBackgroundProcess { name = myProcess }", bp.toString());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(bp);
        }

        StrutsBackgroundProcess deserialized;
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            deserialized = (StrutsBackgroundProcess) ois.readObject();
        }

        assertEquals("StrutsBackgroundProcess { name = myProcess }", deserialized.toString());
        assertNull("deserialized process with null invocation should return null action", deserialized.getAction());
    }

    public void testPrepareFailureDoesNotStartThreadAndRunPreservesException() {
        AtomicInteger runs = new AtomicInteger();
        MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> {
            runs.incrementAndGet();
            return "done";
        });
        invocation.setInvocationContext(ActionContext.getContext());

        StrutsBackgroundProcess bp = new StrutsBackgroundProcess(invocation, "invalidPriority", Thread.MAX_PRIORITY + 1);
        bp.prepare();

        assertTrue(bp.isDone());
        assertTrue(bp.getException() instanceof IllegalArgumentException);
        Exception prepareException = bp.getException();

        // Calling run() after failed prepare() must neither start a stray thread nor overwrite prepare()'s exception
        bp.run();
        bp.run();

        assertSame(prepareException, bp.getException());
        assertTrue(bp.isDone());
        assertEquals(0, runs.get());
    }

    public void testSecondRunWhileRunningIsNoOp() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger runs = new AtomicInteger();
        MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            runs.incrementAndGet();
            return "done";
        });
        invocation.setInvocationContext(ActionContext.getContext());

        StrutsBackgroundProcess bp = new StrutsBackgroundProcess(invocation, "singleStart", Thread.NORM_PRIORITY);
        bp.prepare();
        try {
            bp.run();
            assertTrue("background thread should enter action", entered.await(5, TimeUnit.SECONDS));

            bp.run();
            assertFalse("process must still be running after duplicate run()", bp.isDone());
        } finally {
            release.countDown();
        }

        await().atMost(5, TimeUnit.SECONDS).until(bp::isDone);
        assertEquals("done", bp.getResult());
        assertNull(bp.getException());
        assertEquals(1, runs.get());
    }

    public void testUnpreparedRunPublishesExceptionBeforeDone() throws Exception {
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            for (int i = 0; i < 500; i++) {
                MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> "done");
                StrutsBackgroundProcess bp = new StrutsBackgroundProcess(invocation, "unprepared-" + i, Thread.NORM_PRIORITY);
                CountDownLatch workerReady = new CountDownLatch(1);
                CountDownLatch start = new CountDownLatch(1);
                worker.execute(() -> {
                    workerReady.countDown();
                    try {
                        if (!start.await(5, TimeUnit.SECONDS)) {
                            return;
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    bp.run();
                });
                assertTrue("worker thread did not become ready on iteration " + i,
                    workerReady.await(5, TimeUnit.SECONDS));
                start.countDown();
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (!bp.isDone()) {
                    if (System.nanoTime() > deadline) {
                        fail("Timed out waiting for unprepared process to finish on iteration " + i);
                    }
                    Thread.onSpinWait();
                }
                Exception observed = bp.getException();
                assertNotNull("exception must be published before done=true (iteration " + i + ")", observed);
                assertTrue(observed instanceof IllegalStateException);
            }
        } finally {
            worker.shutdownNow();
            worker.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    public void testStartFailureMarksProcessDoneWithException() {
        RuntimeException startFailure = new RuntimeException("unable to start thread");
        MockActionInvocationWithActionInvoker invocation = new MockActionInvocationWithActionInvoker(() -> "done");
        StrutsBackgroundProcess bp = new StrutsBackgroundProcess(invocation, "startFail", Thread.NORM_PRIORITY) {
            @Override
            Thread createThread(Runnable task) {
                return new Thread(task) {
                    @Override
                    public synchronized void start() {
                        throw startFailure;
                    }
                };
            }
        };

        bp.prepare();
        assertFalse(bp.isDone());

        bp.run();

        assertTrue("failed thread.start() must mark process done", bp.isDone());
        assertSame(startFailure, bp.getException());
    }

    private static class MockActionInvocationWithActionInvoker extends MockActionInvocation {
        private final Callable<String> actionInvoker;

        MockActionInvocationWithActionInvoker(Callable<String> actionInvoker) {
            this.actionInvoker = actionInvoker;
        }

        @Override
        public String invokeActionOnly() throws Exception {
            return actionInvoker.call();
        }
    }

    private static class NotSerializableException extends Exception {
        @SuppressWarnings("unused")
        private final MockHttpServletRequest notSerializableField;

        NotSerializableException(MockHttpServletRequest notSerializableField) {
            this.notSerializableField = notSerializableField;
        }
    }

}

class LockBackgroundProcess extends StrutsBackgroundProcess {

    private final Object lock = LockBackgroundProcess.class;

    public LockBackgroundProcess(ActionInvocation invocation, String name) {
        super(invocation, name, Thread.NORM_PRIORITY);
    }

    @Override
    public void run() {
        synchronized (lock) {
            super.run();
        }
    }
}

class ErrorableBackgroundProcess extends StrutsBackgroundProcess {

    private final Exception afterException;
    private boolean doneAfter;

    public ErrorableBackgroundProcess(ActionInvocation invocation, Exception afterException) {
        super(invocation, "errorabale process", Thread.NORM_PRIORITY);
        this.afterException = afterException;
    }

    @Override
    protected void afterInvocation() throws Exception {
        if (afterException != null) {
            throw afterException;
        } else {
            super.afterInvocation();
            doneAfter = true;
        }
    }

    public boolean isDoneAfter() {
        return doneAfter;
    }
}
