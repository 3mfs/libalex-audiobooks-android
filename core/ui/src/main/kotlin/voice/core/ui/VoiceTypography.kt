package voice.core.ui

import androidx.annotation.FontRes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit

val LocalAppFont = staticCompositionLocalOf { AppFont.Quicksand }

private fun variableFontFamily(
  @FontRes resId: Int,
  opticalSize: TextUnit? = null,
): FontFamily =
  FontFamily(
    listOf(300, 400, 500, 600, 700).map { weight ->
      Font(
        resId = resId,
        weight = FontWeight(weight),
        variationSettings =
          if (opticalSize != null) {
            FontVariation.Settings(
              FontVariation.weight(weight),
              FontVariation.opticalSizing(opticalSize),
            )
          } else {
            FontVariation.Settings(FontVariation.weight(weight))
          },
      )
    },
  )

private val QuicksandFamily = variableFontFamily(R.font.quicksand)
private val MontserratFamily = variableFontFamily(R.font.montserrat)

private fun AppFont.fontFamily(opticalSize: TextUnit): FontFamily? =
  when (this) {
    AppFont.Quicksand -> QuicksandFamily
    AppFont.Montserrat -> MontserratFamily
    AppFont.Default -> variableFontFamily(R.font.literata, opticalSize)
  }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun Typography.withFontFamily(fontFamily: FontFamily): Typography =
  copy(
    displayLarge = displayLarge.copy(fontFamily = fontFamily),
    displayMedium = displayMedium.copy(fontFamily = fontFamily),
    displaySmall = displaySmall.copy(fontFamily = fontFamily),
    headlineLarge = headlineLarge.copy(fontFamily = fontFamily),
    headlineMedium = headlineMedium.copy(fontFamily = fontFamily),
    headlineSmall = headlineSmall.copy(fontFamily = fontFamily),
    titleLarge = titleLarge.copy(fontFamily = fontFamily),
    titleMedium = titleMedium.copy(fontFamily = fontFamily),
    titleSmall = titleSmall.copy(fontFamily = fontFamily),
    bodyLarge = bodyLarge.copy(fontFamily = fontFamily),
    bodyMedium = bodyMedium.copy(fontFamily = fontFamily),
    bodySmall = bodySmall.copy(fontFamily = fontFamily),
    labelLarge = labelLarge.copy(fontFamily = fontFamily),
    labelMedium = labelMedium.copy(fontFamily = fontFamily),
    labelSmall = labelSmall.copy(fontFamily = fontFamily),
    displayLargeEmphasized = displayLargeEmphasized.copy(fontFamily = fontFamily),
    displayMediumEmphasized = displayMediumEmphasized.copy(fontFamily = fontFamily),
    displaySmallEmphasized = displaySmallEmphasized.copy(fontFamily = fontFamily),
    headlineLargeEmphasized = headlineLargeEmphasized.copy(fontFamily = fontFamily),
    headlineMediumEmphasized = headlineMediumEmphasized.copy(fontFamily = fontFamily),
    headlineSmallEmphasized = headlineSmallEmphasized.copy(fontFamily = fontFamily),
    titleLargeEmphasized = titleLargeEmphasized.copy(fontFamily = fontFamily),
    titleMediumEmphasized = titleMediumEmphasized.copy(fontFamily = fontFamily),
    titleSmallEmphasized = titleSmallEmphasized.copy(fontFamily = fontFamily),
    bodyLargeEmphasized = bodyLargeEmphasized.copy(fontFamily = fontFamily),
    bodyMediumEmphasized = bodyMediumEmphasized.copy(fontFamily = fontFamily),
    bodySmallEmphasized = bodySmallEmphasized.copy(fontFamily = fontFamily),
    labelLargeEmphasized = labelLargeEmphasized.copy(fontFamily = fontFamily),
    labelMediumEmphasized = labelMediumEmphasized.copy(fontFamily = fontFamily),
    labelSmallEmphasized = labelSmallEmphasized.copy(fontFamily = fontFamily),
  )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val DefaultVoiceTypography: Typography =
  Typography().run {
    copy(
      displayLarge = displayLarge.withLiterata(),
      displayMedium = displayMedium.withLiterata(),
      displaySmall = displaySmall.withLiterata(),
      headlineLarge = headlineLarge.withLiterata(),
      headlineMedium = headlineMedium.withLiterata(),
      headlineSmall = headlineSmall.withLiterata(),
      titleLarge = titleLarge.withLiterata(),
      displayLargeEmphasized = displayLargeEmphasized.withLiterata(),
      displayMediumEmphasized = displayMediumEmphasized.withLiterata(),
      displaySmallEmphasized = displaySmallEmphasized.withLiterata(),
      headlineLargeEmphasized = headlineLargeEmphasized.withLiterata(),
      headlineMediumEmphasized = headlineMediumEmphasized.withLiterata(),
      headlineSmallEmphasized = headlineSmallEmphasized.withLiterata(),
      titleLargeEmphasized = titleLargeEmphasized.withLiterata(),
    )
  }

private val QuicksandTypography: Typography = Typography().withFontFamily(QuicksandFamily)
private val MontserratTypography: Typography = Typography().withFontFamily(MontserratFamily)

private fun TextStyle.withLiterata(): TextStyle =
  copy(fontFamily = variableFontFamily(R.font.literata, fontSize))

internal fun voiceTypography(appFont: AppFont): Typography =
  when (appFont) {
    AppFont.Quicksand -> QuicksandTypography
    AppFont.Montserrat -> MontserratTypography
    AppFont.Default -> DefaultVoiceTypography
  }

// For the words that come from the book, like its title, author, chapters and bookmarks.
@Composable
fun TextStyle.bookText(): TextStyle =
  copy(fontFamily = LocalAppFont.current.fontFamily(fontSize))
