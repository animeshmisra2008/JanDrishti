package com.jandrishti.app.core.common

import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object Formatters {
    private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val dayTimeFormat = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH)

    fun distance(meters: Double?): String {
        if (meters == null || meters.isNaN() || meters < 0) return ""
        return if (meters < 1000) {
            "${meters.roundToInt()} m"
        } else {
            String.format(Locale.US, "%.1f km", meters / 1000.0)
        }
    }

    fun distanceAway(meters: Double?): String {
        val d = distance(meters)
        return if (d.isEmpty()) "" else "$d away"
    }

    private fun parseInstant(iso: String?): Instant? {
        val raw = iso?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
    }

    fun dateTime(iso: String?): String {
        val instant = parseInstant(iso) ?: return iso?.take(10).orEmpty()
        return dayTimeFormat.format(instant.atZone(ZoneId.systemDefault()))
    }

    fun date(iso: String?): String {
        val instant = parseInstant(iso) ?: return iso?.take(10).orEmpty()
        return dayFormat.format(instant.atZone(ZoneId.systemDefault()))
    }

    fun relative(iso: String?, now: Instant = Instant.now()): String {
        val instant = parseInstant(iso) ?: return ""
        val d = Duration.between(instant, now)
        if (d.isNegative) return "just now"
        val minutes = d.toMinutes()
        val hours = d.toHours()
        val days = d.toDays()
        return when {
            minutes < 1 -> "just now"
            minutes < 60 -> "$minutes min ago"
            hours < 24 -> "$hours h ago"
            days < 30 -> "$days d ago"
            else -> date(iso)
        }
    }
}
