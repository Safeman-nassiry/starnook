package com.starnook.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Durable offline-first outbox queue for cloud synchronization.
 * Every local write that should sync to Supabase gets an idempotency key so retries
 * never create duplicate server rows.
 */
@Entity(
    tableName = "sync_outbox",
    indices = [
        Index(value = ["status", "nextRetryAtEpochMs"]),
        Index(value = ["entityType", "entityId"]),
        Index(value = ["idempotencyKey"], unique = true),
    ],
)
data class SyncOutboxEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val payloadJson: String,
    val idempotencyKey: String,
    val createdAtEpochMs: Long,
    val attemptCount: Int = 0,
    val lastError: String? = null,
    val nextRetryAtEpochMs: Long = 0L,
    val status: String = STATUS_PENDING,
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_IN_FLIGHT = "IN_FLIGHT"
        const val STATUS_FAILED_PERMANENT = "FAILED_PERMANENT"

        const val OP_UPSERT = "UPSERT"
        const val OP_DELETE = "DELETE"
    }
}
