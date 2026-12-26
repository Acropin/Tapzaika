package com.acropin.owner.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.acropin.owner.data.model.dishImage

@Composable
internal fun DishImage(model: Any?, name: String) {
    val source = if (model is String) model.dishImage().ifEmpty { null } else model
    var loaded by remember(source) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        if (!loaded) {
            val position = rememberInfiniteTransition(label = "Dish placeholder").animateFloat(
                -1f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "Shimmer"
            )
            Box(Modifier.fillMaxSize().drawBehind {
                val x = size.width * position.value
                val grey = Color(0xFFE5E7EB)
                drawRect(Brush.linearGradient(listOf(grey, Color(0xFFF5F6F8), grey),
                    Offset(x, 0f), Offset(x + size.width, 0f)))
            })
        }
        if (source != null) AsyncImage(model = source, contentDescription = name,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            onSuccess = { loaded = true }, onError = { loaded = false })
    }
}
