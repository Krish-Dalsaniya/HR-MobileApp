package com.company.hr_mobile_app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AppColors {
    val PrimaryColor = Color(0xFF1E3A8A)
    val PrimaryLight = Color(0xFF2563EB)
    val SecondaryColor = Color(0xFF0D9488)
    val SurfaceBg = Color(0xFFF1F5F9)
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF64748B)
    val BorderColor = Color(0xFFE2E8F0)
    val InputFill = Color(0xFFF8FAFC)
    val InputBorder = Color(0xFFCBD5E1)
    val SlateAction = Color(0xFF334155)
}

private val LightColorScheme = lightColorScheme(
    primary = AppColors.PrimaryColor,
    secondary = AppColors.SecondaryColor,
    background = AppColors.SurfaceBg,
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = AppColors.TextPrimary,
    onSurface = AppColors.TextPrimary,
)

@Composable
fun HrMobileTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        content = content,
    )
}
