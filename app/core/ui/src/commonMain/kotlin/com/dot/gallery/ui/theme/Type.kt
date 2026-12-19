/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-License-Identifier: Apache-2.0
 */

package com.dot.gallery.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import com.dot.gallery.core.ui.generated.resources.Res
import com.dot.gallery.core.ui.generated.resources.google_sans_bold
import com.dot.gallery.core.ui.generated.resources.google_sans_bold_italic
import com.dot.gallery.core.ui.generated.resources.google_sans_italic
import com.dot.gallery.core.ui.generated.resources.google_sans_medium
import com.dot.gallery.core.ui.generated.resources.google_sans_medium_italic
import com.dot.gallery.core.ui.generated.resources.google_sans_regular
import com.dot.gallery.core.ui.generated.resources.google_sans_semibold
import com.dot.gallery.core.ui.generated.resources.inter

val GoogleSansFontFamily: FontFamily
    @Composable
    get() = FontFamily(
        Font(Res.font.google_sans_regular, FontWeight.Normal),
        Font(Res.font.google_sans_italic, FontWeight.Normal, FontStyle.Italic),
        Font(Res.font.google_sans_medium, FontWeight.Medium),
        Font(Res.font.google_sans_medium_italic, FontWeight.Medium, FontStyle.Italic),
        Font(Res.font.google_sans_semibold, FontWeight.SemiBold),
        Font(Res.font.google_sans_bold, FontWeight.Bold),
        Font(Res.font.google_sans_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )

/**
 * Inter, el equivalente metrico de SF Pro que pide la especificacion de diseno
 * (docs/diseno-gemini.md, tabla 0.2). Se usa la fuente variable y se declara
 * cada peso por separado.
 */
val InterFontFamily: FontFamily
    @Composable
    get() = FontFamily(
        Font(Res.font.inter, FontWeight.Normal),
        Font(Res.font.inter, FontWeight.Medium),
        Font(Res.font.inter, FontWeight.SemiBold),
        Font(Res.font.inter, FontWeight.Bold),
    )

private fun TextStyle.apple(
    sizeSp: Int,
    weight: FontWeight,
    lineHeightSp: Int,
    trackingSp: Double,
    family: FontFamily,
): TextStyle = copy(
    fontFamily = family,
    fontWeight = weight,
    fontSize = sizeSp.sp,
    lineHeight = lineHeightSp.sp,
    letterSpacing = trackingSp.sp,
)

private val defaultTypography = Typography()

/**
 * Escala tipografica de la especificacion (tabla 0.2), mapeada a los papeles de
 * Material 3 que ya usa la app:
 * displayLarge = largeTitle, headlineLarge = title1, headlineMedium = title2,
 * titleLarge = title3, titleMedium = headline, bodyLarge = body,
 * labelLarge = callout, bodyMedium = subhead, bodySmall = footnote,
 * labelMedium = caption1, labelSmall = caption2.
 */
val Typography: Typography
    @Composable
    get() {
        val family = InterFontFamily
        return Typography(
            displayLarge = defaultTypography.displayLarge.apple(34, FontWeight.Bold, 41, -0.4, family),
            displayMedium = defaultTypography.displayMedium.apple(34, FontWeight.Bold, 41, -0.4, family),
            displaySmall = defaultTypography.displaySmall.apple(28, FontWeight.Bold, 34, -0.35, family),
            headlineLarge = defaultTypography.headlineLarge.apple(28, FontWeight.Bold, 34, -0.35, family),
            headlineMedium = defaultTypography.headlineMedium.apple(22, FontWeight.Bold, 28, -0.26, family),
            headlineSmall = defaultTypography.headlineSmall.apple(20, FontWeight.SemiBold, 25, -0.2, family),
            titleLarge = defaultTypography.titleLarge.apple(20, FontWeight.SemiBold, 25, -0.2, family),
            titleMedium = defaultTypography.titleMedium.apple(17, FontWeight.SemiBold, 22, -0.4, family),
            titleSmall = defaultTypography.titleSmall.apple(15, FontWeight.Medium, 20, -0.2, family),
            bodyLarge = defaultTypography.bodyLarge.apple(17, FontWeight.Normal, 22, -0.4, family),
            bodyMedium = defaultTypography.bodyMedium.apple(15, FontWeight.Normal, 20, -0.2, family),
            bodySmall = defaultTypography.bodySmall.apple(13, FontWeight.Normal, 18, -0.08, family),
            labelLarge = defaultTypography.labelLarge.apple(16, FontWeight.Medium, 21, -0.3, family),
            labelMedium = defaultTypography.labelMedium.apple(12, FontWeight.Medium, 16, 0.0, family),
            labelSmall = defaultTypography.labelSmall.apple(11, FontWeight.SemiBold, 13, 0.06, family),
        )
    }

val SystemTypography = Typography()
