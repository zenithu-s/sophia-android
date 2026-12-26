package com.sophia.music.ui.chord

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.sophia.music.ui.components.Page
import com.sophia.music.ui.components.PageTitle
import com.sophia.music.ui.components.SectionHeader
import com.sophia.music.ui.theme.Sophia

data class GuitarChord(
    val name: String,
    val frets: IntArray,
    val tab: String,
)

val commonChords = listOf(
    GuitarChord("C", intArrayOf(-1, -1, 0, 2, 3, -1), "0 2 3 0 0 0"),
    GuitarChord("Cm", intArrayOf(3, 1, 0, 2, 3, 0), "x 3 1 0 2 3"),
    GuitarChord("D", intArrayOf(-1, -1, -1, 2, 3, 2), "x x x 2 3 2"),
    GuitarChord("Dm", intArrayOf(-1, -1, -1, 2, 3, 1), "x x x 2 3 1"),
    GuitarChord("E", intArrayOf(0, 4, 3, 2, 0, 0), "0 2 2 1 0 0"),
    GuitarChord("Em", intArrayOf(0, 2, 2, 0, 0, 0), "0 2 2 0 0 0"),
    GuitarChord("F", intArrayOf(1, 3, 3, 2, 1, 1), "1 3 3 2 1 1"),
    GuitarChord("Fm", intArrayOf(1, 3, 1, 2, 1, 1), "1 3 1 2 1 1"),
    GuitarChord("G", intArrayOf(3, 0, 2, 1, 0, 3), "3 2 0 0 1 3"),
    GuitarChord("Gm", intArrayOf(3, 5, 4, 4, 3, 3), "3 5 4 4 3 3"),
    GuitarChord("A", intArrayOf(0, 0, 2, 2, 2, 0), "x 0 2 2 2 0"),
    GuitarChord("Am", intArrayOf(0, 0, 2, 1, 0, 0), "x 0 2 1 0 0"),
    GuitarChord("B", intArrayOf(2, 1, 2, 1, 2, 2), "2 1 2 1 2 2"),
    GuitarChord("Bm", intArrayOf(2, 4, 3, 2, 2, 2), "2 4 3 2 2 2"),
    GuitarChord("Bb", intArrayOf(1, 3, 3, 1, 1, 1), "1 3 3 1 1 1"),
)

@Composable
fun ChordScreen() {
    var selected by remember { mutableStateOf(commonChords[0]) }

    Page {
        PageTitle(text = "Guitar Chords")
        Spacer(Modifier.height(16.dp))
        SectionHeader(title = "Chord Library")
        LazyColumn {
            items(commonChords, key = { it.name }) { chord ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected = chord }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = chord.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (chord == selected) Sophia.accent else Sophia.fg0,
                        modifier = Modifier.width(48.dp),
                    )
                    Text(
                        text = chord.tab,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Sophia.fg2,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader(title = "Selected Chord")
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ChordDiagram(selected)
            Spacer(Modifier.height(8.dp))
            Text(text = "Tab: ${selected.tab}", style = MaterialTheme.typography.labelLarge, color = Sophia.fg2)
        }
    }
}

@Composable
private fun ChordDiagram(chord: GuitarChord) {
    val accent = Sophia.accent
    val fg0 = Sophia.fg0
    val fg2 = Sophia.fg2

    Canvas(modifier = Modifier.size(280.dp, 160.dp)) {
        val stringSpacing = size.width / 6f
        val fretHeight = size.height / 5f

        for (fret in 1..5) {
            val y = fret * fretHeight
            drawLine(
                color = Color.White.copy(alpha = 0.3f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 2f,
            )
        }
        for (s in 0..5) {
            val x = s * stringSpacing + stringSpacing / 2f
            drawLine(
                color = Color.White.copy(alpha = 0.5f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 2f,
            )
        }
        drawLine(
            color = Color.White,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 4f,
        )
        for (s in 0..5) {
            val x = s * stringSpacing + stringSpacing / 2f
            if (chord.frets[s] == -1) {
                drawCircle(
                    color = accent,
                    radius = stringSpacing / 4f,
                    center = Offset(x, fretHeight / 2f),
                    style = Stroke(width = 2f),
                )
            }
        }
        for (s in 0..5) {
            val fret = chord.frets[s]
            if (fret > 0) {
                val x = s * stringSpacing + stringSpacing / 2f
                val y = (fret - 1) * fretHeight + fretHeight / 2f
                drawCircle(
                    color = Color.White,
                    radius = stringSpacing / 5f,
                    center = Offset(x, y),
                )
            } else if (fret == 0) {
                val x = s * stringSpacing + stringSpacing / 2f
                drawLine(
                    color = Color.Red,
                    start = Offset(x - 6f, fretHeight / 2f - 6f),
                    end = Offset(x + 6f, fretHeight / 2f + 6f),
                    strokeWidth = 2f,
                )
                drawLine(
                    color = Color.Red,
                    start = Offset(x + 6f, fretHeight / 2f - 6f),
                    end = Offset(x - 6f, fretHeight / 2f + 6f),
                    strokeWidth = 2f,
                )
            }
        }
    }
}
