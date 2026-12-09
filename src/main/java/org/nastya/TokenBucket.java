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
        Bucket bucket = null;
        try {
            bucket = map.compute(key, (k, b) -> {
                if (b == null) {
                    b = new Bucket(capacity, clock.nanoTime());
                }
                b.lock.lock();

                b.lastAccessTime = clock.nanoTime();
                return b;
            });

            refill(bucket);

            if (bucket.tokens > 0) {
                bucket.tokens--;
                return true;
            }
            return false;
        } finally {
            if (bucket != null) {
                bucket.lock.unlock();
            }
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
        Bucket bucket = null;
        try {
            bucket = map.computeIfPresent(key, (k, b) -> {
                b.lock.lock();
                b.lastAccessTime = clock.nanoTime();
                return b;
            });

            if (bucket == null) {
                return capacity;
            }

            refill(bucket);
            return bucket.tokens;
        } finally {
            if (bucket != null) {
                bucket.lock.unlock();
            }
        }
    }

    public boolean shutdown(long timeout, TimeUnit timeUnit) throws InterruptedException {
        if (shutdown.compareAndSet(false, true)) {
            scheduler.shutdown();
        }
        return scheduler.awaitTermination(timeout, timeUnit);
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