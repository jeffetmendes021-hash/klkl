package com.example.ui.screens

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.VideoCategories
import com.example.data.formatDuration
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.thumbnailDrawableRes
import com.example.ui.theme.AmberSpotlight
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.CyanTech
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline

private enum class UploadMode { VIDEO, SHORT, LINK }

@Composable
fun UploadScreen(
    isUploading: Boolean,
    bottomContentPadding: Dp,
    onPublish: (
        title: String,
        description: String,
        category: String,
        videoUrl: String?,
        thumbnailUrl: String?,
        thumbnailPreset: String,
        durationSeconds: Long,
        accentColorHex: String,
        chapters: List<String>,
        shortVideo: Boolean,
        onComplete: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier,
    channelName: String = "Seu canal",
    channelHandle: String = "@youvideo",
    channelAvatarUrl: String? = null,
    channelAvatarPreset: String = "crimson"
) {
    val context = LocalContext.current

    var uploadMode by remember { mutableStateOf(UploadMode.VIDEO) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Cinema") }
    var pickedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var remoteVideoUrl by remember { mutableStateOf("") }
    var pickedThumbUri by remember { mutableStateOf<Uri?>(null) }
    var thumbPreset by remember { mutableStateOf("cinema") }
    var durationSeconds by remember { mutableLongStateOf(0L) }
    var shortVideo by remember { mutableStateOf(false) }
    var accentHex by remember { mutableStateOf("#FF2E4D") }

    var showAdvanced by remember { mutableStateOf(false) }
    var chapterTimeInput by remember { mutableStateOf("00:00") }
    var chapterLabelInput by remember { mutableStateOf("") }
    val chapters = remember { mutableStateListOf<String>() }

    // Gallery access preference + permission prompt state (Play-compliant Photo Picker flow)
    var galleryAccessMode by remember { mutableStateOf(loadGalleryAccessMode(context)) }
    var activePermissionTarget by remember { mutableStateOf<GalleryPickerTarget?>(null) }
    var launchPickerAfterChoice by remember { mutableStateOf(false) }
    var showDeniedHint by remember { mutableStateOf(false) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Non-persistable URI still works during the current session
            }
            pickedVideoUri = uri
            showDeniedHint = false
            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, uri)
                val durationMs = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                durationSeconds = (durationMs / 1000L).coerceAtLeast(0L)
                if (durationSeconds in 1L..60L) {
                    shortVideo = true
                    uploadMode = UploadMode.SHORT
                }
                retriever.release()
            } catch (_: Exception) {
                durationSeconds = 0L
            }
        }
    }

    val thumbPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            pickedThumbUri = uri
            showDeniedHint = false
        }
    }

    fun launchPicker(target: GalleryPickerTarget) {
        when (target) {
            GalleryPickerTarget.VIDEO -> videoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
            GalleryPickerTarget.THUMBNAIL -> thumbPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    fun requestGalleryAccess(target: GalleryPickerTarget) {
        if (galleryAccessMode == GalleryAccessMode.ALWAYS) {
            launchPicker(target)
        } else {
            launchPickerAfterChoice = true
            activePermissionTarget = target
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ObsidianCard,
        unfocusedContainerColor = ObsidianCard,
        focusedBorderColor = CrimsonSignal,
        unfocusedBorderColor = ObsidianOutline
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = bottomContentPadding + 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Creator Header (YouTube Studio style)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ChannelAvatar(
                name = channelName,
                avatarUrl = channelAvatarUrl,
                avatarPreset = channelAvatarPreset,
                size = 44.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.upload_screen_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "$channelName • $channelHandle",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Gallery Access Status Bar
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .border(
                    width = 1.dp,
                    color = if (galleryAccessMode == GalleryAccessMode.ALWAYS) {
                        EmeraldLive.copy(alpha = 0.45f)
                    } else {
                        ObsidianOutline
                    },
                    shape = RoundedCornerShape(14.dp)
                )
                .clickable {
                    launchPickerAfterChoice = false
                    activePermissionTarget = GalleryPickerTarget.VIDEO
                }
                .testTag("gallery_permission_status_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PermMedia,
                    contentDescription = null,
                    tint = if (galleryAccessMode == GalleryAccessMode.ALWAYS) EmeraldLive else CyanTech,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(
                        if (galleryAccessMode == GalleryAccessMode.ALWAYS) {
                            R.string.upload_gallery_always_status
                        } else {
                            R.string.upload_gallery_ask_status
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.upload_gallery_change),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CrimsonSignal
                )
            }
        }

        // Denied feedback banner
        AnimatedVisibility(visible = showDeniedHint) {
            Surface(
                color = CrimsonSignal.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CrimsonSignal.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.upload_gallery_denied_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            showDeniedHint = false
                            requestGalleryAccess(GalleryPickerTarget.VIDEO)
                        }
                    ) {
                        Text("Permitir", color = CrimsonSignal, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Mode Switcher: Enviar vídeo | Criar Short | Colar link
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(ObsidianCard)
                .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            UploadModeTab(
                label = stringResource(R.string.upload_mode_video),
                icon = Icons.Rounded.Videocam,
                selected = uploadMode == UploadMode.VIDEO,
                tag = "upload_mode_video",
                onClick = {
                    uploadMode = UploadMode.VIDEO
                    shortVideo = false
                },
                modifier = Modifier.weight(1f)
            )
            UploadModeTab(
                label = stringResource(R.string.upload_mode_short),
                icon = Icons.Rounded.Bolt,
                selected = uploadMode == UploadMode.SHORT,
                tag = "upload_mode_short",
                onClick = {
                    uploadMode = UploadMode.SHORT
                    shortVideo = true
                },
                modifier = Modifier.weight(1f)
            )
            UploadModeTab(
                label = stringResource(R.string.upload_mode_link),
                icon = Icons.Rounded.Link,
                selected = uploadMode == UploadMode.LINK,
                tag = "upload_mode_link",
                onClick = { uploadMode = UploadMode.LINK },
                modifier = Modifier.weight(1f)
            )
        }

        // STEP 1: Live YouTube Preview & Media Selection
        Text(
            text = stringResource(R.string.upload_step_media),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        val previewModel: Any = pickedThumbUri ?: thumbnailDrawableRes(thumbPreset)
        val hasSelectedMedia = pickedVideoUri != null || remoteVideoUrl.isNotBlank()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(ObsidianCard)
                .border(
                    width = 1.dp,
                    color = if (hasSelectedMedia) EmeraldLive.copy(alpha = 0.65f) else ObsidianOutline,
                    shape = RoundedCornerShape(22.dp)
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Preview Card (vertical for Shorts, landscape for Video)
            Box(
                modifier = Modifier
                    .then(
                        if (shortVideo) {
                            Modifier
                                .widthIn(max = 200.dp)
                                .aspectRatio(9f / 14f)
                                .align(Alignment.CenterHorizontally)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        }
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !isUploading) {
                        requestGalleryAccess(GalleryPickerTarget.VIDEO)
                    }
                    .testTag("pick_video_card")
            ) {
                AsyncImage(
                    model = previewModel,
                    contentDescription = stringResource(R.string.cd_video_thumbnail),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = if (hasSelectedMedia) 0.4f else 0.62f),
                                    Color.Black.copy(alpha = 0.85f)
                                )
                            )
                        )
                )

                // Top badges
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (shortVideo) {
                        Surface(color = CrimsonSignal, shape = RoundedCornerShape(8.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Text("SHORTS", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    if (durationSeconds > 0L) {
                        Surface(color = Color.Black.copy(alpha = 0.78f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = formatDuration(durationSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Center call to action
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasSelectedMedia) EmeraldLive.copy(alpha = 0.88f)
                                else CrimsonSignal.copy(alpha = 0.9f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                pickedVideoUri != null -> Icons.Rounded.CheckCircle
                                remoteVideoUrl.isNotBlank() -> Icons.Rounded.PlayArrow
                                else -> Icons.Rounded.CloudUpload
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = when {
                            pickedVideoUri != null -> "Vídeo selecionado"
                            remoteVideoUrl.isNotBlank() -> "Link pronto"
                            else -> stringResource(R.string.action_pick_video)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Bottom live title preview
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            // Quick Action Buttons (Pick Video + Pick Cover)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { requestGalleryAccess(GalleryPickerTarget.VIDEO) },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianElevated),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_video_button")
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = CrimsonSignal, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (pickedVideoUri != null) R.string.upload_change_video else R.string.action_pick_video),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OutlinedButton(
                    onClick = { requestGalleryAccess(GalleryPickerTarget.THUMBNAIL) },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(brush = SolidColor(ObsidianOutline)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("pick_thumb_button")
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.upload_choose_cover),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Preset thumbnails strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple("cinema", "Cinema", "#FF2E4D"),
                    Triple("music", "Música", "#9B6BFF"),
                    Triple("travel", "Viagem", "#FFB547")
                ).forEach { (preset, label, hex) ->
                    val selected = pickedThumbUri == null && thumbPreset == preset
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) CrimsonSignal else ObsidianOutline,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                pickedThumbUri = null
                                thumbPreset = preset
                                accentHex = hex
                            }
                    ) {
                        AsyncImage(
                            model = thumbnailDrawableRes(preset),
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Optional direct MP4 / YouTube link field
            AnimatedVisibility(visible = uploadMode == UploadMode.LINK || remoteVideoUrl.isNotBlank()) {
                OutlinedTextField(
                    value = remoteVideoUrl,
                    onValueChange = { remoteVideoUrl = it.take(1000) },
                    label = { Text("Link direto de vídeo (opcional)") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_url_input")
                )
            }
        }

        // STEP 2: Details
        Text(
            text = stringResource(R.string.upload_step_details),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(120) },
            label = { Text(if (shortVideo) "Título do Short *" else "Título do vídeo *") },
            placeholder = { Text(if (shortVideo) "Ex.: Dica rápida em 30 segundos" else "Ex.: Meu novo vídeo em HD") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            supportingText = { Text("${title.length}/120") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("upload_title_input")
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(2000) },
            label = { Text("Descrição") },
            placeholder = { Text("Conte sobre o vídeo, créditos ou links úteis…") },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("upload_description_input")
        )

        LazyRow(
            contentPadding = PaddingValues(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(VideoCategories.UPLOAD_OPTIONS) { option ->
                val selected = category == option
                FilterChip(
                    selected = selected,
                    onClick = { category = option },
                    label = { Text(option) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ObsidianCard,
                        selectedContainerColor = CrimsonSignal,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        // Collapsible Step 3: Chapters & Shorts toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(ObsidianCard)
                .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("upload_advanced_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = AmberSpotlight, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.upload_step_advanced), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (chapters.isNotEmpty()) {
                        Text("${chapters.size} capítulo(s) adicionado(s)", style = MaterialTheme.typography.labelSmall, color = EmeraldLive)
                    }
                }
                Icon(
                    imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (showAdvanced) "Recolher" else "Expandir",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Publicar como Short", style = MaterialTheme.typography.titleSmall)
                            Text("Destaca no feed vertical de Shorts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = shortVideo,
                            onCheckedChange = {
                                shortVideo = it
                                if (uploadMode != UploadMode.LINK) {
                                    uploadMode = if (it) UploadMode.SHORT else UploadMode.VIDEO
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = CrimsonSignal)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = AmberSpotlight, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.label_chapters), style = MaterialTheme.typography.titleSmall)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = chapterTimeInput,
                            onValueChange = { chapterTimeInput = it.take(8) },
                            label = { Text("Tempo") },
                            placeholder = { Text("00:00") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.width(96.dp)
                        )
                        OutlinedTextField(
                            value = chapterLabelInput,
                            onValueChange = { chapterLabelInput = it.take(40) },
                            label = { Text("Capítulo") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val t = chapterTimeInput.trim()
                                val l = chapterLabelInput.trim()
                                if (t.contains(":") && l.isNotEmpty() && chapters.size < 12) {
                                    chapters.add("$t|$l")
                                    chapterLabelInput = ""
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Adicionar capítulo", tint = CrimsonSignal)
                        }
                    }
                    chapters.forEachIndexed { idx, raw ->
                        val parts = raw.split("|", limit = 2)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianElevated)
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${parts.getOrElse(0) { "" }}  •  ${parts.getOrElse(1) { "" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { chapters.removeAt(idx) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remover capítulo", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Storage note
        Surface(
            color = ObsidianElevated.copy(alpha = 0.7f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = CyanTech, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(R.string.label_upload_storage_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(visible = isUploading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp)),
                color = CrimsonSignal,
                trackColor = ObsidianElevated
            )
        }

        // Prominent Publish Button
        Button(
            onClick = {
                val finalUrl = remoteVideoUrl.trim().ifBlank { pickedVideoUri?.toString() }
                val finalDuration = if (durationSeconds > 0L) durationSeconds else if (shortVideo) 45L else 120L
                onPublish(
                    title,
                    description,
                    category,
                    finalUrl,
                    pickedThumbUri?.toString(),
                    thumbPreset,
                    finalDuration,
                    accentHex,
                    chapters.toList(),
                    shortVideo
                ) {
                    title = ""
                    description = ""
                    pickedVideoUri = null
                    remoteVideoUrl = ""
                    pickedThumbUri = null
                    chapters.clear()
                    durationSeconds = 0L
                }
            },
            enabled = title.trim().length >= 2 && !isUploading,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonSignal),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("publish_video_button")
        ) {
            if (isUploading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp
                )
            } else {
                Icon(
                    imageVector = if (shortVideo) Icons.Rounded.Bolt else Icons.Rounded.VideoFile,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(if (shortVideo) R.string.upload_publish_short else R.string.action_publish_video),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    // Gallery Access Permission Bottom Sheet
    activePermissionTarget?.let { target ->
        GalleryPermissionSheet(
            target = target,
            currentMode = galleryAccessMode,
            onAllowAlways = {
                galleryAccessMode = GalleryAccessMode.ALWAYS
                saveGalleryAccessMode(context, GalleryAccessMode.ALWAYS)
                val shouldLaunch = launchPickerAfterChoice
                activePermissionTarget = null
                launchPickerAfterChoice = false
                showDeniedHint = false
                if (shouldLaunch) launchPicker(target)
            },
            onAllowOnce = {
                galleryAccessMode = GalleryAccessMode.ASK
                saveGalleryAccessMode(context, GalleryAccessMode.ASK)
                val shouldLaunch = launchPickerAfterChoice
                activePermissionTarget = null
                launchPickerAfterChoice = false
                showDeniedHint = false
                if (shouldLaunch) launchPicker(target)
            },
            onDeny = {
                galleryAccessMode = GalleryAccessMode.ASK
                saveGalleryAccessMode(context, GalleryAccessMode.ASK)
                val wasPickerRequest = launchPickerAfterChoice
                activePermissionTarget = null
                launchPickerAfterChoice = false
                if (wasPickerRequest) showDeniedHint = true
            },
            onDismiss = {
                activePermissionTarget = null
                launchPickerAfterChoice = false
            }
        )
    }
}

@Composable
private fun UploadModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) CrimsonSignal else Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
