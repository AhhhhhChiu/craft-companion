package com.ahhhhhchiu.craftcompanion.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "craft_companion_settings"
)

class SettingsStore(private val context: Context) {

    val configFlow: Flow<CraftConfig> = context.settingsDataStore.data.map { prefs ->
        CraftConfig(
            baseUrl = prefs[KEY_BASE_URL].orEmpty(),
            token = prefs[KEY_TOKEN].orEmpty(),
            inboxDocId = prefs[KEY_INBOX_DOC_ID].orEmpty()
        )
    }

    suspend fun getConfig(): CraftConfig = configFlow.first()

    suspend fun saveConfig(config: CraftConfig) {
        val normalized = config.normalized()
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_BASE_URL] = normalized.baseUrl
            prefs[KEY_TOKEN] = normalized.token
            prefs[KEY_INBOX_DOC_ID] = normalized.inboxDocId
        }
    }

    companion object {
        private val KEY_BASE_URL = stringPreferencesKey("base_url")
        private val KEY_TOKEN = stringPreferencesKey("token")
        private val KEY_INBOX_DOC_ID = stringPreferencesKey("inbox_doc_id")

        private val prettyJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            prettyPrint = true
            encodeDefaults = true
        }

        fun exportJson(config: CraftConfig): String =
            prettyJson.encodeToString(config.normalized())

        fun importJson(raw: String): Result<CraftConfig> = runCatching {
            val trimmed = raw.trim()
            require(trimmed.isNotEmpty()) { "配置 JSON 不能为空" }
            val decoded = prettyJson.decodeFromString<CraftConfig>(trimmed).normalized()
            require(decoded.baseUrl.isNotBlank()) { "JSON 中缺少 baseUrl" }
            decoded
        }
    }
}
