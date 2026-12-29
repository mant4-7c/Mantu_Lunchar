package com.example.ui.drawer

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.MantuStrings
import com.example.data.local.AppCustomization
import com.example.data.local.AppFolder
import com.example.data.model.InstalledAppInfo
import com.example.ui.hud.Hud3DSurface
import com.example.ui.hud.HudChamferShape
import com.example.ui.hud.HudColors
import com.example.ui.hud.HudSmallChamfer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.parseHexColorOrDefault

val CustomIconCatalog: List<Pair<String, ImageVector>> = listOf(
    "FOLDER" to Icons.Rounded.Folder,
    "STAR" to Icons.Rounded.Star,
    "BOLT" to Icons.Rounded.Bolt,
    "ROCKET" to Icons.Rounded.RocketLaunch,
    "CHAT" to Icons.Rounded.Chat,
    "CAMERA" to Icons.Rounded.CameraAlt,
    "MUSIC" to Icons.Rounded.MusicNote,
    "GAME" to Icons.Rounded.SportsEsports,
    "WORK" to Icons.Rounded.Work,
    "HEART" to Icons.Rounded.Favorite,
    "SHIELD" to Icons.Rounded.Shield,
    "MAP" to Icons.Rounded.Map
)

val CustomColorSwatches: List<String> = listOf(
    "#20F0FF", // Neon Cyan
    "#FFCF56", // Glowing Gold
    "#34F5A8", // Emerald Neon
    "#FF5E9C", // Neon Pink
    "#8A7BFF", // Electric Violet
    "#FF7B47"  // Solar Coral
)

fun vectorForIconKey(key: String): ImageVector =
    CustomIconCatalog.firstOrNull { it.first.equals(key, ignoreCase = true) }?.second ?: Icons.Rounded.Folder

fun maskShapeForSetting(shapeKey: String): Shape = when (shapeKey.uppercase()) {
    "CIRCLE" -> CircleShape
    "ROUNDED" -> RoundedCornerShape(14.dp)
    "SQUARE" -> RoundedCornerShape(4.dp)
    else -> CutCornerShape(10.dp)
}

/**
 * Renders either the user's customized app icon (Gallery image or glowing vector emblem)
 * or the real Android app icon, scaled by globalIconSizeDp * custom.sizeScale.
 */
@Composable
fun CustomizedAppIconView(
    app: InstalledAppInfo,
    custom: AppCustomization?,
    globalSizeDp: Float,
    shapeKey: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = remember(shapeKey) { maskShapeForSetting(shapeKey) }
    val sizeDp = (globalSizeDp * (custom?.sizeScale ?: 1f)).coerceIn(30f, 78f).dp
    val accent = remember(custom?.accentHex) { parseHexColorOrDefault(custom?.accentHex ?: "#20F0FF", HudColors.Cyan) }

    val galleryBitmap = remember(custom?.customIconUri) {
        val uriStr = custom?.customIconUri.orEmpty()
        if (uriStr.isBlank()) null else runCatching {
            val uri = Uri.parse(uriStr)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
        }.getOrNull()
    }

    when {
        custom?.customIconKey == "GALLERY" && galleryBitmap != null -> {
            Image(
                bitmap = galleryBitmap.asImageBitmap(),
                contentDescription = custom.customName.ifBlank { app.label },
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .size(sizeDp)
                    .clip(shape)
                    .border(2.dp, accent, shape)
            )
        }
        !custom?.customIconKey.isNullOrBlank() && custom?.customIconKey != "GALLERY" -> {
            Box(
                modifier = modifier
                    .size(sizeDp)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.35f), Color(0xCC061626))))
                    .border(2.dp, accent, shape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = vectorForIconKey(custom!!.customIconKey),
                    contentDescription = custom.customName.ifBlank { app.label },
                    tint = accent,
                    modifier = Modifier.size(sizeDp * 0.56f)
                )
            }
        }
        else -> {
            DrawableAppIcon(
                drawable = app.icon,
                label = custom?.customName?.ifBlank { app.label } ?: app.label,
                shape = shape,
                modifier = modifier
                    .size(sizeDp)
                    .border(1.5.dp, accent.copy(alpha = 0.65f), shape)
            )
        }
    }
}

