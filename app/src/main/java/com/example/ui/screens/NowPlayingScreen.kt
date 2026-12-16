package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.LyricLine
import com.example.data.model.LyricsData
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.playback.PlaybackUiState
import com.example.playback.SpectrumAudioSink
import com.example.ui.components.ArtworkImage
import com.example.ui.components.BouncyFavoriteButton
import com.example.ui.components.MiniPlayingIndicator
import com.example.ui.components.MorphPlayPauseIcon
import com.example.ui.components.SpectrumVisualizer
import com.example.ui.components.formatDuration
import com.example.ui.theme.ArtworkPalette
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.PulseMotion
import com.example.ui.theme.pressScale
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    positionMsFlow: StateFlow<Long>,
    spectrumFlow: StateFlow<List<Float>>,
    isFavorite: Boolean,
    lyrics: LyricsData?,
    artworkPalette: ArtworkPalette?,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSaveLyrics: (Song, String) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onGoToAlbum: (Long) -> Unit,
    onGoToArtist: (String) -> Unit,
    onShowDetails: (Song) -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    BackHandler { onCollapse() }

    val song = playbackState.currentSong ?: return
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    var showLyrics by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showVolumeSlider by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showEditLyricsDialog by remember { mutableStateOf(false) }

    // Gate audio-thread Goertzel FFT computation strictly to active visualizer visibility
    DisposableEffect(playbackState.isPlaying, reducedMotion) {
        SpectrumAudioSink.setActive(playbackState.isPlaying && !reducedMotion)
        onDispose { SpectrumAudioSink.setActive(false) }
    }

    var artworkDragX by remember { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = artworkDragX,
        animationSpec = PulseMotion.quickSpring(reducedMotion),
        label = "art_drag"
    )

    // Smoothly transition extracted palette colors across tracks
    val targetAccent = artworkPalette?.accent ?: MaterialTheme.colorScheme.primary
    val targetSecondary = artworkPalette?.vibrant ?: MaterialTheme.colorScheme.secondary
    val targetBaseDark = artworkPalette?.darkMuted ?: Color(0xFF101018)
    val targetDominant = artworkPalette?.dominant ?: MaterialTheme.colorScheme.primary

    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = PulseMotion.standardTween(reducedMotion, 420),
        label = "np_accent"
    )
    val secondaryGlow by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = PulseMotion.standardTween(reducedMotion, 420),
        label = "np_secondary"
    )
    val baseDark by animateColorAsState(
        targetValue = targetBaseDark,
        animationSpec = PulseMotion.standardTween(reducedMotion, 420),
        label = "np_dark"
    )
    val dominantGlow by animateColorAsState(
        targetValue = targetDominant,
        animationSpec = PulseMotion.standardTween(reducedMotion, 420),
        label = "np_dominant"
    )

    // Subtle artwork zoom breathing when playing vs paused
    val playScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying || reducedMotion) 1f else 0.92f,
        animationSpec = PulseMotion.quickSpring(reducedMotion),
        label = "art_play_scale"
    )

    val sharedArtModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null && !showLyrics) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                state = rememberSharedContentState(key = "now_playing_artwork"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> PulseMotion.quickSpring(reducedMotion) }
            )
        }
    } else Modifier

    val sharedTitleModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "now_playing_title"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> PulseMotion.quickSpring(reducedMotion) }
            )
        }
    } else Modifier

    val sharedArtistModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "now_playing_artist"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> PulseMotion.quickSpring(reducedMotion) }
            )
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A10))
            .pointerInput(Unit) {
                var verticalDragSum = 0f
                detectVerticalDragGestures(
                    onDragStart = { verticalDragSum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        verticalDragSum += dragAmount
                        if (verticalDragSum > 140f) {
                            verticalDragSum = 0f
                            onCollapse()
                        }
                    }
                )
            }
    ) {
        // Pre-blurred 72x72 Album Artwork Background (Zero per-frame GPU RenderEffect blur cost)
        Crossfade(
            targetState = artworkPalette?.bitmap,
            animationSpec = PulseMotion.standardTween(reducedMotion, 440),
            label = "bg_blur_crossfade"
        ) { bmp ->
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 0.50f }
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_default_album),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 0.36f }
                )
            }
        }

        // Rich Atmospheric Gradient Scrim (Draw-phase animated gradient)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                dominantGlow.copy(alpha = 0.42f),
                                baseDark.copy(alpha = 0.84f),
                                Color(0xFF06060A).copy(alpha = 0.97f)
                            )
                        )
                    )
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 22.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_collapse_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_minimize_player),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.now_playing_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                    if (playbackState.sleepTimerRemainingMs != null) {
                        Text(
                            text = stringResource(
                                R.string.sleep_in_duration,
                                formatDuration(playbackState.sleepTimerRemainingMs)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    } else if (playbackState.sleepTimerEndOfTrack) {
                        Text(
                            text = stringResource(R.string.sleep_at_track_end),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    } else {
                        Text(
                            text = song.album,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("now_playing_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.cd_equalizer)) },
                            leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenEqualizer()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.sleep_timer_chip)) },
                            leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenSleepTimer()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.option_add_to_playlist)) },
                            onClick = {
                                showOverflowMenu = false
                                onAddToPlaylist(song)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.option_go_to_album)) },
                            onClick = {
                                showOverflowMenu = false
                                onGoToAlbum(song.albumId)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.option_go_to_artist)) },
                            onClick = {
                                showOverflowMenu = false
                                onGoToArtist(song.artist)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.option_track_details)) },
                            onClick = {
                                showOverflowMenu = false
                                onShowDetails(song)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.5f))

            // Artwork or Lyrics View
            Box(
                modifier = Modifier
                    .then(sharedArtModifier)
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                // Draw/Layer-phase isolated ambient aura ring behind active artwork
                if (!showLyrics && playbackState.isPlaying && !reducedMotion) {
                    RotatingAuraRing(
                        accentColor = accentColor,
                        secondaryGlow = secondaryGlow
                    )
                }

                if (showLyrics) {
                    LyricsPanel(
                        song = song,
                        lyrics = lyrics,
                        positionMsFlow = positionMsFlow,
                        accentColor = accentColor,
                        onSeekTo = onSeekTo,
                        onEditLyrics = { showEditLyricsDialog = true }
                    )
                } else {
                    AnimatedContent(
                        targetState = song,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                (fadeIn(tween(240, easing = PulseMotion.EmphasizedEasing)) +
                                    scaleIn(initialScale = 0.92f, animationSpec = tween(260, easing = PulseMotion.EmphasizedEasing)) +
                                    slideInHorizontally(tween(260, easing = PulseMotion.EmphasizedEasing)) { if (isRtl) -it / 10 else it / 10 }) togetherWith
                                    (fadeOut(tween(180)) +
                                        scaleOut(targetScale = 0.93f, animationSpec = tween(180)) +
                                        slideOutHorizontally(tween(180)) { if (isRtl) it / 10 else -it / 10 })
                            }
                        },
                        label = "artwork_transition"
                    ) { activeSong ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = animatedDragX
                                    rotationZ = animatedDragX * 0.018f
                                    scaleX = playScale
                                    scaleY = playScale
                                }
                                .pointerInput(activeSong.id) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            val nextSwiped = if (isRtl) artworkDragX > 120f else artworkDragX < -120f
                                            val prevSwiped = if (isRtl) artworkDragX < -120f else artworkDragX > 120f
                                            if (nextSwiped) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onNext()
                                            } else if (prevSwiped) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onPrevious()
                                            }
                                            artworkDragX = 0f
                                        },
                                        onDragCancel = { artworkDragX = 0f },
                                        onHorizontalDrag = { _, dragAmount ->
                                            artworkDragX = (artworkDragX + dragAmount).coerceIn(-240f, 240f)
                                        }
                                    )
                                }
                                .shadow(
                                    elevation = if (playbackState.isPlaying) 28.dp else 14.dp,
                                    shape = RoundedCornerShape(28.dp),
                                    ambientColor = accentColor,
                                    spotColor = accentColor
                                )
                        ) {
                            ArtworkImage(
                                songUri = activeSong.contentUri,
                                albumArtUri = activeSong.albumArtUri,
                                filePath = activeSong.filePath,
                                contentDescription = activeSong.title,
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 60/90/120Hz Audio-Reactive Visualizer (Draw-phase only, zero parent recompositions)
            SpectrumVisualizer(
                spectrumFlow = spectrumFlow,
                isPlaying = playbackState.isPlaying,
                accentColor = accentColor,
                secondaryColor = secondaryGlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .testTag("now_playing_visualizer")
            )

            Spacer(modifier = Modifier.weight(0.5f))

            // Title, Artist & Bouncy Favorite Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = sharedTitleModifier.testTag("now_playing_title")
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = sharedArtistModifier
                            .clickable { onGoToArtist(song.artist) }
                            .testTag("now_playing_artist")
                    )
                }
                BouncyFavoriteButton(
                    isFavorite = isFavorite,
                    contentDescription = stringResource(
                        if (isFavorite) R.string.cd_remove_favorite else R.string.cd_add_favorite
                    ),
                    onToggle = onToggleFavorite,
                    modifier = Modifier.testTag("now_playing_favorite_button")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Isolated Seek Bar section (only this tiny subtree recomposes on 4Hz playback ticks)
            NowPlayingSeekSection(
                positionMsFlow = positionMsFlow,
                durationMs = playbackState.durationMs,
                isPlaying = playbackState.isPlaying,
                accentColor = accentColor,
                onSeekTo = onSeekTo
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Controls Row
            val shuffleInteraction = remember { MutableInteractionSource() }
            val shufflePressed by shuffleInteraction.collectIsPressedAsState()
            val prevInteraction = remember { MutableInteractionSource() }
            val prevPressed by prevInteraction.collectIsPressedAsState()
            val playInteraction = remember { MutableInteractionSource() }
            val playPressed by playInteraction.collectIsPressedAsState()
            val nextInteraction = remember { MutableInteractionSource() }
            val nextPressed by nextInteraction.collectIsPressedAsState()
            val repeatInteraction = remember { MutableInteractionSource() }
            val repeatPressed by repeatInteraction.collectIsPressedAsState()

            val playPauseLabel = stringResource(if (playbackState.isPlaying) R.string.cd_pause else R.string.cd_play)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleShuffle()
                    },
                    interactionSource = shuffleInteraction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pressScale(pressed = shufflePressed, targetScale = 0.88f)
                        .testTag("now_playing_shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (playbackState.shuffleEnabled) accentColor else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevious()
                    },
                    interactionSource = prevInteraction,
                    modifier = Modifier
                        .size(56.dp)
                        .pressScale(pressed = prevPressed, targetScale = 0.86f)
                        .testTag("now_playing_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlayPause()
                    },
                    interactionSource = playInteraction,
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .size(74.dp)
                        .pressScale(pressed = playPressed, targetScale = 0.90f)
                        .semantics { contentDescription = playPauseLabel }
                        .testTag("now_playing_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MorphPlayPauseIcon(
                            isPlaying = playbackState.isPlaying,
                            tint = Color(0xFF0A0A10),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    },
                    interactionSource = nextInteraction,
                    modifier = Modifier
                        .size(56.dp)
                        .pressScale(pressed = nextPressed, targetScale = 0.86f)
                        .testTag("now_playing_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleRepeat()
                    },
                    interactionSource = repeatInteraction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pressScale(pressed = repeatPressed, targetScale = 0.88f)
                        .testTag("now_playing_repeat_button")
                ) {
                    Icon(
                        imageVector = if (playbackState.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = stringResource(R.string.cd_repeat_mode),
                        tint = if (playbackState.repeatMode != RepeatMode.OFF) accentColor else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // Expandable Volume Bar
            AnimatedVisibility(
                visible = showVolumeSlider,
                enter = if (reducedMotion) fadeIn(snap()) else expandVertically(PulseMotion.fastTween(false, 200)) + fadeIn(PulseMotion.fastTween(false, 180)),
                exit = if (reducedMotion) fadeOut(snap()) else shrinkVertically(PulseMotion.fastTween(false, 180)) + fadeOut(PulseMotion.fastTween(false, 150))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Slider(
                        value = playbackState.volume,
                        onValueChange = onVolumeChange,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("now_playing_volume_slider")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom Utility Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showVolumeSlider = !showVolumeSlider },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_volume_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = stringResource(R.string.cd_volume_control),
                        tint = if (showVolumeSlider) accentColor else Color.White.copy(alpha = 0.78f)
                    )
                }
                IconButton(
                    onClick = { showLyrics = !showLyrics },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_lyrics_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = stringResource(R.string.cd_lyrics),
                        tint = if (showLyrics) accentColor else Color.White.copy(alpha = 0.78f)
                    )
                }
                IconButton(
                    onClick = onOpenEqualizer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_eq_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = stringResource(R.string.cd_equalizer),
                        tint = Color.White.copy(alpha = 0.78f)
                    )
                }
                IconButton(
                    onClick = { showQueueSheet = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_queue_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = stringResource(R.string.cd_playback_queue),
                        tint = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(stringResource(R.string.queue_title), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.tracks_count_label, playbackState.queue.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (playbackState.queue.size > 1) {
                        TextButton(onClick = onClearQueue) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_clear))
                        }
                    }
                }
                HorizontalDivider()
                LazyColumn(modifier = Modifier.height(380.dp)) {
                    itemsIndexed(playbackState.queue, key = { idx, s -> "${idx}_${s.id}" }) { index, item ->
                        val isCurrent = index == playbackState.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onJumpToQueueIndex(index) }
                                .background(
                                    if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                    else Color.Transparent
                                )
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkImage(
                                songUri = item.contentUri,
                                albumArtUri = item.albumArtUri,
                                filePath = item.filePath,
                                contentDescription = item.title,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isCurrent) {
                                MiniPlayingIndicator(isPlaying = playbackState.isPlaying)
                            } else if (playbackState.queue.size > 1) {
                                IconButton(onClick = { onRemoveFromQueue(index) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_remove_from_queue))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditLyricsDialog) {
        var text by remember(lyrics) { mutableStateOf(lyrics?.rawText ?: "") }
        AlertDialog(
            onDismissRequest = { showEditLyricsDialog = false },
            title = { Text(stringResource(R.string.lyrics_edit_title, song.title)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.lyrics_edit_placeholder)) },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveLyrics(song, text)
                    showEditLyricsDialog = false
                }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditLyricsDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun RotatingAuraRing(
    accentColor: Color,
    secondaryGlow: Color,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "art_aura")
    val rotState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "aura_rot"
    )
    val sweepBrush = remember(accentColor, secondaryGlow) {
        Brush.sweepGradient(
            listOf(
                accentColor.copy(alpha = 0.28f),
                Color.Transparent,
                secondaryGlow.copy(alpha = 0.24f),
                Color.Transparent
            )
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationZ = rotState.value
                scaleX = 1.06f
                scaleY = 1.06f
            }
    ) {
        drawRoundRect(
            brush = sweepBrush,
            cornerRadius = CornerRadius(34.dp.toPx(), 34.dp.toPx()),
            style = Stroke(width = 3.dp.toPx())
        )
    }
}

