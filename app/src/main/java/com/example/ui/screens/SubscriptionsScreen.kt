package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Channel
import com.example.data.Video
import com.example.data.formatCompactCount
import com.example.ui.UiState
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.SubscribeButton
import com.example.ui.components.VideoCard
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianOutline

@Composable
fun SubscriptionsScreen(
    channelsState: UiState<List<Channel>>,
    videosState: UiState<List<Video>>,
    subscribedChannelIds: Set<String>,
    savedVideoIds: Set<String>,
    selectedChannelFilterId: String?,
    currentUserId: String,
    bottomContentPadding: Dp,
    onSelectChannelFilter: (String?) -> Unit,
    onCreatorClick: (String) -> Unit,
    onToggleSubscribe: (Channel) -> Unit,
    onVideoClick: (Video) -> Unit,
    onToggleSave: (String) -> Unit,
    onShareVideo: (Video) -> Unit,
    modifier: Modifier = Modifier
) {
    var feedMode by remember { mutableStateOf("Todos") }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Feed de Inscritos",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (selectedChannelFilterId != null) {
                Surface(
                    color = CrimsonSignal.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.clickable { onSelectChannelFilter(null) }
                ) {
                    Text(
                        text = "Limpar filtro",
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonSignal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (channelsState is UiState.Loading || videosState is UiState.Loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CrimsonSignal)
            }
            return
        }

        if (channelsState is UiState.Error) {
            ErrorStateView(message = channelsState.message)
            return
        }

        if (videosState is UiState.Error) {
            ErrorStateView(message = videosState.message)
            return
        }

        val allChannels = (channelsState as UiState.Success).data
        val allVideos = (videosState as UiState.Success).data
        val subscribedChannels = allChannels.filter { subscribedChannelIds.contains(it.id) }
        val discoverChannels = allChannels.filter { !subscribedChannelIds.contains(it.id) && it.id != currentUserId }

        val subscribedFeed = allVideos.filter { video ->
            val inSubs = subscribedChannelIds.contains(video.channelId)
            val matchesChannel = selectedChannelFilterId == null || video.channelId == selectedChannelFilterId
            val matchesMode = when (feedMode) {
                "Shorts" -> video.shortVideo
                "Hoje" -> {
                    val seconds = video.createdAt?.seconds ?: 0L
                    (System.currentTimeMillis() / 1000L - seconds) <= 86_400L
                }
                else -> true
            }
            inSubs && matchesChannel && matchesMode
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding + 20.dp)
        ) {
            if (subscribedChannels.isNotEmpty()) {
                item(key = "subscribed_avatars") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(items = subscribedChannels, key = { it.id }) { channel ->
                            val isFiltered = selectedChannelFilterId == channel.id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clickable { onCreatorClick(channel.id) }
                                    .testTag("sub_avatar_${channel.id}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .then(
                                            if (isFiltered) Modifier.border(2.dp, CrimsonSignal, RoundedCornerShape(999.dp)).padding(2.dp)
                                            else Modifier
                                        )
                                ) {
                                    ChannelAvatar(
                                        name = channel.name,
                                        avatarUrl = channel.avatarUrl,
                                        avatarPreset = channel.avatarPreset,
                                        size = 56.dp,
                                        verified = channel.verified,
                                        showLiveRing = true
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isFiltered) CrimsonSignal else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                item(key = "sub_filters") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf("Todos", "Hoje", "Shorts")) { mode ->
                            val selected = feedMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { feedMode = mode },
                                label = { Text(mode, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianCard,
                                    selectedContainerColor = Color.White,
                                    selectedLabelColor = Color.Black
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianOutline,
                                    selectedBorderColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }

            if (subscribedChannels.isEmpty()) {
                item(key = "empty_subs") {
                    EmptyStateView(
                        icon = Icons.Rounded.Subscriptions,
                        title = stringResource(R.string.label_no_subscriptions),
                        subtitle = "Inscreva-se nos criadores abaixo para acompanhar seus novos vídeos em tempo real."
                    )
                }
            } else if (subscribedFeed.isEmpty()) {
                item(key = "empty_filtered_subs") {
                    EmptyStateView(
                        icon = Icons.Rounded.Subscriptions,
                        title = "Nenhum vídeo nesse filtro",
                        subtitle = "Assim que seus canais favoritos publicarem, eles aparecerão aqui."
                    )
                }
            } else {
                items(items = subscribedFeed, key = { it.id }) { video ->
                    VideoCard(
                        video = video,
                        saved = savedVideoIds.contains(video.id),
                        onVideoClick = { onVideoClick(video) },
                        onCreatorClick = { onCreatorClick(video.channelId) },
                        onToggleSave = { onToggleSave(video.id) },
                        onShare = { onShareVideo(video) }
                    )
                }
            }

            if (discoverChannels.isNotEmpty()) {
                item(key = "discover_header") {
                    Text(
                        text = "Descobrir criadores",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp)
                    )
                }

                items(items = discoverChannels, key = { "discover_${it.id}" }) { channel ->
                    CreatorDiscoverRow(
                        channel = channel,
                        subscribed = subscribedChannelIds.contains(channel.id),
                        onClick = { onCreatorClick(channel.id) },
                        onToggleSubscribe = { onToggleSubscribe(channel) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatorDiscoverRow(
    channel: Channel,
    subscribed: Boolean,
    onClick: () -> Unit,
    onToggleSubscribe: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianCard)
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("discover_creator_${channel.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ChannelAvatar(
            name = channel.name,
            avatarUrl = channel.avatarUrl,
            avatarPreset = channel.avatarPreset,
            size = 50.dp,
            verified = channel.verified
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${channel.handle} • ${formatCompactCount(channel.subscriberCount)} inscritos",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        SubscribeButton(
            subscribed = subscribed,
            onClick = onToggleSubscribe,
            compact = true
        )
    }
}
