package com.example.ui.drawer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.LocalizedStrings
import com.example.data.local.AppFolder
import com.example.data.model.InstalledAppInfo
import com.example.ui.hud.Hud3DSurface
import com.example.ui.hud.HudChamferShape
import com.example.ui.hud.HudColors
import com.example.ui.hud.HudSmallChamfer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily

fun iconMaskShape(iconShape: String): Shape = when (iconShape) {
    "CIRCLE" -> CircleShape
    "SHARP" -> CutCornerShape(9.dp)
    "ROUNDED" -> RoundedCornerShape(12.dp)
    else -> RoundedCornerShape(16.dp)
}

@Composable
fun DrawableAppIcon(
    drawable: Drawable?,
    label: String,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(drawable) {
        drawable?.let { d ->
            if (d is BitmapDrawable && d.bitmap != null) {
                d.bitmap
            } else {
                val w = d.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(128) ?: 96
                val h = d.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(128) ?: 96
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                d.setBounds(0, 0, canvas.width, canvas.height)
                d.draw(canvas)
                bmp
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = label,
            modifier = modifier.clip(shape)
        )
    } else {
        Surface(
            shape = shape,
            color = Color(0x5520F0FF),
            modifier = modifier
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Apps, contentDescription = label, tint = HudColors.Cyan)
            }
        }
    }
}

/**
 * Upgraded Bright 3D Holographic App Drawer + Custom Folder Creator for MANTU LUNCHER.
 * Features raised 3D app tiles, thick 2.dp neon borders, instant app search,
 * custom folder creation/deletion, and 1-tap folder assignment for any installed app.
 */
