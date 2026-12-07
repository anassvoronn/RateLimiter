package org.nastya;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class TokenBucket {

    private final Clock clock;
    private final long capacity;
    private final long refillRate;

    private final Map<String, Bucket> map;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofVirtual().factory());

    private boolean shutdown = false;

    private final ReentrantReadWriteLock reentrantReadWriteLock = new ReentrantReadWriteLock();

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

        scheduler.scheduleWithFixedDelay(
                () -> cleanup(bucketExpirationTime, bucketExpirationTimeUnit),
                cleanupInterval,
                cleanupInterval,
                cleanupIntervalTimeUnit
        );
    }

    public boolean tryConsume(String key) {
        reentrantReadWriteLock.readLock().lock();
        try {
            if (shutdown) {
                return false;
            }

            Bucket bucket = map.computeIfAbsent(key, _ -> new Bucket(capacity, clock.nanoTime()));

            bucket.lock.lock();
            try {
                bucket.lastAccessTime = clock.nanoTime();

                refill(bucket);

                if (bucket.tokens > 0) {
                    bucket.tokens--;
                    return true;
                }

                return false;
            } finally {
                bucket.lock.unlock();
            }
        } finally {
            reentrantReadWriteLock.readLock().unlock();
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
        reentrantReadWriteLock.readLock().lock();
        try {
            if (shutdown) {
                return 0;
            }

            Bucket bucket = map.get(key);

            if (bucket == null) {
                return capacity;
            }

            bucket.lock.lock();
            try {
                bucket.lastAccessTime = clock.nanoTime();

                refill(bucket);

                return bucket.tokens;
            } finally {
                bucket.lock.unlock();
            }
        } finally {
            reentrantReadWriteLock.readLock().unlock();
        }
    }

    public void shutdown() {
        reentrantReadWriteLock.writeLock().lock();
        try {
            if (!shutdown) {
                shutdown = true;
                scheduler.shutdown();
            }
        } finally {
            reentrantReadWriteLock.writeLock().unlock();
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
        reentrantReadWriteLock.writeLock().lock();
        try {
            if (shutdown) {
                return;
            }

            long now = clock.nanoTime();
            long expirationNanos = timeUnit.toNanos(expirationTime);

            map.forEach((key, bucket) -> {
                if (now - bucket.lastAccessTime >= expirationNanos) {
                    map.remove(key, bucket);
                }
            });
        } finally {
            reentrantReadWriteLock.writeLock().unlock();
        }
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