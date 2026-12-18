# ARYCHORD — belajar gitar (Android, gratis, tanpa iklan)

Cari lagu YouTube → lirik berjalan otomatis → chord tampil di atas kata → diagram posisi jari mengikuti chord aktif.
Kotlin + Jetpack Compose + Room (MVVM), Android 13+ (minSdk 33). Tanpa iklan, tanpa pelacak.

## Cara kerja (jujur)
| Fitur | Sumber | Catatan |
|---|---|---|
| Cari lagu | YouTube Data API v3 | Butuh API key gratis milik kamu (lihat bawah). Tanpa key, tempel link YouTube di kolom cari. |
| Putar video | YouTube IFrame Player (resmi) | Audio YouTube tidak diunduh/diekstrak. |
| Lirik + timestamp | LRCLIB (lrclib.net) | Gratis tanpa key. Tidak semua lagu ada; bisa cari manual. |
| Chord | (a) deteksi dari **file audio lokal** pilihan kamu, (b) tandai manual | Deteksi = perkiraan (chromagram + templat mayor/minor + Viterbi), **bukan 100% akurat**. Tidak ada chord acak/palsu. |
| Diagram jari | Kamus bentuk chord di aplikasi | Chord ekstensi (add9, aug, 9, dst.) disederhanakan dan diberi tanda ≈. |

Chord disimpan per lagu di HP, jadi cukup dibuat sekali.

## Membuka & menjalankan
1. Pasang Android Studio (Ladybug atau lebih baru, JDK 17).
2. File → Open → pilih folder `ARYCHORD`. Tunggu Gradle sync (butuh internet).
3. Colok HP (USB debugging aktif) atau emulator Android 13+, lalu Run ▶.

## API key YouTube (gratis, sekali saja)
1. console.cloud.google.com → buat project.
2. APIs & Services → Library → **YouTube Data API v3** → Enable.
3. Credentials → Create credentials → **API key**.
4. Di aplikasi: Setelan → tempel key → Simpan.

Kuota gratis 10.000 unit/hari; 1 pencarian = 100 unit (≈ 100 pencarian/hari).

## Build APK debug
- Android Studio: Build → Build Bundle(s)/APK(s) → Build APK(s).
- Terminal: `gradle assembleDebug` (atau `./gradlew assembleDebug` setelah Android Studio membuat wrapper).
  Hasil: `app/build/outputs/apk/debug/app-debug.apk`.
- **Tanpa Android Studio:** upload folder ini ke repo GitHub, lalu buka tab *Actions* → *Build APK* → Run workflow. APK debug muncul di *Artifacts* (gratis).

## Build APK release
1. Buat keystore: `keytool -genkey -v -keystore arychord.jks -keyalg RSA -keysize 2048 -validity 10000 -alias arychord`
2. Buat `keystore.properties` di folder root:
   ```
   storeFile=arychord.jks
   storePassword=...
   keyAlias=arychord
   keyPassword=...
   ```
3. `gradle assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.
   (Tanpa `keystore.properties`, release ditandatangani kunci debug — cukup untuk dipakai sendiri.)

## Cara pakai Player
- Lirik bertimestamp otomatis dimuat; baris aktif disorot dan digulir. Ketuk baris untuk lompat.
- **Chord**: tombol *Editor chord* → *Deteksi dari file audio* (pilih mp3/m4a lagu yang sama), atau ketuk chord saat lagu memainkannya untuk menandai waktunya. Chord bisa dihapus/digeser.
- **Sinkron lirik** menggeser lirik terhadap audio (− = lirik lebih lambat, + = lebih cepat).
- Transpos, tempo (0.5×–1.5×), loop A–B, metronom BPM, ukuran teks, layar penuh tersedia di bar kontrol.

## Struktur
```
app/src/main/java/com/arychord/app/
  data/   Db.kt (Room) · Net.kt (YouTube, LRCLIB) · Prefs.kt
  music/  Chords.kt (parser, transpose, bentuk jari) · Lrc.kt
  audio/  ChordDetector.kt (DSP) · Metronome.kt
  ui/     *Screen.kt · PlayerViewModel.kt · ViewModels.kt · ChordDiagramView.kt · Nav.kt
```

## Status
Kode ditulis tanpa bisa dikompilasi di lingkungan pembuatnya (tidak ada Android SDK). Kemungkinan ada kesalahan kecil saat sync/build pertama (versi library, import); kirim pesan error-nya dan mudah diperbaiki.
