package com.example.smsforwarder.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun SmsForwarderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF2563EB),
            secondary = Color(0xFF475569),
            background = Color(0xFFF6F7F9),
            surface = Color(0xFFFFFFFF)
        ),
        content = content
    )
}
