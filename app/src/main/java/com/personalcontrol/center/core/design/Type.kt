package com.personalcontrol.center.core.design

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.TextStyle
import com.personalcontrol.center.R
import com.personalcontrol.center.core.datastore.RestClockFont
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BaseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum",
        color = StandByColors.TextPrimary,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum",
        color = StandByColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.15).sp,
        color = StandByColors.TextPrimary,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.1.sp,
        color = StandByColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        color = StandByColors.TextPrimary,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        color = StandByColors.TextSecondary,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
        color = StandByColors.TextSecondary,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        lineHeight = 11.sp,
        letterSpacing = 0.25.sp,
        fontFeatureSettings = "tnum",
        color = StandByColors.TextTertiary,
    ),
)

val TabularClockStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.2.sp,
    fontFeatureSettings = "tnum",
    color = StandByColors.TextPrimary,
)

@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(
    resId: Int,
    minWeight: Int = 300,
    maxWeight: Int = 800,
): FontFamily = FontFamily(
    *listOf(
        FontWeight.Light,
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.SemiBold,
        FontWeight.Bold,
        FontWeight.ExtraBold,
    ).map { weight ->
        Font(
            resId = resId,
            weight = weight,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight.weight.coerceIn(minWeight, maxWeight)),
            ),
        )
    }.toTypedArray()
)

val UrbanistFamily = variableFontFamily(R.font.urbanist_variable, 300, 800)

val FredokaFamily = variableFontFamily(R.font.fredoka_variable, 300, 700)

val PlayfairDisplayFamily = variableFontFamily(R.font.playfair_display_variable, 400, 800)

val CormorantGaramondFamily = variableFontFamily(R.font.cormorant_garamond_variable, 300, 700)

val CinzelFamily = variableFontFamily(R.font.cinzel_variable, 400, 800)

val Baloo2Family = variableFontFamily(R.font.baloo2_variable, 400, 800)

val DynaPuffFamily = variableFontFamily(R.font.dynapuff_variable, 400, 700)

val ComfortaaFamily = variableFontFamily(R.font.comfortaa_variable, 300, 700)

fun RestClockFont.toFontFamily(): FontFamily = when (this) {
    RestClockFont.FREDOKA -> FredokaFamily
    RestClockFont.URBANIST -> UrbanistFamily
    RestClockFont.PLAYFAIR -> PlayfairDisplayFamily
    RestClockFont.CORMORANT -> CormorantGaramondFamily
    RestClockFont.CINZEL -> CinzelFamily
    RestClockFont.BALOO -> Baloo2Family
    RestClockFont.DYNAPUFF -> DynaPuffFamily
    RestClockFont.COMFORTAA -> ComfortaaFamily
    RestClockFont.SPACE_GROTESK -> SpaceGroteskFamily
    RestClockFont.GEIST -> GeistFamily
    RestClockFont.SPACE_MONO -> SpaceMonoFamily
}

val ClassicTypography = BaseTypography.run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = UrbanistFamily),
        displayMedium = displayMedium.copy(fontFamily = UrbanistFamily),
        displaySmall = displaySmall.copy(fontFamily = UrbanistFamily),
        headlineLarge = headlineLarge.copy(fontFamily = UrbanistFamily),
        headlineMedium = headlineMedium.copy(fontFamily = UrbanistFamily),
        headlineSmall = headlineSmall.copy(fontFamily = UrbanistFamily),
        titleLarge = titleLarge.copy(fontFamily = UrbanistFamily),
        titleMedium = titleMedium.copy(fontFamily = UrbanistFamily),
        titleSmall = titleSmall.copy(fontFamily = UrbanistFamily),
        bodyLarge = bodyLarge.copy(fontFamily = UrbanistFamily),
        bodyMedium = bodyMedium.copy(fontFamily = UrbanistFamily),
        bodySmall = bodySmall.copy(fontFamily = UrbanistFamily),
        labelLarge = labelLarge.copy(fontFamily = UrbanistFamily),
        labelMedium = labelMedium.copy(fontFamily = UrbanistFamily),
        labelSmall = labelSmall.copy(fontFamily = UrbanistFamily),
    )
}

val StandByTypography = ClassicTypography
