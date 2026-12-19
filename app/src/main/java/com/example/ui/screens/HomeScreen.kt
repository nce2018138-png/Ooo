package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ActiveStreamRequest
import com.example.data.PublicTestStreams
import com.example.data.StreamCategory
import com.example.data.StreamChannel
import com.example.data.UiState
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFloodlight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.TurfCard
import com.example.ui.theme.TurfCardElevated
import com.example.ui.theme.TurfOutline

@Composable
fun HomeScreen(
    channelsState: UiState<List<StreamChannel>>,
    searchQuery: String,
    selectedFilter: String,
    onSearchChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onPlayStream: (ActiveStreamRequest) -> Unit,
    onAddClick: () -> Unit,
    onEditChannel: (StreamChannel) -> Unit,
    onDeleteChannel: (StreamChannel) -> Unit,
    onToggleFavorite: (StreamChannel) -> Unit,
    onOpenPlaylistsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    var quickUrl by remember { mutableStateOf("") }
    var quickTitle by remember { mutableStateOf("") }
    var quickUa by remember { mutableStateOf("") }
    var quickReferer by remember { mutableStateOf("") }
    var showQuickHeaders by remember { mutableStateOf(false) }

    val allChannels = (channelsState as? UiState.Success)?.data.orEmpty()
    val filteredChannels by remember(allChannels, searchQuery, selectedFilter) {
        derivedStateOf {
            allChannels.filter { ch ->
                val matchesFilter = when (selectedFilter) {
                    "ALL" -> true
                    "FAV" -> ch.favorite
                    else -> ch.category.equals(selectedFilter, ignoreCase = true)
                }
                val q = searchQuery.trim()
                val matchesQuery = q.isEmpty() ||
                    ch.title.contains(q, ignoreCase = true) ||
                    ch.url.contains(q, ignoreCase = true) ||
                    ch.notes.contains(q, ignoreCase = true)
                matchesFilter && matchesQuery
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Quick-Play Card
        item(key = "hero_quick_play") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, EmeraldFloodlight.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_stadium_hero),
                    contentDescription = "ملعب كرة قدم مضاء ليلاً",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0xBB05140E),
                                0.5f to Color(0xE0060D0A),
                                1.0f to Color(0xF5060D0A)
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_koora_logo),
                                contentDescription = "كورة لايف",
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "كورة لايف",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "تشغيل فوري لروابط البث المباشر m3u8",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldFloodlight
                                )
                            }
                        }

                        Surface(
                            color = EmeraldContainer.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "HLS / M3U8",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldFloodlight,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = quickUrl,
                            onValueChange = { quickUrl = it },
                            placeholder = {
                                Text(
                                    "https://.../match.m3u8",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Rounded.Http, contentDescription = null, tint = EmeraldFloodlight)
                            },
                            trailingIcon = {
                                IconButton(onClick = {
                                    clipboard.getText()?.text?.let { quickUrl = it.trim() }
                                }) {
                                    Icon(
                                        Icons.Rounded.ContentPaste,
                                        contentDescription = "لصق رابط m3u8",
                                        tint = Color.White
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xAA0A1711),
                                unfocusedContainerColor = Color(0xAA0A1711),
                                focusedBorderColor = EmeraldFloodlight,
                                unfocusedBorderColor = TurfOutline
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_play_url_input")
                        )
                    }

                    AnimatedVisibility(visible = showQuickHeaders) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = quickTitle,
                                onValueChange = { quickTitle = it.take(120) },
                                label = { Text("اسم المباراة (اختياري)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                OutlinedTextField(
                                    value = quickUa,
                                    onValueChange = { quickUa = it.take(300) },
                                    label = { Text("User-Agent") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = quickReferer,
                                    onValueChange = { quickReferer = it.take(500) },
                                    label = { Text("Referer") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val target = quickUrl.trim()
                                onPlayStream(
                                    ActiveStreamRequest(
                                        title = quickTitle.trim().ifBlank { "بث مباشر m3u8" },
                                        url = target,
                                        category = StreamCategory.MATCH,
                                        userAgent = quickUa.trim(),
                                        referer = quickReferer.trim()
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldFloodlight,
                                contentColor = Color(0xFF022114)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("quick_play_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تشغيل الرابط الآن", style = MaterialTheme.typography.labelLarge)
                        }

                        Surface(
                            color = TurfCardElevated.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .size(50.dp)
                                .clickable { showQuickHeaders = !showQuickHeaders }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (showQuickHeaders) Icons.Rounded.ExpandLess else Icons.Rounded.Tune,
                                    contentDescription = "خيارات الترويسات المتقدمة",
                                    tint = if (showQuickHeaders) EmeraldFloodlight else Color.White
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                onPlayStream(
                                    ActiveStreamRequest(
                                        title = PublicTestStreams.MUX_TEST_TITLE,
                                        url = PublicTestStreams.MUX_TEST_URL,
                                        category = StreamCategory.SPORTS
                                    )
                                )
                            },
                            label = { Text("اختبار المشغل (Mux HLS)") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = EmeraldFloodlight,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = PitchObsidian.copy(alpha = 0.72f),
                                labelColor = Color.White
                            ),
                            modifier = Modifier.testTag("test_stream_chip")
                        )
                        AssistChip(
                            onClick = onOpenPlaylistsTab,
                            label = { Text("استيراد ملف M3U") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.PlaylistAdd,
                                    contentDescription = null,
                                    tint = BroadcastAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = PitchObsidian.copy(alpha = 0.72f),
                                labelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Section Header + Search
        item(key = "library_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "قنواتي ومبارياتي (${allChannels.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onAddClick) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إضافة رابط")
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("ابحث باسم القناة أو المباراة...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = TurfCard,
                        unfocusedContainerColor = TurfCard,
                        unfocusedBorderColor = TurfOutline.copy(alpha = 0.5f),
                        focusedBorderColor = EmeraldFloodlight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("channel_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filters = buildList {
                        add("ALL" to "الكل")
                        add("FAV" to "المفضلة")
                        StreamCategory.entries.forEach { add(it.name to it.arabicLabel) }
                    }
                    filters.forEach { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { onFilterChange(key) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldContainer,
                                selectedLabelColor = EmeraldFloodlight
                            )
                        )
                    }
                }
            }
        }

        // State Body
        when (channelsState) {
            UiState.Loading, UiState.Idle -> {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = EmeraldFloodlight)
                    }
                }
            }
            is UiState.Error -> {
                item(key = "error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = channelsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success, is UiState.Streaming -> {
                if (filteredChannels.isEmpty()) {
                    item(key = "empty") {
                        EmptyChannelsState(
                            hasSearch = searchQuery.isNotBlank() || selectedFilter != "ALL",
                            onAddClick = onAddClick,
                            onImportClick = onOpenPlaylistsTab
                        )
                    }
                } else {
                    items(filteredChannels, key = { it.id }) { channel ->
                        ChannelCard(
                            channel = channel,
                            onPlay = {
                                onPlayStream(
                                    ActiveStreamRequest(
                                        title = channel.title,
                                        url = channel.url,
                                        category = channel.categoryEnum,
                                        userAgent = channel.userAgent,
                                        referer = channel.referer,
                                        origin = channel.origin,
                                        logoUrl = channel.logoUrl,
                                        savedChannelId = channel.id
                                    )
                                )
                            },
                            onToggleFavorite = { onToggleFavorite(channel) },
                            onEdit = { onEditChannel(channel) },
                            onDelete = { onDeleteChannel(channel) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelCard(
    channel: StreamChannel,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = TurfCard,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, TurfOutline.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
            .testTag("channel_card_${channel.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmeraldContainer),
                contentAlignment = Alignment.Center
            ) {
                if (channel.logoUrl.isNotBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.SportsSoccer,
                        contentDescription = null,
                        tint = EmeraldFloodlight,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = PitchObsidian.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = channel.categoryEnum.arabicLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldFloodlight,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (channel.hasCustomHeaders) {
                        Surface(
                            color = BroadcastAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "HEADERS",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = BroadcastAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = channel.url,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (channel.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = "تبديل المفضلة",
                    tint = if (channel.favorite) BroadcastAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "خيارات القناة",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("تشغيل") },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onPlay()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("تعديل") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("حذف", color = LiveCrimson) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = LiveCrimson) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyChannelsState(
    hasSearch: Boolean,
    onAddClick: () -> Unit,
    onImportClick: () -> Unit
) {
    Surface(
        color = TurfCard,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, TurfOutline.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_channels),
                contentDescription = "لا توجد قنوات محفوظة",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (hasSearch) "لا توجد نتائج مطابقة لبحثك" else "مكتبتك الرياضية جاهزة",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasSearch) {
                    "جرّب تغيير كلمات البحث أو اختيار تصنيف آخر."
                } else {
                    "أضف رابط m3u8 لمباراتك القادمة أو استورد قائمة M3U كاملة لتظهر هنا في جميع أجهزتك."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasSearch) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onAddClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldFloodlight,
                            contentColor = Color(0xFF022114)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة رابط")
                    }
                    OutlinedButton(
                        onClick = onImportClick,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استيراد M3U")
                    }
                }
            }
        }
    }
}
