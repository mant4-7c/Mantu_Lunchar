package com.example.ui.hud

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.i18n.MantuStrings
import com.example.data.local.AssistantPreferences
import com.example.data.model.InstalledAppInfo
import com.example.hardware.VoiceUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SciFiChakraFamily
import com.example.ui.theme.SciFiOrbitronFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.viewmodel.HudSubMode
import com.example.viewmodel.MantuUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean, Bright 3D Sci-Fi Home Screen for MANTU LUNCHER (Developed by MANTESHA D).
 * - Sticky pinned Sci-Fi Orbitron "MANTU LUNCHER" header that stays visible while scrolling up/down
 * - Large bold Sci-Fi Orbitron digital Time & Date hero display
 * - Unified In-HUD Viewport switching smoothly between Core HUD, Live Map, and Active App Portal
 * - Front page cleaned of Custom Folders, Apps, Live Map, and Customization buttons
 */
@Composable
fun MantuNeuralHudScreen(
    uiState: MantuUiState,
    prefs: AssistantPreferences,
    strings: MantuStrings,
    voiceState: VoiceUiState,
    installedApps: List<InstalledAppInfo>,
    onOpenDrawer: () -> Unit,
    onSelectHudSubMode: (HudSubMode) -> Unit,
    onSelectCoreMode: (String) -> Unit,
    onToggleTorch: () -> Unit,
    onToggleLanguageQuick: () -> Unit,
    onOpenPhoneDialer: () -> Unit,
    onRequestDefaultHomeApp: () -> Unit,
    onOpenDeveloperCard: () -> Unit,
    onTriggerVoiceMic: () -> Unit,
    onSubmitQuickCommand: (String) -> Unit,
    onDismissInHudResponse: () -> Unit,
    onRefreshWeather: (Double?, Double?, String?) -> Unit,
    onSelectMapStyle: (String) -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onToggleFavoriteApp: (String) -> Unit,
    onToggleHiddenApp: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onCloseActiveAppPortal: () -> Unit
) {
    var showQuickPromptDialog by remember { mutableStateOf(false) }
    var quickInput by remember { mutableStateOf("") }

    // Live ticking clock & date
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val clockLocale = remember(prefs.languageMode) {
        if (prefs.languageMode.equals("KANNADA", ignoreCase = true)) Locale("kn", "IN") else Locale.ENGLISH
    }
    val hourMinuteText = remember(nowMs) { SimpleDateFormat("hh:mm", Locale.ENGLISH).format(Date(nowMs)) }
    val amPmText = remember(nowMs) { SimpleDateFormat("a", Locale.ENGLISH).format(Date(nowMs)).uppercase() }
    val secondsText = remember(nowMs) { SimpleDateFormat("ss", Locale.ENGLISH).format(Date(nowMs)) }
    val dayNumberText = remember(nowMs) { SimpleDateFormat("dd", Locale.ENGLISH).format(Date(nowMs)) }
    val dayNameText = remember(nowMs, clockLocale) { SimpleDateFormat("EEE", clockLocale).format(Date(nowMs)).uppercase() }
    val monthYearText = remember(nowMs, clockLocale) { SimpleDateFormat("MMM yyyy", clockLocale).format(Date(nowMs)).uppercase() }

    val isKannada = prefs.languageMode.equals("KANNADA", ignoreCase = true)
    val scrollState = rememberScrollState()
    val scrolledGlowAlpha by animateFloatAsState(
        targetValue = if (scrollState.value > 8) 1f else 0.35f,
        animationSpec = tween(220),
        label = "header_scroll_glow"
    )

    // Root Column keeps the Sci-Fi MANTU LUNCHER Header PINNED at the top while the page scrolls up & down!
    Column(modifier = Modifier.fillMaxSize()) {
        // 1. PINNED STICKY SCI-FI HEADER (Always visible when scrolling up & down!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xF504101D),
                            Color(0xE807192C).copy(alpha = 0.72f + 0.25f * scrolledGlowAlpha)
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("sticky_mantu_header")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HudCircle3DButton(
                    icon = Icons.Rounded.Menu,
                    desc = strings.drawerTitle,
                    goldRing = true,
                    testTag = "hud_menu_button",
                    onClick = onOpenDrawer
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                ) {
                    // Futuristic Sci-Fi Orbitron Title
                    Text(
                        text = strings.appTitle,
                        style = TextStyle(
                            fontFamily = SciFiOrbitronFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (isKannada) 17.sp else 16.5.sp,
                            letterSpacing = if (isKannada) 1.sp else 2.2.sp,
                            brush = Brush.horizontalGradient(
                                listOf(HudColors.Cyan, Color.White, HudColors.Gold)
                            )
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(HudColors.CardGoldBg)
                            .border(1.4.dp, HudColors.GoldBorder, RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenDeveloperCard)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("hud_developer_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.dev_mantesha),
                            contentDescription = strings.developedBy,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .border(1.dp, HudColors.Cyan, CircleShape)
                        )
                        Text(
                            text = strings.developedBy,
                            fontFamily = SciFiChakraFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = HudColors.Gold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = isKannada,
                        borderWidth = 2.dp,
                        onClick = onToggleLanguageQuick,
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("hud_lang_toggle")
                    ) {
                        Text(
                            text = if (isKannada) "ಕನ್ನಡ" else "EN",
                            fontFamily = SciFiChakraFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (isKannada) HudColors.Gold else HudColors.Cyan,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }

                    HudCircle3DButton(
                        icon = Icons.Rounded.Call,
                        desc = strings.actionCall,
                        goldRing = false,
                        iconTint = HudColors.Green,
                        testTag = "hud_top_call_button",
                        onClick = onOpenPhoneDialer
                    )
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            // Reactive Neon Scroll Accent Line under Pinned Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                HudColors.Cyan.copy(alpha = scrolledGlowAlpha),
                                HudColors.Gold.copy(alpha = scrolledGlowAlpha),
                                HudColors.Cyan.copy(alpha = scrolledGlowAlpha),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // 2. SCROLLABLE HUD CONTENT BELOW PINNED HEADER
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LARGE SCI-FI ORBITRON DIGITAL TIME & DATE HERO DISPLAY
            Hud3DSurface(
                shape = HudChamferShape,
                gold = false,
                borderWidth = 2.2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = hourMinuteText,
                            fontFamily = SciFiOrbitronFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 36.sp,
                            color = HudColors.TextPrimary,
                            letterSpacing = 1.5.sp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = amPmText,
                                fontFamily = SciFiOrbitronFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = HudColors.Gold
                            )
                            Text(
                                text = ":$secondsText",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = HudColors.Cyan
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.8.dp)
                            .height(44.dp)
                            .background(HudColors.CyanBorder)
                    )

                    Column(horizontalAlignment = Alignment.End) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = dayNumberText,
                                fontFamily = SciFiOrbitronFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 26.sp,
                                color = HudColors.Gold
                            )
                            Text(
                                text = dayNameText,
                                fontFamily = SciFiChakraFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = HudColors.Cyan,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        Text(
                            text = monthYearText,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = HudColors.TextPrimary
                        )
                    }
                }
            }

            // IN-HUD LIVE VOICE / SEARCH ANSWER CARD
            if (uiState.inHudResponseVisible) {
                Hud3DSurface(
                    shape = HudChamferShape,
                    gold = true,
                    borderWidth = 2.2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${if (isKannada) "ಮಾಂತು AI" else "MANTU AI"} • ${uiState.inHudQuery}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = HudColors.Gold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissInHudResponse,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.closeBtn, tint = HudColors.Cyan, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = uiState.inHudResponse,
                            fontSize = 12.5.sp,
                            color = HudColors.TextPrimary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // COMPACT VIEWPORT SWITCHER (Home HUD | All Apps Small Icons | Live Map | Active App Portal)
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(24.dp))
                    .background(HudColors.CardBg)
                    .border(2.dp, HudColors.CyanBorder, RoundedCornerShape(24.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ViewportTabPill(
                    label = strings.hudModeLabel,
                    selected = uiState.hudSubMode == HudSubMode.NEURAL_HUD,
                    testTag = "toggle_home_hud"
                ) { onSelectHudSubMode(HudSubMode.NEURAL_HUD) }

                ViewportTabPill(
                    label = strings.allAppsViewportLabel,
                    selected = uiState.hudSubMode == HudSubMode.APPS_GRID,
                    testTag = "toggle_all_apps_viewport"
                ) { onSelectHudSubMode(HudSubMode.APPS_GRID) }

                ViewportTabPill(
                    label = strings.liveMapLabel,
                    selected = uiState.hudSubMode == HudSubMode.LIVE_MAP,
                    testTag = "toggle_live_map"
                ) { onSelectHudSubMode(HudSubMode.LIVE_MAP) }

                uiState.activeLaunchedApp?.let { activeApp ->
                    val customName = prefs.appCustomizations[activeApp.packageName]?.customName?.ifBlank { activeApp.label } ?: activeApp.label
                    ViewportTabPill(
                        label = "⚡ ${customName.take(12).uppercase()}",
                        selected = uiState.hudSubMode == HudSubMode.ACTIVE_APP,
                        testTag = "toggle_active_app"
                    ) { onSelectHudSubMode(HudSubMode.ACTIVE_APP) }
                }
            }

            // UNIFIED ANIMATED HERO VIEWPORT: CORE HUD / ALL APPS MATRIX / LIVE MAP / ACTIVE APP PORTAL
            AnimatedContent(
                targetState = uiState.hudSubMode,
                transitionSpec = {
                    (fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = tween(240)))
                        .togetherWith(fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)))
                },
                label = "hud_viewport_switch"
            ) { mode ->
                when (mode) {
                    HudSubMode.NEURAL_HUD -> {
                        HudTopBento(
                            uiState = uiState,
                            coreMode = prefs.coreMode,
                            strings = strings,
                            activePulse = voiceState.listening || uiState.aiBusy,
                            onSelectCoreMode = onSelectCoreMode,
                            onCenterLogoTap = onOpenDrawer,
                            onRefreshWeather = { onRefreshWeather(null, null, null) }
                        )
                    }

                    HudSubMode.APPS_GRID -> {
                        HudAppsGridViewport(
                            apps = installedApps,
                            customizations = prefs.appCustomizations,
                            favoritePackages = prefs.favoritePackages,
                            hiddenPackages = prefs.hiddenPackages,
                            globalIconShape = prefs.globalIconShape,
                            strings = strings,
                            onLaunchApp = onLaunchApp,
                            onToggleFavorite = onToggleFavoriteApp,
                            onToggleHidden = onToggleHiddenApp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(276.dp)
                        )
                    }

                    HudSubMode.LIVE_MAP -> {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MapPresetChip("BENGALURU") { onRefreshWeather(12.9716, 77.5946, "Bengaluru, India") }
                                MapPresetChip("DELHI") { onRefreshWeather(28.6139, 77.2090, "New Delhi, India") }
                                MapPresetChip("MUMBAI") { onRefreshWeather(19.0760, 72.8777, "Mumbai, India") }
                                MapPresetChip("GPS") { onRefreshWeather(null, null, null) }
                            }
                            InbuiltLiveMapView(
                                cityLabel = uiState.weather.cityLabel,
                                latitude = uiState.weather.latitude,
                                longitude = uiState.weather.longitude,
                                mapStyle = uiState.mapStyle,
                                onSelectMapStyle = onSelectMapStyle,
                                onRecenterGps = { onRefreshWeather(null, null, null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(256.dp)
                            )
                        }
                    }

                    HudSubMode.ACTIVE_APP -> {
                        val activeApp = uiState.activeLaunchedApp
                        if (activeApp != null) {
                            ActiveAppHudPortalView(
                                app = activeApp,
                                custom = prefs.appCustomizations[activeApp.packageName],
                                globalIconShape = prefs.globalIconShape,
                                launching = uiState.activeAppLaunching,
                                isKannada = isKannada,
                                strings = strings,
                                onRelaunch = { onLaunchApp(activeApp) },
                                onOpenAppInfo = { onOpenAppInfo(activeApp.packageName) },
                                onClosePortal = onCloseActiveAppPortal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(262.dp)
                            )
                        } else {
                            HudTopBento(
                                uiState = uiState,
                                coreMode = prefs.coreMode,
                                strings = strings,
                                activePulse = voiceState.listening || uiState.aiBusy,
                                onSelectCoreMode = onSelectCoreMode,
                                onCenterLogoTap = onOpenDrawer,
                                onRefreshWeather = { onRefreshWeather(null, null, null) }
                            )
                        }
                    }
                }
            }

            // MIDDLE ROW: 3D GLOBE + LOCATION + CLEAN QUICK CONTROLS (Call & Torch only — Folder/Apps removed!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WireframeGlobeCanvas(
                    modifier = Modifier
                        .weight(0.76f)
                        .fillMaxSize()
                        .clickable {
                            onSelectHudSubMode(
                                if (uiState.hudSubMode == HudSubMode.NEURAL_HUD) HudSubMode.LIVE_MAP else HudSubMode.NEURAL_HUD
                            )
                        }
                )

                Hud3DSurface(
                    shape = HudChamferShape,
                    gold = false,
                    borderWidth = 2.dp,
                    onClick = { onRefreshWeather(null, null, null) },
                    modifier = Modifier
                        .weight(1.10f)
                        .fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = HudColors.Cyan, modifier = Modifier.size(12.dp))
                            Text(strings.locationTitle, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = HudColors.Cyan)
                        }
                        Text(
                            text = uiState.weather.cityLabel,
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = HudColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = String.format("%.4f° N\n%.4f° E", uiState.weather.latitude, uiState.weather.longitude),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.sp,
                            color = HudColors.TextMuted,
                            lineHeight = 11.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(13.dp))
                            Text(
                                text = "${uiState.weather.temperatureC.toInt()}°C • ${uiState.weather.conditionLabel}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = HudColors.CyanSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Hud3DSurface(
                    shape = HudChamferShape,
                    gold = true,
                    borderWidth = 2.2.dp,
                    modifier = Modifier
                        .weight(1.42f)
                        .fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.quickControls,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            color = HudColors.Gold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            QuickControl3DCircle(
                                icon = Icons.Rounded.Call,
                                label = strings.actionCall,
                                active = false,
                                tintOverride = HudColors.Green,
                                testTag = "qc_call",
                                onClick = onOpenPhoneDialer
                            )
                            QuickControl3DCircle(
                                icon = if (uiState.torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                label = if (uiState.torchOn) strings.actionTorchOn else strings.actionTorch,
                                active = uiState.torchOn,
                                testTag = "qc_torch",
                                onClick = onToggleTorch
                            )
                            QuickControl3DCircle(
                                icon = Icons.Rounded.Home,
                                label = strings.actionHomeDefault,
                                active = uiState.isDefaultHomeApp,
                                tintOverride = if (uiState.isDefaultHomeApp) HudColors.Green else HudColors.Gold,
                                testTag = "qc_default_home",
                                onClick = onRequestDefaultHomeApp
                            )
                        }
                        Spacer(modifier = Modifier.height(1.dp))
                    }
                }
            }

            // SIGNATURE 3D VOICE WAVEFORM + COMMAND BAR + RAISED GLOWING MIC BUTTON
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                contentAlignment = Alignment.Center
            ) {
                Hud3DSurface(
                    shape = HudChamferShape,
                    gold = voiceState.listening,
                    borderWidth = 2.2.dp,
                    onClick = { showQuickPromptDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoiceWaveformCanvas(
                            active = voiceState.listening || uiState.aiBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                        )
                        Spacer(modifier = Modifier.width(60.dp))
                        Column(modifier = Modifier.weight(1.15f)) {
                            Text(
                                text = if (voiceState.listening) strings.voiceListening else strings.voiceTapOrSay,
                                fontFamily = SciFiChakraFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = if (voiceState.listening) HudColors.Gold else HudColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = voiceState.lastTranscript.ifBlank { strings.voiceHint },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.5.sp,
                                color = HudColors.CyanSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(12.dp, CircleShape, ambientColor = HudColors.Cyan, spotColor = HudColors.Gold)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                if (voiceState.listening) {
                                    listOf(HudColors.Gold, Color(0xFF6B4707))
                                } else {
                                    listOf(Color(0xFF196885), Color(0xFF061E30))
                                }
                            )
                        )
                        .border(
                            width = 2.6.dp,
                            color = if (voiceState.listening) HudColors.Gold else HudColors.Cyan,
                            shape = CircleShape
                        )
                        .clickable(onClick = onTriggerVoiceMic)
                        .testTag("hud_mic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = strings.voiceTapOrSay,
                        tint = if (voiceState.listening) Color.Black else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    // Localized In-App Ask / Command Dialog
    if (showQuickPromptDialog) {
        AlertDialog(
            onDismissRequest = { showQuickPromptDialog = false },
            containerColor = Color(0xFF0A2036),
            title = {
                Text(strings.searchDialogTitle, fontFamily = SciFiOrbitronFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = HudColors.Cyan)
            },
            text = {
                OutlinedTextField(
                    value = quickInput,
                    onValueChange = { quickInput = it },
                    placeholder = { Text(strings.searchDialogHint, color = HudColors.TextMuted, fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HudColors.Cyan,
                        unfocusedBorderColor = HudColors.CyanBorder,
                        focusedTextColor = HudColors.TextPrimary,
                        unfocusedTextColor = HudColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cmd = quickInput.trim()
                        showQuickPromptDialog = false
                        quickInput = ""
                        if (cmd.isNotBlank()) onSubmitQuickCommand(cmd)
                    }
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.searchRunBtn, color = HudColors.Gold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickPromptDialog = false }) {
                    Text(strings.cancelBtn, color = HudColors.TextMuted)
                }
            }
        )
    }
}

@Composable
private fun ViewportTabPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) HudColors.CardGoldTop else Color.Transparent)
            .border(
                width = if (selected) 1.6.dp else 0.dp,
                color = if (selected) HudColors.GoldBorder else Color.Transparent,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontFamily = SciFiChakraFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            color = if (selected) HudColors.Gold else HudColors.CyanSoft,
            maxLines = 1
        )
    }
}

