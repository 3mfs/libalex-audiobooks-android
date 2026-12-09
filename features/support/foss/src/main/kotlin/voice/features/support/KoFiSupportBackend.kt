package voice.features.support

import android.app.Activity
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

@ContributesBinding(AppScope::class)
class KoFiSupportBackend : SupportBackend {

  override val state: StateFlow<SupportBackendState> = MutableStateFlow(SupportBackendState.KoFi)

  override val events: Flow<SupportEvent> = emptyFlow()

  override fun refresh() {}

  override fun openKoFi() {}

  override fun subscribe(
    activity: Activity,
    tier: SupporterTier,
    period: SupportPeriod,
  ) {}

  override fun tip(
    activity: Activity,
    tier: SupporterTier,
  ) {}

  override fun manageSubscription() {}
}
