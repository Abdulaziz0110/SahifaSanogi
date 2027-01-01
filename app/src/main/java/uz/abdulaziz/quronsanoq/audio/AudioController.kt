package uz.abdulaziz.quronsanoq.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.PowerManager
import androidx.core.content.ContextCompat
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import uz.abdulaziz.quronsanoq.data.SettingsStore
import uz.abdulaziz.quronsanoq.data.mushaf.QuranDb
import uz.abdulaziz.quronsanoq.engine.AudioPlan
import uz.abdulaziz.quronsanoq.engine.AudioStep
import uz.abdulaziz.quronsanoq.engine.AyahRef
import uz.abdulaziz.quronsanoq.engine.Reciter

enum class AudioStatus { IDLE, LOADING, PLAYING, PAUSED, ERROR }

data class AudioState(
    val status: AudioStatus = AudioStatus.IDLE,
    val ayahId: Int = 0,
    val surah: Int = 0,
    val ayah: Int = 0,
    val step: Int = 0,
    val total: Int = 0,
    val round: Int = 1,
    val rangeRepeat: Int = 1,
    val repeat: Int = 1,
    val ayahRepeat: Int = 1,
    val reciterId: String = "",
    val offline: Boolean = false
) {
    val active: Boolean get() = status == AudioStatus.LOADING || status == AudioStatus.PLAYING || status == AudioStatus.PAUSED
}

/**
 * Qorilar tilovati: everyayah.com dan oyatma-oyat mp3. Bir marta yuklangan fayl ichki xotirada qoladi,
 * keyingi safar internetsiz ishlaydi. Oyat va oraliqni takrorlash hofizlar uchun.
 */
