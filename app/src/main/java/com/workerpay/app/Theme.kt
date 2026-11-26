package com.workerpay.app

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
 * الهوية البصرية الجديدة — طابع أندرويد حديث (Material You):
 * - أخضر زمردي أساسي عصري بدل الأخضر الغامق القديم
 * - سطوح فاتحة (surface) مع كونتينر ناعم للكروت
 * - كروت مدورة بزوايا كبيرة (24dp) زي تطبيقات جوجل الحديثة
 * - خط عربي واضح بأحجام مريحة (خارجCompose الافتراضي الكبير)
 */

// ————— لوحة الألوان الفاتحة —————
private val LightColors = lightColorScheme(
    primary = Color(0xFF00A86B),               // أخضر زمردي
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8F7DD),      // أخضر فاتح للشرائح المميزة
    onPrimaryContainer = Color(0xFF00391F),
    secondary = Color(0xFF4C6357),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFE9D9),
    onSecondaryContainer = Color(0xFF0A1F16),
    tertiary = Color(0xFF2E6AE6),               // أزرق للعناصر المعلوماتية
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDBE2FF),
    onTertiaryContainer = Color(0xFF00174A),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7FBF5),             // خلفية بمسحة خضراء ناعمة
    onBackground = Color(0xFF171D19),
    surface = Color(0xFFF7FBF5),
    onSurface = Color(0xFF171D19),
    surfaceVariant = Color(0xFFDBE5DD),
    onSurfaceVariant = Color(0xFF404943),
    outline = Color(0xFF707973),
    outlineVariant = Color(0xFFBFC9C1)
)

// ————— لوحة الألوان الغامقة —————
private val DarkColors = darkColorScheme(
    primary = Color(0xFF5DD698),
    onPrimary = Color(0xFF003922),
    primaryContainer = Color(0xFF005231),
    onPrimaryContainer = Color(0xFFC8F7DD),
    secondary = Color(0xFFB3CCBC),
    onSecondary = Color(0xFF1F3327),
    secondaryContainer = Color(0xFF364B3D),
    onSecondaryContainer = Color(0xFFCFE9D9),
    tertiary = Color(0xFFB4C4FF),
    onTertiary = Color(0xFF122B78),
    tertiaryContainer = Color(0xFF2B4290),
    onTertiaryContainer = Color(0xFFDBE2FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1512),
    onBackground = Color(0xFFDFE4DF),
    surface = Color(0xFF0F1512),
    onSurface = Color(0xFFDFE4DF),
    surfaceVariant = Color(0xFF404943),
    onSurfaceVariant = Color(0xFFBFC9C1),
    outline = Color(0xFF89938D),
    outlineVariant = Color(0xFF404943)
)

/** زوايا الكروت والأزرار — كبيرة ناعمة زي تطبيقات Android 14+ */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun WorkerPayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = AppShapes,
        content = content
    )
}
