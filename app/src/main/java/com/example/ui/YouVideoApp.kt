package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Subscriptions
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.Channel
import com.example.data.Video
import com.example.data.YouVideoRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutYouVideo
import com.example.ui.player.ExpandedVideoPlayerOverlay
import com.example.ui.player.MiniPlayerBar
import com.example.ui.screens.CreatorProfileScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavDestination(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val mainDestinations = listOf(
    NavDestination(MainTab.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(MainTab.SHORTS, R.string.nav_shorts, Icons.Rounded.LocalFireDepartment, Icons.Outlined.LocalFireDepartment, "nav_shorts"),
    NavDestination(MainTab.UPLOAD, R.string.nav_upload, Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline, "nav_upload"),
    NavDestination(MainTab.SUBSCRIPTIONS, R.string.nav_subscriptions, Icons.Rounded.Subscriptions, Icons.Outlined.Subscriptions, "nav_subscriptions"),
    NavDestination(MainTab.PROFILE, R.string.nav_profile, Icons.Rounded.AccountCircle, Icons.Outlined.AccountCircle, "nav_profile")
)

private const val GUEST_USER_ID = "__guest__"

@Composable
fun YouVideoRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null && !isGuestMode) {
        AuthScreen(
            onAuthSuccess = {
                isGuestMode = false
                currentUser = Firebase.auth.currentUser
            },
            onContinueAsGuest = {
                isGuestMode = true
            }
        )
    } else {
        val activeUserId = user?.uid ?: GUEST_USER_ID
        val isGuest = user == null
        key(activeUserId) {
            AuthenticatedYouVideoApp(
                currentUserId = activeUserId,
                isGuest = isGuest,
                onExitGuestToSignIn = { isGuestMode = false }
            )
        }
    }
}

