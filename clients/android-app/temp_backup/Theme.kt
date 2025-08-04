package com.geoattendance.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable

@Composable
fun GeoAttendanceTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = lightColorScheme(),
        content = content
    )
}