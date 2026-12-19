package com.example.ui.player

import android.content.pm.ActivityInfo
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.ActiveStreamRequest
import com.example.data.AudioTrackOption
import com.example.data.ChatMessage
import com.example.data.PlayerPreferences
import com.example.data.StreamDiagnostics
import com.example.data.UiState
import com.example.data.VideoQualityOption
import com.example.ui.auth.findActivity
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.EmeraldFloodlight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.TurfCard
import com.example.ui.theme.TurfOutline
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    request: ActiveStreamRequest,
    preferences: PlayerPreferences,
    diagnosisState: UiState<String>,
    chatMessages: List<ChatMessage>,
    streamingChatDraft: String,
    chatBusy: Boolean,
    onBack: () -> Unit,
    onSaveToLibrary: () -> Unit,
    onDiagnoseError: (String) -> Unit,
    onSendAiQuestion: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var isFullscreen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var aspectMode by remember(preferences.defaultAspectMode) { mutableIntStateOf(preferences.defaultAspectMode) }
    var errorMessage by remember(request.url) { mutableStateOf<String?>(null) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var diagnostics by remember { mutableStateOf(StreamDiagnostics()) }
    var videoOptions by remember { mutableStateOf<List<VideoQualityOption>>(emptyList()) }
    var audioOptions by remember { mutableStateOf<List<AudioTrackOption>>(emptyList()) }
    var isAutoQuality by remember { mutableStateOf(true) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var aiQuickQuestion by remember { mutableStateOf("") }

    // Manage screen wake lock & fullscreen orientation safely
    DisposableEffect(isFullscreen, preferences.keepScreenOn) {
        val window = activity?.window
        if (window != null) {
            if (preferences.keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            activity?.window?.let { w ->
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                WindowCompat.getInsetsController(w, w.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

    val exoPlayer = remember(request.url, request.userAgent, request.referer, request.origin) {
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        val dataSourceFactory = OkHttpDataSource.Factory(okHttp).apply {
            val resolvedUa = request.userAgent.ifBlank { preferences.defaultUserAgent }
            setUserAgent(resolvedUa)
            val headers = mutableMapOf<String, String>()
            if (request.referer.isNotBlank()) headers["Referer"] = request.referer
            if (request.origin.isNotBlank()) headers["Origin"] = request.origin
            if (headers.isNotEmpty()) setDefaultRequestProperties(headers)
        }

        val mediaItem = MediaItem.fromUri(request.url)
        val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
            .setAllowChunklessPreparation(true)
            .createMediaSource(mediaItem)

        ExoPlayer.Builder(context)
            .build()
            .apply {
                if (request.url.contains(".m3u8", ignoreCase = true) ||
                    request.url.contains("hls", ignoreCase = true) ||
                    request.url.contains("manifest", ignoreCase = true)
                ) {
                    setMediaSource(hlsSource)
                } else {
                    setMediaSource(hlsSource)
                }
                playWhenReady = true
                prepare()
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    errorMessage = null
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                diagnostics = diagnostics.copy(
                    width = videoSize.width,
                    height = videoSize.height
                )
            }

            override fun onTracksChanged(tracks: Tracks) {
                val vids = mutableListOf<VideoQualityOption>()
                val auds = mutableListOf<AudioTrackOption>()
                tracks.groups.forEachIndexed { gIdx, group ->
                    when (group.type) {
                        C.TRACK_TYPE_VIDEO -> {
                            for (tIdx in 0 until group.length) {
                                val fmt = group.getTrackFormat(tIdx)
                                if (group.isTrackSupported(tIdx) && fmt.height > 0) {
                                    vids.add(
                                        VideoQualityOption(
                                            label = "${fmt.height}p",
                                            width = fmt.width,
                                            height = fmt.height,
                                            bitrateBps = fmt.bitrate.coerceAtLeast(0),
                                            groupIndex = gIdx,
                                            trackIndex = tIdx,
                                            selected = group.isTrackSelected(tIdx)
                                        )
                                    )
                                }
                            }
                        }
                        C.TRACK_TYPE_AUDIO -> {
                            for (tIdx in 0 until group.length) {
                                val fmt = group.getTrackFormat(tIdx)
                                if (group.isTrackSupported(tIdx)) {
                                    val lang = fmt.language.orEmpty()
                                    val label = fmt.label ?: lang.ifBlank { "مسار صوتي ${tIdx + 1}" }
                                    auds.add(
                                        AudioTrackOption(
                                            label = label,
                                            language = lang,
                                            groupIndex = gIdx,
                                            trackIndex = tIdx,
                                            selected = group.isTrackSelected(tIdx)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                videoOptions = vids.sortedByDescending { it.height }
                audioOptions = auds
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMessage = "${error.errorCodeName}: ${error.message ?: "خطأ غير معروف في البث"}"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodic telemetry & clock refresh
    LaunchedEffect(exoPlayer) {
        while (true) {
            val isLive = exoPlayer.isCurrentMediaItemLive
            val bufMs = (exoPlayer.bufferedPosition - exoPlayer.currentPosition).coerceAtLeast(0L)
            val liveOffset = if (isLive) exoPlayer.currentLiveOffset.coerceAtLeast(0L) else 0L
            val bitrateKbps = (exoPlayer.videoFormat?.bitrate ?: 0).coerceAtLeast(0) / 1000
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            diagnostics = diagnostics.copy(
                isLive = isLive,
                bitrateKbps = bitrateKbps,
                bufferedSeconds = bufMs / 1000L,
                liveOffsetMs = liveOffset,
                fps = exoPlayer.videoFormat?.frameRate ?: 0f
            )
            delay(1000L)
        }
    }

    // Auto-hide controls while playing
    LaunchedEffect(controlsVisible, isPlaying, errorMessage) {
        if (controlsVisible && isPlaying && errorMessage == null) {
            delay(preferences.autoHideControlsSec * 1000L)
            controlsVisible = false
        }
    }

    val aspectLabel = when (aspectMode) {
        1 -> "FILL"
        2 -> "ZOOM"
        else -> "FIT"
    }

    val resizeMode = when (aspectMode) {
        1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchObsidian)
            .then(
                if (isFullscreen) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
            )
    ) {
        // Video Surface Container
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isFullscreen) Modifier.fillMaxHeight() else Modifier.aspectRatio(16f / 9f))
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { controlsVisible = !controlsVisible }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { playerView ->
                    playerView.player = exoPlayer
                    playerView.resizeMode = resizeMode
                },
                modifier = Modifier.fillMaxSize()
            )

            if (isBuffering && errorMessage == null) {
                CircularProgressIndicator(
                    color = EmeraldFloodlight,
                    modifier = Modifier
                        .size(44.dp)
                        .align(Alignment.Center)
                )
            }

            if (errorMessage != null) {
                StreamErrorOverlay(
                    errorMessage = errorMessage.orEmpty(),
                    diagnosisState = diagnosisState,
                    onRetry = {
                        errorMessage = null
                        isBuffering = true
                        exoPlayer.prepare()
                        exoPlayer.play()
                    },
                    onDiagnose = {
                        onDiagnoseError(errorMessage.orEmpty())
                    },
                    onClose = {
                        if (isFullscreen) isFullscreen = false else onBack()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible && errorMessage == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0xCC000000),
                                0.3f to Color(0x22000000),
                                0.7f to Color(0x22000000),
                                1.0f to Color(0xD9000000)
                            )
                        )
                ) {
                    // Top Bar Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (isFullscreen) isFullscreen = false else onBack() },
                            modifier = Modifier.testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "رجوع",
                                tint = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = request.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LivePulseBadge(isLive = diagnostics.isLive)
                        IconButton(
                            onClick = onSaveToLibrary,
                            modifier = Modifier.testTag("player_save_button")
                        ) {
                            Icon(
                                imageVector = if (request.savedChannelId != null) {
                                    Icons.Rounded.BookmarkAdded
                                } else {
                                    Icons.Rounded.BookmarkAdd
                                },
                                contentDescription = "حفظ القناة",
                                tint = if (request.savedChannelId != null) EmeraldFloodlight else Color.White
                            )
                        }
                    }

                    // Center Transport Controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!diagnostics.isLive && durationMs > 0) {
                            IconButton(
                                onClick = {
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Replay10,
                                    contentDescription = "تراجع 10 ثوانٍ",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(EmeraldFloodlight.copy(alpha = 0.92f))
                                .clickable {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                }
                                .testTag("player_play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                tint = Color(0xFF022114),
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        if (!diagnostics.isLive && durationMs > 0) {
                            IconButton(
                                onClick = {
                                    val target = exoPlayer.currentPosition + 10_000L
                                    exoPlayer.seekTo(target.coerceAtMost(durationMs))
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Forward10,
                                    contentDescription = "تقديم 10 ثوانٍ",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    // Bottom Bar Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (diagnostics.isLive) {
                            Surface(
                                color = if (diagnostics.liveOffsetMs > 8000L) BroadcastAmber else Color(0x55FFFFFF),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .clickable { exoPlayer.seekToDefaultPosition() }
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = if (diagnostics.liveOffsetMs > 8000L) "العودة للمباشر" else "على الهواء",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (diagnostics.liveOffsetMs > 8000L) Color.Black else Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        } else {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "${formatTime(currentPosMs)} / ${formatTime(durationMs)}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        IconButton(onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else 1f
                        }) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "إلغاء الكتم" else "كتم الصوت",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = { showQualitySheet = true },
                            modifier = Modifier.testTag("player_quality_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HighQuality,
                                contentDescription = "اختيار الجودة",
                                tint = Color.White
                            )
                        }

                        if (audioOptions.size > 1) {
                            IconButton(onClick = { showAudioSheet = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = "المسار الصوتي",
                                    tint = Color.White
                                )
                            }
                        }

                        IconButton(onClick = { aspectMode = (aspectMode + 1) % 3 }) {
                            Icon(
                                imageVector = Icons.Rounded.AspectRatio,
                                contentDescription = "نسبة العرض",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = { isFullscreen = !isFullscreen },
                            modifier = Modifier.testTag("player_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = if (isFullscreen) "إنهاء ملء الشاشة" else "ملء الشاشة",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Portrait Panel below Video: Diagnostics + Stream Info + Gemini Match Companion
        if (!isFullscreen) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DiagnosticsStrip(
                    diagnostics = diagnostics,
                    aspectLabel = aspectLabel
                )

                Surface(
                    color = TurfCard,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, TurfOutline.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = request.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = request.url,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (request.userAgent.isNotBlank() || request.referer.isNotBlank() || request.origin.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "مفعّل بترويسات HTTP مخصصة للبث",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldFloodlight
                            )
                        }
                    }
                }

                // Inline Gemini Companion Card
                Surface(
                    color = TurfCard,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldFloodlight.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = EmeraldFloodlight,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "المحلل الذكي للمباراة (Gemini)",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldFloodlight
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onSendAiQuestion("أعطني ملخصاً تكتيكياً ونقاط القوة والضعف المتوقعة في: ${request.title}")
                                },
                                enabled = !chatBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("تحليل سريع", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    onSendAiQuestion("ما أبرز الحلول لتقليل التقطيع في بث HLS/m3u8 مثل ${request.title}؟")
                                },
                                enabled = !chatBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("تحسين البث", maxLines = 1)
                            }
                        }

                        OutlinedTextField(
                            value = aiQuickQuestion,
                            onValueChange = { aiQuickQuestion = it },
                            placeholder = { Text("اسأل عن المباراة أو التشكيلة...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                if (aiQuickQuestion.isNotBlank()) {
                                    onSendAiQuestion(aiQuickQuestion)
                                    aiQuickQuestion = ""
                                }
                            },
                            enabled = !chatBusy && aiQuickQuestion.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldFloodlight,
                                contentColor = Color(0xFF022114)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (chatBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color(0xFF022114),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري التحليل...")
                            } else {
                                Text("اسأل Gemini")
                            }
                        }

                        val latestReply = streamingChatDraft.ifBlank {
                            chatMessages.lastOrNull { !it.isUser && it.id != "welcome" }?.text.orEmpty()
                        }
                        if (latestReply.isNotBlank()) {
                            Surface(
                                color = PitchObsidian.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = latestReply,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQualitySheet) {
        QualitySelectorSheet(
            options = videoOptions,
            isAutoSelected = isAutoQuality,
            onSelectAuto = {
                isAutoQuality = true
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .build()
            },
            onSelectTrack = { opt ->
                val group = exoPlayer.currentTracks.groups.getOrNull(opt.groupIndex) ?: return@QualitySelectorSheet
                isAutoQuality = false
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(
                        TrackSelectionOverride(group.mediaTrackGroup, listOf(opt.trackIndex))
                    )
                    .build()
            },
            onDismiss = { showQualitySheet = false }
        )
    }

    if (showAudioSheet) {
        AudioTrackSelectorSheet(
            options = audioOptions,
            onSelectTrack = { opt ->
                val group = exoPlayer.currentTracks.groups.getOrNull(opt.groupIndex) ?: return@AudioTrackSelectorSheet
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(
                        TrackSelectionOverride(group.mediaTrackGroup, listOf(opt.trackIndex))
                    )
                    .build()
            },
            onDismiss = { showAudioSheet = false }
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
