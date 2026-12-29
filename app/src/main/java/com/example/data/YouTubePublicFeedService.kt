package com.example.data

import android.util.Log
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class YouTubePublicCatalog(
    val channels: List<Channel> = emptyList(),
    val videos: List<Video> = emptyList(),
    val shorts: List<Video> = emptyList(),
    val gamingVideos: List<Video> = emptyList(),
    val trendingVideos: List<Video> = emptyList()
)

private data class PublicChannelSpec(
    val ytChannelId: String,
    val name: String,
    val handle: String,
    val category: String,
    val bio: String,
    val avatarPreset: String,
    val bannerPreset: String,
    val accentHex: String
)

private data class BaselineVideoSeed(
    val ytVideoId: String,
    val ytChannelId: String,
    val title: String,
    val views: Long,
    val likes: Long,
    val isShort: Boolean
)

/**
 * Fetches REAL, LIVE YouTube channels, videos, Shorts, descriptions, view counts,
 * star/like counts, and publish dates directly from YouTube's public Atom RSS feeds
 * (`https://www.youtube.com/feeds/videos.xml?channel_id=...`).
 *
 * Also ships with a verified live-captured baseline snapshot of 44 real YouTube
 * videos & Shorts across 26 official channels so frame 0 is NEVER empty even on
 * slow/offline connections, while progressive live RSS sync updates the feed in real time.
 */
object YouTubePublicFeedService {
    private const val TAG = "YouTubePublicFeed"
    private const val FEED_BASE = "https://www.youtube.com/feeds/videos.xml?channel_id="
    private val VIDEO_ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")
    private val CHANNEL_ID_REGEX = Regex("^[a-zA-Z0-9_-]{20,30}$")

