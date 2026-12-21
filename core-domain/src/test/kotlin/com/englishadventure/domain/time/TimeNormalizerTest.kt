package com.englishadventure.domain.time

import com.englishadventure.domain.model.BootClockAnchor
import com.englishadventure.domain.model.ClockInput
import com.englishadventure.domain.model.ClockQuality
import com.englishadventure.domain.model.SrsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeNormalizerTest {

    private val normalizer = TimeNormalizer(SrsConfig())
    private val baseTime = 1_700_000_000_000L

    @Test
    fun firstEvent_withoutSync_isUnverifiedOfflineAndNotClamped() {
        val result = normalizer.normalize(
            ClockInput(
                rawWallTimeMs = baseTime,
                elapsedRealtimeMs = 10_000L,
                bootSessionId = "boot-1",
                hasSyncedOffset = false,
                serverClockOffsetMs = 0L,
                lastAnchor = null
            )
        )
        assertEquals(baseTime, result.effectiveReviewedAtMs)
        assertEquals(ClockQuality.UNVERIFIED_OFFLINE, result.clockQuality)
        assertFalse(result.hasSyncedOffset)
        assertTrue(result.isFrozen)
        assertNull(result.skewReason)
    }

    @Test
    fun firstEvent_withSyncOffset_appliesOffsetAndMarksTrusted() {
        val result = normalizer.normalize(
            ClockInput(
                rawWallTimeMs = baseTime,
                elapsedRealtimeMs = 10_000L,
                bootSessionId = "boot-1",
                hasSyncedOffset = true,
                serverClockOffsetMs = 5_000L,
                lastAnchor = null
            )
        )
        assertEquals(baseTime + 5_000L, result.effectiveReviewedAtMs)
        assertEquals(5_000L, result.clockOffsetSnapshotMs)
        assertEquals(ClockQuality.TRUSTED_SYNCED, result.clockQuality)
        assertTrue(result.hasSyncedOffset)
    }

    @Test
    fun sameBoot_manualClockChange_usesElapsedRealtimeDelta() {
        val anchor = BootClockAnchor(
            bootSessionId = "boot-1",
            lastElapsedRealtimeMs = 10_000L,
            lastEffectiveReviewedAtMs = baseTime,
            lastRawWallTimeMs = baseTime
        )
        // User jumped wall clock forward by 10 days, but elapsedRealtime only moved 2 minutes.
        val result = normalizer.normalize(
            ClockInput(
                rawWallTimeMs = baseTime + 10L * TimeNormalizer.MILLIS_PER_DAY,
                elapsedRealtimeMs = 10_000L + 2L * TimeNormalizer.MILLIS_PER_MINUTE,
                bootSessionId = "boot-1",
                hasSyncedOffset = false,
                lastAnchor = anchor
            )
        )
        assertEquals(baseTime + 2L * TimeNormalizer.MILLIS_PER_MINUTE, result.effectiveReviewedAtMs)
        assertEquals(ClockQuality.ESTIMATED_SKEW_CLAMPED, result.clockQuality)
        assertEquals("MONOTONIC_DRIFT_EXCEEDED", result.skewReason)
    }

    @Test
    fun differentBoot_ignoresElapsedRealtimeAndDetectsBackwardJump() {
        val anchor = BootClockAnchor(
            bootSessionId = "boot-1",
            lastElapsedRealtimeMs = 500_000L,
            lastEffectiveReviewedAtMs = baseTime,
            lastRawWallTimeMs = baseTime
        )
        // After reboot, elapsedRealtime resets to 3000L (smaller than 500_000L), wall clock jumped backward.
        val result = normalizer.normalize(
            ClockInput(
                rawWallTimeMs = baseTime - 48L * 60L * TimeNormalizer.MILLIS_PER_MINUTE,
                elapsedRealtimeMs = 3_000L,
                bootSessionId = "boot-2",
                hasSyncedOffset = false,
                lastAnchor = anchor
            )
        )
        assertEquals(baseTime, result.effectiveReviewedAtMs)
        assertEquals(ClockQuality.ESTIMATED_SKEW_CLAMPED, result.clockQuality)
        assertEquals("BACKWARD_WALL_CLOCK_JUMP", result.skewReason)
    }

    @Test
    fun differentBoot_extremeForwardJumpOffline_isCapped() {
        val anchor = BootClockAnchor(
            bootSessionId = "boot-1",
            lastElapsedRealtimeMs = 500_000L,
            lastEffectiveReviewedAtMs = baseTime,
            lastRawWallTimeMs = baseTime
        )
        val fiveYearsLater = baseTime + 5L * 365L * TimeNormalizer.MILLIS_PER_DAY
        val result = normalizer.normalize(
            ClockInput(
                rawWallTimeMs = fiveYearsLater,
                elapsedRealtimeMs = 5_000L,
                bootSessionId = "boot-2",
                hasSyncedOffset = false,
                lastAnchor = anchor
            )
        )
        assertEquals(baseTime + 180L * TimeNormalizer.MILLIS_PER_DAY, result.effectiveReviewedAtMs)
        assertEquals(fiveYearsLater, result.rawClientWallTimeMs) // Raw preserved for audit
        assertEquals(ClockQuality.ESTIMATED_SKEW_CLAMPED, result.clockQuality)
        assertNotNull(result.skewReason)
    }
}
