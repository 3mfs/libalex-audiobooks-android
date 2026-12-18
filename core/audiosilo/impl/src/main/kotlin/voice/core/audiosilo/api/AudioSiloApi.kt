package voice.core.audiosilo.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

internal interface AudioSiloApi {

  @GET("api/v1/server") suspend fun serverInfo(): Response<AudioSiloServerInfo>

  @POST("api/v1/auth/login")
  suspend fun login(@Body request: AudioSiloLoginRequest): AudioSiloLoginResponse

  @POST("api/v1/auth/logout") suspend fun logout(): Response<Unit>

  @GET("api/v1/libraries") suspend fun libraries(): AudioSiloLibrariesResponse

  @GET("api/v1/libraries/{id}/books")
  suspend fun books(
    @Path("id") libraryId: Long,
    @Query("limit") limit: Int = 200,
    @Query("cursor") cursor: String? = null,
  ): AudioSiloBooksPage

  @GET("api/v1/libraries/{id}/chapters")
  suspend fun chapters(
    @Path("id") libraryId: Long,
    @Query("path") path: String,
  ): AudioSiloChaptersResponse

  @GET("api/v1/me/progress") suspend fun allProgress(): AudioSiloProgressListResponse

  @PUT("api/v1/libraries/{id}/progress")
  suspend fun putProgress(
    @Path("id") libraryId: Long,
    @Query("path") path: String,
    @Body body: AudioSiloProgressPutRequest,
  ): Response<Unit>
}
