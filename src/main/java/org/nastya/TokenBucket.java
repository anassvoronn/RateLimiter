package org.nastya;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

public class TokenBucket {

    private final Clock clock;
    private final long capacity;
    private final long refillRate;

    private final Map<String, Bucket> map;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofVirtual().factory());

    private final AtomicBoolean shutdown = new AtomicBoolean(false);

    public TokenBucket(long capacity, long refillRate, Clock clock, Map<String, Bucket> map,
                       long cleanupInterval, TimeUnit cleanupIntervalTimeUnit,
                       long bucketExpirationTime, TimeUnit bucketExpirationTimeUnit) {
        if (capacity <= 0 || refillRate <= 0 || cleanupInterval <= 0 || bucketExpirationTime <= 0) {
            throw new IllegalArgumentException();
        }

        this.clock = clock;
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.map = map;

        long expirationNanos = bucketExpirationTimeUnit.toNanos(bucketExpirationTime);
        long minExpirationNanos = Math.multiplyExact(capacity, refillRate);

        if (expirationNanos < minExpirationNanos) {
            throw new IllegalArgumentException("Expiration time cannot be less than full refill time: " + minExpirationNanos + " nanoseconds");
        }

        scheduler.scheduleWithFixedDelay(
                () -> cleanup(bucketExpirationTime, bucketExpirationTimeUnit),
                cleanupInterval,
                cleanupInterval,
                cleanupIntervalTimeUnit
        );
    }

    public boolean tryConsume(String key) {
        if (shutdown.get()) {
            return false;
        }

        Bucket bucket = map.compute(key, (k, b) -> {
            if (b == null) {
                return new Bucket(capacity, clock.nanoTime());
            }

            b.lastAccessTime = clock.nanoTime();
            return b;
        });

        bucket.lock.lock();
        try {
            refill(bucket);

            if (bucket.tokens > 0) {
                bucket.tokens--;
                return true;
            }
            return false;
        } finally {
            bucket.lock.unlock();
        }

    }

    private void refill(Bucket bucket) {
        long now = clock.nanoTime();

        long elapsedTime = now - bucket.refillTime;
        long newTokens = elapsedTime / refillRate;

        if (newTokens > 0) {
            if (bucket.tokens + newTokens >= capacity) {
                bucket.tokens = capacity;
            } else {
                bucket.tokens += newTokens;
            }
            bucket.refillTime += newTokens * refillRate;
        }
    }

    public long getAvailableTokens(String key) {
        if (shutdown.get()) {
            return 0;
        }

        Bucket bucket = map.computeIfPresent(key, (k, b) -> {
            b.lastAccessTime = clock.nanoTime();
            return b;
        });

        if (bucket == null) {
            return capacity;
        }

        bucket.lock.lock();
        try {
            refill(bucket);
            return bucket.tokens;
        } finally {
            bucket.lock.unlock();
        }
    }

    public void shutdown() {
        if (shutdown.compareAndSet(false, true)) {
            scheduler.shutdown();
        }

        boolean interrupted = false;

        while (!scheduler.isTerminated()) {
            try {
                scheduler.awaitTermination(1, TimeUnit.DAYS);
            } catch (InterruptedException e) {
                interrupted = true;
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void cleanup(long expirationTime, TimeUnit timeUnit) {
        if (shutdown.get()) {
            return;
        }

        long now = clock.nanoTime();
        long expirationNanos = timeUnit.toNanos(expirationTime);

        map.forEach((key, bucket) -> {
            if (bucket.lock.tryLock()) {
                try {
                    if (now - bucket.lastAccessTime >= expirationNanos) {
                        map.remove(key, bucket);
                    }
                } finally {
                    bucket.lock.unlock();
                }
            }
        });
    }

    public static class Bucket {
        private long tokens;
        private long refillTime;
        private long lastAccessTime;

        private final ReentrantLock lock = new ReentrantLock();

        private Bucket(long capacity, long time) {
            this.tokens = capacity;
            this.refillTime = time;
            this.lastAccessTime = time;
        }
    }
}