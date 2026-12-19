package com.example.ui.player

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.AudioTrackOption
import com.example.data.StreamDiagnostics
import com.example.data.UiState
import com.example.data.VideoQualityOption
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.EmeraldFloodlight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.TurfCard
import com.example.ui.theme.TurfOutline

@Composable
fun LivePulseBadge(
    isLive: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val bgColor = if (isLive) LiveCrimson else Color(0xFF23372F)
    val dotColor = if (isLive) Color.White else EmeraldFloodlight
    val text = if (isLive) "مباشر" else "HLS"

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor.copy(alpha = if (isLive) 0.92f else 0.85f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(if (isLive) pulseAlpha else 1f)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
    }
}

@Composable
fun DiagnosticsStrip(
    diagnostics: StreamDiagnostics,
    aspectLabel: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TurfCard,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, TurfOutline.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiagnosticChip(
                    label = "RES",
                    value = if (diagnostics.height > 0) "${diagnostics.width}×${diagnostics.height}" else "AUTO"
                )
                DiagnosticChip(
                    label = "BITRATE",
                    value = if (diagnostics.bitrateKbps > 0) "${diagnostics.bitrateKbps} kbps" else "—"
                )
                DiagnosticChip(
                    label = "BUF",
                    value = "${diagnostics.bufferedSeconds}s"
                )
                DiagnosticChip(
                    label = "FIT",
                    value = aspectLabel
                )
            }
        }
    }
}

@Composable
private fun DiagnosticChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = EmeraldFloodlight
        )
    }
}

@Composable
fun StreamErrorOverlay(
    errorMessage: String,
    diagnosisState: UiState<String>,
    onRetry: () -> Unit,
    onDiagnose: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color(0xEE060D0A))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = LiveCrimson,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "تعذر تشغيل البث",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldFloodlight,
                        contentColor = Color(0xFF022114)
                    ),
                    modifier = Modifier.testTag("player_retry_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إعادة المحاولة")
                }
                OutlinedButton(
                    onClick = onDiagnose,
                    enabled = diagnosisState !is UiState.Loading,
                    modifier = Modifier.testTag("player_diagnose_ai_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تشخيص بـ Gemini")
                }
            }
            if (diagnosisState !is UiState.Idle) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = TurfCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BroadcastAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = BroadcastAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "تشخيص Gemini الذكي",
                                style = MaterialTheme.typography.labelLarge,
                                color = BroadcastAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        when (diagnosisState) {
                            UiState.Loading -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = BroadcastAmber,
                                strokeWidth = 2.dp
                            )
                            is UiState.Streaming -> Text(
                                text = diagnosisState.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            is UiState.Success -> Text(
                                text = diagnosisState.data,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            is UiState.Error -> Text(
                                text = diagnosisState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = LiveCrimson
                            )
                            UiState.Idle -> Unit
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "إغلاق المشغل", tint = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QualitySelectorSheet(
    options: List<VideoQualityOption>,
    isAutoSelected: Boolean,
    onSelectAuto: () -> Unit,
    onSelectTrack: (VideoQualityOption) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TurfCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "جودة الفيديو (HLS)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            TrackOptionRow(
                title = "تلقائي (متكيف مع سرعة الإنترنت)",
                subtitle = "AUTO ABR",
                selected = isAutoSelected,
                onClick = {
                    onSelectAuto()
                    onDismiss()
                }
            )
            options.forEach { opt ->
                HorizontalDivider(color = TurfOutline.copy(alpha = 0.45f))
                val kbps = opt.bitrateBps / 1000
                TrackOptionRow(
                    title = opt.label,
                    subtitle = if (kbps > 0) "${opt.width}×${opt.height} • $kbps kbps" else "${opt.width}×${opt.height}",
                    selected = !isAutoSelected && opt.selected,
                    onClick = {
                        onSelectTrack(opt)
                        onDismiss()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioTrackSelectorSheet(
    options: List<AudioTrackOption>,
    onSelectTrack: (AudioTrackOption) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TurfCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "المسار الصوتي / التعليق",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (options.isEmpty()) {
                Text(
                    text = "لا توجد مسارات صوتية بديلة في هذا البث.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                options.forEachIndexed { idx, opt ->
                    if (idx > 0) HorizontalDivider(color = TurfOutline.copy(alpha = 0.45f))
                    TrackOptionRow(
                        title = opt.label,
                        subtitle = opt.language.uppercase().ifBlank { "AUDIO" },
                        selected = opt.selected,
                        onClick = {
                            onSelectTrack(opt)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) EmeraldFloodlight else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "محدد",
                tint = EmeraldFloodlight,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