@Composable
fun AppDrawerSheet(
    apps: List<InstalledAppInfo>,
    folders: List<AppFolder>,
    iconShape: String,
    strings: LocalizedStrings,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onToggleAppInFolder: (folderId: String, packageName: String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("ALL") } // ALL, COMMS, UTILITY, MEDIA, SYSTEM, or folder:<id>
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var assigningApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val categories = remember { listOf("ALL", "COMMS", "UTILITY", "MEDIA", "SYSTEM") }

    val filtered = remember(apps, folders, query, activeFilter) {
        apps.filter { app ->
            val low = "${app.label} ${app.packageName}".lowercase()
            val matchesQuery = query.isBlank() || low.contains(query, ignoreCase = true)
            val matchesFilter = when {
                activeFilter.startsWith("FOLDER:") -> {
                    val folderId = activeFilter.removePrefix("FOLDER:")
                    val folder = folders.firstOrNull { it.id == folderId }
                    folder != null && app.packageName in folder.packageNames
                }
                activeFilter == "COMMS" -> listOf("whatsapp", "mail", "gmail", "messag", "phone", "dial", "contact", "chrome", "browser", "chat", "insta", "face", "sms").any { low.contains(it) }
                activeFilter == "UTILITY" -> listOf("map", "calc", "clock", "drive", "file", "note", "calendar", "keep", "doc").any { low.contains(it) }
                activeFilter == "MEDIA" -> listOf("cam", "photo", "gallery", "music", "youtube", "video", "spotify", "audio", "play").any { low.contains(it) }
                activeFilter == "SYSTEM" -> listOf("setting", "system", "android", "store", "google", "mantu").any { low.contains(it) }
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }
    val shape = remember(iconShape) { iconMaskShape(iconShape) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(HudColors.DeepBgTop, HudColors.DeepBgMid, HudColors.DeepBgBottom)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Luminous 3D Drawer Header
            Hud3DSurface(
                shape = HudChamferShape,
                gold = false,
                borderWidth = 2.2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MANTU LUNCHER // 3D APP MATRIX",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = HudColors.Cyan
                        )
                        Text(
                            text = "${strings.appDrawer} (${filtered.size})",
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            color = HudColors.TextPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Hud3DSurface(
                            shape = HudSmallChamfer,
                            gold = true,
                            borderWidth = 2.dp,
                            onClick = { showCreateFolderDialog = true },
                            modifier = Modifier.testTag("drawer_new_folder_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Create Folder", tint = HudColors.Gold, modifier = Modifier.size(16.dp))
                                Text("+ Folder", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = HudColors.Gold)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0x88072338))
                                .border(2.dp, HudColors.Cyan, CircleShape)
                                .clickable(onClick = onDismiss)
                                .testTag("close_drawer_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close App Drawer", tint = Color.White)
                        }
                    }
                }
            }

            // Thick-Bordered Glowing Search Field (searches device apps only — never opens Chrome!)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search installed apps...", color = HudColors.TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = HudColors.Cyan) },
                singleLine = true,
                shape = HudSmallChamfer,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HudColors.Cyan,
                    unfocusedBorderColor = HudColors.CyanBorder,
                    focusedTextColor = HudColors.TextPrimary,
                    unfocusedTextColor = HudColors.TextPrimary,
                    cursorColor = HudColors.Cyan,
                    focusedContainerColor = HudColors.CardBgTop,
                    unfocusedContainerColor = HudColors.CardBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_drawer_search_input")
            )

            // Custom Folders Row (if any created)
            if (folders.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    folders.forEach { folder ->
                        val filterKey = "FOLDER:${folder.id}"
                        val selected = activeFilter == filterKey
                        Hud3DSurface(
                            shape = HudSmallChamfer,
                            gold = selected,
                            borderWidth = 2.dp,
                            onClick = { activeFilter = if (selected) "ALL" else filterKey }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = folder.name, tint = HudColors.Gold, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "${folder.name} (${folder.packageNames.size})",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (selected) HudColors.Gold else HudColors.TextPrimary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete Folder",
                                    tint = HudColors.Danger,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable {
                                            if (selected) activeFilter = "ALL"
                                            onDeleteFolder(folder.id)
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // 3D Category Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    val selected = activeFilter == cat
                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = selected,
                        borderWidth = 2.dp,
                        onClick = { activeFilter = cat }
                    ) {
                        Text(
                            text = cat,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (selected) HudColors.Gold else HudColors.CyanSoft,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // 3D App Grid
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (activeFilter.startsWith("FOLDER:")) "EMPTY FOLDER — TAP FOLDER ICON ON ANY APP TO ADD" else "NO MATCHING APPS FOUND",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = HudColors.TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 90.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        Hud3DSurface(
                            shape = HudChamferShape,
                            gold = false,
                            borderWidth = 2.dp,
                            onClick = { onLaunchApp(app) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    DrawableAppIcon(
                                        drawable = app.icon,
                                        label = app.label,
                                        shape = shape,
                                        modifier = Modifier.size(46.dp)
                                    )
                                    Text(
                                        text = app.label.uppercase(),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = HudColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                IconButton(
                                    onClick = { assigningApp = app },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = "Add ${app.label} to Folder",
                                        tint = HudColors.Gold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Folder Dialog
    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = Color(0xFF0A2036),
            title = {
                Text("Create Custom Folder", fontFamily = SpaceGroteskFamily, fontWeight = FontWeight.Bold, color = HudColors.Gold)
            },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = { Text("Folder name (e.g. Social, Work)...", color = HudColors.TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HudColors.Gold,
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
                        val n = newFolderName.trim()
                        showCreateFolderDialog = false
                        newFolderName = ""
                        if (n.isNotBlank()) onCreateFolder(n)
                    }
                ) {
                    Text("Create", color = HudColors.Gold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Cancel", color = HudColors.TextMuted)
                }
            }
        )
    }

    // Assign App to Custom Folder Dialog
    assigningApp?.let { app ->
        AlertDialog(
            onDismissRequest = { assigningApp = null },
            containerColor = Color(0xFF0A2036),
            title = {
                Text("Add '${app.label}' to Folder", fontFamily = SpaceGroteskFamily, fontWeight = FontWeight.Bold, color = HudColors.Cyan)
            },
            text = {
                if (folders.isEmpty()) {
                    Text("No folders created yet. Tap '+ New Folder' below to create your first folder!", fontSize = 12.sp, color = HudColors.TextMuted)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        folders.forEach { folder ->
                            val inside = app.packageName in folder.packageNames
                            Hud3DSurface(
                                shape = HudSmallChamfer,
                                gold = inside,
                                borderWidth = 1.8.dp,
                                onClick = { onToggleAppInFolder(folder.id, app.packageName) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "📁 ${folder.name}",
                                        fontFamily = SpaceGroteskFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (inside) HudColors.Gold else HudColors.TextPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (inside) HudColors.Green else HudColors.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    assigningApp = null
                    showCreateFolderDialog = true
                }) {
                    Text("+ New Folder", color = HudColors.Gold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { assigningApp = null }) {
                    Text("Done", color = HudColors.Cyan)
                }
            }
        )
    }
}
