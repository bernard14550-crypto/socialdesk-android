package com.socialdesk.android.tasks

data class PrSocialTask(
    val id: String,
    val title: String,
    val kind: String,
    val targetUrl: String?,
    val assignedProfileId: String?,
    val status: TaskStatus,
    val requiresProof: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val note: String = "",
    val targetLabel: String? = null,
    val rewardUsd: Double = 0.0
)

enum class TaskStatus {
    QUEUED,
    ASSIGNED,
    REVIEW_REQUIRED,
    IN_PROGRESS,
    AWAITING_VERIFICATION,
    COMPLETED,
    SKIPPED,
    FAILED
}
