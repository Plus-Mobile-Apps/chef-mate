package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_mode_voice_control
import chefmate.client.cook.public.generated.resources.cook_mode_voice_listening
import chefmate.client.cook.public.generated.resources.cook_mode_voice_off
import com.plusmobileapps.chefmate.cook.voice.CookVoiceCommand
import org.jetbrains.compose.resources.stringResource

/** True where this platform can listen for [CookVoiceCommand]s. */
@Composable internal expect fun isVoiceControlSupported(): Boolean

/**
 * A request that asks for microphone (and, where separate, speech recognition) access, calling
 * [onGranted] once it's given, straight away when it already was.
 */
@Composable
internal expect fun rememberVoiceControlPermissionRequest(onGranted: () -> Unit): () -> Unit

/**
 * While in the composition (and the app is in front), listens for [CookVoiceCommand]s and passes
 * each to [onCommand]. Calls [onAccessLost] if microphone access has been taken away.
 */
@Composable
internal expect fun ListenForVoiceCommands(
    onCommand: (CookVoiceCommand) -> Unit,
    onAccessLost: () -> Unit,
)

/**
 * The microphone toggle in the walkthrough's Back/Next bar. Turning it on asks for microphone
 * access first. Not shown where the platform can't listen.
 */
@Composable
internal fun VoiceControlButton(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!isVoiceControlSupported()) return
    val requestAccess = rememberVoiceControlPermissionRequest { onEnabledChange(true) }
    val label = stringResource(Res.string.cook_mode_voice_control)
    val state =
        stringResource(
            if (enabled) Res.string.cook_mode_voice_listening else Res.string.cook_mode_voice_off,
        )
    FilledIconToggleButton(
        checked = enabled,
        onCheckedChange = { on -> if (on) requestAccess() else onEnabledChange(false) },
        modifier =
            modifier.testTag(CookModeTestTags.VOICE_CONTROL).semantics {
                contentDescription = label
                stateDescription = state
            },
        // Tonal while off; primary, like Next, while listening.
        colors =
            IconButtonDefaults.filledTonalIconToggleButtonColors(
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
    ) {
        Icon(
            imageVector = if (enabled) Icons.Filled.Mic else Icons.Filled.MicOff,
            contentDescription = null,
        )
    }
}
