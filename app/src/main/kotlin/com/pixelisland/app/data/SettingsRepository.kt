package com.pixelisland.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pixelisland.app.model.IslandSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pixelIslandDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pixel_island_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        val MEDIA_ENABLED = booleanPreferencesKey("media_enabled")
        val CALLS_ENABLED = booleanPreferencesKey("calls_enabled")
        val CHARGING_ENABLED = booleanPreferencesKey("charging_enabled")
        val BLUETOOTH_ENABLED = booleanPreferencesKey("bluetooth_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val HIDE_IN_LANDSCAPE = booleanPreferencesKey("hide_in_landscape")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val OFFSET_X_DP = floatPreferencesKey("offset_x_dp")
        val OFFSET_Y_DP = floatPreferencesKey("offset_y_dp")
        val PILL_HEIGHT_DP = floatPreferencesKey("pill_height_dp")
        val CORNER_RADIUS_DP = floatPreferencesKey("corner_radius_dp")
        val ISLAND_OPACITY = floatPreferencesKey("island_opacity")
        val NOTIFICATION_DURATION_SEC = intPreferencesKey("notification_duration_sec")
    }

    val settingsFlow: Flow<IslandSettings> = context.pixelIslandDataStore.data.map { prefs ->
        val defaults = IslandSettings()
        IslandSettings(
            masterEnabled = prefs[Keys.MASTER_ENABLED] ?: defaults.masterEnabled,
            mediaEnabled = prefs[Keys.MEDIA_ENABLED] ?: defaults.mediaEnabled,
            callsEnabled = prefs[Keys.CALLS_ENABLED] ?: defaults.callsEnabled,
            chargingEnabled = prefs[Keys.CHARGING_ENABLED] ?: defaults.chargingEnabled,
            bluetoothEnabled = prefs[Keys.BLUETOOTH_ENABLED] ?: defaults.bluetoothEnabled,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: defaults.notificationsEnabled,
            hideInLandscape = prefs[Keys.HIDE_IN_LANDSCAPE] ?: defaults.hideInLandscape,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: defaults.hapticsEnabled,
            offsetXdp = prefs[Keys.OFFSET_X_DP] ?: defaults.offsetXdp,
            offsetYdp = prefs[Keys.OFFSET_Y_DP] ?: defaults.offsetYdp,
            pillHeightDp = prefs[Keys.PILL_HEIGHT_DP] ?: defaults.pillHeightDp,
            cornerRadiusDp = prefs[Keys.CORNER_RADIUS_DP] ?: defaults.cornerRadiusDp,
            islandOpacity = prefs[Keys.ISLAND_OPACITY] ?: defaults.islandOpacity,
            notificationDurationSec = prefs[Keys.NOTIFICATION_DURATION_SEC]
                ?: defaults.notificationDurationSec
        )
    }

    suspend fun setMasterEnabled(enabled: Boolean) {
        context.pixelIslandDataStore.edit { it[Keys.MASTER_ENABLED] = enabled }
    }

    suspend fun setMediaEnabled(enabled: Boolean) {
        context.pixelIslandDataStore.edit { it[Keys.MEDIA_ENABLED] = enabled }
    }

    suspend fun setCallsEnabled(enabled: Boolean) {
        context.pixelIslandDataStore.edit { it[Keys.CALLS_ENABLED] = enabled }
    }

    suspend fun setChargingEnabled(enabled: Boolean) {
        context.pixelIslandDataStore.edit { it[Keys.CHARGING_ENABLED] = enabled }
    }

    suspend fun setBluetoothEnabled(enabled: Boolean) {
        context.pixelIslandDataStore.edit { it[Keys.BLUETOOTH_ENABLED] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.pixelIslandDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setHideInLandscape(enabled: Boolean) {
        context.pixelIslandDataStore.edit { it[Keys.HIDE_IN_LANDSCAPE] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.pixelIslandDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setOffsetXdp(value: Float) {
        context.pixelIslandDataStore.edit { it[Keys.OFFSET_X_DP] = value.coerceIn(-48f, 48f) }
    }

    suspend fun setOffsetYdp(value: Float) {
        context.pixelIslandDataStore.edit { it[Keys.OFFSET_Y_DP] = value.coerceIn(-24f, 48f) }
    }

    suspend fun setPillHeightDp(value: Float) {
        context.pixelIslandDataStore.edit { it[Keys.PILL_HEIGHT_DP] = value.coerceIn(28f, 52f) }
    }

    suspend fun setCornerRadiusDp(value: Float) {
        context.pixelIslandDataStore.edit { it[Keys.CORNER_RADIUS_DP] = value.coerceIn(12f, 36f) }
    }

    suspend fun setIslandOpacity(value: Float) {
        context.pixelIslandDataStore.edit { it[Keys.ISLAND_OPACITY] = value.coerceIn(0.65f, 0.98f) }
    }

    suspend fun resetCalibration() {
        val defaults = IslandSettings()
        context.pixelIslandDataStore.edit { prefs ->
            prefs[Keys.OFFSET_X_DP] = defaults.offsetXdp
            prefs[Keys.OFFSET_Y_DP] = defaults.offsetYdp
            prefs[Keys.PILL_HEIGHT_DP] = defaults.pillHeightDp
            prefs[Keys.CORNER_RADIUS_DP] = defaults.cornerRadiusDp
            prefs[Keys.ISLAND_OPACITY] = defaults.islandOpacity
        }
    }
}
