package com.sophia.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The Sophia mark, drawn on a 1024 grid: an "S" whose top end carries a note
 * head, fitted to the letter's own square. Same structure as the launcher icon.
 */
@Composable
fun Mark(modifier: Modifier = Modifier, size: Dp = 28.dp, ink: Brush = MarkInk) {
    Canvas(modifier.size(size)) {
        val box = 660f
        val s = this.size.minDimension / box
        scale(s, s, pivot = Offset.Zero) {
            translate(-210f, -165f) {
                val stroke = Stroke(width = 84f, cap = StrokeCap.Round)
                val letter = Path().apply {
                    moveTo(640f, 400f)
                    cubicTo(640f, 270f, 350f, 270f, 350f, 400f)
                    cubicTo(350f, 500f, 640f, 460f, 640f, 660f)
                    cubicTo(640f, 790f, 350f, 790f, 350f, 660f)
                    moveTo(640f, 400f)
                    lineTo(640f, 250f)
                }
                drawPath(letter, ink, style = stroke)
                rotate(-20f, pivot = Offset(640f, 272f)) {
                    drawOval(ink, topLeft = Offset(550f, 200f), size = Size(180f, 144f))
                }
            }
        }
    }
}

val MarkInk = Brush.linearGradient(
    0f to Color(0xFFFFFFFF),
    0.55f to Color(0xFFD9E6FF),
    1f to Color(0xFF9DB4FF),
    start = Offset(300f, 800f),
    end = Offset(700f, 240f),
)
