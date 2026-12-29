package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ai.NeuralAiEngine
import com.example.core.ai.configureAppCheck
import com.example.core.i18n.MantuStringProvider
import com.example.core.i18n.MantuStrings
import com.example.data.device.InstalledAppsProvider
import com.example.data.local.MemoryRepository
import com.example.hardware.DeviceAutomationController
import com.example.hardware.SpeechOutputEngine
import com.example.hardware.VoiceControlEngine
import com.example.hardware.WeatherLocationService
import com.example.ui.chat.NeuralChatScreen
import com.example.ui.drawer.FloatingAnimatedDrawer
import com.example.ui.hud.Hud3DSurface
import com.example.ui.hud.HudColors
import com.example.ui.hud.HudSmallChamfer
import com.example.ui.hud.MantuNeuralHudScreen
import com.example.ui.memory.MemoryAndAuditScreen
import com.example.ui.onboarding.DeveloperShowcaseDialog
import com.example.ui.onboarding.MantuInstructionScreen
import com.example.ui.theme.FormaLauncherTheme
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.MantuAssistantViewModel
import com.example.viewmodel.MantuTab
import com.example.viewmodel.MediaPickKind
import com.example.viewmodel.PendingMediaRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check BEFORE any UI, ViewModel, or Firebase.ai call.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MantuNeuralLauncherApp()
        }
    }
}

