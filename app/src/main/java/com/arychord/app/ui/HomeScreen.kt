package com.arychord.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arychord.app.app

private val IDEAS = listOf(
    "lagu akustik pop Indonesia",
    "lagu galau gitar",
    "lagu barat populer akustik",
    "lagu kenangan 2000an",
    "lagu rohani gitar",
    "lagu mudah untuk pemula gitar"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onSearch: (String) -> Unit,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit,
    vm: LibraryViewModel = viewModel()
) {
    val prefs = LocalContext.current.app.prefs
    var q by rememberSaveable { mutableStateOf("") }
    val recent by vm.recent.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val searches by vm.searches.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("ARYCHORD", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Text(
                    "Belajar gitar: cari lagu, ikuti lirik, lihat chord dan posisi jari.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Judul lagu, penyanyi, atau link YouTube") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (q.isNotBlank()) onSearch(q) })
            )
        }
        if (prefs.apiKey.isBlank()) item { KeyCard(onSettings) }

        item {
            Column {
                Text("Ide pencarian", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    IDEAS.forEach { AssistChip(onClick = { onSearch(it) }, label = { Text(it) }) }
                }
            }
        }
        if (searches.isNotEmpty()) item {
            Column {
                Text("Pencarian terakhir", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    searches.take(8).forEach { AssistChip(onClick = { onSearch(it.query) }, label = { Text(it.query) }) }
                }
            }
        }
        if (recent.isNotEmpty()) {
            item { Text("Terakhir diputar", fontWeight = FontWeight.Bold) }
            items(recent.take(6), key = { "r" + it.videoId }) { s ->
                SongRow(s.title, s.channel, s.thumbnail, onClick = { onOpen(s.videoId) }) {
                    IconButton(onClick = { vm.toggleFavorite(s) }) {
                        Icon(
                            if (s.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (s.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (favs.isNotEmpty()) {
            item { Text("Favorit", fontWeight = FontWeight.Bold) }
            items(favs.take(6), key = { "f" + it.videoId }) { s ->
                SongRow(s.title, s.channel, s.thumbnail, onClick = { onOpen(s.videoId) })
            }
        }
    }
}
