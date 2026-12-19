package de.luma.audio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.*
import androidx.annotation.RequiresApi
import kotlinx.coroutines.*

/** Only Android's dedicated on-device service. Never launch a recognizer activity or download a model. */
@RequiresApi(31)
object DeviceRecognition {
    private fun request(locale: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE,locale)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,4)

    @RequiresApi(33)
    suspend fun installed(context: Context, recognizer: SpeechRecognizer, locale: String): Boolean {
        val supported = CompletableDeferred<Boolean>()
        recognizer.checkRecognitionSupport(request(locale),context.mainExecutor,object : RecognitionSupportCallback {
            override fun onSupportResult(support: RecognitionSupport) {
                supported.complete(support.installedOnDeviceLanguages.any { it.equals(locale,true) })
            }
            override fun onError(error: Int) { supported.complete(false) }
        })
        return withTimeoutOrNull(4000) { supported.await() } ?: false
    }

    suspend fun listen(context: Context, locale: String, finished: () -> Boolean, level: (Float) -> Unit): List<String> =
        withContext(Dispatchers.Main.immediate) {
            check(SpeechRecognizer.isOnDeviceRecognitionAvailable(context))
            val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            val result = CompletableDeferred<List<String>>()
            try {
                if (Build.VERSION.SDK_INT >= 33) check(installed(context,recognizer,locale))
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = level(0f)
                    override fun onRmsChanged(rmsdB: Float) = level((rmsdB/12f).coerceIn(0f,1f))
                    override fun onResults(results: Bundle?) {
                        result.complete(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            .orEmpty().filter { it.isNotBlank() }.distinct())
                    }
                    override fun onError(error: Int) {
                        if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                            result.complete(emptyList())
                        else result.completeExceptionally(IllegalStateException("On-device speech error $error"))
                    }
                    override fun onBeginningOfSpeech() = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                recognizer.startListening(request(locale))
                withTimeoutOrNull(20000) {
                    while (!finished() && !result.isCompleted) delay(100)
                    if (!result.isCompleted) recognizer.stopListening()
                    result.await()
                } ?: error("Speech timeout")
            } finally {
                result.cancel()
                recognizer.destroy()
            }
        }
}
