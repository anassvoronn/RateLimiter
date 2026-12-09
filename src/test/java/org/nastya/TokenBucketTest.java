package org.nastya;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class TokenBucketTest {

    private Clock clock;
    private AtomicLong currentTime;
    private TokenBucket bucket;
    private Map<String, TokenBucket.Bucket> map;
    private List<TokenBucket> buckets;

    private static final long REFILL_RATE = TimeUnit.MICROSECONDS.toNanos(500);

    @BeforeEach
    void setUp() {
        clock = mock(Clock.class);
        currentTime = new AtomicLong(0);
        map = new ConcurrentHashMap<>();
        buckets = new ArrayList<>();

        when(clock.nanoTime()).thenAnswer(_ -> currentTime.get());
    }

    @AfterEach
    void tearDown() {
        buckets.forEach(TokenBucket::shutdown);
    }

    @Test
    void shouldThrowExceptionWhenExpirationIsLessThanFullRefillTime() {
        assertThrows(IllegalArgumentException.class, () ->
                new TokenBucket(
                        10,
                        TimeUnit.SECONDS.toNanos(2),
                        clock,
                        map,
                        1,
                        TimeUnit.SECONDS,
                        19,
                        TimeUnit.SECONDS
                )
        );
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
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                31, TimeUnit.SECONDS,
                101, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-1", 100_000);

        advanceTime(1, TimeUnit.MICROSECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-1"));
    }

    @Test
    void shouldGenerateTenTokensInTenMicroseconds() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                32, TimeUnit.SECONDS,
                102, TimeUnit.MILLISECONDS
        );

        exhaustBucket(bucket, "user-2", 100_000);

        advanceTime(10, TimeUnit.MICROSECONDS);

        assertEquals(10, bucket.getAvailableTokens("user-2"));
    }

    @Test
    void shouldGenerateOneThousandTokensInOneMillisecond() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                33, TimeUnit.SECONDS,
                103, TimeUnit.SECONDS
        );

        exhaustBucket(bucket, "user-3", 100_000);

        advanceTime(1, TimeUnit.MILLISECONDS);

        assertEquals(1_000, bucket.getAvailableTokens("user-3"));
    }

    @Test
    void shouldGenerateTenThousandTokensInTenMilliseconds() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                34, TimeUnit.SECONDS,
                104, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-4", 100_000);

        advanceTime(10, TimeUnit.MILLISECONDS);

        assertEquals(10_000, bucket.getAvailableTokens("user-4"));
    }

    @Test
    void shouldGenerateFiveTokensInOneMillisecond() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(200),
                35, TimeUnit.SECONDS,
                105, TimeUnit.MILLISECONDS
        );

        exhaustBucket(bucket, "user-5", 100_000);

        advanceTime(1, TimeUnit.MILLISECONDS);

        assertEquals(5, bucket.getAvailableTokens("user-5"));
    }

    @Test
    void shouldGenerateFiftyTokensInTenMilliseconds() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(200),
                36, TimeUnit.SECONDS,
                106, TimeUnit.SECONDS
        );

        exhaustBucket(bucket, "user-6", 100_000);

        advanceTime(10, TimeUnit.MILLISECONDS);

        assertEquals(50, bucket.getAvailableTokens("user-6"));
    }

    @Test
    void shouldGenerateFourTokensInOneSecond() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                37, TimeUnit.SECONDS,
                107, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-7", 100_000);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(4, bucket.getAvailableTokens("user-7"));
    }

    @Test
    void shouldGenerateTwentyTokensInFiveSeconds() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                38, TimeUnit.SECONDS,
                108, TimeUnit.MILLISECONDS
        );

        exhaustBucket(bucket, "user-8", 100_000);

        advanceTime(5, TimeUnit.SECONDS);

        assertEquals(20, bucket.getAvailableTokens("user-8"));
    }

    @Test
    void shouldGenerateFortyTokensInTenSeconds() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                39, TimeUnit.SECONDS,
                109, TimeUnit.SECONDS
        );

        exhaustBucket(bucket, "user-9", 100_000);

        advanceTime(10, TimeUnit.SECONDS);

        assertEquals(40, bucket.getAvailableTokens("user-9"));
    }

    @Test
    void shouldGenerateTwoHundredFortyTokensInOneMinute() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                40, TimeUnit.SECONDS,
                110, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-10", 100_000);

        advanceTime(1, TimeUnit.MINUTES);

        assertEquals(240, bucket.getAvailableTokens("user-10"));
    }

    @Test
    void shouldGenerateOneThousandTwoHundredTokensInFiveMinutes() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                41, TimeUnit.SECONDS,
                111, TimeUnit.MILLISECONDS
        );

        exhaustBucket(bucket, "user-11", 100_000);

        advanceTime(5, TimeUnit.MINUTES);

        assertEquals(1_200, bucket.getAvailableTokens("user-11"));
    }

    @Test
    void shouldGenerateFourteenThousandFourHundredTokensInOneHour() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                42, TimeUnit.SECONDS,
                112, TimeUnit.SECONDS
        );

        exhaustBucket(bucket, "user-12", 100_000);

        advanceTime(1, TimeUnit.HOURS);

        assertEquals(14_400, bucket.getAvailableTokens("user-12"));
    }

    @Test
    void shouldGenerateSeventyTwoThousandTokensInFiveHours() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                43, TimeUnit.SECONDS,
                113, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-13", 100_000);

        advanceTime(5, TimeUnit.HOURS);

        assertEquals(72_000, bucket.getAvailableTokens("user-13"));
    }

    @Test
    void shouldGenerateEightTokensInOneSecond() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(125),
                44, TimeUnit.SECONDS,
                114, TimeUnit.MILLISECONDS
        );

        exhaustBucket(bucket, "user-14", 100_000);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(8, bucket.getAvailableTokens("user-14"));
    }

    @Test
    void shouldGenerateEightyTokensInTenSeconds() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(125),
                45, TimeUnit.SECONDS,
                115, TimeUnit.SECONDS
        );

        exhaustBucket(bucket, "user-15", 100_000);

        advanceTime(10, TimeUnit.SECONDS);

        assertEquals(80, bucket.getAvailableTokens("user-15"));
    }

    @Test
    void shouldGenerateThreeTokensInSixHours() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.HOURS.toNanos(2),
                46, TimeUnit.SECONDS,
                116, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-16", 100_000);

        advanceTime(6, TimeUnit.HOURS);

        assertEquals(3, bucket.getAvailableTokens("user-16"));
    }

    @Test
    void shouldGenerateTwelveTokensInTwentyFourHours() {
        TokenBucket bucket = createBucket(
                100_000,
                TimeUnit.HOURS.toNanos(2),
                47, TimeUnit.SECONDS,
                117, TimeUnit.MILLISECONDS
        );

        exhaustBucket(bucket, "user-17", 100_000);

        advanceTime(24, TimeUnit.HOURS);

        assertEquals(12, bucket.getAvailableTokens("user-17"));
    }

    @Test
    void shouldGenerateOneTokenEveryTwoHours() {
        TokenBucket bucket = createBucket(
                100,
                TimeUnit.HOURS.toNanos(2),
                48, TimeUnit.SECONDS,
                118, TimeUnit.SECONDS
        );

        exhaustBucket(bucket, "user-18", 100);

        advanceTime(1, TimeUnit.HOURS);

        assertEquals(0, bucket.getAvailableTokens("user-18"));

        advanceTime(1, TimeUnit.HOURS);

        assertEquals(1, bucket.getAvailableTokens("user-18"));
    }

    @Test
    void shouldPreserveRemainingTimeBetweenRefills() {
        TokenBucket bucket = createBucket(
                100,
                TimeUnit.SECONDS.toNanos(1),
                49, TimeUnit.SECONDS,
                119, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-19", 100);

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(0, bucket.getAvailableTokens("user-19"));

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-19"));
    }

    @Test
    void shouldNotGenerateTokensWithoutElapsedTime() {
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                50, TimeUnit.SECONDS,
                120, TimeUnit.MILLISECONDS
        );

        exhaustBucket(bucket, "user-20", 10);

        assertEquals(0, bucket.getAvailableTokens("user-20"));
    }

    @Test
    void shouldNotGenerateTokenBeforeRefillInterval() {
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                51, TimeUnit.SECONDS,
                121, TimeUnit.SECONDS
        );

        exhaustBucket(bucket, "user-21", 10);

        advanceTime(999, TimeUnit.MILLISECONDS);

        assertEquals(0, bucket.getAvailableTokens("user-21"));
    }

    @Test
    void shouldGenerateTokenAtExactRefillInterval() {
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                52, TimeUnit.SECONDS,
                122, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-22", 10);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-22"));
    }

    @Test
    void shouldGenerateMultipleTokensAfterSeveralIntervals() {
        TokenBucket bucket = createBucket(
                100,
                TimeUnit.SECONDS.toNanos(1),
                53, TimeUnit.SECONDS,
                123, TimeUnit.MILLISECONDS
        );

        exhaustBucket(bucket, "user-23", 100);

        advanceTime(7, TimeUnit.SECONDS);

        assertEquals(7, bucket.getAvailableTokens("user-23"));
    }

    @Test
    void shouldAddNewTokensToExistingTokens() {
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                54, TimeUnit.SECONDS,
                124, TimeUnit.SECONDS
        );

        for (int i = 0; i < 7; i++) {
            assertTrue(bucket.tryConsume("user-24"));
        }

        advanceTime(3, TimeUnit.SECONDS);

        assertEquals(6, bucket.getAvailableTokens("user-24"));
    }

    @Test
    void shouldNotExceedCapacity() {
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                55, TimeUnit.SECONDS,
                125, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-25", 10);

        advanceTime(100, TimeUnit.SECONDS);

        assertEquals(10, bucket.getAvailableTokens("user-25"));
    }

    @Test
    void shouldNotGenerateExtraTokensAfterCapacityIsReached() {
        TokenBucket bucket = createBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                56, TimeUnit.SECONDS,
                126, TimeUnit.MILLISECONDS
        );

        exhaustBucket(bucket, "user-26", 5);

        advanceTime(100, TimeUnit.SECONDS);

        assertEquals(5, bucket.getAvailableTokens("user-26"));

        exhaustBucket(bucket, "user-26", 5);

        assertFalse(bucket.tryConsume("user-26"));
    }

    @Test
    void shouldNotConsumeTokenWhenBucketIsEmpty() {
        TokenBucket bucket = createBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                57, TimeUnit.SECONDS,
                127, TimeUnit.SECONDS
        );

        exhaustBucket(bucket, "user-27", 5);

        assertFalse(bucket.tryConsume("user-27"));
        assertEquals(0, bucket.getAvailableTokens("user-27"));
    }

    @Test
    void shouldAllowConsumptionAfterRefill() {
        TokenBucket bucket = createBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                58, TimeUnit.SECONDS,
                128, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-29", 5);

        advanceTime(1, TimeUnit.SECONDS);

        assertTrue(bucket.tryConsume("user-29"));
        assertEquals(0, bucket.getAvailableTokens("user-29"));
    }

    @Test
    void shouldNotRefillTooEarlyAfterPartialRefill() {
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                59, TimeUnit.SECONDS,
                129, TimeUnit.MILLISECONDS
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
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                60, TimeUnit.SECONDS,
                130, TimeUnit.SECONDS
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
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                61, TimeUnit.SECONDS,
                131, TimeUnit.MICROSECONDS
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
        TokenBucket bucket = createBucket(
                1,
                TimeUnit.SECONDS.toNanos(1),
                62, TimeUnit.SECONDS,
                132, TimeUnit.MILLISECONDS
        );

        assertTrue(bucket.tryConsume("user-34"));
        assertFalse(bucket.tryConsume("user-34"));

        advanceTime(1, TimeUnit.SECONDS);

        assertTrue(bucket.tryConsume("user-34"));
        assertFalse(bucket.tryConsume("user-34"));
    }

    @Test
    void shouldConsumeAllTokensGeneratedAfterSeveralIntervals() {
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                63, TimeUnit.SECONDS,
                133, TimeUnit.SECONDS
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
        TokenBucket bucket = createBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                64, TimeUnit.SECONDS,
                134, TimeUnit.MICROSECONDS
        );

        exhaustBucket(bucket, "user-36", 9);

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertTrue(bucket.tryConsume("user-36"));

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens("user-36"));
    }


    @Test
    void shouldMaintainSeparateBucketsForDifferentKeys() {
        TokenBucket bucket = createBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                65, TimeUnit.SECONDS,
                135, TimeUnit.MILLISECONDS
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
        TokenBucket bucket = createBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                66, TimeUnit.SECONDS,
                136, TimeUnit.SECONDS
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
        TokenBucket bucket = createBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                67, TimeUnit.SECONDS,
                137, TimeUnit.MICROSECONDS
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
        TokenBucket bucket = createBucket(
                1,
                TimeUnit.SECONDS.toNanos(1),
                68, TimeUnit.SECONDS,
                138, TimeUnit.MILLISECONDS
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
        return createBucket(
                100_000,
                REFILL_RATE,
                45, TimeUnit.SECONDS,
                30, TimeUnit.SECONDS
        );
    }

    private TokenBucket createBucket(long capacity,
                                     long refillRate,
                                     long cleanupInterval,
                                     TimeUnit cleanupIntervalUnit,
                                     long bucketExpirationTime,
                                     TimeUnit bucketExpirationTimeUnit) {

        long minExpirationNanos = Math.multiplyExact(capacity, refillRate);
        long expirationNanos = bucketExpirationTimeUnit.toNanos(bucketExpirationTime);

        if (expirationNanos < minExpirationNanos) {
            expirationNanos = minExpirationNanos;
        }

        TokenBucket created = new TokenBucket(
                capacity,
                refillRate,
                clock,
                map,
                cleanupInterval,
                cleanupIntervalUnit,
                expirationNanos,
                TimeUnit.NANOSECONDS
        );

        buckets.add(created);
        return created;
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
