package voice.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.net.toUri
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.NavDisplay
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import voice.app.navigation.BottomSheetSceneStrategy
import voice.app.navigation.NavEntryResolver
import voice.app.navigation.OverlaySceneStrategy
import voice.app.navigation.StartDestinationProvider
import androidx.compose.ui.unit.dp
import voice.core.analytics.api.Analytics
import voice.core.common.rootGraphAs
import voice.core.data.repo.BookRepository
import voice.core.data.store.CurrentBookStore
import voice.core.logging.api.Logger
import voice.core.playback.PlayerController
import voice.core.playback.playstate.PlayStateManager
import voice.core.ui.AppFontStore
import voice.core.ui.CoverColorsStore
import voice.core.ui.CoverSeedColors
import voice.core.ui.LocalCoverSeedColors
import voice.core.ui.LocalMiniplayerBottomPadding
import voice.core.ui.LocalPlayerDrag
import voice.core.ui.LocalSharedTransitionScope
import voice.core.ui.LocalSharesCovers
import voice.core.ui.LocalSharesSeriesCovers
import voice.core.ui.LocalSplashScreenHolds
import voice.core.ui.LocalSuppressMiniplayer
import voice.core.ui.PlayerDrag
import voice.core.ui.PureBlackStore
import voice.core.ui.SplashScreenHolds
import voice.core.ui.ThemeColorSchemeStore
import voice.core.ui.ThemeModeStore
import voice.core.ui.VoiceTheme
import voice.features.review.ReviewFeature
import voice.navigation.Destination
import voice.navigation.NavigationCommand
import voice.navigation.Navigator

@ContributesTo(AppScope::class)
interface MainActivityGraph {
  fun inject(activity: MainActivity)
}

class MainActivity : AppCompatActivity() {

  @Inject private lateinit var navigator: Navigator

  @Inject lateinit var navEntryResolver: NavEntryResolver

  @Inject private lateinit var startDestinationProvider: StartDestinationProvider

  @Inject private lateinit var analytics: Analytics

  @Inject private lateinit var themeModeStore: ThemeModeStore

  @Inject private lateinit var themeColorSchemeStore: ThemeColorSchemeStore

  @Inject private lateinit var pureBlackStore: PureBlackStore

  @Inject private lateinit var coverColorsStore: CoverColorsStore

  @Inject private lateinit var appFontStore: AppFontStore

  @Inject private lateinit var coverSeedColors: CoverSeedColors

  @Inject private lateinit var currentBookStore: CurrentBookStore

  @Inject private lateinit var bookRepository: BookRepository

  @Inject private lateinit var playerController: PlayerController

  @Inject private lateinit var playStateManager: PlayStateManager

  private val splashScreenHolds = SplashScreenHolds()
  private var contentComposed = false

