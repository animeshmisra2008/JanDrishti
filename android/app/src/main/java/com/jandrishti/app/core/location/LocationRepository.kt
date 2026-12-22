package com.jandrishti.app.core.location

import com.jandrishti.app.core.common.AppLocation
import com.jandrishti.app.core.datastore.SessionPreferences
import com.jandrishti.app.core.network.JanDrishtiApi
import com.jandrishti.app.core.network.LocationResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

sealed interface CurrentLocationResult {
    data class Updated(val location: AppLocation) : CurrentLocationResult
    data object PermissionDenied : CurrentLocationResult
    data object Unavailable : CurrentLocationResult
}

@Singleton
class LocationRepository @Inject constructor(
    private val preferences: SessionPreferences,
    private val deviceLocationProvider: DeviceLocationProvider,
    private val api: JanDrishtiApi,
) {
    val location: Flow<AppLocation> = preferences.location

    suspend fun current(): AppLocation = preferences.location.first()

    fun hasLocationPermission(): Boolean = deviceLocationProvider.hasPermission()

    suspend fun useDemoLocation(): AppLocation {
        preferences.saveLocation(AppLocation.DEMO)
        return AppLocation.DEMO
    }

    /** Select a locality returned by GET /locations/search. */
    suspend fun selectLocality(result: LocationResult): AppLocation {
        val label = result.label.takeIf { it.isNotBlank() }
            ?: labelFor(result.locality, result.ward, result.latitude, result.longitude)
        val location = AppLocation(
            latitude = result.latitude,
            longitude = result.longitude,
            label = label,
            ward = result.ward,
            locality = result.locality.takeIf { it.isNotBlank() },
            isDemo = false,
        )
        preferences.saveLocation(location)
        return location
    }

    /**
     * Reads a fresh device fix and reverse-geocodes it through the backend's deterministic lookup.
     * Falls back to a coordinate label if reverse geocoding is unreachable — never pretends to be the demo area.
     */
    suspend fun useCurrentLocation(): CurrentLocationResult {
        if (!deviceLocationProvider.hasPermission()) return CurrentLocationResult.PermissionDenied
        val fix = deviceLocationProvider.getCurrentLocation() ?: return CurrentLocationResult.Unavailable
        val location = try {
            val reverse = api.reverseGeocode(fix.latitude, fix.longitude)
            val locality = reverse.locality.takeIf { it.isNotBlank() && !reverse.fallback_used }
            val ward = reverse.ward?.takeIf { !reverse.fallback_used }
            val label = when {
                !reverse.fallback_used && reverse.address_text.isNotBlank() && locality == null && ward == null -> reverse.address_text
                else -> labelFor(locality, ward, fix.latitude, fix.longitude)
            }
            AppLocation(
                latitude = fix.latitude,
                longitude = fix.longitude,
                label = label,
                ward = ward,
                locality = locality,
                isDemo = false,
            )
        } catch (e: IOException) {
            coordinateLocation(fix.latitude, fix.longitude)
        } catch (e: Exception) {
            coordinateLocation(fix.latitude, fix.longitude)
        }
        preferences.saveLocation(location)
        return CurrentLocationResult.Updated(location)
    }

    private fun coordinateLocation(lat: Double, lng: Double): AppLocation {
        val label = String.format(Locale.US, "My location (%.4f, %.4f)", lat, lng)
        return AppLocation(latitude = lat, longitude = lng, label = label, ward = null, locality = null, isDemo = false)
    }

    companion object {
        fun labelFor(locality: String?, ward: String?, lat: Double, lng: Double): String {
            val parts = listOfNotNull(locality?.takeIf { it.isNotBlank() }, ward?.takeIf { it.isNotBlank() })
            if (parts.isNotEmpty()) return parts.joinToString(", ")
            return String.format(Locale.US, "Lat %.4f, Lng %.4f", lat, lng)
        }
    }
}
