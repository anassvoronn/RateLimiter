
package org.nastya;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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

    @BeforeEach
    void setUp() {
        clock = mock(Clock.class);
        currentTime = new AtomicLong(0);

        when(clock.nanoTime()).thenAnswer(_ -> currentTime.get());
    }

    @Test
    void shouldGenerateOneTokenPerMicrosecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(1, TimeUnit.MICROSECONDS);

        assertEquals(1, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateTenTokensInTenMicroseconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(10, TimeUnit.MICROSECONDS);

        assertEquals(10, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateOneThousandTokensInOneMillisecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(1, TimeUnit.MILLISECONDS);

        assertEquals(1_000, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateTenThousandTokensInTenMilliseconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(10, TimeUnit.MILLISECONDS);

        assertEquals(10_000, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateFiveTokensInOneMillisecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(200),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(1, TimeUnit.MILLISECONDS);

        assertEquals(5, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateFiftyTokensInTenMilliseconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MICROSECONDS.toNanos(200),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(10, TimeUnit.MILLISECONDS);

        assertEquals(50, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateFourTokensInOneSecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(4, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateTwentyTokensInFiveSeconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(5, TimeUnit.SECONDS);

        assertEquals(20, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateFortyTokensInTenSeconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(10, TimeUnit.SECONDS);

        assertEquals(40, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateTwoHundredFortyTokensInOneMinute() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(1, TimeUnit.MINUTES);

        assertEquals(240, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateOneThousandTwoHundredTokensInFiveMinutes() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(5, TimeUnit.MINUTES);

        assertEquals(1_200, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateFourteenThousandFourHundredTokensInOneHour() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(1, TimeUnit.HOURS);

        assertEquals(14_400, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateSeventyTwoThousandTokensInFiveHours() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(250),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(5, TimeUnit.HOURS);

        assertEquals(72_000, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateEightTokensInOneSecond() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(125),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(8, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateEightyTokensInTenSeconds() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.MILLISECONDS.toNanos(125),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(10, TimeUnit.SECONDS);

        assertEquals(80, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateThreeTokensInSixHours() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.HOURS.toNanos(2),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(6, TimeUnit.HOURS);

        assertEquals(3, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateTwelveTokensInTwentyFourHours() {
        TokenBucket bucket = new TokenBucket(
                100_000,
                TimeUnit.HOURS.toNanos(2),
                clock
        );

        exhaustBucket(bucket, 100_000);

        advanceTime(24, TimeUnit.HOURS);

        assertEquals(12, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateOneTokenEveryTwoHours() {
        TokenBucket bucket = new TokenBucket(
                100,
                TimeUnit.HOURS.toNanos(2),
                clock
        );

        exhaustBucket(bucket, 100);

        advanceTime(1, TimeUnit.HOURS);

        assertEquals(0, bucket.getAvailableTokens());

        advanceTime(1, TimeUnit.HOURS);

        assertEquals(1, bucket.getAvailableTokens());
    }

    @Test
    void shouldPreserveRemainingTimeBetweenRefills() {
        TokenBucket bucket = new TokenBucket(
                100,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 100);

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(0, bucket.getAvailableTokens());

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens());
    }

    @Test
    void shouldNotGenerateTokensWithoutElapsedTime() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 10);

        assertEquals(0, bucket.getAvailableTokens());
    }

    @Test
    void shouldNotGenerateTokenBeforeRefillInterval() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 10);

        advanceTime(999, TimeUnit.MILLISECONDS);

        assertEquals(0, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateTokenAtExactRefillInterval() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 10);

        advanceTime(1, TimeUnit.SECONDS);

        assertEquals(1, bucket.getAvailableTokens());
    }

    @Test
    void shouldGenerateMultipleTokensAfterSeveralIntervals() {
        TokenBucket bucket = new TokenBucket(
                100,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 100);

        advanceTime(7, TimeUnit.SECONDS);

        assertEquals(7, bucket.getAvailableTokens());
    }

    @Test
    void shouldAddNewTokensToExistingTokens() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        for (int i = 0; i < 7; i++) {
            assertTrue(bucket.tryConsume());
        }

        advanceTime(3, TimeUnit.SECONDS);

        assertEquals(6, bucket.getAvailableTokens());
    }

    @Test
    void shouldNotExceedCapacity() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 10);

        advanceTime(100, TimeUnit.SECONDS);

        assertEquals(10, bucket.getAvailableTokens());
    }

    @Test
    void shouldNotGenerateExtraTokensAfterCapacityIsReached() {
        TokenBucket bucket = new TokenBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 5);

        advanceTime(100, TimeUnit.SECONDS);

        assertEquals(5, bucket.getAvailableTokens());

        exhaustBucket(bucket, 5);

        assertFalse(bucket.tryConsume());
    }

    @Test
    void shouldNotConsumeTokenWhenBucketIsEmpty() {
        TokenBucket bucket = new TokenBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 5);

        assertFalse(bucket.tryConsume());
        assertEquals(0, bucket.getAvailableTokens());
    }

    @Test
    void shouldAllowConsumptionAfterRefill() {
        TokenBucket bucket = new TokenBucket(
                5,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 5);

        advanceTime(1, TimeUnit.SECONDS);

        assertTrue(bucket.tryConsume());
        assertEquals(0, bucket.getAvailableTokens());
    }

    @Test
    void shouldNotRefillTooEarlyAfterPartialRefill() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 10);

        advanceTime(1500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens());

        advanceTime(499, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens());

        advanceTime(1, TimeUnit.MILLISECONDS);

        assertEquals(2, bucket.getAvailableTokens());
    }

    @Test
    void shouldPreserveTimeAfterRepeatedGetAvailableTokensCalls() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 10);

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(0, bucket.getAvailableTokens());
        assertEquals(0, bucket.getAvailableTokens());
        assertEquals(0, bucket.getAvailableTokens());

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens());
    }

    @Test
    void shouldAccumulateTimeAcrossMultipleSmallIntervals() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 10);

        advanceTime(300, TimeUnit.MILLISECONDS);
        assertEquals(0, bucket.getAvailableTokens());

        advanceTime(300, TimeUnit.MILLISECONDS);
        assertEquals(0, bucket.getAvailableTokens());

        advanceTime(400, TimeUnit.MILLISECONDS);
        assertEquals(1, bucket.getAvailableTokens());
    }

    @Test
    void shouldWorkWithCapacityOne() {
        TokenBucket bucket = new TokenBucket(
                1,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        assertTrue(bucket.tryConsume());
        assertFalse(bucket.tryConsume());

        advanceTime(1, TimeUnit.SECONDS);

        assertTrue(bucket.tryConsume());
        assertFalse(bucket.tryConsume());
    }

    @Test
    void shouldConsumeAllTokensGeneratedAfterSeveralIntervals() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 10);

        advanceTime(5, TimeUnit.SECONDS);

        for (int i = 0; i < 5; i++) {
            assertTrue(bucket.tryConsume());
        }

        assertFalse(bucket.tryConsume());
    }

    @Test
    void shouldPreserveRemainingTimeWhenConsumingTokens() {
        TokenBucket bucket = new TokenBucket(
                10,
                TimeUnit.SECONDS.toNanos(1),
                clock
        );

        exhaustBucket(bucket, 9);

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertTrue(bucket.tryConsume());

        advanceTime(500, TimeUnit.MILLISECONDS);

        assertEquals(1, bucket.getAvailableTokens());
    }

    private void advanceTime(long count, TimeUnit unit) {
        currentTime.addAndGet(unit.toNanos(count));
    }

    private void exhaustBucket(TokenBucket bucket, int capacity) {
        for (int i = 0; i < capacity; i++) {
            assertTrue(bucket.tryConsume());
        }
    }
}