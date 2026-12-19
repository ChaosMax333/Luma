package de.luma.ui

import android.media.*
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import de.luma.BuildConfig
import de.luma.R
import de.luma.domain.*

data class Feedback(val id: String, val cues: List<Cue>)

/** One main-thread queue for feedback and the next utterance. SoundPool has no end callback. */
class Effects(private val view: View) {
    private val context = view.context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val gate = CueGate()
    private val loaded = mutableSetOf<Int>()
    private val failed = mutableSetOf<Int>()
    private data class Note(val cue: Cue, val gain: Float,val id: String)
    private var currentId: String? = null
    fun skipShow(id: String) {
        queue.removeAll { it.id == id }
        if (queue.isEmpty()) handler.removeCallbacks(timeout)
        if (currentId == id) {
            handler.removeCallbacksAndMessages(null)
            if (!released && stream != 0) pool.stop(stream)
            stream = 0
            currentId = null
            advance()
        }
    }
    private val queue = ArrayDeque<Note>()
    private var released = false
    private var stream = 0
    private var deferredSpeech: (() -> Unit)? = null
    private val pool = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val samples: Map<Cue, Int>
    private val timeout = Runnable {
        if (stream == 0 && queue.isNotEmpty()) {
            Log.w(TAG, "Load timeout for ${queue.removeFirst().cue}")
            advance()
        }
    }

    init {
        pool.setOnLoadCompleteListener { _, id, status ->
            if (!released) {
                if (status == 0) loaded.add(id) else {
                    failed.add(id)
                    Log.w(TAG, "Sample $id failed to load, status=$status")
                }
                advance()
            }
        }
        samples = mapOf(Cue.RIGHT to R.raw.cue_right, Cue.WRONG to R.raw.cue_wrong,
            Cue.COMPLETE to R.raw.cue_complete, Cue.LEVEL to R.raw.cue_level,
            Cue.BADGE to R.raw.cue_badge, Cue.COMBO to R.raw.cue_combo,
            Cue.QUEST to R.raw.cue_quest, Cue.EXPLORER to R.raw.cue_explorer,
            Cue.ADVENTURER to R.raw.cue_adventurer, Cue.SCHOLAR to R.raw.cue_scholar,
            Cue.MASTER to R.raw.cue_master, Cue.LEGEND to R.raw.cue_legend).mapValues { pool.load(context, it.value, 1) }
    }

    fun afterFeedback(action: () -> Unit) {
        if (released) return
        if (stream == 0 && queue.isEmpty()) action() else deferredSpeech = action
    }

    fun cancelSpeech() { deferredSpeech = null }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        queue.clear()
        cancelSpeech()
        currentId = null
        if (!released && stream != 0) pool.stop(stream)
        stream = 0
    }

    fun play(event: Feedback, settings: FocusSettings, speech: Speech?, preview: Boolean = false) {
        if (released || !gate.accept(event.id)) return
        val first = event.cues.firstOrNull() ?: return
        if (!preview && ((first == Cue.RIGHT && settings.vibrateRight) ||
                    (first == Cue.WRONG && settings.vibrateWrong))) {
            view.performHapticFeedback(if (Build.VERSION.SDK_INT < 30) HapticFeedbackConstants.KEYBOARD_TAP
                else if (first == Cue.RIGHT) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT)
        }
        val gain = settings.volume.coerceIn(0, 100) / 100f
        if ((!preview && !settings.sounds) || gain == 0f) return
        val cues = event.cues.filter { preview || it != Cue.BADGE || settings.badgeSound }
        if (cues.isEmpty()) return
        // A fresh answer takes priority. Completion and achievement cues follow the answer.
        if (preview || first == Cue.RIGHT || first == Cue.WRONG) stop()
        if (stream == 0 && queue.isEmpty()) speech?.stop()
        cues.forEach { queue.addLast(Note(it, gain,event.id)) }
        advance()
    }

    private fun advance() {
        if (released || stream != 0) return
        handler.removeCallbacks(timeout)
        while (queue.isNotEmpty()) {
            val note = queue.first()
            val sample = samples.getValue(note.cue)
            if (sample == 0 || sample in failed) {
                queue.removeFirst()
                Log.w(TAG, "Unavailable sample ${note.cue}")
                continue
            }
            if (sample !in loaded) {
                handler.postDelayed(timeout, 1500)
                return
            }
            queue.removeFirst()
            // Android applies the media volume and the current output route. Never alter them.
            stream = pool.play(sample, note.gain, note.gain, 1, 0, 1f)
            if (stream == 0) {
                Log.w(TAG, "SoundPool refused ${note.cue}")
                continue
            }
            currentId = note.id
            if (BuildConfig.DEBUG) Log.d(TAG, "Playing ${note.cue} stream=$stream gain=${note.gain}")
            val duration = when (note.cue) {
                Cue.RIGHT -> 440L
                Cue.WRONG -> 420L
                Cue.COMPLETE -> 430L
                Cue.COMBO -> 330L
                Cue.QUEST -> 480L
                Cue.LEVEL, Cue.BADGE -> 525L
                Cue.EXPLORER, Cue.ADVENTURER, Cue.SCHOLAR, Cue.MASTER, Cue.LEGEND -> 1650L
            }
            handler.postDelayed({
                pool.stop(stream)
                currentId = null
                stream = 0
                advance()
            }, duration + 35L)
            return
        }
        val next = deferredSpeech
        deferredSpeech = null
        next?.invoke()
    }

    fun release() {
        stop()
        released = true
        pool.setOnLoadCompleteListener(null)
        pool.release()
    }

    private companion object { const val TAG = "LumaAudio" }
}
