# Proof of Play KMP

Proof of Play KMP adalah proyek Kotlin Multiplatform untuk membangun library pencatatan dan pengiriman **Proof of Play (POP)**. Tujuannya adalah menyediakan logika POP yang dapat dipakai ulang oleh aplikasi Android berbasis XML, Jetpack Compose, dan Compose Multiplatform tanpa mewajibkan aplikasi pemakai menggunakan UI tertentu.

> **Status: fondasi proyek.** Repository ini saat ini masih berisi aplikasi contoh dari Kotlin Multiplatform Wizard. Pencatatan event POP, antrean offline, pengiriman ke server, dan API `init` **belum diimplementasikan**. Contoh konfigurasi POP di bawah adalah rancangan API, bukan kode yang sudah dapat dijalankan.

## Target platform

| Aplikasi pemakai | Target library | Rencana dukungan |
| --- | --- | --- |
| Android Kotlin dengan layout XML | Android | Ya; integrasi dari kode Kotlin, tanpa ketergantungan pada UI Compose |
| Android dengan Jetpack Compose | Android | Ya; menggunakan API POP yang sama |
| Compose Multiplatform pada Android | Android | Ya |
| Compose Multiplatform pada desktop | JVM | Ya |
| Proyek Kotlin Multiplatform tanpa shared UI | Android atau JVM | Ya, pada target yang tersedia |
| iOS, Web, dan target KMP lain | Belum dikonfigurasi | Belum didukung |

Saat ini Gradle hanya mendeklarasikan target **Android** dan **JVM**. KMP adalah cara berbagi kode antarplatform; dukungan pada suatu platform tetap memerlukan target Gradle, dependensi, dan implementasi platform yang sesuai.

## Kondisi repository saat ini

Proyek dibuat dengan Kotlin Multiplatform Wizard dan memiliki tiga modul:

```text
ProofOfPlayKmp/
├── androidApp/   # aplikasi contoh Android dari wizard
├── desktopApp/   # aplikasi contoh desktop JVM dari wizard
└── shared/       # modul KMP Android/JVM; calon tempat library POP
    └── src/
        ├── commonMain/       # kode yang digunakan kedua target
        ├── androidMain/      # implementasi khusus Android
        ├── jvmMain/          # implementasi khusus desktop JVM
        ├── commonTest/
        ├── androidHostTest/
        └── jvmTest/
```

`shared` saat ini masih berisi layar Compose dan kelas `Greeting` bawaan wizard. `androidApp` dan `desktopApp` dipakai untuk menjalankan contoh tersebut. Keduanya **bukan** artefak POP yang akan dipasang oleh aplikasi lain. Tes yang ada juga masih tes contoh wizard, belum memverifikasi perilaku POP.

Konfigurasi awal yang tercatat di proyek: Kotlin **2.4.21**, Gradle wrapper **9.5.1**, Android Gradle Plugin **9.1.1**, Android `minSdk` **24**, dan `compileSdk` **37**. Versi ini mengikuti berkas Gradle yang ada; kebutuhan kompatibilitas aplikasi pemakai akan ditinjau saat library mulai diimplementasikan.

## Menjalankan proyek awal

Siapkan JDK yang kompatibel dengan Gradle/Android Gradle Plugin yang tercantum di proyek, Android SDK Platform 37 untuk build Android, serta Android Studio atau IntelliJ IDEA untuk bekerja dengan KMP. Gunakan Gradle wrapper yang disertakan, sehingga tidak perlu memasang Gradle secara terpisah.

Pada Linux/macOS, jalankan perintah dari root proyek:

```bash
./gradlew :androidApp:assembleDebug
./gradlew :desktopApp:run
```

Untuk hot reload aplikasi contoh desktop:

```bash
./gradlew :desktopApp:hotRun --auto
```

Pada Windows, ganti `./gradlew` dengan `gradlew.bat`. Perintah di atas hanya membangun atau menjalankan **aplikasi contoh wizard**; keberhasilannya belum membuktikan fungsi POP.

Tes contoh yang tersedia dapat dijalankan dengan:

```bash
./gradlew :shared:testAndroidHostTest
./gradlew :shared:jvmTest
```

Tes Android host berjalan di host tanpa perangkat Android. Belum ada tes integrasi server POP maupun tes pada perangkat Android.

## Rancangan library POP

Rancangan berikut menjadi arah pengembangan dan dapat disesuaikan setelah kontrak API serta kebutuhan aplikasi pemakai dipastikan.

### Tanggung jawab library