    private val specs: List<PublicChannelSpec> = listOf(
        // Games & eSports
        PublicChannelSpec("UC1sELGmy5jp5fQUugmuYlXQ", "Minecraft", "@Minecraft", "Games", "Canal oficial de Minecraft: trailers, atualizações, construções e Shorts gamers.", "emerald", "games", "#2CE59B"),
        PublicChannelSpec("UC8CX0LD98EDXl4UYX1MDCXg", "VALORANT", "@VALORANT", "Games", "Canal oficial de VALORANT com cinemáticas, agentes, torneios e Shorts.", "crimson", "games", "#FF2E4D"),
        PublicChannelSpec("UC2t5bjwHdUX4vM2g8TRDq5g", "League of Legends", "@LeagueOfLegends", "Games", "Destaques oficiais de League of Legends, eSports, músicas e Shorts.", "cyan", "games", "#38C9FF"),
        PublicChannelSpec("UC-2Y8dQb0S6DtpxNgAKoJKA", "PlayStation", "@PlayStation", "Games", "Trailers, lançamentos, gameplay em 4K e novidades oficiais do universo PlayStation.", "cyan", "games", "#38C9FF"),
        PublicChannelSpec("UCGIY_O-8vW4rfX98KlMkvRg", "Nintendo", "@NintendoAmerica", "Games", "Lançamentos oficiais Nintendo Switch, trailers e Shorts divertidos.", "crimson", "games", "#FF2E4D"),
        PublicChannelSpec("UCjBp_7RuDBUYbd1LegWEJ8g", "Xbox", "@xbox", "Games", "Trailers de lançamento, Xbox Game Pass e novidades do mundo gamer.", "emerald", "games", "#2CE59B"),
        PublicChannelSpec("UCKy1dAqELo0zrOtPkf0eTMw", "IGN", "@IGN", "Games", "Reviews, trailers exclusivos de jogos, cinema e cultura pop.", "crimson", "games", "#FF2E4D"),

        // Ciência & Educação (Brasil + Global)
        PublicChannelSpec("UCKHhA5hN2UohhFDfNXB_cvQ", "Manual do Mundo", "@manualdomundo", "Ciência", "Experiências científicas, curiosidades, tecnologia e fabricação explicada na prática.", "amber", "science", "#FFB547"),
        PublicChannelSpec("UClu474HMt895mVxZdlIHXEA", "Nerdologia", "@Nerdologia", "Ciência", "Ciência, história, tecnologia e cultura pop explicados de forma envolvente.", "cyan", "science", "#38C9FF"),
        PublicChannelSpec("UCsXVk37bltHxD1rDPwtNM8Q", "Kurzgesagt", "@kurzgesagt", "Ciência", "Animações incríveis sobre espaço, biologia, futuro da humanidade e ciência.", "cyan", "science", "#38C9FF"),
        PublicChannelSpec("UCLA_DiR1FfKNvjuUpBHmylQ", "NASA", "@NASA", "Ciência", "Missões espaciais ao vivo, caminhadas espaciais, foguetes e descobertas da NASA.", "cyan", "science", "#38C9FF"),
        PublicChannelSpec("UCAuUUnT6oDeKwE6v1NGQxug", "TED", "@TED", "Tutoriais", "Ideias que merecem ser espalhadas: ciência, inovação, design e futuro.", "crimson", "tutorial", "#FF2E4D"),

        // Tecnologia & Programação (Brasil + Global)
        PublicChannelSpec("UCU5JicSrEM5A63jkJ2QvGYw", "Filipe Deschamps", "@FilipeDeschamps", "Tecnologia", "Notícias de tecnologia, programação, carreira dev e Shorts diários.", "cyan", "tech", "#38C9FF"),
        PublicChannelSpec("UCSfwM5u0Kce6Cce8_S72olg", "Rocketseat", "@rocketseat", "Tecnologia", "Educação em programação, desenvolvimento web, mobile e inteligência artificial.", "violet", "tech", "#9B6BFF"),
        PublicChannelSpec("UC_x5XG1OV2P6uZZ5FSM9Ttw", "Google for Developers", "@GoogleDevelopers", "Tecnologia", "Lançamentos Android, cloud, ferramentas dev e sessões oficiais do Google.", "cyan", "tech", "#38C9FF"),
        PublicChannelSpec("UCBJycsmduvYEL83R_U4JriQ", "Marques Brownlee", "@mkbhd", "Tecnologia", "Reviews aprofundados de smartphones, carros elétricos, câmeras e tecnologia.", "obsidian", "tech", "#38C9FF"),
        PublicChannelSpec("UC8butISFwT-Wl7EV0hUK0BQ", "freeCodeCamp.org", "@freecodecamp", "Tutoriais", "Cursos gratuitos e completos de programação, dados, segurança e engenharia.", "emerald", "tutorial", "#2CE59B"),
        PublicChannelSpec("UCCjyq_K1Xwfg8Lndy7lKMpA", "TechCrunch", "@TechCrunch", "Tecnologia", "Startups, inovação global, hardware e notícias do setor de tecnologia.", "emerald", "tech", "#2CE59B"),

        // Cinema, Animação & Entretenimento
        PublicChannelSpec("UCX6OQ3DkcsbYNE6H8uQQuVA", "MrBeast", "@MrBeast", "Humor", "Desafios gigantes, produções virais e Shorts com milhões de visualizações.", "cyan", "humor", "#FF7A3D"),
        PublicChannelSpec("UCvC4D8onUfXzvjTOM-dBfEA", "Marvel Entertainment", "@marvel", "Cinema", "Trailers oficiais, cenas exclusivas, bastidores e Shorts do universo Marvel.", "crimson", "cinema", "#FF2E4D"),
        PublicChannelSpec("UCSMOQeBJ2RAnuFungnQOxLg", "Blender", "@BlenderOfficial", "Cinema", "Animação 3D aberta, VFX, tutoriais e filmes de código aberto da Blender.", "amber", "cinema", "#FF7A3D"),

        // Esportes & Ação
        PublicChannelSpec("UCblfuW_4rakIf2h6aqANefA", "Red Bull", "@redbull", "Esportes", "Esportes radicais, manobras impossíveis, adrenalina e Shorts incríveis.", "amber", "sports", "#2CE59B"),
        PublicChannelSpec("UCpcTrCXblq78GZrTUTLWeBw", "FIFA", "@fifa", "Esportes", "Melhores lances, golaços, Copas do Mundo e histórias do futebol global.", "emerald", "sports", "#2CE59B"),

        // Música
        PublicChannelSpec("UCiMhD4jzUqG-IgPzUmmytRQ", "Queen Official", "@Queen", "Música", "Clipes remasterizados, shows históricos e bastidores oficiais do Queen.", "violet", "music", "#9B6BFF"),

        // Viagem & Natureza
        PublicChannelSpec("UCpVm7bg6pXKo1Pr6k5kxG9A", "National Geographic", "@NatGeo", "Viagem", "Expedições, culturas ao redor do planeta, vida selvagem e documentários.", "amber", "travel", "#FFB547"),

        // Vlogs & Notícias
        PublicChannelSpec("UC16niRr50-MSBwiO3YDb3RA", "BBC News", "@BBCNews", "Vlogs", "Cobertura global, reportagens especiais, ciência e atualidades em tempo real.", "crimson", "vlog", "#EC4899")
    )

