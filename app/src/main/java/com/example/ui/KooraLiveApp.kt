package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.PreferencesManager
import com.example.data.StreamChannel
import com.example.data.StreamRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.player.PlayerScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.ChannelEditorSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlaylistImportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFloodlight
import com.example.ui.theme.PitchDeep
import com.example.ui.theme.PitchObsidian
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("البث", Icons.Rounded.LiveTv, Icons.Outlined.LiveTv, "nav_home"),
    PLAYLISTS("القوائم", Icons.Rounded.PlaylistPlay, Icons.Outlined.PlaylistPlay, "nav_playlists"),
    AI("الذكاء", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
    SETTINGS("الإعدادات", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

@Composable
fun KooraLiveApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedShell(
                uid = user.uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    uid: String,
    displayName: String,
    email: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                MainViewModel(
                    userId = uid,
                    repository = StreamRepository(context.applicationContext),
                    preferencesManager = PreferencesManager(context.applicationContext)
                )
            }
        }
    )

    val channelsState by viewModel.channelsState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val activeStream by viewModel.activeStream.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val parsedEntries by viewModel.parsedEntries.collectAsStateWithLifecycle()
    val playlistBusy by viewModel.playlistBusy.collectAsStateWithLifecycle()
    val playlistAiState by viewModel.playlistAiState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val streamingChatDraft by viewModel.streamingChatDraft.collectAsStateWithLifecycle()
    val chatBusy by viewModel.chatBusy.collectAsStateWithLifecycle()
    val diagnosisState by viewModel.diagnosisState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var editorVisible by remember { mutableStateOf(false) }
    var editingChannel by remember { mutableStateOf<StreamChannel?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val currentStream = activeStream
    if (currentStream != null) {
        PlayerScreen(
            request = currentStream,
            preferences = preferences,
            diagnosisState = diagnosisState,
            chatMessages = chatMessages,
            streamingChatDraft = streamingChatDraft,
            chatBusy = chatBusy,
            onBack = { viewModel.closePlayer() },
            onSaveToLibrary = { viewModel.saveActiveStreamToLibrary() },
            onDiagnoseError = { errorText -> viewModel.diagnoseStreamError(currentStream, errorText) },
            onSendAiQuestion = { q -> viewModel.sendChatMessage(q) }
        )
        return
    }

    BackHandler(enabled = currentTab != MainTab.HOME) {
        currentTab = MainTab.HOME
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = PitchObsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentTab == MainTab.HOME) {
                    FloatingActionButton(
                        onClick = {
                            editingChannel = null
                            editorVisible = true
                        },
                        containerColor = EmeraldFloodlight,
                        contentColor = Color(0xFF022114),
                        shape = CircleShape,
                        modifier = Modifier.testTag("add_channel_fab")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "إضافة قناة أو مباراة")
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = PitchDeep,
                        tonalElevation = 0.dp
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldFloodlight,
                                    selectedTextColor = EmeraldFloodlight,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = PitchDeep,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldFloodlight,
                                    selectedTextColor = EmeraldFloodlight,
                                    indicatorColor = EmeraldContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            channelsState = channelsState,
                            searchQuery = searchQuery,
                            selectedFilter = selectedFilter,
                            onSearchChange = viewModel::setSearchQuery,
                            onFilterChange = viewModel::setSelectedFilter,
                            onPlayStream = viewModel::playStream,
                            onAddClick = {
                                editingChannel = null
                                editorVisible = true
                            },
                            onEditChannel = { ch ->
                                editingChannel = ch
                                editorVisible = true
                            },
                            onDeleteChannel = viewModel::deleteChannel,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenPlaylistsTab = { currentTab = MainTab.PLAYLISTS }
                        )
                        MainTab.PLAYLISTS -> PlaylistImportScreen(
                            parsedEntries = parsedEntries,
                            busy = playlistBusy,
                            aiState = playlistAiState,
                            onFetchUrl = viewModel::fetchAndParsePlaylist,
                            onParseRaw = viewModel::parseRawPlaylist,
                            onToggleSelect = viewModel::toggleParsedSelection,
                            onSelectAll = viewModel::setAllParsedSelected,
                            onClearParsed = viewModel::clearParsedPlaylist,
                            onImportSelected = viewModel::importSelectedParsedEntries,
                            onSmartCategorize = viewModel::smartCategorizeParsedWithGemini,
                            onPreviewPlay = viewModel::playStream
                        )
                        MainTab.AI -> AiAssistantScreen(
                            messages = chatMessages,
                            streamingDraft = streamingChatDraft,
                            isBusy = chatBusy,
                            onSendMessage = viewModel::sendChatMessage,
                            onClearChat = viewModel::clearChat
                        )
                        MainTab.SETTINGS -> SettingsScreen(
                            displayName = displayName,
                            email = email,
                            preferences = preferences,
                            historyState = historyState,
                            onUpdateDefaultUa = viewModel::updateDefaultUserAgent,
                            onUpdateAutoHideSec = viewModel::updateAutoHideSeconds,
                            onUpdateDefaultAspect = viewModel::updateDefaultAspectMode,
                            onUpdateKeepScreenOn = viewModel::updateKeepScreenOn,
                            onPlayStream = viewModel::playStream,
                            onClearHistory = viewModel::clearHistory,
                            onSignOut = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (editorVisible) {
        ChannelEditorSheet(
            editingChannel = editingChannel,
            onSave = { id, title, url, cat, ua, ref, origin, logo, notes, fav ->
                viewModel.saveChannel(
                    editingId = id,
                    title = title,
                    url = url,
                    category = cat,
                    userAgent = ua,
                    referer = ref,
                    origin = origin,
                    logoUrl = logo,
                    notes = notes,
                    favorite = fav,
                    onDone = { editorVisible = false }
                )
            },
            onDismiss = { editorVisible = false }
        )
    }
}
