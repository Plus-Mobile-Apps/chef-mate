package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.runtime.Composable
import com.plusmobileapps.chefmate.cook.voice.CookVoiceCommand

// iOS cook mode is native SwiftUI, which listens with SFSpeechRecognizer itself.
@Composable internal actual fun isVoiceControlSupported(): Boolean = false

@Composable
internal actual fun rememberVoiceControlPermissionRequest(onGranted: () -> Unit): () -> Unit = {}

@Composable
internal actual fun ListenForVoiceCommands(
    onCommand: (CookVoiceCommand) -> Unit,
    onAccessLost: () -> Unit,
) = Unit
