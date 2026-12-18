package com.arychord.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arychord.app.music.Chords
import com.arychord.app.music.Notes
import com.arychord.app.music.describe

private val QUALITIES = listOf(
    "Mayor" to "", "Minor" to "m", "7" to "7", "m7" to "m7", "maj7" to "maj7",
    "sus2" to "sus2", "sus4" to "sus4", "dim" to "dim", "5 (power)" to "5"
)
private val POPULAR = listOf("C", "D", "E", "F", "G", "A", "B", "Am", "Bm", "Dm", "Em", "C7", "D7", "G7", "A7", "E7")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChordsScreen() {
    var root by rememberSaveable { mutableStateOf("C") }
    var qual by rememberSaveable { mutableStateOf("") }
    val name = root + qual
    val shape = remember(name) { Chords.shape(name) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Diagram Chord", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ChordCard(name, width = 200.dp, nameSize = 36)
                if (shape != null) {
                    Text(
                        shape.describe(),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                Text(
                    "Angka di titik = jari (1 telunjuk, 2 tengah, 3 manis, 4 kelingking).  ○ senar terbuka  ✕ jangan dimainkan.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        Text("Nada dasar", fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Notes.SHARP.forEach { n ->
                FilterChip(selected = root == n, onClick = { root = n }, label = { Text(n) })
            }
        }

        Text("Jenis chord", fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QUALITIES.forEach { (label, q) ->
                FilterChip(selected = qual == q, onClick = { qual = q }, label = { Text(label) })
            }
        }

        Text("Chord populer", fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            POPULAR.forEach { c ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val p = Chords.parse(c)
                            if (p != null) {
                                root = Notes.SHARP[p.root]
                                qual = c.removePrefix(c.take(if (c.length > 1 && c[1] == '#') 2 else 1))
                            }
                        }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ChordCard(c, width = 78.dp, nameSize = 16)
                }
            }
        }
    }
}