    private val specsById = specs.associateBy { it.ytChannelId }

    // Live-verified snapshot captured directly from YouTube public feeds (Dec 2026) so frame 0 is always rich
    private val baselineSeeds: List<BaselineVideoSeed> = listOf(
        BaselineVideoSeed("oR_fIqm3ti4", "UC1sELGmy5jp5fQUugmuYlXQ", "CHOOSE YOUR DREAM WINTER GETAWAY", 336903L, 8809L, true),
        BaselineVideoSeed("yUmfe315j5o", "UC1sELGmy5jp5fQUugmuYlXQ", "They Built an Entire City in Minecraft!", 479591L, 4666L, false),
        BaselineVideoSeed("x8tHl-ypebs", "UC8CX0LD98EDXl4UYX1MDCXg", "Slayr’s tapped in. 'ONLY US' out now on all DSPs", 29417L, 1361L, true),
        BaselineVideoSeed("aMlSJV4WPtw", "UC8CX0LD98EDXl4UYX1MDCXg", "ONLY US (Boys Noize, UZI, slayr) // OPERATION NIGHTFALL Music Visualizer - VALORANT", 409100L, 10931L, false),
        BaselineVideoSeed("Nr2s-v5_wAY", "UC2t5bjwHdUX4vM2g8TRDq5g", "consider those towers decimated", 94182L, 1162L, true),
        BaselineVideoSeed("rZErqG1qTL0", "UC2t5bjwHdUX4vM2g8TRDq5g", "Udyr’s Spirit Stances and Urgot’s Position-Reverser Return in League Classic", 189592L, 961L, false),
        BaselineVideoSeed("Nl7w9-G4UFo", "UC-2Y8dQb0S6DtpxNgAKoJKA", "Happy holidays! 🎄", 41442L, 2202L, true),
        BaselineVideoSeed("Yixqo-wkDd4", "UC-2Y8dQb0S6DtpxNgAKoJKA", "ILL - Happy Holidays | PS5 Games", 753301L, 19757L, false),
        BaselineVideoSeed("RZuwi2ktu2M", "UCGIY_O-8vW4rfX98KlMkvRg", "Wishing you happy holidays ✨", 36926L, 2909L, true),
        BaselineVideoSeed("DQkzaW_jhP0", "UCGIY_O-8vW4rfX98KlMkvRg", "STAR WARS: Knights of the Old Republic Remake – Announcement Trailer – Nintendo Switch", 1688629L, 14090L, false),
        BaselineVideoSeed("2HFFC5IuGYE", "UCjBp_7RuDBUYbd1LegWEJ8g", "Die in the Dungeon - XBOX Launch Trailer", 37552L, 453L, false),
        BaselineVideoSeed("ju2eK-6SuyM", "UCjBp_7RuDBUYbd1LegWEJ8g", "The true Mythic Achievement is eating only one #XBOX #Holidays", 46366L, 1999L, true),
        BaselineVideoSeed("oHB7A_9tuQY", "UCKHhA5hN2UohhFDfNXB_cvQ", "Isso tudo é UMA ÚNICA ÁRVORE: o MAIOR CAJUEIRO do MUNDO!", 18178L, 3297L, false),
        BaselineVideoSeed("-blzi97qLuQ", "UCKHhA5hN2UohhFDfNXB_cvQ", "O que o PANETONE tem a ver com o MORCEGO?", 45567L, 4050L, true),
        BaselineVideoSeed("i3kdLq42u2k", "UClu474HMt895mVxZdlIHXEA", "POLÍTICA INTERNACIONAL 2025 | Nerdologia 10 (Episódio Extra)", 75513L, 5260L, false),
        BaselineVideoSeed("dneYGpsz97Q", "UClu474HMt895mVxZdlIHXEA", "COMO COMBATER A DESINFORMAÇÃO? #nerdologia #podcast", 10478L, 740L, true),
        BaselineVideoSeed("h_eoe--f5Jk", "UCsXVk37bltHxD1rDPwtNM8Q", "The Most Terrifying Virus on Earth", 10076013L, 160214L, false),
        BaselineVideoSeed("_ak28Nr7JAU", "UCsXVk37bltHxD1rDPwtNM8Q", "Could You Have Two Hearts?", 1444474L, 59143L, true),
        BaselineVideoSeed("0ZozwjqRTt4", "UCLA_DiR1FfKNvjuUpBHmylQ", "U.S. Spacewalk 102", 324330L, 4888L, false),
        BaselineVideoSeed("dQ9NDe3BaEk", "UCLA_DiR1FfKNvjuUpBHmylQ", "What is a Short Stack Rocket?", 72934L, 3320L, true),
        BaselineVideoSeed("18OIMfIOfb8", "UCU5JicSrEM5A63jkJ2QvGYw", "Mitchell Hashimoto compartilha como montou a sua “fábrica de software”", 215L, 22L, true),
        BaselineVideoSeed("gzXykEumCC8", "UCU5JicSrEM5A63jkJ2QvGYw", "1 CTO vs 100 PROGRAMADORES | ft. FILIPE DESCHAMPS", 50736L, 2602L, false),
        BaselineVideoSeed("Xu42YMz6ZPw", "UCSfwM5u0Kce6Cce8_S72olg", "Rocketseat para Escolas e Maratona Tech 2026: Conectando Educação e Tecnologia", 1334L, 16L, false),
        BaselineVideoSeed("26rcG3rb9cI", "UCSfwM5u0Kce6Cce8_S72olg", "Replit: liberdade tecnológica sem travas!", 1611L, 27L, true),
        BaselineVideoSeed("2wvRG12xP1c", "UC_x5XG1OV2P6uZZ5FSM9Ttw", "Hardware hacking with Gemini Neon in Google Antigravity", 122053L, 1144L, false),
        BaselineVideoSeed("wNLnak_6GvQ", "UC_x5XG1OV2P6uZZ5FSM9Ttw", "🎶 Jamming with Gemini: Inside the Gen Jam music experiment", 3206L, 110L, true),
        BaselineVideoSeed("UuPoIBXOttw", "UCBJycsmduvYEL83R_U4JriQ", "OnePlus 16 Review But I Respect Your Time", 3450317L, 56649L, false),
        BaselineVideoSeed("_9Jn2j6tcO0", "UCBJycsmduvYEL83R_U4JriQ", "Santa IS Real", 1335810L, 50015L, true),
        BaselineVideoSeed("paUPGVfRgb4", "UC8butISFwT-Wl7EV0hUK0BQ", "What if we actually crack RSA-2048 encryption? How screwed would we really be?", 73882L, 586L, false),
        BaselineVideoSeed("_ZUqEla8nko", "UCX6OQ3DkcsbYNE6H8uQQuVA", "Guess The Flag", 248218852L, 3707459L, true),
        BaselineVideoSeed("hUYP14z7zOQ", "UCX6OQ3DkcsbYNE6H8uQQuVA", "I Recreated Video Games in Real Life", 73740369L, 894477L, false),
        BaselineVideoSeed("wln18pioLss", "UCvC4D8onUfXzvjTOM-dBfEA", "Avengers: Doomsday | Cast Answers Holiday Questions", 375990L, 7011L, false),
        BaselineVideoSeed("BTY6_-Rr_z0", "UCvC4D8onUfXzvjTOM-dBfEA", "Celebrate the holidays with Marvel ☃️🎁🦌", 52926L, 4506L, true),
        BaselineVideoSeed("x-IFZHHKrW8", "UCSMOQeBJ2RAnuFungnQOxLg", "PAINT features + Bye 2026! | Blender Today LIVE #294", 20699L, 369L, false),
        BaselineVideoSeed("ljj8nhLYt6A", "UCSMOQeBJ2RAnuFungnQOxLg", "Participate in Blender Fundraiser for 2027", 16189L, 902L, true),
        BaselineVideoSeed("Cz0KCGOTceE", "UCblfuW_4rakIf2h6aqANefA", "Not Your Normal Pickup 👀", 210938L, 4247L, true),
        BaselineVideoSeed("JsxuicYeoYs", "UCpcTrCXblq78GZrTUTLWeBw", "Stunners Scored in Group L | England, Croatia, Ghana, Panama | 2026 World Cup", 7552L, 236L, false),
        BaselineVideoSeed("knlDrYtVfss", "UCpcTrCXblq78GZrTUTLWeBw", "Pure Power From Papa Gueye", 4985L, 224L, true),
        BaselineVideoSeed("TNWklbhHC84", "UCiMhD4jzUqG-IgPzUmmytRQ", "51 years ago tonight, Queen at the Hammersmith Odeon, live to the whole country.", 26941L, 1505L, true),
        BaselineVideoSeed("4WGpZmKa7vw", "UCiMhD4jzUqG-IgPzUmmytRQ", "Queen - Fat Bottomed Girls (Official Video Remastered)", 195621L, 4346L, false),
        BaselineVideoSeed("SBjDs4huaVw", "UCpVm7bg6pXKo1Pr6k5kxG9A", "What Makes Pizza from Italy so Special?", 4265L, 241L, false),
        BaselineVideoSeed("tDp1uqfOTEw", "UCpVm7bg6pXKo1Pr6k5kxG9A", "Why is Arctic ice so blue? 🥶", 15039L, 717L, true),
        BaselineVideoSeed("P4CtsQlpnHE", "UC16niRr50-MSBwiO3YDb3RA", "Rescuers attempt to find survivors after deadly landslides in Ecuador. #BBCNews", 1357L, 29L, true),
        BaselineVideoSeed("EDmw6qg9Xoo", "UC16niRr50-MSBwiO3YDb3RA", "On set with the cast of the new Harry Potter TV series | BBC News", 7150L, 110L, false)
    )

