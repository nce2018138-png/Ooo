package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFloodlight
import com.example.ui.theme.LiveCrimsonContainer
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.TurfCard
import com.example.ui.theme.TurfOutline

@Composable
fun AiAssistantScreen(
    messages: List<ChatMessage>,
    streamingDraft: String,
    isBusy: Boolean,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = remember {
        listOf(
            "كيف أحل تقطيع بث m3u8؟",
            "اشرح خطة 4-3-3 التكتيكية",
            "ما فائدة User-Agent و Referer؟",
            "كيف أقرأ جودة HLS المناسبة لسرعة النت؟"
        )
    }

    LaunchedEffect(messages.size, streamingDraft.length) {
        val lastIdx = messages.size + (if (streamingDraft.isNotBlank() || isBusy) 0 else -1)
        if (lastIdx >= 0) {
            listState.animateScrollToItem(lastIdx)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(EmeraldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = EmeraldFloodlight,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "المحلل الذكي Gemini",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "تحليل كرة القدم وتشخيص روابط m3u8",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldFloodlight
                    )
                }
            }
            IconButton(onClick = onClearChat) {
                Icon(
                    Icons.Rounded.DeleteSweep,
                    contentDescription = "مسح المحادثة",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubble(message = msg)
            }

            if (isBusy) {
                item(key = "streaming_bubble") {
                    if (streamingDraft.isNotBlank()) {
                        ChatBubble(
                            message = ChatMessage(
                                id = "draft",
                                isUser = false,
                                text = streamingDraft
                            )
                        )
                    } else {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = EmeraldFloodlight,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "جاري التحليل...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Suggestion Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { prompt ->
                AssistChip(
                    onClick = { if (!isBusy) onSendMessage(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.bodySmall) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = TurfCard,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("اكتب سؤالك عن مباراة أو رابط m3u8...") },
                maxLines = 3,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = TurfCard,
                    unfocusedContainerColor = TurfCard,
                    focusedBorderColor = EmeraldFloodlight,
                    unfocusedBorderColor = TurfOutline
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input")
            )

            Surface(
                color = if (input.isNotBlank() && !isBusy) EmeraldFloodlight else TurfCard,
                shape = CircleShape,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("ai_send_button")
            ) {
                IconButton(
                    onClick = {
                        val toSend = input.trim()
                        if (toSend.isNotEmpty() && !isBusy) {
                            onSendMessage(toSend)
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank() && !isBusy
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال",
                        tint = if (input.isNotBlank() && !isBusy) Color(0xFF022114) else Color.Gray
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val bgColor = when {
        message.isError -> LiveCrimsonContainer
        message.isUser -> EmeraldContainer
        else -> TurfCard
    }
    val borderColor = when {
        message.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        message.isUser -> EmeraldFloodlight.copy(alpha = 0.45f)
        else -> TurfOutline.copy(alpha = 0.6f)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 4.dp else 18.dp,
                bottomEnd = if (message.isUser) 18.dp else 4.dp
            ),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .border(
                    1.dp,
                    borderColor,
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (message.isUser) 4.dp else 18.dp,
                        bottomEnd = if (message.isUser) 18.dp else 4.dp
                    )
                )
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (message.isUser) EmeraldFloodlight else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}
