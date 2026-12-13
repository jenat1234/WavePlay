package com.waveplay.app.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.waveplay.app.R
import com.waveplay.app.player.PlayerUiState
import com.waveplay.app.player.SleepTimerMode
import com.waveplay.app.player.SleepTimerState
import com.waveplay.app.ui.components.AlbumArtImage
import com.waveplay.app.util.formatCountdownSeconds
import com.waveplay.app.util.formatDurationMs

@Composable
fun NowPlayingScreen(
    playerState: PlayerUiState,
    sleepTimerState: SleepTimerState,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenSleepTimer: () -> Unit
) {
    val track = playerState.currentTrack
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    var extractedAccent by remember { mutableStateOf<Color?>(null) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var speedMenuExpanded by remember { mutableStateOf(false) }
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    val dynamicAccent = extractedAccent ?: MaterialTheme.colorScheme.primary

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Large Album Art Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                AlbumArtImage(
                    trackId = track?.id ?: -1L,
                    albumArtUri = track?.albumArtUri,
                    contentUri = track?.contentUri,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .aspectRatio(1f),
                    cornerRadius = 24.dp,
                    iconSize = 84.dp,
                    onAccentExtracted = { extractedAccent = it }
                )
            }

            // Title + Artist + Favorite + More Menu
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = track?.title ?: stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = dynamicAccent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = track?.artist ?: stringResource(R.string.unknown_artist),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (track != null) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.favorite),
                                tint = if (isFavorite) dynamicAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            IconButton(onClick = { moreMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = moreMenuExpanded,
                                onDismissRequest = { moreMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.add_to_playlist)) },
                                    leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null) },
                                    onClick = {
                                        moreMenuExpanded = false
                                        onAddToPlaylist()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("${stringResource(R.string.playback_speed)}: ${playerState.playbackSpeed}x") },
                                    leadingIcon = { Icon(Icons.Rounded.Speed, contentDescription = null) },
                                    onClick = {
                                        moreMenuExpanded = false
                                        speedMenuExpanded = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.close)) },
                                    onClick = {
                                        moreMenuExpanded = false
                                        onBack()
                                    }
                                )
                            }
                            DropdownMenu(
                                expanded = speedMenuExpanded,
                                onDismissRequest = { speedMenuExpanded = false }
                            ) {
                                speeds.forEach { spd ->
                                    DropdownMenuItem(
                                        text = { Text("${spd}x") },
                                        onClick = {
                                            speedMenuExpanded = false
                                            onSpeedChange(spd)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Seekbar
            Column(modifier = Modifier.fillMaxWidth()) {
                val duration = playerState.durationMs.coerceAtLeast(1L).toFloat()
                val sliderVal = dragPosition ?: playerState.currentPositionMs.toFloat().coerceIn(0f, duration)

                Slider(
                    value = sliderVal,
                    onValueChange = { dragPosition = it },
                    onValueChangeFinished = {
                        dragPosition?.let { onSeekTo(it.toLong()) }
                        dragPosition = null
                    },
                    valueRange = 0f..duration,
                    colors = SliderDefaults.colors(
                        thumbColor = dynamicAccent,
                        activeTrackColor = dynamicAccent,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDurationMs(sliderVal.toLong()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatDurationMs(playerState.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Big Bold Playback Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onSkipPrevious, modifier = Modifier.size(64.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = stringResource(R.string.previous_track),
                        tint = dynamicAccent,
                        modifier = Modifier.size(46.dp)
                    )
                }

                IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(76.dp)) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (playerState.isPlaying) R.string.pause else R.string.play
                        ),
                        tint = dynamicAccent,
                        modifier = Modifier.size(60.dp)
                    )
                }

                IconButton(onClick = onSkipNext, modifier = Modifier.size(64.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = stringResource(R.string.next_track),
                        tint = dynamicAccent,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }

            // Bottom Action Bar (Equalizer, Sleep Timer Pill, Shuffle/Repeat)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        onBack()
                        onOpenEqualizer()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = stringResource(R.string.nav_equalizer),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(onClick = onOpenSleepTimer) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = if (sleepTimerState.isActive) dynamicAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val sleepLabel = when (sleepTimerState.mode) {
                        SleepTimerMode.OFF -> stringResource(R.string.sleep_timer)
                        SleepTimerMode.END_OF_TRACK -> stringResource(R.string.sleep_end_of_track)
                        SleepTimerMode.COUNTDOWN -> formatCountdownSeconds(sleepTimerState.remainingSeconds)
                    }
                    Text(sleepLabel)
                }

                Row {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = stringResource(R.string.shuffle),
                            tint = if (playerState.shuffleEnabled) {
                                dynamicAccent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(onClick = onCycleRepeat) {
                        val icon = if (playerState.repeatMode == Player.REPEAT_MODE_ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = stringResource(R.string.repeat),
                            tint = if (playerState.repeatMode != Player.REPEAT_MODE_OFF) {
                                dynamicAccent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}
