package org.nastya;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class TokenBucket {
    private final BlockingQueue<Object> tokens;

    private final ScheduledExecutorService producer = Executors.newSingleThreadScheduledExecutor(Thread.ofVirtual().factory());

    private volatile boolean shutdown;

    public TokenBucket(long capacity, long refillRate, TimeUnit timeUnit) {
        if (capacity <= 0 || capacity > Integer.MAX_VALUE || refillRate <= 0) {
            throw new IllegalArgumentException();
        }
        this.tokens = new ArrayBlockingQueue<>((int) capacity);
        for (int i = 0; i < capacity; i++) {
            tokens.add(new Object());
        }

        producer.scheduleAtFixedRate(
                this::produce,
                refillRate,
                refillRate,
                timeUnit
        );
    }

    private void produce() {
        tokens.offer(new Object());
    }

    public boolean tryConsume() {
        if (shutdown) {
            return false;
        }
        return tokens.poll() != null;
    }

    public boolean tryConsume(long timeout, TimeUnit timeUnit) throws InterruptedException {
        if (shutdown) {
            return false;
        }
        return tokens.poll(timeout, timeUnit) != null;
    }

    public void consume() throws InterruptedException {
        while (!shutdown){
            Object poll = tokens.poll(100, TimeUnit.MILLISECONDS);

            if (poll != null){
                return;
            }
        }
    }

    public long getAvailableTokens() {
        return tokens.size();
    }

    public boolean shutdown(long timeout, TimeUnit timeUnit) throws InterruptedException {
        synchronized (this){
            if (!shutdown){
                shutdown = true;
                producer.shutdown();
            }
        }
        return producer.awaitTermination(timeout, timeUnit);
    }
}