    @Volatile
    private var cachedCatalog: YouTubePublicCatalog? = null

    fun getInitialCatalog(): YouTubePublicCatalog {
        cachedCatalog?.let { if (it.videos.isNotEmpty() || it.shorts.isNotEmpty()) return it }
        val videos = baselineSeeds.mapNotNull { seed ->
            val spec = specsById[seed.ytChannelId] ?: return@mapNotNull null
            Video(
                id = "ytv_${seed.ytVideoId}",
                ownerId = "youtube_public",
                channelId = "yt_${spec.ytChannelId}",
                channelName = spec.name,
                channelHandle = spec.handle,
                channelAvatarPreset = spec.avatarPreset,
                title = seed.title,
                description = spec.bio,
                category = spec.category,
                videoUrl = if (seed.isShort) {
                    "https://www.youtube.com/shorts/${seed.ytVideoId}"
                } else {
                    "https://www.youtube.com/watch?v=${seed.ytVideoId}"
                },
                thumbnailUrl = "https://i.ytimg.com/vi/${seed.ytVideoId}/hqdefault.jpg",
                thumbnailPreset = thumbPresetFor(spec.category),
                durationSeconds = 0L,
                accentColorHex = spec.accentHex,
                viewCount = seed.views,
                likeCount = seed.likes,
                commentCount = 0L,
                shortVideo = seed.isShort
            )
        }
        return buildCatalog(videos, emptyMap())
    }

