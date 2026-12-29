package com.example.data.model

import android.graphics.drawable.Drawable
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Creator",
    val activeLayoutId: String = "layout_mantu_scifi",
    val activeThemeId: String = "theme_mantu_scifi",
    val themeMode: String = "DARK",
    val languageCode: String = "en",
    val biometricEnabled: Boolean = false,
    val mfaEnabled: Boolean = false,
    val mfaPinHash: String? = null,
    val onboardingCompleted: Boolean = true,
    val voiceControlEnabled: Boolean = true,
    val cameraGestureEnabled: Boolean = false,
    val encryptionKeyFingerprint: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LauncherLayout(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Mantu Sci-Fi HUD",
    val templateKey: String = "MANTU_SCIFI_CYAN",
    val gridColumns: Long = 4L,
    val gridRows: Long = 6L,
    val wallpaperKey: String = "trek_oled",
    val iconScale: Double = 1.0,
    val showLabels: Boolean = true,
    val items: List<Map<String, Any>> = emptyList(),
    val gestureMappings: Map<String, String> = defaultGestures(),
    val encryptedPrivateMeta: String = "",
    val deviceOrigin: String = "Android",
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedTiles(): List<CanvasTile> = items.mapIndexed { idx, map ->
        CanvasTile.fromMap(map, fallbackId = "tile_$idx", fallbackIndex = idx)
    }
}

/**
 * Total Launcher-style freeform canvas object supporting normalized page coordinates (xFrac, yFrac, wFrac, hFrac),
 * multi-page placement (pageIndex 0..2), custom colors, corner radius, and tap action binding.
 */
