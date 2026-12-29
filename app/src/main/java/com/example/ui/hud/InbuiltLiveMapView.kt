package com.example.ui.hud

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private object NativeMapTileLoader {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val cache = object : LruCache<String, ImageBitmap>(64) {}

    fun getCached(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }

    suspend fun fetchTile(url: String): ImageBitmap? {
        getCached(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MantuLauncher/1.0 (Android)")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.bytes() ?: return@use null
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@use null
                    val img = bmp.asImageBitmap()
                    synchronized(cache) { cache.put(url, img) }
                    img
                }
            }.getOrNull()
        }
    }
}

private fun latLonToWorldTile(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val clampedLat = lat.coerceIn(-85.0511, 85.0511)
    val x = (lon + 180.0) / 360.0 * n
    val latRad = Math.toRadians(clampedLat)
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    return x to y
}

private fun worldTileToLatLon(wx: Double, wy: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val lon = (wx / n * 360.0 - 180.0).coerceIn(-180.0, 180.0)
    val lat = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * wy / n)))).coerceIn(-85.0, 85.0)
    return lat to lon
}

private fun baseTileUrl(style: String, z: Int, x: Int, y: Int): String = when (style) {
    "SATELLITE", "HYBRID" ->
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
    "TERRAIN" ->
        "https://a.tile.opentopomap.org/$z/$x/$y.png"
    else ->
        "https://a.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
}

private fun hybridLabelUrl(z: Int, x: Int, y: Int): String =
    "https://a.basemaps.cartocdn.com/dark_only_labels/$z/$x/$y.png"

/**
 * 100% Native Jetpack Compose Live Satellite / Hybrid / Terrain / Normal Interactive Map.
 * Zero WebView / Chromium processes — completely immune to WebView renderer crashes.
 */
