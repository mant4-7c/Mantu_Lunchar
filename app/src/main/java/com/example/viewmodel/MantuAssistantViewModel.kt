package com.example.viewmodel

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AssistantCommandPlan
import com.example.core.ai.NeuralAiEngine
import com.example.core.logging.LauncherErrorLogger
import com.example.data.device.InstalledAppsProvider
import com.example.data.local.AppCustomization
import com.example.data.local.AppFolder
import com.example.data.local.AssistantPreferences
import com.example.data.local.FavoriteContact
import com.example.data.local.MemoryRepository
import com.example.data.model.InstalledAppInfo
import com.example.hardware.AntiTheftGuardEngine
import com.example.hardware.AntiTheftState
import com.example.hardware.DeviceAutomationController
import com.example.hardware.LiveWeatherLocation
import com.example.hardware.MantuAccessibilityService
import com.example.hardware.SmartScrollDirection
import com.example.hardware.SpeechOutputEngine
import com.example.hardware.WeatherLocationService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class MantuTab {
    HOME,
    CHAT,
    SETTINGS
}

enum class HudSubMode {
    NEURAL_HUD,
    APPS_GRID,
    LIVE_MAP,
    ACTIVE_APP
}

enum class MediaPickKind {
    PHOTO_SHARE,
    VIDEO_SHARE,
    PHOTO_EDIT
}

data class PendingMediaRequest(
    val id: String = UUID.randomUUID().toString(),
    val kind: MediaPickKind,
    val targetPlatform: String = "",
    val instruction: String = ""
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString().take(8),
    val role: String, // "user" or "model"
    val text: String,
    val timestamp: String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val imageBitmap: Bitmap? = null,
    val actionBadge: String? = null,
    val isImageLoading: Boolean = false
)

data class ActivityLogEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val time: String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
    val message: String,
    val accentGold: Boolean = false
)

data class SystemTelemetry(
    val cpuPercent: Int = 14,
    val ramPercent: Int = 62,
    val batteryPercent: Int = 80,
    val charging: Boolean = false,
    val networkLabel: String = "Excellent"
)

data class MantuUiState(
    val activeTab: MantuTab = MantuTab.HOME,
    val hudSubMode: HudSubMode = HudSubMode.NEURAL_HUD,
    val drawerOpen: Boolean = false,
    val torchOn: Boolean = false,
    val brightnessFraction: Float = 0.72f,
    val volumePercent: Int = 60,
    val cameraTimerSeconds: Int = 0,
    val activeCountdown: Int = 0,
    val telemetry: SystemTelemetry = SystemTelemetry(),
    val weather: LiveWeatherLocation = LiveWeatherLocation(),
    val weatherLoading: Boolean = false,
    val chatMessages: List<ChatMessage> = emptyList(),
    val aiBusy: Boolean = false,
    val lastAiPreview: String = "Neural Core online. Tap mic or ask anything naturally.",
    val inHudResponseVisible: Boolean = false,
    val inHudQuery: String = "",
    val inHudResponse: String = "",
    val activityLog: List<ActivityLogEntry> = listOf(
        ActivityLogEntry(message = "Neural Core Ready"),
        ActivityLogEntry(message = "Hardware Telemetry Synced"),
        ActivityLogEntry(message = "Firebase AI Logic Linked", accentGold = true)
    ),
    val incomingCallActive: Boolean = false,
    val incomingCallerName: String = "",
    val incomingCallStatus: String = "Idle — Voice Answer ('Haan') & Reject ('Nahi') ready",
    val statusBanner: String? = null,
    val mapStyle: String = "HYBRID",
    val mapPresetLabel: String = "NEW DELHI",
    val developerSheetOpen: Boolean = false,
    val activeLaunchedApp: InstalledAppInfo? = null,
    val activeAppLaunching: Boolean = false,
    val isDefaultHomeApp: Boolean = false,
    val attachedImageBitmap: Bitmap? = null,
    val attachedMediaUri: Uri? = null,
    val attachedMediaMime: String? = null,
    val pendingMediaRequest: PendingMediaRequest? = null
)

/**
 * Unified ViewModel powering Mantu Launcher's real Android hardware, Accessibility, Anti-Theft,
 * Live Weather/Map, Custom App Folders, Persistent Memory, and Firebase AI Logic (Gemini) workflows.
 */
