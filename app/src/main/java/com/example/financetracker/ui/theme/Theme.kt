package com.example.financetracker.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF76DCC2), onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF124D40), onPrimaryContainer = Color(0xFFD2F9EE),
    secondary = Color(0xFFB6CDD0), background = Color(0xFF101B21),
    surface = Color(0xFF15232A), surfaceVariant = Color(0xFF2B3C42),
    onSurface = Color(0xFFE6F0F1), onSurfaceVariant = Color(0xFFBBCBCD)
)
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF006A55), onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F3E9), onPrimaryContainer = Color(0xFF123F35),
    secondary = Color(0xFF405E62), background = Color(0xFFF5F8FA),
    surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFE4EBED),
    onSurface = Color(0xFF16272F), onSurfaceVariant = Color(0xFF4C6066)
)
@Composable
fun FinanceTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
