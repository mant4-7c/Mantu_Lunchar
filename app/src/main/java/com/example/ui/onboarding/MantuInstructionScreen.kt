package com.example.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.i18n.MantuStrings
import com.example.ui.hud.Hud3DSurface
import com.example.ui.hud.HudChamferShape
import com.example.ui.hud.HudColors
import com.example.ui.hud.HudSmallChamfer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SciFiOrbitronFamily
import com.example.ui.theme.SpaceGroteskFamily

/**
 * First-Install Welcome & Instruction Guide for MANTU LUNCHER (Developed by MANTESHA D).
 * Supports live English / ಕನ್ನಡ switching right on the first screen.
 */
@Composable
fun MantuInstructionScreen(
    strings: MantuStrings,
    isKannada: Boolean,
    onToggleLanguage: () -> Unit,
    onGetStarted: () -> Unit
) {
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Language Toggle Pill (English <-> ಕನ್ನಡ)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Hud3DSurface(
                    shape = HudSmallChamfer,
                    gold = true,
                    borderWidth = 2.dp,
                    onClick = onToggleLanguage,
                    modifier = Modifier.testTag("guide_lang_toggle")
                ) {
                    Text(
                        text = if (isKannada) "English" else "ಕನ್ನಡ",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        color = HudColors.Gold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            // Uploaded Mantu Launcher Logo with glowing 3D halo
            Box(
                modifier = Modifier
                    .size(98.dp)
                    .shadow(16.dp, CircleShape, ambientColor = HudColors.Cyan, spotColor = HudColors.Gold)
                    .clip(CircleShape)
                    .border(
                        width = 3.dp,
                        brush = Brush.sweepGradient(listOf(HudColors.Cyan, HudColors.Gold, HudColors.Cyan)),
                        shape = CircleShape
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mantu_logo),
                    contentDescription = strings.appTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Text(
                text = strings.appTitle,
                fontFamily = SciFiOrbitronFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                color = HudColors.TextPrimary,
                letterSpacing = 2.4.sp
            )
            Text(
                text = strings.guideSubtitle,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = HudColors.Gold
            )

            // Localized Instruction Cards
            InstructionStepCard(
                step = "01",
                icon = Icons.Rounded.Apps,
                title = strings.guideStep1Title,
                body = strings.guideStep1Body
            )
            InstructionStepCard(
                step = "02",
                icon = Icons.Rounded.Tune,
                title = strings.guideStep2Title,
                body = strings.guideStep2Body
            )
            InstructionStepCard(
                step = "03",
                icon = Icons.Rounded.Call,
                title = strings.guideStep3Title,
                body = strings.guideStep3Body
            )

            // Developer Profile Showcase Card with User's Uploaded Image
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
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.developedBy.uppercase(),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = HudColors.Gold,
                        letterSpacing = 1.sp
                    )
                    Image(
                        painter = painterResource(id = R.drawable.dev_mantesha),
                        contentDescription = strings.developedBy,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(2.dp, HudColors.CyanBorder, RoundedCornerShape(12.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Primary Glowing 3D Launch Button
            Hud3DSurface(
                shape = HudChamferShape,
                gold = true,
                borderWidth = 2.4.dp,
                onClick = onGetStarted,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("instructions_start_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.RocketLaunch, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(22.dp))
                    Text(
                        text = strings.guideStartBtn,
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = HudColors.TextPrimary,
                        letterSpacing = 1.1.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun InstructionStepCard(
    step: String,
    icon: ImageVector,
    title: String,
    body: String
) {
    Hud3DSurface(
        shape = HudChamferShape,
        gold = false,
        borderWidth = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(HudSmallChamfer)
                    .background(HudColors.CardGoldBg)
                    .border(1.8.dp, HudColors.GoldBorder, HudSmallChamfer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = HudColors.Cyan, modifier = Modifier.size(21.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "$step  •  $title",
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = HudColors.Cyan
                )
                Text(
                    text = body,
                    fontSize = 11.5.sp,
                    color = HudColors.TextPrimary,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

/**
 * Reusable Developer Showcase Dialog opened when tapping "Developed by MANTESHA D" on Home HUD.
 */
@Composable
fun DeveloperShowcaseDialog(
    strings: MantuStrings,
    onReplayInstructions: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF091E33),
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.appTitle,
                    fontFamily = SciFiOrbitronFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = HudColors.Cyan,
                    letterSpacing = 1.8.sp
                )
                Text(
                    text = strings.developedBy,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = HudColors.Gold
                )
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.dev_mantesha),
                    contentDescription = strings.developedBy,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(2.2.dp, HudColors.GoldBorder, RoundedCornerShape(12.dp))
                )
                Text(
                    text = "Turning Ideas into Smart Solutions • Full Stack, Cloud & Android Development.",
                    fontSize = 11.5.sp,
                    color = HudColors.TextMuted,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.closeBtn, color = HudColors.Gold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onDismiss()
                onReplayInstructions()
            }) {
                Text(strings.replayGuideBtn, color = HudColors.Cyan, fontWeight = FontWeight.Bold)
            }
        }
    )
}
