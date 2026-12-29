package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Channel
import com.example.data.Video
import com.example.data.VideoCategories
import com.example.data.YouTubeSearchResult
import com.example.data.formatCompactCount
import com.example.ui.UiState
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.VideoCard
import com.example.ui.components.YouVideoLogo
import com.example.ui.components.accentColorFromHex
import com.example.ui.components.thumbnailDrawableRes
import com.example.ui.theme.AmberSpotlight
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline

@Composable
fun HomeScreen(
    videosState: UiState<List<Video>>,
    channels: List<Channel>,
    subscribedChannelIds: Set<String>,
    myChannel: Channel?,
    savedVideoIds: Set<String>,
    selectedCategory: String,
    searchOpen: Boolean,
    searchQuery: String,
    isSeeding: Boolean,
    youtubeResults: YouTubeSearchResult,
    youtubeTrending: List<Video>,
    youtubeGamingVideos: List<Video>,
    youtubeShorts: List<Video>,
    youtubePopularChannels: List<Channel>,
    youtubeCategoryVideos: List<Video>,
    isSearchingYouTube: Boolean,
    youtubeError: String?,
    isYouTubeApiConfigured: Boolean,
    hasInvalidYouTubeKeyFormat: Boolean = false,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onSelectCategory: (String) -> Unit,
    onSetSearchOpen: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onVideoClick: (Video) -> Unit,
    onOpenShort: (Video) -> Unit,
    onCreatorClick: (String) -> Unit,
    onToggleSubscribe: (Channel) -> Unit,
    onToggleSave: (String) -> Unit,
    onShareVideo: (Video) -> Unit,
    onSeedShowcase: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AnimatedVisibility(
                visible = !searchOpen,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    YouVideoLogo()
                    val creatorPreviewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_creator_husky)
                    } else {
                        null
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.testTag("home_creator_credit_row")
                    ) {
                        AsyncImage(
                            model = R.drawable.img_creator_husky,
                            contentDescription = stringResource(R.string.cd_creator_avatar),
                            placeholder = creatorPreviewPainter,
                            error = creatorPreviewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .border(0.8.dp, AmberSpotlight.copy(alpha = 0.75f), CircleShape)
                        )
                        Text(
                            text = stringResource(R.string.home_creator_credit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = searchOpen,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { onSetSearchOpen(false) },
                            modifier = Modifier.testTag("close_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianCard,
                        unfocusedContainerColor = ObsidianCard,
                        focusedBorderColor = CrimsonSignal,
                        unfocusedBorderColor = ObsidianOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input")
                )
            }

            if (!searchOpen) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onSeedShowcase,
                        enabled = !isSeeding,
                        modifier = Modifier.testTag("refresh_catalog_button")
                    ) {
                        if (isSeeding) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = CrimsonSignal,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = stringResource(R.string.action_seed_creators),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    IconButton(
                        onClick = { onSetSearchOpen(true) },
                        modifier = Modifier.testTag("open_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clickable(enabled = myChannel != null) {
                                myChannel?.id?.let(onCreatorClick)
                            }
                            .padding(start = 4.dp)
                            .testTag("header_profile_avatar")
                    ) {
                        ChannelAvatar(
                            name = myChannel?.name ?: "Y",
                            avatarUrl = myChannel?.avatarUrl,
                            avatarPreset = myChannel?.avatarPreset ?: "crimson",
                            size = 34.dp
                        )
                    }
                }
            }
        }

        // Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(VideoCategories.ALL) { category ->
                val selected = category == selectedCategory
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(category) },
                    label = {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ObsidianCard,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = Color.White,
                        selectedLabelColor = Color.Black
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ObsidianOutline,
                        selectedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("category_chip_$category")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val allVideos = (videosState as? UiState.Success)?.data ?: emptyList()
        val hasAnyYouTubeData = youtubeTrending.isNotEmpty() || youtubeGamingVideos.isNotEmpty() || youtubeShorts.isNotEmpty() || youtubeCategoryVideos.isNotEmpty()
        val hasYouTubeSearchHits = youtubeResults.channels.isNotEmpty() || youtubeResults.videos.isNotEmpty() || youtubeResults.shorts.isNotEmpty()

        if (videosState is UiState.Loading && allVideos.isEmpty() && !hasAnyYouTubeData && !hasYouTubeSearchHits) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CrimsonSignal)
            }
        } else if (videosState is UiState.Error && allVideos.isEmpty() && !hasAnyYouTubeData && !hasYouTubeSearchHits) {
            ErrorStateView(message = videosState.message)
        } else {
            val query = searchQuery.trim().lowercase()
            val filtered = allVideos.filter { video ->
                val categoryMatch = selectedCategory == "Todos" || video.category.equals(selectedCategory, ignoreCase = true)
                val queryMatch = query.isEmpty() ||
                    video.title.lowercase().contains(query) ||
                    video.channelName.lowercase().contains(query) ||
                    video.category.lowercase().contains(query)
                categoryMatch && queryMatch
            }

            val showYouTubeBannerInSearch = query.isNotEmpty() && !isYouTubeApiConfigured

            if (allVideos.isEmpty() && !hasAnyYouTubeData && !hasYouTubeSearchHits) {
                EmptyStateView(
                    icon = Icons.Rounded.VideoLibrary,
                    title = "Bem-vindo ao YouVideo",
                    subtitle = "Publique seu primeiro vídeo ou carregue criadores em destaque para explorar o feed.",
                    actionLabel = if (isSeeding) "Carregando…" else stringResource(R.string.action_seed_creators),
                    onAction = if (!isSeeding) onSeedShowcase else null
                )
            } else if (filtered.isEmpty() && youtubeCategoryVideos.isEmpty() && !hasYouTubeSearchHits && !isSearchingYouTube && !showYouTubeBannerInSearch && youtubeError == null && !hasAnyYouTubeData) {
                EmptyStateView(
                    icon = Icons.Rounded.Search,
                    title = stringResource(R.string.label_no_videos),
                    subtitle = "Tente mudar a categoria ou buscar por outro termo.",
                    actionLabel = "Ver todos",
                    onAction = {
                        onSelectCategory("Todos")
                        onSearchQueryChange("")
                    }
                )
            } else {
                val longFiltered = filtered.filter { !it.shortVideo }
                val featured = if (query.isEmpty() && selectedCategory == "Todos") {
                    youtubeTrending.firstOrNull() ?: longFiltered.firstOrNull()
                } else null
                val combinedShorts = if (query.isEmpty() && selectedCategory == "Todos") {
                    (youtubeShorts + allVideos.filter { it.shortVideo }).distinctBy { it.id }
                } else if (query.isEmpty()) {
                    (youtubeShorts.filter { it.category.equals(selectedCategory, ignoreCase = true) } + filtered.filter { it.shortVideo }).distinctBy { it.id }
                } else emptyList()
                val combinedGaming = if (query.isEmpty() && selectedCategory == "Todos") {
                    (youtubeGamingVideos + allVideos.filter { it.category.equals("Games", ignoreCase = true) && !it.shortVideo }).distinctBy { it.id }
                } else emptyList()
                val feedVideos = if (featured != null) longFiltered.filterNot { it.id == featured.id } else longFiltered
                val totalLiveYouTubeItems = youtubeTrending.size + youtubeShorts.size

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding + 20.dp)
                ) {
                    if (query.isEmpty() && selectedCategory == "Todos") {
                        item(key = "youtube_live_status") {
                            YouTubeLiveStatusStrip(
                                channelCount = youtubePopularChannels.size,
                                videoCount = totalLiveYouTubeItems,
                                isLoading = isSearchingYouTube,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (featured != null) {
                        item(key = "featured_${featured.id}") {
                            FeaturedHeroVideoCard(
                                video = featured,
                                onPlay = { onVideoClick(featured) },
                                onCreatorClick = { onCreatorClick(featured.channelId) }
                            )
                        }
                    }

                        val discoverChannels = (channels.filter { it.id != myChannel?.id } + youtubePopularChannels).distinctBy { it.id }
                        if (query.isEmpty() && selectedCategory == "Todos" && discoverChannels.isNotEmpty()) {
                            item(key = "featured_channels_shelf") {
                                FeaturedChannelsShelf(
                                    channels = discoverChannels,
                                    subscribedChannelIds = subscribedChannelIds,
                                    onCreatorClick = onCreatorClick,
                                    onToggleSubscribe = onToggleSubscribe
                                )
                            }
                        }

                        // Dedicated Shorts Shelf (always opens vertically inside ShortsScreen at the exact Short!)
                        if (combinedShorts.isNotEmpty()) {
                            item(key = "shorts_shelf") {
                                ShortsShelf(
                                    shorts = combinedShorts,
                                    onShortClick = onOpenShort
                                )
                            }
                        }

                        // Dedicated Jogos & eSports Shelf
                        if (combinedGaming.isNotEmpty()) {
                            item(key = "gaming_shelf_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SportsEsports,
                                            contentDescription = null,
                                            tint = com.example.ui.theme.CyanTech,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "Jogos & eSports",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    Text(
                                        text = "Ver tudo",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CrimsonSignal,
                                        modifier = Modifier.clickable { onSelectCategory("Games") }
                                    )
                                }
                            }
                            item(key = "gaming_shelf_row") {
                                GamingShelfRow(
                                    videos = combinedGaming,
                                    onVideoClick = { vid ->
                                        if (vid.shortVideo) onOpenShort(vid) else onVideoClick(vid)
                                    }
                                )
                            }
                        }

                        // Live YouTube Search Section (Channels + Shorts + Long Videos)
                        if (query.isNotEmpty() && (isSearchingYouTube || hasYouTubeSearchHits || youtubeError != null)) {
                            item(key = "youtube_live_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = CrimsonSignal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Resultados em destaque",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    if (isSearchingYouTube) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = CrimsonSignal,
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                            }

                            if (youtubeError != null) {
                                item(key = "youtube_search_error") {
                                    YouTubeApiNoticeBanner(
                                        text = "Busca indisponível: $youtubeError",
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (youtubeResults.channels.isNotEmpty()) {
                                item(key = "youtube_search_channels") {
                                    LiveYouTubeChannelsRow(
                                        channels = youtubeResults.channels,
                                        onCreatorClick = onCreatorClick
                                    )
                                }
                            }

                            if (youtubeResults.shorts.isNotEmpty()) {
                                item(key = "youtube_search_shorts") {
                                    ShortsShelf(
                                        shorts = youtubeResults.shorts,
                                        onShortClick = onOpenShort
                                    )
                                }
                            }

                            items(
                                items = youtubeResults.videos,
                                key = { "yt_search_${it.id}" }
                            ) { ytVideo ->
                                VideoCard(
                                    video = ytVideo,
                                    saved = false,
                                    onVideoClick = { onVideoClick(ytVideo) },
                                    onCreatorClick = { onCreatorClick(ytVideo.channelId) },
                                    onToggleSave = { onToggleSave(ytVideo.id) },
                                    onShare = { onShareVideo(ytVideo) }
                                )
                            }
                        }

                        // Live YouTube Category Feed when filtering by Games, Música, Humor, etc.
                        if (query.isEmpty() && selectedCategory != "Todos" && youtubeCategoryVideos.isNotEmpty()) {
                            item(key = "youtube_category_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = CrimsonSignal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "$selectedCategory em alta",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                            items(
                                items = youtubeCategoryVideos,
                                key = { "yt_cat_${it.id}" }
                            ) { ytVideo ->
                                VideoCard(
                                    video = ytVideo,
                                    saved = false,
                                    onVideoClick = {
                                        if (ytVideo.shortVideo) onOpenShort(ytVideo) else onVideoClick(ytVideo)
                                    },
                                    onCreatorClick = { onCreatorClick(ytVideo.channelId) },
                                    onToggleSave = { onToggleSave(ytVideo.id) },
                                    onShare = { onShareVideo(ytVideo) }
                                )
                            }
                        }

                        // Trending Live YouTube Shelf on Home when configured
                        if (query.isEmpty() && selectedCategory == "Todos" && youtubeTrending.isNotEmpty()) {
                            item(key = "youtube_trending_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = CrimsonSignal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Em alta",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                            items(
                                items = youtubeTrending.filterNot { it.id == featured?.id }.take(18),
                                key = { "yt_trend_${it.id}" }
                            ) { ytVideo ->
                                VideoCard(
                                    video = ytVideo,
                                    saved = false,
                                    onVideoClick = {
                                        if (ytVideo.shortVideo) onOpenShort(ytVideo) else onVideoClick(ytVideo)
                                    },
                                    onCreatorClick = { onCreatorClick(ytVideo.channelId) },
                                    onToggleSave = { onToggleSave(ytVideo.id) },
                                    onShare = { onShareVideo(ytVideo) }
                                )
                            }
                        }

                        items(items = feedVideos, key = { it.id }) { video ->
                            VideoCard(
                                video = video,
                                saved = savedVideoIds.contains(video.id),
                                onVideoClick = {
                                    if (video.shortVideo) onOpenShort(video) else onVideoClick(video)
                                },
                                onCreatorClick = { onCreatorClick(video.channelId) },
                                onToggleSave = { onToggleSave(video.id) },
                                onShare = { onShareVideo(video) }
                            )
                        }
                    }
                }
            }
        }
    }

@Composable
private fun FeaturedHeroVideoCard(
    video: Video,
    onPlay: () -> Unit,
    onCreatorClick: () -> Unit
) {
    val accent = accentColorFromHex(video.accentColorHex)
    val fallbackRes = thumbnailDrawableRes(video.thumbnailPreset)
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .height(232.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(24.dp))
            .clickable(onClick = onPlay)
            .testTag("featured_hero_card")
    ) {
        AsyncImage(
            model = if (!video.thumbnailUrl.isNullOrBlank()) video.thumbnailUrl else fallbackRes,
            contentDescription = video.title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.12f),
                            Color.Black.copy(alpha = 0.36f),
                            Color(0xFF0A0A0E).copy(alpha = 0.94f)
                        )
                    )
                )
        )

        Surface(
            color = CrimsonSignal,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "EM DESTAQUE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onCreatorClick)
                ) {
                    ChannelAvatar(
                        name = video.channelName,
                        avatarUrl = video.channelAvatarUrl,
                        avatarPreset = video.channelAvatarPreset,
                        size = 30.dp
                    )
                    Column {
                        Text(
                            text = video.channelName,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatCompactCount(video.viewCount)} views • ${video.category}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Assistir",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortsShelf(
    shorts: List<Video>,
    onShortClick: (Video) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = CrimsonSignal,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "Shorts em alta",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${shorts.size} Shorts",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items = shorts, key = { "short_${it.id}" }) { short ->
                val fallbackRes = thumbnailDrawableRes(short.thumbnailPreset)
                Box(
                    modifier = Modifier
                        .width(138.dp)
                        .height(216.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ObsidianElevated)
                        .clickable { onShortClick(short) }
                        .testTag("home_short_card_${short.id}")
                ) {
                    AsyncImage(
                        model = if (!short.thumbnailUrl.isNullOrBlank()) short.thumbnailUrl else fallbackRes,
                        contentDescription = short.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = short.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatCompactCount(short.viewCount)} views",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GamingShelfRow(
    videos: List<Video>,
    onVideoClick: (Video) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items = videos, key = { "gaming_${it.id}" }) { video ->
            val fallbackRes = thumbnailDrawableRes(video.thumbnailPreset)
            Column(
                modifier = Modifier
                    .width(214.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianCard)
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
                    .clickable { onVideoClick(video) }
                    .testTag("home_gaming_card_${video.id}")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    AsyncImage(
                        model = if (!video.thumbnailUrl.isNullOrBlank()) video.thumbnailUrl else fallbackRes,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = if (video.id.startsWith("ytv_")) "Destaque" else "Games",
                            style = MaterialTheme.typography.labelSmall,
                            color = com.example.ui.theme.CyanTech,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedChannelsShelf(
    channels: List<Channel>,
    subscribedChannelIds: Set<String>,
    onCreatorClick: (String) -> Unit,
    onToggleSubscribe: (Channel) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Canais em destaque",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${channels.size} canais",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items = channels, key = { "featured_ch_${it.id}" }) { channel ->
                val subscribed = subscribedChannelIds.contains(channel.id)
                Column(
                    modifier = Modifier
                        .width(136.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ObsidianCard)
                        .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
                        .clickable { onCreatorClick(channel.id) }
                        .padding(12.dp)
                        .testTag("home_channel_card_${channel.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChannelAvatar(
                        name = channel.name,
                        avatarUrl = channel.avatarUrl,
                        avatarPreset = channel.avatarPreset,
                        size = 54.dp,
                        verified = channel.verified,
                        showLiveRing = subscribed
                    )
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val isExternal = channel.id.startsWith("yt_")
                    Text(
                        text = if (isExternal && channel.subscriberCount == 0L) {
                            channel.handle.ifBlank { "Canal Oficial" }
                        } else {
                            "${formatCompactCount(channel.subscriberCount)} inscritos"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isExternal) CrimsonSignal else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = when {
                            isExternal -> ObsidianElevated
                            subscribed -> ObsidianElevated
                            else -> CrimsonSignal
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isExternal) onCreatorClick(channel.id) else onToggleSubscribe(channel)
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    isExternal -> "Ver canal"
                                    subscribed -> "Inscrito"
                                    else -> "Inscrever"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeLiveStatusStrip(
    channelCount: Int,
    videoCount: Int,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianCard,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, CrimsonSignal.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
            .testTag("youtube_live_status_strip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = CrimsonSignal,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = CrimsonSignal,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = if (isLoading && videoCount == 0) {
                    "Sincronizando $channelCount canais…"
                } else {
                    "YouVideo Ao Vivo • $channelCount canais • $videoCount vídeos e Shorts"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun YouTubeApiNoticeBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianCard,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp))
            .testTag("youtube_api_notice_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = CrimsonSignal,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LiveYouTubeChannelsRow(
    channels: List<Channel>,
    onCreatorClick: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items = channels, key = { "yt_ch_${it.id}" }) { channel ->
            Column(
                modifier = Modifier
                    .width(126.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianCard)
                    .border(1.dp, CrimsonSignal.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .clickable { onCreatorClick(channel.id) }
                    .padding(10.dp)
                    .testTag("yt_channel_card_${channel.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ChannelAvatar(
                    name = channel.name,
                    avatarUrl = channel.avatarUrl,
                    avatarPreset = channel.avatarPreset,
                    size = 48.dp,
                    verified = true
                )
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (channel.subscriberCount > 0L) {
                        "${formatCompactCount(channel.subscriberCount)} inscritos"
                    } else {
                        "Canal Oficial"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