@Composable
private fun AuthenticatedYouVideoApp(
    currentUserId: String,
    isGuest: Boolean,
    onExitGuestToSignIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: YouVideoViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                YouVideoViewModel(YouVideoRepository(db), currentUserId, isGuest = isGuest)
            }
        }
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchOpen by viewModel.searchOpen.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCreatorChannelId by viewModel.selectedCreatorChannelId.collectAsStateWithLifecycle()
    val subscriptionFilterChannelId by viewModel.subscriptionFilterChannelId.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val commentSort by viewModel.commentSort.collectAsStateWithLifecycle()
    val isUploading by viewModel.isUploading.collectAsStateWithLifecycle()
    val isSeeding by viewModel.isSeeding.collectAsStateWithLifecycle()

    val channelsState by viewModel.channelsState.collectAsStateWithLifecycle()
    val videosState by viewModel.videosState.collectAsStateWithLifecycle()
    val subscribedChannelIds by viewModel.subscribedChannelIds.collectAsStateWithLifecycle()
    val likedVideoIds by viewModel.likedVideoIds.collectAsStateWithLifecycle()
    val savedVideoIds by viewModel.savedVideoIds.collectAsStateWithLifecycle()
    val likedCommentIds by viewModel.likedCommentIds.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val myChannel by viewModel.myChannel.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val translatedComments by viewModel.translatedComments.collectAsStateWithLifecycle()
    val translatingCommentIds by viewModel.translatingCommentIds.collectAsStateWithLifecycle()
    val isPostingComment by viewModel.isPostingComment.collectAsStateWithLifecycle()
    val currentLanguageTag by AppLanguageManager.currentLanguageTag.collectAsStateWithLifecycle()

    val publicYouTubeCatalog by viewModel.publicYouTubeCatalog.collectAsStateWithLifecycle()
    val isLoadingPublicYouTube by viewModel.isLoadingPublicYouTube.collectAsStateWithLifecycle()
    val youtubeSearchResults by viewModel.youtubeSearchResults.collectAsStateWithLifecycle()
    val isSearchingYouTube by viewModel.isSearchingYouTube.collectAsStateWithLifecycle()
    val youtubeError by viewModel.youtubeError.collectAsStateWithLifecycle()
    val youtubeTrending by viewModel.youtubeTrending.collectAsStateWithLifecycle()
    val youtubeGamingVideos by viewModel.youtubeGamingVideos.collectAsStateWithLifecycle()
    val youtubeShorts by viewModel.youtubeShorts.collectAsStateWithLifecycle()
    val youtubePopularChannels by viewModel.youtubePopularChannels.collectAsStateWithLifecycle()
    val hydratedChannelMap by viewModel.hydratedChannelMap.collectAsStateWithLifecycle()
    val youtubeCategoryVideos by viewModel.youtubeCategoryVideos.collectAsStateWithLifecycle()
    val focusedShortId by viewModel.focusedShortId.collectAsStateWithLifecycle()
    val shortsTopic by viewModel.shortsTopic.collectAsStateWithLifecycle()
    val activeShortCommentsVideoId by viewModel.activeShortCommentsVideoId.collectAsStateWithLifecycle()
    val activeShortCommentsState by viewModel.activeShortCommentsState.collectAsStateWithLifecycle()
    val selectedYouTubeChannel by viewModel.selectedYouTubeChannel.collectAsStateWithLifecycle()
    val selectedYouTubeChannelVideos by viewModel.selectedYouTubeChannelVideos.collectAsStateWithLifecycle()
    val isLoadingYouTubeChannel by viewModel.isLoadingYouTubeChannel.collectAsStateWithLifecycle()
    val lastOpenedExternalVideo by viewModel.lastOpenedExternalVideo.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(isGuest) {
        viewModel.toastMessage.collect { msg ->
            if (msg == GUEST_SUBSCRIBE_LOGIN_TOKEN) {
                if (isGuest) {
                    snackbarHostState.showSnackbar(context.getString(R.string.msg_guest_subscribe_login))
                }
            } else {
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    val allChannels = (channelsState as? UiState.Success)?.data ?: emptyList()
    val allVideos = (videosState as? UiState.Success)?.data ?: emptyList()
    val avatarByChannelId = remember(hydratedChannelMap, youtubePopularChannels, youtubeSearchResults.channels, selectedYouTubeChannel) {
        buildMap {
            hydratedChannelMap.forEach { (id, ch) -> ch.avatarUrl?.takeIf { it.isNotBlank() }?.let { put(id, it) } }
            youtubePopularChannels.forEach { ch -> ch.avatarUrl?.takeIf { it.isNotBlank() }?.let { put(ch.id, it) } }
            youtubeSearchResults.channels.forEach { ch -> ch.avatarUrl?.takeIf { it.isNotBlank() }?.let { put(ch.id, it) } }
            selectedYouTubeChannel?.let { ch -> ch.avatarUrl?.takeIf { it.isNotBlank() }?.let { put(ch.id, it) } }
        }
    }
    fun List<Video>.withRealAvatars(): List<Video> =
        map { v ->
            val avatar = v.channelAvatarUrl?.takeIf { it.isNotBlank() } ?: avatarByChannelId[v.channelId]
            if (avatar != null && avatar != v.channelAvatarUrl) v.copy(channelAvatarUrl = avatar) else v
        }

    val mergedYouTubeTrending = remember(youtubeTrending, publicYouTubeCatalog.trendingVideos, avatarByChannelId) {
        (youtubeTrending + publicYouTubeCatalog.trendingVideos).distinctBy { it.id }.withRealAvatars()
    }
    val mergedYouTubeGaming = remember(youtubeGamingVideos, publicYouTubeCatalog.gamingVideos, avatarByChannelId) {
        (youtubeGamingVideos + publicYouTubeCatalog.gamingVideos).distinctBy { it.id }.withRealAvatars()
    }
    val mergedYouTubeShorts = remember(youtubeShorts, publicYouTubeCatalog.shorts, avatarByChannelId) {
        (youtubeShorts + publicYouTubeCatalog.shorts).distinctBy { it.id }.withRealAvatars()
    }
    val mergedYouTubeChannels = remember(youtubePopularChannels, publicYouTubeCatalog.channels, hydratedChannelMap) {
        (youtubePopularChannels + publicYouTubeCatalog.channels)
            .distinctBy { it.id }
            .map { ch ->
                val hydrated = hydratedChannelMap[ch.id]
                if (hydrated != null) {
                    ch.copy(
                        avatarUrl = hydrated.avatarUrl ?: ch.avatarUrl,
                        handle = hydrated.handle.ifBlank { ch.handle },
                        bio = hydrated.bio.ifBlank { ch.bio },
                        subscriberCount = maxOf(ch.subscriberCount, hydrated.subscriberCount),
                        videoCount = maxOf(ch.videoCount, hydrated.videoCount)
                    )
                } else ch
            }
    }
    val combinedVideos = remember(
        allVideos, mergedYouTubeTrending, mergedYouTubeGaming, publicYouTubeCatalog.videos,
        youtubeCategoryVideos, youtubeSearchResults.videos, selectedYouTubeChannelVideos, lastOpenedExternalVideo,
        avatarByChannelId
    ) {
        (allVideos + mergedYouTubeTrending + mergedYouTubeGaming + publicYouTubeCatalog.videos +
            youtubeCategoryVideos + youtubeSearchResults.videos + selectedYouTubeChannelVideos +
            listOfNotNull(lastOpenedExternalVideo))
            .distinctBy { it.id }
            .withRealAvatars()
    }
    val activeVideo = remember(combinedVideos, playerState.activeVideoId) {
        combinedVideos.firstOrNull { it.id == playerState.activeVideoId }
    }
    val activeVideoCreator = remember(allChannels, mergedYouTubeChannels, youtubeSearchResults.channels, selectedYouTubeChannel, activeVideo) {
        val targetChannelId = activeVideo?.channelId
        allChannels.firstOrNull { it.id == targetChannelId }
            ?: mergedYouTubeChannels.firstOrNull { it.id == targetChannelId }
            ?: youtubeSearchResults.channels.firstOrNull { it.id == targetChannelId }
            ?: selectedYouTubeChannel?.takeIf { it.id == targetChannelId }
    }
    val savedVideos = remember(combinedVideos, savedVideoIds) {
        combinedVideos.filter { savedVideoIds.contains(it.id) }
    }

    val onOpenExternalUrl: (String) -> Unit = { rawUrl ->
        runCatching {
            val uri = Uri.parse(rawUrl)
            if (uri.scheme == "https" || uri.scheme == "http") {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            }
        }
    }

    val onShareVideo: (Video) -> Unit = { video ->
        val urlPart = video.videoUrl?.takeIf { it.isNotBlank() }?.let { "\n$it" } ?: ""
        shareText(
            context,
            "Assista \"${video.title}\" por ${video.channelName} no YouVideo!$urlPart"
        )
    }

    val onShareChannel: (Channel) -> Unit = { channel ->
        val ytUrl = if (channel.id.startsWith("yt_")) "\nhttps://www.youtube.com/channel/${channel.id.removePrefix("yt_")}" else ""
        shareText(
            context,
            "Confira o canal ${channel.name} (${channel.handle}) no YouVideo!$ytUrl"
        )
    }

    val onSignOut: () -> Unit = {
        viewModel.closePlayer()
        if (isGuest) {
            onExitGuestToSignIn()
        } else {
            signOutYouVideo(credentialManager, scope)
        }
    }

    val showMiniPlayer = activeVideo != null && playerState.minimized
    val showFullPlayer = activeVideo != null && !playerState.minimized

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail && !showFullPlayer) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = showMiniPlayer,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut()
                            ) {
                                activeVideo?.let { video ->
                                    MiniPlayerBar(
                                        video = video,
                                        onExpand = viewModel::expandPlayer,
                                        onClose = viewModel::closePlayer
                                    )
                                }
                            }
                            NavigationBar(
                                containerColor = ObsidianSurface,
                                tonalElevation = 0.dp
                            ) {
                                mainDestinations.forEach { dest ->
                                    val selected = selectedCreatorChannelId == null && selectedTab == dest.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(dest.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = Color.White,
                                            selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                            indicatorColor = CrimsonSignal,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(dest.tag)
                                    )
                                }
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
                    if (useRail && !showFullPlayer) {
                        NavigationRail(
                            containerColor = ObsidianSurface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            mainDestinations.forEach { dest ->
                                val selected = selectedCreatorChannelId == null && selectedTab == dest.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        indicatorColor = CrimsonSignal,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val bottomExtra = if (showMiniPlayer && !useRail) 68.dp else 0.dp

                        if (selectedCreatorChannelId != null) {
                            val isExternalYt = selectedCreatorChannelId!!.startsWith("yt_")
                            val viewedChannel = if (isExternalYt) {
                                selectedYouTubeChannel
                                    ?: youtubeSearchResults.channels.firstOrNull { it.id == selectedCreatorChannelId }
                                    ?: mergedYouTubeChannels.firstOrNull { it.id == selectedCreatorChannelId }
                            } else {
                                allChannels.firstOrNull { it.id == selectedCreatorChannelId }
                            }
                            val viewedVideos = if (isExternalYt) selectedYouTubeChannelVideos else allVideos
                            CreatorProfileScreen(
                                channel = viewedChannel,
                                videos = viewedVideos,
                                savedVideos = savedVideos,
                                historyEntries = watchHistory,
                                allVideos = allVideos,
                                isOwnProfile = selectedCreatorChannelId == currentUserId,
                                subscribed = subscribedChannelIds.contains(selectedCreatorChannelId),
                                showBackButton = true,
                                savedVideoIds = savedVideoIds,
                                bottomContentPadding = bottomExtra,
                                onBack = viewModel::closeCreatorProfile,
                                onToggleSubscribe = viewModel::toggleSubscription,
                                onVideoClick = viewModel::openVideo,
                                onCreatorClick = viewModel::openCreatorProfile,
                                onToggleSave = viewModel::toggleSavedVideo,
                                onShareVideo = onShareVideo,
                                onShareChannel = onShareChannel,
                                onDeleteVideo = viewModel::deleteVideo,
                                onUpdateChannel = { name, handle, bio, avatarPreset, bannerPreset ->
                                    viewedChannel?.let {
                                        viewModel.updateChannelProfile(
                                            it.id, name, handle, bio, avatarPreset, bannerPreset
                                        ) {}
                                    }
                                },
                                onSignOut = onSignOut,
                                isExternalYouTubeChannel = isExternalYt,
                                isLoadingExternalChannel = isExternalYt && isLoadingYouTubeChannel,
                                onOpenExternalUrl = onOpenExternalUrl,
                                onShortClick = viewModel::openShort
                            )
                        } else {
                            when (selectedTab) {
                                MainTab.HOME -> HomeScreen(
                                    videosState = videosState,
                                    channels = allChannels,
                                    subscribedChannelIds = subscribedChannelIds,
                                    myChannel = myChannel,
                                    savedVideoIds = savedVideoIds,
                                    selectedCategory = selectedCategory,
                                    searchOpen = searchOpen,
                                    searchQuery = searchQuery,
                                    isSeeding = isSeeding,
                                    youtubeResults = youtubeSearchResults.copy(
                                        channels = youtubeSearchResults.channels.map { ch ->
                                            hydratedChannelMap[ch.id]?.let { h ->
                                                ch.copy(
                                                    avatarUrl = h.avatarUrl ?: ch.avatarUrl,
                                                    subscriberCount = maxOf(ch.subscriberCount, h.subscriberCount),
                                                    videoCount = maxOf(ch.videoCount, h.videoCount)
                                                )
                                            } ?: ch
                                        },
                                        videos = youtubeSearchResults.videos.withRealAvatars(),
                                        shorts = youtubeSearchResults.shorts.withRealAvatars()
                                    ),
                                    youtubeTrending = mergedYouTubeTrending,
                                    youtubeGamingVideos = mergedYouTubeGaming,
                                    youtubeShorts = mergedYouTubeShorts,
                                    youtubePopularChannels = mergedYouTubeChannels,
                                    youtubeCategoryVideos = youtubeCategoryVideos.withRealAvatars(),
                                    isSearchingYouTube = isSearchingYouTube || isLoadingPublicYouTube,
                                    youtubeError = youtubeError,
                                    isYouTubeApiConfigured = viewModel.isYouTubeApiConfigured,
                                    hasInvalidYouTubeKeyFormat = viewModel.hasInvalidYouTubeKeyFormat,
                                    bottomContentPadding = bottomExtra,
                                    onSelectCategory = viewModel::selectCategory,
                                    onSetSearchOpen = viewModel::setSearchOpen,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onVideoClick = viewModel::openVideo,
                                    onOpenShort = viewModel::openShort,
                                    onCreatorClick = viewModel::openCreatorProfile,
                                    onToggleSubscribe = viewModel::toggleSubscription,
                                    onToggleSave = viewModel::toggleSavedVideo,
                                    onShareVideo = onShareVideo,
                                    onSeedShowcase = viewModel::seedShowcaseCreators
                                )

                                MainTab.SHORTS -> ShortsScreen(
                                    videosState = videosState,
                                    externalShorts = mergedYouTubeShorts,
                                    channels = (allChannels + mergedYouTubeChannels + youtubeSearchResults.channels).distinctBy { it.id },
                                    subscribedChannelIds = subscribedChannelIds,
                                    likedVideoIds = likedVideoIds,
                                    savedVideoIds = savedVideoIds,
                                    likedCommentIds = likedCommentIds,
                                    currentUserId = currentUserId,
                                    focusedShortId = focusedShortId,
                                    onFocusedShortConsumed = viewModel::consumeFocusedShort,
                                    shortsTopic = shortsTopic,
                                    onSelectShortsTopic = viewModel::selectShortsTopic,
                                    activeShortCommentsState = activeShortCommentsState,
                                    activeShortCommentsVideoId = activeShortCommentsVideoId,
                                    onOpenShortComments = viewModel::openShortComments,
                                    onCloseShortComments = viewModel::closeShortComments,
                                    onPostShortComment = { vidId, text, onDone ->
                                        viewModel.postComment(vidId, text, onSuccess = onDone)
                                    },
                                    onToggleCommentLike = viewModel::toggleCommentLike,
                                    onDeleteComment = viewModel::deleteComment,
                                    translatedComments = translatedComments,
                                    translatingCommentIds = translatingCommentIds,
                                    isPostingComment = isPostingComment,
                                    onTranslateComment = { comment ->
                                        viewModel.translateComment(comment.id, comment.text, currentLanguageTag)
                                    },
                                    onClearCommentTranslation = viewModel::clearCommentTranslation,
                                    bottomContentPadding = bottomExtra,
                                    onCreatorClick = viewModel::openCreatorProfile,
                                    onToggleLike = viewModel::toggleVideoLike,
                                    onToggleSave = viewModel::toggleSavedVideo,
                                    onToggleSubscribe = viewModel::toggleSubscription,
                                    onShareVideo = onShareVideo,
                                    onOpenExternalUrl = onOpenExternalUrl
                                )

                                MainTab.UPLOAD -> UploadScreen(
                                    isUploading = isUploading,
                                    bottomContentPadding = bottomExtra,
                                    channelName = myChannel?.name ?: "Seu canal",
                                    channelHandle = myChannel?.handle ?: "@youvideo",
                                    channelAvatarUrl = myChannel?.avatarUrl,
                                    channelAvatarPreset = myChannel?.avatarPreset ?: "crimson",
                                    onPublish = { title, desc, cat, url, thumb, preset, dur, accent, chapters, isShort, onDone ->
                                        viewModel.publishVideo(
                                            title, desc, cat, url, thumb, preset, dur, accent, chapters, isShort
                                        ) { onDone() }
                                    }
                                )

                                MainTab.SUBSCRIPTIONS -> SubscriptionsScreen(
                                    channelsState = if (channelsState is UiState.Loading && mergedYouTubeChannels.isEmpty()) {
                                        channelsState
                                    } else {
                                        UiState.Success((allChannels + mergedYouTubeChannels).distinctBy { it.id })
                                    },
                                    videosState = if (videosState is UiState.Loading && combinedVideos.isEmpty()) {
                                        videosState
                                    } else {
                                        UiState.Success(combinedVideos)
                                    },
                                    subscribedChannelIds = subscribedChannelIds,
                                    savedVideoIds = savedVideoIds,
                                    selectedChannelFilterId = subscriptionFilterChannelId,
                                    currentUserId = currentUserId,
                                    bottomContentPadding = bottomExtra,
                                    onSelectChannelFilter = viewModel::selectSubscriptionFilter,
                                    onCreatorClick = viewModel::openCreatorProfile,
                                    onToggleSubscribe = viewModel::toggleSubscription,
                                    onVideoClick = viewModel::openVideo,
                                    onToggleSave = viewModel::toggleSavedVideo,
                                    onShareVideo = onShareVideo
                                )

                                MainTab.PROFILE -> CreatorProfileScreen(
                                    channel = myChannel,
                                    videos = allVideos,
                                    savedVideos = savedVideos,
                                    historyEntries = watchHistory,
                                    allVideos = allVideos,
                                    isOwnProfile = true,
                                    subscribed = false,
                                    showBackButton = false,
                                    savedVideoIds = savedVideoIds,
                                    bottomContentPadding = bottomExtra,
                                    onBack = {},
                                    onToggleSubscribe = {},
                                    onVideoClick = viewModel::openVideo,
                                    onCreatorClick = viewModel::openCreatorProfile,
                                    onToggleSave = viewModel::toggleSavedVideo,
                                    onShareVideo = onShareVideo,
                                    onShareChannel = onShareChannel,
                                    onDeleteVideo = viewModel::deleteVideo,
                                    onUpdateChannel = { name, handle, bio, avatarPreset, bannerPreset ->
                                        myChannel?.let {
                                            viewModel.updateChannelProfile(
                                                it.id, name, handle, bio, avatarPreset, bannerPreset
                                            ) {}
                                        }
                                    },
                                    onSignOut = onSignOut,
                                    isGuestProfile = isGuest,
                                    onShortClick = viewModel::openShort
                                )
                            }
                        }

                        // Docked mini player on wide rail layouts
                        if (useRail && showMiniPlayer && activeVideo != null) {
                            MiniPlayerBar(
                                video = activeVideo,
                                onExpand = viewModel::expandPlayer,
                                onClose = viewModel::closePlayer,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }

            // Full-Screen Expandable Video Player Overlay
            AnimatedVisibility(
                visible = showFullPlayer,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                activeVideo?.let { video ->
                    ExpandedVideoPlayerOverlay(
                        video = video,
                        creatorChannel = activeVideoCreator,
                        playerState = playerState,
                        relatedVideos = combinedVideos.filter { it.id != video.id && !it.shortVideo }.take(20),
                        commentsState = activeCommentsState,
                        commentSort = commentSort,
                        liked = likedVideoIds.contains(video.id),
                        saved = savedVideoIds.contains(video.id),
                        subscribed = subscribedChannelIds.contains(video.channelId),
                        likedCommentIds = likedCommentIds,
                        savedVideoIds = savedVideoIds,
                        currentUserId = currentUserId,
                        onMinimize = viewModel::minimizePlayer,
                        onOpenCreator = viewModel::openCreatorProfile,
                        onToggleSubscribe = viewModel::toggleSubscription,
                        onToggleLike = { viewModel.toggleVideoLike(video.id) },
                        onToggleSave = { viewModel.toggleSavedVideo(video.id) },
                        onShareVideo = onShareVideo,
                        onToggleAmbientGlow = viewModel::toggleAmbientGlow,
                        onToggleAutoplay = viewModel::toggleAutoplay,
                        onSpeedChange = viewModel::setPlaybackSpeed,
                        onCommentsExpandedChange = viewModel::setCommentsExpanded,
                        onCommentSortChange = viewModel::setCommentSort,
                        onPostComment = { text, onSuccess ->
                            viewModel.postComment(video.id, text, onSuccess = onSuccess)
                        },
                        onToggleCommentLike = { commentId -> viewModel.toggleCommentLike(video.id, commentId) },
                        onDeleteComment = { commentId -> viewModel.deleteComment(video.id, commentId) },
                        translatedComments = translatedComments,
                        translatingCommentIds = translatingCommentIds,
                        isPostingComment = isPostingComment,
                        onTranslateComment = { comment ->
                            viewModel.translateComment(comment.id, comment.text, currentLanguageTag)
                        },
                        onClearCommentTranslation = viewModel::clearCommentTranslation,
                        onSelectRelatedVideo = viewModel::openVideo,
                        onSeekConsumed = viewModel::clearSeekRequest,
                        onAutoplayNext = { viewModel.playNextVideo(video.id) },
                        onToggleSaveRelated = viewModel::toggleSavedVideo,
                        onOpenExternalUrl = onOpenExternalUrl
                    )
                }
            }
        }
    }
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Compartilhar via"))
}
