package com.arychord.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arychord.app.app
import com.arychord.app.data.Net
import com.arychord.app.data.Prefs
import com.arychord.app.findActivity
import com.arychord.app.music.Chords
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

private val QUICK = listOf(
    "C", "D", "E", "F", "G", "A", "B", "Am", "Bm", "Cm", "Dm", "Em", "Fm", "Gm",
    "C7", "D7", "E7", "G7", "A7", "B7", "Cmaj7", "Fmaj7", "F#m", "Bb"
)
private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f)

private fun rateFor(s: Float) = when (s) {
    0.5f -> PlayerConstants.PlaybackRate.RATE_0_5
    0.75f -> PlayerConstants.PlaybackRate.RATE_0_75
    1.25f -> PlayerConstants.PlaybackRate.RATE_1_25
    1.5f -> PlayerConstants.PlaybackRate.RATE_1_5
    else -> PlayerConstants.PlaybackRate.RATE_1
}

private fun fmt(t: Float): String {
    val m = (t / 60).toInt()
    val s = t - m * 60
    return "%d:%04.1f".format(m, s)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(onBack: () -> Unit, vm: PlayerViewModel = viewModel()) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val prefs = ctx.app.prefs
    val lifecycleOwner = LocalLifecycleOwner.current

    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }

    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.analyze(uri)
    }

    BackHandler(fullscreen) { fullscreen = false }

    DisposableEffect(fullscreen) {
        val window = ctx.findActivity()?.window
        if (window != null) {
            val c = WindowCompat.getInsetsController(window, view)
            if (fullscreen) {
                c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                c.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                c.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (window != null) WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(prefs.keepScreenOn) {
        view.keepScreenOn = prefs.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(player, vm.speed) { player?.setPlaybackRate(rateFor(vm.speed)) }

    val seekAudio: (Float) -> Unit = { t -> player?.seekTo(t.coerceAtLeast(0f)) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (!fullscreen) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
                Text(
                    vm.song?.title ?: "…",
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = { vm.toggleFavorite() }) {
                    val fav = vm.song?.isFavorite == true
                    Icon(
                        if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        "Favorit",
                        tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { fullscreen = true }) { Icon(Icons.Filled.Fullscreen, "Layar penuh") }
            }
        }

        // Video + (saat layar penuh) panel chord di sampingnya. Kotak video selalu di posisi yang sama
        // supaya pemutar tidak dibuat ulang ketika mode berganti.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .then(if (fullscreen) Modifier.width(180.dp).padding(8.dp) else Modifier.weight(1f))
                    .aspectRatio(16 / 9f)
                    .background(Color.Black)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { c ->
                        YouTubePlayerView(c).apply {
                            lifecycleOwner.lifecycle.addObserver(this)
                            addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
                                override fun onReady(youTubePlayer: YouTubePlayer) {
                                    player = youTubePlayer
                                    youTubePlayer.loadVideo(vm.videoId, 0f)
                                }

                                override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                                    val seek = vm.onPosition(second)
                                    if (seek != null) youTubePlayer.seekTo(seek)
                                }

                                override fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float) {
                                    vm.duration = duration
                                }

                                override fun onStateChange(
                                    youTubePlayer: YouTubePlayer,
                                    state: PlayerConstants.PlayerState
                                ) {
                                    isPlaying = state == PlayerConstants.PlayerState.PLAYING
                                    if (isPlaying) {
                                        vm.playerError = null
                                        youTubePlayer.setPlaybackRate(rateFor(vm.speed))
                                    }
                                }

                                override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
                                    vm.playerError = when (error) {
                                        PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ->
                                            "Pemilik video tidak mengizinkan diputar di aplikasi lain. Pilih video lain."
                                        PlayerConstants.PlayerError.VIDEO_NOT_FOUND ->
                                            "Video tidak ditemukan atau sudah dihapus."
                                        else -> "Video gagal diputar (${error.name})."
                                    }
                                }
                            })
                        }
                    },
                    onRelease = { v ->
                        lifecycleOwner.lifecycle.removeObserver(v)
                        v.release()
                    }
                )
            }
            if (fullscreen) {
                ChordPanel(vm, compact = true, onEdit = { showEditor = true }, modifier = Modifier.weight(1f).padding(end = 4.dp))
                IconButton(onClick = { fullscreen = false }) { Icon(Icons.Filled.FullscreenExit, "Keluar layar penuh") }
            }
        }

        vm.playerError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        if (!fullscreen) {
            ChordPanel(
                vm, compact = false, onEdit = { showEditor = true },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LyricsArea(
                vm = vm,
                scale = prefs.textScale,
                onSeekLyric = { t -> seekAudio(t - vm.offsetMs / 1000f) },
                onSeekAudio = seekAudio,
                onFindLyrics = { showLyrics = true }
            )
        }

        ControlsBar(
            vm = vm,
            prefs = prefs,
            isPlaying = isPlaying,
            onPlayPause = { if (isPlaying) player?.pause() else player?.play() },
            onEdit = { showEditor = true },
            onLyrics = { showLyrics = true }
        )
    }

    if (showEditor) {
        ChordEditorDialog(
            vm = vm,
            onPickAudio = { pickAudio.launch(arrayOf("audio/*")) },
            onSeek = seekAudio,
            onDismiss = { showEditor = false }
        )
    }
    if (showLyrics) LyricsSearchDialog(vm) { showLyrics = false }
}

