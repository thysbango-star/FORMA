package com.rovian.forma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun FormaApp() {
    Box(Modifier.fillMaxSize().background(Color(0xFF080B12)), contentAlignment = Alignment.Center) {
        Text("Rovian", color = Color(0xFFF5F7FA))
    }
}
