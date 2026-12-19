package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.ActiveStreamRequest
import com.example.data.ParsedM3uEntry
import com.example.data.UiState
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFloodlight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.TurfCard
import com.example.ui.theme.TurfOutline

@Composable
fun PlaylistImportScreen(
    parsedEntries: List<ParsedM3uEntry>,
    busy: Boolean,
    aiState: UiState<String>,
    onFetchUrl: (String) -> Unit,
    onParseRaw: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onClearParsed: () -> Unit,
    onImportSelected: () -> Unit,
    onSmartCategorize: () -> Unit,
    onPreviewPlay: (ActiveStreamRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var modeTab by remember { mutableIntStateOf(0) }
    var remoteUrl by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }

    val selectedCount = parsedEntries.count { it.selected }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "استيراد قوائم M3U / M3U8",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "استخرج القنوات والروابط مع ترويسات User-Agent و Referer تلقائياً، ثم نظمها بالذكاء الاصطناعي.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "input_card") {
            Surface(
                color = TurfCard,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TurfOutline.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TabRow(
                        selectedTabIndex = modeTab,
                        containerColor = Color.Transparent,
                        contentColor = EmeraldFloodlight
                    ) {
                        Tab(
                            selected = modeTab == 0,
                            onClick = { modeTab = 0 },
                            text = { Text("رابط القائمة") }
                        )
                        Tab(
                            selected = modeTab == 1,
                            onClick = { modeTab = 1 },
                            text = { Text("لصق نص M3U") }
                        )
                    }

                    if (modeTab == 0) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = remoteUrl,
                                onValueChange = { remoteUrl = it },
                                placeholder = { Text("https://example.com/sports.m3u") },
                                singleLine = true,
                                trailingIcon = {
                                    IconButton(onClick = {
                                        clipboard.getText()?.text?.let { remoteUrl = it.trim() }
                                    }) {
                                        Icon(Icons.Rounded.ContentPaste, contentDescription = "لصق رابط القائمة")
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("playlist_url_input")
                            )
                        }
                        Button(
                            onClick = { onFetchUrl(remoteUrl) },
                            enabled = !busy && remoteUrl.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldFloodlight,
                                contentColor = Color(0xFF022114)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("fetch_playlist_button")
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color(0xFF022114),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جلب وتحليل القائمة")
                            }
                        }
                    } else {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = rawText,
                                onValueChange = { rawText = it },
                                placeholder = {
                                    Text(
                                        "#EXTM3U\n#EXTINF:-1 group-title=\"Sports\",Channel 1\nhttps://example.com/live.m3u8",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                minLines = 5,
                                maxLines = 10,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("playlist_raw_input")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { clipboard.getText()?.text?.let { rawText = it } },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("لصق")
                            }
                            Button(
                                onClick = { onParseRaw(rawText) },
                                enabled = !busy && rawText.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldFloodlight,
                                    contentColor = Color(0xFF022114)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(2f)
                                    .testTag("parse_raw_playlist_button")
                            ) {
                                Text("تحليل الروابط")
                            }
                        }
                    }
                }
            }
        }

        if (parsedEntries.isNotEmpty()) {
            item(key = "parsed_actions") {
                Surface(
                    color = TurfCard,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldFloodlight.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "المحدد: $selectedCount من ${parsedEntries.size}",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldFloodlight
                            )
                            Row {
                                TextButton(onClick = { onSelectAll(selectedCount != parsedEntries.size) }) {
                                    Text(if (selectedCount == parsedEntries.size) "إلغاء الكل" else "تحديد الكل")
                                }
                                TextButton(onClick = onClearParsed) {
                                    Text("مسح", color = LiveCrimson)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onSmartCategorize,
                                enabled = aiState !is UiState.Loading && !busy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("smart_categorize_ai_button")
                            ) {
                                if (aiState is UiState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = BroadcastAmber,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = BroadcastAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تصنيف Gemini")
                            }

                            Button(
                                onClick = onImportSelected,
                                enabled = selectedCount > 0 && !busy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldFloodlight,
                                    contentColor = Color(0xFF022114)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_selected_channels_button")
                            ) {
                                Icon(Icons.Rounded.PlaylistAddCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حفظ ($selectedCount)")
                            }
                        }

                        when (aiState) {
                            is UiState.Success -> Text(
                                text = aiState.data,
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldFloodlight
                            )
                            is UiState.Error -> Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = LiveCrimson
                            )
                            else -> Unit
                        }
                    }
                }
            }

            items(parsedEntries, key = { it.id }) { entry ->
                Surface(
                    color = TurfCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, TurfOutline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable { onToggleSelect(entry.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = entry.selected,
                            onCheckedChange = { onToggleSelect(entry.id) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(EmeraldContainer, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = entry.category.arabicLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldFloodlight
                                    )
                                }
                                if (entry.groupTitle.isNotBlank()) {
                                    Text(
                                        text = entry.groupTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        IconButton(onClick = {
                            onPreviewPlay(
                                ActiveStreamRequest(
                                    title = entry.title,
                                    url = entry.url,
                                    category = entry.category,
                                    userAgent = entry.userAgent,
                                    referer = entry.referer,
                                    origin = entry.origin,
                                    logoUrl = entry.logoUrl
                                )
                            )
                        }) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "معاينة البث",
                                tint = EmeraldFloodlight
                            )
                        }
                    }
                }
            }
        }
    }
}
