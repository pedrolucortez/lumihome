package com.personalcontrol.center.core.design

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.datastore.MesaAccent
import com.personalcontrol.center.core.datastore.MesaWallpaper
import com.personalcontrol.center.core.datastore.UiScale

val LocalAnimationsEnabled = staticCompositionLocalOf { true }
val LocalUiScale = staticCompositionLocalOf { UiScale.STANDARD }
val LocalOledProtection = staticCompositionLocalOf { true }

/** Densidade original (sem a escala de fonte do app), para telas que definem os próprios tamanhos. */
private val LocalUnscaledDensity = staticCompositionLocalOf<Density?> { null }

/** Renderiza [content] com as fontes no tamanho original, ignorando a escala global do app. */
@Composable
fun UnscaledFonts(content: @Composable () -> Unit) {
    val unscaled = LocalUnscaledDensity.current ?: LocalDensity.current
    CompositionLocalProvider(LocalDensity provides unscaled, content = content)
}
val LocalAppThemeStyle = staticCompositionLocalOf { AppThemeStyle.INDUSTRIAL_OLED }

private val DarkColorScheme = darkColorScheme(
    primary = StandByColors.CodexAccent,
    onPrimary = StandByColors.BgPrimary,
    secondary = StandByColors.DotAccent,
    onSecondary = StandByColors.BgPrimary,
    tertiary = StandByColors.RemindersAccent,
    onTertiary = StandByColors.BgPrimary,
    background = StandByColors.BgPrimary,
    onBackground = StandByColors.TextPrimary,
    surface = StandByColors.SurfacePrimary,
    onSurface = StandByColors.TextPrimary,
    surfaceVariant = StandByColors.SurfaceSecondary,
    onSurfaceVariant = StandByColors.TextSecondary,
    outline = StandByColors.BorderSubtle,
    error = StandByColors.Danger,
    onError = StandByColors.TextPrimary,
)

private val IndustrialDarkColorScheme = darkColorScheme(
    primary = IndustrialColors.Orange,
    onPrimary = IndustrialColors.BgPure,
    secondary = IndustrialColors.Gold,
    onSecondary = IndustrialColors.BgPure,
    tertiary = IndustrialColors.Green,
    onTertiary = IndustrialColors.BgPure,
    background = IndustrialColors.BgPure,
    onBackground = IndustrialColors.TextPrimary,
    surface = IndustrialColors.Surface,
    onSurface = IndustrialColors.TextPrimary,
    surfaceVariant = IndustrialColors.SurfaceActive,
    onSurfaceVariant = IndustrialColors.TextMuted,
    outline = IndustrialColors.ScreenBorder,
    error = IndustrialColors.Danger,
    onError = IndustrialColors.TextPrimary,
)

private fun mesaColorScheme(accent: Color) = darkColorScheme(
    primary = accent, onPrimary = MesaColors.OnGreen,
    secondary = MesaColors.Amber, onSecondary = MesaColors.Background,
    tertiary = MesaColors.Blue, onTertiary = MesaColors.Background,
    background = MesaColors.Background, onBackground = MesaColors.Text,
    surface = MesaColors.Panel, onSurface = MesaColors.Text,
    surfaceVariant = MesaColors.Tile, onSurfaceVariant = MesaColors.Muted,
    outline = MesaColors.Border, error = MesaColors.Danger,
)

@Composable
fun PersonalControlTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.INDUSTRIAL_OLED,
    mesaAccent: MesaAccent = MesaAccent.GREEN,
    mesaWallpaper: MesaWallpaper = MesaWallpaper.ORIGINAL,
    animationsEnabled: Boolean = true,
    uiScale: UiScale = UiScale.STANDARD,
    oledProtectionEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeStyle) {
        AppThemeStyle.INDUSTRIAL_OLED -> IndustrialDarkColorScheme
        AppThemeStyle.MESA -> mesaColorScheme(Color(mesaAccent.rgb))
        AppThemeStyle.STANDBY_CLASSIC -> DarkColorScheme
    }
    // Escala só as fontes (sp); dimensões em dp continuam iguais.
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, uiScale) {
        Density(baseDensity.density, baseDensity.fontScale * uiScale.factor)
    }
    val reducedMotion = rememberSystemReducedMotion()
    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalUnscaledDensity provides baseDensity,
        LocalDensity provides scaledDensity,
        LocalAppThemeStyle provides themeStyle,
        LocalMesaAccent provides mesaAccent,
        LocalMesaWallpaper provides mesaWallpaper,
        LocalAnimationsEnabled provides animationsEnabled,
        LocalUiScale provides uiScale,
        LocalOledProtection provides oledProtectionEnabled,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = if (themeStyle == AppThemeStyle.STANDBY_CLASSIC) ClassicTypography else BaseTypography,
        ) {
            // O estilo-base herdado por todo `Text` que só troca o fontSize (bodyLarge) tem linha fixa
            // de 24sp; em fonte "Grande" isso estoura pílulas e cartões de altura fixa. Aqui só o
            // estilo *herdado* ganha altura proporcional à fonte (em). Não mexer em
            // StandByTypography.bodyLarge: o rótulo dos TextFields interpola bodyLarge↔bodySmall e
            // lança "Cannot perform operation for Em and Sp" se as unidades forem diferentes.
            ProvideTextStyle(LocalTextStyle.current.copy(lineHeight = 1.3.em), content)
        }
    }
}
