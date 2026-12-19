package de.luma.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import de.luma.domain.Catalog
import de.luma.domain.frames
import de.luma.domain.spokenForm
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.math.abs

private const val MODEL = "vosk-model-small-en-us-0.15"
private const val RATE = 16_000
private val extraction = Mutex()

/** Install the bundled files once. An interrupted extraction never looks like a complete model. */
private suspend fun modelPath(context: Context): String = extraction.withLock {
    val directory = File(context.noBackupFilesDir, MODEL)
    if (!directory.exists()) {
        val temp = File(context.noBackupFilesDir, "$MODEL.tmp")
        temp.deleteRecursively()
        check(temp.mkdirs())
        ZipInputStream(context.assets.open("$MODEL.zip").buffered()).use { zip ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val output = File(temp, entry.name.removePrefix("$MODEL/"))
                check(output.canonicalPath.startsWith(temp.canonicalPath + File.separator))
                output.parentFile?.mkdirs()
                output.outputStream().use { zip.copyTo(it, 65536) }
            }
        }
        check(File(temp, "am/final.mdl").isFile && temp.renameTo(directory))
    }
    directory.absolutePath
}

// A dialogue uses all branches of its scenario, ordinary practice the complete course.
private fun grammar(catalog: Catalog, replies: List<String>?): String {
    val phrases = buildSet {
        add("[unk]")
        if (replies != null) {
            addAll(replies)
        } else for (lesson in catalog.lessons.filter { catalog.courseFor(it) == "de-en" }) {
            val frames = catalog.frames(lesson, Int.MAX_VALUE)
            for (word in catalog.wordsFor(lesson.id)) {
                add(word.target.spokenForm())
                frames.forEach { add(it.targetFor(word).spokenForm()) }
            }
        }
    }
    return JSONArray(phrases).toString()
}

/** Keep the recognizer ranking. Never promote a lower alternative over an unknown or negated first result. */
internal fun hypotheses(json: String): List<String> {
    val result = JSONObject(json)
    val options = result.optJSONArray("alternatives")
    val texts = if (options == null) listOf(result.optString("text"))
        else List(minOf(3, options.length())) { options.optJSONObject(it)?.optString("text").orEmpty() }
    val trimmed = texts.map { it.trim() }
    if (trimmed.firstOrNull().isNullOrEmpty() || "[unk]" in trimmed.first()) return emptyList()
    return trimmed.filter { it.isNotBlank() && "[unk]" !in it }.distinct()
}

class OfflineRecognition(
    private val context: Context,
    private val catalog: Catalog,
    private val replies: List<String>? = null,
    private val openVocabulary: Boolean = false
) {
    /** Open and release the native resources off the UI thread, including on cancellation. */
    internal suspend fun decode(feed: suspend (Recognizer) -> Unit) = decodeAlternatives(feed).firstOrNull().orEmpty()

    internal suspend fun decodeAlternatives(feed: suspend (Recognizer) -> Unit): List<String> = withContext(Dispatchers.IO) {
        LibVosk.setLogLevel(LogLevel.WARNINGS)
        Model(modelPath(context)).use { model ->
            ensureActive()
            val decoder = if (openVocabulary) Recognizer(model, RATE.toFloat())
                else Recognizer(model, RATE.toFloat(), grammar(catalog, replies))
            decoder.use { recognizer ->
                if (replies != null) recognizer.setMaxAlternatives(3)
                feed(recognizer)
                hypotheses(recognizer.finalResult)
            }
        }
    }

    /** Short blocking reads bound cancellation latency. No audio files are created. */
    suspend fun listen(finished: () -> Boolean, onLevel: (Float) -> Unit): List<String> = decodeAlternatives { recognizer ->
        currentCoroutineContext().ensureActive()
        check(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minimum = AudioRecord.getMinBufferSize(RATE, channel, encoding)
        check(minimum > 0)
        val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, channel, encoding,
            maxOf(minimum, RATE * 2))
        try {
            currentCoroutineContext().ensureActive()
            check(mic.state == AudioRecord.STATE_INITIALIZED)
            mic.startRecording()
            check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            onLevel(0f)
            val chunk = ShortArray(RATE / 15)
            var samples = 0
            while (!finished() && samples < RATE * 8) {
                currentCoroutineContext().ensureActive()
                val count = mic.read(chunk, 0, chunk.size)
                check(count > 0)
                samples += count
                var peak = 0
                for (i in 0 until count) peak = maxOf(peak, abs(chunk[i].toInt()))
                onLevel((peak / 6500f).coerceAtMost(1f))
                if (recognizer.acceptWaveForm(chunk, count)) break
            }
        } finally {
            mic.release()
        }
    }
}
