package com.example.ui.hud

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.MantuStrings
import com.example.data.local.AppCustomization
import com.example.data.model.InstalledAppInfo
import com.example.ui.drawer.CustomizedAppIconView
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SciFiChakraFamily
import com.example.ui.theme.SpaceGroteskFamily

private enum class HudAppsFilter {
    ALL,
    FAVORITES,
    HIDDEN
}

/**
 * In-HUD Small App Icons Viewport occupying the exact same glowing chamfered window frame
 * as InbuiltLiveMapView. Displays all installed apps as compact 5-column small app icons
 * with inline All / Favorites / Hidden tabs, quick search, and 1-tap or long-press Favorite & Hide controls.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HudAppsGridViewport(
    apps: List<InstalledAppInfo>,
    customizations: Map<String, AppCustomization>,
    favoritePackages: Set<String>,
    hiddenPackages: Set<String>,
    globalIconShape: String,
    strings: MantuStrings,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf(HudAppsFilter.ALL) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var manageMode by remember { mutableStateOf(false) }
    var actionTargetApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val allVisibleCount = remember(apps, hiddenPackages) {
        apps.count { it.packageName !in hiddenPackages }
    }
    val favoritesCount = remember(apps, favoritePackages, hiddenPackages) {
        apps.count { it.packageName in favoritePackages && it.packageName !in hiddenPackages }
    }
    val hiddenCount = remember(apps, hiddenPackages) {
        apps.count { it.packageName in hiddenPackages }
    }

    val displayedApps = remember(apps, customizations, favoritePackages, hiddenPackages, activeFilter, searchQuery) {
        val base = when (activeFilter) {
            HudAppsFilter.ALL -> apps
                .filter { it.packageName !in hiddenPackages }
                .sortedWith(
                    compareByDescending<InstalledAppInfo> { it.packageName in favoritePackages }
                        .thenBy { (customizations[it.packageName]?.customName?.ifBlank { it.label } ?: it.label).lowercase() }
                )
            HudAppsFilter.FAVORITES -> apps
                .filter { it.packageName in favoritePackages && it.packageName !in hiddenPackages }
            HudAppsFilter.HIDDEN -> apps
                .filter { it.packageName in hiddenPackages }
        }
        if (searchQuery.isBlank()) {
            base
        } else {
            val q = searchQuery.trim().lowercase()
            base.filter { app ->
                val customName = customizations[app.packageName]?.customName.orEmpty()
                app.label.lowercase().contains(q) || customName.lowercase().contains(q) || app.packageName.lowercase().contains(q)
            }
        }
    }

    Box(
        modifier = modifier
            .clip(HudChamferShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF071D31), Color(0xFF04111E), Color(0xFF06182A))
                )
            )
            .border(
                width = 2.2.dp,
                color = if (manageMode) HudColors.GoldBorder else HudColors.CyanBorder,
                shape = HudChamferShape
            )
            .testTag("hud_all_apps_viewport")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Top Viewport Controls: ALL / FAVS / HIDDEN + Search + Manage Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudAppsFilterChip(
                        label = "${strings.catAll} ($allVisibleCount)",
                        selected = activeFilter == HudAppsFilter.ALL,
                        accent = HudColors.Cyan,
                        testTag = "hud_apps_filter_all"
                    ) { activeFilter = HudAppsFilter.ALL }

                    HudAppsFilterChip(
                        label = "★ ${strings.catFavorites} ($favoritesCount)",
                        selected = activeFilter == HudAppsFilter.FAVORITES,
                        accent = HudColors.Gold,
                        testTag = "hud_apps_filter_favs"
                    ) { activeFilter = HudAppsFilter.FAVORITES }

                    HudAppsFilterChip(
                        label = "${strings.catHidden} ($hiddenCount)",
                        selected = activeFilter == HudAppsFilter.HIDDEN,
                        accent = Color(0xFFFF7B7B),
                        testTag = "hud_apps_filter_hidden"
                    ) { activeFilter = HudAppsFilter.HIDDEN }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (searchOpen) HudColors.Cyan.copy(alpha = 0.25f) else Color(0x99051A2B))
                            .border(1.4.dp, HudColors.CyanBorder, RoundedCornerShape(8.dp))
                            .clickable {
                                searchOpen = !searchOpen
                                if (!searchOpen) searchQuery = ""
                            }
                            .testTag("hud_apps_search_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = strings.drawerSearchHint,
                            tint = HudColors.Cyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (manageMode) HudColors.CardGoldTop else Color(0x99051A2B))
                            .border(1.4.dp, if (manageMode) HudColors.Gold else HudColors.GoldBorder, RoundedCornerShape(8.dp))
                            .clickable { manageMode = !manageMode }
                            .testTag("hud_apps_manage_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (manageMode) Icons.Rounded.Check else Icons.Rounded.Tune,
                            contentDescription = strings.manageAppsBtn,
                            tint = HudColors.Gold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Optional Inline Compact Search Bar
            if (searchOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xAA041422))
                        .border(1.3.dp, HudColors.CyanBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = HudColors.Cyan, modifier = Modifier.size(14.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = strings.drawerSearchHint,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = HudColors.TextMuted
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = HudColors.TextPrimary
                            ),
                            cursorBrush = SolidColor(HudColors.Cyan),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hud_apps_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeBtn,
                            tint = HudColors.TextMuted,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }
            }

            // Compact 5-Column Small App Icons Grid
            if (displayedApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (activeFilter) {
                            HudAppsFilter.FAVORITES -> strings.favoriteAppsEmptyHint
                            HudAppsFilter.HIDDEN -> strings.hiddenAppsEmptyHint
                            HudAppsFilter.ALL -> strings.drawerSearchHint
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = HudColors.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("hud_small_apps_grid")
                ) {
                    items(displayedApps, key = { it.packageName }) { app ->
                        val custom = customizations[app.packageName]
                        val displayName = custom?.customName?.ifBlank { app.label } ?: app.label
                        val isFav = app.packageName in favoritePackages
                        val isHidden = app.packageName in hiddenPackages

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isHidden -> Color(0x5529101A)
                                        isFav -> Color(0x4429210B)
                                        else -> Color(0x4408233A)
                                    }
                                )
                                .border(
                                    width = if (isFav || isHidden) 1.2.dp else 0.8.dp,
                                    color = when {
                                        isHidden -> Color(0xAAFF7B7B)
                                        isFav -> HudColors.GoldBorder
                                        else -> HudColors.CyanBorder.copy(alpha = 0.45f)
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (manageMode) {
                                            actionTargetApp = app
                                        } else {
                                            onLaunchApp(app)
                                        }
                                    },
                                    onLongClick = { actionTargetApp = app }
                                )
                                .padding(horizontal = 3.dp, vertical = 5.dp)
                                .testTag("hud_small_app_${app.packageName}")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                CustomizedAppIconView(
                                    app = app,
                                    custom = custom?.copy(sizeScale = 1f),
                                    globalSizeDp = 34f,
                                    shapeKey = globalIconShape
                                )
                                Text(
                                    text = displayName,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 7.5.sp,
                                    color = HudColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }

                            // Tiny Gold Star indicator when favorited or clickable in Manage mode
                            if (isFav || manageMode) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC04111E))
                                        .clickable { onToggleFavorite(app.packageName) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = strings.favoriteAppLabel,
                                        tint = if (isFav) HudColors.Gold else HudColors.TextMuted,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }

                            // Quick Hide/Unhide badge in Manage mode or Hidden tab
                            if (manageMode || activeFilter == HudAppsFilter.HIDDEN) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC04111E))
                                        .clickable { onToggleHidden(app.packageName) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        contentDescription = if (isHidden) strings.unhideAppLabel else strings.hideAppLabel,
                                        tint = if (isHidden) HudColors.Green else Color(0xFFFF7B7B),
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Long-press / Manage Quick Actions Dialog for any small app icon
    actionTargetApp?.let { app ->
        val isFav = app.packageName in favoritePackages
        val isHidden = app.packageName in hiddenPackages
        val displayName = customizations[app.packageName]?.customName?.ifBlank { app.label } ?: app.label

        AlertDialog(
            onDismissRequest = { actionTargetApp = null },
            containerColor = Color(0xFF0A2036),
            title = {
                Text(
                    text = displayName,
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = HudColors.Cyan
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = false,
                        borderWidth = 1.8.dp,
                        onClick = {
                            actionTargetApp = null
                            onLaunchApp(app)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = HudColors.Cyan, modifier = Modifier.size(18.dp))
                            Text(strings.actionApps, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = HudColors.TextPrimary)
                        }
                    }

                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = isFav,
                        borderWidth = 1.8.dp,
                        onClick = {
                            onToggleFavorite(app.packageName)
                            actionTargetApp = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = null,
                                tint = HudColors.Gold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isFav) strings.removeFromFavorites else strings.addToFavorites,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = HudColors.Gold
                            )
                        }
                    }

                    Hud3DSurface(
                        shape = HudSmallChamfer,
                        gold = false,
                        borderWidth = 1.8.dp,
                        onClick = {
                            onToggleHidden(app.packageName)
                            actionTargetApp = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = if (isHidden) HudColors.Green else Color(0xFFFF7B7B),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isHidden) strings.unhideAppLabel else strings.hideAppLabel,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (isHidden) HudColors.Green else Color(0xFFFF7B7B)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTargetApp = null }) {
                    Text(strings.closeBtn, color = HudColors.TextMuted)
                }
            }
        )
    }
}

@Composable
private fun HudAppsFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.24f) else Color(0x77051828))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else accent.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontFamily = SciFiChakraFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = if (selected) accent else HudColors.TextPrimary,
            maxLines = 1
        )
    }
}