data class CanvasTile(
    val tileId: String,
    val title: String,
    val tileType: String, // LCARS_CLOCK, LCARS_GAUGES, LCARS_PILL, WIDGET_CLOCK, WIDGET_SYSTEM, WIDGET_FOCUS, WIDGET_NOTE, WIDGET_METRICS, PLUGIN_TILE, APP_SHORTCUT, TEXT_BADGE
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = 2,
    val rowSpan: Int = 1,
    val pageIndex: Int = 0,
    val xFrac: Float = 0.04f,
    val yFrac: Float = 0.06f,
    val wFrac: Float = 0.92f,
    val hFrac: Float = 0.18f,
    val targetPackage: String = "",
    val accentHex: String = "#FF9900",
    val bgHex: String = "#14100A",
    val cornerDp: Int = 18,
    val actionKey: String = "",
    val pluginId: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "tileId" to tileId,
        "title" to title.take(40),
        "tileType" to tileType,
        "col" to col.toLong(),
        "row" to row.toLong(),
        "colSpan" to colSpan.coerceIn(1, 4).toLong(),
        "rowSpan" to rowSpan.coerceIn(1, 3).toLong(),
        "pageIndex" to pageIndex.coerceIn(0, 2).toLong(),
        "xFrac" to xFrac.coerceIn(0.0f, 0.85f).toDouble(),
        "yFrac" to yFrac.coerceIn(0.0f, 0.88f).toDouble(),
        "wFrac" to wFrac.coerceIn(0.15f, 1.0f).toDouble(),
        "hFrac" to hFrac.coerceIn(0.07f, 0.65f).toDouble(),
        "targetPackage" to targetPackage,
        "accentHex" to accentHex,
        "bgHex" to bgHex,
        "cornerDp" to cornerDp.coerceIn(0, 32).toLong(),
        "actionKey" to actionKey,
        "pluginId" to pluginId
    )

    companion object {
        fun fromMap(map: Map<String, Any>, fallbackId: String, fallbackIndex: Int = 0): CanvasTile {
            val colSpanVal = ((map["colSpan"] as? Number)?.toInt() ?: 2).coerceIn(1, 4)
            val rowSpanVal = ((map["rowSpan"] as? Number)?.toInt() ?: 1).coerceIn(1, 3)
            val colVal = (map["col"] as? Number)?.toInt() ?: 0
            val rowVal = (map["row"] as? Number)?.toInt() ?: fallbackIndex

            val defaultW = (colSpanVal / 4f).coerceIn(0.22f, 0.94f)
            val defaultH = (rowSpanVal * 0.14f).coerceIn(0.11f, 0.36f)
            val defaultX = ((colVal / 4f) + 0.03f).coerceIn(0.02f, 1f - defaultW)
            val defaultY = (0.04f + (rowVal % 5) * 0.18f).coerceIn(0.02f, 0.84f)

            return CanvasTile(
                tileId = (map["tileId"] as? String).orEmpty().ifBlank { fallbackId },
                title = (map["title"] as? String).orEmpty().ifBlank { "Object" },
                tileType = (map["tileType"] as? String).orEmpty().ifBlank { "APP_SHORTCUT" },
                col = colVal,
                row = rowVal,
                colSpan = colSpanVal,
                rowSpan = rowSpanVal,
                pageIndex = ((map["pageIndex"] as? Number)?.toInt() ?: 0).coerceIn(0, 2),
                xFrac = ((map["xFrac"] as? Number)?.toFloat() ?: defaultX).coerceIn(0f, 0.85f),
                yFrac = ((map["yFrac"] as? Number)?.toFloat() ?: defaultY).coerceIn(0f, 0.88f),
                wFrac = ((map["wFrac"] as? Number)?.toFloat() ?: defaultW).coerceIn(0.15f, 1f),
                hFrac = ((map["hFrac"] as? Number)?.toFloat() ?: defaultH).coerceIn(0.07f, 0.65f),
                targetPackage = (map["targetPackage"] as? String).orEmpty(),
                accentHex = (map["accentHex"] as? String).orEmpty().ifBlank { "#FF9900" },
                bgHex = (map["bgHex"] as? String).orEmpty().ifBlank { "#121622" },
                cornerDp = ((map["cornerDp"] as? Number)?.toInt() ?: 18).coerceIn(0, 32),
                actionKey = (map["actionKey"] as? String).orEmpty(),
                pluginId = (map["pluginId"] as? String).orEmpty()
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class LauncherThemeConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Mantu Holographic Cyan",
    val accentHex: String = "#00E5FF",
    val surfaceHex: String = "#061522",
    val cornerRadiusDp: Long = 16L,
    val glassOpacity: Double = 0.86,
    val iconShape: String = "SHARP",
    val fontScale: Double = 1.0,
    val darkSurface: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InstalledPlugin(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pluginKey: String = "",
    val name: String = "",
    val author: String = "",
    val version: String = "1.0.0",
    val category: String = "WIDGET",
    val enabled: Boolean = true,
    val configJson: String = "{}",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TelemetryEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "APP_LAUNCH",
    val label: String = "",
    val durationMs: Long = 0L,
    val severity: String = "INFO",
    val details: String = "",
    val deviceModel: String = "Android",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable? = null
)

data class LauncherTemplateSpec(
    val key: String,
    val name: String,
    val subtitle: String,
    val gridColumns: Int,
    val gridRows: Int,
    val wallpaperKey: String,
    val themeMode: String,
    val accentHex: String,
    val cornerRadiusDp: Int,
    val iconShape: String,
    val isTrekHud: Boolean = false,
    val tiles: List<CanvasTile>
)

data class PluginCatalogSpec(
    val pluginKey: String,
    val name: String,
    val author: String,
    val version: String,
    val category: String,
    val description: String,
    val defaultConfigJson: String
)

fun defaultGestures(): Map<String, String> = mapOf(
    "swipeUp" to "OPEN_DRAWER",
    "swipeDown" to "VOICE_COMMAND",
    "doubleTap" to "EDIT_MODE",
    "swipeLeft" to "NEXT_LAYOUT",
    "swipeRight" to "PREV_LAYOUT",
    "cameraWave" to "NEXT_LAYOUT",
    "cameraCover" to "VOICE_COMMAND"
)

object LauncherPresets {
    val gestureActions = listOf(
        "OPEN_DRAWER" to "Open App Drawer",
        "VOICE_COMMAND" to "Trigger Voice Control",
        "EDIT_MODE" to "Toggle Freeform Edit Mode",
        "NEXT_LAYOUT" to "Switch Theme / Layout Pack",
        "PREV_LAYOUT" to "Previous Theme / Layout Pack",
        "OPEN_STUDIO" to "Open Themes & Templates",
        "OPEN_PLUGINS" to "Open Plugin Studio",
        "OPEN_ANALYTICS" to "Open Live Metrics",
        "OPEN_VAULT" to "Open Cloud Vault & Security",
        "LOCK_VAULT" to "Lock Security Vault"
    )

    val templates: List<LauncherTemplateSpec> = listOf(
        // 0A. Flagship Mantu Sci-Fi Holographic Cyan HUD (Matches User Reference Screenshots 1 & 3)
        LauncherTemplateSpec(
            key = "MANTU_SCIFI_CYAN",
            name = "Mantu Sci-Fi HUD",
            subtitle = "Animated holographic wireframe globe, 6 glowing category dock panels (Comms, Utility, Media, System, Person, Leisure), CRON timer & curved PWR gauge.",
            gridColumns = 4,
            gridRows = 6,
            wallpaperKey = "trek_oled",
            themeMode = "DARK",
            accentHex = "#00E5FF",
            cornerRadiusDp = 14,
            iconShape = "SHARP",
            isTrekHud = false,
            tiles = listOf(
                // Page 1: Freeform Telemetry & Utility Workspace
                CanvasTile(
                    tileId = "mantu_p1_clock",
                    title = "MANTU CHRONO",
                    tileType = "WIDGET_CLOCK",
                    pageIndex = 1,
                    xFrac = 0.04f, yFrac = 0.05f, wFrac = 0.92f, hFrac = 0.21f,
                    accentHex = "#00E5FF", bgHex = "#061926", cornerDp = 14
                ),
                CanvasTile(
                    tileId = "mantu_p1_sys",
                    title = "SYSTEM TELEMETRY",
                    tileType = "WIDGET_SYSTEM",
                    pageIndex = 1,
                    xFrac = 0.04f, yFrac = 0.28f, wFrac = 0.44f, hFrac = 0.19f,
                    accentHex = "#00E5FF", bgHex = "#061926", cornerDp = 14
                ),
                CanvasTile(
                    tileId = "mantu_p1_focus",
                    title = "CRON SPRINT",
                    tileType = "WIDGET_FOCUS",
                    pageIndex = 1,
                    xFrac = 0.52f, yFrac = 0.28f, wFrac = 0.44f, hFrac = 0.19f,
                    accentHex = "#38BDF8", bgHex = "#061926", cornerDp = 14
                ),
                CanvasTile(
                    tileId = "mantu_p1_metrics",
                    title = "LIVE PERFORMANCE",
                    tileType = "WIDGET_METRICS",
                    pageIndex = 1,
                    xFrac = 0.04f, yFrac = 0.49f, wFrac = 0.92f, hFrac = 0.18f,
                    accentHex = "#00E5FF", bgHex = "#061926", cornerDp = 14,
                    actionKey = "OPEN_ANALYTICS"
                ),
                CanvasTile(
                    tileId = "mantu_p1_note",
                    title = "ENCRYPTED PAD",
                    tileType = "WIDGET_NOTE",
                    pageIndex = 1,
                    xFrac = 0.04f, yFrac = 0.69f, wFrac = 0.92f, hFrac = 0.18f,
                    accentHex = "#FF2A4B", bgHex = "#101420", cornerDp = 14,
                    actionKey = "OPEN_VAULT"
                )
            )
        ),
        // 0B. Mantu Crimson Alert Matrix (Matches User Reference Screenshot 2 Red/Cyan Tactical HUD)
        LauncherTemplateSpec(
            key = "MANTU_SCIFI_RED",
            name = "Mantu Crimson Alert",
            subtitle = "High-contrast crimson & holographic cyan tactical interface with glowing system toggle matrix, animated radar reticle & power arc.",
            gridColumns = 4,
            gridRows = 6,
            wallpaperKey = "trek_oled",
            themeMode = "DARK",
            accentHex = "#FF2A4B",
            cornerRadiusDp = 14,
            iconShape = "SHARP",
            isTrekHud = false,
            tiles = listOf(
                CanvasTile(
                    tileId = "mantu_red_clock",
                    title = "RED ALERT CHRONO",
                    tileType = "LCARS_CLOCK",
                    pageIndex = 1,
                    xFrac = 0.04f, yFrac = 0.05f, wFrac = 0.92f, hFrac = 0.21f,
                    accentHex = "#FF2A4B", bgHex = "#1A0710", cornerDp = 14
                ),
                CanvasTile(
                    tileId = "mantu_red_gauges",
                    title = "DIAGNOSTIC ARRAY",
                    tileType = "LCARS_GAUGES",
                    pageIndex = 1,
                    xFrac = 0.04f, yFrac = 0.28f, wFrac = 0.92f, hFrac = 0.24f,
                    accentHex = "#00E5FF", bgHex = "#081724", cornerDp = 14
                ),
                CanvasTile(
                    tileId = "mantu_red_metrics",
                    title = "SYSTEM PULSE",
                    tileType = "WIDGET_METRICS",
                    pageIndex = 1,
                    xFrac = 0.04f, yFrac = 0.54f, wFrac = 0.92f, hFrac = 0.20f,
                    accentHex = "#FF2A4B", bgHex = "#160912", cornerDp = 14,
                    actionKey = "OPEN_ANALYTICS"
                )
            )
        ),
        // 1. Flagship TREK Tactical HUD (Total Launcher + TREK Theme Pack Experience)
        LauncherTemplateSpec(
            key = "TREK_COMMAND",
            name = "TREK Tactical HUD",
            subtitle = "Authentic curved LCARS tactical command deck on pure OLED black with Stardate clock, warp/battery bars & quick command pills.",
            gridColumns = 4,
            gridRows = 6,
            wallpaperKey = "trek_oled",
            themeMode = "DARK",
            accentHex = "#FF9900",
            cornerRadiusDp = 22,
            iconShape = "ROUNDED",
            isTrekHud = true,
            tiles = listOf(
                // Page 0: Primary Starship Command Deck
                CanvasTile(
                    tileId = "trek_clock",
                    title = "STARDATE CHRONOMETER",
                    tileType = "LCARS_CLOCK",
                    pageIndex = 0,
                    xFrac = 0.25f, yFrac = 0.08f, wFrac = 0.72f, hFrac = 0.19f,
                    accentHex = "#FF9900", bgHex = "#120E08", cornerDp = 16
                ),
                CanvasTile(
                    tileId = "trek_gauges",
                    title = "CORE TELEMETRY",
                    tileType = "LCARS_GAUGES",
                    pageIndex = 0,
                    xFrac = 0.25f, yFrac = 0.29f, wFrac = 0.72f, hFrac = 0.22f,
                    accentHex = "#38BDF8", bgHex = "#0B111A", cornerDp = 16
                ),
                CanvasTile(
                    tileId = "trek_pill_apps",
                    title = "APP MATRIX",
                    tileType = "LCARS_PILL",
                    pageIndex = 0,
                    xFrac = 0.25f, yFrac = 0.53f, wFrac = 0.35f, hFrac = 0.10f,
                    accentHex = "#FF9900", bgHex = "#FF9900", cornerDp = 24,
                    actionKey = "OPEN_DRAWER"
                ),
                CanvasTile(
                    tileId = "trek_pill_voice",
                    title = "COMMS VOICE",
                    tileType = "LCARS_PILL",
                    pageIndex = 0,
                    xFrac = 0.62f, yFrac = 0.53f, wFrac = 0.35f, hFrac = 0.10f,
                    accentHex = "#C084FC", bgHex = "#C084FC", cornerDp = 24,
                    actionKey = "VOICE_COMMAND"
                ),
                CanvasTile(
                    tileId = "trek_pill_themes",
                    title = "THEME DECK",
                    tileType = "LCARS_PILL",
                    pageIndex = 0,
                    xFrac = 0.25f, yFrac = 0.65f, wFrac = 0.35f, hFrac = 0.10f,
                    accentHex = "#38BDF8", bgHex = "#38BDF8", cornerDp = 24,
                    actionKey = "OPEN_STUDIO"
                ),
                CanvasTile(
                    tileId = "trek_pill_vault",
                    title = "SEC VAULT",
                    tileType = "LCARS_PILL",
                    pageIndex = 0,
                    xFrac = 0.62f, yFrac = 0.65f, wFrac = 0.35f, hFrac = 0.10f,
                    accentHex = "#FFCC66", bgHex = "#FFCC66", cornerDp = 24,
                    actionKey = "OPEN_VAULT"
                ),
                CanvasTile(
                    tileId = "trek_note",
                    title = "CAPTAIN LOG (AES-256)",
                    tileType = "WIDGET_NOTE",
                    pageIndex = 0,
                    xFrac = 0.25f, yFrac = 0.77f, wFrac = 0.72f, hFrac = 0.14f,
                    accentHex = "#FF9900", bgHex = "#15120D", cornerDp = 16
                ),
                // Page 1: Tactical Analytics, Focus & Plugins
                CanvasTile(
                    tileId = "trek_p1_metrics",
                    title = "SENSOR LATENCY",
                    tileType = "WIDGET_METRICS",
                    pageIndex = 1,
                    xFrac = 0.05f, yFrac = 0.08f, wFrac = 0.90f, hFrac = 0.22f,
                    accentHex = "#38BDF8", bgHex = "#0B111A", cornerDp = 18
                ),
                CanvasTile(
                    tileId = "trek_p1_focus",
                    title = "MISSION TIMER",
                    tileType = "WIDGET_FOCUS",
                    pageIndex = 1,
                    xFrac = 0.05f, yFrac = 0.32f, wFrac = 0.90f, hFrac = 0.17f,
                    accentHex = "#FF9900", bgHex = "#14100A", cornerDp = 18
                ),
                CanvasTile(
                    tileId = "trek_p1_plugin",
                    title = "HARDWARE PULSE",
                    tileType = "PLUGIN_TILE",
                    pageIndex = 1,
                    xFrac = 0.05f, yFrac = 0.51f, wFrac = 0.44f, hFrac = 0.18f,
                    accentHex = "#C084FC", bgHex = "#130F1B", cornerDp = 18,
                    pluginId = "dev.forma.sys_monitor"
                ),
                CanvasTile(
                    tileId = "trek_p1_sys",
                    title = "POWER GRID",
                    tileType = "WIDGET_SYSTEM",
                    pageIndex = 1,
                    xFrac = 0.51f, yFrac = 0.51f, wFrac = 0.44f, hFrac = 0.18f,
                    accentHex = "#FFCC66", bgHex = "#14120B", cornerDp = 18
                )
            )
        ),
        // 2. TREK Deep Space Cyan Variant
        LauncherTemplateSpec(
            key = "TREK_DEEP_SPACE",
            name = "TREK Deep Space",
            subtitle = "Ice-cyan & cobalt bridge console with isometric star-chart blueprint and tactical HUD elbow frame.",
            gridColumns = 5,
            gridRows = 7,
            wallpaperKey = "blueprint",
            themeMode = "DARK",
            accentHex = "#06B6D4",
            cornerRadiusDp = 14,
            iconShape = "SHARP",
            isTrekHud = true,
            tiles = listOf(
                CanvasTile(
                    tileId = "ds_clock",
                    title = "DEEP SPACE CLOCK",
                    tileType = "LCARS_CLOCK",
                    pageIndex = 0,
                    xFrac = 0.25f, yFrac = 0.08f, wFrac = 0.72f, hFrac = 0.20f,
                    accentHex = "#06B6D4", bgHex = "#071622", cornerDp = 12
                ),
                CanvasTile(
                    tileId = "ds_gauges",
                    title = "HULL & MEMORY",
                    tileType = "LCARS_GAUGES",
                    pageIndex = 0,
                    xFrac = 0.25f, yFrac = 0.30f, wFrac = 0.72f, hFrac = 0.22f,
                    accentHex = "#3B82F6", bgHex = "#081424", cornerDp = 12
                ),
                CanvasTile(
                    tileId = "ds_metrics",
                    title = "LIVE TELEMETRY",
                    tileType = "WIDGET_METRICS",
                    pageIndex = 0,
                    xFrac = 0.25f, yFrac = 0.54f, wFrac = 0.72f, hFrac = 0.19f,
                    accentHex = "#10B981", bgHex = "#071B1A", cornerDp = 12
                ),
                CanvasTile(
                    tileId = "ds_apps",
                    title = "LAUNCH BAY",
                    tileType = "LCARS_PILL",
                    pageIndex = 0,
                    xFrac = 0.25f, yFrac = 0.76f, wFrac = 0.72f, hFrac = 0.10f,
                    accentHex = "#06B6D4", bgHex = "#06B6D4", cornerDp = 20,
                    actionKey = "OPEN_DRAWER"
                )
            )
        ),
        // 3. Obsidian Minimal Freeform
        LauncherTemplateSpec(
            key = "OBSIDIAN_MINIMAL",
            name = "Obsidian Minimal",
            subtitle = "Architectural brushed-titanium dark canvas with draggable Swiss clock, live pulse & vault note.",
            gridColumns = 4,
            gridRows = 6,
            wallpaperKey = "obsidian",
            themeMode = "DARK",
            accentHex = "#3B82F6",
            cornerRadiusDp = 20,
            iconShape = "SQUIRCLE",
            isTrekHud = false,
            tiles = listOf(
                CanvasTile(
                    tileId = "t_clock", title = "Swiss Clock", tileType = "WIDGET_CLOCK",
                    pageIndex = 0, xFrac = 0.04f, yFrac = 0.06f, wFrac = 0.92f, hFrac = 0.20f,
                    accentHex = "#3B82F6", bgHex = "#111827", cornerDp = 20
                ),
                CanvasTile(
                    tileId = "t_sys", title = "System Pulse", tileType = "WIDGET_SYSTEM",
                    pageIndex = 0, xFrac = 0.04f, yFrac = 0.28f, wFrac = 0.44f, hFrac = 0.17f,
                    accentHex = "#06B6D4", bgHex = "#111827", cornerDp = 20
                ),
                CanvasTile(
                    tileId = "t_focus", title = "Focus Timer", tileType = "WIDGET_FOCUS",
                    pageIndex = 0, xFrac = 0.52f, yFrac = 0.28f, wFrac = 0.44f, hFrac = 0.17f,
                    accentHex = "#3B82F6", bgHex = "#111827", cornerDp = 20
                ),
                CanvasTile(
                    tileId = "t_note", title = "Vault Note", tileType = "WIDGET_NOTE",
                    pageIndex = 0, xFrac = 0.04f, yFrac = 0.47f, wFrac = 0.92f, hFrac = 0.16f,
                    accentHex = "#6366F1", bgHex = "#111827", cornerDp = 20
                ),
                CanvasTile(
                    tileId = "t_metrics", title = "Live Spark", tileType = "WIDGET_METRICS",
                    pageIndex = 1, xFrac = 0.04f, yFrac = 0.08f, wFrac = 0.92f, hFrac = 0.22f,
                    accentHex = "#3B82F6", bgHex = "#111827", cornerDp = 20
                )
            )
        ),
        // 4. Zen Daylight
        LauncherTemplateSpec(
            key = "ZEN_DAYLIGHT",
            name = "Zen Daylight",
            subtitle = "Warm alabaster light studio with serene typography and floating frosted tiles.",
            gridColumns = 4,
            gridRows = 5,
            wallpaperKey = "zen",
            themeMode = "LIGHT",
            accentHex = "#2563EB",
            cornerRadiusDp = 24,
            iconShape = "CIRCLE",
            isTrekHud = false,
            tiles = listOf(
                CanvasTile(
                    tileId = "t_zen_clock", title = "Daylight Clock", tileType = "WIDGET_CLOCK",
                    pageIndex = 0, xFrac = 0.05f, yFrac = 0.07f, wFrac = 0.90f, hFrac = 0.20f,
                    accentHex = "#2563EB", bgHex = "#FFFFFF", cornerDp = 24
                ),
                CanvasTile(
                    tileId = "t_zen_focus", title = "Deep Focus", tileType = "WIDGET_FOCUS",
                    pageIndex = 0, xFrac = 0.05f, yFrac = 0.30f, wFrac = 0.90f, hFrac = 0.17f,
                    accentHex = "#0891B2", bgHex = "#FFFFFF", cornerDp = 24
                ),
                CanvasTile(
                    tileId = "t_zen_note", title = "Daily Intent", tileType = "WIDGET_NOTE",
                    pageIndex = 0, xFrac = 0.05f, yFrac = 0.50f, wFrac = 0.90f, hFrac = 0.16f,
                    accentHex = "#2563EB", bgHex = "#FFFFFF", cornerDp = 24
                )
            )
        ),
        // 5. Pro Blueprint
        LauncherTemplateSpec(
            key = "PRO_BLUEPRINT",
            name = "Pro Blueprint",
            subtitle = "5x7 developer cockpit with live telemetry sparkline, plugin tile & sharp technical grid.",
            gridColumns = 5,
            gridRows = 7,
            wallpaperKey = "blueprint",
            themeMode = "DARK",
            accentHex = "#06B6D4",
            cornerRadiusDp = 10,
            iconShape = "SHARP",
            isTrekHud = false,
            tiles = listOf(
                CanvasTile(
                    tileId = "t_bp_clock", title = "UTC Matrix", tileType = "WIDGET_CLOCK",
                    pageIndex = 0, xFrac = 0.04f, yFrac = 0.06f, wFrac = 0.56f, hFrac = 0.20f,
                    accentHex = "#06B6D4", bgHex = "#0A1724", cornerDp = 10
                ),
                CanvasTile(
                    tileId = "t_bp_metrics", title = "Live Latency", tileType = "WIDGET_METRICS",
                    pageIndex = 0, xFrac = 0.62f, yFrac = 0.06f, wFrac = 0.34f, hFrac = 0.20f,
                    accentHex = "#10B981", bgHex = "#0A1724", cornerDp = 10
                ),
                CanvasTile(
                    tileId = "t_bp_sys", title = "CPU & RAM", tileType = "WIDGET_SYSTEM",
                    pageIndex = 0, xFrac = 0.04f, yFrac = 0.28f, wFrac = 0.50f, hFrac = 0.17f,
                    accentHex = "#06B6D4", bgHex = "#0A1724", cornerDp = 10
                ),
                CanvasTile(
                    tileId = "t_bp_plug", title = "Dev Plugin", tileType = "PLUGIN_TILE",
                    pageIndex = 0, xFrac = 0.56f, yFrac = 0.28f, wFrac = 0.40f, hFrac = 0.17f,
                    accentHex = "#3B82F6", bgHex = "#0A1724", cornerDp = 10,
                    pluginId = "dev.forma.sys_monitor"
                )
            )
        )
    )

    val pluginCatalog: List<PluginCatalogSpec> = listOf(
        PluginCatalogSpec(
            pluginKey = "dev.forma.trek_lcars",
            name = "TREK LCARS Theme Pack",
            author = "Forma Theme Engine",
            version = "3.2.0",
            category = "THEME_ENGINE",
            description = "Curved sci-fi tactical elbow rails, Stardate chronometer, warp/power gauges, and OLED command pills.",
            defaultConfigJson = """{"elbowStyle":"classic_amber","stardateFormat":"iso","showSectorRail":true}"""
        ),
        PluginCatalogSpec(
            pluginKey = "dev.forma.sys_monitor",
            name = "Hardware Pulse Tile",
            author = "Forma Core SDK",
            version = "2.1.0",
            category = "WIDGET",
            description = "Displays real-time JVM heap utilization, battery level, and thermal status inside any freeform object.",
            defaultConfigJson = """{"refreshIntervalMs":2000,"showBattery":true,"compactMode":false}"""
        ),
        PluginCatalogSpec(
            pluginKey = "dev.forma.clock_matrix",
            name = "Swiss Chrono Matrix",
            author = "Forma Core SDK",
            version = "1.4.2",
            category = "WIDGET",
            description = "Minimalist precision clock with ISO week number, seconds ticker, and zero-clutter typography.",
            defaultConfigJson = """{"showSeconds":true,"use24Hour":true,"showIsoWeek":true}"""
        ),
        PluginCatalogSpec(
            pluginKey = "dev.forma.camera_airwave",
            name = "AirWave Camera Macros",
            author = "VisionLab Open",
            version = "1.1.0",
            category = "GESTURE",
            description = "Maps front-camera optical flow waves and cover gestures to custom launcher page switches.",
            defaultConfigJson = """{"sensitivity":0.65,"cooldownMs":1100,"hapticFeedback":true}"""
        ),
        PluginCatalogSpec(
            pluginKey = "dev.forma.perf_probe",
            name = "Frame Latency Probe",
            author = "Forma Diagnostics",
            version = "1.0.5",
            category = "TELEMETRY",
            description = "Streams real-time app launch latency and gesture recognition timing into the Metrics Dashboard.",
            defaultConfigJson = """{"sampleRate":1.0,"logThresholdMs":120,"syncToCloud":true}"""
        )
    )
}
