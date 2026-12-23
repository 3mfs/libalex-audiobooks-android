package voice.core.audiosilo.api

import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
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

  @GET("api/v1/libraries/{id}/meta")
  suspend fun meta(
    @Path("id") libraryId: Long,
    @Query("path") path: String,
  ): AudioSiloMetaResponse

  @GET("api/v1/me/progress") suspend fun allProgress(): AudioSiloProgressListResponse

  @PUT("api/v1/libraries/{id}/progress")
  suspend fun putProgress(
    @Path("id") libraryId: Long,
    @Query("path") path: String,
    @Body body: AudioSiloProgressPutRequest,
  ): Response<Unit>

  @GET("api/v1/me/bookmarks")
  suspend fun allBookmarks(
    @Query("limit") limit: Int = 200,
    @Query("cursor") cursor: String? = null,
  ): AudioSiloBookmarksPage

  @POST("api/v1/libraries/{id}/bookmarks")
  suspend fun addBookmark(
    @Path("id") libraryId: Long,
    @Query("path") path: String,
    @Body body: AudioSiloAddBookmarkRequest,
  ): Response<AudioSiloBookmark>

  @PATCH("api/v1/bookmarks/{id}")
  suspend fun editBookmark(
    @Path("id") bookmarkId: Long,
    @Body body: AudioSiloEditBookmarkRequest,
  ): Response<AudioSiloBookmark>

  @DELETE("api/v1/bookmarks/{id}")
  suspend fun deleteBookmark(
    @Path("id") bookmarkId: Long,
  ): Response<Unit>

  @PATCH("api/v1/admin/libraries/{id}/book")
  suspend fun adminEditBook(
    @Path("id") libraryId: Long,
    @Query("path") path: String,
    @Body body: AudioSiloAdminEditBookRequest,
  ): Response<Unit>

  @PUT("api/v1/admin/libraries/{id}/cover")
  suspend fun adminSetCover(
    @Path("id") libraryId: Long,
    @Query("path") path: String,
    @Body image: RequestBody,
  ): Response<Unit>

  @POST("api/v1/me/listening/sync")
  suspend fun syncListening(
    @Body body: AudioSiloListeningSyncRequest,
  ): Response<Unit>

  @GET("api/v1/me/history")
  suspend fun allHistory(
    @Query("limit") limit: Int = 200,
    @Query("cursor") cursor: String? = null,
  ): AudioSiloHistoryPage
}
