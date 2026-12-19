package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.StreamCategory
import com.example.data.StreamChannel
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFloodlight
import com.example.ui.theme.TurfCard

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelEditorSheet(
    editingChannel: StreamChannel?,
    onSave: (
        editingId: String?,
        title: String,
        url: String,
        category: StreamCategory,
        userAgent: String,
        referer: String,
        origin: String,
        logoUrl: String,
        notes: String,
        favorite: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current

    var title by remember(editingChannel) { mutableStateOf(editingChannel?.title.orEmpty()) }
    var url by remember(editingChannel) { mutableStateOf(editingChannel?.url.orEmpty()) }
    var category by remember(editingChannel) {
        mutableStateOf(editingChannel?.categoryEnum ?: StreamCategory.MATCH)
    }
    var userAgent by remember(editingChannel) { mutableStateOf(editingChannel?.userAgent.orEmpty()) }
    var referer by remember(editingChannel) { mutableStateOf(editingChannel?.referer.orEmpty()) }
    var origin by remember(editingChannel) { mutableStateOf(editingChannel?.origin.orEmpty()) }
    var logoUrl by remember(editingChannel) { mutableStateOf(editingChannel?.logoUrl.orEmpty()) }
    var notes by remember(editingChannel) { mutableStateOf(editingChannel?.notes.orEmpty()) }
    var favorite by remember(editingChannel) { mutableStateOf(editingChannel?.favorite ?: false) }
    var showHeaders by remember(editingChannel) {
        mutableStateOf(editingChannel?.hasCustomHeaders == true)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TurfCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingChannel == null) "إضافة مباراة أو قناة m3u8" else "تعديل بيانات القناة",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(120)
                    validationError = null
                },
                label = { Text("عنوان المباراة أو القناة") },
                placeholder = { Text("مثال: القمة الأوروبية - القناة 1") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input")
            )

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it.take(1000)
                        validationError = null
                    },
                    label = { Text("رابط البث (.m3u8)") },
                    placeholder = { Text("https://example.com/live/stream.m3u8") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = {
                            clipboard.getText()?.text?.let { url = it.trim().take(1000) }
                        }) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = "لصق الرابط")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_url_input")
                )
            }

            Text(
                text = "التصنيف",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StreamCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.arabicLabel) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldContainer,
                            selectedLabelColor = EmeraldFloodlight
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "إضافة للمفضلة",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(checked = favorite, onCheckedChange = { favorite = it })
            }

            TextButton(onClick = { showHeaders = !showHeaders }) {
                Text(
                    text = if (showHeaders) "إخفاء الترويسات المتقدمة (HTTP Headers)" else "إظهار الترويسات المتقدمة (User-Agent / Referer)",
                    color = EmeraldFloodlight
                )
            }

            if (showHeaders) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = userAgent,
                            onValueChange = { userAgent = it.take(300) },
                            label = { Text("User-Agent (اختياري)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = referer,
                            onValueChange = { referer = it.take(500) },
                            label = { Text("Referer (اختياري)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = origin,
                            onValueChange = { origin = it.take(300) },
                            label = { Text("Origin (اختياري)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = logoUrl,
                            onValueChange = { logoUrl = it.take(500) },
                            label = { Text("رابط الشعار (اختياري)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(500) },
                label = { Text("ملاحظات (اختياري)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("إلغاء")
                }
                Button(
                    onClick = {
                        val cleanTitle = title.trim()
                        val cleanUrl = url.trim().substringBefore('|').trim()
                        when {
                            cleanTitle.isEmpty() -> validationError = "يرجى إدخال عنوان القناة أو المباراة"
                            !(cleanUrl.startsWith("http://", true) || cleanUrl.startsWith("https://", true)) ||
                                cleanUrl.length < 10 -> {
                                validationError = "يرجى إدخال رابط يبدأ بـ http:// أو https://"
                            }
                            else -> onSave(
                                editingChannel?.id,
                                cleanTitle,
                                url.trim(),
                                category,
                                userAgent,
                                referer,
                                origin,
                                logoUrl,
                                notes,
                                favorite
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldFloodlight,
                        contentColor = Color(0xFF022114)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(2f)
                        .height(50.dp)
                        .testTag("editor_save_button")
                ) {
                    Text(if (editingChannel == null) "حفظ القناة" else "حفظ التعديلات")
                }
            }
        }
    }
}