@Composable
private fun MantuNeuralLauncherApp() {
    val context = LocalContext.current
    val activity = context as? Activity

    val viewModel: MantuAssistantViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                MantuAssistantViewModel(
                    appContext = app,
                    memoryRepo = MemoryRepository(app),
                    aiEngine = NeuralAiEngine(),
                    controller = DeviceAutomationController(app),
                    weatherService = WeatherLocationService(app),
                    appsProvider = InstalledAppsProvider(app),
                    speechOutput = SpeechOutputEngine(app)
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val showInstructions by viewModel.showInstructions.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()

    val strings = remember(prefs.languageMode) { MantuStringProvider.forLanguage(prefs.languageMode) }
    val isKannada = prefs.languageMode.equals("KANNADA", ignoreCase = true)

    val toggleQuickLanguage: () -> Unit = {
        viewModel.setLanguageMode(if (isKannada) "ENGLISH" else "KANNADA")
    }

    // Real On-Device SpeechRecognizer Engine
    val voiceEngine = remember(context) {
        VoiceControlEngine(context) { transcript, _ ->
            viewModel.processNaturalInput(transcript, activity)
        }
    }
    val voiceState by voiceEngine.state.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose { voiceEngine.stopListening() }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceEngine.startListening(prefs.languageMode)
        } else {
            viewModel.showBanner(
                if (isKannada) "ಧ್ವನಿ ಕಮಾಂಡ್‌ಗೆ ಮೈಕ್ರೋಫೋನ್ ಅನುಮತಿ ಬೇಕು"
                else "Microphone permission required for voice commands"
            )
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDefaultHomeStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val defaultHomeRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDefaultHomeStatus()
    }

    val requestDefaultHomeApp: () -> Unit = {
        viewModel.requestDefaultHomeApp { roleIntent ->
            defaultHomeRoleLauncher.launch(roleIntent)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshWeather()
    }

    val coroutineScope = rememberCoroutineScope()
    var activePendingMediaRequest by remember { mutableStateOf<PendingMediaRequest?>(null) }

    // Zero-Permission Android Photo Picker for Chat Attachment (Photos & Videos)
    val chatMediaAttachLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime.startsWith("video")) {
            viewModel.attachVideoForChat(uri)
        } else {
            coroutineScope.launch {
                val bmp = decodeScaledBitmap(context, uri, maxSidePx = 1280)
                if (bmp != null) {
                    viewModel.attachImageForChat(uri, bmp)
                } else {
                    viewModel.showBanner("Unable to load selected photo")
                }
            }
        }
    }

    // Zero-Permission Android Photo Picker for Voice/Chat Command Workflows (Share Photo/Video or Edit Photo)
    val pendingMediaPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val req = activePendingMediaRequest
        activePendingMediaRequest = null
        if (req == null) return@rememberLauncherForActivityResult
        if (uri == null) {
            viewModel.onMediaPickedForPendingRequest(req, null, null)
            return@rememberLauncherForActivityResult
        }
        if (req.kind == MediaPickKind.PHOTO_EDIT) {
            coroutineScope.launch {
                val bmp = decodeScaledBitmap(context, uri, maxSidePx = 1280)
                viewModel.onMediaPickedForPendingRequest(req, uri, bmp)
            }
        } else {
            viewModel.onMediaPickedForPendingRequest(req, uri, null)
        }
    }

    LaunchedEffect(uiState.pendingMediaRequest?.id) {
        val req = uiState.pendingMediaRequest ?: return@LaunchedEffect
        activePendingMediaRequest = req
        viewModel.consumePendingMediaRequest()
        val mediaType = when (req.kind) {
            MediaPickKind.VIDEO_SHARE -> ActivityResultContracts.PickVisualMedia.VideoOnly
            MediaPickKind.PHOTO_SHARE, MediaPickKind.PHOTO_EDIT -> ActivityResultContracts.PickVisualMedia.ImageOnly
        }
        pendingMediaPickerLauncher.launch(PickVisualMediaRequest(mediaType))
    }

    val triggerVoiceMic: () -> Unit = {
        if (voiceState.listening) {
            voiceEngine.stopListening()
        } else {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                voiceEngine.startListening(prefs.languageMode)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val refreshLiveWeather: (Double?, Double?, String?) -> Unit = { lat, lon, city ->
        if (lat == null && lon == null) {
            val hasLoc = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (hasLoc) {
                viewModel.refreshWeather()
            } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        } else {
            viewModel.refreshWeather(lat, lon, city)
        }
    }

    BackHandler(enabled = !showInstructions && !uiState.drawerOpen && uiState.activeTab != MantuTab.HOME) {
        viewModel.selectTab(MantuTab.HOME)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    FormaLauncherTheme(
        themeMode = "DARK",
        accentHex = "#20F0FF",
        fontScale = 1.0f,
        cornerRadiusDp = 12
    ) {
        if (showInstructions) {
            MantuInstructionScreen(
                strings = strings,
                isKannada = isKannada,
                onToggleLanguage = toggleQuickLanguage,
                onGetStarted = viewModel::completeInstructions
            )
            return@FormaLauncherTheme
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(HudColors.DeepBgTop, HudColors.DeepBgMid, HudColors.DeepBgBottom)
                    )
                )
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    MantuArc3DBottomBar(
                        activeTab = uiState.activeTab,
                        drawerOpen = uiState.drawerOpen,
                        strings = strings,
                        onSelectTab = viewModel::selectTab,
                        onOpenCall = viewModel::openPhoneDialer,
                        onToggleFloatingDrawer = { viewModel.setDrawerOpen(!uiState.drawerOpen) }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(innerPadding)
                ) {
                    when (uiState.activeTab) {
                        MantuTab.HOME -> MantuNeuralHudScreen(
                            uiState = uiState,
                            prefs = prefs,
                            strings = strings,
                            voiceState = voiceState,
                            installedApps = installedApps,
                            onOpenDrawer = { viewModel.setDrawerOpen(true) },
                            onSelectHudSubMode = viewModel::setHudSubMode,
                            onSelectCoreMode = viewModel::setCoreMode,
                            onToggleTorch = { viewModel.toggleFlashlight() },
                            onToggleLanguageQuick = toggleQuickLanguage,
                            onOpenPhoneDialer = viewModel::openPhoneDialer,
                            onRequestDefaultHomeApp = requestDefaultHomeApp,
                            onOpenDeveloperCard = { viewModel.setDeveloperSheetOpen(true) },
                            onTriggerVoiceMic = triggerVoiceMic,
                            onSubmitQuickCommand = { cmd -> viewModel.processNaturalInput(cmd, activity) },
                            onDismissInHudResponse = viewModel::dismissInHudResponse,
                            onRefreshWeather = refreshLiveWeather,
                            onSelectMapStyle = viewModel::setMapStyle,
                            onLaunchApp = { app -> viewModel.launchInstalledApp(app, activity) },
                            onToggleFavoriteApp = viewModel::toggleFavoriteApp,
                            onToggleHiddenApp = viewModel::toggleHiddenApp,
                            onOpenAppInfo = viewModel::openActiveAppInfo,
                            onCloseActiveAppPortal = viewModel::closeActiveAppPortal
                        )

                        MantuTab.CHAT -> NeuralChatScreen(
                            uiState = uiState,
                            prefs = prefs,
                            strings = strings,
                            voiceState = voiceState,
                            onSendPrompt = { prompt -> viewModel.processNaturalInput(prompt, activity) },
                            onTriggerVoiceMic = triggerVoiceMic,
                            onToggleVoiceReply = viewModel::setVoiceReplyEnabled,
                            onClearChat = viewModel::clearChatHistory,
                            onAttachMediaClick = {
                                chatMediaAttachLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            onPickPhotoForEdit = {
                                viewModel.requestMediaPicker(MediaPickKind.PHOTO_EDIT)
                            },
                            onPickPhotoToShare = {
                                viewModel.requestMediaPicker(MediaPickKind.PHOTO_SHARE)
                            },
                            onPickVideoToShare = {
                                viewModel.requestMediaPicker(MediaPickKind.VIDEO_SHARE)
                            },
                            onClearAttachment = viewModel::clearAttachment,
                            onEditImageBitmap = viewModel::attachExistingBitmapForEdit,
                            onShareImageBitmap = { bmp -> viewModel.shareGeneratedImage(bmp) },
                            onSaveImageBitmap = viewModel::saveGeneratedImage
                        )

                        MantuTab.SETTINGS -> MemoryAndAuditScreen(
                            prefs = prefs,
                            strings = strings,
                            viewModel = viewModel,
                            isDefaultHomeApp = uiState.isDefaultHomeApp,
                            onRequestDefaultHomeApp = requestDefaultHomeApp,
                            onOpenDrawer = { viewModel.setDrawerOpen(true) }
                        )
                    }
                }
            }

            // Floating Animated Sci-Fi App Drawer + Customizer Overlay (Spring Slide + Scale + Fade)
            FloatingAnimatedDrawer(
                visible = uiState.drawerOpen,
                apps = installedApps,
                folders = prefs.folders,
                customizations = prefs.appCustomizations,
                favoritePackages = prefs.favoritePackages,
                hiddenPackages = prefs.hiddenPackages,
                globalIconSizeDp = prefs.globalIconSizeDp,
                globalIconShape = prefs.globalIconShape,
                strings = strings,
                onLaunchApp = { app -> viewModel.launchInstalledApp(app, activity) },
                onToggleFavorite = viewModel::toggleFavoriteApp,
                onToggleHidden = viewModel::toggleHiddenApp,
                onSaveAppCustom = viewModel::saveAppCustomization,
                onResetAppCustom = viewModel::resetAppCustomization,
                onCreateFolder = viewModel::createFolder,
                onUpdateFolder = viewModel::updateFolder,
                onDeleteFolder = viewModel::deleteFolder,
                onToggleAppInFolder = viewModel::toggleAppInFolder,
                onDismiss = { viewModel.setDrawerOpen(false) }
            )

            // Developer MANTESHA D Showcase Dialog
            if (uiState.developerSheetOpen) {
                DeveloperShowcaseDialog(
                    strings = strings,
                    onReplayInstructions = viewModel::replayInstructions,
                    onDismiss = { viewModel.setDeveloperSheetOpen(false) }
                )
            }
        }
    }
}

