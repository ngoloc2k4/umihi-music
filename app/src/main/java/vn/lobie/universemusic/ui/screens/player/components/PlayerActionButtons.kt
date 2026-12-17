package vn.lobie.universemusic.ui.screens.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import vn.lobie.universemusic.R
import vn.lobie.universemusic.core.helpers.ComposeHelper
import vn.lobie.universemusic.core.managers.PlayerManager
import vn.lobie.universemusic.ui.components.materialu.dropdown.DropdownItem
import vn.lobie.universemusic.ui.components.materialu.dropdown.MaterialUDropdownItem
import vn.lobie.universemusic.ui.icons.lyrics
import vn.lobie.universemusic.ui.icons.music_video
import vn.lobie.universemusic.models.enums.VideoQuality
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import vn.lobie.universemusic.ui.icons.more_vert
import vn.lobie.universemusic.ui.icons.queue_music
import vn.lobie.universemusic.ui.icons.repeat
import vn.lobie.universemusic.ui.icons.repeat_one
import vn.lobie.universemusic.ui.icons.sensors
import vn.lobie.universemusic.ui.icons.shuffle
import vn.lobie.universemusic.ui.icons.speed
import vn.lobie.universemusic.ui.icons.timer
import vn.lobie.universemusic.ui.icons.volume_down
import vn.lobie.universemusic.ui.icons.volume_mute
import vn.lobie.universemusic.ui.icons.volume_up

