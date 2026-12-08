# AutoQuiz Android

Project Android (Kotlin) untuk membaca layar kuis menggunakan Gemini Vision API, menampilkan jawaban, dan mengklik opsi jawaban (A/B/C/D) secara otomatis.

## Cara Build Jadi APK Tanpa Komputer (Via GitHub Actions)
1. Buat repository baru di GitHub.
2. Upload seluruh isi folder project ini (termasuk folder `.github/workflows/build-apk.yml`).
3. Buka tab **Actions** di repository GitHub Anda, pilih **Build Debug APK**, lalu klik **Run workflow**.
4. Setelah selesai (centang hijau), unduh file **AutoQuizAndroid-debug-apk** di bagian **Artifacts** dan ekstrak `app-debug.apk` untuk di-install di HP.

## Cara Build Via Android Studio (Komputer)
1. Buka folder `AutoQuizAndroid` di Android Studio.
2. Tunggu proses Gradle Sync selesai.
3. Klik **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
4. Ambil file `app-debug.apk` dan install ke HP Android.

## Cara Menggunakan di HP
1. Buka aplikasi **AutoQuiz Android**.
2. Masukkan **Gemini API Key** Anda.
3. Tekan **Buka Pengaturan Aksesibilitas** dan aktifkan layanan **AutoQuiz Android** (jika ingin menggunakan fitur klik otomatis).
4. Tekan **Tampilkan Overlay & Mulai Tangkap Layar**, lalu izinkan *Overlay* dan *Screen Capture*.
5. Buka layar kuis, geser penanda huruf **A, B, C, D** ke tengah masing-masing tombol pilihan jawaban, lalu tekan **AUTO** pada panel mengambang.
