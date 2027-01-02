package com.reelweft.ui.components

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private enum class VoiceDialogPhase { Listening, Error }

/**
 * In-app Material You voice-search sheet. Uses Android's SpeechRecognizer
 * directly so no system/Google microphone activity is launched; the dialog
 * itself shows large animated vertical waves while listening, with partial
 * transcript, retry and cancel controls.
 */
@Composable
fun VoiceSearchDialog(
    onDismiss: () -> Unit,
    onResult: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var attempt by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(VoiceDialogPhase.Listening) }
    var partial by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val available = remember { SpeechRecognizer.isRecognitionAvailable(context) }

    DisposableEffect(context, attempt, available) {
        if (!available) {
            phase = VoiceDialogPhase.Error
            errorText = "Voice search isn't available on this device."
            onDispose { }
        } else {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            val listener = object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onError(error: Int) {
                    phase = VoiceDialogPhase.Error
                    errorText = speechErrorMessage(error)
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (text.isNotBlank()) {
                        onResult(text)
                    } else {
                        phase = VoiceDialogPhase.Error
                        errorText = "Didn't catch that. Try again."
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (text.isNotBlank()) partial = text
                }
            }
            phase = VoiceDialogPhase.Listening
            errorText = null
            partial = ""
            recognizer.setRecognitionListener(listener)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Search Reelweft")
            }
            val started = runCatching { recognizer.startListening(intent) }.isSuccess
            if (!started) {
                phase = VoiceDialogPhase.Error
                errorText = "Couldn't start voice search. Try again."
            }
            onDispose {
                runCatching { recognizer.cancel() }
                runCatching { recognizer.destroy() }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = colors.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = if (LocalConfiguration.current.screenHeightDp < 480) 18.dp else 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .background(colors.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    MaterialYouWaveform(
                        modifier = Modifier.size(width = 64.dp, height = 52.dp),
                        color = if (phase == VoiceDialogPhase.Error) {
                            colors.onPrimaryContainer.copy(alpha = 0.72f)
                        } else {
                            colors.onPrimaryContainer
                        },
                        barCount = 7,
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = if (phase == VoiceDialogPhase.Listening) "Listening…" else "Voice search",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                val subtitle = when {
                    phase == VoiceDialogPhase.Error -> errorText ?: "Try again."
                    partial.isNotBlank() -> partial
                    else -> "Say a movie or series name"
                }
                Text(
                    text = subtitle,
                    color = if (phase == VoiceDialogPhase.Error) colors.error else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FocusTextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    if (phase == VoiceDialogPhase.Error) {
                        FocusFilledTonalButton(onClick = { attempt += 1 }) {
                            Text("Try again")
                        }
                    }
                }
            }
        }
    }
}

private fun speechErrorMessage(code: Int): String = when (code) {
    SpeechRecognizer.ERROR_AUDIO -> "Microphone error. Try again."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error while listening. Try again."
    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try again."
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice search is busy. Try again."
    SpeechRecognizer.ERROR_SERVER -> "Speech service error. Try again."
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Try again."
    else -> "Couldn't hear that. Try again."
}