  @OptIn(ExperimentalSharedTransitionApi::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    rootGraphAs<MainActivityGraph>().inject(this)
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()

    setContent {
      // only used initially, and computing them has side effects like starting playback
      val startDestinations = remember { startDestinationProvider(intent).toTypedArray() }

      @Suppress("UNCHECKED_CAST")
      val backStack = rememberNavBackStack(*startDestinations) as MutableList<Destination.Compose>
      LaunchedEffect(backStack.last()) {
        analytics.screenView(backStack.last().trackingName)
      }
      // all read at once, as every frame waited for here keeps the splash screen up
      val themeMode = themeModeStore.data.collectAsState(initial = null).value
      val themeColorScheme = themeColorSchemeStore.data.collectAsState(initial = null).value
      val pureBlack = pureBlackStore.data.collectAsState(initial = null).value
      val coverColors = coverColorsStore.data.collectAsState(initial = null).value
      val appFont = appFontStore.data.collectAsState(initial = null).value
      val coverSeedColorsRestored =
        produceState(initialValue = false) {
            coverSeedColors.restore()
            value = true
          }
          .value
      if (
        themeMode == null ||
          themeColorScheme == null ||
          pureBlack == null ||
          coverColors == null ||
          appFont == null ||
          !coverSeedColorsRestored
      ) {
        return@setContent
      }
      SideEffect { contentComposed = true }
      VoiceTheme(
        themeMode = themeMode,
        themeColorScheme = themeColorScheme,
        pureBlack = pureBlack,
        appFont = appFont,
      ) {
        val bottomSheetStrategy = remember { BottomSheetSceneStrategy<Destination.Compose>() }
        val dialogStrategy = remember { DialogSceneStrategy<Destination.Compose>() }
        val overlayStrategy = remember { OverlaySceneStrategy<Destination.Compose>() }
        val density = LocalDensity.current
        val windowWidth = LocalWindowInfo.current.containerSize.width
        val playerDrag = remember { PlayerDrag() }
        var miniplayerSuppressed by remember { mutableStateOf(false) }
        val hasCurrentBook = remember { currentBookStore.data }.collectAsState(initial = null).value != null
        val showMiniplayer =
          !miniplayerSuppressed && backStack.lastOrNull()?.showsMiniplayer() == true

        // lets the smoke tests find controls by their test tag
        SharedTransitionLayout(Modifier.semantics { testTagsAsResourceId = true }) {
          CompositionLocalProvider(
            LocalSharedTransitionScope provides this,
            LocalSharesCovers provides ::sharesCovers,
            LocalSharesSeriesCovers provides ::sharesSeriesCovers,
            LocalCoverSeedColors provides coverSeedColors.takeIf { coverColors },
            LocalSplashScreenHolds provides splashScreenHolds,
            LocalPlayerDrag provides playerDrag,
            LocalSuppressMiniplayer provides { miniplayerSuppressed = it },
            LocalMiniplayerBottomPadding provides
              if (showMiniplayer && hasCurrentBook) 104.dp else 0.dp,
          ) {
            Box(Modifier.fillMaxSize()) {
              NavDisplay(
                backStack = backStack,
                sceneStrategies = listOf(bottomSheetStrategy, dialogStrategy, overlayStrategy),
                sharedTransitionScope = this@SharedTransitionLayout,
                transitionSpec = {
                  if (
                    isSharedElementTransition(initialState.destination(), targetState.destination())
                  ) {
                    SharedElementFadeEnterTransition togetherWith SharedElementFadeExitTransition
                  } else {
                    SharedXAxisEnterTransition(windowWidth) togetherWith
                      SharedXAxisExitTransition(density)
                  }
                },
                popTransitionSpec = {
                  if (
                    isSharedElementTransition(initialState.destination(), targetState.destination())
                  ) {
                    SharedElementFadeEnterTransition togetherWith SharedElementFadeExitTransition
                  } else {
                    SharedZAxisEnterTransition togetherWith SharedZAxisExitTransition
                  }
                },
                predictivePopTransitionSpec = {
                  if (playerDrag.active) {
                    dragDownTransform()
                  } else if (
                    isSharedElementTransition(initialState.destination(), targetState.destination())
                  ) {
                    SharedElementFadeEnterTransition togetherWith SharedElementFadeExitTransition
                  } else {
                    SharedZAxisEnterTransition togetherWith SharedZAxisExitTransition
                  }
                },
                onBack = {
                  if (backStack.size > 1) {
                    backStack.removeLastOrNull()
                  }
                },
                entryProvider = { key ->
                  navEntryResolver.create(key)
                },
              )
              MiniplayerOverlay(
                currentBookStore = currentBookStore,
                bookRepository = bookRepository,
                playerController = playerController,
                playStateManager = playStateManager,
                navigator = navigator,
                visible = showMiniplayer,
                modifier = Modifier.align(Alignment.BottomCenter),
              )
            }
          }
        }

        LaunchedEffect(navigator) {
          navigator.navigationCommands.collect { command ->
            when (command) {
              is NavigationCommand.GoTo -> {
                when (val destination = command.destination) {
                  is Destination.Compose -> {
                    // a double tap would otherwise open the same screen twice
                    if (backStack.lastOrNull() != destination) {
                      backStack += destination
                    }
                  }
                  is Destination.Activity -> {
                    startActivity(destination.intent)
                  }
                  Destination.BatteryOptimization -> {
                    toBatteryOptimizations()
                  }
                  is Destination.Website -> {
                    try {
                      startActivity(Intent(Intent.ACTION_VIEW, destination.url.toUri()))
                    } catch (exception: ActivityNotFoundException) {
                      Logger.w(exception, "No app to open a website")
                    }
                  }
                }
              }
              NavigationCommand.GoBack -> {
                if (backStack.size > 1) {
                  backStack.removeLastOrNull()
                }
              }
              is NavigationCommand.Remove -> {
                val index = backStack.lastIndexOf(command.destination)
                if (index != -1 && backStack.size > 1) {
                  backStack.removeAt(index)
                }
              }
              is NavigationCommand.SetRoot -> {
                backStack.clear()
                backStack.add(command.root)
              }
            }
          }
        }

        ReviewFeature(canShow = backStack.lastOrNull() is Destination.BookOverview)
      }
    }

    // also with saved state: after process death, the app cold starts with a splash screen too
    keepSplashScreenUntilContentIsReady()
  }

  /**
   * Holds back the first frame, which keeps the splash screen up, until the start screen has its
   * content (see [SplashScreenHolds]). A timeout makes sure a slow load never traps the user on it.
   */
  private fun keepSplashScreenUntilContentIsReady() {
    val content = findViewById<View>(android.R.id.content)
    val releaseAt = SystemClock.uptimeMillis() + SPLASH_SCREEN_TIMEOUT_MS
    content.viewTreeObserver.addOnPreDrawListener(
      object : ViewTreeObserver.OnPreDrawListener {
        override fun onPreDraw(): Boolean {
          val ready = contentComposed && !splashScreenHolds.holding
          if (ready || SystemClock.uptimeMillis() > releaseAt) {
            content.viewTreeObserver.removeOnPreDrawListener(this)
            return true
          }
          return false
        }
      },
    )
  }

  private fun toBatteryOptimizations() {
    val intent =
      Intent().apply {
        @Suppress("BatteryLife")
        action = Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
        data = "package:$packageName".toUri()
      }
    try {
      startActivity(intent)
    } catch (e: ActivityNotFoundException) {
      Logger.w(e, "Can't request ignoring battery optimizations")
    }
  }

  companion object {
    private const val SPLASH_SCREEN_TIMEOUT_MS = 2000L

    const val NI_GO_TO_BOOK = "niGotoBook"
    const val DEBUG_BACK_STACK = "debugBackStack"

    fun goToBookIntent(context: Context) =
      Intent(context, MainActivity::class.java).apply {
        putExtra(NI_GO_TO_BOOK, true)
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
      }
  }
}
