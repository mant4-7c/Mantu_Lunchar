package com.example.ui.hud

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.MantuStrings
import com.example.data.local.AppCustomization
import com.example.data.model.InstalledAppInfo
import com.example.ui.drawer.CustomizedAppIconView
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SciFiOrbitronFamily
import com.example.ui.theme.parseHexColorOrDefault

/**
 * In-HUD Sci-Fi Active App Viewport matching the exact glowing chamfered frame of InbuiltLiveMapView.
 * Whenever any app is opened, it animates smoothly inside this HUD portal and reveals the app right
 * from this viewport, staying docked here for instant 1-tap relaunch or return to Home HUD.
 */
@Composable
fun ActiveAppHudPortalView(
    app: InstalledAppInfo,
    custom: AppCustomization?,
    globalIconShape: String,
    launching: Boolean,
    isKannada: Boolean,
    strings: MantuStrings,
    onRelaunch: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onClosePortal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayName = custom?.customName?.ifBlank { app.label } ?: app.label
    val accent = parseHexColorOrDefault(custom?.accentHex ?: "#20F0FF", HudColors.Cyan)

    val infinite = rememberInfiniteTransition(label = "app_portal")
    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (launching) 1400 else 6500, easing = LinearEasing)),
        label = "ring_rot"
    )
    val scanY by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
        label = "scan_line"
    )

    Box(
        modifier = modifier
            .clip(HudChamferShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF071B2E), Color(0xFF04101D), Color(0xFF061728))
                )
            )
            .border(2.2.dp, if (launching) HudColors.Gold else accent, HudChamferShape)
            .testTag("hud_active_app_portal")
    ) {
        // Futuristic Sci-Fi Grid + Rotating Hologram Rings + Scanline Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(accent.copy(alpha = 0.08f), Offset(x, 0f), Offset(x, size.height), 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(accent.copy(alpha = 0.08f), Offset(0f, y), Offset(size.width, y), 1f)
                y += step
            }

            val lineY = size.height * scanY
            drawLine(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.45f), Color.Transparent)),
                start = Offset(0f, lineY),
                end = Offset(size.width, lineY),
                strokeWidth = 2.dp.toPx()
            )

            val center = Offset(size.width * 0.5f, size.height * 0.48f)
            val rOuter = size.minDimension * 0.30f
            val rInner = size.minDimension * 0.23f

            drawArc(
                color = accent.copy(alpha = 0.85f),
                startAngle = ringRotation,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - rOuter, center.y - rOuter),
                size = Size(rOuter * 2f, rOuter * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = HudColors.Gold.copy(alpha = 0.9f),
                startAngle = ringRotation + 180f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(center.x - rOuter, center.y - rOuter),
                size = Size(rOuter * 2f, rOuter * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accent.copy(alpha = 0.55f),
                startAngle = -ringRotation * 1.4f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(center.x - rInner, center.y - rInner),
                size = Size(rInner * 2f, rInner * 2f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Viewport Bar (matches Live Map top HUD bar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xB8041424))
                    .border(1.4.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (launching) HudColors.Gold else HudColors.Green)
                    )
                    Column {
                        Text(
                            text = displayName.uppercase(),
                            fontFamily = SciFiOrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = HudColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                launching && isKannada -> "ಹುಡ್ ಪೋರ್ಟಲ್ ತೆರೆಯುತ್ತಿದೆ..."
                                launching -> "OPENING IN HUD PORTAL..."
                                isKannada -> "ಸಕ್ರಿಯ ಆಪ್ ಪೋರ್ಟಲ್"
                                else -> "ACTIVE HUD PORTAL"
                            },
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            color = if (launching) HudColors.Gold else accent
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA082238))
                        .border(1.5.dp, HudColors.GoldBorder, CircleShape)
                        .clickable(onClick = onClosePortal)
                        .testTag("close_app_portal_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.closeBtn, tint = HudColors.Gold, modifier = Modifier.size(16.dp))
                }
            }

            // Center Customized App Icon inside Rotating Rings
            Box(
                modifier = Modifier
                    .clickable(onClick = onRelaunch),
                contentAlignment = Alignment.Center
            ) {
                CustomizedAppIconView(
                    app = app,
                    custom = custom,
                    globalSizeDp = 64f,
                    shapeKey = globalIconShape
                )
            }

            // Bottom Viewport Action Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Hud3DSurface(
                    shape = HudSmallChamfer,
                    gold = true,
                    borderWidth = 2.dp,
                    onClick = onRelaunch,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(38.dp)
                        .testTag("portal_relaunch_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isKannada) "ಆಪ್ ತೆರೆಯಿರಿ" else "OPEN APP",
                            fontFamily = SciFiOrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = HudColors.Gold,
                            maxLines = 1
                        )
                    }
                }

                Hud3DSurface(
                    shape = HudSmallChamfer,
                    gold = false,
                    borderWidth = 1.8.dp,
                    onClick = onOpenAppInfo,
                    modifier = Modifier
                        .weight(0.8f)
                        .height(38.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = HudColors.Cyan, modifier = Modifier.size(15.dp))
                        Text(
                            text = if (isKannada) "ಮಾಹಿತಿ" else "INFO",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = HudColors.TextPrimary
                        )
                    }
                }
            }
        }
    }
}
