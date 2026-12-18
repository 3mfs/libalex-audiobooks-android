package voice.core.audiosilo

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet

internal class MemoryDataStore<T>(initial: T) : DataStore<T> {

  private val state = MutableStateFlow(initial)

  override val data: Flow<T>
    get() = state

  override suspend fun updateData(transform: suspend (t: T) -> T): T {
    return state.updateAndGet { transform(it) }
  }
}
