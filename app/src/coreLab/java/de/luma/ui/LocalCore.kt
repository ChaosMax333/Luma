package de.luma.ui

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import de.luma.core.GrammarClient
import de.luma.core.GrammarPackManager
import de.luma.domain.Kind
import de.luma.grammar.Category
import de.luma.studio.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume
import java.io.IOException

/** One serialized connection per foreground UI. No request or result cache. */
internal class LocalCoreProvider(context: Context) : GrammarCheckProvider, AutoCloseable {
    private val client = GrammarClient(context, 120_000L)
    private val access = Mutex()
    private fun tag(language: String) = if (language == "en") "en-US" else "fr"

    private suspend fun request(language: String, text: String, exercise: Boolean = false): String {
        try {
            return suspendCancellableCoroutine<String?> { continuation ->
                client.check(tag(language),text) { continuation.resume(it) }
            } ?: throw IOException("Offline check unavailable")
        } catch (cancelled: CancellationException) {
            if (exercise) client.skipAnswer() else client.cancel()
            throw cancelled
        }
    }

    suspend fun prepare(language: String) = withContext(Dispatchers.Main.immediate) {
        access.withLock {
            if (!client.isReady(tag(language))) {
                // Exercise lazy spelling/grammar initialization using a fixed, non-user sentence.
                request(language, if (language == "en") "Hello." else "Bonjour.")
            }
        }
        Unit
    }

    override suspend fun check(language: String,text: String) = runCheck(language, text, false)

    suspend fun checkAnswer(language: String, text: String) = runCheck(language, text, true)

    private suspend fun runCheck(language: String,text: String, exercise: Boolean): GrammarCheckResult {
        validateInput(language,text)
        val response = withContext(Dispatchers.Main.immediate) {
            access.withLock { request(language,text,exercise) }
        }
        return withContext(Dispatchers.Default) {
            decodeMatches(language,text,response).copy(source="Grammar Core offline")
        }
    }

    override fun close() = client.close()
}

private class StudioSession(context: Context) {
    val packs = GrammarPackManager(context)
    val provider = LocalCoreProvider(context)
    var installed by mutableStateOf<Set<String>?>(null)
    var changing by mutableStateOf(false)

    suspend fun refresh() {
        installed = withContext(Dispatchers.IO) { packs.available().filterTo(mutableSetOf(), packs::installed) }
    }
}

private val LocalSession = staticCompositionLocalOf<StudioSession?> { null }

@Composable
internal fun WithLocalCore(s: LearningState, content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val session = remember(context) { StudioSession(context) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val foreground = lifecycle.isAtLeast(Lifecycle.State.STARTED)
    val language = s.course.target
    DisposableEffect(session, foreground, language) {
        onDispose { session.provider.close() }
    }
    LaunchedEffect(session) { session.refresh() }
    val practice = when (s.page) {
        Page.PRACTICE -> s.session?.queue?.any { !it.reverse &&
            (it.kind == Kind.SENTENCE || it.kind == Kind.WORD || it.kind == Kind.LISTEN) } == true
        Page.COURSE_RUN -> s.ger?.active?.let { !it.mode.test && it.cards.any { card -> card.question.choices == null } } == true
        Page.EXAM -> s.grammar.active?.training == true
        else -> false
    }
    if (foreground && practice) PrepareCore(session, language)
    CompositionLocalProvider(LocalSession provides if (foreground) session else null, content = content)
}

@Composable
private fun PrepareCore(session: StudioSession, language: String) {
    val enabled = !session.changing && session.installed?.contains(language) == true
    LaunchedEffect(session, language, enabled) {
        if (enabled) {
            try { session.provider.prepare(language) }
            catch (_: IOException) { /* The next explicit request can retry. */ }
        }
    }
}

@Composable
internal fun rememberLocalCore(language: String, manage: Boolean): LocalCoreProvider? {
    val session = LocalSession.current ?: return null
    val scope = rememberCoroutineScope()
    val installed = session.installed?.contains(language) == true
    var failed by remember(language) { mutableStateOf(false) }
    if (manage) {
        PrepareCore(session, language)
        TextButton(enabled=session.installed != null && !session.changing,onClick={
            session.changing = true
            failed = false
            session.provider.close()
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        if (installed) session.packs.remove(language) else session.packs.installBundled(language)
                    }
                } catch (_: IOException) { failed = true }
                finally {
                    withContext(NonCancellable) {
                        try { session.refresh() } finally { session.changing = false }
                    }
                }
            }
        }) { Text(if (installed) "Offline-Paket entfernen" else "Grammar Core offline installieren") }
        if (failed) Hint("Sprachpaket konnte nicht geändert werden.")
    }
    return session.provider.takeIf { installed && !session.changing }
}

/** Advisory only. Leaving the question disposes the job and its draft. */
@Composable
internal fun AnswerHint(language: String, text: String, word: Boolean = false) {
    if (text.isBlank() || text.length > TEXT_LIMIT) return
    val provider = rememberLocalCore(language, false) ?: return
    key(language, text, provider, word) {
        var hint by remember { mutableStateOf<GrammarIssue?>(null) }
        LaunchedEffect(Unit) {
            try {
                hint = provider.checkAnswer(language, text).issues.firstOrNull {
                    !it.optional && (!word || (it.category == Category.SPELLING &&
                        it.externalId?.contains("UPPERCASE") != true))
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Optional feedback never blocks the exercise. */ }
        }
        hint?.let { issue ->
            val suggestion = issue.corrections.firstOrNull()?.replacement
            val change = if (!suggestion.isNullOrBlank()) " · „" +
                text.substring(issue.start, issue.end) + "“ → „" + suggestion + "“" else ""
            Hint("Sprachcheck · " + issue.category.label + change)
            Hint(issue.explanation)
        }
    }
}
