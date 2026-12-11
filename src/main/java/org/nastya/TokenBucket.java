package org.nastya;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class TokenBucket {
    private final BlockingQueue<Boolean> tokens;

    private final ScheduledExecutorService producer = Executors.newSingleThreadScheduledExecutor(Thread.ofVirtual().factory());

    private final AtomicBoolean shutdown = new AtomicBoolean(false);

    public TokenBucket(long capacity, long refillRate, TimeUnit timeUnit) {
        if (capacity <= 0 || capacity > Integer.MAX_VALUE || refillRate <= 0) {
            throw new IllegalArgumentException();
        }
        this.tokens = new ArrayBlockingQueue<>((int) capacity);
        for (int i = 0; i < capacity; i++) {
            tokens.add(Boolean.TRUE);
        }

        producer.scheduleAtFixedRate(
                this::produce,
                refillRate,
                refillRate,
                timeUnit
        );
    }

    private void produce() {
        if (shutdown.get()) {
            return;
        }
        tokens.offer(true);
    }

    public boolean tryConsume() {
        if (shutdown.get()) {
            return false;
        }
        return tokens.poll() != null;
    }

    public long getAvailableTokens() {
        return tokens.size();
    }

    public boolean shutdown(long timeout, TimeUnit timeUnit) throws InterruptedException {
        if (shutdown.compareAndSet(false, true)) {
            producer.shutdown();
        }
        return producer.awaitTermination(timeout, timeUnit);
    }
}