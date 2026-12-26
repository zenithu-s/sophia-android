package com.sophia.music.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Liquid glass surface: a translucent, subtly graded card with a hairline border.
 * When [glass] is off it falls back to an opaque bg1 surface.
 */
@Composable
fun Glass(glass: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val surface = if (glass) {
        Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1C1C1E).copy(alpha = 0.82f),
                        Color(0xFF1C1C1E).copy(alpha = 0.72f),
                    ),
                ),
            )
            .border(
            width = 0.5.dp,
            color = Color(0xFF38383A).copy(alpha = 0.5f),
            shape = RoundedCornerShape(14.dp),
        )
            .clip(RoundedCornerShape(14.dp))
    } else {
        modifier.background(Color(0xFF1C1C1E))
            .clip(RoundedCornerShape(14.dp))
    }
    Box(
        modifier = surface,
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** A thinner glass row for grouped lists and sheets. */
@Composable
fun GlassRow(glass: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val surface = if (glass) {
        Modifier
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF2C2C2E).copy(alpha = 0.75f),
                        Color(0xFF2C2C2E).copy(alpha = 0.6f),
                    ),
                ),
            )
            .border(
            width = 0.5.dp,
            color = Color(0xFF38383A).copy(alpha = 0.4f),
            shape = RoundedCornerShape(10.dp),
        )
            .clip(RoundedCornerShape(10.dp))
    } else {
        modifier.background(Color(0xFF2C2C2E))
            .clip(RoundedCornerShape(10.dp))
    }
    Box(
        modifier = surface,
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
