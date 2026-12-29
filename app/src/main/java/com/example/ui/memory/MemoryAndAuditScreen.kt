package com.example.ui.memory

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.i18n.MantuStrings
import com.example.data.local.AppFolder
import com.example.data.local.AssistantPreferences
import com.example.ui.drawer.FolderCustomizeDialog
import com.example.ui.drawer.vectorForIconKey
import com.example.ui.hud.Hud3DSurface
import com.example.ui.hud.HudChamferShape
import com.example.ui.hud.HudColors
import com.example.ui.hud.HudSmallChamfer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.parseHexColorOrDefault
import com.example.viewmodel.MantuAssistantViewModel

/**
 * Settings & Launcher Customization Studio for MANTU LUNCHER.
 * - Full App Language Switcher (English, ಕನ್ನಡ, Hindi, Tamil, Telugu)
 * - Global App Icon Size & Shape Studio + Direct Floating Drawer Per-App Customizer
 * - Custom Folders Manager (Create, Edit Icon/Color/Size/Name, Delete)
 * - Developer MANTESHA D Showcase & Replay Guide
 */
@Composable
fun MemoryAndAuditScreen(
    prefs: AssistantPreferences,
    strings: MantuStrings,
    viewModel: MantuAssistantViewModel,
    isDefaultHomeApp: Boolean,
    onRequestDefaultHomeApp: () -> Unit,
    onOpenDrawer: () -> Unit
) {
    var nameDraft by remember(prefs.userName) { mutableStateOf(prefs.userName) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<AppFolder?>(null) }

    val languages = remember {
        listOf(
            "ENGLISH" to "English",
            "KANNADA" to "ಕನ್ನಡ",
            "HINDI" to "हिन्दी",
            "TAMIL" to "தமிழ்",
            "TELUGU" to "తెలుగు"
        )
    }
    val translatorTargets = remember { listOf("", "English", "Kannada", "Hindi", "Tamil", "Telugu") }
    val iconShapes = remember { listOf("SHARP", "CIRCLE", "ROUNDED", "SQUARE") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Screen Header
        Text(
            text = strings.settingsHeader,
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp,
            color = HudColors.Cyan,
            letterSpacing = 1.sp
        )

        // 0. SYSTEM DEFAULT HOME APP LAUNCHER SETTING
        Hud3DSurface(
            shape = HudChamferShape,
            gold = !isDefaultHomeApp,
            borderWidth = 2.2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isDefaultHomeApp) Icons.Rounded.CheckCircle else Icons.Rounded.Home,
                            contentDescription = null,
                            tint = if (isDefaultHomeApp) HudColors.Green else HudColors.Gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.defaultHomeTitle,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = if (isDefaultHomeApp) HudColors.Green else HudColors.Gold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDefaultHomeApp) HudColors.Green.copy(alpha = 0.18f) else HudColors.Gold.copy(alpha = 0.18f))
                            .border(
                                width = 1.2.dp,
                                color = if (isDefaultHomeApp) HudColors.Green else HudColors.Gold,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isDefaultHomeApp) strings.defaultHomeActive else strings.defaultHomeNotSet,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            color = if (isDefaultHomeApp) HudColors.Green else HudColors.Gold
                        )
                    }
                }

                Text(
                    text = strings.defaultHomeDesc,
                    fontSize = 11.5.sp,
                    color = HudColors.TextMuted,
                    lineHeight = 16.sp
                )

                Hud3DSurface(
                    shape = HudSmallChamfer,
                    gold = !isDefaultHomeApp,
                    borderWidth = 2.dp,
                    onClick = onRequestDefaultHomeApp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_set_default_home_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = if (isDefaultHomeApp) HudColors.Cyan else HudColors.Gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isDefaultHomeApp) strings.changeDefaultHomeBtn else strings.setDefaultHomeBtn,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = if (isDefaultHomeApp) HudColors.Cyan else HudColors.Gold
                        )
                    }
                }
            }
        }

        // 1. APP LANGUAGE & TRANSLATOR MODE (Updates entire app UI immediately!)
        Hud3DSurface(
            shape = HudChamferShape,
            gold = true,
            borderWidth = 2.2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(18.dp))
                    Text(strings.languageTitle, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = HudColors.Gold)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    languages.forEach { (code, label) ->
                        SelectableHud3DChip(
                            label = label,
                            selected = prefs.languageMode.equals(code, ignoreCase = true),
                            testTag = "lang_chip_${code.lowercase()}"
                        ) { viewModel.setLanguageMode(code) }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Translate, contentDescription = null, tint = HudColors.Cyan, modifier = Modifier.size(16.dp))
                    Text(strings.translatorTitle, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = HudColors.Cyan)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    translatorTargets.forEach { target ->
                        val label = if (target.isBlank()) "OFF" else "-> $target"
                        SelectableHud3DChip(label = label, selected = prefs.translatorTarget == target) {
                            viewModel.setTranslatorTarget(target)
                        }
                    }
                }
            }
        }

        // 2. LAUNCHER APP ICON, SIZE, SHAPE & PER-APP CUSTOMIZER
        Hud3DSurface(
            shape = HudChamferShape,
            gold = false,
            borderWidth = 2.2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = HudColors.Cyan, modifier = Modifier.size(18.dp))
                    Text(strings.launcherCustomizeTitle, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = HudColors.Cyan)
                }

                // Default App Icon Size Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.globalIconSize, fontSize = 12.sp, color = HudColors.TextPrimary)
                    Text(
                        text = "${prefs.globalIconSizeDp.toInt()} dp",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = HudColors.Gold
                    )
                }
                Slider(
                    value = prefs.globalIconSizeDp,
                    onValueChange = { viewModel.setGlobalIconSize(it) },
                    valueRange = 38f..68f,
                    colors = SliderDefaults.colors(
                        thumbColor = HudColors.Gold,
                        activeTrackColor = HudColors.Cyan,
                        inactiveTrackColor = HudColors.CyanBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_icon_size_slider")
                )

                // Global Icon Shape Selector
                Text(strings.globalIconShape, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = HudColors.CyanSoft)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    iconShapes.forEach { shapeKey ->
                        SelectableHud3DChip(
                            label = shapeKey,
                            selected = prefs.globalIconShape.equals(shapeKey, ignoreCase = true)
                        ) { viewModel.setGlobalIconShape(shapeKey) }
                    }
                }

                // Open Floating Drawer to Customize Individual App Icons, Names & Sizes
                Hud3DSurface(
                    shape = HudSmallChamfer,
                    gold = true,
                    borderWidth = 2.dp,
                    onClick = onOpenDrawer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_drawer_customize")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Apps, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${strings.customizeAppTitle} (${prefs.appCustomizations.size}) → ${strings.drawerTitle}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = HudColors.Gold
                        )
                    }
                }
            }
        }

        // 3. CUSTOM FOLDERS STUDIO
        Hud3DSurface(
            shape = HudChamferShape,
            gold = false,
            borderWidth = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${strings.foldersHeader} (${prefs.folders.size})",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = HudColors.Gold
                        )
                    }
                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = true,
                        borderWidth = 1.8.dp,
                        onClick = { showCreateFolder = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(14.dp))
                            Text(strings.newFolderBtn, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = HudColors.Gold)
                        }
                    }
                }

                if (prefs.folders.isEmpty()) {
                    Text(strings.emptyFoldersHint, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = HudColors.TextMuted)
                } else {
                    prefs.folders.forEach { folder ->
                        val accent = parseHexColorOrDefault(folder.colorHex, HudColors.Cyan)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x66062238))
                                .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .clickable { editingFolder = folder }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(vectorForIconKey(folder.iconKey), contentDescription = folder.name, tint = accent, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(folder.name, fontFamily = SpaceGroteskFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = HudColors.TextPrimary)
                                    Text("${folder.packageNames.size} ${strings.actionApps}", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = accent)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = { editingFolder = folder }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = strings.editFolderTitle, tint = HudColors.Gold, modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = { viewModel.deleteFolder(folder.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = strings.deleteBtn, tint = HudColors.Danger, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. USER PROFILE DISPLAY NAME
        Hud3DSurface(
            shape = HudChamferShape,
            gold = false,
            borderWidth = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = HudColors.Cyan, modifier = Modifier.size(17.dp))
                    Text(strings.profileNameTitle, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, color = HudColors.Cyan)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        placeholder = { Text(strings.profileNameTitle, color = HudColors.TextMuted) },
                        singleLine = true,
                        shape = HudSmallChamfer,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HudColors.Cyan,
                            unfocusedBorderColor = HudColors.CyanBorder,
                            focusedTextColor = HudColors.TextPrimary,
                            unfocusedTextColor = HudColors.TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = true,
                        borderWidth = 2.dp,
                        onClick = { viewModel.setUserName(nameDraft) }
                    ) {
                        Text(
                            text = strings.saveBtn,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = HudColors.Gold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }
                }
            }
        }

        // 5. DEVELOPER MANTESHA D SHOWCASE CARD + REPLAY GUIDE
        Hud3DSurface(
            shape = HudChamferShape,
            gold = true,
            borderWidth = 2.2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.appTitle,
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = HudColors.TextPrimary
                        )
                        Text(
                            text = strings.developedBy,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = HudColors.Gold
                        )
                    }
                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = false,
                        borderWidth = 1.8.dp,
                        onClick = { viewModel.replayInstructions() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.HelpOutline, contentDescription = strings.replayGuideBtn, tint = HudColors.Cyan, modifier = Modifier.size(15.dp))
                            Text(strings.replayGuideBtn, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = HudColors.Cyan)
                        }
                    }
                }
                Image(
                    painter = painterResource(id = R.drawable.dev_mantesha),
                    contentDescription = strings.developedBy,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(2.dp, HudColors.CyanBorder, RoundedCornerShape(10.dp))
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }

    if (showCreateFolder) {
        FolderCustomizeDialog(
            existing = null,
            strings = strings,
            onSave = { name, iconKey, colorHex, sizeScale ->
                showCreateFolder = false
                viewModel.createFolder(name, iconKey, colorHex, sizeScale)
            },
            onDelete = null,
            onDismiss = { showCreateFolder = false }
        )
    }

    editingFolder?.let { folder ->
        FolderCustomizeDialog(
            existing = folder,
            strings = strings,
            onSave = { name, iconKey, colorHex, sizeScale ->
                editingFolder = null
                viewModel.updateFolder(
                    folder.copy(
                        name = name,
                        iconKey = iconKey,
                        colorHex = colorHex,
                        sizeScale = sizeScale
                    )
                )
            },
            onDelete = {
                editingFolder = null
                viewModel.deleteFolder(folder.id)
            },
            onDismiss = { editingFolder = null }
        )
    }
}

@Composable
private fun SelectableHud3DChip(
    label: String,
    selected: Boolean,
    testTag: String = "",
    onClick: () -> Unit
) {
    Hud3DSurface(
        shape = HudSmallChamfer,
        gold = selected,
        borderWidth = 2.dp,
        onClick = onClick,
        modifier = if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (selected) HudColors.Gold else HudColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
        )
    }
}
