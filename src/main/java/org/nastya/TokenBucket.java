package org.nastya;

import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

public class TokenBucket {

    private final Clock clock;
    private final long capacity;
    private final long refillRate;

    private final Map<String, Bucket> map;

    public TokenBucket(long capacity, long refillRate, Clock clock, Map<String, Bucket> map) {
        this.clock = clock;
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.map = map;
    }

    public boolean tryConsume(String key) {
        Bucket bucket = map.computeIfAbsent(key, _ -> new Bucket(capacity, clock.nanoTime()));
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
        Bucket bucket = map.get(key);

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

    private static class Bucket {
        private long tokens;
        private long refillTime;

        private final ReentrantLock lock = new ReentrantLock();

        private Bucket(long capacity, long refillTime) {
            this.tokens = capacity;
            this.refillTime = refillTime;
        }
    }
}