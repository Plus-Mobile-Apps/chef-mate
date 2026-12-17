package com.plusmobileapps.chefmate.cook.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.plusmobileapps.chefmate.cook.voice.CookVoiceCommand
import com.plusmobileapps.chefmate.cook.voice.CookVoiceCommands

@Composable
internal actual fun isVoiceControlSupported(): Boolean {
    // Previews and screenshot tests show the toggle; there's no recognizer to ask there.
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current
    return remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
}

@Composable
internal actual fun rememberVoiceControlPermissionRequest(onGranted: () -> Unit): () -> Unit {
    if (LocalActivityResultRegistryOwner.current == null) return {}
    val context = LocalContext.current
    val currentOnGranted by rememberUpdatedState(onGranted)
    // Denied: the toggle just stays off.
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) currentOnGranted()
        }
    return remember(context, launcher) {
        {
            if (hasMicrophoneAccess(context)) currentOnGranted()
            else launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

@Composable
internal actual fun ListenForVoiceCommands(
    onCommand: (CookVoiceCommand) -> Unit,
    onAccessLost: () -> Unit,
) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val currentOnCommand by rememberUpdatedState(onCommand)
    val currentOnAccessLost by rememberUpdatedState(onAccessLost)
    // Only while the screen is in front: the microphone closes when the app goes to the background.
    LifecycleResumeEffect(context) {
        if (!hasMicrophoneAccess(context)) {
            currentOnAccessLost()
            return@LifecycleResumeEffect onPauseOrDispose {}
        }
        val listener =
            VoiceCommandListener(
                context = context,
                onCommand = { currentOnCommand(it) },
                onAccessLost = { currentOnAccessLost() },
            )
        listener.start()
        onPauseOrDispose { listener.stop() }
    }
}

private fun hasMicrophoneAccess(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

/**
 * Keeps a [SpeechRecognizer] listening until [stop]: each time it hears a command (in a partial
 * result, so the list moves without waiting for the cook to stop talking) or gives up on an
 * utterance, it starts listening again. Uses the on-device recognizer where there is one.
 */
private class VoiceCommandListener(
    context: Context,
    private val onCommand: (CookVoiceCommand) -> Unit,
    private val onAccessLost: () -> Unit,
) : RecognitionListener {

    private val handler = Handler(Looper.getMainLooper())
    private var stopped = false

    private val recognizer: SpeechRecognizer =
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        ) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }

    private val intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_RESULTS)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }

    fun start() {
        recognizer.setRecognitionListener(this)
        recognizer.startListening(intent)
    }

    fun stop() {
        stopped = true
        handler.removeCallbacksAndMessages(null)
        recognizer.cancel()
        recognizer.destroy()
    }

    /** Ends the current utterance and listens again after [delayMillis]. */
    private fun restart(delayMillis: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed(
            {
                if (!stopped) {
                    recognizer.cancel()
                    recognizer.startListening(intent)
                }
            },
            delayMillis,
        )
    }

    /** Acts on the first command heard; true if there was one. */
    private fun handle(results: Bundle?): Boolean {
        if (stopped) return false
        val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        val command = heard.firstNotNullOfOrNull(CookVoiceCommands::parse) ?: return false
        onCommand(command)
        // Cancel so the final result of the same utterance doesn't act on it a second time.
        recognizer.cancel()
        restart(RESTART_AFTER_COMMAND_MILLIS)
        return true
    }

    override fun onPartialResults(partialResults: Bundle?) {
        handle(partialResults)
    }

    override fun onResults(results: Bundle?) {
        if (!handle(results)) restart(0)
    }

    override fun onError(error: Int) {
        if (stopped) return
        when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                stopped = true
                onAccessLost()
            }
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_SERVER -> restart(RESTART_AFTER_FAILURE_MILLIS)
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> restart(RESTART_WHEN_BUSY_MILLIS)
            // Silence or nothing it understood: just keep listening.
            else -> restart(RESTART_AFTER_SILENCE_MILLIS)
        }
    }

    override fun onReadyForSpeech(params: Bundle?) = Unit

    override fun onBeginningOfSpeech() = Unit

    override fun onRmsChanged(rmsdB: Float) = Unit

    override fun onBufferReceived(buffer: ByteArray?) = Unit

    override fun onEndOfSpeech() = Unit

    override fun onEvent(eventType: Int, params: Bundle?) = Unit

    private companion object {
        const val MAX_RESULTS = 3
        const val RESTART_AFTER_COMMAND_MILLIS = 300L
        const val RESTART_AFTER_SILENCE_MILLIS = 100L
        const val RESTART_WHEN_BUSY_MILLIS = 1_000L
        const val RESTART_AFTER_FAILURE_MILLIS = 3_000L
    }
}
