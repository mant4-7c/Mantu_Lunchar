package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.logging.LauncherErrorLogger
import com.example.core.security.EncryptionManager
import com.example.data.device.InstalledAppsProvider
import com.example.data.local.OfflineCacheSnapshot
import com.example.data.local.OfflineCacheStore
import com.example.data.model.CanvasTile
import com.example.data.model.InstalledAppInfo
import com.example.data.model.InstalledPlugin
import com.example.data.model.LauncherLayout
import com.example.data.model.LauncherPresets
import com.example.data.model.LauncherTemplateSpec
import com.example.data.model.LauncherThemeConfig
import com.example.data.model.PluginCatalogSpec
import com.example.data.model.TelemetryEvent
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.defaultGestures
import com.example.data.repository.LauncherRepository
import com.example.hardware.CameraGestureType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

enum class LauncherTab {
    HOME, STUDIO, PLUGINS, ANALYTICS, VAULT
}

data class SessionUiFlags(
    val activeTab: LauncherTab = LauncherTab.HOME,
    val editMode: Boolean = false,
    val snapToGrid: Boolean = true,
    val activePage: Int = 0,
    val selectedTileId: String? = null,
    val drawerOpen: Boolean = false,
    val menuOpen: Boolean = false,
    val voiceSheetOpen: Boolean = false,
    val vaultLocked: Boolean = false,
    val statusBanner: String? = null,
    val focusSecondsRemaining: Int = 25 * 60,
    val focusRunning: Boolean = false,
    val isOnline: Boolean = true
)

