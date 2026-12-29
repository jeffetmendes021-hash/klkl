package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Channel
import com.example.data.Comment
import com.example.data.Video
import com.example.data.YouTubeDataService
import com.example.data.formatCompactCount
import com.example.data.formatRelativeTime
import com.example.ui.UiState
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SubscribeButton
import com.example.ui.components.accentColorFromHex
import com.example.ui.components.thumbnailDrawableRes
import com.example.ui.theme.AmberSpotlight
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.CyanTech
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianVoid
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsScreen(
    videosState: UiState<List<Video>>,
    externalShorts: List<Video>,
    channels: List<Channel>,
    subscribedChannelIds: Set<String>,
    likedVideoIds: Set<String>,
    savedVideoIds: Set<String>,
    likedCommentIds: Set<String>,
    currentUserId: String,
    focusedShortId: String?,
    onFocusedShortConsumed: () -> Unit,
    shortsTopic: String,
    onSelectShortsTopic: (String) -> Unit,
    activeShortCommentsState: UiState<List<Comment>>,
    activeShortCommentsVideoId: String?,
    onOpenShortComments: (Video) -> Unit,
    onCloseShortComments: () -> Unit,
    onPostShortComment: (String, String, () -> Unit) -> Unit,
    onToggleCommentLike: (String, String) -> Unit,
    onDeleteComment: (String, String) -> Unit,
    translatedComments: Map<String, String> = emptyMap(),
    translatingCommentIds: Set<String> = emptySet(),
    isPostingComment: Boolean = false,
    onTranslateComment: (Comment) -> Unit = {},
    onClearCommentTranslation: (String) -> Unit = {},
    bottomContentPadding: Dp,
    onCreatorClick: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onToggleSubscribe: (Channel) -> Unit,
    onShareVideo: (Video) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    val localShorts = (videosState as? UiState.Success)?.data?.filter { it.shortVideo }.orEmpty()
    val combinedShorts = remember(localShorts, externalShorts) {
        (localShorts + externalShorts).distinctBy { it.id }
    }

    if (videosState is UiState.Loading && combinedShorts.isEmpty()) {
        Box(modifier.fillMaxSize().background(ObsidianVoid), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = CrimsonSignal)
        }
        return
    }

    if (combinedShorts.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianVoid),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateView(
                icon = Icons.Rounded.VideoLibrary,
                title = "Nenhum Short disponível",
                subtitle = "Publique um Short para assistir no feed vertical."
            )
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { combinedShorts.size }
    )

    // Jump straight to the tapped Short without ever opening the long video player
    LaunchedEffect(focusedShortId, combinedShorts) {
        if (!focusedShortId.isNullOrBlank()) {
            val targetIdx = combinedShorts.indexOfFirst { it.id == focusedShortId }
            if (targetIdx >= 0) {
                pagerState.scrollToPage(targetIdx)
            }
            onFocusedShortConsumed()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val video = combinedShorts[page]
            val isCurrentPage = pagerState.currentPage == page && activeShortCommentsVideoId == null
            val channel = channels.firstOrNull { it.id == video.channelId }
            val liked = likedVideoIds.contains(video.id)
            val saved = savedVideoIds.contains(video.id)
            val subscribed = subscribedChannelIds.contains(video.channelId)

            ShortVideoPage(
                video = video,
                channel = channel,
                isActive = isCurrentPage,
                pageNumber = page + 1,
                totalPages = combinedShorts.size,
                liked = liked,
                saved = saved,
                subscribed = subscribed,
                bottomContentPadding = bottomContentPadding,
                onCreatorClick = { onCreatorClick(video.channelId) },
                onToggleLike = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleLike(video.id)
                },
                onOpenComments = { onOpenShortComments(video) },
                onToggleSave = { onToggleSave(video.id) },
                onToggleSubscribe = { channel?.let(onToggleSubscribe) },
                onShare = { onShareVideo(video) },
                onOpenExternalUrl = onOpenExternalUrl
            )
        }
    }

    // Inline Comments Sheet right inside Shorts (never leaves Shorts!)
    val commentVideo = remember(activeShortCommentsVideoId, combinedShorts) {
        combinedShorts.firstOrNull { it.id == activeShortCommentsVideoId }
    }
    if (commentVideo != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onCloseShortComments,
            sheetState = sheetState,
            containerColor = ObsidianCard
        ) {
            ShortCommentsSheetContent(
                video = commentVideo,
                commentsState = activeShortCommentsState,
                likedCommentIds = likedCommentIds,
                currentUserId = currentUserId,
                onPostComment = { text, onDone -> onPostShortComment(commentVideo.id, text, onDone) },
                onToggleCommentLike = { cid -> onToggleCommentLike(commentVideo.id, cid) },
                onDeleteComment = { cid -> onDeleteComment(commentVideo.id, cid) },
                translatedComments = translatedComments,
                translatingCommentIds = translatingCommentIds,
                isPostingComment = isPostingComment,
                onTranslateComment = onTranslateComment,
                onClearCommentTranslation = onClearCommentTranslation,
                onOpenExternalUrl = onOpenExternalUrl,
                onOpenAuthorProfile = { authorId ->
                    onCloseShortComments()
                    onCreatorClick(authorId)
                }
            )
        }
    }
}