/**
 * Floating Animated Translucent Sci-Fi App Drawer inspired by user's sci-fi launcher reference screens:
 * - Animated spring slide-in + scale-in floating glass overlay above the dimmed Home screen
 * - Left glowing vertical rail (ALL, COMMS, UTILITY, MEDIA, SYSTEM + Custom Folders)
 * - Right floating chamfered app matrix with per-app Edit (Customize Icon, Size, Name, Color & Folders)
 *   and Folder Customization (Rename, Icon, Color, Size, Delete).
 */
@Composable
fun FloatingAnimatedDrawer(
    visible: Boolean,
    apps: List<InstalledAppInfo>,
    folders: List<AppFolder>,
    customizations: Map<String, AppCustomization>,
    favoritePackages: Set<String>,
    hiddenPackages: Set<String>,
    globalIconSizeDp: Float,
    globalIconShape: String,
    strings: MantuStrings,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onSaveAppCustom: (AppCustomization) -> Unit,
    onResetAppCustom: (String) -> Unit,
    onCreateFolder: (name: String, iconKey: String, colorHex: String, sizeScale: Float) -> Unit,
    onUpdateFolder: (AppFolder) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onToggleAppInFolder: (folderId: String, packageName: String) -> Unit,
    onDismiss: () -> Unit
) {
    if (visible) {
        BackHandler { onDismiss() }
    }

    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("ALL") }
    var editingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<AppFolder?>(null) }

    val filtered = remember(apps, folders, customizations, favoritePackages, hiddenPackages, query, activeFilter) {
        val list = apps.filter { app ->
            val customName = customizations[app.packageName]?.customName.orEmpty()
            val searchPool = "${app.label} $customName ${app.packageName}".lowercase()
            val matchesQuery = query.isBlank() || searchPool.contains(query.lowercase())
            val isHidden = app.packageName in hiddenPackages
            val matchesFilter = when {
                activeFilter == "HIDDEN" -> isHidden
                isHidden -> false
                activeFilter == "FAVORITES" -> app.packageName in favoritePackages
                activeFilter.startsWith("FOLDER:") -> {
                    val fid = activeFilter.removePrefix("FOLDER:")
                    folders.firstOrNull { it.id == fid }?.packageNames?.contains(app.packageName) == true
                }
                activeFilter == "COMMS" -> listOf("whatsapp", "mail", "gmail", "messag", "phone", "dial", "contact", "browser", "chat", "insta", "face", "sms").any { searchPool.contains(it) }
                activeFilter == "UTILITY" -> listOf("map", "calc", "clock", "drive", "file", "note", "calendar", "keep", "doc").any { searchPool.contains(it) }
                activeFilter == "MEDIA" -> listOf("cam", "photo", "gallery", "music", "youtube", "video", "spotify", "audio", "play").any { searchPool.contains(it) }
                activeFilter == "SYSTEM" -> listOf("setting", "system", "android", "store", "google", "mantu").any { searchPool.contains(it) }
                else -> true
            }
            matchesQuery && matchesFilter
        }
        if (activeFilter == "ALL") {
            list.sortedWith(
                compareByDescending<InstalledAppInfo> { it.packageName in favoritePackages }
                    .thenBy { (customizations[it.packageName]?.customName?.ifBlank { it.label } ?: it.label).lowercase() }
            )
        } else {
            list
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(
            initialScale = 0.88f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        ) + slideInHorizontally(initialOffsetX = { -it / 5 }),
        exit = fadeOut() + scaleOut(targetScale = 0.9f) + slideOutHorizontally(targetOffsetX = { -it / 5 })
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB8020A14))
                .clickable(onClick = onDismiss)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            // Floating Translucent Sci-Fi Window (clicks inside don't dismiss)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.86f)
                    .clickable(enabled = false) {}
                    .shadow(20.dp, HudChamferShape, ambientColor = HudColors.Cyan, spotColor = HudColors.Gold)
                    .clip(HudChamferShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xEB09253B), Color(0xEB051829), Color(0xF0041220))
                        )
                    )
                    .border(2.4.dp, HudColors.CyanBorder, HudChamferShape)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // LEFT VERTICAL SCI-FI SIDE RAIL (Like the attached reference screenshots!)
                Column(
                    modifier = Modifier
                        .width(66.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    RailCategoryTile(Icons.Rounded.Apps, strings.catAll, activeFilter == "ALL", HudColors.Cyan, "drawer_cat_all") { activeFilter = "ALL" }
                    RailCategoryTile(Icons.Rounded.Star, strings.catFavorites, activeFilter == "FAVORITES", HudColors.Gold, "drawer_cat_favs") { activeFilter = "FAVORITES" }
                    RailCategoryTile(Icons.Rounded.VisibilityOff, strings.catHidden, activeFilter == "HIDDEN", Color(0xFFFF7B7B), "drawer_cat_hidden") { activeFilter = "HIDDEN" }
                    RailCategoryTile(Icons.Rounded.Forum, strings.catComms, activeFilter == "COMMS", HudColors.Cyan, "drawer_cat_comms") { activeFilter = "COMMS" }
                    RailCategoryTile(Icons.Rounded.Build, strings.catUtility, activeFilter == "UTILITY", HudColors.Cyan, "drawer_cat_utility") { activeFilter = "UTILITY" }
                    RailCategoryTile(Icons.Rounded.PlayCircle, strings.catMedia, activeFilter == "MEDIA", HudColors.Cyan, "drawer_cat_media") { activeFilter = "MEDIA" }
                    RailCategoryTile(Icons.Rounded.Settings, strings.catSystem, activeFilter == "SYSTEM", HudColors.Cyan, "drawer_cat_system") { activeFilter = "SYSTEM" }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Custom Folders directly in the floating rail!
                    folders.forEach { folder ->
                        val key = "FOLDER:${folder.id}"
                        val folderColor = parseHexColorOrDefault(folder.colorHex, HudColors.Gold)
                        RailCategoryTile(
                            icon = vectorForIconKey(folder.iconKey),
                            label = folder.name,
                            selected = activeFilter == key,
                            accent = folderColor
                        ) { activeFilter = key }
                    }

                    RailCategoryTile(
                        icon = Icons.Rounded.CreateNewFolder,
                        label = "+",
                        selected = false,
                        accent = HudColors.Gold
                    ) { showCreateFolder = true }
                }

                // RIGHT FLOATING HOLOGRAPHIC MATRIX PANEL
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Floating Panel Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.drawerTitle,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = HudColors.Cyan
                            )
                            val activeFolderObj = if (activeFilter.startsWith("FOLDER:")) {
                                folders.firstOrNull { it.id == activeFilter.removePrefix("FOLDER:") }
                            } else null
                            val headerTitle = when {
                                activeFilter == "FAVORITES" -> "${strings.catFavorites} (${filtered.size})"
                                activeFilter == "HIDDEN" -> "${strings.catHidden} (${filtered.size})"
                                activeFolderObj != null -> "${activeFolderObj.name} (${filtered.size})"
                                else -> "${strings.actionApps} (${filtered.size})"
                            }
                            Text(
                                text = headerTitle,
                                fontFamily = SpaceGroteskFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = HudColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (activeFilter.startsWith("FOLDER:")) {
                                val f = folders.firstOrNull { it.id == activeFilter.removePrefix("FOLDER:") }
                                if (f != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(HudColors.CardGoldBg)
                                            .border(1.8.dp, HudColors.Gold, CircleShape)
                                            .clickable { editingFolder = f },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = strings.editFolderTitle, tint = HudColors.Gold, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x9907263D))
                                    .border(2.dp, HudColors.Cyan, CircleShape)
                                    .clickable(onClick = onDismiss)
                                    .testTag("close_drawer_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.closeBtn, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // Floating Search Input
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(strings.drawerSearchHint, color = HudColors.TextMuted, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = HudColors.Cyan) },
                        singleLine = true,
                        shape = HudSmallChamfer,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HudColors.Cyan,
                            unfocusedBorderColor = HudColors.CyanBorder,
                            focusedTextColor = HudColors.TextPrimary,
                            unfocusedTextColor = HudColors.TextPrimary,
                            focusedContainerColor = Color(0x88062036),
                            unfocusedContainerColor = Color(0x66041728)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_drawer_search_input")
                    )

                    // App Tiles Grid with Per-App Customize Icon/Size/Name button
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (activeFilter) {
                                    "FAVORITES" -> strings.favoriteAppsEmptyHint
                                    "HIDDEN" -> strings.hiddenAppsEmptyHint
                                    else -> strings.emptyFoldersHint
                                },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = HudColors.TextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 82.dp),
                            contentPadding = PaddingValues(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(filtered, key = { it.packageName }) { app ->
                                val custom = customizations[app.packageName]
                                val isFav = app.packageName in favoritePackages
                                val isHidden = app.packageName in hiddenPackages
                                val shownName = custom?.customName?.ifBlank { app.label } ?: app.label
                                Hud3DSurface(
                                    shape = HudChamferShape,
                                    gold = isFav || custom != null,
                                    borderWidth = 1.9.dp,
                                    onClick = { onLaunchApp(app) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(6.dp)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            CustomizedAppIconView(
                                                app = app,
                                                custom = custom,
                                                globalSizeDp = globalIconSizeDp,
                                                shapeKey = globalIconShape
                                            )
                                            Text(
                                                text = shownName,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = HudColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        // Top-Left: 1-Tap Favorite Star (or Unhide Eye inside Hidden tab)
                                        IconButton(
                                            onClick = {
                                                if (activeFilter == "HIDDEN") {
                                                    onToggleHidden(app.packageName)
                                                } else {
                                                    onToggleFavorite(app.packageName)
                                                }
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .size(22.dp)
                                        ) {
                                            if (activeFilter == "HIDDEN") {
                                                Icon(
                                                    imageVector = Icons.Rounded.Visibility,
                                                    contentDescription = strings.unhideAppLabel,
                                                    tint = HudColors.Green,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                    contentDescription = strings.favoriteAppLabel,
                                                    tint = if (isFav) HudColors.Gold else HudColors.TextMuted,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        // Top-Right: 1-Tap Customize App (Icon / Size / Name / Favorite / Hide / Folder)
                                        IconButton(
                                            onClick = { editingApp = app },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(22.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = strings.customizeAppTitle,
                                                tint = if (isHidden) Color(0xFFFF7B7B) else HudColors.Gold,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Per-App Customization Dialog (Name + Favorite + Hide + Icon + Gallery Photo + Size + Color + Folders)
    editingApp?.let { app ->
        AppCustomizeDialog(
            app = app,
            existing = customizations[app.packageName],
            isFavorite = app.packageName in favoritePackages,
            isHidden = app.packageName in hiddenPackages,
            folders = folders,
            strings = strings,
            onToggleFavorite = { onToggleFavorite(app.packageName) },
            onToggleHidden = { onToggleHidden(app.packageName) },
            onSave = { updated ->
                onSaveAppCustom(updated)
                editingApp = null
            },
            onReset = {
                onResetAppCustom(app.packageName)
                editingApp = null
            },
            onToggleFolder = { folderId -> onToggleAppInFolder(folderId, app.packageName) },
            onDismiss = { editingApp = null }
        )
    }

    // Create Folder Dialog
    if (showCreateFolder) {
        FolderCustomizeDialog(
            existing = null,
            strings = strings,
            onSave = { name, iconKey, colorHex, sizeScale ->
                onCreateFolder(name, iconKey, colorHex, sizeScale)
                showCreateFolder = false
            },
            onDelete = null,
            onDismiss = { showCreateFolder = false }
        )
    }

    // Edit Existing Folder Dialog
    editingFolder?.let { f ->
        FolderCustomizeDialog(
            existing = f,
            strings = strings,
            onSave = { name, iconKey, colorHex, sizeScale ->
                onUpdateFolder(f.copy(name = name, iconKey = iconKey, colorHex = colorHex, sizeScale = sizeScale))
                editingFolder = null
            },
            onDelete = {
                if (activeFilter == "FOLDER:${f.id}") activeFilter = "ALL"
                onDeleteFolder(f.id)
                editingFolder = null
            },
            onDismiss = { editingFolder = null }
        )
    }
}

@Composable
private fun RailCategoryTile(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String = "",
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
            .clip(HudSmallChamfer)
            .background(if (selected) accent.copy(alpha = 0.25f) else Color(0x88061C30))
            .border(
                width = if (selected) 2.2.dp else 1.4.dp,
                color = if (selected) accent else accent.copy(alpha = 0.55f),
                shape = HudSmallChamfer
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) accent else HudColors.TextPrimary, modifier = Modifier.size(20.dp))
        Text(
            text = label.uppercase(),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 7.5.sp,
            color = if (selected) accent else HudColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Full Per-App Customizer: Rename app, pick custom icon or Gallery photo, pick size (Small/Normal/Large/XL),
 * pick glow color, and assign app to custom folders!
 */
@Composable
fun AppCustomizeDialog(
    app: InstalledAppInfo,
    existing: AppCustomization?,
    isFavorite: Boolean = false,
    isHidden: Boolean = false,
    folders: List<AppFolder>,
    strings: MantuStrings,
    onToggleFavorite: () -> Unit = {},
    onToggleHidden: () -> Unit = {},
    onSave: (AppCustomization) -> Unit,
    onReset: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameDraft by remember(app.packageName) { mutableStateOf(existing?.customName?.ifBlank { app.label } ?: app.label) }
    var iconKey by remember(app.packageName) { mutableStateOf(existing?.customIconKey.orEmpty()) }
    var iconUri by remember(app.packageName) { mutableStateOf(existing?.customIconUri.orEmpty()) }
    var accentHex by remember(app.packageName) { mutableStateOf(existing?.accentHex ?: "#20F0FF") }
    var sizeScale by remember(app.packageName) { mutableFloatStateOf(existing?.sizeScale ?: 1.0f) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            iconKey = "GALLERY"
            iconUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0A2036),
        title = {
            Text(
                text = "${strings.customizeAppTitle}: ${app.label}",
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = HudColors.Cyan
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick Favorite & Hide App Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = isFavorite,
                        borderWidth = 1.8.dp,
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_toggle_favorite")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = strings.favoriteAppLabel,
                                tint = HudColors.Gold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = HudColors.Gold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = false,
                        borderWidth = 1.8.dp,
                        onClick = onToggleHidden,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_toggle_hidden")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = if (isHidden) strings.unhideAppLabel else strings.hideAppLabel,
                                tint = if (isHidden) HudColors.Green else Color(0xFFFF7B7B),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isHidden) strings.unhideAppLabel else strings.hideAppLabel,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (isHidden) HudColors.Green else Color(0xFFFF7B7B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text(strings.appNameLabel, color = HudColors.TextMuted, fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HudColors.Cyan,
                        unfocusedBorderColor = HudColors.CyanBorder,
                        focusedTextColor = HudColors.TextPrimary,
                        unfocusedTextColor = HudColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Icon Size Selector (Small / Normal / Large / XL)
                Text(strings.iconSizeLabel, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = HudColors.Gold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        strings.sizeSmall to 0.8f,
                        strings.sizeNormal to 1.0f,
                        strings.sizeLarge to 1.2f,
                        strings.sizeXL to 1.38f
                    ).forEach { (label, scale) ->
                        val sel = kotlin.math.abs(sizeScale - scale) < 0.05f
                        Hud3DSurface(
                            shape = HudSmallChamfer,
                            gold = sel,
                            borderWidth = 1.6.dp,
                            onClick = { sizeScale = scale },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = if (sel) HudColors.Gold else HudColors.TextPrimary, modifier = Modifier.padding(vertical = 7.dp))
                        }
                    }
                }

                // Glow Accent Color Picker
                Text(strings.iconColorLabel, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = HudColors.Cyan)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomColorSwatches.forEach { hex ->
                        val c = parseHexColorOrDefault(hex, HudColors.Cyan)
                        val sel = accentHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (sel) 3.dp else 1.dp, if (sel) Color.White else Color.Transparent, CircleShape)
                                .clickable { accentHex = hex }
                        )
                    }
                }

                // Choose Built-in Icon OR Gallery Photo OR Original
                Text(strings.iconStyleLabel, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = HudColors.Gold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = iconKey == "GALLERY",
                        borderWidth = 1.6.dp,
                        onClick = {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = HudColors.Cyan, modifier = Modifier.size(14.dp))
                            Text(strings.pickGalleryIcon, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = HudColors.TextPrimary)
                        }
                    }
                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = iconKey.isBlank(),
                        borderWidth = 1.6.dp,
                        onClick = {
                            iconKey = ""
                            iconUri = ""
                        }
                    ) {
                        Text(strings.resetOriginalIcon, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = HudColors.TextPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CustomIconCatalog.forEach { (key, vec) ->
                        val sel = iconKey == key
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(HudSmallChamfer)
                                .background(if (sel) HudColors.CardGoldTop else Color(0x66062238))
                                .border(if (sel) 2.dp else 1.2.dp, if (sel) HudColors.Gold else HudColors.CyanBorder, HudSmallChamfer)
                                .clickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(vec, contentDescription = key, tint = if (sel) HudColors.Gold else HudColors.Cyan, modifier = Modifier.size(19.dp))
                        }
                    }
                }

                // Assign App into Custom Folders
                if (folders.isNotEmpty()) {
                    Text(strings.assignToFolders, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = HudColors.Cyan)
                    folders.forEach { folder ->
                        val inside = app.packageName in folder.packageNames
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(HudSmallChamfer)
                                .background(if (inside) HudColors.CardGoldBg else Color(0x55061F34))
                                .border(1.4.dp, if (inside) HudColors.Gold else HudColors.CyanBorder, HudSmallChamfer)
                                .clickable { onToggleFolder(folder.id) }
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(folder.name, fontSize = 12.sp, color = HudColors.TextPrimary)
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = if (inside) HudColors.Green else HudColors.TextMuted, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    AppCustomization(
                        packageName = app.packageName,
                        customName = nameDraft.trim(),
                        customIconKey = iconKey,
                        customIconUri = iconUri,
                        accentHex = accentHex,
                        sizeScale = sizeScale
                    )
                )
            }) {
                Text(strings.saveBtn, color = HudColors.Gold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (existing != null) {
                    TextButton(onClick = onReset) {
                        Text(strings.resetOriginalIcon, color = HudColors.Danger, fontSize = 11.sp)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(strings.cancelBtn, color = HudColors.TextMuted)
                }
            }
        }
    )
}

/**
 * Full Custom Folder Creator & Editor: Customize Folder Name, Icon, Glow Color, and Size!
 */
@Composable
fun FolderCustomizeDialog(
    existing: AppFolder?,
    strings: MantuStrings,
    onSave: (name: String, iconKey: String, colorHex: String, sizeScale: Float) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var iconKey by remember(existing?.id) { mutableStateOf(existing?.iconKey ?: "FOLDER") }
    var colorHex by remember(existing?.id) { mutableStateOf(existing?.colorHex ?: "#20F0FF") }
    var sizeScale by remember(existing?.id) { mutableFloatStateOf(existing?.sizeScale ?: 1.0f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0A2036),
        title = {
            Text(
                text = if (existing == null) strings.createFolderTitle else strings.editFolderTitle,
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                color = HudColors.Gold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(strings.folderNameHint, color = HudColors.TextMuted, fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HudColors.Gold,
                        unfocusedBorderColor = HudColors.CyanBorder,
                        focusedTextColor = HudColors.TextPrimary,
                        unfocusedTextColor = HudColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(strings.iconStyleLabel, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = HudColors.Cyan)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CustomIconCatalog.forEach { (key, vec) ->
                        val sel = iconKey == key
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(HudSmallChamfer)
                                .background(if (sel) HudColors.CardGoldTop else Color(0x66062238))
                                .border(if (sel) 2.dp else 1.2.dp, if (sel) HudColors.Gold else HudColors.CyanBorder, HudSmallChamfer)
                                .clickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(vec, contentDescription = key, tint = if (sel) HudColors.Gold else HudColors.Cyan, modifier = Modifier.size(19.dp))
                        }
                    }
                }

                Text(strings.iconColorLabel, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = HudColors.Gold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomColorSwatches.forEach { hex ->
                        val c = parseHexColorOrDefault(hex, HudColors.Cyan)
                        val sel = colorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (sel) 3.dp else 1.dp, if (sel) Color.White else Color.Transparent, CircleShape)
                                .clickable { colorHex = hex }
                        )
                    }
                }

                Text(strings.iconSizeLabel, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = HudColors.Cyan)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        strings.sizeSmall to 0.85f,
                        strings.sizeNormal to 1.0f,
                        strings.sizeLarge to 1.22f
                    ).forEach { (label, scale) ->
                        val sel = kotlin.math.abs(sizeScale - scale) < 0.05f
                        Hud3DSurface(
                            shape = HudSmallChamfer,
                            gold = sel,
                            borderWidth = 1.6.dp,
                            onClick = { sizeScale = scale },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = if (sel) HudColors.Gold else HudColors.TextPrimary, modifier = Modifier.padding(vertical = 7.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val clean = name.trim()
                if (clean.isNotBlank()) onSave(clean, iconKey, colorHex, sizeScale)
            }) {
                Text(if (existing == null) strings.createBtn else strings.saveBtn, color = HudColors.Gold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(strings.deleteBtn, color = HudColors.Danger)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(strings.cancelBtn, color = HudColors.TextMuted)
                }
            }
        }
    )
}