class AudioController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val settings: SettingsStore,
    private val quran: QuranDb
) {
    private val _state = MutableStateFlow(AudioState())
    val state: StateFlow<AudioState> = _state.asStateFlow()

    private var plan: List<AudioStep> = emptyList()
    private var reciter: Reciter = AudioPlan.reciter(null)
    private var player: MediaPlayer? = null
    private var stepJob: Job? = null
    private val mutex = Mutex()
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var focusRequest: AudioFocusRequest? = null

    private val cacheRoot: File get() = File(context.filesDir, "audio")

    fun cacheSize(): Long = cacheRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun clearCache() {
        stop()
        cacheRoot.deleteRecursively()
    }

    /** Oyatdan boshlab sura oxirigacha. */
    fun playFrom(ayahId: Int) {
        scope.launch {
            val a = quran.ayah(ayahId) ?: return@launch
            val s = quran.surah(a.surah) ?: return@launch
            val last = quran.ayah(a.surah, s.ayahCount) ?: return@launch
            playRange(a.id, last.id)
        }
    }

    /** Bitta oyatni takrorlash (yodlash uchun). */
    fun repeatAyah(ayahId: Int, times: Int) {
        val s = settings.current
        playRange(ayahId, ayahId, times.coerceIn(1, 20), s.rangeRepeat.coerceAtLeast(1))
    }

    fun playRange(fromId: Int, toId: Int, ayahRepeat: Int? = null, rangeRepeat: Int? = null) {
        scope.launch {
            val s = settings.current
            val ar = ayahRepeat ?: s.ayahRepeat
            val rr = rangeRepeat ?: s.rangeRepeat
            val ayahs = quran.ayahRange(minOf(fromId, toId), maxOf(fromId, toId))
            if (ayahs.isEmpty()) return@launch
            mutex.withLock {
                releasePlayer()
                reciter = AudioPlan.reciter(s.reciterId)
                plan = AudioPlan.build(ayahs.map { AyahRef(it.id, it.surah, it.ayah) }, ar, rr)
                _state.value = AudioState(
                    status = AudioStatus.LOADING, total = plan.size, ayahRepeat = ar, rangeRepeat = rr, reciterId = reciter.id
                )
            }
            startService()
            playStep(0)
        }
    }

    fun toggle() {
        when (_state.value.status) {
            AudioStatus.PLAYING -> pause()
            AudioStatus.PAUSED -> resume()
            AudioStatus.ERROR -> playStep(_state.value.step)
            else -> Unit
        }
    }

    fun pause() {
        player?.let { if (it.isPlaying) it.pause() }
        _state.update { if (it.status == AudioStatus.PLAYING || it.status == AudioStatus.LOADING) it.copy(status = AudioStatus.PAUSED) else it }
    }

    fun resume() {
        val p = player
        if (p == null) {
            playStep(_state.value.step)
            return
        }
        if (!requestFocus()) return
        p.start()
        _state.update { it.copy(status = AudioStatus.PLAYING) }
    }

    fun next() {
        val cur = _state.value.step
        val nextIndex = (cur + 1 until plan.size).firstOrNull { plan[it].ayahId != plan[cur].ayahId || plan[it].round != plan[cur].round } ?: plan.size
        if (nextIndex >= plan.size) stop() else playStep(nextIndex)
    }

    fun previous() {
        val cur = _state.value.step
        val curAyah = plan.getOrNull(cur)?.ayahId ?: return
        val start = (cur downTo 0).firstOrNull { plan[it].ayahId != curAyah }?.let { i ->
            val prevAyah = plan[i].ayahId
            (i downTo 0).lastOrNull { plan[it].ayahId == prevAyah && (it == 0 || plan[it - 1].ayahId != prevAyah) } ?: i
        } ?: 0
        playStep(start)
    }

    fun stop() {
        stepJob?.cancel()
        releasePlayer()
        abandonFocus()
        plan = emptyList()
        _state.value = AudioState()
    }

    private fun playStep(index: Int) {
        stepJob?.cancel()
        stepJob = scope.launch {
            val step = plan.getOrNull(index)
            if (step == null) {
                stop()
                return@launch
            }
            _state.update {
                it.copy(
                    status = AudioStatus.LOADING, step = index, ayahId = step.ayahId, surah = step.surah,
                    ayah = if (step.basmala) 0 else step.ayah, round = step.round, repeat = step.repeat, offline = false
                )
            }
            val file = try {
                ensureFile(step)
            } catch (e: IOException) {
                _state.update { it.copy(status = AudioStatus.ERROR, offline = true) }
                return@launch
            }
            prefetch(index + 1)
            withContext(Dispatchers.Main) { startPlayer(file, index) }
        }
    }

    private fun fileFor(step: AudioStep): File {
        val s = if (step.basmala) 1 else step.surah
        val a = if (step.basmala) 1 else step.ayah
        return File(File(cacheRoot, reciter.id), AudioPlan.fileName(reciter, s, a))
    }

    private suspend fun ensureFile(step: AudioStep): File = withContext(Dispatchers.IO) {
        val f = fileFor(step)
        if (f.exists() && f.length() > 0) return@withContext f
        val s = if (step.basmala) 1 else step.surah
        val a = if (step.basmala) 1 else step.ayah
        download(AudioPlan.url(reciter, s, a), f)
        f
    }

    private fun download(url: String, target: File) {
        target.parentFile?.mkdirs()
        val tmp = File(target.path + ".part")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SahifaSanogi")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it, 32 * 1024) } }
            if (tmp.length() < 512 || !tmp.renameTo(target)) {
                tmp.delete()
                throw IOException("fayl buzilgan")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun prefetch(from: Int) {
        val steps = (from until minOf(plan.size, from + 4)).mapNotNull { plan.getOrNull(it) }.distinctBy { fileFor(it).path }
        if (steps.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            for (s in steps) {
                try {
                    ensureFile(s)
                } catch (e: IOException) {
                    return@launch
                }
            }
        }
    }

    private fun startPlayer(file: File, index: Int) {
        if (!requestFocus()) {
            _state.update { it.copy(status = AudioStatus.PAUSED) }
            return
        }
        val p = player ?: MediaPlayer().also { mp ->
            mp.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            player = mp
        }
        try {
            p.reset()
            p.setDataSource(file.path)
            p.setOnCompletionListener { onCompleted(index) }
            p.setOnErrorListener { _, _, _ ->
                file.delete()
                _state.update { it.copy(status = AudioStatus.ERROR) }
                true
            }
            p.setOnPreparedListener {
                if (_state.value.status == AudioStatus.PAUSED) return@setOnPreparedListener
                it.start()
                _state.update { s -> s.copy(status = AudioStatus.PLAYING) }
            }
            p.prepareAsync()
        } catch (e: IOException) {
            file.delete()
            _state.update { it.copy(status = AudioStatus.ERROR) }
        } catch (e: IllegalStateException) {
            releasePlayer()
            _state.update { it.copy(status = AudioStatus.ERROR) }
        }
    }

    private fun onCompleted(index: Int) {
        if (index + 1 >= plan.size) stop() else playStep(index + 1)
    }

    private fun releasePlayer() {
        player?.let {
            try {
                it.reset()
                it.release()
            } catch (e: IllegalStateException) {
                // allaqachon bo'shatilgan
            }
        }
        player = null
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            else -> Unit
        }
    }

    private fun requestFocus(): Boolean {
        val am = audioManager ?: return true
        val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener(focusListener)
            .build()
            .also { focusRequest = it }
        return am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonFocus() {
        val am = audioManager ?: return
        focusRequest?.let { am.abandonAudioFocusRequest(it) }
    }

    private fun startService() {
        val intent = Intent(context, AudioService::class.java)
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (e: IllegalStateException) {
            // Fonda bo'lsak xizmat ishga tushmaydi — tilovat baribir ilova ochiq paytda davom etadi.
        } catch (e: SecurityException) {
            // Ruxsat olib qo'yilgan bo'lsa ham tilovat to'xtamaydi.
        }
    }
}
