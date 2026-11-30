package org.nastya;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class Main {

    static void main(String[] args) throws InterruptedException {
        //TokenBucket tokenBucket = new TokenBucket(10000000L, TimeUnit.MICROSECONDS.toNanos(333));

        Thread.sleep(5000);

        //System.out.println(tokenBucket.getAvailableTokens());
    }
}