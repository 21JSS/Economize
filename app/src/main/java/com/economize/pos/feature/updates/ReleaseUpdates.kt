package com.economize.pos.feature.updates

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.economize.pos.BuildConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.URL
import javax.inject.Inject
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val RELEASES = "https://github.com/21JSS/Economize/releases"
internal const val DAY = 86_400_000L
internal fun recent(timestamp: Long?, now: Long) = timestamp != null && now - timestamp in 0 until DAY

@Serializable
data class ReleaseInfo(val versionCode: Int, val versionName: String) {
    init {
        require(versionCode > 0 && versionName.length in 1..32 && versionName.matches(Regex("""\d+(\.\d+)*""")))
    }
    val downloadUrl get() = "$RELEASES/download/v$versionName/Economize.apk"
}

private val Context.updateStore by preferencesDataStore("release_updates")
private val checkedAt = longPreferencesKey("checked_at")
private val dismissedAt = longPreferencesKey("dismissed_at")
private val dismissedCode = intPreferencesKey("dismissed_code")
private val available = stringPreferencesKey("available")
private val json = Json { ignoreUnknownKeys = true }

class UpdateRepository internal constructor(
    private val store: androidx.datastore.core.DataStore<Preferences>,
    private val fetch: () -> ReleaseInfo,
    private val clock: () -> Long,
) {
    @Inject constructor(@ApplicationContext context: Context) :
        this(context.updateStore, ::fetchRelease, System::currentTimeMillis)

    suspend fun check(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val now = clock()
        val prefs = store.data.first()
        val cached = prefs[available]?.let { json.decodeFromString<ReleaseInfo>(it) }
        val latest = if (recent(prefs[checkedAt], now)) cached else {
            store.edit { it[checkedAt] = now }
            val remote = try { fetch() } catch (_: IOException) { return@withContext eligible(cached, prefs, now) }
            store.edit { it[available] = json.encodeToString(remote) }
            remote
        }
        eligible(latest, prefs, now)
    }

    private fun eligible(release: ReleaseInfo?, prefs: Preferences, now: Long) = release?.takeIf {
        it.versionCode > BuildConfig.VERSION_CODE &&
            !(prefs[dismissedCode] == it.versionCode && recent(prefs[dismissedAt], now))
    }

    suspend fun postpone(code: Int) {
        store.edit { it[dismissedCode] = code; it[dismissedAt] = clock() }
    }
}

private fun fetchRelease(): ReleaseInfo {
    val connection = URL("$RELEASES/latest/download/update.json").openConnection() as HttpsURLConnection
    try {
        connection.connectTimeout = 4000
        connection.readTimeout = 4000
        connection.useCaches = false
        if (connection.responseCode != 200) throw IOException("Release metadata unavailable")
        val buffer = ByteArray(4097)
        var size = 0
        connection.inputStream.use { stream ->
            while (size < buffer.size) {
                val count = stream.read(buffer, size, buffer.size - size)
                if (count < 0) break
                size += count
            }
        }
        require(size < buffer.size)
        return json.decodeFromString(buffer.decodeToString(0, size))
    } finally { connection.disconnect() }
}

@HiltViewModel
class UpdateViewModel @Inject constructor(private val repository: UpdateRepository) : ViewModel() {
    private val pending = MutableStateFlow<ReleaseInfo?>(null)
    val update = pending.asStateFlow()
    private var work: Job? = null
    fun check() {
        if (work?.isActive == true) return
        work = viewModelScope.launch {
            try { pending.value = repository.check() }
            catch (_: IOException) { /* Offline business operations stay available. */ }
            catch (_: IllegalArgumentException) { /* An invalid manifest cannot request an update. */ }
        }
    }
    fun postpone() {
        val version = pending.value ?: return
        work?.cancel()
        pending.value = null
        work = viewModelScope.launch {
            try { repository.postpone(version.versionCode) } catch (_: IOException) { }
        }
    }
}
