package com.example.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "local_profiles")
data class LocalProfileEntity(
    @PrimaryKey @ColumnInfo(name = "local_profile_id") val localProfileId: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "is_active") val isActive: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

@Entity(
    tableName = "user_settings",
    foreignKeys = [
        ForeignKey(
            entity = LocalProfileEntity::class,
            parentColumns = ["local_profile_id"],
            childColumns = ["local_profile_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ]
)
data class UserSettingsEntity(
    @PrimaryKey @ColumnInfo(name = "local_profile_id") val localProfileId: String,
    @ColumnInfo(name = "ui_locale") val uiLocale: String,
    @ColumnInfo(name = "active_path_id") val activePathId: String?,
    @ColumnInfo(name = "daily_goal_cards") val dailyGoalCards: Int = 10,
    @ColumnInfo(name = "next_device_seq") val nextDeviceSeq: Long = 1L,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * Progress keyed strictly by (local_profile_id, path_id, sense_id).
 * NO cascade delete from content packs: updating or uninstalling content never deletes progress.
 */
@Entity(
    tableName = "word_learning_profiles",
    primaryKeys = ["local_profile_id", "path_id", "sense_id"],
    foreignKeys = [
        ForeignKey(
            entity = LocalProfileEntity::class,
            parentColumns = ["local_profile_id"],
            childColumns = ["local_profile_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["local_profile_id", "path_id", "next_earliest_due_at_ms"]),
        Index(value = ["local_profile_id", "path_id", "core_measured_status"]),
        Index(value = ["local_profile_id", "lexeme_id"])
    ]
)
data class WordLearningProfileEntity(
    @ColumnInfo(name = "local_profile_id") val localProfileId: String,
    @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "sense_id") val senseId: String,
    @ColumnInfo(name = "lexeme_id") val lexemeId: String,
    @ColumnInfo(name = "learning_bcp47") val learningBcp47: String,
    @ColumnInfo(name = "core_measured_status") val coreMeasuredStatus: String,
    @ColumnInfo(name = "core_readiness_index") val coreReadinessIndex: Double,
    @ColumnInfo(name = "missing_conditional_skills_csv") val missingConditionalSkillsCsv: String,
    @ColumnInfo(name = "pronunciation_self_state") val pronunciationSelfState: String,
    @ColumnInfo(name = "distinct_days_practiced") val distinctDaysPracticed: Int,
    @ColumnInfo(name = "exposure_count") val exposureCount: Int,
    @ColumnInfo(name = "next_earliest_due_at_ms") val nextEarliestDueAtMs: Long?,
    @ColumnInfo(name = "policy_version") val policyVersion: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Entity(
    tableName = "skill_mastery_states",
    primaryKeys = ["local_profile_id", "path_id", "sense_id", "skill_type"],
    foreignKeys = [
        ForeignKey(
            entity = WordLearningProfileEntity::class,
            parentColumns = ["local_profile_id", "path_id", "sense_id"],
            childColumns = ["local_profile_id", "path_id", "sense_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ]
)
data class SkillMasteryStateEntity(
    @ColumnInfo(name = "local_profile_id") val localProfileId: String,
    @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "sense_id") val senseId: String,
    @ColumnInfo(name = "skill_type") val skillType: String,
    @ColumnInfo(name = "skill_state") val skillState: String, // NOT_AVAILABLE | NOT_ASSESSED | IN_PROGRESS | MASTERED | NEEDS_REINFORCEMENT
    @ColumnInfo(name = "verification_level") val verificationLevel: String,
    val score: Double?,
    @ColumnInfo(name = "evidence_count") val evidenceCount: Int,
    @ColumnInfo(name = "total_correct") val totalCorrect: Int,
    @ColumnInfo(name = "total_attempts") val totalAttempts: Int,
    @ColumnInfo(name = "distinct_days") val distinctDays: Int,
    @ColumnInfo(name = "last_practiced_at_ms") val lastPracticedAtMs: Long?
)

@Entity(
    tableName = "srs_schedule_states",
    primaryKeys = ["local_profile_id", "path_id", "sense_id", "schedule_group"],
    foreignKeys = [
        ForeignKey(
            entity = WordLearningProfileEntity::class,
            parentColumns = ["local_profile_id", "path_id", "sense_id"],
            childColumns = ["local_profile_id", "path_id", "sense_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["local_profile_id", "path_id", "next_due_at_ms"])]
)
data class SrsScheduleStateEntity(
    @ColumnInfo(name = "local_profile_id") val localProfileId: String,
    @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "sense_id") val senseId: String,
    @ColumnInfo(name = "schedule_group") val scheduleGroup: String,
    @ColumnInfo(name = "algorithm_id") val algorithmId: String,
    @ColumnInfo(name = "algorithm_version") val algorithmVersion: Int,
    val phase: String,
    val repetitions: Int,
    val lapses: Int,
    @ColumnInfo(name = "ease_factor") val easeFactor: Double,
    @ColumnInfo(name = "interval_days") val intervalDays: Double,
    @ColumnInfo(name = "pre_lapse_interval_days") val preLapseIntervalDays: Double,
    @ColumnInfo(name = "relearn_success_count") val relearnSuccessCount: Int,
    @ColumnInfo(name = "hard_step_count") val hardStepCount: Int,
    @ColumnInfo(name = "last_effective_reviewed_at_ms") val lastEffectiveReviewedAtMs: Long?,
    @ColumnInfo(name = "next_due_at_ms") val nextDueAtMs: Long?,
    @ColumnInfo(name = "last_applied_burst_id") val lastAppliedBurstId: String?,
    @ColumnInfo(name = "recomputed_digest") val recomputedDigest: String
)

/**
 * Append-only immutable review log with frozen effective_reviewed_at_ms (enforced by SQLite trigger).
 */
@Entity(
    tableName = "review_events",
    indices = [
        Index(value = ["origin_device_id", "origin_device_seq"], unique = true),
        Index(value = ["local_profile_id", "path_id", "sense_id", "schedule_group", "history_epoch", "effective_reviewed_at_ms"])
    ]
)
data class ReviewEventEntity(
    @PrimaryKey @ColumnInfo(name = "event_id") val eventId: String,
    @ColumnInfo(name = "local_profile_id") val localProfileId: String,
    @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "sense_id") val senseId: String,
    @ColumnInfo(name = "lexeme_id") val lexemeId: String,
    @ColumnInfo(name = "skill_type") val skillType: String,
    @ColumnInfo(name = "schedule_group") val scheduleGroup: String,
    @ColumnInfo(name = "evidence_channel") val evidenceChannel: String,
    @ColumnInfo(name = "source_type") val sourceType: String,
    val outcome: String,
    @ColumnInfo(name = "explicit_rating") val explicitRating: Int?,
    @ColumnInfo(name = "raw_client_wall_time_ms") val rawClientWallTimeMs: Long,
    @ColumnInfo(name = "clock_offset_snapshot_ms") val clockOffsetSnapshotMs: Long,
    @ColumnInfo(name = "effective_reviewed_at_ms") val effectiveReviewedAtMs: Long,
    @ColumnInfo(name = "clock_quality") val clockQuality: String,
    @ColumnInfo(name = "has_synced_offset") val hasSyncedOffset: Boolean,
    @ColumnInfo(name = "origin_device_id") val originDeviceId: String,
    @ColumnInfo(name = "origin_device_seq") val originDeviceSeq: Long,
    @ColumnInfo(name = "history_epoch") val historyEpoch: Long = 1L,
    @ColumnInfo(name = "is_frozen") val isFrozen: Boolean = true,
    @ColumnInfo(name = "user_answer_text") val userAnswerText: String? = null
)

/**
 * Audit table persisting applied deterministic SRS bursts and their member event IDs.
 */
@Entity(
    tableName = "srs_burst_audit",
    indices = [Index(value = ["local_profile_id", "path_id", "sense_id", "schedule_group"])]
)
data class SrsBurstAuditEntity(
    @PrimaryKey @ColumnInfo(name = "burst_id") val burstId: String,
    @ColumnInfo(name = "local_profile_id") val localProfileId: String,
    @ColumnInfo(name = "path_id") val pathId: String,
    @ColumnInfo(name = "sense_id") val senseId: String,
    @ColumnInfo(name = "schedule_group") val scheduleGroup: String,
    @ColumnInfo(name = "anchor_effective_ms") val anchorEffectiveMs: Long,
    @ColumnInfo(name = "end_effective_ms") val endEffectiveMs: Long,
    @ColumnInfo(name = "applied_rating") val appliedRating: Int,
    @ColumnInfo(name = "member_event_ids_csv") val memberEventIdsCsv: String
)
