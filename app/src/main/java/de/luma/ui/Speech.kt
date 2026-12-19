package de.luma.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

/** Never select a voice that depends on a server. */
class Speech(context: Context, private val language: String, private val fx: Effects) {
    var ready by mutableStateOf(false)
        private set
    var completed by mutableIntStateOf(0)
        private set
    private var engine: TextToSpeech? = null
    private val main = Handler(Looper.getMainLooper())

    init {
        engine = runCatching {
            TextToSpeech(context.applicationContext) { status ->
                main.post { if (status == TextToSpeech.SUCCESS) setup() }
            }
        }.getOrNull()
    }

    private fun setup() {
        val tts = engine ?: return
        ready = runCatching {
            val locale = de.luma.course.Packs.all.firstOrNull { it.target == language }?.locale ?: language
            val region = java.util.Locale.forLanguageTag(locale).country
            val voice = tts.voices.orEmpty().filter {
                it.locale.language == language && (region.isEmpty() || it.locale.country == region) && !it.isNetworkConnectionRequired &&
                    "notInstalled" !in it.features.orEmpty()
            }.maxByOrNull { it.quality } ?: return
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) { main.post { completed++ } }
                @Deprecated("Required by Android")
                override fun onError(id: String?) { main.post { ready = false } }
                override fun onError(id: String?, code: Int) { main.post { ready = false } }
            })
            tts.setVoice(voice) == TextToSpeech.SUCCESS && tts.voice?.let {
                it.locale == voice.locale && !it.isNetworkConnectionRequired && "notInstalled" !in it.features.orEmpty()
            } == true
        }.getOrDefault(false)
    }

    fun speak(text: String, rate: Float = 1f) {
        if (!ready) return
        fx.afterFeedback {
            ready = runCatching {
                engine?.setSpeechRate(rate.coerceIn(.65f, 1.3f))
                engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word") == TextToSpeech.SUCCESS
            }.getOrDefault(false)
        }
    }

    fun stop() {
        fx.cancelSpeech()
        engine?.stop()
    }

    fun close() {
        stop()
        engine?.shutdown()
        engine = null
    }
}

@Composable
fun rememberSpeech(language: String, enabled: Boolean, fx: Effects): Speech? {
    val context = LocalContext.current
    val speech = remember(language, enabled, fx) { if (enabled) Speech(context, language, fx) else null }
    DisposableEffect(speech) { onDispose { speech?.close() } }
    return speech
}
