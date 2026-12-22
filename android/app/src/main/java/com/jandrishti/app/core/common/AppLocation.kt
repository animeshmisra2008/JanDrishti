package com.jandrishti.app.core.common

/** Selected browsing / reporting location. Demo default is Indiranagar, Ward 80, Bengaluru. */
data class AppLocation(
    val latitude: Double,
    val longitude: Double,
    val label: String,
    val ward: String? = null,
    val locality: String? = null,
    val isDemo: Boolean = false,
) {
    companion object {
        const val DEMO_LAT = 12.9784
        const val DEMO_LNG = 77.6408
        const val DEMO_LABEL = "Indiranagar, Ward 80"
        const val DEMO_WARD = "Ward 80"
        const val DEMO_LOCALITY = "Indiranagar"

        val DEMO = AppLocation(
            latitude = DEMO_LAT,
            longitude = DEMO_LNG,
            label = DEMO_LABEL,
            ward = DEMO_WARD,
            locality = DEMO_LOCALITY,
            isDemo = true,
        )
    }
}
