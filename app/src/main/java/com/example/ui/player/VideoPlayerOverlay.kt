package com.example.ui.player

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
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
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Channel
import com.example.data.Comment
import com.example.data.Video
import com.example.data.YouTubeDataService
import com.example.data.formatCompactCount
import com.example.data.formatDuration
import com.example.data.formatRelativeTime
import com.example.ui.CommentSort
import com.example.ui.PlayerState
import com.example.ui.UiState
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.SubscribeButton
import com.example.ui.components.VideoCard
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

@Composable
fun MiniPlayerBar(
    video: Video,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = accentColorFromHex(video.accentColorHex)

    Surface(
        color = ObsidianCard,
        tonalElevation = 8.dp,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AsyncImage(
                model = if (!video.thumbnailUrl.isNullOrBlank()) video.thumbnailUrl else thumbnailDrawableRes(video.thumbnailPreset),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(86.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = video.channelName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onExpand,
                modifier = Modifier.testTag("mini_player_expand")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_expand_player),
                    tint = CrimsonSignal
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("mini_player_close")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpandedVideoPlayerOverlay(
    video: Video,
    creatorChannel: Channel?,
    playerState: PlayerState,
    relatedVideos: List<Video>,
    commentsState: UiState<List<Comment>>,
    commentSort: CommentSort,
    liked: Boolean,
    saved: Boolean,
    subscribed: Boolean,
    likedCommentIds: Set<String>,
    savedVideoIds: Set<String>,
    currentUserId: String,
    onMinimize: () -> Unit,
    onOpenCreator: (String) -> Unit,
    onToggleSubscribe: (Channel) -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onShareVideo: (Video) -> Unit,
    onToggleAmbientGlow: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onCommentsExpandedChange: (Boolean) -> Unit,
    onCommentSortChange: (CommentSort) -> Unit,
    onPostComment: (String, () -> Unit) -> Unit,
    onToggleCommentLike: (String) -> Unit,
    onDeleteComment: (String) -> Unit,
    translatedComments: Map<String, String> = emptyMap(),
    translatingCommentIds: Set<String> = emptySet(),
    isPostingComment: Boolean = false,
    onTranslateComment: (Comment) -> Unit = {},
    onClearCommentTranslation: (String) -> Unit = {},
    onSelectRelatedVideo: (Video) -> Unit,
    onSeekConsumed: () -> Unit,
    onAutoplayNext: () -> Unit,
    onToggleSaveRelated: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler {
        if (playerState.commentsExpanded) {
            onCommentsExpandedChange(false)
        } else {
            onMinimize()
        }
    }

    val haptic = LocalHapticFeedback.current
    val accent = accentColorFromHex(video.accentColorHex)
    val ytVideoId = remember(video.videoUrl) { YouTubeDataService.extractYouTubeVideoId(video.videoUrl) }
    val isExternalYouTubeVideo = video.id.startsWith("ytv_") || ytVideoId != null

    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember(video.id) { mutableStateOf(true) }
    var isPrepared by remember(video.id) { mutableStateOf(false) }
    var hasPlaybackError by remember(video.id) { mutableStateOf(false) }
    var currentPositionMs by remember(video.id) { mutableIntStateOf(0) }
    var durationMs by remember(video.id) { mutableIntStateOf((video.durationSeconds * 1000L).toInt().coerceAtLeast(1000)) }
    var showControls by remember { mutableStateOf(true) }
    var seekIndicator by remember { mutableStateOf<String?>(null) }
    var showSpeedPicker by remember { mutableStateOf(false) }

    // Poll playback progress while active
    LaunchedEffect(video.id, isPrepared, isPlaying) {
        while (isPrepared) {
            videoViewRef?.let { vv ->
                runCatching {
                    currentPositionMs = vv.currentPosition
                    if (vv.duration > 0) durationMs = vv.duration
                }
            }
            delay(400L)
        }
    }

    // Never leave custom MP4 streams stuck on the loading spinner
    LaunchedEffect(video.id, ytVideoId, isPrepared, hasPlaybackError) {
        if (ytVideoId == null && !video.videoUrl.isNullOrBlank() && !isPrepared && !hasPlaybackError) {
            delay(5000L)
            if (!isPrepared) {
                hasPlaybackError = true
            }
        }
    }

    // Apply playback speed whenever changed
    LaunchedEffect(playerState.playbackSpeed, isPrepared) {
        if (isPrepared && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // VideoView handles speed via onPrepared MediaPlayer listener when reloaded
        }
    }

    // Handle chapter seek requests
    LaunchedEffect(playerState.seekRequestNonce) {
        val targetSec = playerState.seekRequestSeconds
        if (targetSec != null) {
            videoViewRef?.let { vv ->
                runCatching { vv.seekTo(targetSec * 1000) }
            }
            currentPositionMs = targetSec * 1000
            seekIndicator = "→ ${formatDuration(targetSec.toLong())}"
            onSeekConsumed()
        }
    }

    // Auto-hide seek indicator
    LaunchedEffect(seekIndicator) {
        if (seekIndicator != null) {
            delay(900L)
            seekIndicator = null
        }
    }

    // Auto-hide controls overlay
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying && isPrepared) {
            delay(3600L)
            showControls = false
        }
    }

    DisposableEffect(video.id) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    val mediaPlayerRef = remember(video.id) { mutableStateOf<android.media.MediaPlayer?>(null) }
    LaunchedEffect(playerState.playbackSpeed) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val mp = mediaPlayerRef.value ?: return@runCatching
                val params = mp.playbackParams
                params.speed = playerState.playbackSpeed
                mp.playbackParams = params
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // High-Tech Ambient Glow Mode Backdrop
        if (playerState.ambientGlowEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.42f),
                                accent.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Video Player Surface
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
                    .then(
                        if (ytVideoId == null) {
                            Modifier.pointerInput(video.id) {
                                detectTapGestures(
                                    onTap = { showControls = !showControls },
                                    onDoubleTap = { offset ->
                                        val isRight = offset.x > size.width / 2f
                                        val deltaMs = if (isRight) 10_000 else -10_000
                                        val target = (currentPositionMs + deltaMs).coerceIn(0, durationMs)
                                        runCatching { videoViewRef?.seekTo(target) }
                                        currentPositionMs = target
                                        seekIndicator = if (isRight) "+10s" else "-10s"
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
            ) {
                if (ytVideoId != null) {
                    EmbeddedYouTubePlayer(
                        videoId = ytVideoId,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .testTag("minimize_player_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.cd_minimize_player),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                if (!video.videoUrl.isNullOrBlank() && !hasPlaybackError) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                videoViewRef = this
                                setOnPreparedListener { mp ->
                                    mediaPlayerRef.value = mp
                                    isPrepared = true
                                    hasPlaybackError = false
                                    durationMs = mp.duration.coerceAtLeast(1000)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                        runCatching {
                                            mp.playbackParams = mp.playbackParams.setSpeed(playerState.playbackSpeed)
                                        }
                                    }
                                    start()
                                    isPlaying = true
                                }
                                setOnCompletionListener {
                                    isPlaying = false
                                    if (playerState.autoplayNext) {
                                        onAutoplayNext()
                                    }
                                }
                                setOnErrorListener { _, _, _ ->
                                    hasPlaybackError = true
                                    isPrepared = false
                                    true
                                }
                                runCatching {
                                    setVideoURI(Uri.parse(video.videoUrl))
                                }.onFailure {
                                    hasPlaybackError = true
                                }
                            }
                        },
                        update = { vv ->
                            videoViewRef = vv
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Cover preview while buffering or when URI unavailable
                if (!isPrepared || hasPlaybackError || video.videoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = if (!video.thumbnailUrl.isNullOrBlank()) video.thumbnailUrl else thumbnailDrawableRes(video.thumbnailPreset),
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!video.videoUrl.isNullOrBlank() && !hasPlaybackError) {
                            CircularProgressIndicator(color = CrimsonSignal)
                        } else {
                            Surface(
                                color = Color.Black.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = if (hasPlaybackError) "Prévia visual (stream indisponível)" else "Prévia do vídeo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Top Player Bar (Minimize + Speed + Ambient Glow)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls || !isPlaying,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier.testTag("minimize_player_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_minimize_player),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showSpeedPicker = !showSpeedPicker },
                                modifier = Modifier.testTag("speed_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = stringResource(R.string.label_speed),
                                    tint = if (playerState.playbackSpeed != 1f) AmberSpotlight else Color.White
                                )
                            }
                            IconButton(
                                onClick = onToggleAmbientGlow,
                                modifier = Modifier.testTag("ambient_glow_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = stringResource(R.string.cd_ambient_glow),
                                    tint = if (playerState.ambientGlowEnabled) CyanTech else Color.White
                                )
                            }
                        }
                    }
                }

                // Double-tap seek feedback badge
                seekIndicator?.let { label ->
                    Surface(
                        color = Color.Black.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (label.startsWith("-")) Icons.Rounded.FastRewind else Icons.Rounded.FastForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(text = label, color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Bottom Playback Controls & Scrubber
                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls || !isPlaying,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    videoViewRef?.let { vv ->
                                        if (vv.isPlaying) {
                                            vv.pause()
                                            isPlaying = false
                                        } else {
                                            vv.start()
                                            isPlaying = true
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("player_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = Color.White
                                )
                            }
                            Text(
                                text = "${formatDuration((currentPositionMs / 1000).toLong())} / ${formatDuration((durationMs / 1000).toLong())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "${playerState.playbackSpeed}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberSpotlight,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = currentPositionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                            onValueChange = { value ->
                                currentPositionMs = value.toInt()
                            },
                            onValueChangeFinished = {
                                runCatching { videoViewRef?.seekTo(currentPositionMs) }
                            },
                            valueRange = 0f..durationMs.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = CrimsonSignal,
                                activeTrackColor = CrimsonSignal,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                        )
                    }
                }
                }
            }

            // Optional Speed Chips Row
            AnimatedVisibility(visible = showSpeedPicker) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianCard)
                ) {
                    items(listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)) { speed ->
                        val selected = playerState.playbackSpeed == speed
                        FilterChip(
                            selected = selected,
                            onClick = { onSpeedChange(speed) },
                            label = { Text("${speed}x") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CrimsonSignal,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Video Details, Chapters, Actions, Comments Preview & Related Feed
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item(key = "video_meta") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${formatCompactCount(video.viewCount)} views • ${formatRelativeTime(video.createdAt)} • ${video.category}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Creator Row (Tap to open Creator Profile!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ObsidianCard)
                                .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
                                .clickable { onOpenCreator(video.channelId) }
                                .padding(12.dp)
                                .testTag("player_creator_card"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ChannelAvatar(
                                name = video.channelName,
                                avatarUrl = video.channelAvatarUrl,
                                avatarPreset = video.channelAvatarPreset,
                                size = 44.dp,
                                verified = creatorChannel?.verified == true
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = creatorChannel?.name ?: video.channelName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatCompactCount(creatorChannel?.subscriberCount ?: 0L)} inscritos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (creatorChannel != null && creatorChannel.id != currentUserId) {
                                SubscribeButton(
                                    subscribed = subscribed,
                                    onClick = { onToggleSubscribe(creatorChannel) },
                                    compact = true
                                )
                            }
                        }

                        // Action Chips Rail
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                PlayerActionPill(
                                    icon = if (liked) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                                    label = formatCompactCount(video.likeCount),
                                    active = liked,
                                    activeColor = CrimsonSignal,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onToggleLike()
                                    },
                                    tag = "player_like_button"
                                )
                            }
                            item {
                                PlayerActionPill(
                                    icon = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    label = stringResource(if (saved) R.string.action_saved else R.string.action_save),
                                    active = saved,
                                    activeColor = AmberSpotlight,
                                    onClick = onToggleSave,
                                    tag = "player_save_button"
                                )
                            }
                            item {
                                PlayerActionPill(
                                    icon = Icons.Rounded.Share,
                                    label = stringResource(R.string.action_share),
                                    active = false,
                                    activeColor = Color.White,
                                    onClick = { onShareVideo(video) },
                                    tag = "player_share_button"
                                )
                            }
                            item {
                                PlayerActionPill(
                                    icon = Icons.Rounded.AutoAwesome,
                                    label = stringResource(R.string.label_ambient_mode),
                                    active = playerState.ambientGlowEnabled,
                                    activeColor = CyanTech,
                                    onClick = onToggleAmbientGlow,
                                    tag = "player_ambient_pill"
                                )
                            }
                        }

                        // Description + Autoplay Toggle
                        if (video.description.isNotBlank()) {
                            Text(
                                text = video.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Interactive Chapters
                        val parsedChapters = remember(video.chapters) { video.parsedChapters() }
                        if (parsedChapters.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.label_chapters),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(parsedChapters) { chapter ->
                                    Surface(
                                        color = ObsidianElevated,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .clickable {
                                                runCatching { videoViewRef?.seekTo(chapter.seconds * 1000) }
                                                currentPositionMs = chapter.seconds * 1000
                                                seekIndicator = "→ ${chapter.timeLabel}"
                                            }
                                            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = chapter.timeLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = chapter.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Autoplay next row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Reprodução automática do próximo vídeo",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = playerState.autoplayNext,
                                onCheckedChange = { onToggleAutoplay() },
                                colors = SwitchDefaults.colors(checkedTrackColor = CrimsonSignal)
                            )
                        }

                        // Comments Preview Card (Firestore comments for YouVideo videos, live YouTube comments for ytv_* videos!)
                        CommentsPreviewCard(
                            commentsState = commentsState,
                            totalCount = video.commentCount,
                            onClick = { onCommentsExpandedChange(true) }
                        )
                    }
                }

                if (relatedVideos.isNotEmpty()) {
                    item(key = "related_header") {
                        Text(
                            text = "A seguir",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(items = relatedVideos, key = { "rel_${it.id}" }) { rel ->
                        VideoCard(
                            video = rel,
                            saved = savedVideoIds.contains(rel.id),
                            onVideoClick = { onSelectRelatedVideo(rel) },
                            onCreatorClick = { onOpenCreator(rel.channelId) },
                            onToggleSave = { onToggleSaveRelated(rel.id) },
                            onShare = { onShareVideo(rel) }
                        )
                    }
                }
            }
        }
    }

    // Full Interactive Comments Bottom Sheet
    if (playerState.commentsExpanded) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { onCommentsExpandedChange(false) },
            sheetState = sheetState,
            containerColor = ObsidianCard
        ) {
            CommentsSheetContent(
                video = video,
                commentsState = commentsState,
                commentSort = commentSort,
                likedCommentIds = likedCommentIds,
                currentUserId = currentUserId,
                onSortChange = onCommentSortChange,
                onPostComment = onPostComment,
                onToggleCommentLike = onToggleCommentLike,
                onDeleteComment = onDeleteComment,
                translatedComments = translatedComments,
                translatingCommentIds = translatingCommentIds,
                isPostingComment = isPostingComment,
                onTranslateComment = onTranslateComment,
                onClearCommentTranslation = onClearCommentTranslation,
                onOpenAuthorProfile = { authorId ->
                    onCommentsExpandedChange(false)
                    onOpenCreator(authorId)
                },
                onOpenExternalUrl = onOpenExternalUrl
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedYouTubePlayer(
    videoId: String,
    modifier: Modifier = Modifier
) {
    val safeVideoId = remember(videoId) {
        videoId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    }
    if (safeVideoId.isEmpty()) return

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
    var hasLoadError by remember(safeVideoId) { mutableStateOf(false) }
    var reloadNonce by remember(safeVideoId) { mutableIntStateOf(0) }

    val iframeHtml = remember(safeVideoId, reloadNonce) {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <meta name="referrer" content="strict-origin-when-cross-origin" />
          <style>
            html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000000; overflow: hidden; }
            iframe { position: fixed; top: 0; left: 0; width: 100%; height: 100%; border: 0; background: #000000; }
          </style>
        </head>
        <body>
          <iframe
            src="https://www.youtube-nocookie.com/embed/$safeVideoId?playsinline=1&autoplay=1&controls=1&rel=0&modestbranding=1&enablejsapi=1&origin=https://www.youtube-nocookie.com"
            title="YouVideo Player"
            referrerpolicy="strict-origin-when-cross-origin"
            allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
            allowfullscreen>
          </iframe>
        </body>
        </html>
        """.trimIndent()
    }
    Box(modifier = modifier.background(Color.Black)) {
        if (!hasLoadError) {
            androidx.compose.runtime.key(safeVideoId, reloadNonce) {
                AndroidView(
                    factory = { context ->
                        WebView(context).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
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
                            settings.userAgentString = settings.userAgentString
                                .replace("; wv", "")
                                .replace("Version/4.0 ", "")
                            webChromeClient = object : WebChromeClient() {
                                override fun getDefaultVideoPoster(): Bitmap =
                                    Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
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
        } else {
            Surface(
                color = Color.Black.copy(alpha = 0.8f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .clickable {
                        hasLoadError = false
                        reloadNonce += 1
                    }
            ) {
                Text(
                    text = "Player reiniciado • Toque para tentar de novo",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun PlayerActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        color = if (active) activeColor.copy(alpha = 0.18f) else ObsidianElevated,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .border(
                width = 1.dp,
                color = if (active) activeColor.copy(alpha = 0.65f) else ObsidianOutline,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) activeColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CommentsPreviewCard(
    commentsState: UiState<List<Comment>>,
    totalCount: Long,
    onClick: () -> Unit
) {
    val firstComment = (commentsState as? UiState.Success)?.data?.firstOrNull()
    val shownCount = maxOf(totalCount, ((commentsState as? UiState.Success)?.data?.size ?: 0).toLong())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianCard)
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("comments_preview_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    tint = CrimsonSignal,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.label_comments_count, shownCount.toInt()),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Ver tudo",
                style = MaterialTheme.typography.labelMedium,
                color = CrimsonSignal
            )
        }

        if (firstComment != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ChannelAvatar(
                    name = firstComment.authorName,
                    avatarUrl = firstComment.authorAvatarUrl,
                    avatarPreset = firstComment.authorAvatarPreset,
                    size = 28.dp
                )
                Text(
                    text = firstComment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = stringResource(R.string.label_no_comments),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CommentsSheetContent(
    video: Video,
    commentsState: UiState<List<Comment>>,
    commentSort: CommentSort,
    likedCommentIds: Set<String>,
    currentUserId: String,
    onSortChange: (CommentSort) -> Unit,
    onPostComment: (String, () -> Unit) -> Unit,
    onToggleCommentLike: (String) -> Unit,
    onDeleteComment: (String) -> Unit,
    translatedComments: Map<String, String> = emptyMap(),
    translatingCommentIds: Set<String> = emptySet(),
    isPostingComment: Boolean = false,
    onTranslateComment: (Comment) -> Unit = {},
    onClearCommentTranslation: (String) -> Unit = {},
    onOpenAuthorProfile: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val isExternal = video.id.startsWith("ytv_")
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(520.dp)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.action_comments),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = commentSort == CommentSort.NEWEST,
                    onClick = { onSortChange(CommentSort.NEWEST) },
                    label = { Text("Recentes") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrimsonSignal,
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = commentSort == CommentSort.TOP,
                    onClick = { onSortChange(CommentSort.TOP) },
                    label = { Text("Curtidos") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrimsonSignal,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        HorizontalDivider(color = ObsidianOutline, modifier = Modifier.padding(vertical = 8.dp))

        // Always keep commenting inside YouVideo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(1000) },
                    placeholder = { Text(stringResource(R.string.label_comment_hint)) },
                    maxLines = 3,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianElevated,
                        unfocusedContainerColor = ObsidianElevated,
                        focusedBorderColor = CrimsonSignal,
                        unfocusedBorderColor = ObsidianOutline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )
                IconButton(
                    onClick = {
                        val clean = draft.trim()
                        if (clean.isNotEmpty() && !isPostingComment) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPostComment(clean) { draft = "" }
                        }
                    },
                    enabled = draft.trim().isNotEmpty() && !isPostingComment,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (draft.trim().isNotEmpty()) CrimsonSignal else ObsidianElevated)
                        .testTag("send_comment_button")
                ) {
                    if (isPostingComment) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = stringResource(R.string.action_send),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

        when (commentsState) {
            is UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CrimsonSignal)
            }
            is UiState.Error -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(commentsState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                if (commentsState.data.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.label_no_comments),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items = commentsState.data, key = { it.id }) { comment ->
                            val liked = likedCommentIds.contains(comment.id)
                            val isExternalComment = comment.id.startsWith("ytc_")
                            val isLocalOverlayComment = comment.id.startsWith("local_c_")
                            val canDelete = isLocalOverlayComment ||
                                (!isExternal && (comment.authorId == currentUserId || video.ownerId == currentUserId))
                            val translatedText = translatedComments[comment.id]
                            val isTranslating = translatingCommentIds.contains(comment.id)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(modifier = Modifier.clickable { onOpenAuthorProfile(comment.authorId) }) {
                                    ChannelAvatar(
                                        name = comment.authorName,
                                        avatarUrl = comment.authorAvatarUrl,
                                        avatarPreset = comment.authorAvatarPreset,
                                        size = 36.dp
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${comment.authorHandle} • ${formatRelativeTime(comment.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (!isExternalComment && !isLocalOverlayComment) {
                                            IconButton(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onToggleCommentLike(comment.id)
                                                },
                                                modifier = Modifier.testTag("like_comment_${comment.id}")
                                            ) {
                                                Icon(
                                                    imageVector = if (liked) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                                                    contentDescription = stringResource(R.string.action_like),
                                                    tint = if (liked) CrimsonSignal else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (comment.likeCount > 0L || (!isExternalComment && !isLocalOverlayComment)) {
                                            Text(
                                                text = if (comment.likeCount > 0L) formatCompactCount(comment.likeCount) else stringResource(R.string.action_like),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (liked) CrimsonSignal else MaterialTheme.colorScheme.onSurfaceVariant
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
                                                .testTag("translate_comment_${comment.id}")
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
                                        if (canDelete) {
                                            Spacer(modifier = Modifier.weight(1f))
                                            IconButton(
                                                onClick = { onDeleteComment(comment.id) },
                                                modifier = Modifier.testTag("delete_comment_${comment.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = stringResource(R.string.action_delete),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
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
}