@Composable
private fun NowPlayingSeekSection(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    isPlaying: Boolean,
    accentColor: Color,
    onSeekTo: (Long) -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderPos by remember { mutableFloatStateOf(0f) }

    val safeDurationMs = durationMs.coerceAtLeast(1L)
    val rawPos = positionMs.coerceIn(0L, safeDurationMs).toFloat()
    val smoothedPos by animateFloatAsState(
        targetValue = rawPos,
        animationSpec = if (isSeeking || reducedMotion || !isPlaying) {
            snap()
        } else {
            tween(durationMillis = 240, easing = LinearEasing)
        },
        label = "seek_smooth"
    )
    val displayedFloat = if (isSeeking) seekSliderPos else smoothedPos
    val displayedPos = displayedFloat.toLong().coerceIn(0L, safeDurationMs)

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = displayedFloat.coerceIn(0f, safeDurationMs.toFloat()),
            onValueChange = {
                isSeeking = true
                seekSliderPos = it
            },
            onValueChangeFinished = {
                onSeekTo(seekSliderPos.toLong())
                isSeeking = false
            },
            valueRange = 0f..safeDurationMs.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.24f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("now_playing_seek_bar")
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(displayedPos),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f)
            )
            Text(
                text = formatDuration(safeDurationMs),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

/**
 * O(log N) binary search for the currently active synced lyric line.
 */
fun findActiveLyricIndex(lines: List<LyricLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var low = 0
    var high = lines.lastIndex
    var best = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        val ts = lines[mid].timestampMs
        if (ts == null) {
            // Unsynced line: fall back to linear scan safely if mixed
            return lines.indexOfLast { (it.timestampMs ?: Long.MAX_VALUE) <= positionMs }
        }
        if (ts <= positionMs) {
            best = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return best
}

@Composable
private fun LyricsPanel(
    song: Song,
    lyrics: LyricsData?,
    positionMsFlow: StateFlow<Long>,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
    onEditLyrics: () -> Unit
) {
    val listState = rememberLazyListState()
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()

    val activeIndex = remember(lyrics, positionMs) {
        if (lyrics == null || !lyrics.isSynced) -1
        else findActiveLyricIndex(lyrics.lines, positionMs)
    }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            runCatching {
                listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.Black.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxSize()
            .testTag("now_playing_lyrics_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.lyrics_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = lyrics?.sourceLabel ?: stringResource(R.string.lyrics_none_found),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                }
                IconButton(onClick = onEditLyrics) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit_lyrics),
                        tint = accentColor
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (lyrics == null || lyrics.lines.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.lyrics_none_for_song, song.title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TextButton(onClick = onEditLyrics) {
                            Text(stringResource(R.string.lyrics_add_or_paste), color = accentColor)
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(lyrics.lines) { idx, line ->
                        val isActive = idx == activeIndex
                        Text(
                            text = line.text,
                            style = if (isActive) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                isActive -> Color.White
                                lyrics.isSynced -> Color.White.copy(alpha = 0.45f)
                                else -> Color.White.copy(alpha = 0.88f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = line.timestampMs != null) {
                                    line.timestampMs?.let(onSeekTo)
                                }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
