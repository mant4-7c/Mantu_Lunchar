package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.security.EncryptionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mantuOfflineDataStore by preferencesDataStore(name = "mantu_launcher_local_store")

data class OfflineCacheSnapshot(
    val cachedLayoutName: String = "Mantu Sci-Fi HUD",
    val cachedTemplateKey: String = "MANTU_SCIFI_CYAN",
    val cachedThemeMode: String = "DARK",
    val cachedAccentHex: String = "#00E5FF",
    val cachedLanguageCode: String = "en",
    val customWallpaperUri: String = "",
    val decryptedVaultNote: String = "",
    val encryptedVaultPreview: String = "",
    val lastCachedEpochMs: Long = 0L
)

/**
 * Local-first encrypted persistence layer backed by Jetpack DataStore + Android Keystore AES-256-GCM.
 * Allows Mantu Launcher to launch instantaneously with ZERO login or cloud requirement while preserving
 * user theme, layout, language, wallpaper, and encrypted notes across restarts.
 */
class OfflineCacheStore(private val context: Context) {
    private val keyLayoutName = stringPreferencesKey("cached_layout_name")
    private val keyTemplateKey = stringPreferencesKey("cached_template_key")
    private val keyThemeMode = stringPreferencesKey("cached_theme_mode")
    private val keyAccentHex = stringPreferencesKey("cached_accent_hex")
    private val keyLanguage = stringPreferencesKey("cached_language")
    private val keyCustomWallpaper = stringPreferencesKey("custom_wallpaper_uri")
    private val keyEncryptedVaultNote = stringPreferencesKey("encrypted_vault_note")
    private val keyEncryptedBackupBlob = stringPreferencesKey("encrypted_backup_blob")
    private val keyLastCachedMs = longPreferencesKey("last_cached_ms")

    val snapshotFlow: Flow<OfflineCacheSnapshot> = context.mantuOfflineDataStore.data.map { prefs ->
        val rawEncryptedNote = prefs[keyEncryptedVaultNote].orEmpty()
        OfflineCacheSnapshot(
            cachedLayoutName = prefs[keyLayoutName] ?: "Mantu Sci-Fi HUD",
            cachedTemplateKey = prefs[keyTemplateKey] ?: "MANTU_SCIFI_CYAN",
            cachedThemeMode = prefs[keyThemeMode] ?: "DARK",
            cachedAccentHex = prefs[keyAccentHex] ?: "#00E5FF",
            cachedLanguageCode = prefs[keyLanguage] ?: "en",
            customWallpaperUri = prefs[keyCustomWallpaper].orEmpty(),
            decryptedVaultNote = if (rawEncryptedNote.isNotBlank()) EncryptionManager.decrypt(rawEncryptedNote) else "",
            encryptedVaultPreview = rawEncryptedNote,
            lastCachedEpochMs = prefs[keyLastCachedMs] ?: 0L
        )
    }

    suspend fun cacheActiveState(
        layoutName: String,
        themeMode: String,
        languageCode: String,
        serializedBackupJson: String,
        templateKey: String? = null,
        accentHex: String? = null
    ) {
        val encryptedBlob = EncryptionManager.encrypt(serializedBackupJson)
        context.mantuOfflineDataStore.edit { prefs ->
            prefs[keyLayoutName] = layoutName
            if (templateKey != null) prefs[keyTemplateKey] = templateKey
            prefs[keyThemeMode] = themeMode
            if (accentHex != null) prefs[keyAccentHex] = accentHex
            prefs[keyLanguage] = languageCode
            prefs[keyEncryptedBackupBlob] = encryptedBlob
            prefs[keyLastCachedMs] = System.currentTimeMillis()
        }
    }

    suspend fun saveCustomWallpaperUri(uriString: String) {
        context.mantuOfflineDataStore.edit { prefs ->
            prefs[keyCustomWallpaper] = uriString
            prefs[keyLastCachedMs] = System.currentTimeMillis()
        }
    }

    suspend fun saveVaultNote(plaintextNote: String): String {
        val encrypted = EncryptionManager.encrypt(plaintextNote)
        context.mantuOfflineDataStore.edit { prefs ->
            prefs[keyEncryptedVaultNote] = encrypted
            prefs[keyLastCachedMs] = System.currentTimeMillis()
        }
        return encrypted
    }
}
