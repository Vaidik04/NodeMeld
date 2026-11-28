package org.swarmos.data.local

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.swarmos.protocol.ProtocolLimits

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "swarmos_prefs")

data class UserPreferences(
    val alias: String,
    val workerOptIn: Boolean,
    val maxInFlightTasks: Int,
    val maxInputBytes: Long,
    val maxWorkers: Int,
    val keepOcrText: Boolean,
    val includeCoordinatorAsWorker: Boolean,
    val hasCompletedOnboarding: Boolean,
    val isDarkMode: Boolean?, // null means follow system
    val transportMode: String = "NEARBY_CLUSTER"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ALIAS = stringPreferencesKey("user_alias")
        val WORKER_OPT_IN = booleanPreferencesKey("worker_opt_in")
        val MAX_IN_FLIGHT = intPreferencesKey("max_in_flight")
        val MAX_INPUT_BYTES = longPreferencesKey("max_input_bytes")
        val MAX_WORKERS = intPreferencesKey("max_workers")
        val KEEP_OCR_TEXT = booleanPreferencesKey("keep_ocr_text")
        val INCLUDE_COORDINATOR = booleanPreferencesKey("include_coordinator")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DARK_MODE = stringPreferencesKey("dark_mode") // "system", "dark", "light"
        val TRANSPORT_MODE = stringPreferencesKey("transport_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val defaultAlias = "Android-${Build.MODEL.take(12)}"
        val darkModeStr = prefs[Keys.DARK_MODE] ?: "system"
        val isDark = when (darkModeStr) {
            "dark" -> true
            "light" -> false
            else -> null
        }

        UserPreferences(
            alias = prefs[Keys.ALIAS] ?: defaultAlias,
            workerOptIn = prefs[Keys.WORKER_OPT_IN] ?: false, // default off per specs
            maxInFlightTasks = prefs[Keys.MAX_IN_FLIGHT] ?: ProtocolLimits.MAX_IN_FLIGHT_PER_WORKER,
            maxInputBytes = prefs[Keys.MAX_INPUT_BYTES] ?: ProtocolLimits.MAX_INPUT_IMAGE_BYTES,
            maxWorkers = prefs[Keys.MAX_WORKERS] ?: ProtocolLimits.MAX_WORKERS,
            keepOcrText = prefs[Keys.KEEP_OCR_TEXT] ?: true,
            includeCoordinatorAsWorker = prefs[Keys.INCLUDE_COORDINATOR] ?: true,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            isDarkMode = isDark,
            transportMode = prefs[Keys.TRANSPORT_MODE] ?: "NEARBY_CLUSTER"
        )
    }

    suspend fun setAlias(alias: String) {
        context.dataStore.edit { it[Keys.ALIAS] = alias.trim().take(32) }
    }

    suspend fun setWorkerOptIn(optIn: Boolean) {
        context.dataStore.edit { it[Keys.WORKER_OPT_IN] = optIn }
    }

    suspend fun setMaxInFlightTasks(count: Int) {
        context.dataStore.edit { it[Keys.MAX_IN_FLIGHT] = count.coerceIn(1, 4) }
    }

    suspend fun setMaxWorkers(count: Int) {
        context.dataStore.edit { it[Keys.MAX_WORKERS] = count.coerceIn(1, 4) }
    }

    suspend fun setKeepOcrText(keep: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_OCR_TEXT] = keep }
    }

    suspend fun setIncludeCoordinator(include: Boolean) {
        context.dataStore.edit { it[Keys.INCLUDE_COORDINATOR] = include }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setDarkMode(mode: String) { // "system", "dark", "light"
        context.dataStore.edit { it[Keys.DARK_MODE] = mode }
    }

    suspend fun setTransportMode(mode: String) {
        context.dataStore.edit { it[Keys.TRANSPORT_MODE] = mode }
    }
}
