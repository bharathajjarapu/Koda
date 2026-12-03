@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.ivor.ivormusic.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ivor.ivormusic.R

// Material 3 Expressive Typography using Roboto Flex Variable Font
// Using FontVariation.width() for wider/condensed text styles

private fun bundledFont(resId: Int, weight: FontWeight) = Font(
    resId = resId,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

// Standard width (100f) - for body text and regular content
val RobotoFlex = FontFamily(
    Font(
        resId = R.font.roboto_flex_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.width(100f),
            FontVariation.weight(400)
        )
    )
)

val MontserratFamily = FontFamily(
    bundledFont(R.font.montserrat_variable, FontWeight.Black),
    bundledFont(R.font.montserrat_variable, FontWeight.ExtraBold),
    bundledFont(R.font.montserrat_variable, FontWeight.Bold),
    bundledFont(R.font.montserrat_variable, FontWeight.SemiBold),
    bundledFont(R.font.montserrat_variable, FontWeight.Medium),
    bundledFont(R.font.montserrat_variable, FontWeight.Normal),
    bundledFont(R.font.montserrat_variable, FontWeight.Light),
)

private fun lyricFamily(resId: Int, weights: List<FontWeight>): FontFamily =
    FontFamily(weights.map { bundledFont(resId, it) })

private val LyricWeights = listOf(
    FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold
)

/** Inter: the open grotesque nearest Apple's SF Pro, the lyrics' default face. */
val InterFamily = lyricFamily(R.font.inter_variable, LyricWeights)

/** Nunito: a rounded face for the lyrics. */
val NunitoFamily = lyricFamily(R.font.nunito_variable, LyricWeights)

/** Lora: a book serif for the lyrics; it stops at Bold, which stands in for ExtraBold. */
val LoraFamily = lyricFamily(R.font.lora_variable, listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold))

// Medium width (110f) - for section headers
val RobotoFlexMediumWidth = FontFamily(
    Font(
        resId = R.font.roboto_flex_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.width(110f),
            FontVariation.weight(600)
        )
    )
)

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 68.sp,
        textGeometricTransform = TextGeometricTransform(scaleX = 1.5f), // Stretch horizontally
        letterSpacing = (-0.05).em,
        lineHeight = 0.8.em,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    ),
    headlineSmall = TextStyle(
        fontFamily = RobotoFlexMediumWidth,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = RobotoFlex,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    labelMedium = TextStyle(
        fontFamily = RobotoFlex,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
)
