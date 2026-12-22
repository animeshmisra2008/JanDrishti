package com.jandrishti.app.core.common

/** Local outbox lifecycle for a citizen report before/after server submission. */
enum class OutboxState {
    DRAFT,
    QUEUED,
    UPLOADING,
    SUBMITTED,
    FAILED;

    val label: String
        get() = when (this) {
            DRAFT -> "Draft"
            QUEUED -> "Waiting to upload"
            UPLOADING -> "Uploading"
            SUBMITTED -> "Submitted"
            FAILED -> "Upload failed"
        }

    val isPending: Boolean
        get() = this == QUEUED || this == UPLOADING

    /** Pure transition table so invalid state changes are caught in unit tests and in Room writes. */
    fun canTransitionTo(next: OutboxState): Boolean = when (this) {
        DRAFT -> next == QUEUED || next == FAILED
        QUEUED -> next == UPLOADING || next == FAILED || next == QUEUED
        UPLOADING -> next == SUBMITTED || next == FAILED || next == QUEUED
        FAILED -> next == QUEUED
        SUBMITTED -> false
    }

    companion object {
        fun parse(value: String?): OutboxState =
            entries.firstOrNull { it.name == value } ?: DRAFT
    }
}