@Composable
private fun HudTopBento(
    uiState: MantuUiState,
    coreMode: String,
    strings: MantuStrings,
    activePulse: Boolean,
    onSelectCoreMode: (String) -> Unit,
    onCenterLogoTap: () -> Unit,
    onRefreshWeather: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // LEFT COLUMN: SYSTEM STATUS + LIVE WEATHER
        Column(
            modifier = Modifier
                .weight(1.04f)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Hud3DSurface(
                shape = HudChamferShape,
                gold = false,
                borderWidth = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.42f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.systemStatus, fontFamily = SciFiChakraFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = HudColors.Cyan, maxLines = 1)
                    StatusMetricRow("CPU", "${uiState.telemetry.cpuPercent}%", HudColors.TextPrimary)
                    StatusMetricRow("RAM", "${uiState.telemetry.ramPercent}%", HudColors.TextPrimary)
                    StatusMetricRow(
                        "BAT",
                        "${uiState.telemetry.batteryPercent}%${if (uiState.telemetry.charging) "⚡" else ""}",
                        if (uiState.telemetry.batteryPercent < 20) HudColors.Danger else HudColors.TextPrimary
                    )
                    StatusMetricRow("NET", uiState.telemetry.networkLabel, HudColors.Green)
                }
            }

            Hud3DSurface(
                shape = HudChamferShape,
                gold = false,
                borderWidth = 2.dp,
                onClick = onRefreshWeather,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.65f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(21.dp))
                    Column {
                        Text("${uiState.weather.temperatureC.toInt()}°C", fontFamily = SciFiOrbitronFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = HudColors.TextPrimary)
                        Text(uiState.weather.conditionLabel, fontFamily = JetBrainsMonoFamily, fontSize = 8.sp, color = HudColors.CyanSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // CENTER COLUMN: 60FPS ROTATING ARC RINGS WITH USER'S UPLOADED MANTU LOGO
        Box(
            modifier = Modifier
                .weight(1.24f)
                .fillMaxSize()
                .clickable(onClick = onCenterLogoTap),
            contentAlignment = Alignment.Center
        ) {
            ArcReactorCoreCanvas(
                activePulse = activePulse,
                modifier = Modifier.fillMaxSize()
            )
        }

        // RIGHT COLUMN: 3D CORE MODE SELECTOR
        Hud3DSurface(
            shape = HudChamferShape,
            gold = true,
            borderWidth = 2.2.dp,
            modifier = Modifier
                .weight(1.04f)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(strings.coreMode, fontFamily = SciFiChakraFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = HudColors.Gold, maxLines = 1)
                CoreMode3DItem(strings.modeAssistant, strings.modeAssistantSub, coreMode == "ASSISTANT") { onSelectCoreMode("ASSISTANT") }
                CoreMode3DItem(strings.modeCompanion, strings.modeCompanionSub, coreMode == "COMPANION") { onSelectCoreMode("COMPANION") }
                CoreMode3DItem(strings.modeFocus, strings.modeFocusSub, coreMode == "FOCUS") { onSelectCoreMode("FOCUS") }
            }
        }
    }
}