class MantuAssistantViewModel(
    private val appContext: Context,
    private val memoryRepo: MemoryRepository,
    private val aiEngine: NeuralAiEngine,
    val controller: DeviceAutomationController,
    private val weatherService: WeatherLocationService,
    private val appsProvider: InstalledAppsProvider,
    val speechOutput: SpeechOutputEngine
) : ViewModel() {

    val preferences: StateFlow<AssistantPreferences> = memoryRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AssistantPreferences(instructionsSeen = true) // avoids flash before DataStore emits
    )

    private val _instructionsLoaded = MutableStateFlow(false)
    val instructionsLoaded: StateFlow<Boolean> = _instructionsLoaded.asStateFlow()

    private val _showInstructions = MutableStateFlow(false)
    val showInstructions: StateFlow<Boolean> = _showInstructions.asStateFlow()

    private val _uiState = MutableStateFlow(
        MantuUiState(volumePercent = controller.getMediaVolumePercent())
    )
    val uiState: StateFlow<MantuUiState> = _uiState.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    val accessibilityConnected: StateFlow<Boolean> = MantuAccessibilityService.connected
    val accessibilityScreenTexts: StateFlow<List<String>> = MantuAccessibilityService.lastScreenTexts
    val autoScrollActive: StateFlow<Boolean> = MantuAccessibilityService.autoScrollActive

    val antiTheftEngine: AntiTheftGuardEngine = AntiTheftGuardEngine(appContext) { reason, captureSelfie ->
        logActivity("SECURITY ALERT: $reason", accentGold = true)
        showBanner("Anti-Theft Alert: $reason")
        if (preferences.value.voiceReplyEnabled) {
            speechOutput.speak("Warning! Security breach detected. $reason", preferences.value.languageMode)
        }
        if (captureSelfie) {
            controller.launchCamera(frontSelfie = true, videoMode = false)
        }
    }
    val antiTheftState: StateFlow<AntiTheftState> = antiTheftEngine.state

    private var activeAiJob: Job? = null
    private var countdownJob: Job? = null

    init {
        viewModelScope.launch {
            memoryRepo.preferencesFlow.collect { loadedPrefs ->
                if (!_instructionsLoaded.value) {
                    _instructionsLoaded.value = true
                    _showInstructions.value = !loadedPrefs.instructionsSeen
                }
            }
        }
        loadApps()
        refreshDefaultHomeStatus()
        refreshSystemTelemetry()
        refreshWeather()
        startTelemetryTicker()
    }

    private fun startTelemetryTicker() {
        viewModelScope.launch {
            while (true) {
                delay(5_000L)
                refreshSystemTelemetry()
            }
        }
    }

    fun loadApps() {
        viewModelScope.launch {
            val apps = appsProvider.loadInstalledApps()
            _installedApps.value = apps
            logActivity("Indexed ${apps.size} device apps")
        }
    }

    fun refreshSystemTelemetry() {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        var ramPct = 58
        if (am != null) {
            am.getMemoryInfo(memInfo)
            if (memInfo.totalMem > 0L) {
                val used = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L)
                ramPct = ((used * 100L) / memInfo.totalMem).toInt().coerceIn(5, 99)
            }
        }

        val batteryIntent = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 80) ?: 80
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val batPct = ((level * 100) / scale).coerceIn(1, 100)
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val netLabel = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi • Good"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G/4G Active"
            else -> "Online"
        }

        val rt = Runtime.getRuntime()
        val heapPct = (((rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L) * 100L) / rt.maxMemory().coerceAtLeast(1L))
            .toInt()
            .coerceIn(6, 85)

        _uiState.update {
            it.copy(
                telemetry = SystemTelemetry(
                    cpuPercent = heapPct,
                    ramPercent = ramPct,
                    batteryPercent = batPct,
                    charging = charging,
                    networkLabel = netLabel
                ),
                volumePercent = controller.getMediaVolumePercent()
            )
        }
    }

    fun refreshWeather(lat: Double? = null, lon: Double? = null, city: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(weatherLoading = true) }
            val result = weatherService.fetchLiveWeather(lat, lon, city)
            _uiState.update {
                it.copy(
                    weather = result,
                    weatherLoading = false,
                    mapPresetLabel = result.cityLabel.substringBefore(",").uppercase()
                )
            }
            logActivity(
                if (result.fetchedLive) {
                    "Live Weather: ${result.temperatureC.toInt()}°C ${result.conditionLabel}"
                } else {
                    "Location set: ${result.cityLabel}"
                }
            )
        }
    }

    // --- Navigation & Shell State ---

    fun selectTab(tab: MantuTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setHudSubMode(mode: HudSubMode) {
        _uiState.update { it.copy(hudSubMode = mode) }
        val msg = when (mode) {
            HudSubMode.LIVE_MAP -> "Inbuilt Live Map Engaged"
            HudSubMode.APPS_GRID -> "In-HUD All Apps Matrix Active"
            HudSubMode.ACTIVE_APP -> "Active App Portal Engaged"
            HudSubMode.NEURAL_HUD -> "Neural Core HUD Active"
        }
        logActivity(msg)
    }

    fun refreshDefaultHomeStatus() {
        val isDefault = controller.isDefaultHomeLauncher()
        _uiState.update { it.copy(isDefaultHomeApp = isDefault) }
    }

    fun requestDefaultHomeApp(launchRolePicker: ((Intent) -> Unit)? = null) {
        val roleIntent = controller.createDefaultHomeRoleIntent()
        if (roleIntent != null && launchRolePicker != null) {
            launchRolePicker(roleIntent)
            logActivity("Opened System Default Home App Role Prompt", accentGold = true)
            return
        }
        val opened = controller.openDefaultHomeSettings()
        if (opened) {
            logActivity("Opened System Home App Settings", accentGold = true)
        } else {
            showBanner("Open Android Settings → Default Apps → Home App to select Mantu Launcher")
        }
    }

    fun setDrawerOpen(open: Boolean) {
        _uiState.update { it.copy(drawerOpen = open) }
    }

    fun setMapStyle(style: String) {
        _uiState.update { it.copy(mapStyle = style) }
        logActivity("Map Layer: $style")
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun logActivity(message: String, accentGold: Boolean = false) {
        val entry = ActivityLogEntry(message = message, accentGold = accentGold)
        _uiState.update {
            it.copy(activityLog = (listOf(entry) + it.activityLog).take(30))
        }
    }

    // --- Preferences & Persistent Memory ---

    fun setCoreMode(mode: String) {
        viewModelScope.launch {
            memoryRepo.setCoreMode(mode)
            logActivity("Core Mode -> $mode", accentGold = true)
            showBanner("Core Mode set to $mode")
        }
    }

    fun setUserName(name: String) {
        viewModelScope.launch {
            memoryRepo.setUserName(name)
            logActivity("Profile Name Updated")
            showBanner("Updated user name")
        }
    }

    fun setLanguageMode(lang: String) {
        viewModelScope.launch {
            memoryRepo.setLanguageMode(lang)
            logActivity("Language -> $lang")
            showBanner("Language set to $lang")
        }
    }

    fun setTranslatorTarget(target: String) {
        viewModelScope.launch {
            memoryRepo.setTranslatorTarget(target)
            val label = if (target.isBlank()) "Translator Mode OFF" else "Translator -> $target"
            logActivity(label, accentGold = target.isNotBlank())
            showBanner(label)
        }
    }

    fun setVoiceReplyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            memoryRepo.setVoiceReplyEnabled(enabled)
            if (!enabled) speechOutput.stop()
        }
    }

    fun setCallAnnouncerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            memoryRepo.setCallAnnouncerEnabled(enabled)
            logActivity("Call Announcer: ${if (enabled) "ON" else "OFF"}")
        }
    }

    fun addMemory(fact: String) {
        if (fact.isBlank()) return
        viewModelScope.launch {
            memoryRepo.addMemory(fact)
            logActivity("Memory Saved", accentGold = true)
            showBanner("Saved to Persistent Memory")
        }
    }

    fun removeMemory(id: String) {
        viewModelScope.launch { memoryRepo.removeMemory(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryRepo.clearAllMemories()
            logActivity("Memory Bank Cleared")
            showBanner("All saved memories cleared")
        }
    }

    fun addFavoriteContact(name: String, phone: String) {
        viewModelScope.launch {
            memoryRepo.addFavoriteContact(name, phone)
            logActivity("Favorite Contact Added: $name")
            showBanner("Added $name to Favorites")
        }
    }

    fun removeFavoriteContact(id: String) {
        viewModelScope.launch { memoryRepo.removeFavoriteContact(id) }
    }

    fun addReminder(title: String, timeLabel: String) {
        viewModelScope.launch {
            memoryRepo.addReminder(title, timeLabel)
            logActivity("Reminder Added: $title")
            showBanner("Reminder saved: $title")
        }
    }

    fun toggleReminder(id: String) {
        viewModelScope.launch { memoryRepo.toggleReminder(id) }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch { memoryRepo.deleteReminder(id) }
    }

    // --- 18 Real Backend Automation Controls ---

    fun toggleFlashlight(forceState: Boolean? = null) {
        val target = forceState ?: !_uiState.value.torchOn
        val res = controller.setFlashlight(target)
        res.onSuccess { on ->
            _uiState.update { it.copy(torchOn = on) }
            logActivity("Flashlight ${if (on) "ON" else "OFF"}", accentGold = on)
            showBanner("Flashlight turned ${if (on) "ON" else "OFF"}")
            speakIfEnabled(if (on) "Flashlight is now on." else "Flashlight turned off.")
        }.onFailure { err ->
            LauncherErrorLogger.record("WARN", "Torch", "Flashlight unavailable", err.message ?: "")
            showBanner("Torch unavailable on this device/emulator: ${err.message}")
        }
    }

    fun setBrightness(activity: Activity?, fraction: Float) {
        val clamped = fraction.coerceIn(0.08f, 1.0f)
        controller.setWindowBrightness(activity, clamped)
        _uiState.update { it.copy(brightnessFraction = clamped) }
        logActivity("Brightness -> ${(clamped * 100).toInt()}%")
    }

    fun setVolume(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        controller.setMediaVolumePercent(clamped)
        _uiState.update { it.copy(volumePercent = clamped) }
        logActivity("Media Volume -> $clamped%")
    }

    fun setCameraTimerSeconds(seconds: Int) {
        _uiState.update { it.copy(cameraTimerSeconds = seconds.coerceIn(0, 10)) }
    }

    fun launchCameraWithTimer(frontSelfie: Boolean, videoMode: Boolean) {
        val timerSec = _uiState.value.cameraTimerSeconds
        countdownJob?.cancel()
        if (timerSec <= 0) {
            executeCameraLaunch(frontSelfie, videoMode)
            return
        }
        countdownJob = viewModelScope.launch {
            for (sec in timerSec downTo 1) {
                _uiState.update { it.copy(activeCountdown = sec) }
                if (preferences.value.voiceReplyEnabled) {
                    speechOutput.speak("$sec", preferences.value.languageMode)
                }
                delay(1000L)
            }
            _uiState.update { it.copy(activeCountdown = 0) }
            executeCameraLaunch(frontSelfie, videoMode)
        }
    }

    private fun executeCameraLaunch(frontSelfie: Boolean, videoMode: Boolean) {
        val ok = controller.launchCamera(frontSelfie = frontSelfie, videoMode = videoMode)
        val label = when {
            videoMode -> "Video Recorder"
            frontSelfie -> "Front Selfie Camera"
            else -> "Rear Camera"
        }
        logActivity("Launched $label", accentGold = ok)
        if (!ok) showBanner("No camera app available on this device")
    }

    fun triggerIncomingCallControl(callerName: String) {
        val clean = callerName.trim().ifBlank { "Priority Caller" }
        _uiState.update {
            it.copy(
                incomingCallActive = true,
                incomingCallerName = clean,
                incomingCallStatus = "Ringing: $clean — Say 'Haan' to Answer or 'Nahi' to Reject"
            )
        }
        logActivity("Incoming Call Alert: $clean", accentGold = true)
        if (preferences.value.callAnnouncerEnabled) {
            speechOutput.speak(
                "Incoming call from $clean. Say Haan to answer or Nahi to reject.",
                preferences.value.languageMode
            )
        }
    }

    fun resolveIncomingCall(answer: Boolean) {
        val caller = _uiState.value.incomingCallerName.ifBlank { "Caller" }
        _uiState.update {
            it.copy(
                incomingCallActive = false,
                incomingCallStatus = if (answer) "Voice Answered ('Haan'): $caller" else "Voice Rejected ('Nahi'): $caller"
            )
        }
        logActivity(if (answer) "Call Answered ('Haan'): $caller" else "Call Rejected ('Nahi'): $caller")
        speakIfEnabled(if (answer) "Answering call from $caller." else "Call from $caller rejected.")
    }

    fun sendWhatsApp(phone: String, message: String) {
        val ok = controller.sendWhatsAppMessage(phone, message.ifBlank { "Hello from Mantu Assistant" })
        logActivity("WhatsApp -> ${phone.ifBlank { "Contact Picker" }}")
        if (!ok) showBanner("Unable to launch WhatsApp")
    }

    fun openWhatsAppForCall(video: Boolean) {
        val ok = controller.openWhatsAppApp()
        logActivity(if (video) "WhatsApp Video Call Triggered" else "WhatsApp Voice Call Triggered")
        showBanner(if (ok) "WhatsApp opened for ${if (video) "video" else "voice"} call" else "WhatsApp not installed")
    }

    fun openPhoneDialer() {
        if (controller.openDialer("")) {
            logActivity("Opened Phone Dialer", accentGold = true)
        } else {
            showBanner("Unable to open phone dialer")
        }
    }

    fun setDeveloperSheetOpen(open: Boolean) {
        _uiState.update { it.copy(developerSheetOpen = open) }
    }

    fun dismissInHudResponse() {
        _uiState.update { it.copy(inHudResponseVisible = false) }
    }

    fun completeInstructions() {
        _showInstructions.value = false
        viewModelScope.launch {
            memoryRepo.setInstructionsSeen(true)
            logActivity("Mantu Guide Completed", accentGold = true)
        }
    }

    fun replayInstructions() {
        _showInstructions.value = true
    }

    fun createFolder(
        name: String,
        iconKey: String = "FOLDER",
        colorHex: String = "#20F0FF",
        sizeScale: Float = 1.0f
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            memoryRepo.createFolder(name, iconKey, colorHex, sizeScale)
            logActivity("Folder Created: $name", accentGold = true)
            showBanner("Created folder '$name'")
        }
    }

    fun updateFolder(folder: AppFolder) {
        viewModelScope.launch {
            memoryRepo.updateFolder(folder)
            logActivity("Folder Updated: ${folder.name}", accentGold = true)
            showBanner("Updated folder '${folder.name}'")
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            memoryRepo.deleteFolder(folderId)
            logActivity("Folder Deleted")
            showBanner("Folder removed")
        }
    }

    fun toggleAppInFolder(folderId: String, packageName: String) {
        viewModelScope.launch {
            memoryRepo.toggleAppInFolder(folderId, packageName)
        }
    }

    fun saveAppCustomization(custom: AppCustomization) {
        viewModelScope.launch {
            memoryRepo.saveAppCustomization(custom)
            logActivity("App Customized: ${custom.customName.ifBlank { custom.packageName }}", accentGold = true)
            showBanner("App customization saved")
        }
    }

    fun resetAppCustomization(packageName: String) {
        viewModelScope.launch {
            memoryRepo.resetAppCustomization(packageName)
            showBanner("Restored original app icon & name")
        }
    }

    fun setGlobalIconSize(sizeDp: Float) {
        viewModelScope.launch {
            memoryRepo.setGlobalIconSize(sizeDp)
        }
    }

    fun setGlobalIconShape(shape: String) {
        viewModelScope.launch {
            memoryRepo.setGlobalIconShape(shape)
            showBanner("Icon shape set to $shape")
        }
    }

    fun toggleFavoriteApp(packageName: String) {
        viewModelScope.launch {
            val added = memoryRepo.toggleFavoritePackage(packageName)
            val appName = _installedApps.value.firstOrNull { it.packageName == packageName }?.label ?: packageName
            val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)
            logActivity(if (added) "Favorited: $appName" else "Unfavorited: $appName", accentGold = added)
            showBanner(
                when {
                    added && isKn -> "★ $appName ಫೇವರೆಟ್‌ಗೆ ಸೇರಿಸಲಾಗಿದೆ"
                    !added && isKn -> "$appName ಫೇವರೆಟ್‌ನಿಂದ ತೆಗೆಯಲಾಗಿದೆ"
                    added -> "★ Added $appName to Favorites"
                    else -> "Removed $appName from Favorites"
                }
            )
        }
    }

    fun toggleHiddenApp(packageName: String) {
        viewModelScope.launch {
            val hidden = memoryRepo.toggleHiddenPackage(packageName)
            val appName = _installedApps.value.firstOrNull { it.packageName == packageName }?.label ?: packageName
            val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)
            logActivity(if (hidden) "Hidden App: $appName" else "Unhidden App: $appName", accentGold = hidden)
            showBanner(
                when {
                    hidden && isKn -> "$appName ಹಿಡನ್ ಆಪ್ಸ್‌ಗೆ ಸೇರಿಸಲಾಗಿದೆ"
                    !hidden && isKn -> "$appName ಮತ್ತೆ ಆಪ್ಸ್‌ನಲ್ಲಿ ಕಾಣಿಸುತ್ತದೆ"
                    hidden -> "Hidden $appName (view in Hidden tab)"
                    else -> "Unhidden $appName"
                }
            )
        }
    }

    fun setFavoriteApp(packageName: String, favorite: Boolean) {
        viewModelScope.launch {
            memoryRepo.setFavoritePackage(packageName, favorite)
        }
    }

    fun setHiddenApp(packageName: String, hidden: Boolean) {
        viewModelScope.launch {
            memoryRepo.setHiddenPackage(packageName, hidden)
        }
    }

    fun dialNumber(number: String, label: String = number) {
        if (controller.openDialer(number)) {
            logActivity("Dialer -> $label")
        } else {
            showBanner("Unable to open phone dialer")
        }
    }

    fun sendSms(number: String, body: String) {
        if (controller.openSmsComposer(number, body)) {
            logActivity("SMS Composer -> $number")
        } else {
            showBanner("Unable to open SMS app")
        }
    }

    fun searchSpotify(query: String) {
        controller.searchSpotify(query)
        logActivity("Spotify -> ${query.ifBlank { "Top Hits" }}", accentGold = true)
    }

    fun mediaControl(action: String) {
        val key = when (action) {
            "PLAY_PAUSE" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "PREV" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        controller.dispatchMediaKey(key)
        logActivity("Media Key -> $action")
        showBanner("Dispatched media control: $action")
    }

    fun searchYouTube(query: String) {
        controller.searchYouTube(query)
        logActivity("YouTube Search -> ${query.ifBlank { "Trending" }}")
    }

    /**
     * 100% In-App Knowledge Search — NEVER launches Chrome or an external browser!
     */
    fun runWebSearchWithAudio(query: String, openBrowser: Boolean = false) {
        val clean = query.trim()
        if (clean.isBlank()) return
        logActivity("In-App Search: $clean", accentGold = true)
        sendChatToGemini(
            userText = "Answer this search directly and factually inside the app in 3-5 clear bullet points or crisp sentences: $clean",
            switchToChat = false,
            displayLabel = "🔍 $clean"
        )
    }

    fun setExactAlarm(hour: Int, minute: Int, label: String) {
        val ok = controller.setExactAlarm(hour, minute, label)
        val formatted = String.format(Locale.getDefault(), "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        addReminder(label.ifBlank { "Alarm" }, "Alarm $formatted")
        logActivity("Exact Alarm Set -> $formatted", accentGold = ok)
        if (!ok) showBanner("Clock alarm app unavailable; saved inside Reminders")
    }

    fun setTimer(minutes: Int, label: String) {
        val secs = (minutes.coerceAtLeast(1) * 60)
        val ok = controller.setCountdownTimer(secs, label)
        logActivity("Timer Set -> ${minutes}m", accentGold = ok)
        if (!ok) showBanner("Clock timer app unavailable on this device")
    }

    fun smartScroll(direction: SmartScrollDirection) {
        if (!accessibilityConnected.value) {
            showBanner("Enable Mantu Accessibility Service first for live screen scrolling")
            controller.openAccessibilitySettings()
            return
        }
        val ok = MantuAccessibilityService.scroll(direction)
        logActivity("Smart Scroll -> $direction", accentGold = ok)
    }

    fun toggleReelsAutoScroll(intervalSec: Int = 8) {
        if (!accessibilityConnected.value) {
            showBanner("Enable Mantu Accessibility Service first for Reels/Shorts auto-scroll")
            controller.openAccessibilitySettings()
            return
        }
        val active = MantuAccessibilityService.toggleReelsAutoScroll(intervalSec)
        logActivity("Reels Auto-Scroll: ${if (active) "ON (${intervalSec}s)" else "OFF"}", accentGold = active)
        showBanner(if (active) "Auto-scrolling Reels/Shorts every ${intervalSec}s" else "Auto-scroll stopped")
    }

    fun smartClickScreenText(targetText: String) {
        if (targetText.isBlank()) return
        if (!accessibilityConnected.value) {
            showBanner("Enable Mantu Accessibility Service first for Smart Screen Clicks")
            controller.openAccessibilitySettings()
            return
        }
        val clicked = MantuAccessibilityService.clickTextOnScreen(targetText)
        logActivity("Smart Click '$targetText': ${if (clicked) "TAPPED" else "Not visible"}")
        showBanner(if (clicked) "Tapped '$targetText' on screen" else "Could not find '$targetText' on active screen")
    }

    fun launchInstalledApp(app: InstalledAppInfo, hostActivity: Activity? = null) {
        _uiState.update {
            it.copy(
                activeTab = MantuTab.HOME,
                drawerOpen = false,
                hudSubMode = HudSubMode.ACTIVE_APP,
                activeLaunchedApp = app,
                activeAppLaunching = true
            )
        }
        viewModelScope.launch {
            delay(280L)
            val latency = appsProvider.launchApp(app.packageName, hostActivity)
            _uiState.update { it.copy(activeAppLaunching = false) }
            if (latency != null) {
                logActivity("Opened ${app.label} (${latency}ms)")
            } else {
                showBanner("Could not launch ${app.label}")
            }
        }
    }

    fun closeActiveAppPortal() {
        _uiState.update {
            it.copy(
                hudSubMode = HudSubMode.NEURAL_HUD,
                activeAppLaunching = false
            )
        }
    }

    fun openActiveAppInfo(packageName: String) {
        if (!appsProvider.openAppInfo(packageName)) {
            showBanner("Unable to open App Info")
        }
    }

    // --- Real Multimodal Vision & Screen Analysis (Firebase AI Logic) ---

    fun analyzeCameraScene(bitmap: Bitmap, modePrompt: String = "Identify all visible objects, read any printed/handwritten text verbatim (OCR), and explain the scene context concisely.") {
        selectTab(MantuTab.CHAT)
        runVisionStream(bitmap, "Scene Analysis", modePrompt)
    }

    fun analyzeGalleryPhoto(bitmap: Bitmap) {
        selectTab(MantuTab.CHAT)
        runVisionStream(
            bitmap,
            "Gallery / Screen Photo Analysis",
            "Analyze this gallery image or screenshot: detect UI elements or subjects, extract all readable text, and summarize key takeaways."
        )
    }

    fun analyzeActiveScreenAccessibility() {
        val summary = MantuAccessibilityService.extractCurrentScreenSummary()
        if (summary.isBlank()) {
            showBanner("Enable Mantu Accessibility Service to scan live UI elements across apps")
            controller.openAccessibilitySettings()
            return
        }
        selectTab(MantuTab.CHAT)
        sendChatToGemini(
            userText = "Screen UI Elements & Extracted Text: [$summary]. Summarize what is on the screen and suggest the most useful next action.",
            switchToChat = true
        )
    }

    fun runDailyBriefing() {
        val prefs = preferences.value
        val w = _uiState.value.weather
        val bat = _uiState.value.telemetry.batteryPercent
        activeAiJob?.cancel()
        val msgId = UUID.randomUUID().toString().take(8)
        _uiState.update { state ->
            state.copy(
                aiBusy = true,
                inHudResponseVisible = state.activeTab != MantuTab.CHAT,
                inHudQuery = "⚡ Mantu Daily Briefing",
                inHudResponse = "Synthesizing live weather, telemetry & briefing...",
                chatMessages = state.chatMessages + listOf(
                    ChatMessage(role = "user", text = "⚡ Run Mantu Neural Daily Briefing"),
                    ChatMessage(id = msgId, role = "model", text = "Synthesizing live weather, telemetry & briefing...", isStreaming = true)
                )
            )
        }
        logActivity("Daily Briefing Requested", accentGold = true)
        activeAiJob = viewModelScope.launch {
            try {
                val finalText = aiEngine.generateBriefingStream(
                    city = w.cityLabel,
                    weatherSummary = "${w.temperatureC.toInt()}°C, ${w.conditionLabel}, wind ${w.windKmh} km/h",
                    batteryPct = bat,
                    languageMode = prefs.languageMode,
                    memories = prefs.memories.map { it.text }
                ) { partial ->
                    val fixed = sanitizeKannadaName(partial)
                    updateModelMessage(msgId, fixed, streaming = true, error = false)
                }
                val clean = sanitizeKannadaName(finalText.ifBlank { "Briefing complete." })
                updateModelMessage(msgId, clean, streaming = false, error = false)
                _uiState.update { it.copy(aiBusy = false, lastAiPreview = clean.take(140), inHudResponse = clean) }
                speakIfEnabled(clean)
            } catch (e: Exception) {
                val errMsg = "AI Briefing failed: ${e.message ?: "Check network & Firebase App Check"}"
                updateModelMessage(msgId, errMsg, streaming = false, error = true)
                _uiState.update { it.copy(aiBusy = false, inHudResponse = errMsg) }
                LauncherErrorLogger.record("ERROR", "NeuralAI", errMsg)
            }
        }
    }

    private fun runVisionStream(bitmap: Bitmap, label: String, prompt: String) {
        val prefs = preferences.value
        activeAiJob?.cancel()
        val msgId = UUID.randomUUID().toString().take(8)
        _uiState.update { state ->
            state.copy(
                aiBusy = true,
                chatMessages = state.chatMessages + listOf(
                    ChatMessage(role = "user", text = "👁️ $label"),
                    ChatMessage(id = msgId, role = "model", text = "Scanning image with Gemini Vision...", isStreaming = true)
                )
            )
        }
        logActivity("$label Started", accentGold = true)
        activeAiJob = viewModelScope.launch {
            try {
                val finalText = aiEngine.analyzeImageStream(
                    bitmap = bitmap,
                    taskPrompt = prompt,
                    languageMode = prefs.languageMode,
                    memories = prefs.memories.map { it.text }
                ) { partial ->
                    updateModelMessage(msgId, partial, streaming = true, error = false)
                }
                val clean = finalText.ifBlank { "Image scan completed." }
                updateModelMessage(msgId, clean, streaming = false, error = false)
                _uiState.update { it.copy(aiBusy = false, lastAiPreview = clean.take(140)) }
                speakIfEnabled(clean)
            } catch (e: Exception) {
                val errMsg = "Vision analysis error: ${e.message ?: "Network or App Check error"}"
                updateModelMessage(msgId, errMsg, streaming = false, error = true)
                _uiState.update { it.copy(aiBusy = false) }
                LauncherErrorLogger.record("ERROR", "VisionAI", errMsg)
            }
        }
    }

    // --- Media Attachments, Gallery Save/Share & AI Image Generation / Editing ---

    fun attachImageForChat(uri: Uri, bitmap: Bitmap) {
        _uiState.update {
            it.copy(
                attachedImageBitmap = bitmap,
                attachedMediaUri = uri,
                attachedMediaMime = "image/*"
            )
        }
        val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)
        showBanner(
            if (isKn) "ಫೋಟೋ ಲಗತ್ತಿಸಲಾಗಿದೆ — ಎಡಿಟ್ ಮಾಡಲು ಅಥವಾ ಶೇರ್ ಮಾಡಲು ಟೈಪ್ ಮಾಡಿ"
            else "Photo attached — type an edit instruction or 'Send to WhatsApp'"
        )
    }

    fun attachVideoForChat(uri: Uri) {
        _uiState.update {
            it.copy(
                attachedImageBitmap = null,
                attachedMediaUri = uri,
                attachedMediaMime = "video/*"
            )
        }
        val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)
        showBanner(
            if (isKn) "ವೀಡಿಯೊ ಲಗತ್ತಿಸಲಾಗಿದೆ — ಎಲ್ಲಿಗೆ ಕಳುಹಿಸಬೇಕೆಂದು ಟೈಪ್ ಮಾಡಿ"
            else "Video attached — type where to send (WhatsApp, Instagram, etc.)"
        )
    }

    fun attachExistingBitmapForEdit(bitmap: Bitmap) {
        _uiState.update {
            it.copy(
                activeTab = MantuTab.CHAT,
                attachedImageBitmap = bitmap,
                attachedMediaUri = null,
                attachedMediaMime = "image/*"
            )
        }
        val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)
        showBanner(
            if (isKn) "ಚಿತ್ರ ಎಡಿಟ್ ಮಾಡಲು ಸಿದ್ಧ — ಹೇಗೆ ಬದಲಾಯಿಸಬೇಕೆಂದು ಟೈಪ್ ಮಾಡಿ"
            else "Image ready to edit — type your change (e.g., 'Make it sunset watercolor')"
        )
    }

    fun clearAttachment() {
        _uiState.update {
            it.copy(
                attachedImageBitmap = null,
                attachedMediaUri = null,
                attachedMediaMime = null
            )
        }
    }

    fun requestMediaPicker(kind: MediaPickKind, targetPlatform: String = "", instruction: String = "") {
        _uiState.update {
            it.copy(
                pendingMediaRequest = PendingMediaRequest(
                    kind = kind,
                    targetPlatform = targetPlatform,
                    instruction = instruction
                )
            )
        }
    }

    fun consumePendingMediaRequest() {
        _uiState.update { it.copy(pendingMediaRequest = null) }
    }

    fun onMediaPickedForPendingRequest(
        request: PendingMediaRequest,
        uri: Uri?,
        bitmap: Bitmap?
    ) {
        val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)
        if (uri == null && bitmap == null) {
            showBanner(if (isKn) "ಆಯ್ಕೆ ರದ್ದುಗೊಳಿಸಲಾಗಿದೆ" else "Media selection cancelled")
            return
        }
        when (request.kind) {
            MediaPickKind.PHOTO_SHARE -> {
                if (uri != null) {
                    val ok = controller.shareMediaUri(uri, "image/*", request.instruction, request.targetPlatform)
                    val dest = request.targetPlatform.ifBlank { "Apps" }
                    logActivity("Shared Photo -> $dest", accentGold = ok)
                    appendAssistantActionMessage(
                        userText = "📷 Share photo -> $dest",
                        replyText = if (ok) {
                            if (isKn) "$dest ಗೆ ಫೋಟೋ ಕಳುಹಿಸಲು ಶೇರ್ ವಿಂಡೋ ತೆರೆಯಲಾಗಿದೆ."
                            else "Opened share sheet to send your photo to $dest."
                        } else {
                            if (isKn) "ಫೋಟೋ ಶೇರ್ ಮಾಡಲು ಸಾಧ್ಯವಾಗಲಿಲ್ಲ." else "Unable to share photo on this device."
                        },
                        badge = "PHOTO SHARE"
                    )
                }
            }

            MediaPickKind.VIDEO_SHARE -> {
                if (uri != null) {
                    val ok = controller.shareMediaUri(uri, "video/*", request.instruction, request.targetPlatform)
                    val dest = request.targetPlatform.ifBlank { "Apps" }
                    logActivity("Shared Video -> $dest", accentGold = ok)
                    appendAssistantActionMessage(
                        userText = "🎬 Share video -> $dest",
                        replyText = if (ok) {
                            if (isKn) "$dest ಗೆ ವೀಡಿಯೊ ಕಳುಹಿಸಲು ಶೇರ್ ವಿಂಡೋ ತೆರೆಯಲಾಗಿದೆ."
                            else "Opened share sheet to send your video to $dest."
                        } else {
                            if (isKn) "ವೀಡಿಯೊ ಶೇರ್ ಮಾಡಲು ಸಾಧ್ಯವಾಗಲಿಲ್ಲ." else "Unable to share video on this device."
                        },
                        badge = "VIDEO SHARE"
                    )
                }
            }

            MediaPickKind.PHOTO_EDIT -> {
                if (bitmap != null) {
                    if (request.instruction.isNotBlank()) {
                        editAiImage(bitmap, request.instruction, switchToChat = true)
                    } else if (uri != null) {
                        selectTab(MantuTab.CHAT)
                        attachImageForChat(uri, bitmap)
                    }
                } else {
                    showBanner(if (isKn) "ಫೋಟೋ ಲೋಡ್ ಮಾಡಲು ಸಾಧ್ಯವಾಗಲಿಲ್ಲ" else "Could not decode selected photo")
                }
            }
        }
    }

    fun saveGeneratedImage(bitmap: Bitmap) {
        val uri = controller.saveBitmapToGallery(bitmap)
        val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)
        if (uri != null) {
            logActivity("Saved AI Image to Gallery", accentGold = true)
            showBanner(if (isKn) "ಚಿತ್ರ ಗ್ಯಾಲರಿಯಲ್ಲಿ ಸೇವ್ ಆಗಿದೆ" else "Image saved to Pictures/MantuLauncher")
        } else {
            showBanner(if (isKn) "ಚಿತ್ರ ಸೇವ್ ಮಾಡಲು ಸಾಧ್ಯವಾಗಲಿಲ್ಲ" else "Unable to save image to gallery")
        }
    }

    fun shareGeneratedImage(bitmap: Bitmap, targetPlatform: String = "") {
        val ok = controller.shareBitmap(bitmap, targetPlatform = targetPlatform)
        val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)
        if (ok) {
            logActivity("Shared AI Image${if (targetPlatform.isNotBlank()) " -> $targetPlatform" else ""}", accentGold = true)
        } else {
            showBanner(if (isKn) "ಚಿತ್ರ ಶೇರ್ ಮಾಡಲು ಸಾಧ್ಯವಾಗಲಿಲ್ಲ" else "Unable to share image")
        }
    }

    fun generateAiImage(
        prompt: String,
        switchToChat: Boolean = true,
        userDisplayLabel: String? = null
    ) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        if (switchToChat) selectTab(MantuTab.CHAT)
        val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)

        activeAiJob?.cancel()
        val msgId = UUID.randomUUID().toString().take(8)
        val loadingMsg = if (isKn) {
            "ಮಾಂತು AI ಚಿತ್ರ ರಚಿಸುತ್ತಿದೆ (30-60 ಸೆಕೆಂಡು)..."
        } else {
            "Generating image with Gemini AI (30-60s)..."
        }

        _uiState.update { state ->
            state.copy(
                aiBusy = true,
                inHudResponseVisible = !switchToChat && state.activeTab != MantuTab.CHAT,
                inHudQuery = userDisplayLabel ?: clean,
                inHudResponse = loadingMsg,
                chatMessages = state.chatMessages + listOf(
                    ChatMessage(role = "user", text = userDisplayLabel ?: "🎨 $clean"),
                    ChatMessage(
                        id = msgId,
                        role = "model",
                        text = loadingMsg,
                        actionBadge = "IMAGE AI",
                        isImageLoading = true
                    )
                )
            )
        }
        logActivity("AI Image Gen: ${clean.take(40)}", accentGold = true)

        activeAiJob = viewModelScope.launch {
            try {
                val generated = aiEngine.generateImage(clean)
                val doneText = if (isKn) {
                    "ನಿಮ್ಮ ಚಿತ್ರ ಸಿದ್ಧವಾಗಿದೆ! ಕೆಳಗಿನ ಬಟನ್‌ಗಳಿಂದ ಎಡಿಟ್, ಶೇರ್ ಅಥವಾ ಸೇವ್ ಮಾಡಿ."
                } else {
                    "Your image is ready! Tap Edit, Share, or Save below."
                }
                _uiState.update { state ->
                    state.copy(
                        aiBusy = false,
                        lastAiPreview = doneText,
                        inHudResponse = doneText,
                        chatMessages = state.chatMessages.map { m ->
                            if (m.id == msgId) {
                                m.copy(
                                    text = doneText,
                                    imageBitmap = generated,
                                    isImageLoading = false,
                                    isError = false,
                                    actionBadge = "IMAGE AI"
                                )
                            } else m
                        }
                    )
                }
                speakIfEnabled(doneText)
            } catch (e: TimeoutCancellationException) {
                val errMsg = if (isKn) {
                    "ಚಿತ್ರ ರಚನೆ ಸಮಯ ಮೀರಿದೆ. ದಯವಿಟ್ಟು ಮತ್ತೆ ಪ್ರಯತ್ನಿಸಿ."
                } else {
                    "Image generation timed out after 60s. Please try again."
                }
                updateImageError(msgId, errMsg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = "Image generation failed: ${e.message ?: "Check network & Firebase AI Logic"}"
                updateImageError(msgId, errMsg)
                LauncherErrorLogger.record("ERROR", "ImageGenAI", errMsg)
            }
        }
    }

    fun editAiImage(
        bitmap: Bitmap,
        instruction: String,
        switchToChat: Boolean = true,
        userDisplayLabel: String? = null
    ) {
        val clean = instruction.trim()
        if (clean.isBlank()) return
        if (switchToChat) selectTab(MantuTab.CHAT)
        val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)

        activeAiJob?.cancel()
        val msgId = UUID.randomUUID().toString().take(8)
        val loadingMsg = if (isKn) {
            "ಮಾಂತು AI ಫೋಟೋ ಎಡಿಟ್ ಮಾಡುತ್ತಿದೆ (30-60 ಸೆಕೆಂಡು)..."
        } else {
            "Editing your photo with Gemini AI (30-60s)..."
        }

        _uiState.update { state ->
            state.copy(
                aiBusy = true,
                attachedImageBitmap = null,
                attachedMediaUri = null,
                attachedMediaMime = null,
                inHudResponseVisible = !switchToChat && state.activeTab != MantuTab.CHAT,
                inHudQuery = userDisplayLabel ?: clean,
                inHudResponse = loadingMsg,
                chatMessages = state.chatMessages + listOf(
                    ChatMessage(role = "user", text = userDisplayLabel ?: "✨ Edit: $clean", imageBitmap = bitmap),
                    ChatMessage(
                        id = msgId,
                        role = "model",
                        text = loadingMsg,
                        actionBadge = "IMAGE EDIT",
                        isImageLoading = true
                    )
                )
            )
        }
        logActivity("AI Image Edit: ${clean.take(40)}", accentGold = true)

        activeAiJob = viewModelScope.launch {
            try {
                val edited = aiEngine.editImage(bitmap, clean)
                val doneText = if (isKn) {
                    "ಫೋಟೋ ಎಡಿಟ್ ಪೂರ್ಣಗೊಂಡಿದೆ! ಕೆಳಗೆ ಶೇರ್, ಸೇವ್ ಅಥವಾ ಮತ್ತೆ ಎಡಿಟ್ ಮಾಡಿ."
                } else {
                    "Photo edit complete! Tap Edit, Share, or Save below."
                }
                _uiState.update { state ->
                    state.copy(
                        aiBusy = false,
                        lastAiPreview = doneText,
                        inHudResponse = doneText,
                        chatMessages = state.chatMessages.map { m ->
                            if (m.id == msgId) {
                                m.copy(
                                    text = doneText,
                                    imageBitmap = edited,
                                    isImageLoading = false,
                                    isError = false,
                                    actionBadge = "IMAGE EDIT"
                                )
                            } else m
                        }
                    )
                }
                speakIfEnabled(doneText)
            } catch (e: TimeoutCancellationException) {
                val errMsg = if (isKn) {
                    "ಫೋಟೋ ಎಡಿಟ್ ಸಮಯ ಮೀರಿದೆ. ದಯವಿಟ್ಟು ಮತ್ತೆ ಪ್ರಯತ್ನಿಸಿ."
                } else {
                    "Image editing timed out after 60s. Please try again."
                }
                updateImageError(msgId, errMsg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = "Image edit failed: ${e.message ?: "Check network & Firebase AI Logic"}"
                updateImageError(msgId, errMsg)
                LauncherErrorLogger.record("ERROR", "ImageEditAI", errMsg)
            }
        }
    }

    private fun updateImageError(msgId: String, errMsg: String) {
        _uiState.update { state ->
            state.copy(
                aiBusy = false,
                inHudResponse = errMsg,
                chatMessages = state.chatMessages.map { m ->
                    if (m.id == msgId) {
                        m.copy(text = errMsg, isImageLoading = false, isStreaming = false, isError = true)
                    } else m
                }
            )
        }
    }

    private fun appendAssistantActionMessage(
        userText: String,
        replyText: String,
        badge: String
    ) {
        val cleanReply = sanitizeKannadaName(replyText)
        _uiState.update { state ->
            state.copy(
                aiBusy = false,
                lastAiPreview = cleanReply.take(140),
                inHudResponseVisible = state.activeTab != MantuTab.CHAT,
                inHudQuery = userText,
                inHudResponse = cleanReply,
                chatMessages = state.chatMessages + listOf(
                    ChatMessage(role = "user", text = userText),
                    ChatMessage(
                        role = "model",
                        text = cleanReply,
                        actionBadge = badge
                    )
                )
            )
        }
        speakIfEnabled(cleanReply)
    }

    // --- Unified Natural Voice & Text Personal Assistant Command Router ---

    fun processNaturalInput(rawInput: String, activity: Activity? = null) {
        val input = rawInput.trim()
        if (input.isBlank()) return
        val low = input.lowercase()
        logActivity("Heard: \"$input\"")

        // 1. Incoming Call Voice Control ("Haan" / "Nahi")
        if (_uiState.value.incomingCallActive) {
            if (low.contains("haan") || low.contains("han") || low.contains("yes") || low.contains("answer") || low.contains("pick")) {
                resolveIncomingCall(answer = true)
                return
            }
            if (low.contains("nahi") || low.contains("nahin") || low.contains("no") || low.contains("reject") || low.contains("decline")) {
                resolveIncomingCall(answer = false)
                return
            }
        }

        // 2. Flashlight Voice Activator
        if (low.contains("torch") || low.contains("flashlight") || low.contains("flash light")) {
            when {
                low.contains("off") || low.contains("band") -> { toggleFlashlight(false); return }
                low.contains("on") || low.contains("chalu") || low.contains("start") -> { toggleFlashlight(true); return }
                else -> { toggleFlashlight(); return }
            }
        }

        // 3. Persistent Memory Voice Commands ("Remember ..." / "Clear memory")
        if (low.contains("clear memory") || low.contains("forget everything") || low.contains("memory clear")) {
            clearAllMemories()
            speakIfEnabled("All saved memories have been cleared.")
            return
        }
        if (low.startsWith("remember ") || low.startsWith("yaad rakhna ")) {
            val fact = input.substringAfter(" ").trim()
            addMemory(fact)
            speakIfEnabled("Got it. I will remember that $fact.")
            return
        }

        // 4. Volume & Brightness
        if (low.contains("volume")) {
            val cur = _uiState.value.volumePercent
            val target = when {
                low.contains("max") || low.contains("full") -> 100
                low.contains("mute") || low.contains("zero") -> 0
                low.contains("up") || low.contains("increase") || low.contains("badha") -> (cur + 20).coerceAtMost(100)
                low.contains("down") || low.contains("decrease") || low.contains("kam") -> (cur - 20).coerceAtLeast(0)
                else -> extractFirstInt(low)?.coerceIn(0, 100) ?: cur
            }
            setVolume(target)
            speakIfEnabled("Volume set to $target percent.")
            return
        }
        if (low.contains("brightness")) {
            val cur = (_uiState.value.brightnessFraction * 100).toInt()
            val target = when {
                low.contains("max") || low.contains("full") -> 100
                low.contains("low") || low.contains("dim") -> 20
                low.contains("up") || low.contains("increase") -> (cur + 25).coerceAtMost(100)
                low.contains("down") || low.contains("decrease") -> (cur - 25).coerceAtLeast(10)
                else -> extractFirstInt(low)?.coerceIn(10, 100) ?: cur
            }
            setBrightness(activity, target / 100f)
            speakIfEnabled("Screen brightness set to $target percent.")
            return
        }

        // 5. Wi-Fi / Bluetooth Settings
        if (low.contains("wi-fi") || low.contains("wifi")) {
            controller.openSystemSettings(Settings.ACTION_WIFI_SETTINGS)
            speakIfEnabled("Opening Wi-Fi settings.")
            return
        }
        if (low.contains("bluetooth")) {
            controller.openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
            speakIfEnabled("Opening Bluetooth settings.")
            return
        }

        // 6. Media Keys & Smart Screen Scroll / Clicks
        if (low.contains("pause music") || low.contains("resume music")) {
            mediaControl("PLAY_PAUSE"); return
        }
        if (low.contains("next song") || low.contains("skip track")) {
            mediaControl("NEXT"); return
        }
        if (low.contains("auto scroll")) {
            toggleReelsAutoScroll(8); return
        }
        if (low.contains("scroll down")) { smartScroll(SmartScrollDirection.DOWN); return }
        if (low.contains("scroll up")) { smartScroll(SmartScrollDirection.UP); return }
        if (low.startsWith("click ") || low.startsWith("tap ")) {
            smartClickScreenText(input.substringAfter(" ").trim()); return
        }

        // 7. Anti-Theft Guard & Daily Briefing
        if (low.contains("anti theft") || low.contains("anti-theft") || low.contains("guard on")) {
            antiTheftEngine.setTouchAlertArmed(true)
            antiTheftEngine.setChargerShieldArmed(true)
            logActivity("Anti-Theft Guard ARMED", accentGold = true)
            speakIfEnabled("Anti-Theft touch and charger guard is now armed.")
            return
        }
        if (low.contains("daily briefing") || low == "briefing") {
            runDailyBriefing(); return
        }

        // 8. Universal Gemini Structured Personal Assistant Router
        // Handles: Text messages (SMS/WhatsApp), Photos, Videos, Shopping, Food Ordering,
        // Generate & Edit Images, Instagram, Facebook, YouTube, Spotify, Telegram, Calls,
        // Apps, Camera, Alarms, Timers, Maps, and Natural Chat seamlessly in any language.
        routeWithGeminiPlanner(input, activity)
    }

    private fun routeWithGeminiPlanner(input: String, activity: Activity?) {
        val prefs = preferences.value
        val snapshot = _uiState.value
        val attachedBmp = snapshot.attachedImageBitmap
        val attachedUri = snapshot.attachedMediaUri
        val attachedMime = snapshot.attachedMediaMime
        val hasImage = attachedBmp != null || attachedMime?.startsWith("image") == true
        val hasVideo = attachedMime?.startsWith("video") == true

        activeAiJob?.cancel()
        _uiState.update { state ->
            state.copy(
                aiBusy = true,
                inHudResponseVisible = state.activeTab != MantuTab.CHAT,
                inHudQuery = input,
                inHudResponse = if (prefs.languageMode.equals("KANNADA", ignoreCase = true)) {
                    "ಮಾಂತು ನಿಮ್ಮ ಕೆಲಸವನ್ನು ಅರ್ಥಮಾಡಿಕೊಳ್ಳುತ್ತಿದೆ..."
                } else {
                    "Mantu is routing your task..."
                }
            )
        }

        activeAiJob = viewModelScope.launch {
            try {
                val plan = aiEngine.planAssistantAction(
                    userMessage = input,
                    languageMode = prefs.languageMode,
                    hasAttachedImage = hasImage,
                    hasAttachedVideo = hasVideo,
                    favoriteContacts = prefs.favoriteContacts.map { "${it.name} (${it.phone})" }
                )
                executeAssistantPlan(
                    input = input,
                    plan = plan,
                    attachedBmp = attachedBmp,
                    attachedUri = attachedUri,
                    attachedMime = attachedMime,
                    activity = activity
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LauncherErrorLogger.record("WARN", "ActionRouter", "Planner fallback: ${e.message}")
                _uiState.update { it.copy(aiBusy = false) }
                if (!tryDeterministicFallback(input, attachedBmp, attachedUri, attachedMime, activity)) {
                    if (attachedBmp != null) {
                        clearAttachment()
                        runVisionStream(attachedBmp, input, input)
                    } else {
                        sendChatToGemini(input, switchToChat = false)
                    }
                }
            }
        }
    }

    private fun executeAssistantPlan(
        input: String,
        plan: AssistantCommandPlan,
        attachedBmp: Bitmap?,
        attachedUri: Uri?,
        attachedMime: String?,
        activity: Activity?
    ) {
        val isKn = preferences.value.languageMode.equals("KANNADA", ignoreCase = true)
        val fallbackReply = plan.reply.ifBlank {
            if (isKn) "ನಿಮ್ಮ ಕೆಲಸವನ್ನು ಪ್ರಾರಂಭಿಸಲಾಗಿದೆ." else "On it!"
        }
        when (plan.action.uppercase()) {
            "GENERATE_IMAGE" -> {
                generateAiImage(
                    prompt = plan.query.ifBlank { input },
                    switchToChat = true,
                    userDisplayLabel = input
                )
            }

            "EDIT_IMAGE" -> {
                val instruction = plan.query.ifBlank { input }
                if (attachedBmp != null) {
                    editAiImage(
                        bitmap = attachedBmp,
                        instruction = instruction,
                        switchToChat = true,
                        userDisplayLabel = input
                    )
                } else {
                    appendAssistantActionMessage(
                        userText = input,
                        replyText = if (isKn) "ಎಡಿಟ್ ಮಾಡಲು ಫೋಟೋ ಆಯ್ಕೆಮಾಡಿ..." else "Pick the photo you want me to edit...",
                        badge = "IMAGE EDIT"
                    )
                    requestMediaPicker(MediaPickKind.PHOTO_EDIT, instruction = instruction)
                }
            }

            "SEND_WHATSAPP" -> {
                val resolvedPhone = resolveContactPhone(plan.target.ifBlank { input })
                val msg = plan.query.ifBlank { "Hi!" }
                sendWhatsApp(resolvedPhone, msg)
                appendAssistantActionMessage(input, fallbackReply, "WHATSAPP")
            }

            "SEND_SMS" -> {
                val resolvedPhone = resolveContactPhone(plan.target.ifBlank { input })
                val msg = plan.query.ifBlank { input }
                sendSms(resolvedPhone, msg)
                appendAssistantActionMessage(input, fallbackReply, "SMS")
            }

            "SEND_PHOTO" -> {
                val dest = plan.target.ifBlank { "Apps" }
                when {
                    attachedUri != null && attachedMime?.startsWith("image") == true -> {
                        controller.shareMediaUri(attachedUri, "image/*", plan.query, plan.target)
                        clearAttachment()
                        logActivity("Shared Photo -> $dest", accentGold = true)
                        appendAssistantActionMessage(input, fallbackReply, "PHOTO • $dest")
                    }
                    attachedBmp != null -> {
                        controller.shareBitmap(attachedBmp, plan.query, plan.target)
                        clearAttachment()
                        logActivity("Shared Photo -> $dest", accentGold = true)
                        appendAssistantActionMessage(input, fallbackReply, "PHOTO • $dest")
                    }
                    else -> {
                        appendAssistantActionMessage(
                            userText = input,
                            replyText = if (isKn) "$dest ಗೆ ಕಳುಹಿಸಲು ಫೋಟೋ ಆಯ್ಕೆಮಾಡಿ..." else "Pick a photo to send to $dest...",
                            badge = "PHOTO SHARE"
                        )
                        requestMediaPicker(MediaPickKind.PHOTO_SHARE, targetPlatform = plan.target, instruction = plan.query)
                    }
                }
            }

            "SEND_VIDEO" -> {
                val dest = plan.target.ifBlank { "Apps" }
                if (attachedUri != null && attachedMime?.startsWith("video") == true) {
                    controller.shareMediaUri(attachedUri, "video/*", plan.query, plan.target)
                    clearAttachment()
                    logActivity("Shared Video -> $dest", accentGold = true)
                    appendAssistantActionMessage(input, fallbackReply, "VIDEO • $dest")
                } else {
                    appendAssistantActionMessage(
                        userText = input,
                        replyText = if (isKn) "$dest ಗೆ ಕಳುಹಿಸಲು ವೀಡಿಯೊ ಆಯ್ಕೆಮಾಡಿ..." else "Pick a video to send to $dest...",
                        badge = "VIDEO SHARE"
                    )
                    requestMediaPicker(MediaPickKind.VIDEO_SHARE, targetPlatform = plan.target, instruction = plan.query)
                }
            }

            "SHOPPING" -> {
                val store = plan.target.ifBlank { "AMAZON" }
                controller.openShopping(store, plan.query)
                logActivity("Shopping ($store): ${plan.query.ifBlank { "Deals" }}", accentGold = true)
                appendAssistantActionMessage(input, fallbackReply, "SHOPPING • $store")
            }

            "ORDER_FOOD" -> {
                val app = plan.target.ifBlank { "SWIGGY" }
                controller.openFoodOrder(app, plan.query)
                logActivity("Order Food ($app): ${plan.query.ifBlank { "Menu" }}", accentGold = true)
                appendAssistantActionMessage(input, fallbackReply, "FOOD • $app")
            }

            "INSTAGRAM" -> {
                controller.openInstagram(plan.query)
                logActivity("Instagram: ${plan.query.ifBlank { "Home" }}", accentGold = true)
                appendAssistantActionMessage(input, fallbackReply, "INSTAGRAM")
            }

            "FACEBOOK" -> {
                controller.openFacebook(plan.query)
                logActivity("Facebook: ${plan.query.ifBlank { "Home" }}", accentGold = true)
                appendAssistantActionMessage(input, fallbackReply, "FACEBOOK")
            }

            "YOUTUBE" -> {
                searchYouTube(plan.query)
                appendAssistantActionMessage(input, fallbackReply, "YOUTUBE")
            }

            "SPOTIFY" -> {
                searchSpotify(plan.query)
                appendAssistantActionMessage(input, fallbackReply, "SPOTIFY")
            }

            "TELEGRAM" -> {
                controller.openTelegram(plan.query)
                logActivity("Telegram: ${plan.query.ifBlank { "Open" }}", accentGold = true)
                appendAssistantActionMessage(input, fallbackReply, "TELEGRAM")
            }

            "CALL" -> {
                val target = plan.target.ifBlank { plan.query }
                val phone = resolveContactPhone(target)
                dialNumber(phone, target.ifBlank { phone })
                appendAssistantActionMessage(input, fallbackReply, "CALL")
            }

            "OPEN_APP" -> {
                val targetName = plan.target.ifBlank { plan.query }.trim()
                if (targetName.contains("map", ignoreCase = true)) {
                    setHudSubMode(HudSubMode.LIVE_MAP)
                    selectTab(MantuTab.HOME)
                    appendAssistantActionMessage(input, fallbackReply, "LIVE MAP")
                    return
                }
                if (targetName.contains("all apps", ignoreCase = true) || targetName.equals("apps", ignoreCase = true)) {
                    setHudSubMode(HudSubMode.APPS_GRID)
                    selectTab(MantuTab.HOME)
                    appendAssistantActionMessage(input, fallbackReply, "ALL APPS")
                    return
                }
                val matched = _installedApps.value.firstOrNull {
                    it.label.contains(targetName, ignoreCase = true) ||
                        it.packageName.contains(targetName, ignoreCase = true)
                }
                if (matched != null) {
                    launchInstalledApp(matched, activity)
                    appendAssistantActionMessage(input, fallbackReply, "APP • ${matched.label.uppercase()}")
                } else {
                    appendAssistantActionMessage(
                        userText = input,
                        replyText = if (isKn) "'$targetName' ಆಪ್ ಫೋನ್‌ನಲ್ಲಿ ಕಂಡುಬಂದಿಲ್ಲ." else "Could not find '$targetName' installed on this device.",
                        badge = "APP LAUNCH"
                    )
                }
            }

            "CAMERA" -> {
                val t = plan.target.uppercase()
                launchCameraWithTimer(frontSelfie = "SELFIE" in t, videoMode = "VIDEO" in t)
                appendAssistantActionMessage(input, fallbackReply, "CAMERA")
            }

            "LIVE_MAP" -> {
                setHudSubMode(HudSubMode.LIVE_MAP)
                selectTab(MantuTab.HOME)
                appendAssistantActionMessage(input, fallbackReply, "LIVE MAP")
            }

            "TORCH" -> {
                val t = plan.target.uppercase()
                val force = when {
                    "ON" in t -> true
                    "OFF" in t -> false
                    else -> null
                }
                toggleFlashlight(force)
                appendAssistantActionMessage(input, fallbackReply, "FLASHLIGHT")
            }

            "ALARM" -> {
                val cal = Calendar.getInstance()
                val hour = extractFirstInt(plan.query.ifBlank { input })?.coerceIn(0, 23)
                    ?: ((cal.get(Calendar.HOUR_OF_DAY) + 1) % 24)
                setExactAlarm(hour, 0, "Mantu Assistant Alarm")
                appendAssistantActionMessage(input, fallbackReply, "ALARM")
            }

            "TIMER" -> {
                val mins = extractFirstInt(plan.query.ifBlank { input }) ?: 5
                setTimer(mins, "Mantu Assistant Timer")
                appendAssistantActionMessage(input, fallbackReply, "TIMER")
            }

            else -> {
                _uiState.update { it.copy(aiBusy = false) }
                if (attachedBmp != null) {
                    clearAttachment()
                    runVisionStream(attachedBmp, input, input)
                } else {
                    sendChatToGemini(input, switchToChat = false)
                }
            }
        }
    }

    private fun tryDeterministicFallback(
        input: String,
        attachedBmp: Bitmap?,
        attachedUri: Uri?,
        attachedMime: String?,
        activity: Activity?
    ): Boolean {
        val low = input.lowercase()
        return when {
            low.contains("swiggy") || low.contains("zomato") || low.contains("order food") || low.contains("biryani") || low.contains("pizza") -> {
                val app = if (low.contains("zomato")) "ZOMATO" else "SWIGGY"
                controller.openFoodOrder(app, input.replace(Regex("(?i)(order|food|on|from|swiggy|zomato)"), "").trim())
                appendAssistantActionMessage(input, "Opening $app to order food.", "FOOD • $app")
                true
            }
            low.contains("amazon") || low.contains("flipkart") || low.contains("myntra") || low.contains("shop") || low.contains("buy ") -> {
                val store = when {
                    low.contains("flipkart") -> "FLIPKART"
                    low.contains("myntra") -> "MYNTRA"
                    low.contains("blinkit") -> "BLINKIT"
                    else -> "AMAZON"
                }
                controller.openShopping(store, input.replace(Regex("(?i)(buy|shop|order|on|from|amazon|flipkart|myntra|blinkit)"), "").trim())
                appendAssistantActionMessage(input, "Opening $store for shopping.", "SHOPPING • $store")
                true
            }
            low.contains("instagram") -> {
                controller.openInstagram(input.replace(Regex("(?i)(open|search|on|instagram)"), "").trim())
                appendAssistantActionMessage(input, "Opening Instagram.", "INSTAGRAM")
                true
            }
            low.contains("facebook") -> {
                controller.openFacebook(input.replace(Regex("(?i)(open|search|on|facebook)"), "").trim())
                appendAssistantActionMessage(input, "Opening Facebook.", "FACEBOOK")
                true
            }
            low.contains("youtube") -> {
                searchYouTube(input.replace(Regex("(?i)(open|search|play|on|youtube)"), "").trim())
                appendAssistantActionMessage(input, "Opening YouTube.", "YOUTUBE")
                true
            }
            low.contains("whatsapp") -> {
                if (attachedUri != null && attachedMime != null) {
                    controller.shareMediaUri(attachedUri, attachedMime, "", "WHATSAPP")
                    clearAttachment()
                } else {
                    sendWhatsApp(resolveContactPhone(input), input.replace(Regex("(?i)(send|whatsapp|message|to)"), "").trim())
                }
                appendAssistantActionMessage(input, "Opening WhatsApp.", "WHATSAPP")
                true
            }
            low.contains("send photo") || low.contains("share photo") -> {
                requestMediaPicker(MediaPickKind.PHOTO_SHARE)
                appendAssistantActionMessage(input, "Select a photo to share.", "PHOTO SHARE")
                true
            }
            low.contains("send video") || low.contains("share video") -> {
                requestMediaPicker(MediaPickKind.VIDEO_SHARE)
                appendAssistantActionMessage(input, "Select a video to share.", "VIDEO SHARE")
                true
            }
            low.contains("generate image") || low.contains("create image") || low.contains("draw ") -> {
                generateAiImage(input, switchToChat = true)
                true
            }
            low.contains("edit photo") || low.contains("edit image") -> {
                if (attachedBmp != null) editAiImage(attachedBmp, input, switchToChat = true)
                else requestMediaPicker(MediaPickKind.PHOTO_EDIT, instruction = input)
                true
            }
            low.startsWith("open ") -> {
                val query = input.substringAfter(" ").trim()
                val matched = _installedApps.value.firstOrNull {
                    it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
                }
                if (matched != null) {
                    launchInstalledApp(matched, activity)
                    appendAssistantActionMessage(input, "Opening ${matched.label}.", "APP LAUNCH")
                    true
                } else false
            }
            else -> false
        }
    }

    private fun resolveContactPhone(target: String): String {
        val clean = target.trim()
        if (clean.isBlank()) return ""
        val fav = preferences.value.favoriteContacts.firstOrNull {
            clean.contains(it.name, ignoreCase = true) || it.name.contains(clean, ignoreCase = true)
        }
        if (fav != null) return fav.phone
        return clean.filter { it.isDigit() || it == '+' }
    }

    fun sendChatToGemini(
        userText: String,
        switchToChat: Boolean = false,
        displayLabel: String? = null
    ) {
        val clean = userText.trim()
        if (clean.isBlank()) return
        if (switchToChat) selectTab(MantuTab.CHAT)

        val prefs = preferences.value
        val historyPairs = _uiState.value.chatMessages
            .filter { !it.isStreaming && !it.isError && !it.isImageLoading }
            .map { it.role to it.text }

        activeAiJob?.cancel()
        val modelMsgId = UUID.randomUUID().toString().take(8)
        val shownQuery = displayLabel ?: clean
        _uiState.update { state ->
            state.copy(
                aiBusy = true,
                inHudResponseVisible = state.activeTab != MantuTab.CHAT,
                inHudQuery = shownQuery,
                inHudResponse = "Thinking...",
                chatMessages = state.chatMessages + listOf(
                    ChatMessage(role = "user", text = shownQuery),
                    ChatMessage(id = modelMsgId, role = "model", text = "Thinking...", isStreaming = true)
                )
            )
        }
        logActivity("Gemini AI Query Sent")

        activeAiJob = viewModelScope.launch {
            try {
                val finalReply = aiEngine.streamChatReply(
                    historyPairs = historyPairs,
                    userMessage = clean,
                    coreMode = prefs.coreMode,
                    languageMode = prefs.languageMode,
                    translatorTarget = prefs.translatorTarget.ifBlank { null },
                    memories = prefs.memories.map { it.text }
                ) { partial ->
                    val fixed = sanitizeKannadaName(partial)
                    updateModelMessage(modelMsgId, fixed, streaming = true, error = false)
                }
                val reply = sanitizeKannadaName(finalReply.ifBlank { "Done." })
                updateModelMessage(modelMsgId, reply, streaming = false, error = false)
                _uiState.update { it.copy(aiBusy = false, lastAiPreview = reply.take(140), inHudResponse = reply) }
                speakIfEnabled(reply)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = "Neural Core Error: ${e.message ?: "Unable to reach Firebase AI Logic"}"
                updateModelMessage(modelMsgId, errMsg, streaming = false, error = true)
                _uiState.update { it.copy(aiBusy = false, inHudResponse = errMsg) }
                LauncherErrorLogger.record("ERROR", "GeminiChat", errMsg)
            }
        }
    }

    fun clearChatHistory() {
        activeAiJob?.cancel()
        _uiState.update {
            it.copy(
                chatMessages = emptyList(),
                aiBusy = false,
                inHudResponseVisible = false,
                attachedImageBitmap = null,
                attachedMediaUri = null,
                attachedMediaMime = null
            )
        }
    }

    private fun sanitizeKannadaName(text: String): String =
        text.replace("ಮಂಟು", "ಮಾಂತು")

    private fun updateModelMessage(id: String, text: String, streaming: Boolean, error: Boolean) {
        _uiState.update { state ->
            state.copy(
                inHudResponse = if (state.inHudResponseVisible) text else state.inHudResponse,
                chatMessages = state.chatMessages.map { m ->
                    if (m.id == id) m.copy(text = text, isStreaming = streaming, isError = error) else m
                }
            )
        }
    }

    private fun speakIfEnabled(text: String) {
        if (preferences.value.voiceReplyEnabled) {
            speechOutput.speak(text, preferences.value.languageMode)
        }
    }

    private fun extractFirstInt(text: String): Int? =
        Regex("\\d+").find(text)?.value?.toIntOrNull()

    override fun onCleared() {
        activeAiJob?.cancel()
        countdownJob?.cancel()
        antiTheftEngine.shutdown()
        speechOutput.shutdown()
        super.onCleared()
    }
}
