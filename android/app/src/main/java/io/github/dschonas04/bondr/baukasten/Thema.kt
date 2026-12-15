// Aus Dschonas04/baukasten android/oberflaeche/Thema.kt, Stand 8d55d62.
// Nicht hier ändern: im Baukasten ändern und mit werkzeug/android-uebernehmen.sh neu übernehmen.
package io.github.dschonas04.bondr.baukasten

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Grundton wie Nexora: warmes Grau (hell) bzw. Dunkelgrau, ein einziger Akzent, Ecken 4 dp.
 * Jede App gibt nur ihren Akzent an, alles andere ist überall gleich.
 */
@Composable
fun NexoraThema(akzentHell: Color, akzentDunkel: Color, inhalt: @Composable () -> Unit) {
    val farben = if (isSystemInDarkTheme()) darkColorScheme(
        primary = akzentDunkel, onPrimary = Color(0xFF1F1F1E),
        background = Color(0xFF1F1F1E), surface = Color(0xFF1F1F1E), surfaceContainerHigh = Color(0xFF2A2A28),
        surfaceContainerHighest = Color(0xFF333330), surfaceVariant = Color(0xFF333330),
        onBackground = Color(0xFFE6E5E2), onSurface = Color(0xFFE6E5E2), onSurfaceVariant = Color(0xFF9A9892),
        outline = Color(0xFF4A4A46), outlineVariant = Color(0xFF3A3A37), error = Color(0xFFF28B82),
    ) else lightColorScheme(
        primary = akzentHell, onPrimary = Color.White,
        background = Color(0xFFF7F7F6), surface = Color(0xFFF7F7F6), surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color(0xFFEFEFED), surfaceVariant = Color(0xFFEBEBE8),
        onBackground = Color(0xFF37352F), onSurface = Color(0xFF37352F), onSurfaceVariant = Color(0xFF86847F),
        outline = Color(0xFFD3D3CF), outlineVariant = Color(0xFFE2E2DF), error = Color(0xFFC0392B),
    )
    val ecke = RoundedCornerShape(4.dp)
    MaterialTheme(
        colorScheme = farben,
        shapes = Shapes(extraSmall = ecke, small = ecke, medium = ecke, large = ecke, extraLarge = RoundedCornerShape(6.dp)),
        content = inhalt,
    )
}
