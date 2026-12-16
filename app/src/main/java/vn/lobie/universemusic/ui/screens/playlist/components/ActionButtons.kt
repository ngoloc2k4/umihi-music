package vn.lobie.universemusic.ui.screens.playlist.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.lobie.universemusic.R
import vn.lobie.universemusic.ui.components.materialu.MaterialUButton
import vn.lobie.universemusic.ui.components.materialu.MaterialUButtonSize
import vn.lobie.universemusic.ui.components.materialu.MaterialUButtonVariant
import vn.lobie.universemusic.ui.icons.play_arrow
import vn.lobie.universemusic.ui.icons.shuffle


@Composable
fun ActionButtons(
    buttonEnabled: Boolean,
    onPlayClicked: () -> Unit,
    onShuffleClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MaterialUButton(
            enabled = buttonEnabled,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onPlayClicked()
            },
            modifier = Modifier.weight(1f),
            icon = play_arrow,
            text = stringResource(R.string.play),
            size = MaterialUButtonSize.Small,
            variant = MaterialUButtonVariant.Tonal,
        )

        MaterialUButton(
            enabled = buttonEnabled,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onShuffleClicked()
            },
            modifier = Modifier.weight(1f),
            icon = shuffle,
            text = stringResource(R.string.shuffle),
            size = MaterialUButtonSize.Small,
            variant = MaterialUButtonVariant.Tonal,
        )
    }
}