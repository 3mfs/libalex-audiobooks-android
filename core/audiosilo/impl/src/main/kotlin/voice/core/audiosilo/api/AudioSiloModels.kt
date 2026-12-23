package voice.core.audiosilo.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class AudioSiloServerInfo(
  val name: String = "",
  @SerialName("server_id") val serverId: String = "",
  val version: String = "",
  val api: String = "",
  val auth: AudioSiloAuthMethods? = null,
)

@Serializable
internal data class AudioSiloAuthMethods(
  val methods: List<String> = emptyList(),
)

@Serializable
internal data class AudioSiloLoginRequest(
  val username: String,
  val password: String,
  @SerialName("device_name") val deviceName: String,
  @SerialName("device_id") val deviceId: String,
)

@Serializable
internal data class AudioSiloLoginResponse(
  val token: String,
  val user: AudioSiloUser,
  @SerialName("server_id") val serverId: String = "",
)

@Serializable
internal data class AudioSiloUser(
  val id: Long = 0,
  val username: String = "",
)

@Serializable
internal data class AudioSiloLibrariesResponse(
  val libraries: List<AudioSiloApiLibrary> = emptyList(),
)

@Serializable
internal data class AudioSiloApiLibrary(
  val id: Long,
  val name: String,
  val kind: String = "books",
  @SerialName("sort_order") val sortOrder: Int = 0,
)

@Serializable
internal data class AudioSiloBooksPage(
  val books: List<AudioSiloBook> = emptyList(),
  @SerialName("next_cursor") val nextCursor: String? = null,
)

@Serializable
internal data class AudioSiloBook(
  @SerialName("library_id") val libraryId: Long,
  @SerialName("rel_path") val relPath: String,
  @SerialName("is_folder") val isFolder: Boolean = false,
  val title: String = "",
  val author: String = "",
  val series: String = "",
  @SerialName("series_index") val seriesIndex: Double = 0.0,
  val narrator: String = "",
  val duration: Double = 0.0,
  val size: Long = 0,
  @SerialName("added_at") val addedAt: String? = null,
  val genres: List<String> = emptyList(),
  @SerialName("cover_version") val coverVersion: String? = null,
)

@Serializable
internal data class AudioSiloChaptersResponse(
  @SerialName("library_id") val libraryId: Long,
  val path: String,
  val duration: Double = 0.0,
  val files: List<AudioSiloBookFile> = emptyList(),
  val chapters: List<AudioSiloChapter> = emptyList(),
)

@Serializable
internal data class AudioSiloBookFile(
  @SerialName("rel_path") val relPath: String,
  val seq: Int = 0,
  val duration: Double = 0.0,
  val size: Long = 0,
)

@Serializable
internal data class AudioSiloChapter(
  val index: Int = 0,
  val title: String = "",
  @SerialName("file_index") val fileIndex: Int = 0,
  @SerialName("file_path") val filePath: String = "",
  val start: Double = 0.0,
  val end: Double = 0.0,
  @SerialName("book_offset") val bookOffset: Double = 0.0,
)

@Serializable
internal data class AudioSiloProgressListResponse(
  val progress: List<AudioSiloProgress> = emptyList(),
)

@Serializable
internal data class AudioSiloProgress(
  @SerialName("library_id") val libraryId: Long,
  val path: String,
  val position: Double = 0.0,
  val duration: Double = 0.0,
  val finished: Boolean = false,
  @SerialName("playback_speed") val playbackSpeed: Double = 1.0,
  @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
internal data class AudioSiloProgressPutRequest(
  val position: Double,
  val duration: Double,
  val finished: Boolean,
  @SerialName("playback_speed") val playbackSpeed: Double,
  @SerialName("updated_at") val updatedAt: String,
)

@Serializable
internal data class AudioSiloBookmarksPage(
  val bookmarks: List<AudioSiloBookmark> = emptyList(),
  @SerialName("next_cursor") val nextCursor: String? = null,
)

@Serializable
internal data class AudioSiloBookmark(
  val id: Long,
  @SerialName("library_id") val libraryId: Long,
  val path: String,
  val position: Double = 0.0,
  val note: String = "",
  val label: String = "",
  @SerialName("created_at") val createdAt: String = "",
)

@Serializable
internal data class AudioSiloAddBookmarkRequest(
  val position: Double,
  val label: String,
  val note: String = "",
  @SerialName("client_id") val clientId: String,
)

@Serializable
internal data class AudioSiloEditBookmarkRequest(
  val label: String? = null,
  val note: String? = null,
)

@Serializable
internal data class AudioSiloAdminEditBookRequest(
  val set: Map<String, String> = emptyMap(),
)

@Serializable
internal data class AudioSiloListeningSyncRequest(
  @SerialName("device_id") val deviceId: String,
  @SerialName("sent_at") val sentAt: String,
  val events: List<AudioSiloListeningSyncEvent>,
)

@Serializable
internal data class AudioSiloListeningSyncEvent(
  val id: String,
  val kind: String = "listen",
  @SerialName("library_id") val libraryId: Long,
  val path: String,
  @SerialName("from_pos") val fromPos: Double,
  @SerialName("to_pos") val toPos: Double,
  val duration: Double,
  @SerialName("playback_speed") val playbackSpeed: Double,
  @SerialName("started_at") val startedAt: String,
  @SerialName("ended_at") val endedAt: String,
)

@Serializable
internal data class AudioSiloHistoryPage(
  val history: List<AudioSiloHistoryEntry> = emptyList(),
  @SerialName("next_cursor") val nextCursor: String? = null,
)

@Serializable
internal data class AudioSiloHistoryEntry(
  val id: Long,
  @SerialName("library_id") val libraryId: Long,
  val path: String,
  @SerialName("from_pos") val fromPos: Double = 0.0,
  @SerialName("to_pos") val toPos: Double = 0.0,
  @SerialName("started_at") val startedAt: String = "",
  @SerialName("ended_at") val endedAt: String = "",
)

@Serializable
internal data class AudioSiloMetaResponse(
  val work: AudioSiloMetaWork? = null,
)

@Serializable
internal data class AudioSiloMetaWork(
  val characters: List<AudioSiloMetaCharacter> = emptyList(),
)

@Serializable
internal data class AudioSiloMetaCharacter(
  val id: String = "",
  val name: String = "",
  val role: String? = null,
  val description: String? = null,
  val aliases: List<String> = emptyList(),
  val reveal: AudioSiloMetaReveal? = null,
)

@Serializable
internal data class AudioSiloMetaReveal(
  val chapter: Int? = null,
)
