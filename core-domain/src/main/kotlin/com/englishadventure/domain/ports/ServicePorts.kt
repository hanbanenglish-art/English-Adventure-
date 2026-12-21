package com.englishadventure.domain.ports

/**
 * Thin extension ports deferred past V1 (interfaces only — no cloud/billing SDKs bundled in V1).
 */
enum class EntitlementStatus {
    PRIVATE_FREE_FULL_ACCESS,
    FREE_TIER,
    ACTIVE,
    GRACE,
    EXPIRED,
    REVOKED
}

interface EntitlementProvider {
    fun canAccessPath(pathId: String): Boolean
    fun currentStatus(): EntitlementStatus
}

class PrivateFreeEditionEntitlementProvider : EntitlementProvider {
    override fun canAccessPath(pathId: String): Boolean = true
    override fun currentStatus(): EntitlementStatus = EntitlementStatus.PRIVATE_FREE_FULL_ACCESS
}

interface ExternalAuthPort {
    val isEnabled: Boolean
}

interface SyncEnginePort {
    val isEnabled: Boolean
}

interface PronunciationEvaluatorPort {
    val supportsVerifiedScoring: Boolean
}