1. Menerima peristiwa pemutaran dari aplikasi pemakai, seperti media mulai, selesai, dilewati, atau gagal.
2. Menyimpan peristiwa secara persisten sebelum pengiriman agar data tetap ada saat jaringan terputus atau proses aplikasi berhenti.
3. Mengirim batch ke tujuan **Cloud** dan/atau **Local** yang diaktifkan oleh aplikasi pemakai.
4. Mengelola pengiriman ulang, hasil penerimaan server, dan status antrean tanpa membuat event ganda.
5. Menyediakan API umum yang tidak bergantung pada XML, Jetpack Compose, atau Compose Multiplatform UI.

Aplikasi pemakai tetap bertanggung jawab atas pemutar media, deteksi transisi playback, identitas perangkat dan konten, serta pemberian konfigurasi server. Library tidak membuat layar player atau menentukan kapan sebuah media benar-benar telah diputar.

### Konfigurasi saat inisialisasi

**Rancangan API — belum tersedia di source code:**

```kotlin
ProofOfPlay.init(
    cloudBaseUrl = "https://pop.example.com",
    localBaseUrl = "http://192.168.1.10:8787",
    // identitas perangkat dan kebutuhan autentikasi akan ditetapkan
    // bersama kontrak API POP
)
```

Prinsip konfigurasi yang direncanakan:

- Library **tidak menyertakan base URL Cloud atau Local bawaan**. Semua alamat diberikan oleh aplikasi pemakai saat inisialisasi.
- Cloud dan Local dapat diaktifkan secara terpisah; minimal satu tujuan harus aktif.
- Input adalah **base URL**, bukan path endpoint POP. Path endpoint akan dikelola oleh library sesuai kontrak API yang dipilih.
- URL perlu divalidasi, dan konfigurasi yang dibutuhkan pekerjaan latar belakang harus tetap tersedia setelah proses aplikasi dimulai ulang.
- API publik pada `commonMain` menerima konfigurasi lintas platform. Kebutuhan Android seperti `Context` dan WorkManager berada pada implementasi atau facade Android.

`127.0.0.1` pada Android selalu menunjuk ke **perangkat Android itu sendiri**. Jika server Local berjalan pada mesin lain di jaringan, aplikasi harus memberikan alamat yang dapat dijangkau perangkat Android, misalnya alamat LAN. Aturan autentikasi, penggunaan HTTP pada jaringan lokal, dan perilaku ketika URL berubah akan diputuskan sebelum API ini difinalkan.

### Alur pemakaian yang dituju

```text
Aplikasi pemakai
    ├── init(konfigurasi Cloud/Local)
    ├── recordStart(metadata playback)
    └── recordEnd(hasil playback)
                 │
                 ▼
          Penyimpanan lokal
                 │
                 ▼
       Pengirim Cloud/Local
                 │
                 ▼
       Status ACK dan antrean
```

Nama fungsi dan bentuk data pada diagram adalah **rancangan**, bukan janji API yang sudah tersedia. Integrasi aplikasi XML maupun Compose nantinya memanggil API library dari kode Kotlin ketika player menghasilkan event playback.

## Pekerjaan berikutnya

- [ ] Menetapkan kontrak payload, endpoint, autentikasi, dan respons server POP.
- [ ] Menentukan perilaku Cloud dan Local, termasuk apakah keduanya menerima event dan token yang sama.
- [ ] Memisahkan logika POP tanpa UI dari contoh Compose pada modul `shared`.
- [ ] Membuat API inisialisasi dan pencatatan yang dapat digunakan aplikasi Android XML, Compose, dan KMP Android/JVM.
- [ ] Menambahkan penyimpanan event, antrean offline, pengiriman, retry, dan observasi status.
- [ ] Membuat contoh integrasi untuk Android XML, Android Compose, dan desktop JVM.
- [ ] Menambahkan tes perilaku POP serta panduan publikasi dan konsumsi library.

## Publikasi dan keamanan

Library ini **belum dipublikasikan** sebagai dependency Maven atau AAR. Instruksi pemasangan dengan koordinat dependency akan ditambahkan setelah artefak dan proses rilis tersedia. Jangan memakai nomor versi aplikasi contoh (`1.0`) sebagai versi rilis library.

Jangan menaruh token perangkat, provision key, atau URL privat beserta kredensialnya di README atau source yang akan dipublikasikan. `local.properties` sudah diabaikan oleh `.gitignore`; nilai rahasia untuk build dan pengujian perlu disediakan melalui konfigurasi lokal atau secret CI. Library akan dirancang agar kredensial tidak masuk ke log dan event tersimpan tidak berisi rahasia yang tidak diperlukan.

## Lisensi

Belum ada berkas lisensi di repository ini. Ketentuan penggunaan dan kontribusi perlu ditetapkan sebelum library dibuka untuk penggunaan publik.
