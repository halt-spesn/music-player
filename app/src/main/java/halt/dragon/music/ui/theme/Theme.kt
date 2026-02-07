package halt.dragon.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import halt.dragon.music.viewmodel.MusicViewModel

private val DarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = DarkerBackground,
    primaryContainer = AmberDark,
    onPrimaryContainer = TextPrimary,
    secondary = BluePrimary,
    onSecondary = TextPrimary,
    background = DarkerBackground,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceDark,
    onSurfaceVariant = TextSecondary,
    outline = TextTertiary
)

@Composable
fun MusicTheme(
    viewModel: MusicViewModel,
    content: @Composable () -> Unit
) {
    val dominantColor by viewModel.dominantColor.collectAsState()

    val colorScheme = DarkColorScheme.copy(
        secondary = dominantColor
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MusicTypography,
        content = content
    )
}
