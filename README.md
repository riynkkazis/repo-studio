# repo-studio

Aplikasi Android **Kotlin + Jetpack Compose** untuk memeriksa, mengedit, dan mengelola repository GitHub maupun arsip ZIP lokal langsung dari HP.

## Fitur Utama
- **Animated Flash / Splash Screen** dengan transisi mulus.
- **GitHub REST & Git Data API nyata:** buka repo publik/privat, pindah branch, ambil isi file, dan kirim banyak perubahan dalam **1 commit atomik**.
- **Dukungan ZIP lokal (SAF):** buka `.zip`, edit file teks, dan ekspor kembali ke `.zip` (file biner tetap utuh).
- **Editor Kode Lengkap:** tab multi-file, nomor baris, Find & Replace dengan **Regex (`.*`)**, Word Wrap, zoom font (`A-`/`A+`), dan bar simbol cepat (`TAB`, `{ }`, `( )`, `->`, `val`, `fun`, `::`).
- **Git Diff & GitHub Actions:** pratinjau diff baris (`+` / `-`), daftar workflow, status run terbaru, dan tombol **Run** untuk memicu workflow.
- **Penyimpanan Token Aman:** menggunakan `EncryptedSharedPreferences` / Android Keystore.
- **Halaman About & Developer:** ringkasan stack teknis dan tautan proyek `@riynkkazis`.

## Build APK dengan GitHub Actions
Repository ini sudah dilengkapi workflow `.github/workflows/build-apk.yml`.
1. Push isi folder ini ke branch `main` (jangan ubah folder `.git` kamu).
2. Buka tab **Actions** di GitHub → pilih **Build Android APK**.
3. Setelah selesai, unduh artefak **`RepoStudio-debug-apk`**.