@Composable
fun InbuiltLiveMapView(
    cityLabel: String,
    latitude: Double,
    longitude: Double,
    mapStyle: String,
    onSelectMapStyle: (String) -> Unit,
    onRecenterGps: () -> Unit,
    modifier: Modifier = Modifier
) {
    var centerLat by remember { mutableDoubleStateOf(latitude) }
    var centerLon by remember { mutableDoubleStateOf(longitude) }
    var zoom by remember { mutableIntStateOf(12) }

    // Sync view center whenever external city/GPS changes
    LaunchedEffect(latitude, longitude) {
        centerLat = latitude
        centerLon = longitude
    }

    val tileBitmaps = remember { mutableStateMapOf<String, ImageBitmap>() }
    val density = LocalDensity.current
    val tileSizePx = remember(density) { with(density) { 180.dp.toPx() } }

    val (worldX, worldY) = latLonToWorldTile(centerLat, centerLon, zoom)
    val centerTileX = floor(worldX).toInt()
    val centerTileY = floor(worldY).toInt()
    val maxTiles = 1 shl zoom

    // Stream visible tiles asynchronously over HTTPS on Dispatchers.IO
    LaunchedEffect(centerTileX, centerTileY, zoom, mapStyle) {
        val urlsToLoad = mutableListOf<String>()
        for (dx in -2..2) {
            for (dy in -2..2) {
                val ty = centerTileY + dy
                if (ty !in 0 until maxTiles) continue
                val tx = ((centerTileX + dx) % maxTiles + maxTiles) % maxTiles
                urlsToLoad.add(baseTileUrl(mapStyle, zoom, tx, ty))
                if (mapStyle == "HYBRID") {
                    urlsToLoad.add(hybridLabelUrl(zoom, tx, ty))
                }
            }
        }
        // Populate already-cached tiles immediately
        urlsToLoad.forEach { url ->
            NativeMapTileLoader.getCached(url)?.let { tileBitmaps[url] = it }
        }
        // Fetch remaining tiles concurrently
        coroutineScope {
            urlsToLoad.filter { it !in tileBitmaps }.map { url ->
                async {
                    val bmp = NativeMapTileLoader.fetchTile(url)
                    if (bmp != null) {
                        tileBitmaps[url] = bmp
                    }
                }
            }.awaitAll()
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(1.2.dp, HudColors.CyanBorder, RoundedCornerShape(14.dp))
            .background(Color(0xFF061626))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(zoom, tileSizePx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val (curWx, curWy) = latLonToWorldTile(centerLat, centerLon, zoom)
                        val nextWx = curWx - (dragAmount.x / tileSizePx)
                        val nextWy = curWy - (dragAmount.y / tileSizePx)
                        val (newLat, newLon) = worldTileToLatLon(nextWx, nextWy, zoom)
                        centerLat = newLat
                        centerLon = newLon
                    }
                }
        ) {
            // Subtle tactical radar grid underneath tiles while loading
            val gridStep = 44f
            var gx = 0f
            while (gx < size.width) {
                drawLine(HudColors.Cyan.copy(alpha = 0.08f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                gx += gridStep
            }
            var gy = 0f
            while (gy < size.height) {
                drawLine(HudColors.Cyan.copy(alpha = 0.08f), Offset(0f, gy), Offset(size.width, gy), 1f)
                gy += gridStep
            }

            val tileIntSize = IntSize(tileSizePx.roundToInt() + 1, tileSizePx.roundToInt() + 1)

            // Draw real live Slippy Map tiles
            for (dx in -2..2) {
                for (dy in -2..2) {
                    val ty = centerTileY + dy
                    if (ty !in 0 until maxTiles) continue
                    val tx = ((centerTileX + dx) % maxTiles + maxTiles) % maxTiles
                    val left = (size.width / 2f + ((centerTileX + dx) - worldX) * tileSizePx).roundToInt()
                    val top = (size.height / 2f + ((centerTileY + dy) - worldY) * tileSizePx).roundToInt()
                    val dstOffset = IntOffset(left, top)

                    val baseUrl = baseTileUrl(mapStyle, zoom, tx, ty)
                    tileBitmaps[baseUrl]?.let { bmp ->
                        drawImage(image = bmp, dstOffset = dstOffset, dstSize = tileIntSize)
                    }
                    if (mapStyle == "HYBRID") {
                        val lblUrl = hybridLabelUrl(zoom, tx, ty)
                        tileBitmaps[lblUrl]?.let { lbl ->
                            drawImage(image = lbl, dstOffset = dstOffset, dstSize = tileIntSize)
                        }
                    }
                }
            }

            // Draw glowing target pin for the active GPS/city coordinates
            val (pinWx, pinWy) = latLonToWorldTile(latitude, longitude, zoom)
            val pinX = (size.width / 2f + (pinWx - worldX) * tileSizePx).toFloat()
            val pinY = (size.height / 2f + (pinWy - worldY) * tileSizePx).toFloat()

            // Tactical crosshair lines
            drawLine(HudColors.Gold.copy(alpha = 0.35f), Offset(0f, pinY), Offset(size.width, pinY), 1.2f)
            drawLine(HudColors.Cyan.copy(alpha = 0.35f), Offset(pinX, 0f), Offset(pinX, size.height), 1.2f)

            drawCircle(HudColors.Cyan.copy(alpha = 0.25f), radius = 26f, center = Offset(pinX, pinY))
            drawCircle(HudColors.Cyan, radius = 13f, center = Offset(pinX, pinY), style = Stroke(width = 3f))
            drawCircle(HudColors.Gold, radius = 6.5f, center = Offset(pinX, pinY))
        }

        // Top-Left Coordinate Overlay Badge (Exact Screenshot 2 look)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xD904101B))
                .border(0.8.dp, HudColors.CyanBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(
                text = "${cityLabel.substringBefore(",").uppercase()}  •  Z$zoom",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = HudColors.TextPrimary
            )
            Text(
                text = String.format("LAT: %.4f  LON: %.4f", centerLat, centerLon),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 8.sp,
                color = HudColors.Green
            )
        }

        // Right-side Floating Map Zoom / GPS / Layer Controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapControlButton(icon = Icons.Rounded.Add, desc = "Zoom In") {
                zoom = (zoom + 1).coerceAtMost(17)
            }
            MapControlButton(icon = Icons.Rounded.Remove, desc = "Zoom Out") {
                zoom = (zoom - 1).coerceAtLeast(4)
            }
            MapControlButton(icon = Icons.Rounded.MyLocation, desc = "My GPS Location") {
                centerLat = latitude
                centerLon = longitude
                zoom = 12
                onRecenterGps()
            }
            MapControlButton(icon = Icons.Rounded.Layers, desc = "Switch Map Layer") {
                val order = listOf("HYBRID", "SATELLITE", "TERRAIN", "NORMAL")
                val next = order[(order.indexOf(mapStyle) + 1) % order.size]
                onSelectMapStyle(next)
            }
        }

        // Bottom-center Map Style Pills (SATELLITE | HYBRID | TERRAIN | NORMAL)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xD9030B14))
                .border(0.8.dp, HudColors.CyanBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 4.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("SATELLITE", "HYBRID", "TERRAIN", "NORMAL").forEach { style ->
                val selected = style == mapStyle
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (selected) HudColors.Cyan.copy(alpha = 0.25f) else Color.Transparent)
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) HudColors.Cyan else Color.Transparent,
                            shape = RoundedCornerShape(5.dp)
                        )
                        .clickable { onSelectMapStyle(style) }
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = style,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = if (selected) HudColors.Cyan else HudColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun MapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xD9041320))
            .border(1.dp, HudColors.CyanBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = HudColors.Cyan, modifier = Modifier.size(18.dp))
    }
}