@Composable
private fun ShortVideoPage(
    video: Video,
    channel: Channel?,
    isActive: Boolean,
    pageNumber: Int,
    totalPages: Int,
    liked: Boolean,
    saved: Boolean,
    subscribed: Boolean,
    bottomContentPadding: Dp,
    onCreatorClick: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onShare: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val accent = accentColorFromHex(video.accentColorHex)
    val ytVideoId = remember(video.videoUrl) { YouTubeDataService.extractYouTubeVideoId(video.videoUrl) }

    var userPaused by remember(video.id) { mutableStateOf(false) }
    var isPrepared by remember(video.id) { mutableStateOf(false) }
    var hasError by remember(video.id) { mutableStateOf(false) }
    var progress by remember(video.id) { mutableFloatStateOf(0f) }
    var showHeartBurst by remember(video.id) { mutableStateOf(false) }
    var showPlayIndicator by remember(video.id) { mutableStateOf(false) }

    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    val mediaPlayerRef = remember(video.id) { mutableStateOf<MediaPlayer?>(null) }

    val heartScale by animateFloatAsState(
        targetValue = if (showHeartBurst) 1.25f else 0.5f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "short_heart_scale"
    )

    // Hide heart burst after short delay
    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650L)
            showHeartBurst = false
        }
    }

    LaunchedEffect(showPlayIndicator) {
        if (showPlayIndicator && !userPaused) {
            delay(700L)
            showPlayIndicator = false
        }
    }

    // Never leave MP4 Shorts stuck on the loading spinner if a stream fails or stalls
    LaunchedEffect(video.id, isActive, ytVideoId, isPrepared, hasError) {
        if (isActive && ytVideoId == null && !video.videoUrl.isNullOrBlank() && !isPrepared && !hasError) {
            delay(5000L)
            if (!isPrepared) {
                hasError = true
            }
        }
    }

    // Keep audio unmuted inside the app so device volume controls sound directly
    LaunchedEffect(isPrepared) {
        runCatching {
            mediaPlayerRef.value?.setVolume(1f, 1f)
        }
    }

    // Pause / resume when page becomes active/inactive
    LaunchedEffect(isActive, userPaused, isPrepared) {
        if (!isPrepared) return@LaunchedEffect
        videoViewRef?.let { vv ->
            runCatching {
                if (isActive && !userPaused) {
                    if (!vv.isPlaying) vv.start()
                } else {
                    if (vv.isPlaying) vv.pause()
                }
            }
        }
    }

    // Update thin progress bar while playing
    LaunchedEffect(isActive, isPrepared, userPaused) {
        while (isActive && isPrepared && !userPaused) {
            videoViewRef?.let { vv ->
                runCatching {
                    if (vv.duration > 0) {
                        progress = (vv.currentPosition.toFloat() / vv.duration.toFloat()).coerceIn(0f, 1f)
                    }
                }
            }
            delay(180L)
        }
    }

    DisposableEffect(video.id) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(
                if (ytVideoId == null) {
                    Modifier.pointerInput(video.id) {
                        detectTapGestures(
                            onTap = {
                                userPaused = !userPaused
                                showPlayIndicator = true
                            },
                            onDoubleTap = {
                                showHeartBurst = true
                                if (!liked) onToggleLike()
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // 1. Background thumbnail preview (always rendered until player is ready or when off-screen)
        AsyncImage(
            model = if (!video.thumbnailUrl.isNullOrBlank()) video.thumbnailUrl else thumbnailDrawableRes(video.thumbnailPreset),
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Real inline vertical video playback ONLY on the active page
        if (isActive && ytVideoId != null) {
            VerticalYouTubeShortWebView(
                videoId = ytVideoId,
                modifier = Modifier.fillMaxSize()
            )
        } else if (isActive && !video.videoUrl.isNullOrBlank() && !hasError) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        videoViewRef = this
                        setOnPreparedListener { mp ->
                            mediaPlayerRef.value = mp
                            mp.isLooping = true
                            runCatching { mp.setVolume(1f, 1f) }
                            isPrepared = true
                            hasError = false
                            if (!userPaused) start()
                        }
                        setOnErrorListener { _, _, _ ->
                            hasError = true
                            isPrepared = false
                            true
                        }
                        runCatching {
                            setVideoURI(Uri.parse(video.videoUrl))
                        }.onFailure {
                            hasError = true
                        }
                    }
                },
                update = { vv ->
                    videoViewRef = vv
                },
                onRelease = { vv ->
                    runCatching { vv.stopPlayback() }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Readability gradient overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.45f),
                            0.25f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        // 4. Buffering spinner or clean fallback for MP4 Shorts
        if (isActive && ytVideoId == null && !isPrepared && !hasError && !video.videoUrl.isNullOrBlank()) {
            CircularProgressIndicator(
                color = CrimsonSignal,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
            )
        } else if (isActive && ytVideoId == null && (hasError || video.videoUrl.isNullOrBlank())) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .clickable(enabled = !video.videoUrl.isNullOrBlank()) {
                        hasError = false
                        isPrepared = false
                    }
            ) {
                Text(
                    text = if (hasError) "Vídeo indisponível • Toque para tentar de novo" else "Prévia do Short",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // 5. Play / Pause transient indicator
        AnimatedVisibility(
            visible = ytVideoId == null && (userPaused || showPlayIndicator),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (userPaused) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (userPaused) "Pausado" else "Reproduzindo",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        // 6. Double-tap animated heart burst
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = CrimsonSignal,
                modifier = Modifier
                    .size(104.dp)
                    .scale(heartScale)
            )
        }

        // 7. Page indicator pill (sound is controlled directly via device volume)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 16.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.5f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
            ) {
                Text(
                    text = "SHORTS • $pageNumber/$totalPages",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // 8. Right vertical action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = bottomContentPadding + 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ShortActionIcon(
                icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                tint = if (liked) CrimsonSignal else Color.White,
                label = formatCompactCount(video.likeCount),
                onClick = onToggleLike
            )
            ShortActionIcon(
                icon = Icons.Rounded.ChatBubbleOutline,
                tint = Color.White,
                label = formatCompactCount(video.commentCount),
                onClick = onOpenComments
            )
            ShortActionIcon(
                icon = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                tint = if (saved) AmberSpotlight else Color.White,
                label = "Salvar",
                onClick = onToggleSave
            )
            ShortActionIcon(
                icon = Icons.Rounded.Share,
                tint = Color.White,
                label = "Enviar",
                onClick = onShare
            )
        }

        // 9. Bottom creator info & caption
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.8f)
                .padding(start = 14.dp, bottom = bottomContentPadding + 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clickable(onClick = onCreatorClick)
                ) {
                    ChannelAvatar(
                        name = video.channelName,
                        avatarUrl = video.channelAvatarUrl,
                        avatarPreset = video.channelAvatarPreset,
                        size = 38.dp,
                        showLiveRing = true
                    )
                    Text(
                        text = video.channelHandle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (channel != null && !channel.id.startsWith("yt_")) {
                    SubscribeButton(
                        subscribed = subscribed,
                        onClick = onToggleSubscribe,
                        compact = true
                    )
                }
            }

            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatCompactCount(video.viewCount)} views • ${formatRelativeTime(video.createdAt)} • ${video.category}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (video.description.isNotBlank()) {
                Text(
                    text = video.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 10. Slim bottom playback progress bar (MP4 Shorts)
        if (ytVideoId == null && isPrepared) {
            LinearProgressIndicator(
                progress = { progress },
                color = CrimsonSignal,
                trackColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun VerticalYouTubeShortWebView(
    videoId: String,
    modifier: Modifier = Modifier
) {
    val safeVideoId = remember(videoId) {
        videoId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    }
    if (safeVideoId.isEmpty()) return

    var isLoading by remember(safeVideoId) { mutableStateOf(true) }
    var hasLoadError by remember(safeVideoId) { mutableStateOf(false) }
    var reloadNonce by remember(safeVideoId) { mutableIntStateOf(0) }

    // Never leave the loading indicator stuck forever on slower emulators
    LaunchedEffect(safeVideoId, reloadNonce) {
        isLoading = true
        hasLoadError = false
        delay(5500L)
        isLoading = false
    }

    val allowedHosts = remember {
        setOf(
            "www.youtube-nocookie.com",
            "youtube-nocookie.com",
            "www.youtube.com",
            "youtube.com",
            "m.youtube.com",
            "youtu.be",
            "ytimg.com",
            "googlevideo.com",
            "gstatic.com",
            "googleusercontent.com",
            "ggpht.com"
        )
    }
    val iframeHtml = remember(safeVideoId, reloadNonce) {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <meta name="referrer" content="strict-origin-when-cross-origin" />
          <style>
            html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: transparent; overflow: hidden; }
            iframe { position: fixed; top: 0; left: 0; width: 100%; height: 100%; border: 0; background: #000000; }
          </style>
        </head>
        <body>
          <iframe
            src="https://www.youtube-nocookie.com/embed/$safeVideoId?playsinline=1&autoplay=1&loop=1&playlist=$safeVideoId&controls=1&rel=0&modestbranding=1&iv_load_policy=3&fs=0&enablejsapi=1&origin=https://www.youtube-nocookie.com"
            title="YouVideo Short"
            referrerpolicy="strict-origin-when-cross-origin"
            allow="autoplay; encrypted-media; picture-in-picture"
            allowfullscreen>
          </iframe>
        </body>
        </html>
        """.trimIndent()
    }
    Box(modifier = modifier) {
        if (!hasLoadError) {
            androidx.compose.runtime.key(safeVideoId, reloadNonce) {
                AndroidView(
                    factory = { context ->
                        WebView(context).apply {
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.cacheMode = WebSettings.LOAD_DEFAULT
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.allowFileAccess = false
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.mediaPlaybackRequiresUserGesture = false
                            // Standard Chrome UA avoids embed rejections on Android emulator WebViews tagged "; wv"
                            settings.userAgentString = settings.userAgentString
                                .replace("; wv", "")
                                .replace("Version/4.0 ", "")
                            webChromeClient = object : WebChromeClient() {
                                override fun getDefaultVideoPoster(): Bitmap =
                                    Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    isLoading = false
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        isLoading = false
                                        hasLoadError = true
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?
                                ): Boolean {
                                    runCatching {
                                        (view?.parent as? ViewGroup)?.removeView(view)
                                        view?.destroy()
                                    }
                                    isLoading = false
                                    hasLoadError = true
                                    return true
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val host = request?.url?.host?.lowercase() ?: return true
                                    return allowedHosts.none { allowed ->
                                        host == allowed || host.endsWith(".$allowed")
                                    }
                                }
                            }
                            tag = "${safeVideoId}_$reloadNonce"
                            loadDataWithBaseURL("https://www.youtube-nocookie.com", iframeHtml, "text/html", "UTF-8", null)
                        }
                    },
                    update = { webView ->
                        val expectedTag = "${safeVideoId}_$reloadNonce"
                        if (webView.tag != expectedTag) {
                            webView.tag = expectedTag
                            runCatching {
                                webView.loadDataWithBaseURL("https://www.youtube-nocookie.com", iframeHtml, "text/html", "UTF-8", null)
                            }
                        }
                    },
                    onRelease = { webView ->
                        runCatching {
                            webView.stopLoading()
                            webView.loadUrl("about:blank")
                            webView.onPause()
                            webView.removeAllViews()
                            (webView.parent as? ViewGroup)?.removeView(webView)
                            webView.destroy()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (isLoading && !hasLoadError) {
            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = CrimsonSignal,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Carregando Short…", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        } else if (hasLoadError) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .clickable {
                        reloadNonce += 1
                    }
            ) {
                Text(
                    text = "Falha ao carregar • Toque para tentar de novo",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun ShortActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

@Composable
private fun ShortCommentsSheetContent(
    video: Video,
    commentsState: UiState<List<Comment>>,
    likedCommentIds: Set<String>,
    currentUserId: String,
    onPostComment: (String, () -> Unit) -> Unit,
    onToggleCommentLike: (String) -> Unit,
    onDeleteComment: (String) -> Unit,
    translatedComments: Map<String, String> = emptyMap(),
    translatingCommentIds: Set<String> = emptySet(),
    isPostingComment: Boolean = false,
    onTranslateComment: (Comment) -> Unit = {},
    onClearCommentTranslation: (String) -> Unit = {},
    onOpenExternalUrl: (String) -> Unit,
    onOpenAuthorProfile: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(480.dp)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Comentários",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = ObsidianOutline)

        Box(modifier = Modifier.weight(1f)) {
            when (commentsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CrimsonSignal)
                }

                is UiState.Error -> Box(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = commentsState.message,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                is UiState.Success -> {
                    val list = commentsState.data
                    if (list.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Nenhum comentário ainda. Seja o primeiro a comentar!",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(items = list, key = { it.id }) { comment ->
                                val liked = likedCommentIds.contains(comment.id)
                                val isExternalComment = comment.id.startsWith("ytc_")
                                val isLocalOverlayComment = comment.id.startsWith("local_c_")
                                val translatedText = translatedComments[comment.id]
                                val isTranslating = translatingCommentIds.contains(comment.id)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ChannelAvatar(
                                        name = comment.authorName,
                                        avatarUrl = comment.authorAvatarUrl,
                                        avatarPreset = comment.authorAvatarPreset,
                                        size = 34.dp,
                                        modifier = Modifier.clickable { onOpenAuthorProfile(comment.authorId) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${comment.authorHandle} • ${formatRelativeTime(comment.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = translatedText ?: comment.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (translatedText != null) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = stringResource(R.string.label_translated_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyanTech
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (!isExternalComment && !isLocalOverlayComment) {
                                                IconButton(onClick = { onToggleCommentLike(comment.id) }) {
                                                    Icon(
                                                        imageVector = if (liked) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                                                        contentDescription = stringResource(R.string.action_like),
                                                        tint = if (liked) CrimsonSignal else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            if (comment.likeCount > 0L || (!isExternalComment && !isLocalOverlayComment)) {
                                                Text(
                                                    text = formatCompactCount(comment.likeCount),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    if (translatedText != null) {
                                                        onClearCommentTranslation(comment.id)
                                                    } else {
                                                        onTranslateComment(comment)
                                                    }
                                                },
                                                enabled = !isTranslating,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("short_translate_comment_${comment.id}")
                                            ) {
                                                if (isTranslating) {
                                                    CircularProgressIndicator(
                                                        color = CyanTech,
                                                        strokeWidth = 1.8.dp,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = stringResource(R.string.label_translating),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = CyanTech
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Translate,
                                                        contentDescription = stringResource(R.string.cd_translate_comment),
                                                        tint = if (translatedText != null) CyanTech else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = stringResource(
                                                            if (translatedText != null) R.string.action_show_original_comment
                                                            else R.string.action_translate_comment
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (translatedText != null) CyanTech else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if ((!isExternalComment && comment.authorId == currentUserId) || isLocalOverlayComment) {
                                                IconButton(onClick = { onDeleteComment(comment.id) }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = stringResource(R.string.action_delete),
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = ObsidianOutline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(500) },
                placeholder = { Text("Escreva um comentário no YouVideo…") },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CrimsonSignal,
                    unfocusedBorderColor = ObsidianOutline
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    val trimmed = draft.trim()
                    if (trimmed.isNotEmpty() && !isPostingComment) {
                        onPostComment(trimmed) { draft = "" }
                    }
                },
                enabled = draft.isNotBlank() && !isPostingComment,
                modifier = Modifier.testTag("short_send_comment_button")
            ) {
                if (isPostingComment) {
                    CircularProgressIndicator(
                        color = CrimsonSignal,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = stringResource(R.string.action_send),
                        tint = if (draft.isNotBlank()) CrimsonSignal else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
