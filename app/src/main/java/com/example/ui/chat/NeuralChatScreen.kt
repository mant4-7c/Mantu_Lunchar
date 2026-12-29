package com.example.ui.chat

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.MantuStrings
import com.example.data.local.AssistantPreferences
import com.example.hardware.VoiceUiState
import com.example.ui.hud.Hud3DSurface
import com.example.ui.hud.HudChamferShape
import com.example.ui.hud.HudColors
import com.example.ui.hud.HudSmallChamfer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.viewmodel.ChatMessage
import com.example.viewmodel.MantuUiState

/**
 * Universal Personal Assistant Chat Screen for MANTU LAUNCHER (English & ಕನ್ನಡ ಮಾಂತು).
 * Supports text/voice task routing, zero-permission Photo/Video attachment & sharing,
 * runtime Gemini AI image generation & editing, food ordering, shopping, and social apps.
 */
@Composable
fun NeuralChatScreen(
    uiState: MantuUiState,
    prefs: AssistantPreferences,
    strings: MantuStrings,
    voiceState: VoiceUiState,
    onSendPrompt: (String) -> Unit,
    onTriggerVoiceMic: () -> Unit,
    onToggleVoiceReply: (Boolean) -> Unit,
    onClearChat: () -> Unit,
    onAttachMediaClick: () -> Unit,
    onPickPhotoForEdit: () -> Unit,
    onPickPhotoToShare: () -> Unit,
    onPickVideoToShare: () -> Unit,
    onClearAttachment: () -> Unit,
    onEditImageBitmap: (Bitmap) -> Unit,
    onShareImageBitmap: (Bitmap) -> Unit,
    onSaveImageBitmap: (Bitmap) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isKannada = prefs.languageMode.equals("KANNADA", ignoreCase = true)
    val hasAttachment = uiState.attachedImageBitmap != null || uiState.attachedMediaUri != null

    LaunchedEffect(uiState.chatMessages.size) {
        if (uiState.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.chatMessages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Card
        Hud3DSurface(
            shape = HudChamferShape,
            gold = false,
            borderWidth = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.chatTitle,
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = HudColors.Cyan
                    )
                    Text(
                        text = if (prefs.translatorTarget.isNotBlank()) {
                            "${strings.translatorTitle} -> ${prefs.translatorTarget}"
                        } else if (isKannada) {
                            "ಮೆಸೇಜ್ ಮಾಡಿ — ಯಾವುದೇ ಕೆಲಸ ಮಾಡಿಸಿ"
                        } else {
                            "JUST MESSAGE TO GET ANY WORK DONE"
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.5.sp,
                        color = HudColors.Gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { onToggleVoiceReply(!prefs.voiceReplyEnabled) },
                        modifier = Modifier.testTag("chat_tts_toggle")
                    ) {
                        Icon(
                            imageVector = if (prefs.voiceReplyEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Voice Reply",
                            tint = if (prefs.voiceReplyEnabled) HudColors.Gold else HudColors.TextMuted
                        )
                    }
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("chat_clear_btn")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = strings.deleteBtn, tint = HudColors.Cyan)
                    }
                }
            }
        }

        // Quick Work Shortcut Strip (1-tap assistant tasks)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("chat_quick_work_bar"),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickWorkChip(
                label = if (isKannada) "🎨 ಚಿತ್ರ ರಚಿಸಿ" else "🎨 Generate Image",
                gold = true,
                tag = "quick_gen_image"
            ) {
                draft = if (isKannada) "ಚಿತ್ರ ರಚಿಸಿ: " else "Generate image of "
            }
            QuickWorkChip(
                label = if (isKannada) "✨ ಫೋಟೋ ಎಡಿಟ್" else "✨ Edit Photo",
                gold = true,
                tag = "quick_edit_photo"
            ) {
                onPickPhotoForEdit()
            }
            QuickWorkChip(
                label = if (isKannada) "🍔 ಆಹಾರ ಆರ್ಡರ್" else "🍔 Order Food",
                gold = false,
                tag = "quick_order_food"
            ) {
                draft = if (isKannada) "ಸ್ವಿಗ್ಗಿಯಲ್ಲಿ ಆಹಾರ ಆರ್ಡರ್ ಮಾಡಿ: " else "Order food on Swiggy: "
            }
            QuickWorkChip(
                label = if (isKannada) "🛒 ಶಾಪಿಂಗ್" else "🛒 Shopping",
                gold = false,
                tag = "quick_shopping"
            ) {
                draft = if (isKannada) "ಅಮೆಜಾನ್‌ನಲ್ಲಿ ಖರೀದಿಸಿ: " else "Buy on Amazon: "
            }
            QuickWorkChip(
                label = if (isKannada) "💬 ವಾಟ್ಸಾಪ್" else "💬 WhatsApp",
                gold = false,
                tag = "quick_whatsapp"
            ) {
                draft = if (isKannada) "ವಾಟ್ಸಾಪ್ ಮೆಸೇಜ್ ಕಳುಹಿಸಿ: " else "Send WhatsApp message: "
            }
            QuickWorkChip(
                label = if (isKannada) "✉️ ಎಸ್‌ಎಂಎಸ್" else "✉️ Send SMS",
                gold = false,
                tag = "quick_sms"
            ) {
                draft = if (isKannada) "ಎಸ್‌ಎಂಎಸ್ ಕಳುಹಿಸಿ: " else "Send SMS: "
            }
            QuickWorkChip(
                label = if (isKannada) "📷 ಫೋಟೋ ಕಳುಹಿಸಿ" else "📷 Send Photo",
                gold = false,
                tag = "quick_send_photo"
            ) {
                onPickPhotoToShare()
            }
            QuickWorkChip(
                label = if (isKannada) "🎬 ವೀಡಿಯೊ ಕಳುಹಿಸಿ" else "🎬 Send Video",
                gold = false,
                tag = "quick_send_video"
            ) {
                onPickVideoToShare()
            }
            QuickWorkChip(
                label = if (isKannada) "📸 ಇನ್‌ಸ್ಟಾಗ್ರಾಮ್" else "📸 Instagram",
                gold = false,
                tag = "quick_instagram"
            ) {
                onSendPrompt("Open Instagram")
            }
            QuickWorkChip(
                label = if (isKannada) "📘 ಫೇಸ್‌ಬುಕ್" else "📘 Facebook",
                gold = false,
                tag = "quick_facebook"
            ) {
                onSendPrompt("Open Facebook")
            }
            QuickWorkChip(
                label = if (isKannada) "▶️ ಯೂಟ್ಯೂಬ್" else "▶️ YouTube",
                gold = false,
                tag = "quick_youtube"
            ) {
                draft = if (isKannada) "ಯೂಟ್ಯೂಬ್‌ನಲ್ಲಿ ಪ್ಲೇ ಮಾಡಿ: " else "Play on YouTube: "
            }
        }

        // Messages List
        if (uiState.chatMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(HudChamferShape)
                    .background(HudColors.CardBg.copy(alpha = 0.78f))
                    .border(1.8.dp, HudColors.CyanBorder.copy(alpha = 0.65f), HudChamferShape)
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = HudColors.Gold,
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = strings.chatEmptyTitle,
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = HudColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (isKannada) {
                            "ಮೆಸೇಜ್ ಮಾಡಿ — ವಾಟ್ಸಾಪ್, SMS, ಫೋಟೋ/ವೀಡಿಯೊ ಶೇರ್, ಶಾಪಿಂಗ್, ಆಹಾರ ಆರ್ಡರ್, AI ಚಿತ್ರ ರಚನೆ & ಎಡಿಟ್, Instagram, Facebook, YouTube ಎಲ್ಲವನ್ನೂ ಮಾಂತು ಮಾಡುತ್ತದೆ!"
                        } else {
                            "Just message your task — send SMS/WhatsApp, share photos & videos, shop on Amazon/Flipkart, order food on Swiggy/Zomato, generate & edit AI images, or control Instagram, Facebook & YouTube."
                        },
                        fontSize = 12.sp,
                        color = HudColors.TextMuted,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isKannada) {
                            SuggestionPill("🎨 ಬಂಗಾರದ ಸಿಂಹ ಚಿತ್ರ ರಚಿಸಿ") {
                                onSendPrompt("Generate a majestic futuristic neon golden lion portrait")
                            }
                            SuggestionPill("🍔 ಸ್ವಿಗ್ಗಿ ಬಿರಿಯಾನಿ") {
                                onSendPrompt("Order biryani on Swiggy")
                            }
                            SuggestionPill("🛒 ಅಮೆಜಾನ್ ಇಯರ್‌ಬಡ್ಸ್") {
                                onSendPrompt("Buy wireless earbuds on Amazon")
                            }
                            SuggestionPill("📸 ಇನ್‌ಸ್ಟಾಗ್ರಾಮ್") {
                                onSendPrompt("Open Instagram")
                            }
                            SuggestionPill("▶️ ಯೂಟ್ಯೂಬ್ ಹಾಡುಗಳು") {
                                onSendPrompt("Play trending Kannada songs on YouTube")
                            }
                        } else {
                            SuggestionPill("🎨 Generate neon tiger") {
                                onSendPrompt("Generate an ultra-detailed futuristic neon golden tiger artwork")
                            }
                            SuggestionPill("🍔 Order biryani on Swiggy") {
                                onSendPrompt("Order biryani on Swiggy")
                            }
                            SuggestionPill("🛒 Shop earbuds on Amazon") {
                                onSendPrompt("Buy wireless earbuds on Amazon")
                            }
                            SuggestionPill("📸 Open Instagram") {
                                onSendPrompt("Open Instagram")
                            }
                            SuggestionPill("▶️ Play music on YouTube") {
                                onSendPrompt("Play trending music videos on YouTube")
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.chatMessages, key = { it.id }) { msg ->
                    ChatBubbleItem(
                        msg = msg,
                        isKannada = isKannada,
                        onEditImage = onEditImageBitmap,
                        onShareImage = onShareImageBitmap,
                        onSaveImage = onSaveImageBitmap
                    )
                }
            }
        }

        // Voice Listening Status Banner
        if (voiceState.listening) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(HudSmallChamfer)
                    .background(HudColors.CardGoldBg)
                    .border(1.5.dp, HudColors.Gold, HudSmallChamfer)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, tint = HudColors.Gold, modifier = Modifier.size(16.dp))
                Text(
                    text = voiceState.lastTranscript.ifBlank { strings.voiceListening },
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = HudColors.Gold
                )
            }
        }

        // Attached Photo / Video Preview Bar
        if (hasAttachment) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(HudSmallChamfer)
                    .background(Color(0xCC072438))
                    .border(1.5.dp, HudColors.Gold, HudSmallChamfer)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("chat_attachment_preview"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val bmp = uiState.attachedImageBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Attached photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, HudColors.Cyan, RoundedCornerShape(6.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(HudColors.CardGoldBg)
                            .border(1.dp, HudColors.Gold, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "Attached video", tint = HudColors.Gold)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (bmp != null) {
                            if (isKannada) "ಫೋಟೋ ಲಗತ್ತಿಸಲಾಗಿದೆ" else "PHOTO ATTACHED"
                        } else {
                            if (isKannada) "ವೀಡಿಯೊ ಲಗತ್ತಿಸಲಾಗಿದೆ" else "VIDEO ATTACHED"
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = HudColors.Gold
                    )
                    Text(
                        text = if (bmp != null) {
                            if (isKannada) "ಎಡಿಟ್ ಸೂಚನೆ ಅಥವಾ 'WhatsApp ಗೆ ಕಳುಹಿಸಿ' ಟೈಪ್ ಮಾಡಿ"
                            else "Type an edit prompt or 'Send to WhatsApp / Instagram'"
                        } else {
                            if (isKannada) "'WhatsApp / Instagram ಗೆ ಕಳುಹಿಸಿ' ಟೈಪ್ ಮಾಡಿ"
                            else "Type 'Send to WhatsApp / Instagram / Facebook'"
                        },
                        fontSize = 11.sp,
                        color = HudColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onClearAttachment,
                    modifier = Modifier.testTag("chat_clear_attachment_btn")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", tint = HudColors.Cyan)
                }
            }
        }

        // Composer Row (Mic + Attach Photo/Video + Input + Send)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (voiceState.listening) HudColors.Gold else HudColors.CardBg)
                    .border(2.dp, if (voiceState.listening) HudColors.Gold else HudColors.Cyan, CircleShape)
                    .clickable(onClick = onTriggerVoiceMic)
                    .testTag("chat_mic_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = strings.voiceTapOrSay,
                    tint = if (voiceState.listening) Color.Black else HudColors.Cyan
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(HudSmallChamfer)
                    .background(if (hasAttachment) HudColors.CardGoldBg else HudColors.CardBg)
                    .border(1.8.dp, if (hasAttachment) HudColors.Gold else HudColors.CyanBorder, HudSmallChamfer)
                    .clickable(onClick = onAttachMediaClick)
                    .testTag("chat_attach_media_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = if (isKannada) "ಫೋಟೋ ಅಥವಾ ವೀಡಿಯೊ ಲಗತ್ತಿಸಿ" else "Attach photo or video",
                    tint = if (hasAttachment) HudColors.Gold else HudColors.Cyan
                )
            }

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = {
                    Text(
                        text = when {
                            uiState.attachedImageBitmap != null ->
                                if (isKannada) "ಎಡಿಟ್ ಮಾಡಿ ಅಥವಾ ಶೇರ್ ಮಾಡಿ..." else "Edit photo or send to..."
                            uiState.attachedMediaUri != null ->
                                if (isKannada) "ಎಲ್ಲಿಗೆ ಕಳುಹಿಸಬೇಕು?" else "Send video to..."
                            else -> strings.chatInputHint
                        },
                        color = HudColors.TextMuted,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = HudSmallChamfer,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HudColors.Cyan,
                    unfocusedBorderColor = HudColors.CyanBorder,
                    focusedTextColor = HudColors.TextPrimary,
                    unfocusedTextColor = HudColors.TextPrimary,
                    focusedContainerColor = HudColors.CardBg,
                    unfocusedContainerColor = HudColors.CardBg
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field")
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(HudSmallChamfer)
                    .background(HudColors.CardGoldBg)
                    .border(2.dp, HudColors.Gold, HudSmallChamfer)
                    .clickable(enabled = !uiState.aiBusy && (draft.isNotBlank() || hasAttachment)) {
                        val text = draft.trim().ifBlank {
                            if (uiState.attachedMediaMime?.startsWith("video") == true) "Send this video"
                            else "Send this photo"
                        }
                        draft = ""
                        onSendPrompt(text)
                    }
                    .testTag("chat_send_button"),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.aiBusy) {
                    CircularProgressIndicator(
                        color = HudColors.Gold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = strings.searchRunBtn,
                        tint = HudColors.Gold
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickWorkChip(
    label: String,
    gold: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (gold) Color(0x553B2C06) else Color(0x66062235))
            .border(1.3.dp, if (gold) HudColors.GoldBorder else HudColors.CyanBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (gold) HudColors.Gold else HudColors.CyanSoft
        )
    }
}

@Composable
private fun ChatBubbleItem(
    msg: ChatMessage,
    isKannada: Boolean,
    onEditImage: (Bitmap) -> Unit,
    onShareImage: (Bitmap) -> Unit,
    onSaveImage: (Bitmap) -> Unit
) {
    val isUser = msg.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    when {
                        msg.isError -> Color(0x554D1010)
                        isUser -> HudColors.CardGoldBg
                        else -> HudColors.CardBg
                    }
                )
                .border(
                    width = 1.6.dp,
                    color = when {
                        msg.isError -> HudColors.Danger
                        isUser -> HudColors.GoldBorder
                        else -> HudColors.CyanBorder
                    },
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when {
                            isUser -> if (isKannada) "ನೀವು" else "YOU"
                            msg.isError -> if (isKannada) "ದೋಷ" else "ERROR"
                            else -> if (isKannada) "ಮಾಂತು AI" else "MANTU AI"
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = if (msg.isError) HudColors.Danger else if (isUser) HudColors.Gold else HudColors.Cyan
                    )
                    if (!msg.actionBadge.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x44FFD05B))
                                .border(1.dp, HudColors.GoldBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "⚡ ${msg.actionBadge}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = HudColors.Gold
                            )
                        }
                    }
                }
                Text(
                    text = if (msg.isStreaming || msg.isImageLoading) "..." else msg.timestamp,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.sp,
                    color = HudColors.TextMuted
                )
            }

            if (msg.isImageLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x88041422))
                        .border(1.2.dp, HudColors.GoldBorder, RoundedCornerShape(10.dp))
                        .testTag("chat_image_loading_box"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = HudColors.Gold,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = if (isKannada) "ಮಾಂತು AI ಚಿತ್ರ ಸಿದ್ಧಪಡಿಸುತ್ತಿದೆ (30-60 ಸೆಕೆಂಡು)..." else "Gemini AI creating image (30-60s)...",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.5.sp,
                            color = HudColors.Gold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            val bmp = msg.imageBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = if (isUser) "Uploaded photo" else "AI generated image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 300.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.4.dp, HudColors.CyanBorder, RoundedCornerShape(10.dp))
                )
                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ImageActionPill(
                            icon = Icons.Rounded.AutoFixHigh,
                            label = if (isKannada) "ಎಡಿಟ್" else "EDIT",
                            gold = true,
                            tag = "chat_image_edit_btn",
                            modifier = Modifier.weight(1f)
                        ) { onEditImage(bmp) }
                        ImageActionPill(
                            icon = Icons.Rounded.Share,
                            label = if (isKannada) "ಶೇರ್" else "SHARE",
                            gold = false,
                            tag = "chat_image_share_btn",
                            modifier = Modifier.weight(1f)
                        ) { onShareImage(bmp) }
                        ImageActionPill(
                            icon = Icons.Rounded.Download,
                            label = if (isKannada) "ಸೇವ್" else "SAVE",
                            gold = false,
                            tag = "chat_image_save_btn",
                            modifier = Modifier.weight(1f)
                        ) { onSaveImage(bmp) }
                    }
                }
            }

            Text(
                text = msg.text,
                fontSize = 13.sp,
                color = HudColors.TextPrimary,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun ImageActionPill(
    icon: ImageVector,
    label: String,
    gold: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (gold) Color(0x553A2A06) else Color(0x66062436))
            .border(1.2.dp, if (gold) HudColors.GoldBorder else HudColors.CyanBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (gold) HudColors.Gold else HudColors.Cyan,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            color = if (gold) HudColors.Gold else HudColors.CyanSoft
        )
    }
}

@Composable
private fun SuggestionPill(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x6608263A))
            .border(1.4.dp, HudColors.CyanBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Text(text = label, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = HudColors.CyanSoft)
    }
}
