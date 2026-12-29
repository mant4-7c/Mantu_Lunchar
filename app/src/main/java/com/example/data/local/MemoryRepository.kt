package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.mantuMemoryStore by preferencesDataStore(name = "mantu_persistent_memory_v4")

data class MemoryFact(
    val id: String = UUID.randomUUID().toString().take(8),
    val text: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class FavoriteContact(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val phone: String
)

data class SavedReminder(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String,
    val timeLabel: String,
    val done: Boolean = false
)

/**
 * Fully customizable folder: name, icon key, glow color hex, size scale, and apps inside.
 */
data class AppFolder(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val packageNames: List<String> = emptyList(),
    val iconKey: String = "FOLDER", // FOLDER, STAR, BOLT, GAMES, WORK, SOCIAL, MUSIC, HEART, SHIELD, ROCKET
    val colorHex: String = "#20F0FF",
    val sizeScale: Float = 1.0f // 0.85f (Small), 1.0f (Normal), 1.2f (Large)
)

/**
 * Per-app customization: custom name, custom built-in icon key or gallery URI, glow color, and custom size scale.
 */
data class AppCustomization(
    val packageName: String,
    val customName: String = "",
    val customIconKey: String = "", // "" = original Android app icon, or "STAR","BOLT","CHAT","CAMERA","MUSIC","MAP","GAME","WORK","HEART","SHIELD","ROCKET","GALLERY"
    val customIconUri: String = "",
    val accentHex: String = "#20F0FF",
    val sizeScale: Float = 1.0f // 0.8f, 1.0f, 1.2f, 1.38f
)

data class AssistantPreferences(
    val userName: String = "Mantu",
    val coreMode: String = "FOCUS",
    val languageMode: String = "ENGLISH", // ENGLISH, KANNADA, HINDI, TAMIL, TELUGU
    val translatorTarget: String = "",
    val voiceReplyEnabled: Boolean = true,
    val callAnnouncerEnabled: Boolean = true,
    val instructionsSeen: Boolean = false,
    val globalIconSizeDp: Float = 48f, // 38f..68f
    val globalIconShape: String = "SHARP", // CIRCLE, ROUNDED, SHARP, SQUARE
    val memories: List<MemoryFact> = emptyList(),
    val favoriteContacts: List<FavoriteContact> = emptyList(),
    val reminders: List<SavedReminder> = emptyList(),
    val folders: List<AppFolder> = emptyList(),
    val appCustomizations: Map<String, AppCustomization> = emptyMap(),
    val favoritePackages: Set<String> = emptySet(),
    val hiddenPackages: Set<String> = emptySet()
)

/**
 * DataStore-backed store for language, launcher customization (app icon/size/name),
 * custom folders, first-install instruction flag, and user preferences.
 */
class MemoryRepository(private val context: Context) {
    private val keyUserName = stringPreferencesKey("user_name")
    private val keyCoreMode = stringPreferencesKey("core_mode")
    private val keyLanguageMode = stringPreferencesKey("language_mode")
    private val keyTranslatorTarget = stringPreferencesKey("translator_target")
    private val keyVoiceReply = booleanPreferencesKey("voice_reply_enabled")
    private val keyCallAnnouncer = booleanPreferencesKey("call_announcer_enabled")
    private val keyInstructionsSeen = booleanPreferencesKey("instructions_seen")
    private val keyGlobalIconSize = floatPreferencesKey("global_icon_size_dp")
    private val keyGlobalIconShape = stringPreferencesKey("global_icon_shape")
    private val keyMemoriesJson = stringPreferencesKey("memories_json")
    private val keyContactsJson = stringPreferencesKey("contacts_json")
    private val keyRemindersJson = stringPreferencesKey("reminders_json")
    private val keyFoldersJson = stringPreferencesKey("folders_json")
    private val keyAppCustomJson = stringPreferencesKey("app_customizations_json")
    private val keyFavoritePackagesJson = stringPreferencesKey("favorite_packages_json")
    private val keyHiddenPackagesJson = stringPreferencesKey("hidden_packages_json")

    val preferencesFlow: Flow<AssistantPreferences> = context.mantuMemoryStore.data.map { prefs ->
        val savedLang = prefs[keyLanguageMode] ?: "ENGLISH"
        val cleanLang = if (savedLang.equals("HINGLISH", ignoreCase = true)) "ENGLISH" else savedLang
        AssistantPreferences(
            userName = prefs[keyUserName] ?: "Mantu",
            coreMode = prefs[keyCoreMode] ?: "FOCUS",
            languageMode = cleanLang,
            translatorTarget = prefs[keyTranslatorTarget] ?: "",
            voiceReplyEnabled = prefs[keyVoiceReply] ?: true,
            callAnnouncerEnabled = prefs[keyCallAnnouncer] ?: true,
            instructionsSeen = prefs[keyInstructionsSeen] ?: false,
            globalIconSizeDp = (prefs[keyGlobalIconSize] ?: 48f).coerceIn(38f, 68f),
            globalIconShape = prefs[keyGlobalIconShape] ?: "SHARP",
            memories = parseMemories(prefs[keyMemoriesJson].orEmpty()),
            favoriteContacts = parseContacts(prefs[keyContactsJson].orEmpty()),
            reminders = parseReminders(prefs[keyRemindersJson].orEmpty()),
            folders = parseFolders(prefs[keyFoldersJson].orEmpty()),
            appCustomizations = parseAppCustomizations(prefs[keyAppCustomJson].orEmpty()),
            favoritePackages = parseStringSet(prefs[keyFavoritePackagesJson].orEmpty()),
            hiddenPackages = parseStringSet(prefs[keyHiddenPackagesJson].orEmpty())
        )
    }

    suspend fun setUserName(name: String) {
        context.mantuMemoryStore.edit { it[keyUserName] = name.trim().ifBlank { "Mantu" }.take(32) }
    }

    suspend fun setCoreMode(mode: String) {
        context.mantuMemoryStore.edit { it[keyCoreMode] = mode }
    }

    suspend fun setLanguageMode(lang: String) {
        val clean = if (lang.equals("HINGLISH", ignoreCase = true)) "ENGLISH" else lang
        context.mantuMemoryStore.edit { it[keyLanguageMode] = clean }
    }

    suspend fun setTranslatorTarget(target: String) {
        context.mantuMemoryStore.edit { it[keyTranslatorTarget] = target }
    }

    suspend fun setVoiceReplyEnabled(enabled: Boolean) {
        context.mantuMemoryStore.edit { it[keyVoiceReply] = enabled }
    }

    suspend fun setCallAnnouncerEnabled(enabled: Boolean) {
        context.mantuMemoryStore.edit { it[keyCallAnnouncer] = enabled }
    }

    suspend fun setInstructionsSeen(seen: Boolean) {
        context.mantuMemoryStore.edit { it[keyInstructionsSeen] = seen }
    }

    suspend fun setGlobalIconSize(sizeDp: Float) {
        context.mantuMemoryStore.edit { it[keyGlobalIconSize] = sizeDp.coerceIn(38f, 68f) }
    }

    suspend fun setGlobalIconShape(shape: String) {
        context.mantuMemoryStore.edit { it[keyGlobalIconShape] = shape }
    }

    // --- Per-App Customization (Icon, Size, Name, Color) ---

    suspend fun saveAppCustomization(custom: AppCustomization) {
        context.mantuMemoryStore.edit { prefs ->
            val map = parseAppCustomizations(prefs[keyAppCustomJson].orEmpty()).toMutableMap()
            map[custom.packageName] = custom
            prefs[keyAppCustomJson] = serializeAppCustomizations(map)
        }
    }

    suspend fun resetAppCustomization(packageName: String) {
        context.mantuMemoryStore.edit { prefs ->
            val map = parseAppCustomizations(prefs[keyAppCustomJson].orEmpty()).toMutableMap()
            map.remove(packageName)
            prefs[keyAppCustomJson] = serializeAppCustomizations(map)
        }
    }

    // --- Favorite & Hidden Apps ---

    suspend fun toggleFavoritePackage(packageName: String): Boolean {
        var added = false
        context.mantuMemoryStore.edit { prefs ->
            val set = parseStringSet(prefs[keyFavoritePackagesJson].orEmpty()).toMutableSet()
            if (packageName in set) {
                set.remove(packageName)
                added = false
            } else {
                set.add(packageName)
                added = true
            }
            prefs[keyFavoritePackagesJson] = serializeStringSet(set)
        }
        return added
    }

    suspend fun setFavoritePackage(packageName: String, favorite: Boolean) {
        context.mantuMemoryStore.edit { prefs ->
            val set = parseStringSet(prefs[keyFavoritePackagesJson].orEmpty()).toMutableSet()
            if (favorite) set.add(packageName) else set.remove(packageName)
            prefs[keyFavoritePackagesJson] = serializeStringSet(set)
        }
    }

    suspend fun toggleHiddenPackage(packageName: String): Boolean {
        var hidden = false
        context.mantuMemoryStore.edit { prefs ->
            val set = parseStringSet(prefs[keyHiddenPackagesJson].orEmpty()).toMutableSet()
            if (packageName in set) {
                set.remove(packageName)
                hidden = false
            } else {
                set.add(packageName)
                hidden = true
            }
            prefs[keyHiddenPackagesJson] = serializeStringSet(set)
        }
        return hidden
    }

    suspend fun setHiddenPackage(packageName: String, hidden: Boolean) {
        context.mantuMemoryStore.edit { prefs ->
            val set = parseStringSet(prefs[keyHiddenPackagesJson].orEmpty()).toMutableSet()
            if (hidden) set.add(packageName) else set.remove(packageName)
            prefs[keyHiddenPackagesJson] = serializeStringSet(set)
        }
    }

    // --- Custom App Folders CRUD & Customization ---

    suspend fun createFolder(
        name: String,
        iconKey: String = "FOLDER",
        colorHex: String = "#20F0FF",
        sizeScale: Float = 1.0f
    ) {
        val clean = name.trim().take(28)
        if (clean.isBlank()) return
        context.mantuMemoryStore.edit { prefs ->
            val list = parseFolders(prefs[keyFoldersJson].orEmpty()).toMutableList()
            list.add(0, AppFolder(name = clean, iconKey = iconKey, colorHex = colorHex, sizeScale = sizeScale))
            prefs[keyFoldersJson] = serializeFolders(list.take(24))
        }
    }

    suspend fun updateFolder(folder: AppFolder) {
        context.mantuMemoryStore.edit { prefs ->
            val list = parseFolders(prefs[keyFoldersJson].orEmpty()).map {
                if (it.id == folder.id) folder else it
            }
            prefs[keyFoldersJson] = serializeFolders(list)
        }
    }

    suspend fun deleteFolder(folderId: String) {
        context.mantuMemoryStore.edit { prefs ->
            val list = parseFolders(prefs[keyFoldersJson].orEmpty()).filterNot { it.id == folderId }
            prefs[keyFoldersJson] = serializeFolders(list)
        }
    }

    suspend fun toggleAppInFolder(folderId: String, packageName: String) {
        context.mantuMemoryStore.edit { prefs ->
            val list = parseFolders(prefs[keyFoldersJson].orEmpty()).map { folder ->
                if (folder.id == folderId) {
                    val updated = if (packageName in folder.packageNames) {
                        folder.packageNames - packageName
                    } else {
                        folder.packageNames + packageName
                    }
                    folder.copy(packageNames = updated.distinct())
                } else folder
            }
            prefs[keyFoldersJson] = serializeFolders(list)
        }
    }

    suspend fun addMemory(factText: String) {
        val clean = factText.trim().take(240)
        if (clean.isBlank()) return
        context.mantuMemoryStore.edit { prefs ->
            val list = parseMemories(prefs[keyMemoriesJson].orEmpty()).toMutableList()
            list.add(0, MemoryFact(text = clean))
            prefs[keyMemoriesJson] = serializeMemories(list.take(50))
        }
    }

    suspend fun removeMemory(id: String) {
        context.mantuMemoryStore.edit { prefs ->
            val list = parseMemories(prefs[keyMemoriesJson].orEmpty()).filterNot { it.id == id }
            prefs[keyMemoriesJson] = serializeMemories(list)
        }
    }

    suspend fun clearAllMemories() {
        context.mantuMemoryStore.edit { it[keyMemoriesJson] = "[]" }
    }

    suspend fun addFavoriteContact(name: String, phone: String) {
        val cleanName = name.trim().take(40)
        val cleanPhone = phone.trim().filter { it.isDigit() || it == '+' }.take(20)
        if (cleanName.isBlank() || cleanPhone.isBlank()) return
        context.mantuMemoryStore.edit { prefs ->
            val list = parseContacts(prefs[keyContactsJson].orEmpty()).toMutableList()
            list.add(0, FavoriteContact(name = cleanName, phone = cleanPhone))
            prefs[keyContactsJson] = serializeContacts(list.take(20))
        }
    }

    suspend fun removeFavoriteContact(id: String) {
        context.mantuMemoryStore.edit { prefs ->
            val list = parseContacts(prefs[keyContactsJson].orEmpty()).filterNot { it.id == id }
            prefs[keyContactsJson] = serializeContacts(list)
        }
    }

    suspend fun addReminder(title: String, timeLabel: String) {
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isBlank()) return
        context.mantuMemoryStore.edit { prefs ->
            val list = parseReminders(prefs[keyRemindersJson].orEmpty()).toMutableList()
            list.add(0, SavedReminder(title = cleanTitle, timeLabel = timeLabel.ifBlank { "Today" }))
            prefs[keyRemindersJson] = serializeReminders(list.take(30))
        }
    }

    suspend fun toggleReminder(id: String) {
        context.mantuMemoryStore.edit { prefs ->
            val list = parseReminders(prefs[keyRemindersJson].orEmpty()).map {
                if (it.id == id) it.copy(done = !it.done) else it
            }
            prefs[keyRemindersJson] = serializeReminders(list)
        }
    }

    suspend fun deleteReminder(id: String) {
        context.mantuMemoryStore.edit { prefs ->
            val list = parseReminders(prefs[keyRemindersJson].orEmpty()).filterNot { it.id == id }
            prefs[keyRemindersJson] = serializeReminders(list)
        }
    }

    private fun parseAppCustomizations(raw: String): Map<String, AppCustomization> = runCatching {
        if (raw.isBlank()) return emptyMap()
        val arr = JSONArray(raw)
        buildMap {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pkg = o.optString("pkg")
                if (pkg.isNotBlank()) {
                    put(
                        pkg,
                        AppCustomization(
                            packageName = pkg,
                            customName = o.optString("name", ""),
                            customIconKey = o.optString("iconKey", ""),
                            customIconUri = o.optString("iconUri", ""),
                            accentHex = o.optString("accent", "#20F0FF"),
                            sizeScale = o.optDouble("size", 1.0).toFloat().coerceIn(0.75f, 1.45f)
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyMap())

    private fun serializeAppCustomizations(map: Map<String, AppCustomization>): String = JSONArray().apply {
        map.values.forEach { c ->
            put(
                JSONObject()
                    .put("pkg", c.packageName)
                    .put("name", c.customName)
                    .put("iconKey", c.customIconKey)
                    .put("iconUri", c.customIconUri)
                    .put("accent", c.accentHex)
                    .put("size", c.sizeScale.toDouble())
            )
        }
    }.toString()

    private fun parseFolders(raw: String): List<AppFolder> = runCatching {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val pkgsArr = o.optJSONArray("pkgs") ?: JSONArray()
            val pkgs = (0 until pkgsArr.length()).map { j -> pkgsArr.optString(j) }.filter { it.isNotBlank() }
            AppFolder(
                id = o.optString("id"),
                name = o.optString("name"),
                packageNames = pkgs,
                iconKey = o.optString("iconKey", "FOLDER"),
                colorHex = o.optString("colorHex", "#20F0FF"),
                sizeScale = o.optDouble("sizeScale", 1.0).toFloat().coerceIn(0.8f, 1.3f)
            )
        }
    }.getOrDefault(emptyList())

    private fun serializeFolders(list: List<AppFolder>): String = JSONArray().apply {
        list.forEach { f ->
            val pkgs = JSONArray().apply { f.packageNames.forEach { put(it) } }
            put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("pkgs", pkgs)
                    .put("iconKey", f.iconKey)
                    .put("colorHex", f.colorHex)
                    .put("sizeScale", f.sizeScale.toDouble())
            )
        }
    }.toString()

    private fun parseMemories(raw: String): List<MemoryFact> = runCatching {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            MemoryFact(o.optString("id"), o.optString("text"), o.optLong("createdAtMs"))
        }
    }.getOrDefault(emptyList())

    private fun serializeMemories(list: List<MemoryFact>): String = JSONArray().apply {
        list.forEach { m ->
            put(JSONObject().put("id", m.id).put("text", m.text).put("createdAtMs", m.createdAtMs))
        }
    }.toString()

    private fun parseContacts(raw: String): List<FavoriteContact> = runCatching {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            FavoriteContact(o.optString("id"), o.optString("name"), o.optString("phone"))
        }
    }.getOrDefault(emptyList())

    private fun serializeContacts(list: List<FavoriteContact>): String = JSONArray().apply {
        list.forEach { c ->
            put(JSONObject().put("id", c.id).put("name", c.name).put("phone", c.phone))
        }
    }.toString()

    private fun parseReminders(raw: String): List<SavedReminder> = runCatching {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SavedReminder(o.optString("id"), o.optString("title"), o.optString("timeLabel"), o.optBoolean("done"))
        }
    }.getOrDefault(emptyList())

    private fun serializeReminders(list: List<SavedReminder>): String = JSONArray().apply {
        list.forEach { r ->
            put(JSONObject().put("id", r.id).put("title", r.title).put("timeLabel", r.timeLabel).put("done", r.done))
        }
    }.toString()

    private fun parseStringSet(raw: String): Set<String> = runCatching {
        if (raw.isBlank()) return emptySet()
        val arr = JSONArray(raw)
        buildSet {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i)
                if (item.isNotBlank()) add(item)
            }
        }
    }.getOrDefault(emptySet())

    private fun serializeStringSet(set: Set<String>): String = JSONArray().apply {
        set.forEach { put(it) }
    }.toString()
}
