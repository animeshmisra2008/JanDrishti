package com.jandrishti.app.core.common

data class CategoryDef(val id: String, val label: String, val shortLabel: String)

data class StatusDef(val id: String, val label: String)

data class LanguageDef(val code: String, val label: String, val nativeLabel: String)

/**
 * Static fallback catalog mirroring GET /api/v1/config, so forms and badges render offline.
 * Server-provided labels (category_label / status_label on reports) always win in the UI.
 */
object Catalogs {
    const val DEFAULT_RADIUS_M = 2000
    const val MAX_RADIUS_M = 25000
    const val MAX_IMAGE_BYTES = 5 * 1024 * 1024
    const val MAX_PHOTOS = 3

    val categories: List<CategoryDef> = listOf(
        CategoryDef("overflowing_bin", "Overflowing garbage bin", "Overflowing bin"),
        CategoryDef("blocked_drain", "Blocked storm drain", "Blocked drain"),
        CategoryDef("illegal_dumping", "Illegal waste dumping", "Illegal dumping"),
        CategoryDef("road_damage", "Road damage", "Road damage"),
        CategoryDef("public_toilet", "Public toilet issue", "Public toilet"),
        CategoryDef("other", "Other civic issue", "Other"),
    )

    val categoryIds: Set<String> = categories.map { it.id }.toSet()

    val statuses: List<StatusDef> = listOf(
        StatusDef("submitted", "Open"),
        StatusDef("in_review", "In review"),
        StatusDef("assigned", "Scheduled"),
        StatusDef("in_progress", "In progress"),
        StatusDef("resolved", "Awaiting your verification"),
        StatusDef("verified", "Fixed"),
        StatusDef("reopened", "Reopened"),
        StatusDef("rejected", "Rejected"),
    )

    val statusIds: Set<String> = statuses.map { it.id }.toSet()

    val languages: List<LanguageDef> = listOf(
        LanguageDef("en", "English", "English"),
        LanguageDef("hi", "Hindi", "हिन्दी"),
        LanguageDef("mr", "Marathi", "मराठी"),
        LanguageDef("ta", "Tamil", "தமிழ்"),
        LanguageDef("te", "Telugu", "తెలుగు"),
        LanguageDef("kn", "Kannada", "ಕನ್ನಡ"),
        LanguageDef("bn", "Bengali", "বাংলা"),
        LanguageDef("gu", "Gujarati", "ગુજરાતી"),
        LanguageDef("ml", "Malayalam", "മലയാളം"),
        LanguageDef("pa", "Punjabi", "ਪੰਜਾਬੀ"),
    )

    val languageCodes: Set<String> = languages.map { it.code }.toSet()

    fun categoryLabel(id: String?, serverLabel: String? = null): String {
        if (!serverLabel.isNullOrBlank()) return serverLabel
        val match = categories.firstOrNull { it.id == id }
        if (match != null) return match.label
        if (id.isNullOrBlank()) return "Civic issue"
        return id.split('_').joinToString(" ") { part ->
            part.replaceFirstChar { it.uppercaseChar() }
        }
    }

    fun statusLabel(id: String?, serverLabel: String? = null): String {
        if (!serverLabel.isNullOrBlank()) return serverLabel
        val match = statuses.firstOrNull { it.id == id }
        if (match != null) return match.label
        if (id.isNullOrBlank()) return "Unknown"
        return id.split('_').joinToString(" ") { part ->
            part.replaceFirstChar { it.uppercaseChar() }
        }
    }

    /** Statuses where the issue is still considered active (not fixed / rejected). */
    val activeStatuses: Set<String> = setOf("submitted", "in_review", "assigned", "in_progress", "resolved", "reopened")

    fun isResolvedOrVerified(status: String?): Boolean = status == "resolved" || status == "verified"
}
