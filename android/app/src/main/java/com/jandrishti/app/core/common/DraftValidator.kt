package com.jandrishti.app.core.common

enum class DraftField { CATEGORY, TITLE, DESCRIPTION, ADDRESS, LOCATION, PHOTOS }

data class DraftInput(
    val category: String?,
    val title: String,
    val description: String,
    val addressText: String,
    val latitude: Double?,
    val longitude: Double?,
    val photoCount: Int,
)

/** Client-side mirror of POST /api/v1/reports validation; the server remains authoritative. */
object DraftValidator {
    const val MIN_TITLE = 5
    const val MAX_TITLE = 120
    const val MIN_DESCRIPTION = 10
    const val MAX_DESCRIPTION = 1000
    const val MAX_LANDMARK = 160
    const val MAX_ADDRESS = 400
    const val MIN_PHOTOS = 1
    const val MAX_PHOTOS = 3

    fun validate(input: DraftInput): Map<DraftField, String> {
        val errors = linkedMapOf<DraftField, String>()
        val category = input.category
        if (category.isNullOrBlank() || category !in Catalogs.categoryIds) {
            errors[DraftField.CATEGORY] = "Choose the issue category."
        }
        val title = input.title.trim()
        if (title.length !in MIN_TITLE..MAX_TITLE) {
            errors[DraftField.TITLE] = "Title must be $MIN_TITLE–$MAX_TITLE characters."
        }
        val description = input.description.trim()
        if (description.length !in MIN_DESCRIPTION..MAX_DESCRIPTION) {
            errors[DraftField.DESCRIPTION] = "Description must be $MIN_DESCRIPTION–$MAX_DESCRIPTION characters."
        }
        if (input.addressText.trim().isEmpty()) {
            errors[DraftField.ADDRESS] = "Add an address or landmark so the team can find the spot."
        }
        val lat = input.latitude
        val lng = input.longitude
        if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0 || (lat == 0.0 && lng == 0.0)) {
            errors[DraftField.LOCATION] = "Set a valid location (use current location or search a locality)."
        }
        if (input.photoCount < MIN_PHOTOS) {
            errors[DraftField.PHOTOS] = "Add at least one photo of the issue."
        } else if (input.photoCount > MAX_PHOTOS) {
            errors[DraftField.PHOTOS] = "You can attach up to $MAX_PHOTOS photos."
        }
        return errors
    }
}
