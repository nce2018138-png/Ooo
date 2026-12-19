package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveStreamRequest
import com.example.data.ChatMessage
import com.example.data.GeminiMatchService
import com.example.data.M3uParser
import com.example.data.ParsedM3uEntry
import com.example.data.PlayerPreferences
import com.example.data.PreferencesManager
import com.example.data.StreamCategory
import com.example.data.StreamChannel
import com.example.data.StreamRepository
import com.example.data.UiState
import com.example.data.WatchHistoryItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val VM_TAG = "MainViewModel"

class MainViewModel(
    private val userId: String,
    private val repository: StreamRepository,
    private val preferencesManager: PreferencesManager,
    private val geminiService: GeminiMatchService = GeminiMatchService()
) : ViewModel() {

    val channelsState: StateFlow<UiState<List<StreamChannel>>> =
        repository.observeChannels(userId)
            .map<List<StreamChannel>, UiState<List<StreamChannel>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: "تعذر تحميل القنوات المحفوظة"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val historyState: StateFlow<UiState<List<WatchHistoryItem>>> =
        repository.observeHistory(userId)
            .map<List<WatchHistoryItem>, UiState<List<WatchHistoryItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: "تعذر تحميل سجل المشاهدة"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val preferences: StateFlow<PlayerPreferences> =
        preferencesManager.preferencesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = PlayerPreferences()
        )

    private val _activeStream = MutableStateFlow<ActiveStreamRequest?>(null)
    val activeStream: StateFlow<ActiveStreamRequest?> = _activeStream.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow<String>("ALL")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _parsedEntries = MutableStateFlow<List<ParsedM3uEntry>>(emptyList())
    val parsedEntries: StateFlow<List<ParsedM3uEntry>> = _parsedEntries.asStateFlow()

    private val _playlistBusy = MutableStateFlow(false)
    val playlistBusy: StateFlow<Boolean> = _playlistBusy.asStateFlow()

    private val _playlistAiState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val playlistAiState: StateFlow<UiState<String>> = _playlistAiState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                id = "welcome",
                isUser = false,
                text = "أهلاً بك في مساعد كورة لايف الذكي ⚽\nاسألني عن تحليل تكتيكي لمباراة، تشكيلات اللعب، أو ساعدني في تشخيص أي مشكلة في روابط m3u8."
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _chatBusy = MutableStateFlow(false)
    val chatBusy: StateFlow<Boolean> = _chatBusy.asStateFlow()

    private val _streamingChatDraft = MutableStateFlow("")
    val streamingChatDraft: StateFlow<String> = _streamingChatDraft.asStateFlow()

    private val _diagnosisState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val diagnosisState: StateFlow<UiState<String>> = _diagnosisState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun playStream(request: ActiveStreamRequest) {
        val (cleanUrl, pipeHeaders) = M3uParser.splitPipeHeaders(request.url)
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            _messages.tryEmit("يرجى إدخال رابط يبدأ بـ http:// أو https://")
            return
        }
        val normalized = request.copy(
            url = cleanUrl,
            userAgent = request.userAgent.ifBlank { pipeHeaders["user-agent"].orEmpty() },
            referer = request.referer.ifBlank { pipeHeaders["referer"] ?: pipeHeaders["referrer"].orEmpty() },
            origin = request.origin.ifBlank { pipeHeaders["origin"].orEmpty() }
        )
        _diagnosisState.value = UiState.Idle
        _activeStream.value = normalized
        viewModelScope.launch {
            repository.recordHistory(normalized)
        }
    }

    fun closePlayer() {
        _activeStream.value = null
        _diagnosisState.value = UiState.Idle
    }

    fun saveChannel(
        editingId: String?,
        title: String,
        url: String,
        category: StreamCategory,
        userAgent: String,
        referer: String,
        origin: String,
        logoUrl: String,
        notes: String,
        favorite: Boolean,
        onDone: () -> Unit = {}
    ) {
        val (cleanUrl, pipeHeaders) = M3uParser.splitPipeHeaders(url)
        val finalUa = userAgent.ifBlank { pipeHeaders["user-agent"].orEmpty() }
        val finalRef = referer.ifBlank { pipeHeaders["referer"] ?: pipeHeaders["referrer"].orEmpty() }
        val finalOrigin = origin.ifBlank { pipeHeaders["origin"].orEmpty() }

        viewModelScope.launch {
            val result = if (editingId.isNullOrBlank()) {
                repository.addChannel(
                    title = title,
                    url = cleanUrl,
                    category = category,
                    userAgent = finalUa,
                    referer = finalRef,
                    origin = finalOrigin,
                    logoUrl = logoUrl,
                    notes = notes,
                    favorite = favorite
                ).map { newId ->
                    if (_activeStream.value?.url == cleanUrl) {
                        _activeStream.value = _activeStream.value?.copy(savedChannelId = newId, title = title)
                    }
                }
            } else {
                repository.updateChannel(
                    channelId = editingId,
                    title = title,
                    url = cleanUrl,
                    category = category,
                    userAgent = finalUa,
                    referer = finalRef,
                    origin = finalOrigin,
                    logoUrl = logoUrl,
                    notes = notes,
                    favorite = favorite
                )
            }
            result.onSuccess {
                _messages.tryEmit(if (editingId == null) "تم حفظ القناة في حسابك" else "تم تحديث بيانات القناة")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذر حفظ القناة")
            }
        }
    }

    fun saveActiveStreamToLibrary() {
        val current = _activeStream.value ?: return
        if (current.savedChannelId != null) {
            _messages.tryEmit("هذه القناة محفوظة بالفعل")
            return
        }
        saveChannel(
            editingId = null,
            title = current.title,
            url = current.url,
            category = current.category,
            userAgent = current.userAgent,
            referer = current.referer,
            origin = current.origin,
            logoUrl = current.logoUrl,
            notes = "",
            favorite = false
        )
    }

    fun toggleFavorite(channel: StreamChannel) {
        viewModelScope.launch {
            repository.toggleFavorite(channel.id, !channel.favorite)
                .onFailure { _messages.tryEmit("تعذر تحديث المفضلة") }
        }
    }

    fun deleteChannel(channel: StreamChannel) {
        viewModelScope.launch {
            repository.deleteChannel(channel.id)
                .onSuccess { _messages.tryEmit("تم حذف القناة") }
                .onFailure { _messages.tryEmit("تعذر حذف القناة") }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
                .onSuccess { _messages.tryEmit("تم مسح سجل المشاهدة") }
                .onFailure { _messages.tryEmit("تعذر مسح السجل") }
        }
    }

    // --- M3U Playlist Importer ---

    fun parseRawPlaylist(rawText: String) {
        if (rawText.isBlank()) {
            _messages.tryEmit("يرجى لصق نص قائمة M3U أولاً")
            return
        }
        val entries = M3uParser.parse(rawText)
        _parsedEntries.value = entries
        _playlistAiState.value = UiState.Idle
        if (entries.isEmpty()) {
            _messages.tryEmit("لم يتم العثور على روابط صالحة داخل النص")
        } else {
            _messages.tryEmit("تم تحليل ${entries.size} قناة بنجاح")
        }
    }

    fun fetchAndParsePlaylist(url: String) {
        viewModelScope.launch {
            _playlistBusy.value = true
            _playlistAiState.value = UiState.Idle
            val fetchRes = M3uParser.fetchPlaylistText(url, preferences.value.defaultUserAgent)
            fetchRes.onSuccess { raw ->
                val entries = M3uParser.parse(raw)
                _parsedEntries.value = entries
                if (entries.isEmpty()) {
                    _messages.tryEmit("تم جلب الملف لكن لم توجد روابط http/m3u8 صالحة")
                } else {
                    _messages.tryEmit("تم استخراج ${entries.size} قناة من القائمة")
                }
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذر تحميل ملف القائمة")
            }
            _playlistBusy.value = false
        }
    }

    fun toggleParsedSelection(entryId: String) {
        _parsedEntries.value = _parsedEntries.value.map {
            if (it.id == entryId) it.copy(selected = !it.selected) else it
        }
    }

    fun setAllParsedSelected(selected: Boolean) {
        _parsedEntries.value = _parsedEntries.value.map { it.copy(selected = selected) }
    }

    fun clearParsedPlaylist() {
        _parsedEntries.value = emptyList()
        _playlistAiState.value = UiState.Idle
    }

    fun importSelectedParsedEntries() {
        val current = _parsedEntries.value
        if (current.none { it.selected }) {
            _messages.tryEmit("حدد قناة واحدة على الأقل للاستيراد")
            return
        }
        viewModelScope.launch {
            _playlistBusy.value = true
            repository.importChannelsBatch(current)
                .onSuccess { count ->
                    _messages.tryEmit("تم استيراد $count قناة إلى مكتبتك")
                    _parsedEntries.value = emptyList()
                    _playlistAiState.value = UiState.Idle
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "فشل استيراد القنوات")
                }
            _playlistBusy.value = false
        }
    }

    fun smartCategorizeParsedWithGemini() {
        val current = _parsedEntries.value
        if (current.isEmpty()) return
        viewModelScope.launch {
            _playlistAiState.value = UiState.Loading
            try {
                val updates = geminiService.categorizePlaylistEntries(current)
                if (updates.isEmpty()) {
                    _playlistAiState.value = UiState.Error("لم يُعد المساعد الذكي تصنيفات لهذه القائمة.")
                } else {
                    val mapByIndex = updates.associateBy { it.index }
                    _parsedEntries.value = current.mapIndexed { idx, entry ->
                        val update = mapByIndex[idx]
                        if (update != null) {
                            entry.copy(title = update.cleanTitle, category = update.category)
                        } else entry
                    }
                    _playlistAiState.value = UiState.Success("تم تنظيم وتصنيف ${updates.size} قناة بالذكاء الاصطناعي")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Gemini playlist categorization timed out", e)
                _playlistAiState.value = UiState.Error("انتهت مهلة التحليل الذكي. حاول مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Gemini playlist categorization failed", e)
                _playlistAiState.value = UiState.Error(e.localizedMessage ?: "تعذر التصنيف الذكي.")
            }
        }
    }

    // --- Gemini AI Match Companion ---

    fun sendChatMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _chatBusy.value) return

        val historySnapshot = _chatMessages.value
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = prompt
        )
        _chatMessages.value = historySnapshot + userMsg
        _chatBusy.value = true
        _streamingChatDraft.value = ""

        viewModelScope.launch {
            try {
                val fullText = geminiService.streamChatReply(
                    history = historySnapshot,
                    userPrompt = prompt,
                    onChunk = { draft -> _streamingChatDraft.value = draft }
                )
                if (fullText.isNotBlank()) {
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = fullText
                    )
                } else {
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = "لم يصل رد من المساعد الذكي. يرجى المحاولة مرة أخرى.",
                        isError = true
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Gemini chat timed out", e)
                _chatMessages.value = _chatMessages.value + ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = "انتهت مهلة الاستجابة. يرجى المحاولة مرة أخرى.",
                    isError = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Gemini chat failed", e)
                _chatMessages.value = _chatMessages.value + ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = e.localizedMessage ?: "حدث خطأ أثناء الاتصال بـ Gemini.",
                    isError = true
                )
            } finally {
                _streamingChatDraft.value = ""
                _chatBusy.value = false
            }
        }
    }

    fun clearChat() {
        _chatMessages.value = listOf(
            ChatMessage(
                id = "welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = "تم بدء محادثة جديدة. اسألني عن أي تحليل كروي أو مشكلة في روابط m3u8."
            )
        )
        _streamingChatDraft.value = ""
    }

    fun diagnoseStreamError(request: ActiveStreamRequest, errorSummary: String) {
        viewModelScope.launch {
            _diagnosisState.value = UiState.Loading
            try {
                val hasHeaders = request.userAgent.isNotBlank() ||
                    request.referer.isNotBlank() || request.origin.isNotBlank()
                val text = geminiService.streamDiagnosis(
                    streamTitle = request.title,
                    streamUrl = request.url,
                    errorSummary = errorSummary,
                    hasCustomHeaders = hasHeaders,
                    onChunk = { draft ->
                        if (draft.isNotEmpty()) {
                            _diagnosisState.value = UiState.Streaming(draft)
                        }
                    }
                )
                _diagnosisState.value = if (text.isNotBlank()) {
                    UiState.Success(text)
                } else {
                    UiState.Error("لم يرجع المساعد تشخيصاً للخطأ.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Gemini diagnosis timed out", e)
                _diagnosisState.value = UiState.Error("انتهت مهلة التشخيص الذكي. حاول مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Gemini diagnosis failed", e)
                _diagnosisState.value = UiState.Error(e.localizedMessage ?: "فشل التشخيص الذكي للخطأ.")
            }
        }
    }

    fun resetDiagnosis() {
        _diagnosisState.value = UiState.Idle
    }

    // --- Preferences ---

    fun updateDefaultUserAgent(value: String) {
        viewModelScope.launch { preferencesManager.updateDefaultUserAgent(value) }
    }

    fun updateAutoHideSeconds(seconds: Int) {
        viewModelScope.launch { preferencesManager.updateAutoHideSeconds(seconds) }
    }

    fun updateDefaultAspectMode(mode: Int) {
        viewModelScope.launch { preferencesManager.updateDefaultAspectMode(mode) }
    }

    fun updateKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.updateKeepScreenOn(enabled) }
    }
}