@Composable
fun PlayerActionButtons(
    modifier: Modifier = Modifier,
    isLyricsShown: Boolean,
    isMixActive: Boolean,
    onToggleMix: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenVolume: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenSpeedSelector: () -> Unit,
    playbackSpeed: Float,
    sleepTimerRemainingSeconds: Long?,
) {
    val actionButtonsControlsInteractionSources =
        List(8) { ComposeHelper.rememberInteractionSource() }
    val player by PlayerManager.controllerState.collectAsState()
    val repeatMode = ComposeHelper.rememberRepeatMode(player)
    val appVolume by PlayerManager.appVolume.collectAsStateWithLifecycle()
    val hapticFeedback = LocalHapticFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val buttonSize = 52.dp
        val iconSize = 24.dp

        Row {
            ButtonGroup(
                overflowIndicator = { menuState ->
                    FilledIconButton(
                        onClick = {
                            if (menuState.isShowing) {
                                menuState.dismiss()
                            } else {
                                menuState.show()
                            }
                        },
                        shapes = IconButtonDefaults.shapes(
                            shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                            pressedShape = ButtonGroupDefaults.connectedTrailingButtonPressShape,
                        ),
                        modifier = Modifier.size(buttonSize),
                    ) {
                        Icon(
                            more_vert,
                            contentDescription = stringResource(R.string.more),
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                horizontalArrangement = Arrangement.spacedBy(
                    ButtonGroupDefaults.ConnectedSpaceBetween,
                ),
            ) {
                // Volume
                customItem(
                    buttonGroupContent = {
                        val isBoosted = appVolume > 100
                        val isMuted = appVolume <= 0
                        val activeColors =
                            IconButtonDefaults.filledIconToggleButtonColors()
                        val volumeIcon = when {
                            isMuted -> volume_mute
                            appVolume <= 50 -> volume_down
                            else -> volume_up
                        }

                        FilledIconButton(
                            onClick = onOpenVolume,
                            shapes = IconButtonDefaults.shapes(
                                shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                                pressedShape = ButtonGroupDefaults.connectedLeadingButtonPressShape,
                            ),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isBoosted) {
                                    activeColors.checkedContainerColor
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (isBoosted) {
                                    activeColors.checkedContentColor
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            ),
                            modifier = Modifier
                                .size(buttonSize)
                                .animateWidth(
                                    interactionSource = actionButtonsControlsInteractionSources[0],
                                ),
                            interactionSource = actionButtonsControlsInteractionSources[0],
                        ) {
                            Icon(
                                imageVector = volumeIcon,
                                contentDescription = stringResource(R.string.volume),
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        val volumeIcon = when {
                            appVolume <= 0 -> volume_mute
                            appVolume <= 50 -> volume_down
                            else -> volume_up
                        }

                        MaterialUDropdownItem(
                            item = DropdownItem(
                                text = stringResource(R.string.volume),
                                icon = volumeIcon,
                                onClick = onOpenVolume,
                            ),
                            index = 0,
                            count = 1,
                            onDismissRequest = { menuState.dismiss() },
                        )
                    },
                )

                // Repeat
                customItem(
                    buttonGroupContent = {
                        FilledIconToggleButton(
                            checked = repeatMode == Player.REPEAT_MODE_ALL ||
                                    repeatMode == Player.REPEAT_MODE_ONE,
                            onCheckedChange = { PlayerManager.cycleRepeatMode() },
                            shapes = IconButtonDefaults.toggleableShapes(
                                shape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                checkedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                            ),
                            colors = IconButtonDefaults.filledIconToggleButtonColors(
                                checkedContainerColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContainerColor,
                                checkedContentColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContentColor,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .size(buttonSize)
                                .animateWidth(
                                    interactionSource = actionButtonsControlsInteractionSources[1],
                                ),
                            interactionSource = actionButtonsControlsInteractionSources[1],
                        ) {
                            val repeatDescription = stringResource(
                                when (repeatMode) {
                                    Player.REPEAT_MODE_ONE -> R.string.repeat_one
                                    Player.REPEAT_MODE_ALL -> R.string.repeat_all
                                    else -> R.string.repeat_off
                                },
                            )

                            Icon(
                                imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) {
                                    repeat_one
                                } else {
                                    repeat
                                },
                                contentDescription = repeatDescription,
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        MaterialUDropdownItem(
                            item = DropdownItem(
                                text = stringResource(
                                    when (repeatMode) {
                                        Player.REPEAT_MODE_ONE -> R.string.repeat_one
                                        Player.REPEAT_MODE_ALL -> R.string.repeat_all
                                        else -> R.string.repeat_off
                                    },
                                ),
                                icon = if (repeatMode == Player.REPEAT_MODE_ONE) {
                                    repeat_one
                                } else {
                                    repeat
                                },
                                onClick = { PlayerManager.cycleRepeatMode() },
                            ),
                            index = 0,
                            count = 1,
                            onDismissRequest = { menuState.dismiss() },
                        )
                    },
                )

                // Shuffle
                customItem(
                    buttonGroupContent = {
                        FilledIconButton(
                            onClick = { PlayerManager.shuffleQueue() },
                            shapes = IconButtonDefaults.shapes(
                                shape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                            ),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .size(buttonSize)
                                .animateWidth(
                                    interactionSource = actionButtonsControlsInteractionSources[2],
                                ),
                            interactionSource = actionButtonsControlsInteractionSources[2],
                        ) {
                            Icon(
                                imageVector = shuffle,
                                contentDescription = stringResource(R.string.shuffle),
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        MaterialUDropdownItem(
                            item = DropdownItem(
                                text = stringResource(R.string.shuffle),
                                icon = shuffle,
                                onClick = { PlayerManager.shuffleQueue() },
                            ),
                            index = 0,
                            count = 1,
                            onDismissRequest = { menuState.dismiss() },
                        )
                    },
                )

                // Mix
                customItem(
                    buttonGroupContent = {
                        FilledIconToggleButton(
                            checked = isMixActive,
                            onCheckedChange = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                onToggleMix()
                            },
                            shapes = IconButtonDefaults.toggleableShapes(
                                shape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                checkedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                            ),
                            colors = IconButtonDefaults.filledIconToggleButtonColors(
                                checkedContainerColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContainerColor,
                                checkedContentColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContentColor,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .size(buttonSize)
                                .animateWidth(
                                    interactionSource = actionButtonsControlsInteractionSources[3],
                                ),
                            interactionSource = actionButtonsControlsInteractionSources[3],
                        ) {
                            Icon(
                                imageVector = sensors,
                                contentDescription = stringResource(R.string.mix),
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        MaterialUDropdownItem(
                            item = DropdownItem(
                                text = stringResource(R.string.mix),
                                icon = sensors,
                                onClick = onToggleMix,
                            ),
                            index = 0,
                            count = 1,
                            onDismissRequest = { menuState.dismiss() },
                        )
                    },
                )

                // Queue
                customItem(
                    buttonGroupContent = {
                        FilledIconButton(
                            onClick = onOpenQueue,
                            shapes = IconButtonDefaults.shapes(
                                shape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                            ),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .size(buttonSize)
                                .animateWidth(
                                    interactionSource = actionButtonsControlsInteractionSources[4],
                                ),
                            interactionSource = actionButtonsControlsInteractionSources[4],
                        ) {
                            Icon(
                                imageVector = queue_music,
                                contentDescription = stringResource(R.string.queue),
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        MaterialUDropdownItem(
                            item = DropdownItem(
                                text = stringResource(R.string.queue),
                                icon = queue_music,
                                onClick = onOpenQueue,
                            ),
                            index = 0,
                            count = 1,
                            onDismissRequest = { menuState.dismiss() },
                        )
                    },
                )

                // Lyrics
                customItem(
                    buttonGroupContent = {
                        FilledIconToggleButton(
                            checked = isLyricsShown,
                            onCheckedChange = { onToggleLyrics() },
                            shapes = IconButtonDefaults.toggleableShapes(
                                shape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                checkedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                            ),
                            colors = IconButtonDefaults.filledIconToggleButtonColors(
                                checkedContainerColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContainerColor,
                                checkedContentColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContentColor,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .size(buttonSize)
                                .animateWidth(
                                    interactionSource = actionButtonsControlsInteractionSources[5],
                                ),
                            interactionSource = actionButtonsControlsInteractionSources[5],
                        ) {
                            Icon(
                                imageVector = lyrics,
                                contentDescription = stringResource(R.string.lyrics),
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        MaterialUDropdownItem(
                            item = DropdownItem(
                                text = stringResource(R.string.lyrics),
                                icon = lyrics,
                                onClick = onToggleLyrics,
                            ),
                            index = 0,
                            count = 1,
                            onDismissRequest = { menuState.dismiss() },
                        )
                    },
                )

                // Video mode + quality
                customItem(
                    buttonGroupContent = {
                        val videoMode by PlayerManager.videoMode.collectAsState()
                        val videoQuality by PlayerManager.videoQuality.collectAsState()
                        var qualityMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            FilledIconToggleButton(
                                checked = videoMode,
                                onCheckedChange = { enabled ->
                                    PlayerManager.setVideoMode(enabled)
                                },
                                shapes = IconButtonDefaults.toggleableShapes(
                                    shape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                    pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                    checkedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                ),
                                colors = IconButtonDefaults.filledIconToggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier.size(buttonSize),
                            ) {
                                Icon(
                                    imageVector = music_video,
                                    contentDescription = stringResource(R.string.video_mode),
                                    modifier = Modifier.size(iconSize),
                                )
                            }
                            if (videoMode) {
                                FilledIconButton(
                                    onClick = { qualityMenuOpen = true },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(28.dp),
                                ) {
                                    Text(
                                        text = videoQuality.label,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                            androidx.compose.material3.DropdownMenu(
                                expanded = qualityMenuOpen,
                                onDismissRequest = { qualityMenuOpen = false },
                            ) {
                                VideoQuality.entries.forEach { quality ->
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(quality.label) },
                                        onClick = {
                                            PlayerManager.setVideoQuality(quality)
                                            qualityMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    },
                    menuContent = { menuState ->
                        MaterialUDropdownItem(
                            item = DropdownItem(
                                text = stringResource(R.string.video_mode),
                                icon = music_video,
                                onClick = {
                                    PlayerManager.setVideoMode(
                                        !PlayerManager.videoMode.value
                                    )
                                },
                            ),
                            index = 0,
                            count = 1,
                            onDismissRequest = { menuState.dismiss() },
                        )
                    },
                )

                // Sleep Timer
                customItem(
                    buttonGroupContent = {
                        val isTimerActive = sleepTimerRemainingSeconds != null

                        FilledIconToggleButton(
                            checked = isTimerActive,
                            onCheckedChange = { onOpenSleepTimer() },
                            shapes = IconButtonDefaults.toggleableShapes(
                                shape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                checkedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                            ),
                            colors = IconButtonDefaults.filledIconToggleButtonColors(
                                checkedContainerColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContainerColor,
                                checkedContentColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContentColor,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .size(buttonSize)
                                .animateWidth(
                                    interactionSource = actionButtonsControlsInteractionSources[6],
                                ),
                            interactionSource = actionButtonsControlsInteractionSources[6],
                        ) {
                            Icon(
                                imageVector = timer,
                                contentDescription = stringResource(R.string.sleep_timer),
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        MaterialUDropdownItem(
                            item = DropdownItem(
                                text = stringResource(R.string.sleep_timer),
                                icon = timer,
                                onClick = onOpenSleepTimer,
                            ),
                            index = 0,
                            count = 1,
                            onDismissRequest = { menuState.dismiss() },
                        )
                    },
                )

                // Speed
                customItem(
                    buttonGroupContent = {
                        val isNotDefaultSpeed = playbackSpeed != 1.0f

                        FilledIconToggleButton(
                            checked = isNotDefaultSpeed,
                            onCheckedChange = { onOpenSpeedSelector() },
                            shapes = IconButtonDefaults.toggleableShapes(
                                shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                                pressedShape = ButtonGroupDefaults.connectedTrailingButtonPressShape,
                                checkedShape = ButtonGroupDefaults.connectedTrailingButtonShape,
                            ),
                            colors = IconButtonDefaults.filledIconToggleButtonColors(
                                checkedContainerColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContainerColor,
                                checkedContentColor = IconButtonDefaults
                                    .filledIconToggleButtonColors().checkedContentColor,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .size(buttonSize)
                                .animateWidth(
                                    interactionSource = actionButtonsControlsInteractionSources[7],
                                ),
                            interactionSource = actionButtonsControlsInteractionSources[7],
                        ) {
                            Icon(
                                imageVector = speed,
                                contentDescription = stringResource(R.string.playback_speed),
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        MaterialUDropdownItem(
                            item = DropdownItem(
                                text = stringResource(R.string.playback_speed),
                                icon = speed,
                                onClick = onOpenSpeedSelector,
                            ),
                            index = 0,
                            count = 1,
                            onDismissRequest = { menuState.dismiss() },
                        )
                    },
                )
            }
        }
    }
}
