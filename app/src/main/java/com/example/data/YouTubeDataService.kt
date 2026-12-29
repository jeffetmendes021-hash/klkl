package com.example.data

import com.example.security.ApiSecurityGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

data class YouTubeSearchResult(
    val channels: List<Channel> = emptyList(),
    val videos: List<Video> = emptyList(),
    val shorts: List<Video> = emptyList()
)

object YouTubeDataService {
    private const val BASE_URL = "https://www.googleapis.com/youtube/v3"
    private val YOUTUBE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")
    private val ISO_DURATION_REGEX = Regex("^PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?$")

    fun isConfigured(): Boolean = ApiSecurityGuard.isYouTubeKeyConfigured()

    fun categoryIdFor(youVideoCategory: String): String? = when (youVideoCategory) {
        "Cinema" -> "1"
        "Música" -> "10"
        "Viagem" -> "19"
        "Tecnologia" -> "28"
        "Games" -> "20"
        "Esportes" -> "17"
        "Ciência" -> "28"
        "Tutoriais" -> "27"
        "Vlogs" -> "22"
        "Humor" -> "23"
        else -> null
    }

    fun extractYouTubeVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val patterns = listOf(
            Regex("(?:youtube\\.com/watch\\?v=|youtube\\.com/shorts/|youtu\\.be/|youtube\\.com/embed/|youtube-nocookie\\.com/embed/)([a-zA-Z0-9_-]{11})")
        )
        for (pattern in patterns) {
            val match = pattern.find(url)?.groupValues?.getOrNull(1)
            if (match != null && YOUTUBE_ID_REGEX.matches(match)) return match
        }
        return null
    }

    private fun parseIsoDurationSeconds(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val match = ISO_DURATION_REGEX.matchEntire(raw) ?: return 0L
        val h = match.groupValues.getOrNull(1)?.toLongOrNull() ?: 0L
        val m = match.groupValues.getOrNull(2)?.toLongOrNull() ?: 0L
        val s = match.groupValues.getOrNull(3)?.toLongOrNull() ?: 0L
        return h * 3600L + m * 60L + s
    }

    private fun detectShortVideo(title: String, description: String, durationSeconds: Long): Boolean {
        val lowerTitle = title.lowercase()
        val lowerDesc = description.lowercase()
        if (lowerTitle.contains("#shorts") || lowerTitle.contains("#short") || lowerDesc.contains("#shorts")) {
            return durationSeconds == 0L || durationSeconds <= 180L
        }
        return durationSeconds in 1L..60L
    }

    private fun categoryLabelFromId(id: String?): String = when (id) {
        "1" -> "Cinema"
        "10" -> "Música"
        "17" -> "Esportes"
        "19" -> "Viagem"
        "20" -> "Games"
        "22" -> "Vlogs"
        "23" -> "Humor"
        "27" -> "Tutoriais"
        "28" -> "Tecnologia"
        else -> "Vlogs"
    }

    private fun accentForCategory(category: String): String = when (category) {
        "Games" -> "#2CE59B"
        "Música" -> "#9B6BFF"
        "Tecnologia", "Ciência" -> "#38C9FF"
        "Viagem" -> "#FFB547"
        "Humor", "Tutoriais" -> "#FF7A3D"
        "Esportes" -> "#2CE59B"
        "Vlogs" -> "#EC4899"
        else -> "#FF2E4D"
    }

    // ---- Search Layer (Channels + Videos + Shorts) ----

    suspend fun searchYouTube(query: String, maxResults: Int = 18): Result<YouTubeSearchResult> =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) return@withContext Result.success(YouTubeSearchResult())
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext Result.success(YouTubeSearchResult())

            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = "$BASE_URL/search?part=snippet&q=$encoded&type=channel,video&maxResults=$maxResults"
                val json = getJson(url)
                val items = json.optJSONArray("items") ?: return@runCatching YouTubeSearchResult()

                val foundChannels = mutableListOf<Channel>()
                val rawVideoIds = mutableListOf<String>()

                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val idObj = item.optJSONObject("id") ?: continue
                    val snippet = item.optJSONObject("snippet") ?: continue
                    val kind = idObj.optString("kind")

                    val thumbs = snippet.optJSONObject("thumbnails")
                    val thumbUrl = thumbs?.optJSONObject("high")?.optString("url")
                        ?: thumbs?.optJSONObject("medium")?.optString("url")
                        ?: thumbs?.optJSONObject("default")?.optString("url")

                    when (kind) {
                        "youtube#channel" -> {
                            val ytChannelId = idObj.optString("channelId")
                            if (ytChannelId.isNotBlank()) {
                                val title = snippet.optString("title", "Canal Oficial")
                                foundChannels.add(
                                    Channel(
                                        id = "yt_$ytChannelId",
                                        ownerId = "youtube_api",
                                        name = title,
                                        handle = generateHandle(title),
                                        bio = snippet.optString("description", "Canal em destaque no YouVideo."),
                                        avatarUrl = thumbUrl,
                                        avatarPreset = "crimson",
                                        bannerPreset = "cinema",
                                        subscriberCount = 0L,
                                        videoCount = 0L,
                                        verified = true,
                                        starter = false
                                    )
                                )
                            }
                        }

                        "youtube#video" -> {
                            val ytVideoId = idObj.optString("videoId")
                            if (ytVideoId.isNotBlank()) rawVideoIds.add(ytVideoId)
                        }
                    }
                }

                // Hydrate video details so durations, stats, and Short detection are 100% accurate
                val hydratedVideos = if (rawVideoIds.isNotEmpty()) {
                    fetchVideosByIds(rawVideoIds)
                } else emptyList()

                val enrichedChannels = if (foundChannels.isNotEmpty()) {
                    hydrateChannels(foundChannels)
                } else emptyList()

                YouTubeSearchResult(
                    channels = enrichedChannels,
                    videos = hydratedVideos.filter { !it.shortVideo },
                    shorts = hydratedVideos.filter { it.shortVideo }
                )
            }
        }

    // ---- Trending & Category Videos Layer ----

    suspend fun fetchTrendingVideos(
        regionCode: String = "BR",
        categoryId: String? = null,
        maxResults: Int = 14
    ): Result<List<Video>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.success(emptyList())
        runCatching {
            val categoryParam = if (!categoryId.isNullOrBlank()) "&videoCategoryId=$categoryId" else ""
            val url = "$BASE_URL/videos?part=snippet,contentDetails,statistics&chart=mostPopular&regionCode=$regionCode$categoryParam&maxResults=$maxResults"
            val json = getJson(url)
            parseVideosList(json)
        }
    }

    // ---- Gaming Videos & Channels Layer ----

    suspend fun fetchGamingVideos(
        regionCode: String = "BR",
        maxResults: Int = 14
    ): Result<List<Video>> = fetchTrendingVideos(regionCode = regionCode, categoryId = "20", maxResults = maxResults)

    suspend fun fetchPopularChannels(
        query: String = "games brasil entretenimento musica tecnologia",
        maxResults: Int = 12
    ): Result<List<Channel>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.success(emptyList())
        runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "$BASE_URL/search?part=snippet&type=channel&order=viewCount&q=$encoded&maxResults=$maxResults&regionCode=BR"
            val json = getJson(url)
            val items = json.optJSONArray("items") ?: return@runCatching emptyList()
            val baseChannels = buildList {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val ytChannelId = item.optJSONObject("id")?.optString("channelId") ?: continue
                    val snippet = item.optJSONObject("snippet") ?: continue
                    val thumbs = snippet.optJSONObject("thumbnails")
                    val avatarUrl = thumbs?.optJSONObject("high")?.optString("url")
                        ?: thumbs?.optJSONObject("medium")?.optString("url")
                    val title = snippet.optString("title", "Canal Oficial")
                    add(
                        Channel(
                            id = "yt_$ytChannelId",
                            ownerId = "youtube_api",
                            name = title,
                            handle = generateHandle(title),
                            bio = snippet.optString("description", ""),
                            avatarUrl = avatarUrl,
                            avatarPreset = "crimson",
                            bannerPreset = "games",
                            verified = true,
                            starter = false
                        )
                    )
                }
            }
            if (baseChannels.isNotEmpty()) hydrateChannels(baseChannels) else emptyList()
        }
    }

    // ---- Dedicated Shorts Layer ----

    suspend fun fetchYouTubeShorts(
        topic: String = "",
        regionCode: String = "BR",
        maxResults: Int = 14
    ): Result<List<Video>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.success(emptyList())
        runCatching {
            val rawQuery = if (topic.isBlank() || topic == "Todos") "#shorts brasil" else "#shorts $topic"
            val encoded = URLEncoder.encode(rawQuery, "UTF-8")
            val url = "$BASE_URL/search?part=snippet&type=video&videoDuration=short&order=viewCount&q=$encoded&regionCode=$regionCode&maxResults=$maxResults"
            val json = getJson(url)
            val items = json.optJSONArray("items") ?: return@runCatching emptyList()
            val ids = buildList {
                for (i in 0 until items.length()) {
                    val id = items.optJSONObject(i)?.optJSONObject("id")?.optString("videoId")
                    if (!id.isNullOrBlank()) add(id)
                }
            }
            if (ids.isEmpty()) return@runCatching emptyList()
            fetchVideosByIds(ids).map { it.copy(shortVideo = true) }
        }
    }

    // ---- Channel Details & All Uploads Layer ----

    suspend fun fetchChannelDetails(ytChannelIdRaw: String): Result<Channel?> =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) return@withContext Result.success(null)
            val ytChannelId = ytChannelIdRaw.removePrefix("yt_")
            runCatching {
                val url = "$BASE_URL/channels?part=snippet,statistics&id=${URLEncoder.encode(ytChannelId, "UTF-8")}"
                val json = getJson(url)
                val item = json.optJSONArray("items")?.optJSONObject(0) ?: return@runCatching null
                parseChannelItem(item)
            }
        }

    suspend fun fetchChannelsByIds(channelIds: List<String>): Result<List<Channel>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) return@withContext Result.success(emptyList())
            val rawIds = channelIds
                .map { it.removePrefix("yt_").trim() }
                .filter { it.isNotBlank() }
                .distinct()
            if (rawIds.isEmpty()) return@withContext Result.success(emptyList())
            runCatching {
                buildList {
                    rawIds.chunked(50).forEach { chunk ->
                        val joined = URLEncoder.encode(chunk.joinToString(","), "UTF-8")
                        val url = "$BASE_URL/channels?part=snippet,statistics&id=$joined"
                        val json = getJson(url)
                        val items = json.optJSONArray("items") ?: return@forEach
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            parseChannelItem(item)?.let(::add)
                        }
                    }
                }
            }
        }

    suspend fun fetchChannelVideos(ytChannelIdRaw: String, maxResults: Int = 16): Result<List<Video>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) return@withContext Result.success(emptyList())
            val ytChannelId = ytChannelIdRaw.removePrefix("yt_")
            runCatching {
                val url = "$BASE_URL/search?part=snippet&channelId=${URLEncoder.encode(ytChannelId, "UTF-8")}&order=date&type=video&maxResults=$maxResults"
                val json = getJson(url)
                val items = json.optJSONArray("items") ?: return@runCatching emptyList()
                val ids = buildList {
                    for (i in 0 until items.length()) {
                        val id = items.optJSONObject(i)?.optJSONObject("id")?.optString("videoId")
                        if (!id.isNullOrBlank()) add(id)
                    }
                }
                if (ids.isEmpty()) return@runCatching emptyList()
                fetchVideosByIds(ids)
            }
        }

    // ---- Live YouTube Comments Layer ----

    suspend fun fetchVideoComments(ytVideoIdRaw: String, maxResults: Int = 100): Result<List<Comment>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) return@withContext Result.success(emptyList())
            val ytVideoId = ytVideoIdRaw.removePrefix("ytv_")
            runCatching {
                val url = "$BASE_URL/commentThreads?part=snippet&videoId=${URLEncoder.encode(ytVideoId, "UTF-8")}&textFormat=plainText&order=relevance&maxResults=$maxResults"
                val json = getJson(url)
                val items = json.optJSONArray("items") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until items.length()) {
                        val item = items.optJSONObject(i) ?: continue
                        val top = item.optJSONObject("snippet")?.optJSONObject("topLevelComment") ?: continue
                        val cSnippet = top.optJSONObject("snippet") ?: continue
                        val authorName = cSnippet.optString("authorDisplayName", "Espectador")
                        val text = cSnippet.optString("textOriginal", cSnippet.optString("textDisplay", ""))
                        if (text.isBlank()) continue
                        add(
                            Comment(
                                id = "ytc_${top.optString("id", i.toString())}",
                                videoId = "ytv_$ytVideoId",
                                authorId = "yt_${cSnippet.optJSONObject("authorChannelId")?.optString("value").orEmpty()}",
                                authorName = authorName,
                                authorHandle = if (authorName.startsWith("@")) authorName else generateHandle(authorName),
                                authorAvatarUrl = cSnippet.optString("authorProfileImageUrl").ifBlank { null },
                                authorAvatarPreset = "crimson",
                                text = text,
                                likeCount = cSnippet.optLong("likeCount", 0L),
                                pinned = false
                            )
                        )
                    }
                }
            }
        }

    suspend fun postCommentToYouTube(
        ytVideoIdRaw: String,
        text: String,
        accessToken: String
    ): Result<Comment> = withContext(Dispatchers.IO) {
        val ytVideoId = ytVideoIdRaw.removePrefix("ytv_").trim()
        val cleanText = text.trim().take(1000)
        if (!YOUTUBE_ID_REGEX.matches(ytVideoId)) {
            return@withContext Result.failure(IllegalArgumentException("ID de vídeo inválido."))
        }
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Escreva um comentário antes de enviar."))
        }
        runCatching {
            val url = "$BASE_URL/commentThreads?part=snippet"
            val payload = JSONObject().put(
                "snippet",
                JSONObject()
                    .put("videoId", ytVideoId)
                    .put(
                        "topLevelComment",
                        JSONObject().put(
                            "snippet",
                            JSONObject().put("textOriginal", cleanText)
                        )
                    )
            )
            val connection = ApiSecurityGuard.openYouTubeAuthenticatedPostConnection(url, accessToken)
            val json = try {
                connection.outputStream.use { out ->
                    out.write(payload.toString().toByteArray(Charsets.UTF_8))
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
                if (code !in 200..299) {
                    error("HTTP $code: ${ApiSecurityGuard.sanitizeMessage(body)}")
                }
                JSONObject(body)
            } catch (e: Exception) {
                throw IllegalStateException(ApiSecurityGuard.sanitizeMessage(e.message), null)
            } finally {
                connection.disconnect()
            }

            val top = json.optJSONObject("snippet")?.optJSONObject("topLevelComment")
            val cSnippet = top?.optJSONObject("snippet")
            val authorName = cSnippet?.optString("authorDisplayName").orEmpty().ifBlank { "Você" }
            Comment(
                id = "ytc_${top?.optString("id").orEmpty().ifBlank { System.nanoTime().toString() }}",
                videoId = "ytv_$ytVideoId",
                authorId = "yt_${cSnippet?.optJSONObject("authorChannelId")?.optString("value").orEmpty()}",
                authorName = authorName,
                authorHandle = if (authorName.startsWith("@")) authorName else generateHandle(authorName),
                authorAvatarUrl = cSnippet?.optString("authorProfileImageUrl")?.ifBlank { null },
                authorAvatarPreset = "crimson",
                text = cSnippet?.optString("textOriginal")?.ifBlank { cleanText } ?: cleanText,
                likeCount = 0L,
                pinned = false,
                createdAt = com.google.firebase.Timestamp.now()
            )
        }
    }

    // ---- Internal Hydration Helpers ----

    private fun fetchVideosByIds(ids: List<String>): List<Video> {
        val uniqueIds = ids.distinct().take(50)
        if (uniqueIds.isEmpty()) return emptyList()
        val joined = URLEncoder.encode(uniqueIds.joinToString(","), "UTF-8")
        val url = "$BASE_URL/videos?part=snippet,contentDetails,statistics&id=$joined"
        val json = getJson(url)
        return parseVideosList(json)
    }

    private fun parseVideosList(json: JSONObject): List<Video> {
        val items = json.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val ytVideoId = item.optString("id")
                if (ytVideoId.isBlank()) continue
                val snippet = item.optJSONObject("snippet") ?: continue
                val stats = item.optJSONObject("statistics")
                val contentDetails = item.optJSONObject("contentDetails")

                val thumbs = snippet.optJSONObject("thumbnails")
                val thumbUrl = thumbs?.optJSONObject("maxres")?.optString("url")
                    ?: thumbs?.optJSONObject("high")?.optString("url")
                    ?: thumbs?.optJSONObject("medium")?.optString("url")
                    ?: thumbs?.optJSONObject("default")?.optString("url")

                val title = snippet.optString("title", "Vídeo em destaque")
                val description = snippet.optString("description", "")
                val channelTitle = snippet.optString("channelTitle", "Canal Oficial")
                val ytChannelId = snippet.optString("channelId")
                val durationSeconds = parseIsoDurationSeconds(contentDetails?.optString("duration"))
                val category = categoryLabelFromId(snippet.optString("categoryId"))
                val isShort = detectShortVideo(title, description, durationSeconds)

                add(
                    Video(
                        id = "ytv_$ytVideoId",
                        ownerId = "youtube_api",
                        channelId = "yt_$ytChannelId",
                        channelName = channelTitle,
                        channelHandle = generateHandle(channelTitle),
                        channelAvatarPreset = "crimson",
                        title = title,
                        description = description,
                        category = category,
                        videoUrl = if (isShort) {
                            "https://www.youtube.com/shorts/$ytVideoId"
                        } else {
                            "https://www.youtube.com/watch?v=$ytVideoId"
                        },
                        thumbnailUrl = thumbUrl,
                        thumbnailPreset = category.lowercase().let {
                            when (category) {
                                "Games" -> "games"
                                "Música" -> "music"
                                "Viagem" -> "travel"
                                "Tecnologia" -> "tech"
                                "Ciência" -> "science"
                                "Esportes" -> "sports"
                                "Tutoriais" -> "tutorial"
                                "Humor" -> "humor"
                                "Vlogs" -> "vlog"
                                else -> "cinema"
                            }
                        },
                        durationSeconds = durationSeconds,
                        accentColorHex = accentForCategory(category),
                        viewCount = stats?.optString("viewCount")?.toLongOrNull() ?: 0L,
                        likeCount = stats?.optString("likeCount")?.toLongOrNull() ?: 0L,
                        commentCount = stats?.optString("commentCount")?.toLongOrNull() ?: 0L,
                        shortVideo = isShort
                    )
                )
            }
        }
    }

    private fun hydrateChannels(baseChannels: List<Channel>): List<Channel> {
        val rawIds = baseChannels.map { it.id.removePrefix("yt_") }.distinct().take(50)
        if (rawIds.isEmpty()) return baseChannels
        return runCatching {
            val joined = URLEncoder.encode(rawIds.joinToString(","), "UTF-8")
            val url = "$BASE_URL/channels?part=snippet,statistics&id=$joined"
            val json = getJson(url)
            val items = json.optJSONArray("items") ?: return@runCatching baseChannels
            val parsed = buildList {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    parseChannelItem(item)?.let(::add)
                }
            }.sortedByDescending { it.subscriberCount }
            if (parsed.isNotEmpty()) parsed else baseChannels
        }.getOrDefault(baseChannels)
    }

    private fun parseChannelItem(item: JSONObject): Channel? {
        val ytChannelId = item.optString("id")
        if (ytChannelId.isBlank()) return null
        val snippet = item.optJSONObject("snippet") ?: return null
        val stats = item.optJSONObject("statistics")
        val thumbs = snippet.optJSONObject("thumbnails")
        val avatarUrl = thumbs?.optJSONObject("high")?.optString("url")
            ?: thumbs?.optJSONObject("medium")?.optString("url")
            ?: thumbs?.optJSONObject("default")?.optString("url")
        val title = snippet.optString("title", "Canal Oficial")
        return Channel(
            id = "yt_$ytChannelId",
            ownerId = "youtube_api",
            name = title,
            handle = snippet.optString("customUrl").ifBlank { generateHandle(title) },
            bio = snippet.optString("description", ""),
            avatarUrl = avatarUrl,
            avatarPreset = "crimson",
            bannerPreset = "cinema",
            subscriberCount = stats?.optString("subscriberCount")?.toLongOrNull() ?: 0L,
            videoCount = stats?.optString("videoCount")?.toLongOrNull() ?: 0L,
            verified = true,
            starter = false
        )
    }

    private fun getJson(urlString: String): JSONObject {
        val connection = ApiSecurityGuard.openYouTubeConnection(urlString)
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                error("Erro na busca (HTTP $code): ${ApiSecurityGuard.sanitizeMessage(body)}")
            }
            JSONObject(body)
        } catch (e: Exception) {
            throw IllegalStateException(ApiSecurityGuard.sanitizeMessage(e.message), null)
        } finally {
            connection.disconnect()
        }
    }
}
