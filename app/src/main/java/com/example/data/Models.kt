package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.abs

object VideoCategories {
    val ALL = listOf(
        "Todos", "Cinema", "Música", "Viagem", "Tecnologia",
        "Games", "Esportes", "Ciência", "Tutoriais", "Vlogs", "Humor"
    )
    val UPLOAD_OPTIONS = listOf(
        "Cinema", "Música", "Viagem", "Tecnologia",
        "Games", "Esportes", "Ciência", "Tutoriais", "Vlogs", "Humor"
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val channelId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarUrl: String? = null,
    val avatarPreset: String = "crimson",
    val bannerPreset: String = "cinema",
    val subscriberCount: Long = 0L,
    val videoCount: Long = 0L,
    val verified: Boolean = false,
    val starter: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Video(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val channelHandle: String = "",
    val channelAvatarUrl: String? = null,
    val channelAvatarPreset: String = "crimson",
    val title: String = "",
    val description: String = "",
    val category: String = "Cinema",
    val videoUrl: String? = null,
    val thumbnailUrl: String? = null,
    val thumbnailPreset: String = "cinema",
    val durationSeconds: Long = 0L,
    val accentColorHex: String = "#FF2E4D",
    val chapters: List<String> = emptyList(),
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val shortVideo: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedChapters(): List<VideoChapter> = chapters.mapNotNull { raw ->
        val parts = raw.split("|", limit = 2)
        if (parts.size != 2) return@mapNotNull null
        val seconds = parseTimestampToSeconds(parts[0].trim()) ?: return@mapNotNull null
        VideoChapter(label = parts[1].trim(), timeLabel = parts[0].trim(), seconds = seconds)
    }
}

data class VideoChapter(
    val label: String,
    val timeLabel: String,
    val seconds: Int
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatarUrl: String? = null,
    val authorAvatarPreset: String = "crimson",
    val text: String = "",
    val likeCount: Long = 0L,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Subscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val channelHandle: String = "",
    val channelAvatarUrl: String? = null,
    val avatarPreset: String = "crimson",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoInteraction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommentLike(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val commentId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val progressSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun parseTimestampToSeconds(raw: String): Int? {
    val parts = raw.split(":")
    return when (parts.size) {
        2 -> {
            val m = parts[0].toIntOrNull() ?: return null
            val s = parts[1].toIntOrNull() ?: return null
            m * 60 + s
        }
        3 -> {
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val s = parts[2].toIntOrNull() ?: return null
            h * 3600 + m * 60 + s
        }
        else -> null
    }
}

fun formatDuration(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", m, s)
    }
}

fun formatCompactCount(count: Long): String {
    val absCount = abs(count)
    return when {
        absCount >= 1_000_000 -> String.format(Locale.getDefault(), "%.1f mi", count / 1_000_000.0)
            .replace(".0 ", " ")
        absCount >= 1_000 -> String.format(Locale.getDefault(), "%.1f mil", count / 1_000.0)
            .replace(".0 ", " ")
        else -> count.toString()
    }
}

fun formatRelativeTime(timestamp: Timestamp?): String {
    val seconds = timestamp?.seconds ?: return "agora"
    val nowSeconds = System.currentTimeMillis() / 1000L
    val diff = (nowSeconds - seconds).coerceAtLeast(0L)
    return when {
        diff < 60 -> "agora"
        diff < 3600 -> "há ${diff / 60} min"
        diff < 86_400 -> "há ${diff / 3600} h"
        diff < 604_800 -> {
            val days = diff / 86_400
            if (days == 1L) "há 1 dia" else "há $days dias"
        }
        diff < 2_592_000 -> {
            val weeks = diff / 604_800
            if (weeks == 1L) "há 1 sem" else "há $weeks sem"
        }
        else -> {
            val months = (diff / 2_592_000).coerceAtLeast(1L)
            if (months == 1L) "há 1 mês" else "há $months meses"
        }
    }
}

fun generateHandle(displayName: String): String {
    val clean = displayName
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]"), "")
        .take(24)
        .ifBlank { "criador" }
    return "@$clean"
}
