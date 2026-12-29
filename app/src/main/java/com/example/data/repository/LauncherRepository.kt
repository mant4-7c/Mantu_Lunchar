package com.example.data.repository

import android.content.Context
import android.os.Build
import com.example.R
import com.example.core.logging.OperationType
import com.example.core.logging.handleFirestoreError
import com.example.core.security.EncryptionManager
import com.example.data.model.InstalledPlugin
import com.example.data.model.LauncherLayout
import com.example.data.model.LauncherPresets
import com.example.data.model.LauncherThemeConfig
import com.example.data.model.TelemetryEvent
import com.example.data.model.UserProfile
import com.example.data.model.defaultGestures
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class LauncherRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    companion object {
        private const val CACHE_SIZE_BYTES = 64L * 1024L * 1024L // 64 MB offline cache

        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(databaseId)
            runCatching {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(
                        persistentCacheSettings {
                            setSizeBytes(CACHE_SIZE_BYTES)
                        }
                    )
                }
            }
            return instance
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun deviceModelName(): String {
        val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        return model.ifBlank { "Android Device" }.take(80)
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        return cleaned.ifBlank { "doc_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
    }

    // --- Real-time Observation Streams (with ESTIMATE & Auth-safe logging) ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeLayouts(userId: String): Flow<List<LauncherLayout>> = flow {
        val path = "users/$userId/layouts"
        emitAll(
            db.collection("users").document(userId).collection("layouts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LauncherLayout::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeThemes(userId: String): Flow<List<LauncherThemeConfig>> = flow {
        val path = "users/$userId/themes"
        emitAll(
            db.collection("users").document(userId).collection("themes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LauncherThemeConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePlugins(userId: String): Flow<List<InstalledPlugin>> = flow {
        val path = "users/$userId/plugins"
        emitAll(
            db.collection("users").document(userId).collection("plugins")
                .snapshots()
                .map { snap ->
                    snap.toObjects(InstalledPlugin::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeTelemetry(userId: String): Flow<List<TelemetryEvent>> = flow {
        val path = "users/$userId/telemetry"
        emitAll(
            db.collection("users").document(userId).collection("telemetry")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TelemetryEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- Initial First-Run Seed (Idempotent) ---

    suspend fun ensureInitialUserWorkspace(displayName: String): Result<Unit> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            currentPath = userRef.path
            val existingProfile = userRef.get().await()
            if (!existingProfile.exists()) {
                val defaultLayoutId = "layout_trek_command"
                val defaultThemeId = "theme_trek_tactical"
                val keyFingerprint = EncryptionManager.getKeyFingerprint(uid)
                val safeName = displayName.trim().ifBlank { "Creator" }.take(60)

                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "activeLayoutId" to defaultLayoutId,
                    "activeThemeId" to defaultThemeId,
                    "themeMode" to "DARK",
                    "languageCode" to "en",
                    "biometricEnabled" to false,
                    "mfaEnabled" to false,
                    "onboardingCompleted" to false,
                    "voiceControlEnabled" to true,
                    "cameraGestureEnabled" to false,
                    "encryptionKeyFingerprint" to keyFingerprint,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(profilePayload).await()

                // Seed initial flagship TREK Tactical HUD + Total Launcher freeform workspace
                val preset = LauncherPresets.templates.first()
                val encryptedWelcomeNote = EncryptionManager.encrypt(
                    "STARDATE LOG: Long-press any empty space to enter Freeform Edit Mode. Drag & resize any object freely."
                )
                val layoutRef = userRef.collection("layouts").document(defaultLayoutId)
                currentPath = layoutRef.path
                layoutRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to preset.name,
                        "templateKey" to preset.key,
                        "gridColumns" to preset.gridColumns.toLong(),
                        "gridRows" to preset.gridRows.toLong(),
                        "wallpaperKey" to preset.wallpaperKey,
                        "iconScale" to 1.0,
                        "showLabels" to true,
                        "items" to preset.tiles.map { it.toFirestoreMap() },
                        "gestureMappings" to defaultGestures(),
                        "encryptedPrivateMeta" to encryptedWelcomeNote,
                        "deviceOrigin" to deviceModelName(),
                        "version" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                // Seed default TREK theme
                val themeRef = userRef.collection("themes").document(defaultThemeId)
                currentPath = themeRef.path
                themeRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to "TREK Tactical Amber",
                        "accentHex" to "#FF9900",
                        "surfaceHex" to "#0B0D12",
                        "cornerRadiusDp" to 22L,
                        "glassOpacity" to 0.86,
                        "iconShape" to "ROUNDED",
                        "fontScale" to 1.0,
                        "darkSurface" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                // Seed two default core plugins
                LauncherPresets.pluginCatalog.take(2).forEach { spec ->
                    val pluginId = sanitizeDocId("plugin_${spec.pluginKey}")
                    val pluginRef = userRef.collection("plugins").document(pluginId)
                    currentPath = pluginRef.path
                    pluginRef.set(
                        mapOf(
                            "userId" to uid,
                            "pluginKey" to spec.pluginKey,
                            "name" to spec.name,
                            "author" to spec.author,
                            "version" to spec.version,
                            "category" to spec.category,
                            "enabled" to true,
                            "configJson" to spec.defaultConfigJson,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                // Log initial workspace bootstrap event
                logTelemetry(
                    eventType = "SYNC",
                    label = "Workspace Initialized",
                    durationMs = 24L,
                    severity = "INFO",
                    details = "AES-256-GCM vault and default Obsidian Minimal template provisioned"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, currentPath)
            Result.failure(e)
        }
    }

    // --- Profile Mutations (Action-Separated for Rule Parity) ---

    suspend fun updateProfilePreferences(
        activeLayoutId: String? = null,
        activeThemeId: String? = null,
        themeMode: String? = null,
        languageCode: String? = null,
        onboardingCompleted: Boolean? = null,
        voiceControlEnabled: Boolean? = null,
        cameraGestureEnabled: Boolean? = null
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val updates = buildMap<String, Any?> {
                activeLayoutId?.let { put("activeLayoutId", it.take(128)) }
                activeThemeId?.let { put("activeThemeId", it.take(128)) }
                themeMode?.takeIf { it in listOf("SYSTEM", "DARK", "LIGHT") }?.let { put("themeMode", it) }
                languageCode?.takeIf { it in listOf("en", "kn", "es", "fr", "de", "ja", "hi") }?.let { put("languageCode", it) }
                onboardingCompleted?.let { put("onboardingCompleted", it) }
                voiceControlEnabled?.let { put("voiceControlEnabled", it) }
                cameraGestureEnabled?.let { put("cameraGestureEnabled", it) }
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null } as Map<String, Any>
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileSecurity(
        biometricEnabled: Boolean? = null,
        mfaEnabled: Boolean? = null,
        mfaPinHash: String? = null,
        encryptionKeyFingerprint: String? = null
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val updates = buildMap<String, Any?> {
                biometricEnabled?.let { put("biometricEnabled", it) }
                mfaEnabled?.let { put("mfaEnabled", it) }
                mfaPinHash?.let { put("mfaPinHash", it.take(128)) }
                encryptionKeyFingerprint?.let { put("encryptionKeyFingerprint", it.take(128)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null } as Map<String, Any>
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Layout CRUD ---

    suspend fun createLayout(layout: LauncherLayout, explicitId: String? = null): Result<String> {
        var path = "users/unauthenticated/layouts"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(explicitId ?: "layout_${UUID.randomUUID().toString().replace("-", "").take(12)}")
            val ref = db.collection("users").document(uid).collection("layouts").document(docId)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "name" to layout.name.trim().ifBlank { "Custom Layout" }.take(60),
                "templateKey" to layout.templateKey.takeIf {
                    it in listOf("TREK_COMMAND", "TREK_DEEP_SPACE", "OBSIDIAN_MINIMAL", "ZEN_DAYLIGHT", "PRO_BLUEPRINT", "EXECUTIVE_GRID", "CUSTOM")
                }.orEmpty().ifBlank { "CUSTOM" },
                "gridColumns" to layout.gridColumns.coerceIn(3L, 8L),
                "gridRows" to layout.gridRows.coerceIn(4L, 12L),
                "wallpaperKey" to layout.wallpaperKey.takeIf {
                    it in listOf("trek_oled", "obsidian", "zen", "blueprint", "custom")
                }.orEmpty().ifBlank { "trek_oled" },
                "iconScale" to layout.iconScale.coerceIn(0.6, 1.5),
                "showLabels" to layout.showLabels,
                "items" to layout.items.take(60),
                "gestureMappings" to layout.gestureMappings.entries.take(16).associate { it.key to it.value },
                "encryptedPrivateMeta" to layout.encryptedPrivateMeta.take(16384),
                "deviceOrigin" to deviceModelName(),
                "version" to layout.version.coerceIn(1L, 100000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLayout(layout: LauncherLayout): Result<Unit> {
        var path = "users/unauthenticated/layouts/${layout.id}"
        return try {
            val uid = requireUserId()
            require(layout.id.isNotBlank()) { "Layout ID cannot be blank on update" }
            val ref = db.collection("users").document(uid).collection("layouts").document(layout.id)
            path = ref.path
            val updates = mapOf(
                "name" to layout.name.trim().ifBlank { "Custom Layout" }.take(60),
                "templateKey" to layout.templateKey.takeIf {
                    it in listOf("TREK_COMMAND", "TREK_DEEP_SPACE", "OBSIDIAN_MINIMAL", "ZEN_DAYLIGHT", "PRO_BLUEPRINT", "EXECUTIVE_GRID", "CUSTOM")
                }.orEmpty().ifBlank { "CUSTOM" },
                "gridColumns" to layout.gridColumns.coerceIn(3L, 8L),
                "gridRows" to layout.gridRows.coerceIn(4L, 12L),
                "wallpaperKey" to layout.wallpaperKey.takeIf {
                    it in listOf("trek_oled", "obsidian", "zen", "blueprint", "custom")
                }.orEmpty().ifBlank { "trek_oled" },
                "iconScale" to layout.iconScale.coerceIn(0.6, 1.5),
                "showLabels" to layout.showLabels,
                "items" to layout.items.take(60),
                "gestureMappings" to layout.gestureMappings.entries.take(16).associate { it.key to it.value },
                "encryptedPrivateMeta" to layout.encryptedPrivateMeta.take(16384),
                "deviceOrigin" to deviceModelName(),
                "version" to (layout.version + 1L).coerceIn(1L, 100000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLayout(layoutId: String): Result<Unit> {
        var path = "users/unauthenticated/layouts/$layoutId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("layouts").document(layoutId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Theme CRUD ---

    suspend fun saveTheme(theme: LauncherThemeConfig): Result<String> {
        var path = "users/unauthenticated/themes"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(
                theme.id.ifBlank { "theme_${UUID.randomUUID().toString().replace("-", "").take(10)}" }
            )
            val ref = db.collection("users").document(uid).collection("themes").document(docId)
            path = ref.path
            val safeAccent = theme.accentHex.trim().takeIf { it.length in 7..9 && it.startsWith("#") } ?: "#3B82F6"
            val safeSurface = theme.surfaceHex.trim().takeIf { it.length in 7..9 && it.startsWith("#") } ?: "#111827"
            val safeShape = theme.iconShape.takeIf { it in listOf("SQUIRCLE", "CIRCLE", "SHARP", "ROUNDED") } ?: "SQUIRCLE"
            val exists = ref.get().await().exists()
            if (exists) {
                ref.update(
                    mapOf(
                        "name" to theme.name.trim().ifBlank { "Custom Theme" }.take(60),
                        "accentHex" to safeAccent,
                        "surfaceHex" to safeSurface,
                        "cornerRadiusDp" to theme.cornerRadiusDp.coerceIn(0L, 32L),
                        "glassOpacity" to theme.glassOpacity.coerceIn(0.0, 1.0),
                        "iconShape" to safeShape,
                        "fontScale" to theme.fontScale.coerceIn(0.8, 1.4),
                        "darkSurface" to theme.darkSurface,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to theme.name.trim().ifBlank { "Custom Theme" }.take(60),
                        "accentHex" to safeAccent,
                        "surfaceHex" to safeSurface,
                        "cornerRadiusDp" to theme.cornerRadiusDp.coerceIn(0L, 32L),
                        "glassOpacity" to theme.glassOpacity.coerceIn(0.0, 1.0),
                        "iconShape" to safeShape,
                        "fontScale" to theme.fontScale.coerceIn(0.8, 1.4),
                        "darkSurface" to theme.darkSurface,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Developer Plugin CRUD ---

    suspend fun installPlugin(
        pluginKey: String,
        name: String,
        author: String,
        version: String,
        category: String,
        configJson: String
    ): Result<String> {
        var path = "users/unauthenticated/plugins"
        return try {
            val uid = requireUserId()
            val safeKey = pluginKey.trim().ifBlank { "dev.custom.plugin" }.take(64)
            val docId = sanitizeDocId("plugin_$safeKey")
            val ref = db.collection("users").document(uid).collection("plugins").document(docId)
            path = ref.path
            val safeCat = category.takeIf { it in listOf("WIDGET", "GESTURE", "THEME_ENGINE", "TELEMETRY") } ?: "WIDGET"
            val payload = mapOf(
                "userId" to uid,
                "pluginKey" to safeKey,
                "name" to name.trim().ifBlank { "Custom Plugin" }.take(60),
                "author" to author.trim().ifBlank { "Community Dev" }.take(60),
                "version" to version.trim().ifBlank { "1.0.0" }.take(20),
                "category" to safeCat,
                "enabled" to true,
                "configJson" to configJson.take(8192),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlugin(pluginId: String, enabled: Boolean, configJson: String): Result<Unit> {
        var path = "users/unauthenticated/plugins/$pluginId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("plugins").document(pluginId)
            path = ref.path
            ref.update(
                mapOf(
                    "enabled" to enabled,
                    "configJson" to configJson.take(8192),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlugin(pluginId: String): Result<Unit> {
        var path = "users/unauthenticated/plugins/$pluginId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("plugins").document(pluginId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time Telemetry & Error Logging ---

    suspend fun logTelemetry(
        eventType: String,
        label: String,
        durationMs: Long,
        severity: String = "INFO",
        details: String = ""
    ): Result<Unit> {
        var path = "users/unauthenticated/telemetry"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId("evt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}")
            val ref = db.collection("users").document(uid).collection("telemetry").document(docId)
            path = ref.path
            val safeType = eventType.takeIf {
                it in listOf("APP_LAUNCH", "GESTURE", "VOICE_CMD", "CAMERA_GESTURE", "SYNC", "ERROR", "PERF_FRAME")
            } ?: "PERF_FRAME"
            val safeSeverity = severity.takeIf { it in listOf("INFO", "WARN", "ERROR") } ?: "INFO"
            ref.set(
                mapOf(
                    "userId" to uid,
                    "eventType" to safeType,
                    "label" to label.trim().ifBlank { "Event" }.take(80),
                    "durationMs" to durationMs.coerceIn(0L, 600000L),
                    "severity" to safeSeverity,
                    "details" to details.take(1024),
                    "deviceModel" to deviceModelName(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTelemetryEvents(eventIds: List<String>): Result<Unit> {
        var path = "users/unauthenticated/telemetry"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            eventIds.take(50).forEach { id ->
                val ref = db.collection("users").document(uid).collection("telemetry").document(id)
                path = ref.path
                batch.delete(ref)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
