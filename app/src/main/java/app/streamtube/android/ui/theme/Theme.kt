package app.streamtube.android.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val StreamRed = Color(0xFFFF3B57)
val StreamRedDark = Color(0xFFD6002A)

private val DarkColors = darkColorScheme(
    primary = StreamRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A0D18),
    onPrimaryContainer = Color(0xFFFFD9DE),
    secondary = Color(0xFFB9B9C6),
    onSecondary = Color(0xFF1A1A20),
    secondaryContainer = Color(0xFF26262F),
    onSecondaryContainer = Color(0xFFE4E4EC),
    tertiary = Color(0xFF8FB7FF),
    background = Color(0xFF0A0A0D),
    onBackground = Color(0xFFF3F3F7),
    surface = Color(0xFF111116),
    onSurface = Color(0xFFF3F3F7),
    surfaceVariant = Color(0xFF1B1B22),
    onSurfaceVariant = Color(0xFFB6B6C2),
    surfaceContainer = Color(0xFF15151B),
    surfaceContainerHigh = Color(0xFF1C1C24),
    outline = Color(0xFF2C2C35),
    outlineVariant = Color(0xFF23232B),
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF3A0007),
)

private val LightColors = lightColorScheme(
    primary = StreamRedDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADF),
    onPrimaryContainer = Color(0xFF3F0010),
    secondary = Color(0xFF5F5F6B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5E5EC),
    onSecondaryContainer = Color(0xFF1B1B22),
    tertiary = Color(0xFF245EA8),
    background = Color(0xFFFAFAFC),
    onBackground = Color(0xFF141418),
    surface = Color.White,
    onSurface = Color(0xFF141418),
    surfaceVariant = Color(0xFFF0F0F4),
    onSurfaceVariant = Color(0xFF4B4B55),
    surfaceContainer = Color(0xFFF4F4F7),
    surfaceContainerHigh = Color(0xFFECECF1),
    outline = Color(0xFFD6D6DE),
    outlineVariant = Color(0xFFE6E6EC),
    error = Color(0xFFBA1A1A),
)

private val StreamShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val StreamTypography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 21.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp),
)

@Composable
fun StreamTubeTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = StreamTypography,
        shapes = StreamShapes,
        content = content,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
