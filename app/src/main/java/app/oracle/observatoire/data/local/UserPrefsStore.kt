package app.oracle.observatoire.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.oracleUserPrefs by preferencesDataStore(name = "oracle_user_state")

data class UserPreferencesState(
    val readIds: Set<String> = emptySet(),
    val newIds: Set<String> = emptySet(),
    val lastSyncEpochMs: Long = 0L,
    val lastContentVersion: String = "",
    val hasSeenSwipeHint: Boolean = false,
    val latestRemoteAppVersionCode: Int = 0,
    val latestRemoteApkUrl: String = "",
    val schemaUpgradeRequired: Boolean = false
)

class UserPrefsStore(private val context: Context) {
    private object Keys {
        val READ_IDS = stringSetPreferencesKey("read_prediction_ids")
        val NEW_IDS = stringSetPreferencesKey("new_prediction_ids")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_epoch_ms")
        val LAST_CONTENT_VERSION = stringPreferencesKey("last_content_version")
        val SEEN_SWIPE_HINT = booleanPreferencesKey("has_seen_swipe_hint")
        val LATEST_APP_VERSION = intPreferencesKey("latest_remote_app_version_code")
        val LATEST_APK_URL = stringPreferencesKey("latest_remote_apk_url")
        val SCHEMA_UPGRADE_REQUIRED = booleanPreferencesKey("schema_upgrade_required")
    }

    val stateFlow: Flow<UserPreferencesState> = context.oracleUserPrefs.data.map { prefs ->
        UserPreferencesState(
            readIds = prefs[Keys.READ_IDS] ?: emptySet(),
            newIds = prefs[Keys.NEW_IDS] ?: emptySet(),
            lastSyncEpochMs = prefs[Keys.LAST_SYNC_MS] ?: 0L,
            lastContentVersion = prefs[Keys.LAST_CONTENT_VERSION] ?: "",
            hasSeenSwipeHint = prefs[Keys.SEEN_SWIPE_HINT] ?: false,
            latestRemoteAppVersionCode = prefs[Keys.LATEST_APP_VERSION] ?: 0,
            latestRemoteApkUrl = prefs[Keys.LATEST_APK_URL] ?: "",
            schemaUpgradeRequired = prefs[Keys.SCHEMA_UPGRADE_REQUIRED] ?: false
        )
    }

    suspend fun current(): UserPreferencesState = stateFlow.first()

    suspend fun markPredictionRead(id: String) {
        context.oracleUserPrefs.edit { prefs ->
            val currentRead = prefs[Keys.READ_IDS]?.toMutableSet() ?: mutableSetOf()
            currentRead.add(id)
            prefs[Keys.READ_IDS] = currentRead

            val currentNew = prefs[Keys.NEW_IDS]?.toMutableSet() ?: mutableSetOf()
            if (currentNew.remove(id)) {
                prefs[Keys.NEW_IDS] = currentNew
            }
        }
    }

    suspend fun markSwipeHintSeen() {
        context.oracleUserPrefs.edit { prefs ->
            prefs[Keys.SEEN_SWIPE_HINT] = true
        }
    }

    suspend fun recordSyncSuccess(
        contentVersion: String,
        newlyAddedIds: Set<String>,
        latestAppVersionCode: Int,
        apkUrl: String
    ) {
        context.oracleUserPrefs.edit { prefs ->
            prefs[Keys.LAST_CONTENT_VERSION] = contentVersion
            prefs[Keys.LAST_SYNC_MS] = System.currentTimeMillis()
            prefs[Keys.LATEST_APP_VERSION] = latestAppVersionCode
            if (apkUrl.isNotBlank()) prefs[Keys.LATEST_APK_URL] = apkUrl
            prefs[Keys.SCHEMA_UPGRADE_REQUIRED] = false

            if (newlyAddedIds.isNotEmpty()) {
                val readIds = prefs[Keys.READ_IDS] ?: emptySet()
                val existingNew = prefs[Keys.NEW_IDS]?.toMutableSet() ?: mutableSetOf()
                existingNew.addAll(newlyAddedIds - readIds)
                prefs[Keys.NEW_IDS] = existingNew
            }
        }
    }

    suspend fun recordCheckWithoutChanges(latestAppVersionCode: Int, apkUrl: String) {
        context.oracleUserPrefs.edit { prefs ->
            prefs[Keys.LAST_SYNC_MS] = System.currentTimeMillis()
            prefs[Keys.LATEST_APP_VERSION] = latestAppVersionCode
            if (apkUrl.isNotBlank()) prefs[Keys.LATEST_APK_URL] = apkUrl
            prefs[Keys.SCHEMA_UPGRADE_REQUIRED] = false
        }
    }

    suspend fun recordSchemaUpgradeRequired(latestAppVersionCode: Int, apkUrl: String) {
        context.oracleUserPrefs.edit { prefs ->
            prefs[Keys.LATEST_APP_VERSION] = latestAppVersionCode
            if (apkUrl.isNotBlank()) prefs[Keys.LATEST_APK_URL] = apkUrl
            prefs[Keys.SCHEMA_UPGRADE_REQUIRED] = true
        }
    }

    suspend fun seedInitialVersionIfEmpty(contentVersion: String) {
        context.oracleUserPrefs.edit { prefs ->
            if (prefs[Keys.LAST_CONTENT_VERSION].isNullOrBlank()) {
                prefs[Keys.LAST_CONTENT_VERSION] = contentVersion
                prefs[Keys.LAST_SYNC_MS] = System.currentTimeMillis()
            }
        }
    }
}
