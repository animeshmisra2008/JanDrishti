package com.jandrishti.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jandrishti.app.core.common.AppLocation
import com.jandrishti.app.core.network.AuthResponse
import com.jandrishti.app.core.network.UserOut
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "jandrishti_session")

data class SessionState(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val user: UserOut? = null,
    val localLanguage: String = "en",
    val languageBannerDismissed: Boolean = false,
) {
    val isSignedIn: Boolean get() = !accessToken.isNullOrBlank() && !refreshToken.isNullOrBlank()
    val preferredLanguage: String get() = user?.preferred_language?.takeIf { it.isNotBlank() } ?: localLanguage
}

/**
 * Persistent session (tokens, profile, language preference) and selected location.
 * Tokens live in app-private DataStore; drafts stay in Room so logout never loses them.
 */
@Singleton
class SessionPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {
    private val store: DataStore<Preferences> get() = context.sessionDataStore

    private object Keys {
        val ACCESS = stringPreferencesKey("access_token")
        val REFRESH = stringPreferencesKey("refresh_token")
        val USER = stringPreferencesKey("user_json")
        val LOCAL_LANGUAGE = stringPreferencesKey("local_language")
        val BANNER_DISMISSED = booleanPreferencesKey("language_banner_dismissed")
        val LOC_LAT = doublePreferencesKey("loc_lat")
        val LOC_LNG = doublePreferencesKey("loc_lng")
        val LOC_LABEL = stringPreferencesKey("loc_label")
        val LOC_WARD = stringPreferencesKey("loc_ward")
        val LOC_LOCALITY = stringPreferencesKey("loc_locality")
        val LOC_IS_DEMO = booleanPreferencesKey("loc_is_demo")
    }

    val session: Flow<SessionState> = store.data.map { prefs -> prefs.toSession() }

    val location: Flow<AppLocation> = store.data.map { prefs ->
        val lat = prefs[Keys.LOC_LAT]
        val lng = prefs[Keys.LOC_LNG]
        if (lat == null || lng == null) {
            AppLocation.DEMO
        } else {
            AppLocation(
                latitude = lat,
                longitude = lng,
                label = prefs[Keys.LOC_LABEL] ?: AppLocation.DEMO_LABEL,
                ward = prefs[Keys.LOC_WARD],
                locality = prefs[Keys.LOC_LOCALITY],
                isDemo = prefs[Keys.LOC_IS_DEMO] ?: false,
            )
        }
    }

    private fun Preferences.toSession(): SessionState {
        val user = this[Keys.USER]?.let { raw ->
            runCatching { json.decodeFromString<UserOut>(raw) }.getOrNull()
        }
        return SessionState(
            accessToken = this[Keys.ACCESS],
            refreshToken = this[Keys.REFRESH],
            user = user,
            localLanguage = this[Keys.LOCAL_LANGUAGE] ?: user?.preferred_language ?: "en",
            languageBannerDismissed = this[Keys.BANNER_DISMISSED] ?: false,
        )
    }

    suspend fun currentSession(): SessionState = session.first()

    suspend fun accessToken(): String? = store.data.map { it[Keys.ACCESS] }.first()

    suspend fun refreshToken(): String? = store.data.map { it[Keys.REFRESH] }.first()

    suspend fun saveAuth(auth: AuthResponse) {
        store.edit { prefs ->
            prefs[Keys.ACCESS] = auth.access_token
            prefs[Keys.REFRESH] = auth.refresh_token
            prefs[Keys.USER] = json.encodeToString(UserOut.serializer(), auth.user)
            auth.user.preferred_language.takeIf { it.isNotBlank() }?.let { prefs[Keys.LOCAL_LANGUAGE] = it }
        }
    }

    suspend fun updateUser(user: UserOut) {
        store.edit { prefs ->
            prefs[Keys.USER] = json.encodeToString(UserOut.serializer(), user)
            user.preferred_language.takeIf { it.isNotBlank() }?.let { prefs[Keys.LOCAL_LANGUAGE] = it }
        }
    }

    suspend fun clearAuth() {
        store.edit { prefs ->
            prefs.remove(Keys.ACCESS)
            prefs.remove(Keys.REFRESH)
            prefs.remove(Keys.USER)
        }
    }

    suspend fun setLocalLanguage(code: String) {
        store.edit { prefs -> prefs[Keys.LOCAL_LANGUAGE] = code }
    }

    suspend fun setLanguageBannerDismissed(dismissed: Boolean) {
        store.edit { prefs -> prefs[Keys.BANNER_DISMISSED] = dismissed }
    }

    suspend fun saveLocation(location: AppLocation) {
        store.edit { prefs ->
            prefs[Keys.LOC_LAT] = location.latitude
            prefs[Keys.LOC_LNG] = location.longitude
            prefs[Keys.LOC_LABEL] = location.label
            location.ward?.let { prefs[Keys.LOC_WARD] = it } ?: prefs.remove(Keys.LOC_WARD)
            location.locality?.let { prefs[Keys.LOC_LOCALITY] = it } ?: prefs.remove(Keys.LOC_LOCALITY)
            prefs[Keys.LOC_IS_DEMO] = location.isDemo
        }
    }
}
