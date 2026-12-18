package com.arychord.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arychord.app.music.ChordShape
import com.arychord.app.music.Chords

private val STRINGS = listOf("E", "A", "D", "G", "B", "e")

/** Diagram posisi jari: 6 senar (E A D G B e dari kiri), 5 fret, titik jari bernomor, ○ terbuka, × mati. */
@Composable
fun ChordDiagram(shape: ChordShape?, modifier: Modifier = Modifier) {
    val tm = rememberTextMeasurer()
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(modifier) {
        if (shape == null) return@Canvas
        val w = size.width
        val h = size.height
        val left = w * 0.17f
        val right = w * 0.08f
        val top = h * 0.15f
        val bottom = h * 0.10f
        val gridW = w - left - right
        val gridH = h - top - bottom
        val sx = gridW / 5f
        val fy = gridH / 5f
        val sw = (w * 0.012f).coerceAtLeast(1.5f)
        val r = minOf(sx, fy) * 0.40f

        fun label(text: String, cx: Float, cy: Float, color: Color, sizePx: Float, bold: Boolean = true) {
            val res = tm.measure(
                text,
                TextStyle(color = color, fontSize = sizePx.toSp(), fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
            )
            drawText(res, topLeft = Offset(cx - res.size.width / 2f, cy - res.size.height / 2f))
        }

        // fret & senar
        for (i in 0..5) {
            val y = top + i * fy
            val isNut = i == 0 && shape.baseFret == 1
            drawLine(lineColor, Offset(left, y), Offset(left + gridW, y), strokeWidth = if (isNut) sw * 3.5f else sw)
        }
        for (s in 0..5) {
            val x = left + s * sx
            drawLine(lineColor, Offset(x, top), Offset(x, top + gridH), strokeWidth = sw * (1.5f - s * 0.1f))
        }

        // barre
        val barre = shape.frets.indices
            .filter { shape.fingers[it] == 1 && shape.frets[it] > 0 }
            .groupBy { shape.frets[it] }
            .entries.firstOrNull { it.value.size >= 2 }
        if (barre != null) {
            val row = barre.key - shape.baseFret
            if (row in 0..4) {
                val a = barre.value.min()
                val b = barre.value.max()
                val cy = top + (row + 0.5f) * fy
                drawRoundRect(
                    accent,
                    topLeft = Offset(left + a * sx - r, cy - r),
                    size = Size((b - a) * sx + 2 * r, 2 * r),
                    cornerRadius = CornerRadius(r, r)
                )
                label("1", left + a * sx, cy, Color.White, r * 1.15f)
            }
        }

        // titik jari, ○ dan ×
        for (s in 0..5) {
            val f = shape.frets[s]
            val cx = left + s * sx
            when {
                f > 0 -> {
                    val isBarreString = barre != null && f == barre.key && shape.fingers[s] == 1
                    val row = f - shape.baseFret
                    if (!isBarreString && row in 0..4) {
                        val cy = top + (row + 0.5f) * fy
                        drawCircle(accent, r, Offset(cx, cy))
                        if (shape.fingers[s] > 0) label(shape.fingers[s].toString(), cx, cy, Color.White, r * 1.15f)
                    }
                }
                f == 0 -> drawCircle(muted, r * 0.55f, Offset(cx, top * 0.5f), style = Stroke(sw * 1.4f))
                else -> {
                    val c = Offset(cx, top * 0.5f)
                    val d = r * 0.5f
                    drawLine(muted, c + Offset(-d, -d), c + Offset(d, d), strokeWidth = sw * 1.6f)
                    drawLine(muted, c + Offset(-d, d), c + Offset(d, -d), strokeWidth = sw * 1.6f)
                }
            }
        }

        // nomor fret awal & nama senar
        if (shape.baseFret > 1) label("${shape.baseFret}fr", left * 0.5f, top + fy * 0.5f, muted, w * 0.07f, bold = false)
        for (s in 0..5) label(STRINGS[s], left + s * sx, top + gridH + bottom * 0.55f, muted, w * 0.06f, bold = false)
    }
}

/** Kartu chord: nama + diagram, dengan animasi halus saat chord berganti. */
@Composable
fun ChordCard(name: String?, width: Dp, modifier: Modifier = Modifier, nameSize: Int = 28) {
    val height = width * 1.28f
    AnimatedContent(
        targetState = name,
        modifier = modifier,
        transitionSpec = {
            (fadeIn() + slideInHorizontally { it / 3 }) togetherWith (fadeOut() + slideOutHorizontally { -it / 3 })
        },
        label = "chord"
    ) { n ->
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (n == null) {
                Box(Modifier.width(width).height(height), contentAlignment = Alignment.Center) {
                    Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = nameSize.sp)
                }
            } else {
                val shape = Chords.shape(n)
                Text(n, fontSize = nameSize.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                if (shape != null) {
                    ChordDiagram(shape, Modifier.width(width).height(height))
                } else {
                    Box(Modifier.width(width).height(height), contentAlignment = Alignment.Center) {
                        Text(
                            "Diagram belum tersedia",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
