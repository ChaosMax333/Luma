package de.luma.update

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.luma.BuildConfig
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal enum class Stage { START, IDLE, SEARCH, OFFER, DOWNLOAD, READY, VERIFY, INSTALL }

internal data class UpdateState(
    val repo: String = "",
    val channel: Channel = Channel.STABLE,
    val automatic: Boolean = true,
    val stage: Stage = Stage.START,
    val release: Release? = null,
    val percent: Int = 0,
    val message: String = "",
    val file: File? = null
)

internal class UpdateViewModel @JvmOverloads constructor(
    app: Application, private val source: UpdateSource = GitHub(),
    injectedStore: ApkStore? = null
) : AndroidViewModel(app) {
    private val store by lazy {
        injectedStore ?: ApkStore(app.cacheDir) { file, release -> verifyArchive(app, file, release) }
    }
    private val prefs by lazy { app.getSharedPreferences("github-updates", Context.MODE_PRIVATE) }
    private val mutable = MutableStateFlow(UpdateState())
    val state = mutable.asStateFlow()
    private var work: Job? = null
    private val installed = BuildConfig.VERSION_CODE.toLong()

    init {
        viewModelScope.launch {
            val initial = withContext(Dispatchers.IO) {
                store.clean(installed)
                val repo = BuildConfig.UPDATE_REPO.ifBlank { prefs.getString("repo","").orEmpty() }
                val beta = prefs.getBoolean("beta", false)
                UpdateState(repository(repo).orEmpty(), if (beta) Channel.BETA else Channel.STABLE,
                    prefs.getBoolean("auto", true), Stage.IDLE)
            }
            mutable.value = initial
            if (initial.automatic && initial.repo.isNotEmpty()) check()
        }
    }

    fun configure(repo: String = state.value.repo, channel: Channel = state.value.channel,
                  automatic: Boolean = state.value.automatic) {
        if (state.value.stage !in listOf(Stage.IDLE, Stage.SEARCH)) return
        if (repo.isNotEmpty() && repository(repo) != repo) return
        if (BuildConfig.UPDATE_REPO.isNotEmpty() && repo != BuildConfig.UPDATE_REPO) return
        work?.cancel()
        prefs.edit().putString("repo",repo).putBoolean("beta",channel == Channel.BETA)
            .putBoolean("auto",automatic).apply()
        mutable.value = UpdateState(repo,channel,automatic,Stage.IDLE)
    }

    fun check() {
        val current = state.value
        if (current.stage != Stage.IDLE || current.repo.isEmpty()) return
        mutable.value = current.copy(stage=Stage.SEARCH, message="")
        work = viewModelScope.launch {
            try {
                val found = withContext(Dispatchers.IO) { source.find(current.repo,current.channel,installed) }
                mutable.value = if (found != null) current.copy(stage=Stage.OFFER,release=found,message="")
                    else current.copy(message="Kein neueres Update für diesen Kanal verfügbar.")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                ensureActive()
                mutable.value = current.copy(message=when (e) {
                    is UpdateFailure -> e.detail
                    is IOException -> "GitHub ist nicht erreichbar. Du kannst offline weiterlernen."
                    else -> "Die Release-Daten konnten nicht gelesen werden."
                })
            }
        }
    }

    fun dismiss() {
        work?.cancel()
        mutable.update { it.copy(stage=Stage.IDLE, release=null, percent=0, message="", file=null) }
    }

    fun download() {
        val current = state.value
        val release = current.release ?: return
        if (current.stage != Stage.OFFER) return
        mutable.value = current.copy(stage=Stage.DOWNLOAD, percent=0, message="")
        work = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val request = coroutineContext.job
                    store.fetch(source, current.repo, release) { value ->
                        mutable.update { if (request.isActive && it.stage == Stage.DOWNLOAD) it.copy(percent=value) else it }
                    }
                }
                mutable.value = current.copy(stage=Stage.READY, message="")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                ensureActive()
                mutable.value = current.copy(message=(e as? UpdateFailure)?.detail
                    ?: "Download oder Prüfung fehlgeschlagen. Prüfe Verbindung und Speicherplatz.")
            }
        }
    }

    fun install() {
        val current = state.value
        val release = current.release ?: return
        if (current.stage != Stage.READY) return
        mutable.value = current.copy(stage=Stage.VERIFY, message="")
        work = viewModelScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) { store.verifiedFile(release) }
                mutable.value = current.copy(stage=Stage.INSTALL, file=apk, message="")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                ensureActive()
                mutable.value = current.copy(stage=Stage.OFFER, message=(e as? UpdateFailure)?.detail
                    ?: "APK konnte nicht bestätigt werden. Lade sie erneut herunter.")
            }
        }
    }

    fun installerFailed() {
        mutable.update { it.copy(stage=Stage.READY, file=null,
            message="Android konnte die Installation nicht öffnen. Prüfe die Installationsfreigabe.") }
    }
}