@Composable
private fun StatusMetricRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 8.5.sp, color = HudColors.TextMuted)
        Text(value, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = valueColor, maxLines = 1)
    }
}

@Composable
private fun CoreMode3DItem(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Hud3DSurface(
        shape = RoundedCornerShape(8.dp),
        gold = selected,
        borderWidth = if (selected) 2.dp else 1.2.dp,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 5.dp)
        ) {
            Text(title, fontFamily = SciFiChakraFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = if (selected) HudColors.Gold else HudColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontFamily = JetBrainsMonoFamily, fontSize = 7.5.sp, color = HudColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HudCircle3DButton(
    icon: ImageVector,
    desc: String,
    goldRing: Boolean,
    testTag: String,
    iconTint: Color = HudColors.Cyan,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .shadow(8.dp, CircleShape, ambientColor = if (goldRing) HudColors.Gold else HudColors.Cyan)
            .clip(CircleShape)
            .background(Color(0xFF030C16))
            .padding(bottom = 2.dp)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(HudColors.CardBgTop, HudColors.CardBg)))
            .border(2.2.dp, if (goldRing) HudColors.GoldBorder else HudColors.CyanBorder, CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = iconTint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun QuickControl3DCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTag: String,
    tintOverride: Color? = null,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .shadow(6.dp, CircleShape, ambientColor = if (active) HudColors.Gold else HudColors.Cyan)
                .clip(CircleShape)
                .background(Color(0xFF030B14))
                .padding(bottom = 2.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        if (active) listOf(HudColors.CardGoldTop, HudColors.CardGoldBg)
                        else listOf(Color(0xFF144261), Color(0xFF082135))
                    )
                )
                .border(2.dp, if (active) HudColors.Gold else HudColors.CyanBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tintOverride ?: if (active) HudColors.Gold else HudColors.Cyan,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            fontFamily = SciFiChakraFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = if (active) HudColors.Gold else HudColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MapPresetChip(label: String, onClick: () -> Unit) {
    Hud3DSurface(
        shape = HudSmallChamfer,
        gold = false,
        borderWidth = 1.8.dp,
        onClick = onClick
    ) {
        Text(
            text = label,
            fontFamily = SciFiChakraFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            color = HudColors.CyanSoft,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}
