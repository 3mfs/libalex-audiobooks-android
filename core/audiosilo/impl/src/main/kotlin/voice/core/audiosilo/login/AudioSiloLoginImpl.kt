package voice.core.audiosilo.login

import android.os.Build
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import java.io.IOException
import java.security.cert.CertPathValidatorException
import java.util.UUID
import javax.net.ssl.SSLHandshakeException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.HttpException
import voice.core.audiosilo.AudioSiloLibrariesPreview
import voice.core.audiosilo.AudioSiloLibraryInfo
import voice.core.audiosilo.AudioSiloLogin
import voice.core.audiosilo.AudioSiloLoginResult
import voice.core.audiosilo.AudioSiloServer
import voice.core.audiosilo.FindAudioSiloResult
import voice.core.audiosilo.PendingAudioSiloLogin
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.account.AudioSiloSyncedProgressStore
import voice.core.audiosilo.api.AudioSiloLoginRequest
import voice.core.audiosilo.download.AudioSiloDownloadsImpl
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.audiosilo.sync.AudioSiloSync
import voice.core.data.isAudioSilo
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository
import voice.core.logging.api.Logger

internal data class PendingLoginData(
  val server: AudioSiloServer,
  val token: String,
  val userId: Long,
  val username: String,
  val serverId: String,
) : PendingAudioSiloLogin {
  override val serverName: String
    get() =
      server.name.ifBlank {
        server.url.removePrefix("https://").removePrefix("http://").trimEnd('/')
      }
}

@ContributesBinding(AppScope::class)
@Inject
public class AudioSiloLoginImpl
internal constructor(
  private val http: AudioSiloHttp,
  private val accountStore: AudioSiloAccountStore,
  private val syncedProgressStore: AudioSiloSyncedProgressStore,
  private val sync: AudioSiloSync,
  private val downloads: AudioSiloDownloadsImpl,
  private val bookRepository: BookRepository,
  private val contentRepo: BookContentRepo,
) : AudioSiloLogin {

  override suspend fun findServer(address: String): FindAudioSiloResult {
    val candidates = addressCandidates(address) ?: return FindAudioSiloResult.NotFound
    var untrusted = false
    for (candidate in candidates) {
      try {
        val response = http.api(candidate).serverInfo()
        val info = response.body()
        if (response.isSuccessful && info != null && info.api.isNotEmpty()) {
          val passwordLogin = info.auth?.methods?.contains("password") ?: true
          return FindAudioSiloResult.Found(
            AudioSiloServer(
              url = candidate,
              name = info.name,
              version = info.version,
              passwordLogin = passwordLogin,
            ),
          )
        }
      } catch (e: SSLHandshakeException) {
        if (e.hasCertPathError()) untrusted = true
      } catch (_: IOException) {} catch (_: SerializationException) {}
    }
    return if (untrusted) {
      FindAudioSiloResult.CertificateNotTrusted
    } else {
      FindAudioSiloResult.NotFound
    }
  }

  override suspend fun login(
    server: AudioSiloServer,
    username: String,
    password: String,
  ): AudioSiloLoginResult {
    return try {
      val response =
        http
          .api(server.url)
          .login(
            AudioSiloLoginRequest(
              username = username.trim(),
              password = password,
              deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
              deviceId = "voice-${UUID.randomUUID()}",
            ),
          )
      AudioSiloLoginResult.Success(
        PendingLoginData(
          server = server,
          token = response.token,
          userId = response.user.id,
          username = response.user.username.ifBlank { username.trim() },
          serverId = response.serverId,
        ),
      )
    } catch (_: IOException) {
      AudioSiloLoginResult.Unreachable
    } catch (e: HttpException) {
      if (e.code() == 401 || e.code() == 403) {
        AudioSiloLoginResult.WrongCredentials
      } else {
        Logger.w(e, "AudioSilo login failed: HTTP ${e.code()}")
        AudioSiloLoginResult.Failed
      }
    } catch (e: SerializationException) {
      Logger.w(e, "AudioSilo login response invalid")
      AudioSiloLoginResult.Failed
    }
  }

  override suspend fun preview(login: PendingAudioSiloLogin): AudioSiloLibrariesPreview? {
    val pending = login as? PendingLoginData ?: return null
    return try {
      val api = http.withToken(pending.server.url, pending.token)
      val libraries =
        api
          .libraries()
          .libraries
          .filter { it.kind == "books" }
          .sortedBy { it.sortOrder }
          .map { AudioSiloLibraryInfo(id = it.id, name = it.name, bookCount = 0) }
      AudioSiloLibrariesPreview(libraries = libraries, covers = emptyList())
    } catch (_: IOException) {
      null
    } catch (_: HttpException) {
      null
    } catch (_: SerializationException) {
      null
    }
  }

  override suspend fun connect(
    login: PendingAudioSiloLogin,
    libraryIds: List<Long>,
  ) {
    val pending = login as? PendingLoginData ?: return
    val existing = accountStore.data.first()
    if (existing != null && existing.serverId != pending.serverId) {
      downloads.removeAll()
      val siloBooks =
        bookRepository.all().filter { it.id.isAudioSilo }.mapTo(mutableSetOf()) { it.id }
      if (siloBooks.isNotEmpty()) {
        bookRepository.updateBooks(siloBooks) { it.copy(isActive = false) }
      }
      syncedProgressStore.updateData { emptyMap() }
    }
    val libraries = preview(pending)?.libraries.orEmpty().associate { it.id to it.name }
    accountStore.updateData {
      AudioSiloAccountData(
        serverUrl = pending.server.url,
        serverName = pending.serverName,
        serverId = pending.serverId,
        userId = pending.userId,
        username = pending.username,
        token = pending.token,
        libraryIds = libraryIds,
        libraryNames = libraries,
        needsLogin = false,
      )
    }
    sync.sync(force = true)
  }

  override suspend fun renewLogin(login: PendingAudioSiloLogin): Boolean {
    val pending = login as? PendingLoginData ?: return false
    val current = accountStore.data.first() ?: return false
    if (
      current.serverId.isNotEmpty() &&
        pending.serverId.isNotEmpty() &&
        current.serverId != pending.serverId
    ) {
      return false
    }
    accountStore.updateData {
      current.copy(
        serverUrl = pending.server.url,
        token = pending.token,
        username = pending.username,
        needsLogin = false,
      )
    }
    sync.sync(force = true)
    return true
  }

  private fun addressCandidates(raw: String): List<String>? {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
      val parsed = trimmed.toHttpUrlOrNull() ?: return null
      return listOf(parsed.toString().let { if (it.endsWith("/")) it else "$it/" })
    }
    val https =
      "https://$trimmed".toHttpUrlOrNull()?.toString()?.let { if (it.endsWith("/")) it else "$it/" }
    val httpUrl =
      "http://$trimmed".toHttpUrlOrNull()?.toString()?.let { if (it.endsWith("/")) it else "$it/" }
    return listOfNotNull(https, httpUrl).takeIf { it.isNotEmpty() }
  }

  private fun Throwable.hasCertPathError(): Boolean {
    var cur: Throwable? = this
    while (cur != null) {
      if (cur is CertPathValidatorException) return true
      cur = cur.cause
    }
    return false
  }
}
