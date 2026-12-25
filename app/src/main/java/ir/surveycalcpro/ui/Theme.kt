package ir.surveycalcpro.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0E0F12)
val SurfaceDark = Color(0xFF17191E)
val KeyDark = Color(0xFF22252C)
val KeyFunc = Color(0xFF2B2F38)
val KeyOp = Color(0xFF33404F)
val Accent = Color(0xFFFF9F1C)
val TextMain = Color(0xFFF5F6F8)
val TextDim = Color(0xFF8C93A0)
val KeyRed = Color(0xFF4A2C2C)

private val scheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color.Black,
    background = Bg,
    onBackground = TextMain,
    surface = SurfaceDark,
    onSurface = TextMain,
    surfaceVariant = KeyDark,
    onSurfaceVariant = TextMain,
    secondary = TextDim
)

@Composable
fun SurveyCalcTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
