package voice.core.audiosilo.account

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import voice.core.datastore.VoiceDataStoreFactory

@Serializable
internal data class AudioSiloAccountData(
  val serverUrl: String,
  val serverName: String,
  val serverId: String,
  val userId: Long,
  val username: String,
  val token: String,
  val libraryIds: List<Long>,
  val libraryNames: Map<Long, String> = emptyMap(),
  val needsLogin: Boolean = false,
)

@SingleIn(AppScope::class)
internal class AudioSiloAccountStore(store: DataStore<AudioSiloAccountData?>) :
  DataStore<AudioSiloAccountData?> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(AudioSiloAccountData.serializer().nullable, null, "audiosiloAccount"),
  )
}

@Serializable
internal data class AudioSiloSyncedProgress(
  val positionMs: Long,
  val finished: Boolean,
  val updatedAtEpochMs: Long,
)

@SingleIn(AppScope::class)
internal class AudioSiloSyncedProgressStore(
  store: DataStore<Map<String, AudioSiloSyncedProgress>>,
) : DataStore<Map<String, AudioSiloSyncedProgress>> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      MapSerializer(String.serializer(), AudioSiloSyncedProgress.serializer()),
      emptyMap(),
      "audiosiloSyncedProgress",
    ),
  )
}

@SingleIn(AppScope::class)
internal class AudioSiloSyncedBookmarksStore(
  store: DataStore<Map<String, String>>,
) : DataStore<Map<String, String>> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      MapSerializer(String.serializer(), String.serializer()),
      emptyMap(),
      "audiosiloSyncedBookmarks",
    ),
  )
}

@Serializable
internal data class AudioSiloSyncedHistoryState(
  val lastPushedEndedAtMillis: Long = 0L,
  val importedServerIds: Set<Long> = emptySet(),
)

@SingleIn(AppScope::class)
internal class AudioSiloSyncedHistoryStore(
  store: DataStore<AudioSiloSyncedHistoryState>,
) : DataStore<AudioSiloSyncedHistoryState> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      AudioSiloSyncedHistoryState.serializer(),
      AudioSiloSyncedHistoryState(),
      "audiosiloSyncedHistory",
    ),
  )
}
