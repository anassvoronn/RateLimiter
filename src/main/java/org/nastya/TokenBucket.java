package org.nastya;

import java.util.concurrent.locks.ReentrantLock;

public class TokenBucket {
    private final Clock clock;
    private final long capacity;
    private final long refillRate;
    private long tokens;
    private long refillTime;

    private final ReentrantLock lock = new ReentrantLock();

    public TokenBucket(long capacity, long refillRate, Clock clock) {
        this.clock = clock;
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.tokens = capacity;
        this.refillTime = clock.nanoTime();
    }

    public boolean tryConsume() {
        lock.lock();
        try {
            refill();
            if (tokens > 0) {
                tokens--;
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }

    }

    private void refill() {
        long now = clock.nanoTime();

        long elapsedTime = now - refillTime;
        long newTokens = elapsedTime / refillRate;

        if (newTokens > 0) {
            if (tokens + newTokens >= capacity) {
                tokens = capacity;
            } else {
                tokens += newTokens;
            }
            refillTime += newTokens * refillRate;
        }

    }

    public long getAvailableTokens() {
        lock.lock();
        try {
            refill();
            return tokens;
        } finally {
            lock.unlock();
        }
    }
}