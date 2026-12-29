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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.i18n.LocalizedStrings

private data class OnboardingStep(
    val badge: String,
    val title: String,
    val body: String,
    val tip: String,
    val icon: ImageVector
)

@Composable
fun OnboardingOverlay(
    strings: LocalizedStrings,
    onFinish: () -> Unit
) {
    val steps = remember {
        listOf(
            OnboardingStep(
                badge = "01 / MULTI-GRID CANVAS",
                title = "Total Grid & Dynamic Widgets",
                body = "Design bespoke 3x4 to 8x12 layouts with live Swiss clocks, hardware telemetry tiles, Pomodoro timers, encrypted notes, and real installed app shortcuts.",
                tip = "Tip: Long-press anywhere on the home canvas or double-tap to enter Grid Edit Mode.",
                icon = Icons.Rounded.GridView
            ),
            OnboardingStep(
                badge = "02 / GESTURE & VOICE ENGINE",
                title = "Touch, Voice & Camera Controls",
                body = "Swipe up for the searchable App Drawer, swipe down for SpeechRecognizer voice commands, or enable on-device CameraX air-wave gestures for hands-free navigation.",
                tip = "Tip: Customize every gesture binding inside the Studio tab.",
                icon = Icons.Rounded.Gesture
            ),
            OnboardingStep(
                badge = "03 / TEMPLATES & PLUGINS",
                title = "Jumpstart Themes & Developer SDK",
                body = "Apply curated templates like Obsidian Minimal, Zen Daylight, or Pro Blueprint in one tap, and extend your home screen with sandboxed declarative plugins.",
                tip = "Tip: Register your own custom JSON plugin manifest directly inside the Plugins tab.",
                icon = Icons.Rounded.Extension
            ),
            OnboardingStep(
                badge = "04 / ENCRYPTED SYNC & METRICS",
                title = "AES-256 Vault & Live Telemetry",
                body = "Every layout and theme syncs seamlessly across Android devices with offline caching, Biometric/MFA protection, 6 languages, and a real-time performance dashboard.",
                tip = "Tip: Open the Vault tab anytime to encrypt notes, configure MFA PIN, or set Forma as your default launcher.",
                icon = Icons.Rounded.Analytics
            )
        )
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    val step = steps[currentIndex]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = step.badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text(strings.onboardingSkip)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_onboarding_hero_1796714152528),
                        contentDescription = "Onboarding visual",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                            .size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = step.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Text(
                    text = step.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = step.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = step.tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Progress dots + Next/Finish button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        steps.indices.forEach { idx ->
                            Box(
                                modifier = Modifier
                                    .size(if (idx == currentIndex) 24.dp else 8.dp, 8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (idx == currentIndex) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline
                                    )
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (currentIndex < steps.lastIndex) {
                                currentIndex++
                            } else {
                                onFinish()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("onboarding_next_button")
                    ) {
                        Text(
                            if (currentIndex < steps.lastIndex) strings.onboardingNext
                            else strings.onboardingStart
                        )
                    }
                }
            }
        }
    }
}
