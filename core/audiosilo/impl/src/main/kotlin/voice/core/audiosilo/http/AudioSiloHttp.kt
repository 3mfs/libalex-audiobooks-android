package voice.core.audiosilo.http

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.create
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.api.AudioSiloApi
import voice.core.audiosilo.audioSiloJson

@SingleIn(AppScope::class)
@Inject
internal class AudioSiloHttp(
  private val accountStore: AudioSiloAccountStore,
  okHttpClient: OkHttpClient,
) {

  val client: OkHttpClient =
    okHttpClient
      .newBuilder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .build()

  val authenticatedClient: OkHttpClient =
    client.newBuilder().addInterceptor(AccessTokenInterceptor()).build()

  private val apis = ConcurrentHashMap<String, AudioSiloApi>()
  private val authenticatedApis = ConcurrentHashMap<String, AudioSiloApi>()

  fun api(serverUrl: String): AudioSiloApi =
    apis.getOrPut(serverUrl) { retrofit(serverUrl, client) }

  fun authenticatedApi(serverUrl: String): AudioSiloApi =
    authenticatedApis.getOrPut(serverUrl) { retrofit(serverUrl, authenticatedClient) }

  fun withToken(
    serverUrl: String,
    token: String,
  ): AudioSiloApi {
    val tokenClient =
      client
        .newBuilder()
        .addInterceptor { chain -> chain.proceed(chain.request().withToken(token)) }
        .build()
    return retrofit(serverUrl, tokenClient)
  }

  private fun retrofit(
    serverUrl: String,
    client: OkHttpClient,
  ): AudioSiloApi {
    return Retrofit.Builder()
      .baseUrl(serverUrl)
      .client(client)
      .addConverterFactory(audioSiloJson.asConverterFactory("application/json".toMediaType()))
      .build()
      .create()
  }

  private fun currentAccount(): AudioSiloAccountData? = runBlocking { accountStore.data.first() }

  private inner class AccessTokenInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
      val request = chain.request()
      val account = currentAccount()
      if (account == null || !request.url.toString().startsWith(account.serverUrl)) {
        return chain.proceed(request)
      }
      return chain.proceed(request.withToken(account.token))
    }
  }
}

private fun Request.withToken(token: String): Request =
  newBuilder().header("Authorization", "Bearer $token").build()
