package org.nastya;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TokenBucketTest {

    private final List<TokenBucket> buckets = new ArrayList<>();

    @AfterEach
    void tearDown() throws InterruptedException {
        for (TokenBucket bucket : buckets) {
            bucket.shutdown(2, TimeUnit.SECONDS);
        }
    }

    @Test
    void shouldThrowExceptionWhenCapacityIsNotPositive() {
        assertThrows(IllegalArgumentException.class, () -> newBucket(0, 100, TimeUnit.MILLISECONDS));
    }

    @Test
    void shouldThrowExceptionWhenRefillRateIsNotPositive() {
        assertThrows(IllegalArgumentException.class, () -> newBucket(10, 0, TimeUnit.MILLISECONDS));
    }

    @Test
    void shouldStartWithFullBucket() {
        TokenBucket bucket = newBucket(10, 100, TimeUnit.MILLISECONDS);

        assertEquals(10, bucket.getAvailableTokens());
    }

    @Test
    void shouldConsumeAllInitiallyAvailableTokens() {
        TokenBucket bucket = newBucket(5, 1, TimeUnit.SECONDS);

        for (int i = 0; i < 5; i++) {
            assertTrue(bucket.tryConsume());
        }

        assertFalse(bucket.tryConsume());
        assertEquals(0, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateTokenAfterConfiguredInterval() throws InterruptedException {
        TokenBucket bucket = newBucket(1, 50, TimeUnit.MILLISECONDS);

        assertTrue(bucket.tryConsume());
        assertFalse(bucket.tryConsume());

        awaitAtLeast(bucket, 1, 2, TimeUnit.SECONDS);

        assertEquals(1, bucket.getAvailableTokens());
        assertTrue(bucket.tryConsume());
        assertFalse(bucket.tryConsume());
    }

    @Test
    void shouldGenerateMultipleTokensOverSeveralIntervals() throws InterruptedException {
        TokenBucket bucket = newBucket(10, 40, TimeUnit.MILLISECONDS);
        exhaustBucket(bucket, 10);

        awaitAtLeast(bucket, 3, 2, TimeUnit.SECONDS);

        assertTrue(bucket.getAvailableTokens() >= 3);
    }

    @Test
    void shouldNotExceedCapacity() throws InterruptedException {
        TokenBucket bucket = newBucket(5, 20, TimeUnit.MILLISECONDS);

        awaitAtLeast(bucket, 5, 2, TimeUnit.SECONDS);

        TimeUnit.MILLISECONDS.sleep(150);

        assertEquals(5, bucket.getAvailableTokens());
    }

    @Test
    void shouldAddNewTokensToExistingTokens() throws InterruptedException {
        TokenBucket bucket = newBucket(10, 40, TimeUnit.MILLISECONDS);

        for (int i = 0; i < 7; i++) {
            assertTrue(bucket.tryConsume());
        }

        awaitAtLeast(bucket, 6, 2, TimeUnit.SECONDS);

        assertTrue(bucket.getAvailableTokens() >= 6);
        assertTrue(bucket.getAvailableTokens() <= 10);
    }

    @Test
    void shouldNotConsumeTokenWhenBucketIsEmpty() {
        TokenBucket bucket = newBucket(2, 1, TimeUnit.SECONDS);
        exhaustBucket(bucket, 2);

        assertFalse(bucket.tryConsume());
        assertEquals(0, bucket.getAvailableTokens());
    }

    @Test
    void shouldAllowConsumptionAfterRefill() throws InterruptedException {
        TokenBucket bucket = newBucket(1, 50, TimeUnit.MILLISECONDS);

        assertTrue(bucket.tryConsume());
        assertFalse(bucket.tryConsume());

        awaitAtLeast(bucket, 1, 2, TimeUnit.SECONDS);

        assertTrue(bucket.tryConsume());
        assertFalse(bucket.tryConsume());
    }

    @Test
    void shouldMaintainCapacityWhenProducerRunsForLongerTime() throws InterruptedException {
        TokenBucket bucket = newBucket(3, 10, TimeUnit.MILLISECONDS);
        exhaustBucket(bucket, 3);

        awaitAtLeast(bucket, 3, 2, TimeUnit.SECONDS);
        TimeUnit.MILLISECONDS.sleep(100);

        assertEquals(3, bucket.getAvailableTokens());
    }

    @Test
    void shouldWorkWithCapacityOne() throws InterruptedException {
        TokenBucket bucket = newBucket(1, 50, TimeUnit.MILLISECONDS);

        assertTrue(bucket.tryConsume());
        assertFalse(bucket.tryConsume());

        awaitAtLeast(bucket, 1, 2, TimeUnit.SECONDS);

        assertTrue(bucket.tryConsume());
        assertFalse(bucket.tryConsume());
    }

    @Test
    void shouldStopProducingTokensAfterShutdown() throws InterruptedException {
        TokenBucket bucket = newBucket(5, 30, TimeUnit.MILLISECONDS);
        exhaustBucket(bucket, 5);

        assertTrue(bucket.shutdown(2, TimeUnit.SECONDS));
        assertFalse(bucket.tryConsume());

        int tokensAfterShutdown = Math.toIntExact(bucket.getAvailableTokens());
        TimeUnit.MILLISECONDS.sleep(120);

        assertEquals(tokensAfterShutdown, bucket.getAvailableTokens());
    }

    @Test
    void shouldAllowOnlyOneShutdownTransition() throws InterruptedException {
        TokenBucket bucket = newBucket(5, 30, TimeUnit.MILLISECONDS);

        assertTrue(bucket.shutdown(2, TimeUnit.SECONDS));
        assertTrue(bucket.shutdown(2, TimeUnit.SECONDS));
        assertFalse(bucket.tryConsume());
    }

    @Test
    void shouldConsumeTokensSafelyFromMultipleThreads() throws Exception {
        int capacity = 1_000;
        int threadCount = 10;

        TokenBucket bucket = newBucket(capacity, 1, TimeUnit.HOURS);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger consumed = new AtomicInteger();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();

                        while (bucket.tryConsume()) {
                            consumed.incrementAndGet();
                        }
                    } catch (Throwable t) {
                        failure.compareAndSet(null, t);
                    }
                }));
            }

            assertTrue(ready.await(2, TimeUnit.SECONDS));
            start.countDown();

            for (Future<?> future : futures) {
                future.get(2, TimeUnit.SECONDS);
            }

            assertNull(failure.get());
            assertEquals(capacity, consumed.get());
            assertEquals(0, bucket.getAvailableTokens());
        } finally {
            executor.shutdownNow();
        }
    }

    private TokenBucket newBucket(long capacity, long refillRate, TimeUnit timeUnit) {
        TokenBucket bucket = new TokenBucket(capacity, refillRate, timeUnit);
        buckets.add(bucket);
        return bucket;
    }

    private void exhaustBucket(TokenBucket bucket, int capacity) {
        for (int i = 0; i < capacity; i++) {
            assertTrue(bucket.tryConsume());
        }
    }

    private void awaitAtLeast(TokenBucket bucket, int expectedTokens, long timeout, TimeUnit timeUnit) throws InterruptedException {
        long deadline = System.nanoTime() + timeUnit.toNanos(timeout);

        while (bucket.getAvailableTokens() < expectedTokens && System.nanoTime() < deadline) {
            TimeUnit.MILLISECONDS.sleep(1);
        }

        assertTrue(bucket.getAvailableTokens() >= expectedTokens, "Expected at least " + expectedTokens + " tokens, but found " + bucket.getAvailableTokens());
    }
}
