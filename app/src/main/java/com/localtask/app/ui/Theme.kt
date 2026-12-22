package com.localtask.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.localtask.app.core.Priority
import java.time.LocalDate
import java.time.format.DateTimeFormatter

val Amber = Color(0xFFD97706)
val Indigo = Color(0xFF6366F1)

fun Priority.color(): Color = when (this) {
    Priority.HIGH -> Color(0xFFDC2626)
    Priority.NORMAL -> Amber
    Priority.LOW -> Color(0xFF16A34A)
}

fun Priority.label(): String = name.lowercase().replaceFirstChar { it.uppercase() }

fun formatDay(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("MMM d"))

@Composable
fun LocalTaskTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF9B9CF6))
    else lightColorScheme(primary = Color(0xFF5B5BD6))
    MaterialTheme(colorScheme = scheme, content = content)
}