    fun getCuratedChannels(): List<Channel> = getInitialCatalog().channels

    fun getCachedCatalog(): YouTubePublicCatalog? = cachedCatalog

    fun getChannelCategory(ytChannelIdRaw: String): String? {
        return specsById[ytChannelIdRaw.removePrefix("yt_")]?.category
    }

    suspend fun fetchAllPublicFeeds(
        forceRefresh: Boolean = false,
        onProgress: ((YouTubePublicCatalog) -> Unit)? = null
    ): Result<YouTubePublicCatalog> = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cachedCatalog?.let { if (it.videos.size >= 40) return@withContext Result.success(it) }
        }
        runCatching {
            val accumulatedVideos = mutableListOf<Video>()
            val channelCounts = mutableMapOf<String, Long>()
            val baseline = getInitialCatalog()
            val baselineAll = baseline.videos + baseline.shorts

            // Fetch progressively in batches of 6 so real live feeds populate immediately
            specs.chunked(6).forEach { chunk ->
                val results = coroutineScope {
                    chunk.map { spec ->
                        async {
                            runCatching { fetchFeedForSpec(spec) }
                                .onFailure { err ->
                                    Log.w(TAG, "Feed failed for ${spec.name}: ${err.message}")
                                }
                                .getOrDefault(emptyList())
                        }
                    }.awaitAll()
                }
                var addedAny = false
                results.forEachIndexed { idx, vids ->
                    if (vids.isNotEmpty()) {
                        accumulatedVideos.addAll(vids)
                        channelCounts[chunk[idx].ytChannelId] = vids.size.toLong()
                        addedAny = true
                    }
                }
                if (addedAny) {
                    val snapshot = buildCatalog(accumulatedVideos + baselineAll, channelCounts)
                    cachedCatalog = snapshot
                    onProgress?.invoke(snapshot)
                }
            }

            val finalCatalog = buildCatalog(accumulatedVideos + baselineAll, channelCounts)
            cachedCatalog = finalCatalog
            finalCatalog
        }
    }

    private fun buildCatalog(allVideosRaw: List<Video>, channelCounts: Map<String, Long>): YouTubePublicCatalog {
        val distinctAll = allVideosRaw.distinctBy { it.id }
        val longVideos = distinctAll
            .filter { !it.shortVideo }
            .sortedWith(
                compareByDescending<Video> { it.createdAt?.seconds ?: 0L }
                    .thenByDescending { it.viewCount }
            )
        val shorts = distinctAll
            .filter { it.shortVideo }
            .sortedByDescending { it.viewCount }
        val gaming = distinctAll
            .filter { it.category.equals("Games", ignoreCase = true) && !it.shortVideo }
            .sortedByDescending { it.viewCount }
        val trending = longVideos
            .sortedByDescending { it.viewCount }

        val countsByChannel = distinctAll.groupingBy { it.channelId.removePrefix("yt_") }.eachCount()
        val channels = specs.map { spec ->
            val count = channelCounts[spec.ytChannelId] ?: countsByChannel[spec.ytChannelId]?.toLong() ?: 0L
            Channel(
                id = "yt_${spec.ytChannelId}",
                ownerId = "youtube_public",
                name = spec.name,
                handle = spec.handle,
                bio = spec.bio,
                avatarPreset = spec.avatarPreset,
                bannerPreset = spec.bannerPreset,
                subscriberCount = 0L,
                videoCount = count,
                verified = true,
                starter = false
            )
        }
        return YouTubePublicCatalog(
            channels = channels,
            videos = longVideos,
            shorts = shorts,
            gamingVideos = gaming,
            trendingVideos = trending
        )
    }

    suspend fun fetchChannelFeed(ytChannelIdRaw: String): Result<List<Video>> =
        withContext(Dispatchers.IO) {
            val cleanId = ytChannelIdRaw.removePrefix("yt_").trim()
            if (!CHANNEL_ID_REGEX.matches(cleanId)) {
                return@withContext Result.success(emptyList())
            }
            runCatching {
                val spec = specsById[cleanId] ?: PublicChannelSpec(
                    ytChannelId = cleanId,
                    name = "Canal Oficial",
                    handle = "@canaloficial",
                    category = "Vlogs",
                    bio = "Canal oficial.",
                    avatarPreset = "crimson",
                    bannerPreset = "cinema",
                    accentHex = "#FF2E4D"
                )
                fetchFeedForSpec(spec)
            }
        }

    fun searchCatalog(query: String, catalog: YouTubePublicCatalog): YouTubeSearchResult {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return YouTubeSearchResult()

        val matchedChannels = catalog.channels.filter { ch ->
            ch.name.lowercase(Locale.ROOT).contains(q) ||
                ch.handle.lowercase(Locale.ROOT).contains(q) ||
                ch.bio.lowercase(Locale.ROOT).contains(q) ||
                (specsById[ch.id.removePrefix("yt_")]?.category?.lowercase(Locale.ROOT)?.contains(q) == true)
        }
        val matchedVideos = catalog.videos.filter { v ->
            v.title.lowercase(Locale.ROOT).contains(q) ||
                v.channelName.lowercase(Locale.ROOT).contains(q) ||
                v.category.lowercase(Locale.ROOT).contains(q) ||
                v.description.lowercase(Locale.ROOT).contains(q)
        }
        val matchedShorts = catalog.shorts.filter { v ->
            v.title.lowercase(Locale.ROOT).contains(q) ||
                v.channelName.lowercase(Locale.ROOT).contains(q) ||
                v.category.lowercase(Locale.ROOT).contains(q) ||
                v.description.lowercase(Locale.ROOT).contains(q)
        }
        return YouTubeSearchResult(
            channels = matchedChannels,
            videos = matchedVideos,
            shorts = matchedShorts
        )
    }

    private fun fetchFeedForSpec(spec: PublicChannelSpec): List<Video> {
        val url = URL("$FEED_BASE${spec.ytChannelId}")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 7_000
            readTimeout = 7_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android) YouVideo/1.0")
            setRequestProperty("Accept", "application/atom+xml,application/xml,text/xml")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                Log.w(TAG, "HTTP $code for ${spec.name}")
                return emptyList()
            }
            val xml = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseAtomFeed(xml, spec)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseAtomFeed(xml: String, spec: PublicChannelSpec): List<Video> {
        val videos = mutableListOf<Video>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inEntry = false
        var inMediaGroup = false
        var currentTag = ""
        var videoId = ""
        var title = ""
        var description = ""
        var linkHref = ""
        var thumbUrl = ""
        var authorName = spec.name
        var publishedIso = ""
        var views = 0L
        var likes = 0L

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name ?: ""
                    when {
                        name == "entry" -> {
                            inEntry = true
                            inMediaGroup = false
                            videoId = ""
                            title = ""
                            description = ""
                            linkHref = ""
                            thumbUrl = ""
                            authorName = spec.name
                            publishedIso = ""
                            views = 0L
                            likes = 0L
                        }
                        inEntry && name == "group" -> inMediaGroup = true
                        inEntry -> {
                            currentTag = name
                            when (name) {
                                "link" -> {
                                    val rel = parser.getAttributeValue(null, "rel")
                                    val href = parser.getAttributeValue(null, "href").orEmpty()
                                    if (rel == "alternate" || linkHref.isEmpty()) {
                                        linkHref = href
                                    }
                                }
                                "thumbnail" -> {
                                    val u = parser.getAttributeValue(null, "url").orEmpty()
                                    if (u.startsWith("https://")) thumbUrl = u
                                }
                                "statistics" -> {
                                    views = parser.getAttributeValue(null, "views")?.toLongOrNull() ?: views
                                }
                                "starRating" -> {
                                    likes = parser.getAttributeValue(null, "count")?.toLongOrNull() ?: likes
                                }
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inEntry) {
                        val text = parser.text ?: ""
                        when (currentTag) {
                            "videoId" -> if (text.isNotBlank()) videoId = text.trim()
                            "title" -> if (!inMediaGroup && text.isNotBlank()) title += text
                            "description" -> description += text
                            "name" -> if (text.isNotBlank()) authorName = text.trim()
                            "published" -> if (text.isNotBlank()) publishedIso = text.trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name ?: ""
                    if (name == "group") inMediaGroup = false
                    if (name == currentTag) currentTag = ""
                    if (name == "entry" && inEntry) {
                        inEntry = false
                        if (VIDEO_ID_REGEX.matches(videoId)) {
                            val cleanTitle = title.trim().ifBlank { "Vídeo em destaque" }
                            val cleanDesc = description.trim().take(1800)
                            val isShort = linkHref.contains("/shorts/") ||
                                cleanTitle.lowercase(Locale.ROOT).contains("#shorts") ||
                                cleanTitle.lowercase(Locale.ROOT).contains("#short")
                            val publishedTs = parseIsoTimestamp(publishedIso)
                            videos.add(
                                Video(
                                    id = "ytv_$videoId",
                                    ownerId = "youtube_public",
                                    channelId = "yt_${spec.ytChannelId}",
                                    channelName = authorName.ifBlank { spec.name },
                                    channelHandle = spec.handle,
                                    channelAvatarPreset = spec.avatarPreset,
                                    title = cleanTitle,
                                    description = cleanDesc,
                                    category = spec.category,
                                    videoUrl = if (isShort) {
                                        "https://www.youtube.com/shorts/$videoId"
                                    } else {
                                        "https://www.youtube.com/watch?v=$videoId"
                                    },
                                    thumbnailUrl = thumbUrl.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                                    thumbnailPreset = thumbPresetFor(spec.category),
                                    durationSeconds = 0L,
                                    accentColorHex = spec.accentHex,
                                    viewCount = views,
                                    likeCount = likes,
                                    commentCount = 0L,
                                    shortVideo = isShort,
                                    createdAt = publishedTs,
                                    updatedAt = publishedTs
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return videos
    }

    private fun thumbPresetFor(category: String): String = when (category) {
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

    private fun parseIsoTimestamp(raw: String): Timestamp? {
        if (raw.isBlank()) return null
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in formats) {
            runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date: Date? = sdf.parse(raw)
                if (date != null) return Timestamp(date)
            }
        }
        return null
    }
}
