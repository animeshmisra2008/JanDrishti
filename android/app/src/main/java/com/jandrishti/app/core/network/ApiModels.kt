package com.jandrishti.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

// ---------- Errors ----------

@Serializable
data class ErrorBody(
    val code: String = "UNKNOWN_ERROR",
    val message: String = "Couldn't complete that request. Check your connection and try again.",
    val details: JsonElement? = null,
    val request_id: String? = null,
)

@Serializable
data class ErrorEnvelope(val error: ErrorBody)

// ---------- Config ----------

@Serializable
data class CatalogItem(val id: String, val label: String)

@Serializable
data class LanguageOut(val code: String, val label: String, val native_label: String)

@Serializable
data class ConfigResponse(
    val app_name: String = "JanDrishti",
    val version: String = "0.1.0",
    val categories: List<CatalogItem> = emptyList(),
    val statuses: List<CatalogItem> = emptyList(),
    val languages: List<LanguageOut> = emptyList(),
    val default_radius_m: Int = 2000,
    val max_radius_m: Int = 25000,
    val max_image_bytes: Int = 5242880,
    val accepted_image_types: List<String> = emptyList(),
)

// ---------- Auth / users ----------

@Serializable
data class OtpRequestBody(val phone: String)

@Serializable
data class OtpRequestResponse(
    val challenge_id: String,
    val expires_in_seconds: Int = 300,
    val resend_after_seconds: Int = 30,
    val dev_otp: String? = null,
)

@Serializable
data class OtpVerifyBody(val challenge_id: String, val otp: String)

@Serializable
data class UserOut(
    val id: String,
    val phone_masked: String = "",
    val display_name: String? = null,
    val email: String? = null,
    val preferred_language: String = "en",
    val home_ward: String? = null,
    val role: String = "citizen",
    val reports_count: Int = 0,
    val created_at: String = "",
)

@Serializable
data class AuthResponse(
    val access_token: String,
    val token_type: String = "bearer",
    val expires_in: Int = 900,
    val refresh_token: String,
    val refresh_expires_in: Int = 1209600,
    val user: UserOut,
)

@Serializable
data class RefreshBody(val refresh_token: String)

@Serializable
data class LogoutBody(val refresh_token: String)

@Serializable
data class PatchUserRequest(
    val display_name: String? = null,
    val email: String? = null,
    val preferred_language: String? = null,
    val home_ward: String? = null,
)

// ---------- Locations ----------

@Serializable
data class LocationResult(
    val label: String,
    val locality: String = "",
    val ward: String? = null,
    val latitude: Double,
    val longitude: Double,
)

@Serializable
data class LocationSearchResponse(val results: List<LocationResult> = emptyList())

@Serializable
data class ReverseGeocodeResponse(
    val address_text: String = "",
    val locality: String = "",
    val ward: String? = null,
    val landmark_hint: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val fallback_used: Boolean = false,
)

// ---------- Media ----------

@Serializable
data class MediaOut(
    val id: String,
    val url: String = "",
    val mime_type: String = "image/jpeg",
    val size_bytes: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    val kind: String = "issue",
)

// ---------- Reports ----------

@Serializable
data class ReportSummary(
    val id: String,
    val tracking_code: String = "",
    val title: String = "",
    val category: String = "",
    val category_label: String = "",
    val description: String = "",
    val status: String = "",
    val status_label: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val address_text: String = "",
    val landmark: String? = null,
    val ward: String? = null,
    val assigned_team: String? = null,
    val support_count: Int = 0,
    val has_supported: Boolean = false,
    val primary_image_url: String? = null,
    val distance_meters: Double? = null,
    val created_at: String = "",
    val updated_at: String = "",
    val resolved_at: String? = null,
    val verified_at: String? = null,
)

@Serializable
data class PhotoOut(
    val id: String,
    val url: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val kind: String = "issue",
    val created_at: String = "",
)

@Serializable
data class TimelineEntry(
    val id: String,
    val from_status: String? = null,
    val to_status: String = "",
    val status_label: String = "",
    val actor_role: String = "",
    val note: String? = null,
    val created_at: String = "",
)

@Serializable
data class VerificationOut(
    val decision: String = "",
    val note: String? = null,
    val created_at: String = "",
)

@Serializable
data class ReportDetail(
    val id: String,
    val tracking_code: String = "",
    val title: String = "",
    val category: String = "",
    val category_label: String = "",
    val description: String = "",
    val status: String = "",
    val status_label: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val address_text: String = "",
    val landmark: String? = null,
    val ward: String? = null,
    val assigned_team: String? = null,
    val support_count: Int = 0,
    val has_supported: Boolean = false,
    val primary_image_url: String? = null,
    val distance_meters: Double? = null,
    val created_at: String = "",
    val updated_at: String = "",
    val resolved_at: String? = null,
    val verified_at: String? = null,
    val photos: List<PhotoOut> = emptyList(),
    val resolution_photo: PhotoOut? = null,
    val resolution_note: String? = null,
    val timeline: List<TimelineEntry> = emptyList(),
    val verification: VerificationOut? = null,
    @SerialName("is_reporter") val isReporter: Boolean = false,
    val can_verify: Boolean = false,
)

@Serializable
data class NearbyReportsResponse(
    val items: List<ReportSummary> = emptyList(),
    val total: Int = 0,
    val radius_m: Double = 0.0,
)

@Serializable
data class MyReportsResponse(
    val items: List<ReportSummary> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class DuplicateCandidate(
    val report_id: String,
    val tracking_code: String = "",
    val title: String = "",
    val category: String = "",
    val category_label: String = "",
    val status: String = "",
    val status_label: String = "",
    val distance_meters: Double? = null,
    val support_count: Int = 0,
    val primary_image_url: String? = null,
    val reason: String = "",
    val created_at: String = "",
)

@Serializable
data class DuplicatesResponse(val candidates: List<DuplicateCandidate> = emptyList())

@Serializable
data class CreateReportRequest(
    val category: String,
    val title: String,
    val description: String,
    val landmark: String? = null,
    val address_text: String,
    val ward: String? = null,
    val latitude: Double,
    val longitude: Double,
    val media_ids: List<String>,
)

@Serializable
data class SupportResponse(
    val report_id: String,
    val supported: Boolean,
    val support_count: Int = 0,
)

@Serializable
data class VerificationRequest(
    val decision: String,
    val note: String? = null,
)

// ---------- Toilets ----------

@Serializable
data class ToiletOut(
    val id: String,
    val name: String = "",
    val address: String = "",
    val ward: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val distance_meters: Double? = null,
    val category: String = "public",
    val is_free: Boolean = false,
    val is_accessible: Boolean = false,
    val has_women_section: Boolean = false,
    val is_operational: Boolean = true,
    val open_hours: String? = null,
    val amenities: List<String> = emptyList(),
    val image_url: String? = null,
)

@Serializable
data class ToiletsResponse(
    val items: List<ToiletOut> = emptyList(),
    val total: Int = 0,
    val radius_m: Double = 0.0,
)
