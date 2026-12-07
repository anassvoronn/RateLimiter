package org.nastya;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class TokenBucketTest {

    private Clock clock;
    private AtomicLong currentTime;
    private TokenBucket bucket;
    private Map<String, TokenBucket.Bucket> map;

    private static final long REFILL_RATE = TimeUnit.MICROSECONDS.toNanos(500);

    @BeforeEach
    void setUp() {
        clock = mock(Clock.class);
        currentTime = new AtomicLong(0);
        map = new ConcurrentHashMap<>();

        when(clock.nanoTime()).thenAnswer(_ -> currentTime.get());
    }

    @AfterEach
    void tearDown() {
        if (bucket != null) {
            bucket.shutdown();
        }
    }

    @Test
    void shouldGenerateOneTokenIn500MicrosecondsAndShutdown() {
        bucket = createBucket();

        exhaustBucket(bucket, "user-1", 100_000);

        advanceTime(500, TimeUnit.MICROSECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-1"));

        verifyShutdown("user-1");
    }

    @Test
    void shouldGenerateTwoTokensInOneMillisecondAndShutdown() {
        bucket = createBucket();

        exhaustBucket(bucket, "user-2", 100_000);

        advanceTime(1, TimeUnit.MILLISECONDS);

        assertEquals(2, bucket.getAvailableTokens("user-2"));

        verifyShutdown("user-2");
    }

    @Test
    void shouldGenerateTwoThousandTokensInOneSecondAndShutdown() {
        bucket = createBucket();

        exhaustBucket(bucket, "user-3", 100_000);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(2_000, bucket.getAvailableTokens("user-3"));

        verifyShutdown("user-3");
    }

    @Test
    void shouldGenerateFourteenThousandTokensInSevenSecondsAndShutdown() {
        bucket = createBucket();

        exhaustBucket(bucket, "user-4", 100_000);

        advanceTime(7, TimeUnit.SECONDS);

        assertEquals(14_000, bucket.getAvailableTokens("user-4"));

        verifyShutdown("user-4");
    }

    @Test
    void shouldNotExceedCapacityAfterOneMinuteAndShutdown() {
        bucket = createBucket();

        exhaustBucket(bucket, "user-5", 100_000);

        advanceTime(1, TimeUnit.MINUTES);

        assertEquals(100_000, bucket.getAvailableTokens("user-5"));

        verifyShutdown("user-5");
    }

    @Test
    void shouldGenerateOneTokenPerMicrosecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-1", 100_000);

        advanceTime(1, TimeUnit.MICROSECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-1"));
    }

    @Test
    void shouldGenerateTenTokensInTenMicroseconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-2", 100_000);

        advanceTime(10, TimeUnit.MICROSECONDS);

        assertEquals(10, bucket.getAvailableTokens("user-2"));
    }

    @Test
    void shouldGenerateOneThousandTokensInOneMillisecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-3", 100_000);

        advanceTime(1, TimeUnit.MILLISECONDS);

        assertEquals(1_000, bucket.getAvailableTokens("user-3"));
    }

    @Test
    void shouldGenerateTenThousandTokensInTenMilliseconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-4", 100_000);

        advanceTime(10, TimeUnit.MILLISECONDS);

        assertEquals(10_000, bucket.getAvailableTokens("user-4"));
    }

    @Test
    void shouldGenerateFiveTokensInOneMillisecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(200),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-5", 100_000);

        advanceTime(1, TimeUnit.MILLISECONDS);

        assertEquals(5, bucket.getAvailableTokens("user-5"));
    }

    @Test
    void shouldGenerateFiftyTokensInTenMilliseconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(200),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-6", 100_000);

        advanceTime(10, TimeUnit.MILLISECONDS);

        assertEquals(50, bucket.getAvailableTokens("user-6"));
    }

    @Test
    void shouldGenerateFourTokensInOneSecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-7", 100_000);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(4, bucket.getAvailableTokens("user-7"));
    }

    @Test
    void shouldGenerateTwentyTokensInFiveSeconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-8", 100_000);

        advanceTime(5, TimeUnit.SECONDS);

        assertEquals(20, bucket.getAvailableTokens("user-8"));
    }

    @Test
    void shouldGenerateFortyTokensInTenSeconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-9", 100_000);

        advanceTime(10, TimeUnit.SECONDS);

        assertEquals(40, bucket.getAvailableTokens("user-9"));
    }

    @Test
    void shouldGenerateTwoHundredFortyTokensInOneMinute() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-10", 100_000);

        advanceTime(1, TimeUnit.MINUTES);

        assertEquals(240, bucket.getAvailableTokens("user-10"));
    }

    @Test
    void shouldGenerateOneThousandTwoHundredTokensInFiveMinutes() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-11", 100_000);

        advanceTime(5, TimeUnit.MINUTES);

        assertEquals(1_200, bucket.getAvailableTokens("user-11"));
    }

    @Test
    void shouldGenerateFourteenThousandFourHundredTokensInOneHour() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-12", 100_000);

        advanceTime(1, TimeUnit.HOURS);

        assertEquals(14_400, bucket.getAvailableTokens("user-12"));
    }

    @Test
    void shouldGenerateSeventyTwoThousandTokensInFiveHours() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-13", 100_000);

        advanceTime(5, TimeUnit.HOURS);

        assertEquals(72_000, bucket.getAvailableTokens("user-13"));
    }

    @Test
    void shouldGenerateEightTokensInOneSecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(125),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-14", 100_000);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(8, bucket.getAvailableTokens("user-14"));
    }

    @Test
    void shouldGenerateEightyTokensInTenSeconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(125),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-15", 100_000);

        advanceTime(10, TimeUnit.SECONDS);

        assertEquals(80, bucket.getAvailableTokens("user-15"));
    }

    @Test
    void shouldGenerateThreeTokensInSixHours() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.HOURS.toNanos(2),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-16", 100_000);

        advanceTime(6, TimeUnit.HOURS);

        assertEquals(3, bucket.getAvailableTokens("user-16"));
    }

    @Test
    void shouldGenerateTwelveTokensInTwentyFourHours() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.HOURS.toNanos(2),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-17", 100_000);

        advanceTime(24, TimeUnit.HOURS);

        assertEquals(12, bucket.getAvailableTokens("user-17"));
    }

    @Test
    void shouldGenerateOneTokenEveryTwoHours() {
        TokenBucket bucket = new TokenBucket(
                100,
                TimeUnit.HOURS.toNanos(2),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-18", 100);

        advanceTime(1, TimeUnit.HOURS);

        assertEquals(0, bucket.getAvailableTokens("user-18"));

        advanceTime(1, TimeUnit.HOURS);

        assertEquals(1, bucket.getAvailableTokens("user-18"));
    }

    @Test
    void shouldPreserveRemainingTimeBetweenRefills() {
        TokenBucket bucket = new TokenBucket(
                100,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-19", 100);

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(0, bucket.getAvailableTokens("user-19"));

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-19"));
    }

    @Test
    void shouldNotGenerateTokensWithoutElapsedTime() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-20", 10);

        assertEquals(0, bucket.getAvailableTokens("user-20"));
    }

    @Test
    void shouldNotGenerateTokenBeforeRefillInterval() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-21", 10);

        advanceTime(999, TimeUnit.MILLISECONDS);

        assertEquals(0, bucket.getAvailableTokens("user-21"));
    }

    @Test
    void shouldGenerateTokenAtExactRefillInterval() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-22", 10);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-22"));
    }

    @Test
    void shouldGenerateMultipleTokensAfterSeveralIntervals() {
        TokenBucket bucket = new TokenBucket(
                100,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-23", 100);

        advanceTime(7, TimeUnit.SECONDS);

        assertEquals(7, bucket.getAvailableTokens("user-23"));
    }

    @Test
    void shouldAddNewTokensToExistingTokens() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        for (int i = 0; i < 7; i++) {
            assertTrue(bucket.tryConsume("user-24"));
        }

        advanceTime(3, TimeUnit.SECONDS);

        assertEquals(6, bucket.getAvailableTokens("user-24"));
    }

    @Test
    void shouldNotExceedCapacity() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-25", 10);

        advanceTime(100, TimeUnit.SECONDS);

        assertEquals(10, bucket.getAvailableTokens("user-25"));
    }

    @Test
    void shouldNotGenerateExtraTokensAfterCapacityIsReached() {
        TokenBucket bucket = new TokenBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-26", 5);

        advanceTime(100, TimeUnit.SECONDS);

        assertEquals(5, bucket.getAvailableTokens("user-26"));

        exhaustBucket(bucket, "user-26", 5);

        assertFalse(bucket.tryConsume("user-26"));
    }

    @Test
    void shouldNotConsumeTokenWhenBucketIsEmpty() {
        TokenBucket bucket = new TokenBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-27", 5);

        assertFalse(bucket.tryConsume("user-27"));
        assertEquals(0, bucket.getAvailableTokens("user-27"));
    }

    @Test
    void shouldAllowConsumptionAfterRefill() {
        TokenBucket bucket = new TokenBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-29", 5);

        advanceTime(1, TimeUnit.SECONDS);

        assertTrue(bucket.tryConsume("user-29"));
        assertEquals(0, bucket.getAvailableTokens("user-29"));
    }

    @Test
    void shouldNotRefillTooEarlyAfterPartialRefill() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-30", 10);

        advanceTime(1500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-30"));

        advanceTime(499, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-30"));

        advanceTime(1, TimeUnit.MILLISECONDS);

        assertEquals(2, bucket.getAvailableTokens("user-30"));
    }

    @Test
    void shouldPreserveTimeAfterRepeatedGetAvailableTokensCalls() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-31", 10);

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(0, bucket.getAvailableTokens("user-31"));
        assertEquals(0, bucket.getAvailableTokens("user-31"));
        assertEquals(0, bucket.getAvailableTokens("user-31"));

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-31"));
    }

    @Test
    void shouldAccumulateTimeAcrossMultipleSmallIntervals() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-32", 10);

        advanceTime(300, TimeUnit.MILLISECONDS);
        assertEquals(0, bucket.getAvailableTokens("user-32"));

        advanceTime(300, TimeUnit.MILLISECONDS);
        assertEquals(0, bucket.getAvailableTokens("user-32"));

        advanceTime(400, TimeUnit.MILLISECONDS);
        assertEquals(1, bucket.getAvailableTokens("user-32"));
    }

    @Test
    void shouldWorkWithCapacityOne() {
        TokenBucket bucket = new TokenBucket(
                1,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        assertTrue(bucket.tryConsume("user-34"));
        assertFalse(bucket.tryConsume("user-34"));

        advanceTime(1, TimeUnit.SECONDS);

        assertTrue(bucket.tryConsume("user-34"));
        assertFalse(bucket.tryConsume("user-34"));
    }

    @Test
    void shouldConsumeAllTokensGeneratedAfterSeveralIntervals() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-35", 10);

        advanceTime(5, TimeUnit.SECONDS);

        for (int i = 0; i < 5; i++) {
            assertTrue(bucket.tryConsume("user-35"));
        }

        assertFalse(bucket.tryConsume("user-35"));
    }

    @Test
    void shouldPreserveRemainingTimeWhenConsumingTokens() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-36", 9);

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertTrue(bucket.tryConsume("user-36"));

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-36"));
    }


    @Test
    void shouldMaintainSeparateBucketsForDifferentKeys() {
        TokenBucket bucket = new TokenBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        assertTrue(bucket.tryConsume("user-1"));
        assertTrue(bucket.tryConsume("user-1"));
        assertTrue(bucket.tryConsume("user-2"));

        assertEquals(3, bucket.getAvailableTokens("user-1"));
        assertEquals(4, bucket.getAvailableTokens("user-2"));
        assertEquals(5, bucket.getAvailableTokens("user-3"));
    }

    @Test
    void shouldUseSameBucketForRepeatedKey() {
        TokenBucket bucket = new TokenBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        assertTrue(bucket.tryConsume("user-1"));
        assertTrue(bucket.tryConsume("user-1"));
        assertTrue(bucket.tryConsume("user-1"));
        assertTrue(bucket.tryConsume("user-1"));
        assertTrue(bucket.tryConsume("user-1"));

        assertFalse(bucket.tryConsume("user-1"));
        assertEquals(0, bucket.getAvailableTokens("user-1"));
    }

    @Test
    void shouldRefillOnlyBucketForRequestedKey() {
        TokenBucket bucket = new TokenBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        exhaustBucket(bucket, "user-1", 5);
        exhaustBucket(bucket, "user-2", 5);

        advanceTime(2, TimeUnit.SECONDS);

        assertEquals(2, bucket.getAvailableTokens("user-1"));
        assertEquals(2, bucket.getAvailableTokens("user-2"));

        assertEquals(5, bucket.getAvailableTokens("user-3"));
    }

    @Test
    void shouldAllowDifferentKeysToBeConsumedIndependently() {
        TokenBucket bucket = new TokenBucket(
                1,
                TimeUnit.SECONDS.toNanos(1),
                clock, new ConcurrentHashMap<>()
        );

        assertTrue(bucket.tryConsume("user-1"));
        assertFalse(bucket.tryConsume("user-1"));

        assertTrue(bucket.tryConsume("user-2"));
        assertFalse(bucket.tryConsume("user-2"));
    }

    private void advanceTime(long count, TimeUnit unit) {
        currentTime.addAndGet(unit.toNanos(count));
    }

    private void exhaustBucket(TokenBucket bucket, String key, int capacity) {
        for (int i = 0; i < capacity; i++) {
            assertTrue(bucket.tryConsume(key));
        }
    }

    private TokenBucket createBucket() {
        return new TokenBucket(
                100_000,
                REFILL_RATE,
                clock,
                map
        );
    }

    private void verifyShutdown(String key) {
        bucket.shutdown();

        assertFalse(bucket.tryConsume(key));
        assertFalse(bucket.tryConsume("new-user"));

        assertEquals(0, bucket.getAvailableTokens(key));
        assertEquals(0, bucket.getAvailableTokens("new-user"));

        assertEquals(1, map.size());
    }
}