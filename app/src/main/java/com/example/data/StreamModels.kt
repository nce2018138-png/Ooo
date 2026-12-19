package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StreamCategory(val arabicLabel: String) {
    MATCH("مباريات"),
    SPORTS("قنوات رياضية"),
    UCL("دوري أبطال"),
    LOCAL("دوريات محلية"),
    OTHER("أخرى");

    companion object {
        fun fromRaw(raw: String?): StreamCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class StreamChannel(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val category: String = StreamCategory.MATCH.name,
    val userAgent: String = "",
    val referer: String = "",
    val origin: String = "",
    val logoUrl: String = "",
    val favorite: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: StreamCategory
        get() = StreamCategory.fromRaw(category)

    val hasCustomHeaders: Boolean
        get() = userAgent.isNotBlank() || referer.isNotBlank() || origin.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class WatchHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val category: String = StreamCategory.OTHER.name,
    val userAgent: String = "",
    val referer: String = "",
    val origin: String = "",
    @ServerTimestamp val lastPlayedAt: Timestamp? = null
) {
    val categoryEnum: StreamCategory
        get() = StreamCategory.fromRaw(category)
}

data class ActiveStreamRequest(
    val title: String,
    val url: String,
    val category: StreamCategory = StreamCategory.MATCH,
    val userAgent: String = "",
    val referer: String = "",
    val origin: String = "",
    val logoUrl: String = "",
    val savedChannelId: String? = null
)

data class ParsedM3uEntry(
    val id: String,
    val title: String,
    val url: String,
    val groupTitle: String = "",
    val logoUrl: String = "",
    val userAgent: String = "",
    val referer: String = "",
    val origin: String = "",
    val category: StreamCategory = StreamCategory.SPORTS,
    val selected: Boolean = true
)

data class VideoQualityOption(
    val label: String,
    val width: Int,
    val height: Int,
    val bitrateBps: Int,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean
)

data class AudioTrackOption(
    val label: String,
    val language: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean
)

data class StreamDiagnostics(
    val isLive: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val bitrateKbps: Int = 0,
    val bufferedSeconds: Long = 0L,
    val liveOffsetMs: Long = 0L,
    val fps: Float = 0f
)

data class PlayerPreferences(
    val defaultUserAgent: String = "KooraLive/1.0 (Android; HLS)",
    val autoHideControlsSec: Int = 4,
    val defaultAspectMode: Int = 0, // 0=Fit, 1=Fill, 2=Zoom
    val keepScreenOn: Boolean = true
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Streaming(val text: String) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object PublicTestStreams {
    const val MUX_TEST_URL = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
    const val MUX_TEST_TITLE = "تجربة المشغل (HLS Adaptive)"
}
