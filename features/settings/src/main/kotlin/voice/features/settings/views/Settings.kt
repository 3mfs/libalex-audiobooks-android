package voice.features.settings.views

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import voice.core.common.rootGraphAs
import voice.core.strings.R as StringsR
import voice.core.ui.ConfettiState
import voice.core.ui.MaxContentWidth
import voice.core.ui.R as UiR
import voice.core.ui.VoiceTheme
import voice.core.ui.plus
import voice.core.ui.rememberConfettiState
import voice.features.settings.SettingsListener
import voice.features.settings.SettingsViewEffect
import voice.features.settings.SettingsViewModel
import voice.features.settings.SettingsViewState
import voice.features.settings.views.sleeptimer.AutoSleepTimerSection
import voice.navigation.Destination
import voice.navigation.NavEntryProvider

@Composable
@Preview
private fun SettingsPreview() {
  VoiceTheme {
    Settings(
      SettingsViewState.preview(),
      SettingsListener.noop(),
    )
  }
}

@Composable
private fun Settings(
  viewState: SettingsViewState?,
  listener: SettingsListener,
  confetti: ConfettiState = rememberConfettiState(),
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  Box(Modifier.fillMaxSize()) {
    Scaffold(
      modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
      containerColor = MaterialTheme.colorScheme.background,
      contentColor = MaterialTheme.colorScheme.onBackground,
      snackbarHost = {
        SnackbarHost(hostState = snackbarHostState)
      },
      topBar = {
        SettingsTopBar(
          scrollBehavior = scrollBehavior,
          onClose = listener::close,
        )
      },
    ) { contentPadding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          contentPadding +
            PaddingValues(bottom = 24.dp + voice.core.ui.LocalMiniplayerBottomPadding.current),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        if (viewState != null) {
          sections(viewState, listener, confetti)
        }
      }
    }
  }
}

private fun LazyListScope.sections(
  viewState: SettingsViewState,
  listener: SettingsListener,
  confetti: ConfettiState,
) {
  var first = true
  fun section(
    key: String,
    content: @Composable (Modifier) -> Unit,
  ) {
    val showDivider = !first
    first = false
    item(key = key) {
      val sectionModifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()
      if (showDivider) {
        HorizontalDivider(
          modifier = sectionModifier,
          color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5F),
        )
      }
      content(sectionModifier)
    }
  }
  section("library") { modifier ->
    LibrarySection(
      modifier = modifier,
      folderNames = viewState.folderNames,
      foldersWithoutAccess = viewState.foldersWithoutAccess,
      audioSiloServer = viewState.audioSiloServer,
      useGrid = viewState.useGrid,
      onFoldersClick = listener::openFolderPicker,
      onAudioSiloClick = listener::openAudioSilo,
      onUseGridChange = listener::setUseGrid,
    )
  }
  section("stats") { modifier ->
    ListeningStatsSection(
      modifier = modifier,
      summary = viewState.listeningSummary,
      onClick = listener::openListeningStats,
    )
  }
  section("appearance") { modifier ->
    AppearanceSection(
      modifier = modifier,
      themeMode = viewState.themeMode,
      themeColorScheme = viewState.themeColorScheme,
      pureBlack = viewState.pureBlack,
      coverColors = viewState.coverColors,
      appFont = viewState.appFont,
      dynamicColorAvailable = viewState.dynamicColorAvailable,
      onThemeModeSelect = listener::setThemeMode,
      onThemeColorSchemeSelect = listener::setThemeColorScheme,
      onPureBlackToggle = listener::togglePureBlack,
      onCoverColorsToggle = listener::toggleCoverColors,
      onAppFontSelect = listener::setAppFont,
    )
  }
  section("listening") { modifier ->
    ListeningSection(
      modifier = modifier,
      seekTime = viewState.seekTime,
      autoRewind = viewState.autoRewind,
      onSeekTimeChange = listener::seekAmountChanged,
      onSeekTimeStep = listener::seekAmountStepped,
      onAutoRewindChange = listener::autoRewindAmountChanged,
      onAutoRewindStep = listener::autoRewindAmountStepped,
      lockScreenSlider = viewState.lockScreenSlider,
      onLockScreenSliderToggle = listener::toggleLockScreenSlider,
    )
  }
  section("sleepTimer") { modifier ->
    AutoSleepTimerSection(
      modifier = modifier,
      viewState = viewState.autoSleepTimer,
      themeColorScheme = viewState.themeColorScheme,
      onEnabledChange = listener::setAutoSleepTimer,
      onStartChange = listener::setAutoSleepTimerStart,
      onEndChange = listener::setAutoSleepTimerEnd,
    )
  }
  section("help") { modifier ->
    HelpSection(
      modifier = modifier,
      showAnalytics = viewState.showAnalyticSetting,
      analyticsEnabled = viewState.analyticsEnabled,
      onFaqClick = listener::openFaq,
      onGetHelpClick = listener::getSupport,
      onReportClick = listener::openBugReport,
      onSuggestClick = listener::suggestIdea,
      onAnalyticsToggle = listener::toggleAnalytics,
    )
  }
  section("support") { modifier ->
    SupportCard(
      modifier = modifier,
      badge = viewState.supporterBadge,
      supporterSince = viewState.supporterSince,
      onClick = listener::openSupportVoice,
    )
  }
  section("about") { modifier ->
    AboutFooter(
      modifier = modifier,
      appVersion = viewState.appVersion,
      confetti = confetti,
      onClick = listener::onAppVersionClick,
    )
  }
  if (viewState.showDeveloperMenu) {
    section("developerMenu") { modifier ->
      DeveloperMenuItem(
        modifier = modifier,
        onClick = listener::openDeveloperMenu,
      )
    }
  }
}

@Composable
private fun SettingsTopBar(
  scrollBehavior: TopAppBarScrollBehavior,
  onClose: () -> Unit,
) {
  TopAppBar(
    title = {
      Text(stringResource(StringsR.string.settings_action_open))
    },
    navigationIcon = {
      IconButton(onClick = onClose) {
        Icon(
          painter = painterResource(UiR.drawable.ic_arrow_back),
          contentDescription = stringResource(StringsR.string.common_action_close),
        )
      }
    },
    scrollBehavior = scrollBehavior,
  )
}

@ContributesTo(AppScope::class)
interface SettingsGraph {
  val settingsViewModel: SettingsViewModel
}

@BindingContainer
@ContributesTo(AppScope::class)
object SettingsProvider {

  @Provides
  @IntoSet
  fun settingsNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.Settings> { key ->
      NavEntry(key) {
        Settings()
      }
    }
}

@Composable
fun Settings() {
  val viewModel = retain<SettingsViewModel> { rootGraphAs<SettingsGraph>().settingsViewModel }
  val snackbarHostState = remember { SnackbarHostState() }
  val confetti = rememberConfettiState()
  val viewState = viewModel.viewState()
  val currentDeveloperMenuUnlockedMessage = rememberUpdatedState("Developer Menu unlocked")
  LaunchedEffect(viewModel) {
    viewModel.viewEffects.collect { viewEffect ->
      when (viewEffect) {
        SettingsViewEffect.DeveloperMenuUnlocked -> {
          confetti.burst()
          snackbarHostState.showSnackbar(currentDeveloperMenuUnlockedMessage.value)
        }
      }
    }
  }
  Settings(viewState, viewModel, confetti, snackbarHostState)
}
