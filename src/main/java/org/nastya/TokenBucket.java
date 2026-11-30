package org.nastya;

import java.util.concurrent.atomic.AtomicLong;

public class TokenBucket {
    private final Clock clock;
    private final long capacity;
    private final long refillRate;
    private final AtomicLong tokens;
    private final AtomicLong refillTime;

    public TokenBucket( long capacity, long refillRate, Clock clock) {
        this.clock = clock;
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.tokens = new AtomicLong(capacity);
        this.refillTime = new AtomicLong(clock.nanoTime());
    }

    public synchronized boolean tryConsume() {
        refill();
        if (tokens.get() > 0) {
            tokens.compareAndSet(tokens.get(), tokens.get() - 1);
            return true;
        }
        return false;
    }

    private synchronized void refill() {
        long now = clock.nanoTime();

        long elapsedTime = now - refillTime.get();
        long newTokens = elapsedTime / refillRate;

        if (newTokens > 0) {
            long updatedRefillTime = refillTime.get() + newTokens * refillRate;

            if (refillTime.compareAndSet(refillTime.get(), updatedRefillTime)) {
                long currentTokens = tokens.get();
                tokens.set(Math.min(capacity, currentTokens + newTokens));
            }
        }

    }

    public synchronized long getAvailableTokens() {
        refill();
        return tokens.get();
    }
}