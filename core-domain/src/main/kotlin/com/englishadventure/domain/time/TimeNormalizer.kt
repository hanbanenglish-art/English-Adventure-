package com.englishadventure.domain.time

import com.englishadventure.domain.model.ClockInput
import com.englishadventure.domain.model.ClockQuality
import com.englishadventure.domain.model.NormalizedEventTime
import com.englishadventure.domain.model.SrsConfig
import kotlin.math.abs

/**
 * Deterministic time normalizer that freezes `effectiveReviewedAtMs` ONCE at event capture time.
 *
 * Key invariants:
 * 1. `elapsedRealtimeMs` is strictly bound to `bootSessionId` and NEVER compared across reboots.
 * 2. The very first event (when `lastAnchor == null`) uses raw wall time (+ synced offset if present)
 *    with NO false clamping.
 * 3. `hasSyncedOffset` (whether server offset exists) is tracked independently from `clockQuality`.
 */
class TimeNormalizer(private val config: SrsConfig = SrsConfig()) {

    fun normalize(input: ClockInput): NormalizedEventTime {
        val offsetUsed = if (input.hasSyncedOffset) input.serverClockOffsetMs else 0L
        val rawAdjusted = input.rawWallTimeMs + offsetUsed
        val prev = input.lastAnchor

        // Case 1: First event ever — no previous anchor to compare against.
        if (prev == null) {
            val quality = if (input.hasSyncedOffset) {
                ClockQuality.TRUSTED_SYNCED
            } else {
                ClockQuality.UNVERIFIED_OFFLINE
            }
            return NormalizedEventTime(
                rawClientWallTimeMs = input.rawWallTimeMs,
                clockOffsetSnapshotMs = offsetUsed,
                effectiveReviewedAtMs = rawAdjusted,
                clockQuality = quality,
                hasSyncedOffset = input.hasSyncedOffset,
                isFrozen = true,
                skewReason = null
            )
        }

        // Case 2: Same boot session — monotonic elapsedRealtime delta is trustworthy.
        val sameBoot = input.bootSessionId == prev.bootSessionId &&
            input.elapsedRealtimeMs >= prev.lastElapsedRealtimeMs
        if (sameBoot) {
            val elapsedDelta = input.elapsedRealtimeMs - prev.lastElapsedRealtimeMs
            val wallDelta = rawAdjusted - prev.lastEffectiveReviewedAtMs
            val drift = abs(wallDelta - elapsedDelta)
            if (drift > config.maxMonotonicDriftMs) {
                return NormalizedEventTime(
                    rawClientWallTimeMs = input.rawWallTimeMs,
                    clockOffsetSnapshotMs = offsetUsed,
                    effectiveReviewedAtMs = prev.lastEffectiveReviewedAtMs + elapsedDelta,
                    clockQuality = ClockQuality.ESTIMATED_SKEW_CLAMPED,
                    hasSyncedOffset = input.hasSyncedOffset,
                    isFrozen = true,
                    skewReason = "MONOTONIC_DRIFT_EXCEEDED"
                )
            }
        }

        // Case 3: Backward wall-clock jump (across reboots or manual clock reversal).
        if (rawAdjusted < prev.lastEffectiveReviewedAtMs) {
            return NormalizedEventTime(
                rawClientWallTimeMs = input.rawWallTimeMs,
                clockOffsetSnapshotMs = offsetUsed,
                effectiveReviewedAtMs = prev.lastEffectiveReviewedAtMs,
                clockQuality = ClockQuality.ESTIMATED_SKEW_CLAMPED,
                hasSyncedOffset = input.hasSyncedOffset,
                isFrozen = true,
                skewReason = "BACKWARD_WALL_CLOCK_JUMP"
            )
        }

        // Case 4: Extreme forward jump without trusted monotonic continuity.
        val maxJumpMs = config.maxOfflineForwardJumpDays * MILLIS_PER_DAY
        val delta = rawAdjusted - prev.lastEffectiveReviewedAtMs
        if (!sameBoot && !input.hasSyncedOffset && delta > maxJumpMs) {
            return NormalizedEventTime(
                rawClientWallTimeMs = input.rawWallTimeMs,
                clockOffsetSnapshotMs = offsetUsed,
                effectiveReviewedAtMs = prev.lastEffectiveReviewedAtMs + maxJumpMs,
                clockQuality = ClockQuality.ESTIMATED_SKEW_CLAMPED,
                hasSyncedOffset = input.hasSyncedOffset,
                isFrozen = true,
                skewReason = "EXTREME_OFFLINE_FORWARD_JUMP"
            )
        }

        val quality = if (input.hasSyncedOffset) {
            ClockQuality.TRUSTED_SYNCED
        } else {
            ClockQuality.UNVERIFIED_OFFLINE
        }
        return NormalizedEventTime(
            rawClientWallTimeMs = input.rawWallTimeMs,
            clockOffsetSnapshotMs = offsetUsed,
            effectiveReviewedAtMs = rawAdjusted,
            clockQuality = quality,
            hasSyncedOffset = input.hasSyncedOffset,
            isFrozen = true,
            skewReason = null
        )
    }

    companion object {
        const val MILLIS_PER_MINUTE: Long = 60_000L
        const val MILLIS_PER_DAY: Long = 86_400_000L
    }
}
