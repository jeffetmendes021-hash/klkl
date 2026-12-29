package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Video
import com.example.data.formatCompactCount
import com.example.data.formatDuration
import com.example.data.formatRelativeTime
import com.example.ui.theme.AmberSpotlight
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.CyanTech
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VioletStudio

fun accentColorFromHex(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        CrimsonSignal
    }
}

fun presetGradient(preset: String): List<Color> = when (preset) {
    "violet", "music" -> listOf(VioletStudio, Color(0xFF4F2B9D))
    "amber", "travel" -> listOf(AmberSpotlight, Color(0xFFCC6B1F))
    "cyan", "tech", "science" -> listOf(CyanTech, Color(0xFF1467B5))
    "emerald", "sports", "games" -> listOf(EmeraldLive, Color(0xFF0E7A56))
    "humor", "tutorial" -> listOf(Color(0xFFFF7A3D), Color(0xFFD6285A))
    "vlog" -> listOf(Color(0xFFEC4899), Color(0xFF7C3AED))
    "obsidian" -> listOf(Color(0xFF2B2F42), Color(0xFF13151F))
    else -> listOf(CrimsonSignal, Color(0xFF9C1633))
}

fun thumbnailDrawableRes(preset: String): Int = when (preset) {
    "music", "games", "humor" -> R.drawable.img_thumb_music_1798240279949
    "travel", "sports", "vlog" -> R.drawable.img_thumb_travel_1798240281277
    else -> R.drawable.img_thumb_cinema_1798240281318
}

@Composable
fun YouVideoLogo(
    modifier: Modifier = Modifier,
    large: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (large) 10.dp else 8.dp)
    ) {
        if (!large) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_youvideo_unique_logo_1798304796285)
            } else {
                null
            }
            AsyncImage(
                model = R.drawable.img_youvideo_unique_logo_1798304796285,
                contentDescription = stringResource(R.string.cd_logo),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(VioletStudio, CrimsonSignal, AmberSpotlight)),
                        shape = RoundedCornerShape(10.dp)
                    )
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "You",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                style = if (large) MaterialTheme.typography.displayLarge else MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Video",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                style = if (large) MaterialTheme.typography.displayLarge else MaterialTheme.typography.titleLarge,
                color = CrimsonSignal
            )
        }
    }
}

@Composable
fun ChannelAvatar(
    name: String,
    avatarUrl: String?,
    avatarPreset: String,
    size: Dp = 42.dp,
    verified: Boolean = false,
    showLiveRing: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(size)) {
        val ringModifier = if (showLiveRing) {
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(2.dp, Brush.linearGradient(listOf(CrimsonSignal, AmberSpotlight)), CircleShape)
                .padding(2.dp)
        } else {
            Modifier.fillMaxSize()
        }

        Box(
            modifier = ringModifier
                .clip(CircleShape)
                .background(Brush.linearGradient(presetGradient(avatarPreset))),
            contentAlignment = Alignment.Center
        ) {
            val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Y"
            Text(
                text = initial,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                style = if (size >= 64.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium
            )
            if (!avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = stringResource(R.string.cd_channel_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (verified) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = CyanTech,
                modifier = Modifier
                    .size((size.value * 0.34f).coerceIn(14f, 24f).dp)
                    .align(Alignment.BottomEnd)
                    .background(MaterialTheme.colorScheme.background, CircleShape)
                    .padding(1.dp)
            )
        }
    }
}

@Composable
fun VideoThumbnailImage(
    thumbnailUrl: String?,
    thumbnailPreset: String,
    durationSeconds: Long,
    shortVideo: Boolean = false,
    accentColor: Color = CrimsonSignal,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 16f / 9f
) {
    val fallbackRes = thumbnailDrawableRes(thumbnailPreset)
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianCard)
    ) {
        AsyncImage(
            model = if (!thumbnailUrl.isNullOrBlank()) thumbnailUrl else fallbackRes,
            contentDescription = stringResource(R.string.cd_video_thumbnail),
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
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.45f))
                    )
                )
        )

        if (shortVideo) {
            Surface(
                color = CrimsonSignal,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "SHORTS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        if (durationSeconds > 0L) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = formatDuration(durationSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        // Subtle accent bottom edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .align(Alignment.BottomCenter)
                .background(accentColor.copy(alpha = 0.65f))
        )
    }
}

@Composable
fun VideoCard(
    video: Video,
    saved: Boolean,
    onVideoClick: () -> Unit,
    onCreatorClick: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = accentColorFromHex(video.accentColorHex)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onVideoClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("video_card_${video.id}")
    ) {
        VideoThumbnailImage(
            thumbnailUrl = video.thumbnailUrl,
            thumbnailPreset = video.thumbnailPreset,
            durationSeconds = video.durationSeconds,
            shortVideo = video.shortVideo,
            accentColor = accent
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .clickable(onClick = onCreatorClick)
                    .padding(end = 12.dp)
                    .testTag("video_creator_avatar_${video.channelId}")
            ) {
                ChannelAvatar(
                    name = video.channelName,
                    avatarUrl = video.channelAvatarUrl,
                    avatarPreset = video.channelAvatarPreset,
                    size = 42.dp
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${video.channelName} • ${formatCompactCount(video.viewCount)} views • ${formatRelativeTime(video.createdAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (video.category.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = video.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (video.likeCount > 0L) {
                            Surface(
                                color = ObsidianElevated,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${formatCompactCount(video.likeCount)} curtidas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        } else if (video.commentCount > 0L) {
                            Surface(
                                color = ObsidianElevated,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${formatCompactCount(video.commentCount)} coment.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row {
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.testTag("save_video_${video.id}")
                ) {
                    Icon(
                        imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = stringResource(if (saved) R.string.action_saved else R.string.action_save),
                        tint = if (saved) AmberSpotlight else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("share_video_${video.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.action_share),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SubscribeButton(
    subscribed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val bgColor by animateColorAsState(
        targetValue = if (subscribed) ObsidianElevated else CrimsonSignal,
        animationSpec = spring(),
        label = "sub_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (subscribed) MaterialTheme.colorScheme.onSurface else Color.White,
        animationSpec = spring(),
        label = "sub_fg"
    )

    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bgColor,
            contentColor = contentColor
        ),
        border = if (subscribed) androidx.compose.foundation.BorderStroke(1.dp, ObsidianOutline) else null,
        contentPadding = if (compact) {
            androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        } else {
            androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 10.dp)
        },
        modifier = modifier.testTag("subscribe_button")
    ) {
        if (subscribed) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = AmberSpotlight
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = stringResource(if (subscribed) R.string.action_subscribed else R.string.action_subscribe),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(ObsidianElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CrimsonSignal,
                modifier = Modifier.size(34.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonSignal)
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun ErrorStateView(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    EmptyStateView(
        icon = Icons.Rounded.ErrorOutline,
        title = "Ops, algo deu errado",
        subtitle = message,
        actionLabel = if (onRetry != null) stringResource(R.string.action_retry) else null,
        onAction = onRetry,
        modifier = modifier
    )
}
