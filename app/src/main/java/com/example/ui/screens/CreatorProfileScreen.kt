package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Channel
import com.example.data.Video
import com.example.data.WatchHistoryEntry
import com.example.data.formatCompactCount
import com.example.data.formatRelativeTime
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SubscribeButton
import com.example.ui.components.VideoCard
import com.example.ui.components.presetGradient
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppLanguageManager
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.CyanTech
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline

@Composable
fun CreatorProfileScreen(
    channel: Channel?,
    videos: List<Video>,
    savedVideos: List<Video>,
    historyEntries: List<WatchHistoryEntry>,
    allVideos: List<Video>,
    isOwnProfile: Boolean,
    subscribed: Boolean,
    showBackButton: Boolean,
    savedVideoIds: Set<String>,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onToggleSubscribe: (Channel) -> Unit,
    onVideoClick: (Video) -> Unit,
    onCreatorClick: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onShareVideo: (Video) -> Unit,
    onShareChannel: (Channel) -> Unit,
    onDeleteVideo: (Video) -> Unit,
    onUpdateChannel: (name: String, handle: String, bio: String, avatarPreset: String, bannerPreset: String) -> Unit,
    onSignOut: () -> Unit,
    isExternalYouTubeChannel: Boolean = false,
    isLoadingExternalChannel: Boolean = false,
    onOpenExternalUrl: ((String) -> Unit)? = null,
    onShortClick: ((Video) -> Unit)? = null,
    isGuestProfile: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    if (channel == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = CrimsonSignal)
        }
        return
    }

    val creatorVideos = remember(videos, channel.id) { videos.filter { it.channelId == channel.id } }
    val longVideos = remember(creatorVideos) { creatorVideos.filter { !it.shortVideo } }
    val shorts = remember(creatorVideos) { creatorVideos.filter { it.shortVideo } }
    val totalViews = remember(creatorVideos) { creatorVideos.sumOf { it.viewCount } }

    val context = LocalContext.current
    val currentLanguageTag by AppLanguageManager.currentLanguageTag.collectAsStateWithLifecycle()

    val videosTabLabel = stringResource(R.string.tab_videos)
    val shortsTabLabel = stringResource(R.string.tab_shorts)
    val savedTabLabel = stringResource(R.string.tab_saved)
    val aboutTabLabel = stringResource(R.string.tab_about)

    val tabs = if (isOwnProfile) {
        listOf(videosTabLabel, shortsTabLabel, savedTabLabel, aboutTabLabel)
    } else {
        listOf(videosTabLabel, shortsTabLabel, aboutTabLabel)
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var pendingDeleteVideo by remember { mutableStateOf<Video?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomContentPadding + 28.dp)
    ) {
        // Banner + Avatar Header
        item(key = "header") {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .background(Brush.linearGradient(presetGradient(channel.bannerPreset)))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.55f))
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showBackButton) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .testTag("creator_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back),
                                    tint = Color.White
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = { onShareChannel(channel) },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .testTag("share_channel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.action_share),
                                    tint = Color.White
                                )
                            }
                            if (isOwnProfile) {
                                IconButton(
                                    onClick = onSignOut,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .testTag("sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = stringResource(R.string.action_sign_out),
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Channel Photo Overlapping Banner
                Box(
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .align(Alignment.BottomStart)
                        .offset(y = 42.dp)
                        .clip(CircleShape)
                        .border(4.dp, MaterialTheme.colorScheme.background, CircleShape)
                ) {
                    ChannelAvatar(
                        name = channel.name,
                        avatarUrl = channel.avatarUrl,
                        avatarPreset = channel.avatarPreset,
                        size = 86.dp,
                        verified = channel.verified
                    )
                }
            }

            Spacer(modifier = Modifier.height(50.dp))

            // Creator Name, Handle, Bio & Action Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (channel.verified) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Canal verificado",
                            tint = CyanTech,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Text(
                    text = channel.handle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Metrics Row (Subscribers/Shorts, Videos, Total Views)
                val shownVideoCount = if (isExternalYouTubeChannel && channel.videoCount > creatorVideos.size) {
                    channel.videoCount
                } else {
                    creatorVideos.size.toLong()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ObsidianCard)
                        .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (isExternalYouTubeChannel && channel.subscriberCount == 0L) {
                        MetricItem(
                            value = formatCompactCount(shorts.size.toLong()),
                            label = shortsTabLabel
                        )
                    } else {
                        MetricItem(
                            value = formatCompactCount(channel.subscriberCount),
                            label = stringResource(R.string.metric_subscribers)
                        )
                    }
                    MetricDivider()
                    MetricItem(
                        value = formatCompactCount(shownVideoCount),
                        label = stringResource(R.string.metric_videos)
                    )
                    MetricDivider()
                    MetricItem(
                        value = formatCompactCount(totalViews),
                        label = if (isExternalYouTubeChannel) {
                            stringResource(R.string.metric_recent_views)
                        } else {
                            stringResource(R.string.metric_views)
                        }
                    )
                }

                if (channel.bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = channel.bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isOwnProfile && isGuestProfile) {
                    Button(
                        onClick = { showEditDialog = true },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ObsidianElevated,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("edit_channel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_edit_channel))
                    }
                } else if (isOwnProfile) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showEditDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ObsidianElevated,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_channel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_edit_channel))
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("profile_logout_button")
                        ) {
                            Text(stringResource(R.string.action_sign_out))
                        }
                    }
                } else {
                    SubscribeButton(
                        subscribed = subscribed,
                        onClick = { onToggleSubscribe(channel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            PrimaryTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = CrimsonSignal
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selectedTabIndex == index) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        modifier = Modifier.testTag("profile_tab_$title")
                    )
                }
            }
        }

        when (tabs.getOrNull(selectedTabIndex)) {
            videosTabLabel -> {
                if (longVideos.isEmpty() && isLoadingExternalChannel) {
                    item(key = "loading_external_videos") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CrimsonSignal)
                        }
                    }
                } else if (longVideos.isEmpty()) {
                    item(key = "empty_long") {
                        EmptyStateView(
                            icon = Icons.Rounded.VideoLibrary,
                            title = "Nenhum vídeo publicado ainda",
                            subtitle = if (isOwnProfile) {
                                "Toque em Enviar na barra inferior para publicar seu primeiro vídeo no YouVideo."
                            } else {
                                "Este criador ainda não enviou vídeos longos."
                            }
                        )
                    }
                } else {
                    items(items = longVideos, key = { "creator_vid_${it.id}" }) { video ->
                        Column {
                            VideoCard(
                                video = video,
                                saved = savedVideoIds.contains(video.id),
                                onVideoClick = { onVideoClick(video) },
                                onCreatorClick = {},
                                onToggleSave = { onToggleSave(video.id) },
                                onShare = { onShareVideo(video) }
                            )
                            if (isOwnProfile) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { pendingDeleteVideo = video },
                                        modifier = Modifier.testTag("delete_video_${video.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.action_delete),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            shortsTabLabel -> {
                if (shorts.isEmpty()) {
                    item(key = "empty_shorts") {
                        EmptyStateView(
                            icon = Icons.Rounded.VideoLibrary,
                            title = "Sem Shorts por aqui",
                            subtitle = "Vídeos verticais e curtos enviados por ${channel.name} aparecerão aqui."
                        )
                    }
                } else {
                    items(items = shorts, key = { "creator_short_${it.id}" }) { video ->
                        VideoCard(
                            video = video,
                            saved = savedVideoIds.contains(video.id),
                            onVideoClick = { onShortClick?.invoke(video) ?: onVideoClick(video) },
                            onCreatorClick = {},
                            onToggleSave = { onToggleSave(video.id) },
                            onShare = { onShareVideo(video) }
                        )
                    }
                }
            }

            savedTabLabel -> {
                if (savedVideos.isEmpty()) {
                    item(key = "empty_saved") {
                        EmptyStateView(
                            icon = Icons.Rounded.Bookmark,
                            title = stringResource(R.string.label_watch_later),
                            subtitle = "Salve vídeos no ícone de marcador para assistir quando quiser."
                        )
                    }
                } else {
                    items(items = savedVideos, key = { "saved_${it.id}" }) { video ->
                        VideoCard(
                            video = video,
                            saved = true,
                            onVideoClick = { onVideoClick(video) },
                            onCreatorClick = { onCreatorClick(video.channelId) },
                            onToggleSave = { onToggleSave(video.id) },
                            onShare = { onShareVideo(video) }
                        )
                    }
                }
            }

            aboutTabLabel -> {
                item(key = "about_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(ObsidianCard)
                                .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Sobre o canal",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = channel.bio.ifBlank { "Sem descrição adicionada." },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Criado ${formatRelativeTime(channel.createdAt)} • ${formatCompactCount(channel.subscriberCount)} inscritos • ${formatCompactCount(totalViews)} visualizações totais",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isOwnProfile && historyEntries.isNotEmpty()) {
                            val historyVideos = historyEntries.mapNotNull { entry ->
                                allVideos.firstOrNull { it.id == entry.videoId }
                            }
                            if (historyVideos.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = CrimsonSignal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.label_history),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                historyVideos.take(5).forEach { vid ->
                                    VideoCard(
                                        video = vid,
                                        saved = savedVideoIds.contains(vid.id),
                                        onVideoClick = { onVideoClick(vid) },
                                        onCreatorClick = { onCreatorClick(vid.channelId) },
                                        onToggleSave = { onToggleSave(vid.id) },
                                        onShare = { onShareVideo(vid) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isOwnProfile) {
            item(key = "profile_settings_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Language selector card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(ObsidianCard)
                            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
                            .padding(16.dp)
                            .testTag("language_settings_card"),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = CyanTech,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.label_language_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.label_language_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppLanguageManager.supportedLanguages.forEach { option ->
                                val selected = currentLanguageTag == option.tag
                                Surface(
                                    onClick = {
                                        AppLanguageManager.setLanguage(context, option.tag)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) CrimsonSignal else ObsidianElevated,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) CrimsonSignal else ObsidianOutline,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .testTag("language_option_${option.tag}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Guest session footer status
                    if (isGuestProfile) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(ObsidianCard)
                                .border(1.dp, EmeraldLive.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("guest_status_footer"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldLive.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonOutline,
                                    contentDescription = null,
                                    tint = EmeraldLive,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.label_connected_as_guest),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.label_guest_session_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldLive)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditChannelDialog(
            channel = channel,
            onDismiss = { showEditDialog = false },
            onSave = { name, handle, bio, avatarPreset, bannerPreset ->
                onUpdateChannel(name, handle, bio, avatarPreset, bannerPreset)
                showEditDialog = false
            }
        )
    }

    pendingDeleteVideo?.let { video ->
        AlertDialog(
            onDismissRequest = { pendingDeleteVideo = null },
            title = { Text("Excluir vídeo?") },
            text = { Text("“${video.title}” será removido permanentemente do seu canal.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteVideo(video)
                        pendingDeleteVideo = null
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteVideo = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun MetricItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MetricDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(ObsidianOutline)
    )
}

@Composable
private fun EditChannelDialog(
    channel: Channel,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(channel.name) }
    var handle by remember { mutableStateOf(channel.handle) }
    var bio by remember { mutableStateOf(channel.bio) }
    var avatarPreset by remember { mutableStateOf(channel.avatarPreset) }
    var bannerPreset by remember { mutableStateOf(channel.bannerPreset) }

    val presets = listOf("crimson", "violet", "amber", "cyan", "emerald", "obsidian")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_edit_channel)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Nome do canal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.take(50) },
                    label = { Text("@identificador") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(400) },
                    label = { Text("Biografia do canal") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Cor da capa / avatar", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presets) { preset ->
                        val selected = bannerPreset == preset
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(presetGradient(preset)))
                                .then(
                                    if (selected) Modifier.border(2.5.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable {
                                    avatarPreset = preset
                                    bannerPreset = preset
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, handle, bio, avatarPreset, bannerPreset) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonSignal)
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
