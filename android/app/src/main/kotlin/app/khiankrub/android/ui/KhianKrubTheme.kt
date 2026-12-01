// Copyright 2026 KhianKrub Android Contributors
// Licensed under the Apache License, Version 2.0

package app.khiankrub.android.ui

import android.content.res.AssetManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

object KhianKrubColors {
    val BandNavy = Color(0xFF1E3A8A)
    val BandNavyDark = Color(0xFF162A63)
    val BandGold = Color(0xFFF2B705)
    val CanvasLight = Color(0xFFF1F3F6)
    val CanvasDark = Color(0xFF1A1D24)
    val ToolbarLight = Color(0xFFFFFFFF)
    val ToolbarDark = Color(0xFF252A34)
    val SelectionBlue = Color(0x4D2563EB)
    val CaretBlue = Color(0xFF1D4ED8)
}

private val LightColors = lightColorScheme(
    primary = KhianKrubColors.BandNavy,
    onPrimary = Color.White,
    secondary = KhianKrubColors.BandGold,
    onSecondary = KhianKrubColors.BandNavyDark,
    background = KhianKrubColors.CanvasLight,
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE5E7EB),
    onSurfaceVariant = Color(0xFF374151),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0F172A),
    secondary = KhianKrubColors.BandGold,
    onSecondary = Color(0xFF111827),
    background = KhianKrubColors.CanvasDark,
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF252A34),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF374151),
    onSurfaceVariant = Color(0xFFD1D5DB),
)

fun buildSarabunUiFamily(assets: AssetManager): FontFamily {
    return FontFamily(
        Font(assetManager = assets, path = "fonts/Sarabun-Regular.ttf", weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(assetManager = assets, path = "fonts/Sarabun-SemiBold.ttf", weight = FontWeight.Medium, style = FontStyle.Normal),
        Font(assetManager = assets, path = "fonts/Sarabun-SemiBold.ttf", weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(assetManager = assets, path = "fonts/Sarabun-Bold.ttf", weight = FontWeight.Bold, style = FontStyle.Normal),
        Font(assetManager = assets, path = "fonts/Sarabun-Italic.ttf", weight = FontWeight.Normal, style = FontStyle.Italic),
        Font(assetManager = assets, path = "fonts/Sarabun-BoldItalic.ttf", weight = FontWeight.Bold, style = FontStyle.Italic),
    )
}

@Composable
fun KhianKrubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val sarabunFamily = remember(context) { buildSarabunUiFamily(context.assets) }
    val base = Typography()
    val typography = remember(sarabunFamily) {
        Typography(
            displayLarge = base.displayLarge.copy(fontFamily = sarabunFamily),
            displayMedium = base.displayMedium.copy(fontFamily = sarabunFamily),
            displaySmall = base.displaySmall.copy(fontFamily = sarabunFamily),
            headlineLarge = base.headlineLarge.copy(fontFamily = sarabunFamily),
            headlineMedium = base.headlineMedium.copy(fontFamily = sarabunFamily),
            headlineSmall = base.headlineSmall.copy(fontFamily = sarabunFamily),
            titleLarge = base.titleLarge.copy(fontFamily = sarabunFamily),
            titleMedium = base.titleMedium.copy(fontFamily = sarabunFamily),
            titleSmall = base.titleSmall.copy(fontFamily = sarabunFamily),
            bodyLarge = base.bodyLarge.copy(fontFamily = sarabunFamily),
            bodyMedium = base.bodyMedium.copy(fontFamily = sarabunFamily),
            bodySmall = base.bodySmall.copy(fontFamily = sarabunFamily),
            labelLarge = base.labelLarge.copy(fontFamily = sarabunFamily),
            labelMedium = base.labelMedium.copy(fontFamily = sarabunFamily),
            labelSmall = base.labelSmall.copy(fontFamily = sarabunFamily),
        )
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = typography,
        content = content,
    )
}
