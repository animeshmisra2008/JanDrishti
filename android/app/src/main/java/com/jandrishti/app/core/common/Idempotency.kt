package com.jandrishti.app.core.common

import java.util.UUID

/** Idempotency-Key helpers for POST /api/v1/reports (8–64 chars, persisted before upload). */
object Idempotency {
    const val HEADER = "Idempotency-Key"
    const val MIN_LENGTH = 8
    const val MAX_LENGTH = 64

    /** Lowercase UUID v4 string (36 chars) — stable across retries once stored on the outbox row. */
    fun newKey(): String = UUID.randomUUID().toString()

    fun isValid(key: String?): Boolean {
        if (key == null) return false
        if (key.length !in MIN_LENGTH..MAX_LENGTH) return false
        return key.all { it.code in 0x21..0x7E }
    }
}
