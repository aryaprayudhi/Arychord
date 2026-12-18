package com.arychord.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arychord.app.app

@Composable
fun SettingsScreen(vm: LibraryViewModel = viewModel()) {
    val prefs = LocalContext.current.app.prefs
    var key by remember { mutableStateOf(prefs.apiKey) }
    var show by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Setelan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Text("API key YouTube (gratis)", fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = key,
            onValueChange = { key = it; saved = false },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("AIza…") },
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { show = !show }) {
                    Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Tampilkan")
                }
            }
        )
        Button(onClick = { prefs.setApiKey(key); saved = true }) { Text(if (saved) "Tersimpan ✓" else "Simpan key") }
        Text(
            "Cara mendapat key (sekali saja, gratis):\n" +
                "1. Buka console.cloud.google.com dan masuk dengan akun Google.\n" +
                "2. Buat project baru.\n" +
                "3. Menu APIs & Services → Library → cari \"YouTube Data API v3\" → Enable.\n" +
                "4. APIs & Services → Credentials → Create credentials → API key.\n" +
                "5. Salin key, tempel di atas, lalu Simpan.\n\n" +
                "Kuota gratis 10.000 unit/hari; satu pencarian = 100 unit (≈ 100 pencarian per hari). " +
                "Key hanya disimpan di HP ini dan hanya dikirim ke Google. Tanpa key, kamu tetap bisa memutar lagu dengan menempelkan link YouTube di kolom cari.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("Tampilan", fontWeight = FontWeight.Bold)
        Text("Ukuran teks lirik: ${(prefs.textScale * 100).toInt()}%")
        Slider(value = prefs.textScale, onValueChange = { prefs.setTextScale(it) }, valueRange = 0.7f..2.0f)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Layar tetap menyala saat bermain")
            Switch(checked = prefs.keepScreenOn, onCheckedChange = { prefs.setKeepScreenOn(it) })
        }

        Text("Data", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.clearSearches() }) { Text("Hapus riwayat cari") }
            OutlinedButton(onClick = { vm.clearHistory() }) { Text("Hapus riwayat lagu") }
        }

        Text("Tentang", fontWeight = FontWeight.Bold)
        Text(
            "ARYCHORD gratis, tanpa iklan, tanpa pelacak. Video diputar lewat pemutar resmi YouTube (IFrame). " +
                "Lirik berasal dari LRCLIB (lrclib.net). Chord hasil analisis audio adalah perkiraan; " +
                "koreksi lewat editor chord di layar pemutar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