/**
 * Symmetric Bright 3D Glowing Bottom Navigation Bar (Home | Chat | [Mantu Logo Floating Drawer] | Apps | Settings)
 * with live English / ಕನ್ನಡ labels and zero Tools/Memory clutter.
 */
@Composable
private fun MantuArc3DBottomBar(
    activeTab: MantuTab,
    drawerOpen: Boolean,
    strings: MantuStrings,
    onSelectTab: (MantuTab) -> Unit,
    onOpenCall: () -> Unit,
    onToggleFloatingDrawer: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xF2051221))
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Arc3DNavSlot(Icons.Rounded.Home, strings.navHome, !drawerOpen && activeTab == MantuTab.HOME, "nav_home", Modifier.weight(1f)) {
            onSelectTab(MantuTab.HOME)
        }
        Arc3DNavSlot(Icons.Rounded.ChatBubbleOutline, strings.navChat, !drawerOpen && activeTab == MantuTab.CHAT, "nav_chat", Modifier.weight(1f)) {
            onSelectTab(MantuTab.CHAT)
        }

        // Center Glowing 3D Floating Drawer Trigger featuring User's Uploaded Mantu Logo
        Box(
            modifier = Modifier
                .size(58.dp)
                .shadow(12.dp, CircleShape, ambientColor = HudColors.Gold, spotColor = HudColors.Cyan)
                .clip(CircleShape)
                .background(Color(0xFF040D17))
                .border(2.6.dp, if (drawerOpen) HudColors.Cyan else HudColors.Gold, CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
                .border(1.5.dp, if (drawerOpen) HudColors.Gold else HudColors.Cyan, CircleShape)
                .clickable(onClick = onToggleFloatingDrawer)
                .testTag("nav_center_m_drawer"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.mantu_logo),
                contentDescription = strings.drawerTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Arc3DNavSlot(Icons.Rounded.Call, strings.actionCall, false, "nav_call", Modifier.weight(1f)) {
            onOpenCall()
        }
        Arc3DNavSlot(Icons.Rounded.Settings, strings.navSettings, !drawerOpen && activeTab == MantuTab.SETTINGS, "nav_settings", Modifier.weight(1f)) {
            onSelectTab(MantuTab.SETTINGS)
        }
    }
}

@Composable
private fun Arc3DNavSlot(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Hud3DSurface(
        shape = HudSmallChamfer,
        gold = selected,
        borderWidth = 2.dp,
        onClick = onClick,
        modifier = modifier
            .height(50.dp)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) HudColors.Gold else HudColors.Cyan,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                color = if (selected) HudColors.Gold else HudColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private suspend fun decodeScaledBitmap(
    context: Context,
    uri: Uri,
    maxSidePx: Int = 1280
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return@runCatching null

        var sampleSize = 1
        while (origW / (sampleSize * 2) >= maxSidePx || origH / (sampleSize * 2) >= maxSidePx) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }.getOrNull()
}