@Composable
private fun ChordPanel(vm: PlayerViewModel, compact: Boolean, onEdit: () -> Unit, modifier: Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
        if (vm.events.isEmpty()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Belum ada chord untuk lagu ini", fontWeight = FontWeight.Bold)
                if (!compact) {
                    Text(
                        "Deteksi dari file audio lagu, atau tandai manual sambil mendengarkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onEdit) { Text("Tambah / deteksi chord") }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Sekarang", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChordCard(vm.currentChord, width = if (compact) 84.dp else 132.dp, nameSize = if (compact) 20 else 28)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Berikutnya", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChordCard(vm.nextChord, width = if (compact) 60.dp else 84.dp, nameSize = 18)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricsArea(
    vm: PlayerViewModel,
    scale: Float,
    onSeekLyric: (Float) -> Unit,
    onSeekAudio: (Float) -> Unit,
    onFindLyrics: () -> Unit
) {
    val state = rememberLazyListState()
    val active = vm.activeLine
    val lines = vm.display

    LaunchedEffect(active) {
        if (active >= 0 && !state.isScrollInProgress) state.animateScrollToItem((active - 1).coerceAtLeast(0))
    }

    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (lines.isEmpty() || !vm.lyricsSynced) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vm.lyricsStatus.isNotEmpty()) {
                        Text(vm.lyricsStatus, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    if (vm.searchingLyrics) LinearProgressIndicator(Modifier.fillMaxWidth())
                    OutlinedButton(onClick = onFindLyrics) { Text("Cari lirik manual") }
                }
            }
        }
        if (!vm.lyricsSynced && vm.events.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Timeline chord", fontWeight = FontWeight.Bold)
                    val activeEvent = vm.events.lastOrNull { it.t <= vm.position }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        vm.events.forEach { e ->
                            FilterChip(
                                selected = e == activeEvent,
                                onClick = { onSeekAudio(e.t) },
                                label = { Text("${fmt(e.t)}  ${Chords.transpose(e.name, vm.transpose)}") }
                            )
                        }
                    }
                }
            }
        }
        itemsIndexed(lines) { i, l ->
            LyricLineView(l, i == active, scale) { l.time?.let(onSeekLyric) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricLineView(l: DisplayLine, active: Boolean, scale: Float, onClick: () -> Unit) {
    val alpha by animateFloatAsState(if (active) 1f else 0.55f, label = "lineAlpha")
    val textColor = MaterialTheme.colorScheme.onBackground.copy(alpha = alpha)
    val size = (20f * scale).sp
    val hasChords = l.words.any { it.chord != null }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent
    ) {
        if (hasChords) {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                l.words.forEach { w ->
                    Column {
                        Text(
                            w.chord ?: " ",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = size * 0.8f
                        )
                        Text(
                            w.text,
                            color = textColor,
                            fontSize = size,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        } else {
            Text(
                l.words.joinToString(" ") { it.text }.ifBlank { "♪" },
                color = textColor,
                fontSize = size,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

// --- Kontrol ------------------------------------------------------------------------------------

@Composable
private fun ControlsBar(
    vm: PlayerViewModel,
    prefs: Prefs,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onEdit: () -> Unit,
    onLyrics: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledIconButton(onClick = onPlayPause) {
            Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (isPlaying) "Jeda" else "Putar")
        }
        Group("Transpos") {
            Mini(Icons.Filled.Remove, "Turun") { vm.changeTranspose(-1) }
            Text(if (vm.transpose > 0) "+${vm.transpose}" else "${vm.transpose}", Modifier.width(30.dp), fontWeight = FontWeight.Bold)
            Mini(Icons.Filled.Add, "Naik") { vm.changeTranspose(1) }
        }
        Group("Sinkron lirik (− lambat, + cepat)") {
            Mini(Icons.Filled.Remove, "Lirik lebih lambat") { vm.nudgeOffset(-100) }
            Text("%+.1fs".format(vm.offsetMs / 1000f), Modifier.width(48.dp), fontWeight = FontWeight.Bold)
            Mini(Icons.Filled.Add, "Lirik lebih cepat") { vm.nudgeOffset(100) }
        }
        Group("Tempo lagu") {
            val i = SPEEDS.indexOf(vm.speed).let { if (it < 0) 2 else it }
            Mini(Icons.Filled.Remove, "Lebih lambat") { vm.setSpeed(SPEEDS[(i - 1).coerceAtLeast(0)]) }
            Text("${vm.speed}×", Modifier.width(40.dp), fontWeight = FontWeight.Bold)
            Mini(Icons.Filled.Add, "Lebih cepat") { vm.setSpeed(SPEEDS[(i + 1).coerceAtMost(SPEEDS.lastIndex)]) }
        }
        Group("Loop") {
            TxtBtn("A") { vm.markLoopA() }
            TxtBtn("B") { vm.markLoopB() }
            Mini(Icons.Filled.Repeat, "Aktifkan loop", active = vm.loopOn) { vm.toggleLoop() }
            Mini(Icons.Filled.Close, "Hapus loop") { vm.clearLoop() }
            val a = vm.loopA
            if (a != null) {
                Text(
                    "${fmt(a)}" + (vm.loopB?.let { " → ${fmt(it)}" } ?: ""),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        Group("Metronom (BPM)") {
            Mini(if (vm.metronomeOn) Icons.Filled.Stop else Icons.Filled.PlayArrow, "Metronom", active = vm.metronomeOn) { vm.toggleMetronome() }
            Mini(Icons.Filled.Remove, "BPM turun") { vm.changeBpm(-5) }
            Text("${vm.bpm}", Modifier.width(36.dp), fontWeight = FontWeight.Bold)
            Mini(Icons.Filled.Add, "BPM naik") { vm.changeBpm(5) }
        }
        Group("Ukuran teks") {
            Mini(Icons.Filled.Remove, "Kecil") { prefs.setTextScale(prefs.textScale - 0.1f) }
            Text("${(prefs.textScale * 100).toInt()}%", Modifier.width(44.dp), fontWeight = FontWeight.Bold)
            Mini(Icons.Filled.Add, "Besar") { prefs.setTextScale(prefs.textScale + 0.1f) }
        }
        Group("Chord & lirik") {
            TxtBtn("Editor chord", onEdit)
            TxtBtn("Cari lirik", onLyrics)
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable RowScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, content = content)
        }
    }
}

@Composable
private fun Mini(icon: ImageVector, desc: String, active: Boolean = false, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(icon, desc, tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun TxtBtn(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(text) }
}

// --- Dialog -------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChordEditorDialog(
    vm: PlayerViewModel,
    onPickAudio: () -> Unit,
    onSeek: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var custom by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai") } },
        title = { Text("Editor chord") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Posisi lagu sekarang: ${fmt(vm.position)}", fontWeight = FontWeight.Bold)

                OutlinedButton(onClick = onPickAudio, enabled = !vm.analyzing) { Text("Deteksi dari file audio…") }
                Text(
                    "Pilih file audio lagu yang sama (mp3/m4a/wav) dari HP. Hasilnya perkiraan, bukan jaminan 100% — koreksi manual bila perlu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (vm.analyzing) {
                    LinearProgressIndicator(progress = { vm.progress }, modifier = Modifier.fillMaxWidth())
                    Text("Menganalisis… ${(vm.progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                }
                vm.analysisMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }

                HorizontalDivider()
                Text("Tandai manual: ketuk chord saat lagu memainkannya.", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QUICK.forEach { c -> AssistChip(onClick = { vm.addChordHere(c) }, label = { Text(c) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = custom,
                        onValueChange = { custom = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Chord lain, mis. F#m7") }
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { vm.addChordHere(custom); custom = "" }, enabled = custom.isNotBlank()) { Text("Tambah") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.Center) {
                    Text("Geser semua chord:", Modifier.padding(top = 12.dp))
                    TxtBtn("−0.1s") { vm.shiftChords(-0.1f) }
                    TxtBtn("+0.1s") { vm.shiftChords(0.1f) }
                    TxtBtn("Hapus semua") { vm.clearEvents() }
                }

                HorizontalDivider()
                if (vm.events.isEmpty()) {
                    Text("Belum ada chord.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    vm.events.forEach { e ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onSeek(e.t) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(fmt(e.t), Modifier.width(64.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Chords.transpose(e.name, vm.transpose), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            IconButton(onClick = { vm.removeEvent(e) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Filled.Delete, "Hapus")
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun LyricsSearchDialog(vm: PlayerViewModel, onDismiss: () -> Unit) {
    var q by remember { mutableStateOf(Net.cleanTitle(vm.song?.title.orEmpty())) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        title = { Text("Cari lirik (LRCLIB)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(q, { q = it }, Modifier.weight(1f), singleLine = true)
                    IconButton(onClick = { vm.findLyrics(q, autoApply = false) }) { Icon(Icons.Filled.Search, "Cari") }
                }
                if (vm.searchingLyrics) LinearProgressIndicator(Modifier.fillMaxWidth())
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    if (vm.lyricResults.isEmpty() && !vm.searchingLyrics) {
                        Text("Tekan ikon cari. Pilih hasil yang bertanda ✓ timestamp agar lirik berjalan otomatis.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    vm.lyricResults.take(30).forEach { r ->
                        Column(
                            Modifier.fillMaxWidth()
                                .clickable { vm.applyLyrics(r); onDismiss() }
                                .padding(vertical = 8.dp)
                        ) {
                            Text("${r.artist} – ${r.title}", fontWeight = FontWeight.Bold)
                            Text(
                                (if (r.synced.isNotBlank()) "Bertimestamp ✓" else "Tanpa timestamp") +
                                    " • " + fmt(r.duration.toFloat()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    )
}