class LauncherViewModel(
    private val repository: LauncherRepository,
    private val offlineCache: OfflineCacheStore,
    private val appsProvider: InstalledAppsProvider,
    val currentUserId: String,
    private val initialDisplayName: String,
    val isCloudSignedIn: Boolean = false
) : ViewModel() {

    private val _session = MutableStateFlow(SessionUiFlags())
    val session: StateFlow<SessionUiFlags> = _session.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    // Local-first reactive stores so Mantu Launcher runs instantaneously with ZERO login required
    private val _localProfile = MutableStateFlow(
        UserProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = initialDisplayName,
            activeLayoutId = "layout_mantu_scifi",
            activeThemeId = "theme_mantu_scifi",
            themeMode = "DARK",
            languageCode = "en",
            onboardingCompleted = true,
            encryptionKeyFingerprint = EncryptionManager.getKeyFingerprint(currentUserId)
        )
    )
    private val _localLayouts = MutableStateFlow(buildDefaultLocalLayouts())
    private val _localThemes = MutableStateFlow(
        listOf(
            LauncherThemeConfig(
                id = "theme_mantu_scifi",
                userId = currentUserId,
                name = "Mantu Holographic Cyan",
                accentHex = "#00E5FF",
                surfaceHex = "#061522",
                cornerRadiusDp = 14L,
                glassOpacity = 0.86,
                iconShape = "SHARP",
                darkSurface = true
            )
        )
    )
    private val _localPlugins = MutableStateFlow(
        listOf(
            InstalledPlugin(
                id = "plugin_mantu_hud",
                userId = currentUserId,
                pluginKey = "dev.mantu.holographic_hud",
                name = "Mantu Holographic Matrix",
                author = "Mantu Labs",
                version = "2.6.18",
                category = "THEME",
                enabled = true,
                configJson = """{"radarSpeed":1.0,"scanlines":true,"accent":"#00E5FF"}"""
            )
        )
    )
    private val _localTelemetry = MutableStateFlow(
        listOf(
            TelemetryEvent(
                id = "boot_evt",
                userId = currentUserId,
                eventType = "PERF_FRAME",
                label = "Mantu HUD Cold Boot",
                durationMs = 14L,
                severity = "INFO",
                details = "Local-first holographic engine initialized",
                createdAt = Timestamp.now()
            )
        )
    )

    val offlineSnapshot: StateFlow<OfflineCacheSnapshot> = offlineCache.snapshotFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), OfflineCacheSnapshot())

    val profileState: StateFlow<UiState<UserProfile?>> =
        if (isCloudSignedIn) {
            repository.observeProfile(currentUserId).toSafeUiState("profile")
        } else {
            _localProfile.map<UserProfile, UiState<UserProfile?>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(_localProfile.value))
        }

    val layoutsState: StateFlow<UiState<List<LauncherLayout>>> =
        if (isCloudSignedIn) {
            repository.observeLayouts(currentUserId).toSafeUiState("layouts")
        } else {
            _localLayouts.map<List<LauncherLayout>, UiState<List<LauncherLayout>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(_localLayouts.value))
        }

    val themesState: StateFlow<UiState<List<LauncherThemeConfig>>> =
        if (isCloudSignedIn) {
            repository.observeThemes(currentUserId).toSafeUiState("themes")
        } else {
            _localThemes.map<List<LauncherThemeConfig>, UiState<List<LauncherThemeConfig>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(_localThemes.value))
        }

    val pluginsState: StateFlow<UiState<List<InstalledPlugin>>> =
        if (isCloudSignedIn) {
            repository.observePlugins(currentUserId).toSafeUiState("plugins")
        } else {
            _localPlugins.map<List<InstalledPlugin>, UiState<List<InstalledPlugin>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(_localPlugins.value))
        }

    val telemetryState: StateFlow<UiState<List<TelemetryEvent>>> =
        if (isCloudSignedIn) {
            repository.observeTelemetry(currentUserId).toSafeUiState("telemetry")
        } else {
            _localTelemetry.map<List<TelemetryEvent>, UiState<List<TelemetryEvent>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(_localTelemetry.value))
        }

    val activeProfile: StateFlow<UserProfile> = profileState
        .map { state -> (state as? UiState.Success)?.data ?: _localProfile.value }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), _localProfile.value)

    val activeLayout: StateFlow<LauncherLayout> = combine(activeProfile, layoutsState) { profile, layoutsUi ->
        val list = (layoutsUi as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == profile.activeLayoutId } ?: list.firstOrNull() ?: defaultFallbackLayout()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), defaultFallbackLayout())

    val activeTheme: StateFlow<LauncherThemeConfig> = combine(activeProfile, themesState) { profile, themesUi ->
        val list = (themesUi as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == profile.activeThemeId } ?: list.firstOrNull() ?: _localThemes.value.first()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), _localThemes.value.first())

    private var mfaGateCheckedOnce = false

    init {
        if (isCloudSignedIn) {
            bootstrapCloudWorkspace()
        } else {
            restoreLocalPreferences()
        }
        refreshInstalledApps()
        observeMfaInitialLock()
    }

    private fun buildDefaultLocalLayouts(): List<LauncherLayout> {
        val scifiCyan = LauncherPresets.templates[0]
        val scifiRed = LauncherPresets.templates[1]
        return listOf(
            LauncherLayout(
                id = "layout_mantu_scifi",
                userId = currentUserId,
                name = scifiCyan.name,
                templateKey = scifiCyan.key,
                gridColumns = scifiCyan.gridColumns.toLong(),
                gridRows = scifiCyan.gridRows.toLong(),
                wallpaperKey = scifiCyan.wallpaperKey,
                items = scifiCyan.tiles.map { it.toFirestoreMap() },
                gestureMappings = defaultGestures()
            ),
            LauncherLayout(
                id = "layout_mantu_crimson",
                userId = currentUserId,
                name = scifiRed.name,
                templateKey = scifiRed.key,
                gridColumns = scifiRed.gridColumns.toLong(),
                gridRows = scifiRed.gridRows.toLong(),
                wallpaperKey = scifiRed.wallpaperKey,
                items = scifiRed.tiles.map { it.toFirestoreMap() },
                gestureMappings = defaultGestures()
            )
        )
    }

    private fun restoreLocalPreferences() {
        viewModelScope.launch {
            val snap = runCatching { offlineCache.snapshotFlow.first() }.getOrNull() ?: return@launch
            val matchedTemplate = LauncherPresets.templates.firstOrNull { it.key == snap.cachedTemplateKey }
            _localProfile.value = _localProfile.value.copy(
                themeMode = snap.cachedThemeMode.ifBlank { "DARK" },
                languageCode = snap.cachedLanguageCode.ifBlank { "en" }
            )
            if (matchedTemplate != null && matchedTemplate.key != _localLayouts.value.firstOrNull()?.templateKey) {
                val existing = _localLayouts.value.firstOrNull { it.templateKey == matchedTemplate.key }
                if (existing != null) {
                    _localProfile.value = _localProfile.value.copy(activeLayoutId = existing.id)
                }
            }
            if (snap.cachedAccentHex.isNotBlank()) {
                _localThemes.value = _localThemes.value.mapIndexed { idx, t ->
                    if (idx == 0) t.copy(accentHex = snap.cachedAccentHex) else t
                }
            }
        }
    }

    private fun <T> Flow<T>.toSafeUiState(tagLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tagLabel", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $tagLabel"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun defaultFallbackLayout(): LauncherLayout {
        val preset = LauncherPresets.templates.first()
        return LauncherLayout(
            id = "layout_mantu_scifi",
            userId = currentUserId,
            name = preset.name,
            templateKey = preset.key,
            gridColumns = preset.gridColumns.toLong(),
            gridRows = preset.gridRows.toLong(),
            wallpaperKey = preset.wallpaperKey,
            items = preset.tiles.map { it.toFirestoreMap() },
            gestureMappings = defaultGestures()
        )
    }

    private fun bootstrapCloudWorkspace() {
        viewModelScope.launch {
            repository.ensureInitialUserWorkspace(initialDisplayName).onFailure { err ->
                showBanner("Local cache active (${err.localizedMessage ?: "offline"})")
            }
        }
    }

    private fun observeMfaInitialLock() {
        viewModelScope.launch {
            profileState.collect { state ->
                val profile = (state as? UiState.Success)?.data
                if (profile != null && !mfaGateCheckedOnce) {
                    mfaGateCheckedOnce = true
                    if (profile.mfaEnabled || profile.biometricEnabled) {
                        _session.value = _session.value.copy(vaultLocked = true)
                    }
                }
            }
        }
    }

    private fun appendTelemetry(eventType: String, label: String, durationMs: Long, severity: String = "INFO", details: String = "") {
        val evt = TelemetryEvent(
            id = "evt_${UUID.randomUUID().toString().take(8)}",
            userId = currentUserId,
            eventType = eventType,
            label = label.take(80),
            durationMs = durationMs.coerceAtLeast(0L),
            severity = severity,
            details = details.take(200),
            createdAt = Timestamp.now()
        )
        _localTelemetry.value = (listOf(evt) + _localTelemetry.value).take(60)
        if (isCloudSignedIn) {
            viewModelScope.launch {
                repository.logTelemetry(eventType, label, durationMs, severity, details)
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = appsProvider.loadInstalledApps()
        }
    }

    fun updateNetworkOnline(online: Boolean) {
        _session.value = _session.value.copy(isOnline = online)
    }

    fun selectTab(tab: LauncherTab) {
        _session.value = _session.value.copy(activeTab = tab, drawerOpen = false, menuOpen = false)
    }

    fun setEditMode(enabled: Boolean) {
        _session.value = _session.value.copy(
            editMode = enabled,
            selectedTileId = if (!enabled) null else _session.value.selectedTileId
        )
    }

    fun setSnapToGrid(enabled: Boolean) {
        _session.value = _session.value.copy(snapToGrid = enabled)
    }

    fun setActivePage(pageIndex: Int) {
        _session.value = _session.value.copy(activePage = pageIndex.coerceIn(0, 2))
    }

    fun selectTileForEditing(tileId: String?) {
        _session.value = _session.value.copy(selectedTileId = tileId)
    }

    fun setMenuOpen(open: Boolean) {
        _session.value = _session.value.copy(menuOpen = open)
    }

    fun setDrawerOpen(open: Boolean) {
        _session.value = _session.value.copy(drawerOpen = open, menuOpen = false)
    }

    fun setVoiceSheetOpen(open: Boolean) {
        _session.value = _session.value.copy(voiceSheetOpen = open)
    }

    fun lockVaultNow() {
        _session.value = _session.value.copy(vaultLocked = true)
    }

    fun unlockVaultSuccess() {
        _session.value = _session.value.copy(vaultLocked = false)
        showBanner("Vault unlocked")
    }

    fun verifyMfaPin(pin: String): Boolean {
        val hash = activeProfile.value.mfaPinHash.orEmpty()
        if (hash.isBlank()) return false
        val valid = EncryptionManager.verifyMfaPin(pin, hash)
        if (valid) {
            unlockVaultSuccess()
        } else {
            LauncherErrorLogger.record("WARN", "Security", "Invalid MFA PIN attempt")
        }
        return valid
    }

    fun clearBanner() {
        _session.value = _session.value.copy(statusBanner = null)
    }

    fun showBanner(message: String) {
        _session.value = _session.value.copy(statusBanner = message)
    }

    // --- Focus Timer Dynamic Widget Control ---

    fun toggleFocusTimer() {
        _session.value = _session.value.copy(focusRunning = !_session.value.focusRunning)
    }

    fun resetFocusTimer() {
        _session.value = _session.value.copy(focusRunning = false, focusSecondsRemaining = 25 * 60)
    }

    fun tickFocusTimer() {
        val current = _session.value
        if (current.focusRunning && current.focusSecondsRemaining > 0) {
            _session.value = current.copy(focusSecondsRemaining = current.focusSecondsRemaining - 1)
        } else if (current.focusRunning && current.focusSecondsRemaining == 0) {
            _session.value = current.copy(focusRunning = false)
            showBanner("CRON sprint complete!")
        }
    }

    // --- App Launching + Real-Time Latency Telemetry ---

    fun launchInstalledApp(app: InstalledAppInfo) {
        val latencyMs = appsProvider.launchApp(app.packageName)
        if (latencyMs != null) {
            _session.value = _session.value.copy(drawerOpen = false)
            appendTelemetry("APP_LAUNCH", app.label, latencyMs, "INFO", "package=${app.packageName}")
        } else {
            showBanner("Unable to launch ${app.label}")
        }
    }

    fun launchPackage(packageName: String, fallbackTitle: String) {
        val app = _installedApps.value.firstOrNull { it.packageName == packageName }
            ?: InstalledAppInfo(packageName = packageName, label = fallbackTitle)
        launchInstalledApp(app)
    }

    // --- Gesture Execution (Touch + Camera + Voice) ---

    fun handleTouchGesture(gestureKey: String) {
        val startNs = System.nanoTime()
        val action = activeLayout.value.gestureMappings[gestureKey] ?: defaultGestures()[gestureKey] ?: return
        executeLauncherAction(action, source = "GESTURE", triggerLabel = gestureKey, startNs = startNs)
    }

    fun handleCameraGesture(type: CameraGestureType, latencyMs: Long, details: String) {
        val mappingKey = when (type) {
            CameraGestureType.WAVE_RIGHT -> "cameraWave"
            CameraGestureType.WAVE_LEFT -> "swipeRight"
            CameraGestureType.HAND_COVER -> "cameraCover"
        }
        val action = activeLayout.value.gestureMappings[mappingKey] ?: defaultGestures()[mappingKey] ?: "NEXT_LAYOUT"
        executeLauncherAction(action, source = "CAMERA_GESTURE", triggerLabel = type.label, explicitDurationMs = latencyMs, details = details)
    }

    fun handleVoiceCommand(transcript: String, latencyMs: Long) {
        val lower = transcript.lowercase().trim()
        var matchedAction = "Voice: $transcript"
        when {
            lower.contains("red") || lower.contains("crimson") || lower.contains("alert") -> {
                applyTemplate(LauncherPresets.templates.first { it.key == "MANTU_SCIFI_RED" })
                matchedAction = "Switched to Mantu Crimson Alert HUD"
            }
            lower.contains("cyan") || lower.contains("mantu") || lower.contains("sci") -> {
                applyTemplate(LauncherPresets.templates.first { it.key == "MANTU_SCIFI_CYAN" })
                matchedAction = "Switched to Mantu Sci-Fi Cyan HUD"
            }
            lower.contains("trek") || lower.contains("lcars") -> {
                applyTemplate(LauncherPresets.templates.first { it.key == "TREK_COMMAND" })
                matchedAction = "Activated TREK Tactical HUD"
            }
            lower.contains("dark") -> {
                setThemeMode("DARK")
                matchedAction = "Switched to Dark Mode"
            }
            lower.contains("light") -> {
                setThemeMode("LIGHT")
                matchedAction = "Switched to Light Mode"
            }
            lower.contains("metric") || lower.contains("dashboard") || lower.contains("analytic") -> {
                selectTab(LauncherTab.ANALYTICS)
                matchedAction = "Opened Real-Time Metrics"
            }
            lower.contains("studio") || lower.contains("theme") || lower.contains("template") -> {
                selectTab(LauncherTab.STUDIO)
                matchedAction = "Opened Design Studio"
            }
            lower.contains("plugin") -> {
                selectTab(LauncherTab.PLUGINS)
                matchedAction = "Opened Plugin Studio"
            }
            lower.contains("vault") || lower.contains("security") || lower.contains("setting") -> {
                selectTab(LauncherTab.VAULT)
                matchedAction = "Opened Vault & Settings"
            }
            lower.contains("backup") || lower.contains("sync") -> {
                triggerEncryptedCloudBackup()
                matchedAction = "Encrypted Backup triggered"
            }
            lower.contains("edit") || lower.contains("grid") -> {
                selectTab(LauncherTab.HOME)
                setEditMode(!_session.value.editMode)
                matchedAction = "Toggled Edit Mode"
            }
            lower.contains("drawer") || lower.contains("apps") -> {
                selectTab(LauncherTab.HOME)
                setDrawerOpen(true)
                matchedAction = "Opened Holographic App Drawer"
            }
            lower.startsWith("open ") || lower.startsWith("launch ") -> {
                val query = lower.removePrefix("open ").removePrefix("launch ").trim()
                val match = _installedApps.value.firstOrNull { it.label.lowercase().contains(query) }
                if (match != null) {
                    launchInstalledApp(match)
                    matchedAction = "Launched ${match.label}"
                } else {
                    matchedAction = "App \"$query\" not found"
                }
            }
            else -> {
                val match = _installedApps.value.firstOrNull { it.label.lowercase() == lower }
                if (match != null) {
                    launchInstalledApp(match)
                    matchedAction = "Launched ${match.label}"
                } else {
                    matchedAction = "Heard \"$transcript\" — try \"Crimson\", \"Apps\", \"Open Settings\", or \"Edit\""
                }
            }
        }
        showBanner(matchedAction)
        appendTelemetry("VOICE_CMD", matchedAction, latencyMs, "INFO", "transcript=$transcript")
    }

    private fun executeLauncherAction(
        action: String,
        source: String,
        triggerLabel: String,
        startNs: Long = System.nanoTime(),
        explicitDurationMs: Long? = null,
        details: String = ""
    ) {
        when (action) {
            "OPEN_DRAWER" -> {
                selectTab(LauncherTab.HOME)
                setDrawerOpen(true)
            }
            "VOICE_COMMAND" -> setVoiceSheetOpen(true)
            "EDIT_MODE" -> {
                selectTab(LauncherTab.HOME)
                setEditMode(!_session.value.editMode)
            }
            "NEXT_LAYOUT" -> cycleLayout(forward = true)
            "PREV_LAYOUT" -> cycleLayout(forward = false)
            "OPEN_STUDIO" -> selectTab(LauncherTab.STUDIO)
            "OPEN_PLUGINS" -> selectTab(LauncherTab.PLUGINS)
            "OPEN_ANALYTICS" -> selectTab(LauncherTab.ANALYTICS)
            "OPEN_VAULT" -> selectTab(LauncherTab.VAULT)
            "LOCK_VAULT" -> lockVaultNow()
        }
        val duration = explicitDurationMs ?: ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        appendTelemetry(source, "$triggerLabel:$action", duration, "INFO", details.ifBlank { "action=$action" })
    }

    fun cycleLayout(forward: Boolean) {
        val layouts = (layoutsState.value as? UiState.Success)?.data.orEmpty()
        if (layouts.size <= 1) return
        val currentIdx = layouts.indexOfFirst { it.id == activeLayout.value.id }.coerceAtLeast(0)
        val nextIdx = if (forward) (currentIdx + 1) % layouts.size else (currentIdx - 1 + layouts.size) % layouts.size
        selectLayout(layouts[nextIdx].id)
    }

    fun toggleSciFiAlertColorMode() {
        val currentKey = activeLayout.value.templateKey
        val targetKey = if (currentKey == "MANTU_SCIFI_RED") "MANTU_SCIFI_CYAN" else "MANTU_SCIFI_RED"
        val spec = LauncherPresets.templates.firstOrNull { it.key == targetKey } ?: return
        applyTemplate(spec)
    }

    // --- Templates, Grid Editing, & Tile Management ---

    fun applyTemplate(template: LauncherTemplateSpec) {
        viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            val layouts = (layoutsState.value as? UiState.Success)?.data.orEmpty()
            val existing = layouts.firstOrNull { it.templateKey == template.key }

            val layoutId = if (existing != null) {
                existing.id
            } else {
                val newLayout = LauncherLayout(
                    id = "layout_${template.key.lowercase()}",
                    userId = currentUserId,
                    name = template.name,
                    templateKey = template.key,
                    gridColumns = template.gridColumns.toLong(),
                    gridRows = template.gridRows.toLong(),
                    wallpaperKey = template.wallpaperKey,
                    items = template.tiles.map { it.toFirestoreMap() },
                    gestureMappings = defaultGestures(),
                    encryptedPrivateMeta = EncryptionManager.encrypt("Template ${template.name}")
                )
                if (isCloudSignedIn) {
                    repository.createLayout(newLayout).getOrNull() ?: newLayout.id
                } else {
                    _localLayouts.value = _localLayouts.value + newLayout
                    newLayout.id
                }
            }

            val updatedTheme = activeTheme.value.copy(
                name = "${template.name} Theme",
                accentHex = template.accentHex,
                cornerRadiusDp = template.cornerRadiusDp.toLong(),
                iconShape = template.iconShape,
                darkSurface = template.themeMode == "DARK"
            )
            val savedThemeId = if (isCloudSignedIn) {
                repository.saveTheme(updatedTheme).getOrNull() ?: activeProfile.value.activeThemeId
            } else {
                _localThemes.value = _localThemes.value.map { if (it.id == updatedTheme.id) updatedTheme else it }
                updatedTheme.id
            }

            updateProfileLocalOrCloud(
                activeLayoutId = layoutId,
                activeThemeId = savedThemeId,
                themeMode = template.themeMode
            )
            cacheCurrentOfflineSnapshot(
                layoutName = template.name,
                themeMode = template.themeMode,
                languageCode = activeProfile.value.languageCode,
                templateKey = template.key,
                accentHex = template.accentHex
            )
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            appendTelemetry("SYNC", "Applied ${template.name}", elapsed, "INFO", "template=${template.key}")
            showBanner("Activated ${template.name}")
        }
    }

    fun selectLayout(layoutId: String) {
        viewModelScope.launch {
            updateProfileLocalOrCloud(activeLayoutId = layoutId)
            showBanner("Switched active layout")
        }
    }

    fun deleteLayout(layoutId: String) {
        val layouts = (layoutsState.value as? UiState.Success)?.data.orEmpty()
        if (layouts.size <= 1) {
            showBanner("Keep at least one active layout")
            return
        }
        viewModelScope.launch {
            if (isCloudSignedIn) {
                repository.deleteLayout(layoutId)
            } else {
                _localLayouts.value = _localLayouts.value.filterNot { it.id == layoutId }
            }
            if (activeProfile.value.activeLayoutId == layoutId) {
                val fallback = layouts.firstOrNull { it.id != layoutId }
                if (fallback != null) updateProfileLocalOrCloud(activeLayoutId = fallback.id)
            }
            showBanner("Layout removed")
        }
    }

    fun updateGridDimensions(columns: Int, rows: Int) {
        val updated = activeLayout.value.copy(
            gridColumns = columns.coerceIn(3, 8).toLong(),
            gridRows = rows.coerceIn(4, 12).toLong()
        )
        persistLayoutUpdate(updated, "Grid resized to ${columns}x${rows}")
    }

    fun updateWallpaperKey(wallpaperKey: String) {
        persistLayoutUpdate(activeLayout.value.copy(wallpaperKey = wallpaperKey), "Wallpaper updated")
    }

    fun setCustomWallpaperUri(uriString: String) {
        viewModelScope.launch {
            offlineCache.saveCustomWallpaperUri(uriString)
            persistLayoutUpdate(activeLayout.value.copy(wallpaperKey = "custom"), "Custom wallpaper applied")
        }
    }

    fun updateLayoutDisplayOptions(iconScale: Double, showLabels: Boolean) {
        val updated = activeLayout.value.copy(iconScale = iconScale.coerceIn(0.6, 1.5), showLabels = showLabels)
        persistLayoutUpdate(updated, "Icon preferences saved")
    }

    fun updateGestureMapping(gestureKey: String, actionValue: String) {
        val map = activeLayout.value.gestureMappings.toMutableMap()
        map[gestureKey] = actionValue
        persistLayoutUpdate(activeLayout.value.copy(gestureMappings = map), "Gesture mapping updated")
    }

    fun addWidgetTile(
        widgetType: String,
        title: String,
        colSpan: Int = 2,
        rowSpan: Int = 1,
        pluginId: String = "",
        pageIndex: Int = _session.value.activePage.coerceAtLeast(1),
        actionKey: String = ""
    ) {
        val current = activeLayout.value
        val tiles = current.parsedTiles().toMutableList()
        if (tiles.size >= 60) {
            showBanner("Maximum of 60 objects reached")
            return
        }
        val targetPage = if (
            (current.templateKey == "MANTU_SCIFI_CYAN" || current.templateKey == "MANTU_SCIFI_RED") &&
            pageIndex == 0
        ) 1 else pageIndex.coerceIn(0, 2)

        val pageTiles = tiles.filter { it.pageIndex == targetPage }
        val newTile = CanvasTile(
            tileId = "obj_${UUID.randomUUID().toString().take(8)}",
            title = title,
            tileType = widgetType,
            col = 0,
            row = tiles.size,
            colSpan = colSpan.coerceAtMost(current.gridColumns.toInt()),
            rowSpan = rowSpan,
            pageIndex = targetPage,
            xFrac = 0.05f,
            yFrac = (0.08f + (pageTiles.size % 4) * 0.19f).coerceAtMost(0.78f),
            wFrac = if (widgetType == "LCARS_PILL" || widgetType == "APP_SHORTCUT") 0.42f else 0.90f,
            hFrac = if (widgetType == "LCARS_PILL") 0.10f else 0.17f,
            accentHex = activeTheme.value.accentHex,
            bgHex = if (widgetType == "LCARS_PILL") activeTheme.value.accentHex else activeTheme.value.surfaceHex,
            cornerDp = activeTheme.value.cornerRadiusDp.toInt(),
            actionKey = actionKey,
            pluginId = pluginId
        )
        tiles.add(newTile)
        _session.value = _session.value.copy(selectedTileId = newTile.tileId, activePage = targetPage)
        persistLayoutUpdate(current.copy(items = tiles.map { it.toFirestoreMap() }), "Added $title to Page ${targetPage + 1}")
    }

    fun pinAppToCanvas(app: InstalledAppInfo) {
        val current = activeLayout.value
        val tiles = current.parsedTiles().toMutableList()
        if (tiles.size >= 60) {
            showBanner("Maximum of 60 objects reached")
            return
        }
        val isSciFiHud = current.templateKey == "MANTU_SCIFI_CYAN" || current.templateKey == "MANTU_SCIFI_RED"
        val page = if (isSciFiHud && _session.value.activePage == 0) 1 else _session.value.activePage
        val pageAppCount = tiles.count { it.pageIndex == page && it.tileType == "APP_SHORTCUT" }
        val tile = CanvasTile(
            tileId = "app_${UUID.randomUUID().toString().take(8)}",
            title = app.label.take(24),
            tileType = "APP_SHORTCUT",
            col = pageAppCount % 4,
            row = tiles.size,
            colSpan = 1,
            rowSpan = 1,
            pageIndex = page,
            xFrac = (0.05f + (pageAppCount % 3) * 0.30f).coerceAtMost(0.72f),
            yFrac = (0.10f + (pageAppCount / 3) * 0.15f).coerceAtMost(0.78f),
            wFrac = 0.25f,
            hFrac = 0.13f,
            targetPackage = app.packageName,
            accentHex = activeTheme.value.accentHex,
            bgHex = activeTheme.value.surfaceHex,
            cornerDp = activeTheme.value.cornerRadiusDp.toInt()
        )
        tiles.add(tile)
        _session.value = _session.value.copy(activePage = page)
        persistLayoutUpdate(current.copy(items = tiles.map { it.toFirestoreMap() }), "Pinned ${app.label} to Page ${page + 1}")
    }

    fun moveAndResizeTile(tileId: String, xFrac: Float, yFrac: Float, wFrac: Float, hFrac: Float) {
        val current = activeLayout.value
        val updatedTiles = current.parsedTiles().map { tile ->
            if (tile.tileId == tileId) {
                val safeW = wFrac.coerceIn(0.16f, 0.96f)
                val safeH = hFrac.coerceIn(0.07f, 0.60f)
                val safeX = xFrac.coerceIn(0.01f, (1f - safeW).coerceAtLeast(0.01f))
                val safeY = yFrac.coerceIn(0.01f, (0.94f - safeH).coerceAtLeast(0.01f))
                tile.copy(xFrac = safeX, yFrac = safeY, wFrac = safeW, hFrac = safeH)
            } else tile
        }
        persistLayoutUpdate(current.copy(items = updatedTiles.map { it.toFirestoreMap() }), "Saved object position")
    }

    fun updateTileProperties(
        tileId: String,
        title: String,
        accentHex: String,
        bgHex: String,
        cornerDp: Int,
        actionKey: String,
        pageIndex: Int
    ) {
        val current = activeLayout.value
        val updatedTiles = current.parsedTiles().map { tile ->
            if (tile.tileId == tileId) {
                tile.copy(
                    title = title.trim().ifBlank { tile.title }.take(40),
                    accentHex = accentHex,
                    bgHex = bgHex,
                    cornerDp = cornerDp.coerceIn(0, 32),
                    actionKey = actionKey,
                    pageIndex = pageIndex.coerceIn(0, 2)
                )
            } else tile
        }
        persistLayoutUpdate(current.copy(items = updatedTiles.map { it.toFirestoreMap() }), "Updated object style")
    }

    fun cloneTile(tileId: String) {
        val current = activeLayout.value
        val tiles = current.parsedTiles().toMutableList()
        if (tiles.size >= 60) {
            showBanner("Maximum of 60 objects reached")
            return
        }
        val source = tiles.firstOrNull { it.tileId == tileId } ?: return
        val copy = source.copy(
            tileId = "copy_${UUID.randomUUID().toString().take(8)}",
            xFrac = (source.xFrac + 0.04f).coerceAtMost(0.80f),
            yFrac = (source.yFrac + 0.05f).coerceAtMost(0.82f)
        )
        tiles.add(copy)
        _session.value = _session.value.copy(selectedTileId = copy.tileId)
        persistLayoutUpdate(current.copy(items = tiles.map { it.toFirestoreMap() }), "Duplicated ${source.title}")
    }

    fun removeTile(tileId: String) {
        val current = activeLayout.value
        val remaining = current.parsedTiles().filterNot { it.tileId == tileId }
        if (_session.value.selectedTileId == tileId) {
            _session.value = _session.value.copy(selectedTileId = null)
        }
        persistLayoutUpdate(current.copy(items = remaining.map { it.toFirestoreMap() }), "Removed object")
    }

    fun executeActionKey(actionKey: String) {
        if (actionKey.isBlank()) return
        executeLauncherAction(actionKey, source = "GESTURE", triggerLabel = "HudTap")
    }

    private fun persistLayoutUpdate(updated: LauncherLayout, successMessage: String) {
        viewModelScope.launch {
            _localLayouts.value = _localLayouts.value.map { if (it.id == updated.id) updated else it }
            if (isCloudSignedIn) {
                val result = if (updated.id.isBlank()) {
                    repository.createLayout(updated).map { Unit }
                } else {
                    repository.updateLayout(updated)
                }
                result.onFailure { err ->
                    LauncherErrorLogger.record("WARN", "CloudSync", "Deferred layout sync", err.localizedMessage.orEmpty())
                }
            }
            cacheCurrentOfflineSnapshot(
                layoutName = updated.name,
                themeMode = activeProfile.value.themeMode,
                languageCode = activeProfile.value.languageCode,
                templateKey = updated.templateKey,
                accentHex = activeTheme.value.accentHex
            )
            showBanner(successMessage)
        }
    }

    private suspend fun updateProfileLocalOrCloud(
        activeLayoutId: String? = null,
        activeThemeId: String? = null,
        themeMode: String? = null,
        languageCode: String? = null,
        onboardingCompleted: Boolean? = null,
        voiceControlEnabled: Boolean? = null,
        cameraGestureEnabled: Boolean? = null
    ) {
        val cur = _localProfile.value
        _localProfile.value = cur.copy(
            activeLayoutId = activeLayoutId ?: cur.activeLayoutId,
            activeThemeId = activeThemeId ?: cur.activeThemeId,
            themeMode = themeMode ?: cur.themeMode,
            languageCode = languageCode ?: cur.languageCode,
            onboardingCompleted = onboardingCompleted ?: cur.onboardingCompleted,
            voiceControlEnabled = voiceControlEnabled ?: cur.voiceControlEnabled,
            cameraGestureEnabled = cameraGestureEnabled ?: cur.cameraGestureEnabled
        )
        if (isCloudSignedIn) {
            repository.updateProfilePreferences(
                activeLayoutId = activeLayoutId,
                activeThemeId = activeThemeId,
                themeMode = themeMode,
                languageCode = languageCode,
                onboardingCompleted = onboardingCompleted,
                voiceControlEnabled = voiceControlEnabled,
                cameraGestureEnabled = cameraGestureEnabled
            )
        }
    }

    // --- Theme Customization ---

    fun updateActiveTheme(
        accentHex: String? = null,
        surfaceHex: String? = null,
        cornerRadiusDp: Long? = null,
        glassOpacity: Double? = null,
        iconShape: String? = null,
        fontScale: Double? = null,
        darkSurface: Boolean? = null
    ) {
        val current = activeTheme.value
        val modified = current.copy(
            accentHex = accentHex ?: current.accentHex,
            surfaceHex = surfaceHex ?: current.surfaceHex,
            cornerRadiusDp = cornerRadiusDp ?: current.cornerRadiusDp,
            glassOpacity = glassOpacity ?: current.glassOpacity,
            iconShape = iconShape ?: current.iconShape,
            fontScale = fontScale ?: current.fontScale,
            darkSurface = darkSurface ?: current.darkSurface
        )
        viewModelScope.launch {
            _localThemes.value = _localThemes.value.map { if (it.id == modified.id) modified else it }
            if (isCloudSignedIn) {
                repository.saveTheme(modified).onSuccess { themeId ->
                    if (activeProfile.value.activeThemeId != themeId) {
                        repository.updateProfilePreferences(activeThemeId = themeId)
                    }
                }
            }
            cacheCurrentOfflineSnapshot(
                layoutName = activeLayout.value.name,
                themeMode = activeProfile.value.themeMode,
                languageCode = activeProfile.value.languageCode,
                templateKey = activeLayout.value.templateKey,
                accentHex = modified.accentHex
            )
            showBanner("Theme saved")
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            updateProfileLocalOrCloud(themeMode = mode)
            cacheCurrentOfflineSnapshot(activeLayout.value.name, mode, activeProfile.value.languageCode)
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            updateProfileLocalOrCloud(languageCode = code)
            cacheCurrentOfflineSnapshot(activeLayout.value.name, activeProfile.value.themeMode, code)
            showBanner(if (code == "kn") "ಭಾಷೆ ಕನ್ನಡಕ್ಕೆ ಬದಲಾಯಿಸಲಾಗಿದೆ" else "Language updated")
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            updateProfileLocalOrCloud(onboardingCompleted = true)
            showBanner("Welcome to Mantu Launcher")
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            updateProfileLocalOrCloud(onboardingCompleted = false)
        }
    }

    fun setVoiceControlEnabled(enabled: Boolean) {
        viewModelScope.launch { updateProfileLocalOrCloud(voiceControlEnabled = enabled) }
    }

    fun setCameraGestureEnabled(enabled: Boolean) {
        viewModelScope.launch { updateProfileLocalOrCloud(cameraGestureEnabled = enabled) }
    }

    // --- Security: Encryption, Biometric & MFA PIN ---

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            _localProfile.value = _localProfile.value.copy(biometricEnabled = enabled)
            if (isCloudSignedIn) repository.updateProfileSecurity(biometricEnabled = enabled)
            showBanner(if (enabled) "Biometric lock enabled" else "Biometric lock disabled")
        }
    }

    fun configureMfaPin(pin: String) {
        if (pin.length != 6 || !pin.all { it.isDigit() }) {
            showBanner("MFA PIN must be exactly 6 digits")
            return
        }
        viewModelScope.launch {
            val saltedHash = EncryptionManager.hashMfaPin(pin)
            _localProfile.value = _localProfile.value.copy(mfaEnabled = true, mfaPinHash = saltedHash)
            if (isCloudSignedIn) repository.updateProfileSecurity(mfaEnabled = true, mfaPinHash = saltedHash)
            appendTelemetry("SYNC", "MFA PIN Configured", 12L, "INFO", "Salted SHA-256 4096-round hash stored")
            showBanner("6-digit MFA PIN activated")
        }
    }

    fun disableMfaPin() {
        viewModelScope.launch {
            _localProfile.value = _localProfile.value.copy(mfaEnabled = false)
            if (isCloudSignedIn) repository.updateProfileSecurity(mfaEnabled = false)
            showBanner("MFA PIN disabled")
        }
    }

    fun saveEncryptedVaultNote(plaintext: String) {
        viewModelScope.launch {
            val ciphertext = offlineCache.saveVaultNote(plaintext)
            if (isCloudSignedIn) {
                repository.updateLayout(activeLayout.value.copy(encryptedPrivateMeta = ciphertext))
            }
            appendTelemetry("SYNC", "Vault Note Encrypted", 9L, "INFO", "AES-256-GCM ciphertext saved")
            showBanner("Encrypted with AES-256-GCM")
        }
    }

    fun triggerEncryptedCloudBackup() {
        viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            val layout = activeLayout.value
            val summaryJson = JSONObject().apply {
                put("layoutName", layout.name)
                put("templateKey", layout.templateKey)
                put("grid", "${layout.gridColumns}x${layout.gridRows}")
                put("tilesCount", layout.items.size)
                put("themeMode", activeProfile.value.themeMode)
                put("timestamp", startMs)
            }.toString()
            val encryptedBlob = EncryptionManager.encrypt(summaryJson)
            offlineCache.cacheActiveState(
                layoutName = layout.name,
                themeMode = activeProfile.value.themeMode,
                languageCode = activeProfile.value.languageCode,
                serializedBackupJson = summaryJson,
                templateKey = layout.templateKey,
                accentHex = activeTheme.value.accentHex
            )
            if (isCloudSignedIn) {
                repository.updateLayout(layout.copy(encryptedPrivateMeta = encryptedBlob))
            }
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            appendTelemetry("SYNC", "Encrypted Snapshot", elapsed, "INFO", if (isCloudSignedIn) "Synced to Cloud" else "Saved Locally")
            showBanner(if (isCloudSignedIn) "Encrypted cloud backup complete (${elapsed}ms)" else "Encrypted local backup saved (${elapsed}ms)")
        }
    }

    private suspend fun cacheCurrentOfflineSnapshot(
        layoutName: String,
        themeMode: String,
        languageCode: String,
        templateKey: String? = null,
        accentHex: String? = null
    ) {
        val json = """{"layout":"$layoutName","theme":"$themeMode","lang":"$languageCode"}"""
        offlineCache.cacheActiveState(layoutName, themeMode, languageCode, json, templateKey, accentHex)
    }

    // --- Developer Plugins ---

    fun installCatalogPlugin(spec: PluginCatalogSpec) {
        viewModelScope.launch {
            val installed = InstalledPlugin(
                id = "plg_${UUID.randomUUID().toString().take(8)}",
                userId = currentUserId,
                pluginKey = spec.pluginKey,
                name = spec.name,
                author = spec.author,
                version = spec.version,
                category = spec.category,
                enabled = true,
                configJson = spec.defaultConfigJson
            )
            _localPlugins.value = _localPlugins.value.filterNot { it.pluginKey == spec.pluginKey } + installed
            if (isCloudSignedIn) {
                repository.installPlugin(spec.pluginKey, spec.name, spec.author, spec.version, spec.category, spec.defaultConfigJson)
            }
            appendTelemetry("SYNC", "Installed ${spec.name}", 15L, "INFO", spec.pluginKey)
            showBanner("Installed plugin: ${spec.name}")
        }
    }

    fun registerCustomPlugin(pluginKey: String, name: String, author: String, category: String, configJson: String) {
        val validJson = runCatching { JSONObject(configJson.ifBlank { "{}" }).toString() }.getOrNull()
        if (validJson == null) {
            showBanner("Invalid JSON in plugin config")
            return
        }
        viewModelScope.launch {
            val installed = InstalledPlugin(
                id = "plg_${UUID.randomUUID().toString().take(8)}",
                userId = currentUserId,
                pluginKey = pluginKey,
                name = name,
                author = author,
                version = "1.0.0",
                category = category,
                enabled = true,
                configJson = validJson
            )
            _localPlugins.value = _localPlugins.value + installed
            if (isCloudSignedIn) {
                repository.installPlugin(pluginKey, name, author, "1.0.0", category, validJson)
            }
            showBanner("Registered plugin: $name")
        }
    }

    fun togglePlugin(plugin: InstalledPlugin) {
        viewModelScope.launch {
            _localPlugins.value = _localPlugins.value.map {
                if (it.id == plugin.id) it.copy(enabled = !plugin.enabled) else it
            }
            if (isCloudSignedIn) repository.updatePlugin(plugin.id, !plugin.enabled, plugin.configJson)
            showBanner(if (!plugin.enabled) "Enabled ${plugin.name}" else "Paused ${plugin.name}")
        }
    }

    fun removePlugin(pluginId: String) {
        viewModelScope.launch {
            _localPlugins.value = _localPlugins.value.filterNot { it.id == pluginId }
            if (isCloudSignedIn) repository.deletePlugin(pluginId)
            showBanner("Plugin uninstalled")
        }
    }

    // --- Diagnostics & Telemetry ---

    fun runDiagnosticsProbe() {
        viewModelScope.launch {
            val startNs = System.nanoTime()
            val runtime = Runtime.getRuntime()
            val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
            val maxMb = runtime.maxMemory() / (1024 * 1024)
            val cryptoCheck = EncryptionManager.decrypt(EncryptionManager.encrypt("probe_ok")) == "probe_ok"
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val details = "heap=${usedMb}MB/${maxMb}MB | aes256=${if (cryptoCheck) "PASS" else "FAIL"} | apps=${_installedApps.value.size}"
            LauncherErrorLogger.record("INFO", "Diagnostics", "Health probe passed (${elapsedMs}ms)", details)
            appendTelemetry("PERF_FRAME", "System Health Probe", elapsedMs, if (cryptoCheck) "INFO" else "ERROR", details)
            showBanner("Diagnostics complete: AES-256 ${if (cryptoCheck) "verified" else "check failed"} (${elapsedMs}ms)")
        }
    }

    fun pruneTelemetryLogs() {
        val events = (telemetryState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            LauncherErrorLogger.clear()
            _localTelemetry.value = emptyList()
            if (isCloudSignedIn && events.isNotEmpty()) {
                repository.deleteTelemetryEvents(events.map { it.id })
            }
            showBanner("Diagnostic logs cleared")
        }
    }

    companion object {
        private const val TAG = "LauncherVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
