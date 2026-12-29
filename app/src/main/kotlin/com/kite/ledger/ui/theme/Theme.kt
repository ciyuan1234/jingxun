package com.kite.ledger.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
  primary = Md3PrimaryLight,
  onPrimary = Md3OnPrimaryLight,
  primaryContainer = Md3PrimaryContainerLight,
  onPrimaryContainer = Md3OnPrimaryContainerLight,
  secondary = Md3SecondaryLight,
  onSecondary = Md3OnSecondaryLight,
  secondaryContainer = Md3SecondaryContainerLight,
  onSecondaryContainer = Md3OnSecondaryContainerLight,
  tertiary = Md3TertiaryLight,
  onTertiary = Md3OnTertiaryLight,
  tertiaryContainer = Md3TertiaryContainerLight,
  onTertiaryContainer = Md3OnTertiaryContainerLight,
  error = Md3ErrorLight,
  onError = Md3OnErrorLight,
  errorContainer = Md3ErrorContainerLight,
  onErrorContainer = Md3OnErrorContainerLight,
  background = Md3BackgroundLight,
  onBackground = Md3OnSurfaceLight,
  surface = Md3SurfaceLight,
  onSurface = Md3OnSurfaceLight,
  surfaceVariant = Md3SurfaceContainerLight,
  onSurfaceVariant = Md3OnSurfaceVariantLight,
  surfaceContainerLowest = Md3SurfaceContainerLowestLight,
  surfaceContainerLow = Md3SurfaceContainerLowLight,
  surfaceContainer = Md3SurfaceContainerLight,
  surfaceContainerHigh = Md3SurfaceContainerHighLight,
  outline = Md3OutlineLight,
  outlineVariant = Md3OutlineVariantLight,
)

private val DarkColorScheme = darkColorScheme(
  primary = Md3PrimaryDark,
  onPrimary = Md3OnPrimaryDark,
  primaryContainer = Md3PrimaryContainerDark,
  onPrimaryContainer = Md3OnPrimaryContainerDark,
  secondary = Md3SecondaryDark,
  onSecondary = Md3OnSecondaryDark,
  secondaryContainer = Md3SecondaryContainerDark,
  onSecondaryContainer = Md3OnSecondaryContainerDark,
  tertiary = Md3TertiaryDark,
  onTertiary = Md3OnTertiaryDark,
  tertiaryContainer = Md3TertiaryContainerDark,
  onTertiaryContainer = Md3OnTertiaryContainerDark,
  error = Md3ErrorDark,
  onError = Md3OnErrorDark,
  errorContainer = Md3ErrorContainerDark,
  onErrorContainer = Md3OnErrorContainerDark,
  background = Md3BackgroundDark,
  onBackground = Md3OnSurfaceDark,
  surface = Md3SurfaceDark,
  onSurface = Md3OnSurfaceDark,
  surfaceVariant = Md3SurfaceContainerDark,
  onSurfaceVariant = Md3OnSurfaceVariantDark,
  surfaceContainerLowest = Md3SurfaceContainerLowestDark,
  surfaceContainerLow = Md3SurfaceContainerLowDark,
  surfaceContainer = Md3SurfaceContainerDark,
  surfaceContainerHigh = Md3SurfaceContainerHighDark,
  outline = Md3OutlineDark,
  outlineVariant = Md3OutlineVariantDark,
)

@Composable
fun Theme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    content = content,
  )
}
