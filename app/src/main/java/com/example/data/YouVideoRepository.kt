package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class YouVideoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário precisa entrar com o Google para continuar.")
    }

    // ---- Real-time Observations ----

    fun observeChannels(): Flow<List<Channel>> =
        db.collection("channels")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<Channel> { it.subscriberCount }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .catchFirestore(OperationType.LIST, "channels")

    fun observeVideos(): Flow<List<Video>> =
        db.collection("videos")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Video::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catchFirestore(OperationType.LIST, "videos")

    fun observeComments(videoId: String): Flow<List<Comment>> =
        db.collection("videos").document(videoId).collection("comments")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catchFirestore(OperationType.LIST, "videos/$videoId/comments")

    fun observeSubscriptions(userId: String): Flow<List<Subscription>> = flow {
        val path = "users/$userId/subscriptions"
        emitAll(
            db.collection("users").document(userId).collection("subscriptions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Subscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, path, expectedUid = userId)
        )
    }

    fun observeVideoLikes(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/video_likes"
        emitAll(
            db.collection("users").document(userId).collection("video_likes")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catchFirestore(OperationType.LIST, path, expectedUid = userId)
        )
    }

    fun observeSavedVideos(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/saved_videos"
        emitAll(
            db.collection("users").document(userId).collection("saved_videos")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catchFirestore(OperationType.LIST, path, expectedUid = userId)
        )
    }

    fun observeCommentLikes(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/comment_likes"
        emitAll(
            db.collection("users").document(userId).collection("comment_likes")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catchFirestore(OperationType.LIST, path, expectedUid = userId)
        )
    }

    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryEntry>> = flow {
        val path = "users/$userId/watch_history"
        emitAll(
            db.collection("users").document(userId).collection("watch_history")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WatchHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, path, expectedUid = userId)
        )
    }

    private fun <T> Flow<T>.catchFirestore(
        operationType: OperationType,
        path: String,
        expectedUid: String? = null
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // ---- Account & Channel Bootstrap ----

    suspend fun ensureUserProfileAndChannel(): Result<Unit> = runMutation(OperationType.WRITE, "users") {
        val user = auth.currentUser ?: error("Usuário não autenticado.")
        val uid = user.uid
        val displayName = user.displayName?.take(80)?.ifBlank { null }
            ?: user.email?.substringBefore("@")?.replaceFirstChar { it.uppercaseChar() }?.take(80)
            ?: "Criador YouVideo"
        val email = user.email?.take(120)
        val photoUrl = user.photoUrl?.toString()?.take(500)
        val handle = generateHandle(displayName)

        val userRef = db.collection("users").document(uid)
        val userSnap = userRef.get().await()
        if (!userSnap.exists()) {
            val userPayload = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "email" to email,
                "photoUrl" to photoUrl,
                "channelId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            userRef.set(userPayload).await()
        }

        val channelRef = db.collection("channels").document(uid)
        val channelSnap = channelRef.get().await()
        if (!channelSnap.exists()) {
            val channelPayload = mapOf(
                "ownerId" to uid,
                "name" to displayName,
                "handle" to handle,
                "bio" to "Criador oficial no YouVideo. Compartilhando vídeos, bastidores e ideias.",
                "avatarUrl" to photoUrl,
                "avatarPreset" to "crimson",
                "bannerPreset" to "obsidian",
                "subscriberCount" to 0L,
                "videoCount" to 0L,
                "verified" to true,
                "starter" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            channelRef.set(channelPayload).await()
        }
    }

    suspend fun seedStarterCreatorsIfEmpty(): Result<Int> = runMutation(OperationType.WRITE, "channels") {
        val uid = requireUserId()

        data class ChannelSeed(
            val id: String,
            val name: String,
            val handle: String,
            val bio: String,
            val avatarPreset: String,
            val bannerPreset: String
        )

        data class VideoSeed(
            val videoId: String,
            val channelId: String,
            val title: String,
            val description: String,
            val category: String,
            val youtubeId: String,
            val thumbPreset: String,
            val duration: Long,
            val accentHex: String,
            val chapters: List<String>,
            val isShort: Boolean,
            val starterComments: List<String> = emptyList()
        ) {
            val videoUrl: String
                get() = if (isShort) "https://www.youtube.com/shorts/$youtubeId"
                else "https://www.youtube.com/watch?v=$youtubeId"
            val thumbnailUrl: String
                get() = "https://i.ytimg.com/vi/$youtubeId/hqdefault.jpg"
        }

        val channelSeeds = listOf(
            ChannelSeed("starter_cinebr", "Blender & Cinema", "@blendercinema", "Filmes abertos, animação 3D, VFX e direção de arte cinematográfica em 4K.", "crimson", "cinema"),
            ChannelSeed("starter_beats", "Música Oficial", "@musicaoficial", "Clipes clássicos em 4K, performance ao vivo e sucessos mundiais.", "violet", "music"),
            ChannelSeed("starter_rotabrasil", "Rota 4K HDR", "@rota4khdr", "Viagens cinematográficas em 4K HDR pelo mundo.", "amber", "travel"),
            ChannelSeed("starter_techlab", "Tech & Dev", "@techdevoficial", "Engenharia de software, APIs, players web e tecnologia prática.", "cyan", "tech"),
            ChannelSeed("starter_arenagamer", "Arena Gamer BR", "@arenagamerbr", "Trailers oficiais, gameplay em 60fps, lançamentos e cultura gamer.", "emerald", "games"),
            ChannelSeed("starter_ciencia", "Ciência & Espaço", "@cienciaeespaco", "Cosmologia, escalas do universo e descobertas científicas fascinantes.", "cyan", "science"),
            ChannelSeed("starter_tutoriais", "Mestre Tutoriais", "@mestretutoriais", "Cursos completos de programação, design e criação de conteúdo.", "tutorial", "tutorial"),
            ChannelSeed("starter_esportes", "Esporte & Ação", "@esporteeacao", "Hinos mundiais, energia de estádio e grandes momentos esportivos.", "sports", "sports"),
            ChannelSeed("starter_vlog", "História da Web", "@historiadaweb", "Clássicos históricos e registros reais da internet.", "vlog", "vlog"),
            ChannelSeed("starter_humor", "Riso & Humor", "@risoehumor", "Vídeos engraçados, animais fofos e paródias clássicas.", "humor", "humor"),
            ChannelSeed("starter_playgames", "PlayGames TV", "@playgamestv", "Destaques gamers, mundos abertos e Shorts de jogos.", "emerald", "games"),
            ChannelSeed("starter_retrogame", "Retrô & Indie", "@retroeindie", "Clássicos de animação e universos criativos independentes.", "violet", "games"),
            ChannelSeed("starter_shortsbr", "Shorts Virais", "@shortsvirais", "Momentos curtos, clássicos rápidos e virais em formato vertical.", "crimson", "humor"),
            ChannelSeed("starter_cosmos", "Fatos & Cosmos", "@fatosecosmos", "Viagens no tempo e escalas do universo.", "cyan", "science")
        )

        val channelMap = channelSeeds.associateBy { it.id }

        val videoSeeds = listOf(
            VideoSeed(
                videoId = "starter_vid_cinema",
                channelId = "starter_cinebr",
                title = "Big Buck Bunny 60fps 4K — Curta Oficial Blender",
                description = "O clássico curta-metragem de animação em 4K 60fps da Blender Foundation com direção de arte, cores vibrantes e fluidez total.",
                category = "Cinema",
                youtubeId = "aqz-KE-bpKQ",
                thumbPreset = "cinema",
                duration = 635L,
                accentHex = "#FF2E4D",
                chapters = listOf("00:00|Abertura na floresta", "02:30|Encontro inesperado", "07:00|Final épico"),
                isShort = false,
                starterComments = listOf(
                    "Qualidade absurda em 60fps! Clássico que nunca envelhece.",
                    "Finalmente os vídeos carregando direto no app!"
                )
            ),
            VideoSeed(
                videoId = "starter_vid_cinema_2",
                channelId = "starter_cinebr",
                title = "Sintel — Curta-Metragem Completo (Blender Foundation)",
                description = "Uma jornada épica de fantasia com fotografia cinematográfica, efeitos visuais e trilha sonora orquestral inesquecível.",
                category = "Cinema",
                youtubeId = "eRsGyueVLvQ",
                thumbPreset = "cinema",
                duration = 888L,
                accentHex = "#FF2E4D",
                chapters = listOf("00:00|Prólogo", "03:20|A jornada", "10:15|Clímax final"),
                isShort = false,
                starterComments = listOf("Clássico eterno! A iluminação dessa cena é aula pura.")
            ),
            VideoSeed(
                videoId = "starter_vid_music",
                channelId = "starter_beats",
                title = "Queen — Bohemian Rhapsody (Clipe Oficial Remasterizado)",
                description = "Um dos maiores hinos da história da música mundial em alta definição.",
                category = "Música",
                youtubeId = "fJ9rUzIMcZQ",
                thumbPreset = "music",
                duration = 359L,
                accentHex = "#9B6BFF",
                chapters = listOf("00:00|Introdução", "01:00|Balada", "03:05|Ópera", "04:08|Rock"),
                isShort = false,
                starterComments = listOf(
                    "Obra-prima absoluta da música!",
                    "A qualidade de áudio está incrível."
                )
            ),
            VideoSeed(
                videoId = "starter_vid_music_2",
                channelId = "starter_beats",
                title = "Alan Walker — Faded (Official Video)",
                description = "Sucesso eletrônico global com atmosfera cinematográfica e melodia marcante.",
                category = "Música",
                youtubeId = "60ItHLz5WEA",
                thumbPreset = "music",
                duration = 212L,
                accentHex = "#9B6BFF",
                chapters = listOf("00:00|Intro", "00:55|Primeiro drop", "02:20|Final"),
                isShort = false,
                starterComments = listOf("Essa música traz muita nostalgia!")
            ),
            VideoSeed(
                videoId = "starter_vid_travel",
                channelId = "starter_rotabrasil",
                title = "Me at the zoo — O primeiro vídeo viral da web",
                description = "O registro histórico de 19 segundos publicado em 2005 que marcou uma geração da internet.",
                category = "Viagem",
                youtubeId = "jNQXAC9IVRw",
                thumbPreset = "travel",
                duration = 19L,
                accentHex = "#FFB547",
                chapters = emptyList(),
                isShort = true,
                starterComments = listOf("História pura da internet! Onde tudo começou.")
            ),
            VideoSeed(
                videoId = "starter_vid_travel_2",
                channelId = "starter_rotabrasil",
                title = "Costa Rica em 4K 60fps HDR — Natureza Cinematográfica",
                description = "Florestas tropicais, cachoeiras, vida selvagem e cores HDR de tirar o fôlego.",
                category = "Viagem",
                youtubeId = "LXb3EKWsInQ",
                thumbPreset = "travel",
                duration = 313L,
                accentHex = "#FFB547",
                chapters = listOf("00:00|Selva tropical", "01:45|Vida selvagem", "03:40|Cachoeiras HDR"),
                isShort = false,
                starterComments = listOf("As cores desse vídeo em 4K HDR são surreais!")
            ),
            VideoSeed(
                videoId = "starter_vid_tech_1",
                channelId = "starter_techlab",
                title = "Tears of Steel — VFX e CGI Open Movie em Estúdio",
                description = "Efeitos visuais de cinema, rastreamento de câmera e composição digital produzidos pela Blender Foundation.",
                category = "Tecnologia",
                youtubeId = "R6MlUcmOul8",
                thumbPreset = "tech",
                duration = 734L,
                accentHex = "#38C9FF",
                chapters = listOf("00:00|Abertura", "04:10|CGI em cena real", "09:00|Clímax"),
                isShort = false,
                starterComments = listOf("Tecnologia open source em nível de cinema!")
            ),
            VideoSeed(
                videoId = "starter_vid_tech_2",
                channelId = "starter_techlab",
                title = "Google for Developers — Customizando Players de Vídeo",
                description = "Como funciona a integração oficial de players de vídeo embutidos em apps modernos.",
                category = "Tecnologia",
                youtubeId = "M7lc1UVf-VE",
                thumbPreset = "tech",
                duration = 1351L,
                accentHex = "#38C9FF",
                chapters = listOf("00:00|Visão geral", "05:00|Controles do player"),
                isShort = false,
                starterComments = listOf("Ótima explicação técnica oficial!")
            ),
            VideoSeed(
                videoId = "starter_vid_games_1",
                channelId = "starter_arenagamer",
                title = "Minecraft — Trailer Oficial de Aventura e Construção",
                description = "O trailer oficial do jogo mais jogado da história: explore cavernas, construa mundos e sobreviva à noite.",
                category = "Games",
                youtubeId = "MmB9b5njVbA",
                thumbPreset = "games",
                duration = 84L,
                accentHex = "#2CE59B",
                chapters = listOf("00:00|Construção", "00:35|Exploração", "01:00|Noite"),
                isShort = false,
                starterComments = listOf("Um dos trailers mais icônicos do mundo dos games!", "Minecraft marcou gerações!")
            ),
            VideoSeed(
                videoId = "starter_vid_games_2",
                channelId = "starter_arenagamer",
                title = "Short Gamer: Trailer Rápido Minecraft #shorts",
                description = "Abertura clássica de Minecraft em formato vertical direto nos Shorts!",
                category = "Games",
                youtubeId = "MmB9b5njVbA",
                thumbPreset = "games",
                duration = 60L,
                accentHex = "#2CE59B",
                chapters = emptyList(),
                isShort = true,
                starterComments = listOf("Clássico gamer! 🔥")
            ),
            VideoSeed(
                videoId = "starter_vid_science_1",
                channelId = "starter_ciencia",
                title = "TIMELAPSE OF THE FUTURE — Viagem até o Fim do Tempo (4K)",
                description = "Uma jornada visual espetacular de melodysheep pelos bilhões de anos futuros do universo.",
                category = "Ciência",
                youtubeId = "uD4izuDMUQA",
                thumbPreset = "science",
                duration = 1762L,
                accentHex = "#38C9FF",
                chapters = listOf("00:00|O futuro próximo", "08:00|Era estelar", "20:00|Buracos negros"),
                isShort = false,
                starterComments = listOf("Esse vídeo dá arrepios do começo ao fim!")
            ),
            VideoSeed(
                videoId = "starter_vid_tutorial_1",
                channelId = "starter_tutoriais",
                title = "Curso Completo de Programação C++ — Do Zero ao Avançado",
                description = "Aprenda lógica de programação, estruturas de dados e boas práticas com freeCodeCamp.org.",
                category = "Tutoriais",
                youtubeId = "8jLOx1hD3_o",
                thumbPreset = "tutorial",
                duration = 3600L,
                accentHex = "#FF7A3D",
                chapters = listOf("00:00|Introdução", "15:00|Variáveis e tipos", "40:00|Funções"),
                isShort = false,
                starterComments = listOf("Um dos melhores cursos gratuitos da internet!")
            ),
            VideoSeed(
                videoId = "starter_vid_sports_1",
                channelId = "starter_esportes",
                title = "Shakira — Waka Waka (Hino Oficial da Copa do Mundo)",
                description = "A energia inesquecível do maior torneio de futebol do planeta.",
                category = "Esportes",
                youtubeId = "pRpeEdMmmQ0",
                thumbPreset = "sports",
                duration = 211L,
                accentHex = "#2CE59B",
                chapters = listOf("00:00|Início", "01:05|Refrão", "02:30|Celebração"),
                isShort = false,
                starterComments = listOf("Impossível ouvir e não lembrar da Copa!")
            ),
            VideoSeed(
                videoId = "starter_vid_vlog_1",
                channelId = "starter_vlog",
                title = "Me at the zoo — Registro Histórico #shorts",
                description = "O clássico vídeo histórico da web em 19 segundos.",
                category = "Vlogs",
                youtubeId = "jNQXAC9IVRw",
                thumbPreset = "vlog",
                duration = 19L,
                accentHex = "#EC4899",
                chapters = emptyList(),
                isShort = true,
                starterComments = listOf("Simplesmente lendário.")
            ),
            VideoSeed(
                videoId = "starter_vid_humor_1",
                channelId = "starter_humor",
                title = "Gatos mais engraçados da internet — Compilado Clássico",
                description = "Momentos hilários e reações inesperadas que sempre garantem boas risadas.",
                category = "Humor",
                youtubeId = "hY7m5jjJ9mM",
                thumbPreset = "humor",
                duration = 250L,
                accentHex = "#FF7A3D",
                chapters = emptyList(),
                isShort = false,
                starterComments = listOf("Não consegui segurar o riso 😂")
            ),
            VideoSeed(
                videoId = "starter_vid_games_3",
                channelId = "starter_playgames",
                title = "2CELLOS — Thunderstruck (Performance Épica)",
                description = "Energia máxima digna de trilha sonora de boss fight e campeonatos de eSports.",
                category = "Games",
                youtubeId = "uT3SBzmDxGk",
                thumbPreset = "games",
                duration = 301L,
                accentHex = "#2CE59B",
                chapters = listOf("00:00|Abertura", "01:10|Ritmo acelerado", "03:45|Clímax"),
                isShort = false,
                starterComments = listOf("Parece trilha de final de campeonato!")
            ),
            VideoSeed(
                videoId = "starter_vid_games_4",
                channelId = "starter_retrogame",
                title = "Elephants Dream — Curta Clássico de Animação 3D",
                description = "O primeiro filme aberto criado totalmente em Blender, marco histórico da arte digital e jogos indie.",
                category = "Games",
                youtubeId = "TLkA0RELQ1g",
                thumbPreset = "games",
                duration = 653L,
                accentHex = "#9B6BFF",
                chapters = listOf("00:00|Prólogo", "04:15|A máquina", "08:00|Desfecho"),
                isShort = false,
                starterComments = listOf("Referência histórica para arte 3D e jogos!")
            ),
            VideoSeed(
                videoId = "starter_vid_games_short_2",
                channelId = "starter_playgames",
                title = "Big Buck Bunny 60fps — Teste Rápido #shorts",
                description = "Fluidez extrema em 60fps direto no player vertical de Shorts.",
                category = "Games",
                youtubeId = "aqz-KE-bpKQ",
                thumbPreset = "games",
                duration = 60L,
                accentHex = "#2CE59B",
                chapters = emptyList(),
                isShort = true,
                starterComments = listOf("Carrega super rápido agora! 🔥")
            ),
            VideoSeed(
                videoId = "starter_vid_cinema_short",
                channelId = "starter_cinebr",
                title = "The Muppets — Bohemian Rhapsody #shorts",
                description = "Um clássico divertido e musical perfeito para o feed rápido!",
                category = "Cinema",
                youtubeId = "tgbNymZ7vqY",
                thumbPreset = "cinema",
                duration = 60L,
                accentHex = "#FF2E4D",
                chapters = emptyList(),
                isShort = true,
                starterComments = listOf("Genial demais!")
            ),
            VideoSeed(
                videoId = "starter_vid_music_short",
                channelId = "starter_beats",
                title = "Queen — Don't Stop Me Now (Short Clássico) #shorts",
                description = "Energia pura em formato vertical direto nos Shorts.",
                category = "Música",
                youtubeId = "HgzGwKwLmgM",
                thumbPreset = "music",
                duration = 60L,
                accentHex = "#9B6BFF",
                chapters = emptyList(),
                isShort = true,
                starterComments = listOf("Melhor música para animar o dia!")
            ),
            VideoSeed(
                videoId = "starter_vid_shortsbr_1",
                channelId = "starter_shortsbr",
                title = "Rick Astley — Never Gonna Give You Up #shorts",
                description = "O clássico meme imortal da internet diretamente no feed vertical!",
                category = "Humor",
                youtubeId = "dQw4w9WgXcQ",
                thumbPreset = "humor",
                duration = 60L,
                accentHex = "#FF7A3D",
                chapters = emptyList(),
                isShort = true,
                starterComments = listOf("Caí no Rickroll dentro do YouVideo 😂")
            ),
            VideoSeed(
                videoId = "starter_vid_cosmos_short",
                channelId = "starter_cosmos",
                title = "Powers of Ten — Escalas do Universo #shorts",
                description = "Do tamanho de um átomo às galáxias mais distantes em segundos.",
                category = "Ciência",
                youtubeId = "0fKBhvDjuy0",
                thumbPreset = "science",
                duration = 60L,
                accentHex = "#38C9FF",
                chapters = emptyList(),
                isShort = true,
                starterComments = listOf("Explode a mente toda vez que assisto!")
            )
        )

        var createdCount = 0

        for (ch in channelSeeds) {
            val chRef = db.collection("channels").document(ch.id)
            if (!chRef.get().await().exists()) {
                chRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "name" to ch.name,
                        "handle" to ch.handle,
                        "bio" to ch.bio,
                        "avatarPreset" to ch.avatarPreset,
                        "bannerPreset" to ch.bannerPreset,
                        "subscriberCount" to 0L,
                        "videoCount" to 0L,
                        "verified" to true,
                        "starter" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        for (seed in videoSeeds) {
            val ch = channelMap[seed.channelId] ?: continue
            val chRef = db.collection("channels").document(seed.channelId)
            val chData = chRef.get().await()
            if (chData.getString("ownerId") != uid) continue

            val vidRef = db.collection("videos").document(seed.videoId)
            val vidSnap = vidRef.get().await()

            if (!vidSnap.exists()) {
                val batch = db.batch()
                batch.set(
                    vidRef,
                    mapOf(
                        "ownerId" to uid,
                        "channelId" to ch.id,
                        "channelName" to ch.name,
                        "channelHandle" to ch.handle,
                        "channelAvatarPreset" to ch.avatarPreset,
                        "title" to seed.title,
                        "description" to seed.description,
                        "category" to seed.category,
                        "videoUrl" to seed.videoUrl,
                        "thumbnailUrl" to seed.thumbnailUrl,
                        "thumbnailPreset" to seed.thumbPreset,
                        "durationSeconds" to seed.duration,
                        "accentColorHex" to seed.accentHex,
                        "chapters" to seed.chapters,
                        "viewCount" to 0L,
                        "likeCount" to 0L,
                        "commentCount" to 0L,
                        "shortVideo" to seed.isShort,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    chRef,
                    mapOf(
                        "videoCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                createdCount++
            } else {
                // Auto-repair legacy starter videos that pointed to broken commondatastorage.googleapis.com 403 URLs
                val existingUrl = vidSnap.getString("videoUrl").orEmpty()
                val existingThumb = vidSnap.getString("thumbnailUrl").orEmpty()
                if (vidSnap.getString("ownerId") == uid &&
                    (existingUrl.contains("commondatastorage.googleapis.com") || existingThumb.isBlank())
                ) {
                    vidRef.update(
                        mapOf(
                            "title" to seed.title,
                            "description" to seed.description,
                            "videoUrl" to seed.videoUrl,
                            "thumbnailUrl" to seed.thumbnailUrl,
                            "durationSeconds" to seed.duration,
                            "shortVideo" to seed.isShort,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    createdCount++
                }
            }

            // Ensure starter comments are always seeded idempotently (even for repaired videos)
            seed.starterComments.forEachIndexed { idx, commentText ->
                val cId = "${seed.videoId}_c$idx"
                val cRef = vidRef.collection("comments").document(cId)
                if (!cRef.get().await().exists()) {
                    val cBatch = db.batch()
                    cBatch.set(
                        cRef,
                        mapOf(
                            "videoId" to seed.videoId,
                            "authorId" to uid,
                            "authorName" to ch.name,
                            "authorHandle" to ch.handle,
                            "authorAvatarPreset" to ch.avatarPreset,
                            "text" to commentText,
                            "likeCount" to 0L,
                            "pinned" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    cBatch.update(
                        vidRef,
                        mapOf(
                            "commentCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    cBatch.commit().await()
                }
            }
        }
        createdCount
    }

    // ---- Channel Profile Updates ----

    suspend fun updateChannelProfile(
        channelId: String,
        name: String,
        handle: String,
        bio: String,
        avatarPreset: String,
        bannerPreset: String
    ): Result<Unit> = runMutation(OperationType.UPDATE, "channels/$channelId") {
        val cleanName = name.trim().take(80)
        val cleanHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }.take(50)
        val cleanBio = bio.trim().take(400)
        require(cleanName.isNotEmpty()) { "Nome do canal não pode ficar vazio." }
        require(cleanHandle.length >= 2) { "Identificador do canal inválido." }
        db.collection("channels").document(channelId).update(
            mapOf(
                "name" to cleanName,
                "handle" to cleanHandle,
                "bio" to cleanBio,
                "avatarPreset" to avatarPreset,
                "bannerPreset" to bannerPreset,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // ---- Upload / Publish Video ----

    suspend fun publishVideo(
        channel: Channel,
        title: String,
        description: String,
        category: String,
        videoUrl: String?,
        thumbnailUrl: String?,
        thumbnailPreset: String,
        durationSeconds: Long,
        accentColorHex: String,
        chapters: List<String>,
        shortVideo: Boolean
    ): Result<String> = runMutation(OperationType.CREATE, "videos") {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(120)
        require(cleanTitle.length >= 2) { "O título precisa ter pelo menos 2 caracteres." }
        val cleanDesc = description.trim().take(2000)
        val safeCategory = if (category in VideoCategories.UPLOAD_OPTIONS) category else "Cinema"
        val cleanChapters = chapters.map { it.trim() }.filter { it.contains("|") }.take(12)

        val videoRef = db.collection("videos").document()
        val channelRef = db.collection("channels").document(channel.id)

        val payload = mapOf(
            "ownerId" to uid,
            "channelId" to channel.id,
            "channelName" to channel.name.take(80),
            "channelHandle" to channel.handle.take(50),
            "channelAvatarUrl" to channel.avatarUrl?.take(500),
            "channelAvatarPreset" to channel.avatarPreset.take(40),
            "title" to cleanTitle,
            "description" to cleanDesc,
            "category" to safeCategory,
            "videoUrl" to videoUrl?.trim()?.ifBlank { null }?.take(1000),
            "thumbnailUrl" to thumbnailUrl?.trim()?.ifBlank { null }?.take(1000),
            "thumbnailPreset" to thumbnailPreset.take(40),
            "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
            "accentColorHex" to accentColorHex.take(10),
            "chapters" to cleanChapters,
            "viewCount" to 0L,
            "likeCount" to 0L,
            "commentCount" to 0L,
            "shortVideo" to shortVideo,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        val batch = db.batch()
        batch.set(videoRef, payload)
        batch.update(
            channelRef,
            mapOf(
                "videoCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        videoRef.id
    }

    suspend fun deleteVideo(video: Video): Result<Unit> = runMutation(OperationType.DELETE, "videos/${video.id}") {
        requireUserId()
        val batch = db.batch()
        batch.delete(db.collection("videos").document(video.id))
        if (video.channelId.isNotBlank()) {
            batch.update(
                db.collection("channels").document(video.channelId),
                mapOf(
                    "videoCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    // ---- Atomic Subscriptions ----

    suspend fun toggleSubscription(
        channel: Channel,
        currentlySubscribed: Boolean,
        isExternal: Boolean = false
    ): Result<Boolean> =
        runMutation(OperationType.WRITE, "users/subscriptions/${channel.id}") {
            val uid = requireUserId()
            val subRef = db.collection("users").document(uid).collection("subscriptions").document(channel.id)
            if (isExternal) {
                if (currentlySubscribed) {
                    subRef.delete().await()
                    false
                } else {
                    val payload = mapOf(
                        "userId" to uid,
                        "channelId" to channel.id,
                        "channelName" to channel.name.trim().ifBlank { "Canal" }.take(80),
                        "channelHandle" to channel.handle.trim().ifBlank { "@canal" }.take(50),
                        "channelAvatarUrl" to channel.avatarUrl?.takeIf { it.isNotBlank() }?.take(500),
                        "avatarPreset" to channel.avatarPreset.trim().ifBlank { "crimson" }.take(40),
                        "createdAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    subRef.set(payload).await()
                    true
                }
            } else {
                val chRef = db.collection("channels").document(channel.id)
                val batch = db.batch()
                if (currentlySubscribed) {
                    batch.delete(subRef)
                    batch.update(
                        chRef,
                        mapOf(
                            "subscriberCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                    false
                } else {
                    val payload = mapOf(
                        "userId" to uid,
                        "channelId" to channel.id,
                        "channelName" to channel.name.trim().ifBlank { "Canal" }.take(80),
                        "channelHandle" to channel.handle.trim().ifBlank { "@canal" }.take(50),
                        "channelAvatarUrl" to channel.avatarUrl?.takeIf { it.isNotBlank() }?.take(500),
                        "avatarPreset" to channel.avatarPreset.trim().ifBlank { "crimson" }.take(40),
                        "createdAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(subRef, payload)
                    batch.update(
                        chRef,
                        mapOf(
                            "subscriberCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                    true
                }
            }
        }

    // ---- Atomic Video Likes, Saves, Views & History ----

    suspend fun toggleVideoLike(
        videoId: String,
        currentlyLiked: Boolean,
        isExternal: Boolean = false
    ): Result<Boolean> =
        runMutation(OperationType.WRITE, "videos/$videoId") {
            val uid = requireUserId()
            val likeRef = db.collection("users").document(uid).collection("video_likes").document(videoId)
            if (isExternal) {
                if (currentlyLiked) {
                    likeRef.delete().await()
                    false
                } else {
                    likeRef.set(
                        mapOf(
                            "userId" to uid,
                            "videoId" to videoId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    true
                }
            } else {
                val videoRef = db.collection("videos").document(videoId)
                val batch = db.batch()
                if (currentlyLiked) {
                    batch.delete(likeRef)
                    batch.update(
                        videoRef,
                        mapOf(
                            "likeCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                    false
                } else {
                    batch.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "videoId" to videoId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        videoRef,
                        mapOf(
                            "likeCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                    true
                }
            }
        }

    suspend fun toggleSavedVideo(videoId: String, currentlySaved: Boolean): Result<Boolean> =
        runMutation(OperationType.WRITE, "users/saved_videos/$videoId") {
            val uid = requireUserId()
            val savedRef = db.collection("users").document(uid).collection("saved_videos").document(videoId)
            if (currentlySaved) {
                savedRef.delete().await()
                false
            } else {
                savedRef.set(
                    mapOf(
                        "userId" to uid,
                        "videoId" to videoId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                true
            }
        }

    suspend fun registerVideoView(videoId: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "videos/$videoId") {
            val uid = requireUserId()
            val videoRef = db.collection("videos").document(videoId)
            val historyRef = db.collection("users").document(uid).collection("watch_history").document(videoId)
            val historySnap = historyRef.get().await()
            val batch = db.batch()
            batch.update(
                videoRef,
                mapOf(
                    "viewCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (historySnap.exists()) {
                batch.update(
                    historyRef,
                    mapOf(
                        "progressSeconds" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    historyRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to videoId,
                        "progressSeconds" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }

    // ---- Comments & Atomic Comment Likes ----

    suspend fun postComment(
        videoId: String,
        authorChannel: Channel,
        text: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "videos/$videoId/comments") {
        val uid = requireUserId()
        val cleanText = text.trim().take(1000)
        require(cleanText.isNotEmpty()) { "Escreva algo antes de publicar o comentário." }

        val commentRef = db.collection("videos").document(videoId).collection("comments").document()
        val videoRef = db.collection("videos").document(videoId)
        val payload = mapOf(
            "videoId" to videoId,
            "authorId" to uid,
            "authorName" to authorChannel.name.take(80),
            "authorHandle" to authorChannel.handle.take(50),
            "authorAvatarUrl" to authorChannel.avatarUrl?.take(500),
            "authorAvatarPreset" to authorChannel.avatarPreset.take(40),
            "text" to cleanText,
            "likeCount" to 0L,
            "pinned" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        val batch = db.batch()
        batch.set(commentRef, payload)
        batch.update(
            videoRef,
            mapOf(
                "commentCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun toggleCommentLike(
        videoId: String,
        commentId: String,
        currentlyLiked: Boolean
    ): Result<Boolean> = runMutation(OperationType.WRITE, "videos/$videoId/comments/$commentId") {
        val uid = requireUserId()
        val likeRef = db.collection("users").document(uid).collection("comment_likes").document(commentId)
        val commentRef = db.collection("videos").document(videoId).collection("comments").document(commentId)
        val batch = db.batch()
        if (currentlyLiked) {
            batch.delete(likeRef)
            batch.update(
                commentRef,
                mapOf(
                    "likeCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            false
        } else {
            batch.set(
                likeRef,
                mapOf(
                    "userId" to uid,
                    "videoId" to videoId,
                    "commentId" to commentId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                commentRef,
                mapOf(
                    "likeCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            true
        }
    }

    suspend fun deleteComment(videoId: String, commentId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "videos/$videoId/comments/$commentId") {
            requireUserId()
            val commentRef = db.collection("videos").document(videoId).collection("comments").document(commentId)
            val videoRef = db.collection("videos").document(videoId)
            val batch = db.batch()
            batch.delete(commentRef)
            batch.update(
                videoRef,
                mapOf(
                    "commentCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }

    private suspend fun <T> runMutation(
        operationType: OperationType,
        path: String,
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, operationType, path)
        Result.failure(e)
    }
}
