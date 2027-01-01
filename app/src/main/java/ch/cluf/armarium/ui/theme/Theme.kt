package ch.cluf.armarium.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import ch.cluf.armarium.data.model.ItemStatus

// Armarium palette: deep teal and sand.
private val LightColors = lightColorScheme(
    primary = Color(0xFF1F4F5F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBEE9F5),
    onPrimaryContainer = Color(0xFF001F28),
    secondary = Color(0xFF7A6A53),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEDE0CC),
    onSecondaryContainer = Color(0xFF2B2114),
    tertiary = Color(0xFF4F6353),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCFE9D3),
    onTertiaryContainer = Color(0xFF0B1F12),
    background = Color(0xFFFAF8F3),
    onBackground = Color(0xFF191C1D),
    surface = Color(0xFFFAF8F3),
    onSurface = Color(0xFF191C1D),
    surfaceVariant = Color(0xFFDBE4E6),
    onSurfaceVariant = Color(0xFF3F484B),
    outline = Color(0xFF6F797C),
    outlineVariant = Color(0xFFBFC8CA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF86D1E4),
    onPrimary = Color(0xFF00363F),
    primaryContainer = Color(0xFF0B4E5C),
    onPrimaryContainer = Color(0xFFBEE9F5),
    secondary = Color(0xFFD6C4A8),
    onSecondary = Color(0xFF3A2F1E),
    secondaryContainer = Color(0xFF514632),
    onSecondaryContainer = Color(0xFFEDE0CC),
    tertiary = Color(0xFFB3CCB8),
    onTertiary = Color(0xFF1F3524),
    tertiaryContainer = Color(0xFF364B3A),
    onTertiaryContainer = Color(0xFFCFE9D3),
    background = Color(0xFF101415),
    onBackground = Color(0xFFE0E3E3),
    surface = Color(0xFF101415),
    onSurface = Color(0xFFE0E3E3),
    surfaceVariant = Color(0xFF3F484B),
    onSurfaceVariant = Color(0xFFBFC8CA),
    outline = Color(0xFF899295),
    outlineVariant = Color(0xFF3F484B),
)

/** Badge background colour for an item status (readable in light and dark themes). */
fun itemStatusContainerColor(status: ItemStatus): Color = when (status) {
    ItemStatus.OWNED -> Color(0xFFD3E9E2)
    ItemStatus.FOR_SALE -> Color(0xFFFFE0B2)
    ItemStatus.SOLD -> Color(0xFFCDEBCF)
    ItemStatus.GIFTED -> Color(0xFFE4D9F5)
    ItemStatus.LOST -> Color(0xFFFAD4D6)
    ItemStatus.DISCARDED -> Color(0xFFE2E2E2)
}

/** Badge text colour for an item status. */
fun itemStatusContentColor(status: ItemStatus): Color = when (status) {
    ItemStatus.OWNED -> Color(0xFF0F3B31)
    ItemStatus.FOR_SALE -> Color(0xFF4D2C00)
    ItemStatus.SOLD -> Color(0xFF123D1A)
    ItemStatus.GIFTED -> Color(0xFF32215A)
    ItemStatus.LOST -> Color(0xFF5A1518)
    ItemStatus.DISCARDED -> Color(0xFF383838)
}

@Composable
fun ArmariumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
