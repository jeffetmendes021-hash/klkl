package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Channel
import com.example.data.Comment
import com.example.data.CommentTranslator
import com.example.data.Subscription
import com.example.data.Video
import com.example.data.WatchHistoryEntry
import com.example.data.YouTubeDataService
import com.example.data.YouTubePublicCatalog
import com.example.data.YouTubePublicFeedService
import com.example.data.YouTubeSearchResult
import com.example.data.YouVideoRepository
import com.example.security.ApiSecurityGuard
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MainTab {
    HOME,
    SHORTS,
    UPLOAD,
    SUBSCRIPTIONS,
    PROFILE
}

enum class CommentSort {
    NEWEST,
    TOP
}

data class PlayerState(
    val activeVideoId: String? = null,
    val minimized: Boolean = false,
    val ambientGlowEnabled: Boolean = true,
    val autoplayNext: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val commentsExpanded: Boolean = false,
    val seekRequestSeconds: Int? = null,
    val seekRequestNonce: Long = 0L
)

const val GUEST_SUBSCRIBE_LOGIN_TOKEN = "__guest_subscribe_login__"

@OptIn(ExperimentalCoroutinesApi::class)
class YouVideoViewModel(
    private val repository: YouVideoRepository,
    val currentUserId: String,
    val isGuest: Boolean = false
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedCategory = MutableStateFlow("Todos")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchOpen = MutableStateFlow(false)
    val searchOpen: StateFlow<Boolean> = _searchOpen.asStateFlow()

    private val _selectedCreatorChannelId = MutableStateFlow<String?>(null)
    val selectedCreatorChannelId: StateFlow<String?> = _selectedCreatorChannelId.asStateFlow()

    private val _subscriptionFilterChannelId = MutableStateFlow<String?>(null)
    val subscriptionFilterChannelId: StateFlow<String?> = _subscriptionFilterChannelId.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val _commentSort = MutableStateFlow(CommentSort.NEWEST)
    val commentSort: StateFlow<CommentSort> = _commentSort.asStateFlow()

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _isSeeding = MutableStateFlow(false)
    val isSeeding: StateFlow<Boolean> = _isSeeding.asStateFlow()

    private val _isPostingComment = MutableStateFlow(false)
    val isPostingComment: StateFlow<Boolean> = _isPostingComment.asStateFlow()

    private val _translatedComments = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedComments: StateFlow<Map<String, String>> = _translatedComments.asStateFlow()

    private val _translatingCommentIds = MutableStateFlow<Set<String>>(emptySet())
    val translatingCommentIds: StateFlow<Set<String>> = _translatingCommentIds.asStateFlow()

    private val _translationCache = mutableMapOf<String, String>()
    private val _localExternalCommentsByVideo = MutableStateFlow<Map<String, List<Comment>>>(emptyMap())

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage = _toastMessage.asSharedFlow()

    val isYouTubeApiConfigured: Boolean = YouTubeDataService.isConfigured()
    val hasInvalidYouTubeKeyFormat: Boolean = ApiSecurityGuard.hasInvalidKeyFormat()

    private val _publicYouTubeCatalog = MutableStateFlow(
        YouTubePublicFeedService.getInitialCatalog()
    )
    val publicYouTubeCatalog: StateFlow<YouTubePublicCatalog> = _publicYouTubeCatalog.asStateFlow()

    private val _isLoadingPublicYouTube = MutableStateFlow(false)
    val isLoadingPublicYouTube: StateFlow<Boolean> = _isLoadingPublicYouTube.asStateFlow()

    private val _youtubeSearchResults = MutableStateFlow(YouTubeSearchResult())
    val youtubeSearchResults: StateFlow<YouTubeSearchResult> = _youtubeSearchResults.asStateFlow()

    private val _isSearchingYouTube = MutableStateFlow(false)
    val isSearchingYouTube: StateFlow<Boolean> = _isSearchingYouTube.asStateFlow()

    private val _youtubeError = MutableStateFlow<String?>(null)
    val youtubeError: StateFlow<String?> = _youtubeError.asStateFlow()

    private val _youtubeTrending = MutableStateFlow<List<Video>>(emptyList())
    val youtubeTrending: StateFlow<List<Video>> = _youtubeTrending.asStateFlow()

    private val _youtubeGamingVideos = MutableStateFlow<List<Video>>(emptyList())
    val youtubeGamingVideos: StateFlow<List<Video>> = _youtubeGamingVideos.asStateFlow()

    private val _youtubeShorts = MutableStateFlow<List<Video>>(emptyList())
    val youtubeShorts: StateFlow<List<Video>> = _youtubeShorts.asStateFlow()

    private val _youtubePopularChannels = MutableStateFlow<List<Channel>>(emptyList())
    val youtubePopularChannels: StateFlow<List<Channel>> = _youtubePopularChannels.asStateFlow()

    private val _hydratedChannelMap = MutableStateFlow<Map<String, Channel>>(emptyMap())
    val hydratedChannelMap: StateFlow<Map<String, Channel>> = _hydratedChannelMap.asStateFlow()

    private val _youtubeCategoryVideos = MutableStateFlow<List<Video>>(emptyList())
    val youtubeCategoryVideos: StateFlow<List<Video>> = _youtubeCategoryVideos.asStateFlow()

    private val _focusedShortId = MutableStateFlow<String?>(null)
    val focusedShortId: StateFlow<String?> = _focusedShortId.asStateFlow()

    private val _shortsTopic = MutableStateFlow("Todos")
    val shortsTopic: StateFlow<String> = _shortsTopic.asStateFlow()

    private val _activeShortCommentsVideoId = MutableStateFlow<String?>(null)
    val activeShortCommentsVideoId: StateFlow<String?> = _activeShortCommentsVideoId.asStateFlow()

    private val _selectedYouTubeChannel = MutableStateFlow<Channel?>(null)
    val selectedYouTubeChannel: StateFlow<Channel?> = _selectedYouTubeChannel.asStateFlow()

    private val _selectedYouTubeChannelVideos = MutableStateFlow<List<Video>>(emptyList())
    val selectedYouTubeChannelVideos: StateFlow<List<Video>> = _selectedYouTubeChannelVideos.asStateFlow()

    private val _isLoadingYouTubeChannel = MutableStateFlow(false)
    val isLoadingYouTubeChannel: StateFlow<Boolean> = _isLoadingYouTubeChannel.asStateFlow()

    private val _lastOpenedExternalVideo = MutableStateFlow<Video?>(null)
    val lastOpenedExternalVideo: StateFlow<Video?> = _lastOpenedExternalVideo.asStateFlow()

    private var youtubeSearchJob: Job? = null
    private var youtubeChannelJob: Job? = null
    private var youtubeCategoryJob: Job? = null
    private var youtubeShortsJob: Job? = null

    // In-memory state for the sample/visitor account (zero Firestore access while unauthenticated)
    private val _guestChannel = MutableStateFlow(
        Channel(
            id = currentUserId,
            ownerId = currentUserId,
            name = "Conta Exemplo",
            handle = "@visitante",
            bio = "Conta exemplo local para testar o YouVideo. Entre com o Google para sincronizar na nuvem.",
            avatarPreset = "cyan",
            bannerPreset = "cinema"
        )
    )
    private val _guestLocalVideos = MutableStateFlow<List<Video>>(emptyList())
    private val _guestSubscribedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _guestLikedVideoIds = MutableStateFlow<Set<String>>(emptySet())
    private val _guestSavedVideoIds = MutableStateFlow<Set<String>>(emptySet())
    private val _guestLikedCommentIds = MutableStateFlow<Set<String>>(emptySet())
    private val _guestWatchHistory = MutableStateFlow<List<WatchHistoryEntry>>(emptyList())
    private val _guestCommentsByVideo = MutableStateFlow<Map<String, List<Comment>>>(emptyMap())

    // Core Firestore real-time streams (skipped in guest mode so no unauthenticated reads occur)
    val channelsState: StateFlow<UiState<List<Channel>>> = if (isGuest) {
        combine(_guestChannel, _publicYouTubeCatalog) { guest, catalog ->
            UiState.Success((listOf(guest) + catalog.channels).distinctBy { it.id })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(listOf(_guestChannel.value)))
    } else {
        repository.observeChannels().asUiState("Falha ao carregar canais.")
    }

    val videosState: StateFlow<UiState<List<Video>>> = if (isGuest) {
        _guestLocalVideos.map { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(emptyList()))
    } else {
        repository.observeVideos().asUiState("Falha ao carregar vídeos.")
    }

    val subscriptionsState: StateFlow<UiState<List<Subscription>>> = if (isGuest) {
        _guestSubscribedIds.map { ids ->
            UiState.Success(ids.map { Subscription(id = it, userId = currentUserId, channelId = it) })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(emptyList()))
    } else {
        repository.observeSubscriptions(currentUserId).asUiState("Falha ao carregar inscrições.")
    }

    val likedVideoIds: StateFlow<Set<String>> = if (isGuest) {
        _guestLikedVideoIds.asStateFlow()
    } else {
        repository.observeVideoLikes(currentUserId)
            .catchIgnoreCancellation(emptySet())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())
    }

    val savedVideoIds: StateFlow<Set<String>> = if (isGuest) {
        _guestSavedVideoIds.asStateFlow()
    } else {
        repository.observeSavedVideos(currentUserId)
            .catchIgnoreCancellation(emptySet())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())
    }

    val likedCommentIds: StateFlow<Set<String>> = if (isGuest) {
        _guestLikedCommentIds.asStateFlow()
    } else {
        repository.observeCommentLikes(currentUserId)
            .catchIgnoreCancellation(emptySet())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())
    }

    val watchHistory: StateFlow<List<WatchHistoryEntry>> = if (isGuest) {
        _guestWatchHistory.asStateFlow()
    } else {
        repository.observeWatchHistory(currentUserId)
            .catchIgnoreCancellation(emptyList())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())
    }

    val subscribedChannelIds: StateFlow<Set<String>> = subscriptionsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.map { it.channelId }.toSet()
                else -> emptySet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val myChannel: StateFlow<Channel?> = if (isGuest) {
        _guestChannel.asStateFlow()
    } else {
        channelsState
            .map { state ->
                when (state) {
                    is UiState.Success -> state.data.firstOrNull { it.id == currentUserId }
                    else -> null
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)
    }

    val activeCommentsState: StateFlow<UiState<List<Comment>>> = combine(
        _playerState.map { it.activeVideoId },
        _commentSort
    ) { videoId, sort -> videoId to sort }
        .flatMapLatest { (videoId, sort) ->
            observeCommentsForAnyVideo(videoId, sort)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val activeShortCommentsState: StateFlow<UiState<List<Comment>>> = _activeShortCommentsVideoId
        .flatMapLatest { videoId ->
            observeCommentsForAnyVideo(videoId, CommentSort.TOP)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private fun observeCommentsForAnyVideo(videoId: String?, sort: CommentSort): Flow<UiState<List<Comment>>> {
        if (videoId.isNullOrBlank()) {
            return flowOf(UiState.Success(emptyList()))
        }
        if (isYouTubeVideoId(videoId)) {
            if (!isYouTubeApiConfigured) {
                val localSource = if (isGuest) _guestCommentsByVideo else _localExternalCommentsByVideo
                return localSource.map { map ->
                    val local = map[videoId].orEmpty()
                    val sorted = if (sort == CommentSort.TOP) local.sortedByDescending { it.likeCount } else local
                    UiState.Success(sorted)
                }
            }
            val remoteFlow: Flow<UiState<List<Comment>>> = flow {
                emit(UiState.Loading)
                YouTubeDataService.fetchVideoComments(videoId)
                    .onSuccess { list ->
                        emit(UiState.Success(list))
                    }
                    .onFailure { error ->
                        emit(UiState.Error(error.message ?: "Não foi possível carregar os comentários."))
                    }
            }
            val localOverlayFlow = if (isGuest) _guestCommentsByVideo else _localExternalCommentsByVideo
            return combine(remoteFlow, localOverlayFlow) { remoteState, localMap ->
                val local = localMap[videoId].orEmpty()
                when (remoteState) {
                    is UiState.Loading -> if (local.isNotEmpty()) UiState.Success(local) else UiState.Loading
                    is UiState.Error -> if (local.isNotEmpty()) UiState.Success(local) else remoteState
                    is UiState.Success -> {
                        val merged = (local + remoteState.data).distinctBy { it.id }
                        val sorted = if (sort == CommentSort.TOP) {
                            merged.sortedByDescending { it.likeCount }
                        } else merged
                        UiState.Success(sorted)
                    }
                }
            }
        }
        if (isGuest) {
            return _guestCommentsByVideo.map { map ->
                val local = map[videoId].orEmpty()
                val sorted = if (sort == CommentSort.TOP) local.sortedByDescending { it.likeCount } else local
                UiState.Success(sorted)
            }
        }
        return repository.observeComments(videoId)
            .map<List<Comment>, UiState<List<Comment>>> { list ->
                val sorted = when (sort) {
                    CommentSort.NEWEST -> list
                    CommentSort.TOP -> list.sortedWith(
                        compareByDescending<Comment> { it.likeCount }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                UiState.Success(sorted)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error((firestoreError ?: error).message ?: "Falha ao carregar comentários."))
            }
    }

    private var hasSeededOnce = false

    init {
        // Immediately load 26 verified live YouTube channels + real videos & Shorts (zero API key or login needed!)
        loadPublicYouTubeFeeds(forceRefresh = false)
        viewModelScope.launch {
            if (!isGuest) {
                repository.ensureUserProfileAndChannel().onFailure { error ->
                    _toastMessage.tryEmit(error.message ?: "Erro ao preparar seu canal.")
                }
                if (!hasSeededOnce) {
                    hasSeededOnce = true
                    repository.seedStarterCreatorsIfEmpty()
                }
            }
            if (isYouTubeApiConfigured) {
                loadAllYouTubeLayers()
            }
        }
    }

    private fun isYouTubeChannelId(id: String): Boolean = id.startsWith("yt_")
    private fun isYouTubeVideoId(id: String): Boolean = id.startsWith("ytv_")

    fun loadPublicYouTubeFeeds(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _isLoadingPublicYouTube.value = true
            YouTubePublicFeedService.fetchAllPublicFeeds(
                forceRefresh = forceRefresh,
                onProgress = { partialCatalog ->
                    _publicYouTubeCatalog.value = partialCatalog
                }
            ).onSuccess { catalog ->
                _publicYouTubeCatalog.value = catalog
                if (_selectedCategory.value != "Todos") {
                    _youtubeCategoryVideos.value = (catalog.videos + catalog.shorts)
                        .filter { it.category.equals(_selectedCategory.value, ignoreCase = true) }
                        .sortedByDescending { it.viewCount }
                }
                hydrateChannelsByIds(catalog.channels.map { it.id })
            }
            _isLoadingPublicYouTube.value = false
        }
    }

    private fun hydrateChannelsByIds(channelIds: Collection<String>) {
        if (!isYouTubeApiConfigured) return
        val existing = _hydratedChannelMap.value
        val missing = channelIds
            .filter { it.startsWith("yt_") && existing[it]?.avatarUrl.isNullOrBlank() }
            .distinct()
        if (missing.isEmpty()) return
        viewModelScope.launch {
            YouTubeDataService.fetchChannelsByIds(missing).onSuccess { fetched ->
                if (fetched.isNotEmpty()) {
                    val updated = _hydratedChannelMap.value.toMutableMap()
                    fetched.forEach { ch -> updated[ch.id] = ch }
                    _hydratedChannelMap.value = updated
                    // Reflect real profile photos, handles, and subscriber counts on catalog channels
                    val curCatalog = _publicYouTubeCatalog.value
                    _publicYouTubeCatalog.value = curCatalog.copy(
                        channels = curCatalog.channels.map { ch -> updated[ch.id] ?: ch },
                        videos = curCatalog.videos.map { v ->
                            val av = updated[v.channelId]?.avatarUrl
                            if (!av.isNullOrBlank()) v.copy(channelAvatarUrl = av) else v
                        },
                        shorts = curCatalog.shorts.map { v ->
                            val av = updated[v.channelId]?.avatarUrl
                            if (!av.isNullOrBlank()) v.copy(channelAvatarUrl = av) else v
                        },
                        trendingVideos = curCatalog.trendingVideos.map { v ->
                            val av = updated[v.channelId]?.avatarUrl
                            if (!av.isNullOrBlank()) v.copy(channelAvatarUrl = av) else v
                        },
                        gamingVideos = curCatalog.gamingVideos.map { v ->
                            val av = updated[v.channelId]?.avatarUrl
                            if (!av.isNullOrBlank()) v.copy(channelAvatarUrl = av) else v
                        }
                    )
                }
            }
        }
    }

    private fun loadAllYouTubeLayers() {
        // Immediately hydrate real profile photos for all curated channels
        hydrateChannelsByIds(_publicYouTubeCatalog.value.channels.map { it.id })
        viewModelScope.launch {
            YouTubeDataService.fetchTrendingVideos("BR", maxResults = 14)
                .onSuccess { list ->
                    _youtubeTrending.value = list
                    hydrateChannelsByIds(list.map { it.channelId })
                }
                .onFailure { _youtubeError.value = it.message }
        }
        viewModelScope.launch {
            YouTubeDataService.fetchGamingVideos("BR", maxResults = 14)
                .onSuccess { list ->
                    _youtubeGamingVideos.value = list
                    hydrateChannelsByIds(list.map { it.channelId })
                }
        }
        viewModelScope.launch {
            YouTubeDataService.fetchYouTubeShorts(topic = "Todos", maxResults = 16)
                .onSuccess { list ->
                    _youtubeShorts.value = list
                    hydrateChannelsByIds(list.map { it.channelId })
                }
        }
        viewModelScope.launch {
            YouTubeDataService.fetchPopularChannels(maxResults = 12)
                .onSuccess { channels ->
                    _youtubePopularChannels.value = channels
                    val updated = _hydratedChannelMap.value.toMutableMap()
                    channels.forEach { if (!it.avatarUrl.isNullOrBlank()) updated[it.id] = it }
                    _hydratedChannelMap.value = updated
                }
        }
    }

    private fun loadYouTubeCategoryLayer(category: String) {
        youtubeCategoryJob?.cancel()
        if (category == "Todos") {
            _youtubeCategoryVideos.value = emptyList()
            return
        }
        val publicMatches = (_publicYouTubeCatalog.value.videos + _publicYouTubeCatalog.value.shorts)
            .filter { it.category.equals(category, ignoreCase = true) }
            .sortedByDescending { it.viewCount }
        _youtubeCategoryVideos.value = publicMatches

        val categoryId = YouTubeDataService.categoryIdFor(category)
        if (!isYouTubeApiConfigured || categoryId == null) return
        youtubeCategoryJob = viewModelScope.launch {
            YouTubeDataService.fetchTrendingVideos("BR", categoryId = categoryId, maxResults = 14)
                .onSuccess { apiVideos ->
                    _youtubeCategoryVideos.value = (apiVideos + publicMatches).distinctBy { it.id }
                    hydrateChannelsByIds(apiVideos.map { it.channelId })
                }
        }
    }

    private fun loadYouTubeShortsForTopic(topic: String) {
        youtubeShortsJob?.cancel()
        if (!isYouTubeApiConfigured) return
        youtubeShortsJob = viewModelScope.launch {
            YouTubeDataService.fetchYouTubeShorts(topic = topic, maxResults = 16)
                .onSuccess { fetched ->
                    _youtubeShorts.value = if (topic == "Todos") {
                        fetched
                    } else {
                        (fetched + _youtubeShorts.value).distinctBy { it.id }
                    }
                    hydrateChannelsByIds(fetched.map { it.channelId })
                }
        }
    }

    private fun triggerYouTubeSearch(query: String) {
        youtubeSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _youtubeSearchResults.value = YouTubeSearchResult()
            _isSearchingYouTube.value = false
            _youtubeError.value = null
            return
        }
        // Instant search across all 26 real YouTube channels + ~390 live videos & Shorts
        val localHits = YouTubePublicFeedService.searchCatalog(trimmed, _publicYouTubeCatalog.value)
        _youtubeSearchResults.value = localHits

        if (!isYouTubeApiConfigured) {
            _isSearchingYouTube.value = false
            _youtubeError.value = null
            return
        }
        youtubeSearchJob = viewModelScope.launch {
            delay(450L)
            _isSearchingYouTube.value = true
            _youtubeError.value = null
            YouTubeDataService.searchYouTube(trimmed, maxResults = 12)
                .onSuccess { result ->
                    val updated = _hydratedChannelMap.value.toMutableMap()
                    result.channels.forEach { if (!it.avatarUrl.isNullOrBlank()) updated[it.id] = it }
                    _hydratedChannelMap.value = updated
                    _youtubeSearchResults.value = YouTubeSearchResult(
                        channels = (result.channels + localHits.channels).distinctBy { it.id },
                        videos = (result.videos + localHits.videos).distinctBy { it.id },
                        shorts = (result.shorts + localHits.shorts).distinctBy { it.id }
                    )
                    hydrateChannelsByIds(
                        (result.videos + result.shorts).map { it.channelId }
                    )
                }
                .onFailure { error ->
                    _youtubeError.value = error.message ?: "Erro ao realizar a busca."
                }
            _isSearchingYouTube.value = false
        }
    }

    private fun loadYouTubeChannelProfile(channelId: String) {
        youtubeChannelJob?.cancel()
        val fallback = _youtubeSearchResults.value.channels.firstOrNull { it.id == channelId }
            ?: _youtubePopularChannels.value.firstOrNull { it.id == channelId }
            ?: _publicYouTubeCatalog.value.channels.firstOrNull { it.id == channelId }
        val existingVideos = (
            _publicYouTubeCatalog.value.videos +
                _publicYouTubeCatalog.value.shorts +
                _youtubeSearchResults.value.videos +
                _youtubeSearchResults.value.shorts
            ).filter { it.channelId == channelId }.distinctBy { it.id }

        _selectedYouTubeChannel.value = fallback
        _selectedYouTubeChannelVideos.value = existingVideos

        youtubeChannelJob = viewModelScope.launch {
            _isLoadingYouTubeChannel.value = true
            // Always load fresh public RSS feed for this channel (zero API key needed!)
            YouTubePublicFeedService.fetchChannelFeed(channelId)
                .onSuccess { feedVideos ->
                    if (feedVideos.isNotEmpty()) {
                        _selectedYouTubeChannelVideos.value = (feedVideos + existingVideos).distinctBy { it.id }
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                        if (fallback != null) {
                            _selectedYouTubeChannel.value = fallback.copy(
                                videoCount = maxOf(fallback.videoCount, feedVideos.size.toLong())
                            )
                        }
                    }
                }
            if (isYouTubeApiConfigured) {
                val detailsResult = YouTubeDataService.fetchChannelDetails(channelId)
                val videosResult = YouTubeDataService.fetchChannelVideos(channelId, maxResults = 16)
                detailsResult.getOrNull()?.let { fetched ->
                    _selectedYouTubeChannel.value = fetched
                }
                videosResult.onSuccess { vids ->
                    _selectedYouTubeChannelVideos.value = (vids + _selectedYouTubeChannelVideos.value).distinctBy { it.id }
                }
            }
            _isLoadingYouTubeChannel.value = false
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error((firestoreError ?: error).message ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun <T> Flow<T>.catchIgnoreCancellation(defaultValue: T): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(defaultValue)
        }

    // ---- Navigation & UI Actions ----

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        _selectedCreatorChannelId.value = null
        if (tab != MainTab.HOME && _playerState.value.activeVideoId != null) {
            _playerState.value = _playerState.value.copy(minimized = true, commentsExpanded = false)
        }
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
        loadYouTubeCategoryLayer(category)
    }

    fun selectShortsTopic(topic: String) {
        _shortsTopic.value = topic
        loadYouTubeShortsForTopic(topic)
    }

    fun openShort(video: Video) {
        // Keep Shorts strictly inside the vertical Shorts pager — never open the landscape long-video player!
        closePlayer()
        _selectedCreatorChannelId.value = null
        _activeShortCommentsVideoId.value = null
        _focusedShortId.value = video.id
        _selectedTab.value = MainTab.SHORTS
        if (isYouTubeVideoId(video.id) && _youtubeShorts.value.none { it.id == video.id }) {
            _youtubeShorts.value = listOf(video) + _youtubeShorts.value
        }
    }

    fun consumeFocusedShort() {
        _focusedShortId.value = null
    }

    fun openShortComments(video: Video) {
        _activeShortCommentsVideoId.value = video.id
    }

    fun closeShortComments() {
        _activeShortCommentsVideoId.value = null
    }

    fun setSearchOpen(open: Boolean) {
        _searchOpen.value = open
        if (!open) {
            _searchQuery.value = ""
            triggerYouTubeSearch("")
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        triggerYouTubeSearch(query)
    }

    fun openCreatorProfile(channelId: String) {
        if (_playerState.value.activeVideoId != null) {
            _playerState.value = _playerState.value.copy(minimized = true, commentsExpanded = false)
        }
        _selectedCreatorChannelId.value = channelId
        if (isYouTubeChannelId(channelId)) {
            loadYouTubeChannelProfile(channelId)
        } else {
            youtubeChannelJob?.cancel()
            _selectedYouTubeChannel.value = null
            _selectedYouTubeChannelVideos.value = emptyList()
            _isLoadingYouTubeChannel.value = false
        }
    }

    fun closeCreatorProfile() {
        _selectedCreatorChannelId.value = null
    }

    fun selectSubscriptionFilter(channelId: String?) {
        _subscriptionFilterChannelId.value = channelId
    }

    // ---- Player Controls ----

    fun openVideo(video: Video) {
        if (video.shortVideo) {
            openShort(video)
            return
        }
        val isNewVideo = _playerState.value.activeVideoId != video.id
        if (isYouTubeVideoId(video.id)) {
            _lastOpenedExternalVideo.value = video
        }
        _playerState.value = _playerState.value.copy(
            activeVideoId = video.id,
            minimized = false,
            commentsExpanded = false,
            seekRequestSeconds = null
        )
        if (isGuest && isNewVideo && video.id.isNotBlank()) {
            val now = Timestamp.now()
            val entry = WatchHistoryEntry(
                id = video.id,
                userId = currentUserId,
                videoId = video.id,
                createdAt = now,
                updatedAt = now
            )
            _guestWatchHistory.value = (listOf(entry) + _guestWatchHistory.value.filterNot { it.videoId == video.id }).take(30)
        } else if (!isGuest && isNewVideo && video.id.isNotBlank() && !isYouTubeVideoId(video.id)) {
            viewModelScope.launch {
                repository.registerVideoView(video.id)
            }
        }
    }

    fun minimizePlayer() {
        _playerState.value = _playerState.value.copy(minimized = true, commentsExpanded = false)
    }

    fun expandPlayer() {
        _playerState.value = _playerState.value.copy(minimized = false)
    }

    fun closePlayer() {
        _playerState.value = _playerState.value.copy(
            activeVideoId = null,
            minimized = false,
            commentsExpanded = false,
            seekRequestSeconds = null
        )
    }

    fun toggleAmbientGlow() {
        _playerState.value = _playerState.value.copy(
            ambientGlowEnabled = !_playerState.value.ambientGlowEnabled
        )
    }

    fun toggleAutoplay() {
        _playerState.value = _playerState.value.copy(
            autoplayNext = !_playerState.value.autoplayNext
        )
    }

    fun setPlaybackSpeed(speed: Float) {
        _playerState.value = _playerState.value.copy(playbackSpeed = speed)
    }

    fun setCommentsExpanded(expanded: Boolean) {
        _playerState.value = _playerState.value.copy(commentsExpanded = expanded)
    }

    fun setCommentSort(sort: CommentSort) {
        _commentSort.value = sort
    }

    fun requestSeekTo(seconds: Int) {
        _playerState.value = _playerState.value.copy(
            seekRequestSeconds = seconds.coerceAtLeast(0),
            seekRequestNonce = System.nanoTime()
        )
    }

    fun clearSeekRequest() {
        _playerState.value = _playerState.value.copy(seekRequestSeconds = null)
    }

    fun playNextVideo(currentVideoId: String) {
        val localVideos = (videosState.value as? UiState.Success)?.data ?: emptyList()
        val combined = (localVideos + _youtubeTrending.value + _publicYouTubeCatalog.value.videos + _youtubeSearchResults.value.videos)
            .distinctBy { it.id }
        if (combined.isEmpty()) return
        val index = combined.indexOfFirst { it.id == currentVideoId }
        if (index != -1 && index + 1 < combined.size) {
            openVideo(combined[index + 1])
        } else if (combined.first().id != currentVideoId) {
            openVideo(combined.first())
        }
    }

    // ---- Mutations ----

    fun seedShowcaseCreators() {
        if (_isSeeding.value) return
        viewModelScope.launch {
            _isSeeding.value = true
            loadPublicYouTubeFeeds(forceRefresh = true)
            if (isGuest) {
                _toastMessage.tryEmit("Feed ao vivo atualizado!")
            } else {
                repository.seedStarterCreatorsIfEmpty()
                    .onSuccess { count ->
                        _toastMessage.tryEmit(
                            if (count > 0) "Feed atualizado! $count vídeos em destaque + canais ao vivo."
                            else "Catálogo e vídeos ao vivo atualizados!"
                        )
                    }
                    .onFailure { error ->
                        _toastMessage.tryEmit(error.message ?: "Não foi possível carregar destaques.")
                    }
            }
            _isSeeding.value = false
        }
    }

    fun toggleSubscription(channel: Channel) {
        if (isGuest) {
            _toastMessage.tryEmit(GUEST_SUBSCRIBE_LOGIN_TOKEN)
            return
        }
        val currentlySubscribed = subscribedChannelIds.value.contains(channel.id)
        val isExternal = isYouTubeChannelId(channel.id)
        viewModelScope.launch {
            repository.toggleSubscription(channel, currentlySubscribed, isExternal = isExternal)
                .onSuccess { subscribed ->
                    _toastMessage.tryEmit(
                        if (subscribed) "Inscrito em ${channel.name}!"
                        else "Inscrição cancelada em ${channel.name}"
                    )
                }
                .onFailure { error ->
                    _toastMessage.tryEmit(error.message ?: "Erro ao atualizar inscrição.")
                }
        }
    }

    fun toggleVideoLike(videoId: String) {
        if (isGuest) {
            val current = _guestLikedVideoIds.value
            _guestLikedVideoIds.value = if (current.contains(videoId)) current - videoId else current + videoId
            return
        }
        val currentlyLiked = likedVideoIds.value.contains(videoId)
        val isExternal = isYouTubeVideoId(videoId)
        viewModelScope.launch {
            repository.toggleVideoLike(videoId, currentlyLiked, isExternal = isExternal)
                .onFailure { error ->
                    _toastMessage.tryEmit(error.message ?: "Não foi possível curtir o vídeo.")
                }
        }
    }

    fun toggleSavedVideo(videoId: String) {
        if (isGuest) {
            val current = _guestSavedVideoIds.value
            val added = !current.contains(videoId)
            _guestSavedVideoIds.value = if (added) current + videoId else current - videoId
            _toastMessage.tryEmit(
                if (added) "Salvo em Assistir mais tarde (sessão local)."
                else "Removido dos salvos."
            )
            return
        }
        val currentlySaved = savedVideoIds.value.contains(videoId)
        viewModelScope.launch {
            repository.toggleSavedVideo(videoId, currentlySaved)
                .onSuccess { saved ->
                    _toastMessage.tryEmit(
                        if (saved) "Salvo em Assistir mais tarde."
                        else "Removido dos salvos."
                    )
                }
                .onFailure { error ->
                    _toastMessage.tryEmit(error.message ?: "Erro ao salvar vídeo.")
                }
        }
    }

    private fun resolveAuthorChannel(): Channel? {
        myChannel.value?.let { return it }
        val user = Firebase.auth.currentUser ?: return null
        val displayName = user.displayName?.take(80)?.ifBlank { null }
            ?: user.email?.substringBefore("@")?.replaceFirstChar { it.uppercaseChar() }?.take(80)
            ?: "Você"
        val cleanHandle = "@" + displayName.lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .ifBlank { "youvideo" }
        return Channel(
            id = currentUserId,
            ownerId = currentUserId,
            name = displayName,
            handle = cleanHandle,
            avatarUrl = user.photoUrl?.toString(),
            avatarPreset = "crimson"
        )
    }

    fun postComment(
        videoId: String,
        text: String,
        youtubeAccessToken: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || _isPostingComment.value) return
        if (isGuest) {
            val author = _guestChannel.value
            val comment = Comment(
                id = "guest_c_${System.nanoTime()}",
                videoId = videoId,
                authorId = currentUserId,
                authorName = author.name,
                authorHandle = author.handle,
                authorAvatarPreset = author.avatarPreset,
                text = cleanText,
                likeCount = 0L,
                createdAt = Timestamp.now()
            )
            val currentMap = _guestCommentsByVideo.value
            val updated = listOf(comment) + currentMap[videoId].orEmpty()
            _guestCommentsByVideo.value = currentMap + (videoId to updated)
            onSuccess()
            _toastMessage.tryEmit("Comentário publicado na sessão local!")
            return
        }
        val authorChannel = resolveAuthorChannel() ?: run {
            _toastMessage.tryEmit("Entre na sua conta para publicar comentários.")
            return
        }
        if (isYouTubeVideoId(videoId)) {
            viewModelScope.launch {
                _isPostingComment.value = true
                if (!youtubeAccessToken.isNullOrBlank()) {
                    YouTubeDataService.postCommentToYouTube(videoId, cleanText, youtubeAccessToken)
                        .onSuccess { posted ->
                            val currentMap = _localExternalCommentsByVideo.value
                            _localExternalCommentsByVideo.value =
                                currentMap + (videoId to (listOf(posted) + currentMap[videoId].orEmpty()))
                            onSuccess()
                            _toastMessage.tryEmit("Comentário publicado no vídeo real!")
                        }
                        .onFailure { error ->
                            val fallbackComment = Comment(
                                id = "local_c_${System.nanoTime()}",
                                videoId = videoId,
                                authorId = currentUserId,
                                authorName = authorChannel.name,
                                authorHandle = authorChannel.handle,
                                authorAvatarUrl = authorChannel.avatarUrl,
                                authorAvatarPreset = authorChannel.avatarPreset,
                                text = cleanText,
                                likeCount = 0L,
                                createdAt = Timestamp.now()
                            )
                            val currentMap = _localExternalCommentsByVideo.value
                            _localExternalCommentsByVideo.value =
                                currentMap + (videoId to (listOf(fallbackComment) + currentMap[videoId].orEmpty()))
                            onSuccess()
                            _toastMessage.tryEmit(
                                "Salvo no app (${error.message ?: "falha ao enviar externamente"})."
                            )
                        }
                } else {
                    val localComment = Comment(
                        id = "local_c_${System.nanoTime()}",
                        videoId = videoId,
                        authorId = currentUserId,
                        authorName = authorChannel.name,
                        authorHandle = authorChannel.handle,
                        authorAvatarUrl = authorChannel.avatarUrl,
                        authorAvatarPreset = authorChannel.avatarPreset,
                        text = cleanText,
                        likeCount = 0L,
                        createdAt = Timestamp.now()
                    )
                    val currentMap = _localExternalCommentsByVideo.value
                    _localExternalCommentsByVideo.value =
                        currentMap + (videoId to (listOf(localComment) + currentMap[videoId].orEmpty()))
                    onSuccess()
                    _toastMessage.tryEmit("Comentário publicado!")
                }
                _isPostingComment.value = false
            }
            return
        }
        viewModelScope.launch {
            _isPostingComment.value = true
            repository.postComment(videoId, authorChannel, cleanText)
                .onSuccess {
                    onSuccess()
                    _toastMessage.tryEmit("Comentário publicado!")
                }
                .onFailure { error ->
                    _toastMessage.tryEmit(error.message ?: "Erro ao publicar comentário.")
                }
            _isPostingComment.value = false
        }
    }

    fun translateComment(commentId: String, text: String, targetLanguageTag: String) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        if (_translatingCommentIds.value.contains(commentId)) return

        val cacheKey = "$commentId|$targetLanguageTag"
        _translationCache[cacheKey]?.let { cached ->
            _translatedComments.value = _translatedComments.value + (commentId to cached)
            return
        }

        viewModelScope.launch {
            _translatingCommentIds.value = _translatingCommentIds.value + commentId
            CommentTranslator.translate(cleanText, targetLanguageTag)
                .onSuccess { translated ->
                    _translationCache[cacheKey] = translated
                    _translatedComments.value = _translatedComments.value + (commentId to translated)
                }
                .onFailure { error ->
                    _toastMessage.tryEmit(error.localizedMessage ?: "Não foi possível traduzir este comentário.")
                }
            _translatingCommentIds.value = _translatingCommentIds.value - commentId
        }
    }

    fun clearCommentTranslation(commentId: String) {
        _translatedComments.value = _translatedComments.value - commentId
    }

    fun toggleCommentLike(videoId: String, commentId: String) {
        if (isGuest) {
            val currentLiked = _guestLikedCommentIds.value
            val willLike = !currentLiked.contains(commentId)
            _guestLikedCommentIds.value = if (willLike) currentLiked + commentId else currentLiked - commentId
            val currentMap = _guestCommentsByVideo.value
            val list = currentMap[videoId].orEmpty().map { c ->
                if (c.id == commentId) c.copy(likeCount = (c.likeCount + if (willLike) 1L else -1L).coerceAtLeast(0L))
                else c
            }
            _guestCommentsByVideo.value = currentMap + (videoId to list)
            return
        }
        if (isYouTubeVideoId(videoId) || commentId.startsWith("local_c_")) return
        val currentlyLiked = likedCommentIds.value.contains(commentId)
        viewModelScope.launch {
            repository.toggleCommentLike(videoId, commentId, currentlyLiked)
                .onFailure { error ->
                    _toastMessage.tryEmit(error.message ?: "Erro ao curtir comentário.")
                }
        }
    }

    fun deleteComment(videoId: String, commentId: String) {
        if (isGuest) {
            val currentMap = _guestCommentsByVideo.value
            val list = currentMap[videoId].orEmpty().filterNot { it.id == commentId }
            _guestCommentsByVideo.value = currentMap + (videoId to list)
            _toastMessage.tryEmit("Comentário excluído.")
            return
        }
        if (commentId.startsWith("local_c_")) {
            val currentMap = _localExternalCommentsByVideo.value
            val list = currentMap[videoId].orEmpty().filterNot { it.id == commentId }
            _localExternalCommentsByVideo.value = currentMap + (videoId to list)
            _toastMessage.tryEmit("Comentário excluído.")
            return
        }
        if (isYouTubeVideoId(videoId)) return
        viewModelScope.launch {
            repository.deleteComment(videoId, commentId)
                .onSuccess { _toastMessage.tryEmit("Comentário excluído.") }
                .onFailure { error ->
                    _toastMessage.tryEmit(error.message ?: "Erro ao excluir comentário.")
                }
        }
    }

    fun publishVideo(
        title: String,
        description: String,
        category: String,
        videoUrl: String?,
        thumbnailUrl: String?,
        thumbnailPreset: String,
        durationSeconds: Long,
        accentColorHex: String,
        chapters: List<String>,
        shortVideo: Boolean,
        onSuccess: (String) -> Unit
    ) {
        if (isGuest) {
            val channel = _guestChannel.value
            val newId = "guest_v_${System.nanoTime()}"
            val newVideo = Video(
                id = newId,
                ownerId = currentUserId,
                channelId = channel.id,
                channelName = channel.name,
                channelHandle = channel.handle,
                channelAvatarPreset = channel.avatarPreset,
                title = title.trim(),
                description = description.trim(),
                category = category,
                videoUrl = videoUrl,
                thumbnailUrl = thumbnailUrl,
                thumbnailPreset = thumbnailPreset,
                durationSeconds = durationSeconds,
                accentColorHex = accentColorHex,
                chapters = chapters,
                shortVideo = shortVideo,
                createdAt = Timestamp.now()
            )
            _guestLocalVideos.value = listOf(newVideo) + _guestLocalVideos.value
            _guestChannel.value = channel.copy(videoCount = channel.videoCount + 1L)
            _toastMessage.tryEmit(
                if (shortVideo) "Short publicado na conta exemplo!"
                else "Vídeo publicado na conta exemplo!"
            )
            _selectedTab.value = if (shortVideo) MainTab.SHORTS else MainTab.HOME
            if (shortVideo) {
                _focusedShortId.value = newId
            }
            onSuccess(newId)
            return
        }
        val channel = myChannel.value ?: run {
            _toastMessage.tryEmit("Seu canal ainda está sendo criado. Tente novamente.")
            return
        }
        viewModelScope.launch {
            _isUploading.value = true
            repository.publishVideo(
                channel = channel,
                title = title,
                description = description,
                category = category,
                videoUrl = videoUrl,
                thumbnailUrl = thumbnailUrl,
                thumbnailPreset = thumbnailPreset,
                durationSeconds = durationSeconds,
                accentColorHex = accentColorHex,
                chapters = chapters,
                shortVideo = shortVideo
            ).onSuccess { newId ->
                _toastMessage.tryEmit("Vídeo publicado no YouVideo!")
                _selectedTab.value = MainTab.HOME
                onSuccess(newId)
            }.onFailure { error ->
                _toastMessage.tryEmit(error.message ?: "Erro ao publicar vídeo.")
            }
            _isUploading.value = false
        }
    }

    fun deleteVideo(video: Video) {
        if (isGuest) {
            if (_playerState.value.activeVideoId == video.id) {
                closePlayer()
            }
            _guestLocalVideos.value = _guestLocalVideos.value.filterNot { it.id == video.id }
            _guestChannel.value = _guestChannel.value.copy(
                videoCount = (_guestChannel.value.videoCount - 1L).coerceAtLeast(0L)
            )
            _toastMessage.tryEmit("Vídeo removido da conta exemplo.")
            return
        }
        viewModelScope.launch {
            if (_playerState.value.activeVideoId == video.id) {
                closePlayer()
            }
            repository.deleteVideo(video)
                .onSuccess { _toastMessage.tryEmit("Vídeo removido do canal.") }
                .onFailure { error ->
                    _toastMessage.tryEmit(error.message ?: "Erro ao remover vídeo.")
                }
        }
    }

    fun updateChannelProfile(
        channelId: String,
        name: String,
        handle: String,
        bio: String,
        avatarPreset: String,
        bannerPreset: String,
        onSuccess: () -> Unit
    ) {
        if (isGuest) {
            _guestChannel.value = _guestChannel.value.copy(
                name = name.trim().ifBlank { "Conta Exemplo" },
                handle = handle.trim().ifBlank { "@visitante" },
                bio = bio.trim(),
                avatarPreset = avatarPreset,
                bannerPreset = bannerPreset
            )
            _toastMessage.tryEmit("Perfil da conta exemplo atualizado!")
            onSuccess()
            return
        }
        viewModelScope.launch {
            repository.updateChannelProfile(channelId, name, handle, bio, avatarPreset, bannerPreset)
                .onSuccess {
                    _toastMessage.tryEmit("Perfil do canal atualizado!")
                    onSuccess()
                }
                .onFailure { error ->
                    _toastMessage.tryEmit(error.message ?: "Erro ao atualizar canal.")
                }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
