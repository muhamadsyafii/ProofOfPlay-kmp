# Proof of Play KMP

Library Kotlin Multiplatform tanpa UI untuk mencatat dan mengirim **Proof of Play (POP) V2**. Modul library dapat dipanggil dari Android Kotlin dengan layout XML, Jetpack Compose, Compose Multiplatform, atau aplikasi Kotlin Multiplatform lain yang menargetkan Android atau desktop JVM.

> **Status:** implementasi Android/JVM tersedia di modul `:proof-of-play`. Build JVM dan Android serta tes JVM dijalankan selama pengembangan. Library belum dipublikasikan ke Maven Central dan belum diuji dengan server produksi atau perangkat Android fisik.

## Kemampuan

- Mencatat event `START` dan `END` beserta alasan akhir playback dan durasi aktual.
- Menyimpan event serta sesi aktif dalam Room/SQLite sebelum mencoba upload. Sesi yang tertinggal setelah proses berhenti ditutup sebagai `PROCESS_RESTARTED` saat inisialisasi berikutnya.
- Mengirim batch POP V2 (maksimal 50 event) ke Cloud dan/atau Local dengan antrean serta acknowledgement terpisah. Event yang sama menggunakan `event_id` yang sama pada kedua tujuan.
- Mempertahankan `batch_id` untuk pengiriman ulang, menghormati `Retry-After`, dan mengarantina payload yang ditolak secara permanen.
- Menggunakan WorkManager di Android dan loop rekonsiliasi coroutine di desktop JVM.
- Menerima semua alamat server dan credential pada runtime. Tidak ada base URL, provision key, atau token bawaan dalam binary library.

Library tidak memutar media, menentukan kapan playback dimulai, maupun menyediakan komponen UI. Aplikasi pemakai mengirim event sesuai kejadian pada player miliknya.

## Dukungan platform

| Pemakai | Target library | Status |
| --- | --- | --- |
| Android Kotlin + XML | Android | Didukung melalui API Kotlin biasa |
| Android + Jetpack Compose | Android | Didukung melalui API yang sama |
| Compose Multiplatform Android | Android | Didukung |
| Compose Multiplatform desktop | JVM | Didukung |
| KMP tanpa shared UI | Android/JVM | Didukung pada target tersebut |
| iOS, Web, Native lain | — | Belum ada target dan implementasi |

Android mensyaratkan `minSdk 24`. Modul `:proof-of-play` tidak memakai Compose, sehingga aplikasi XML tidak perlu menambahkan Compose untuk menggunakan POP. Modul ini merupakan library KMP; aplikasi Android dan desktop menghasilkan artefak target masing-masing.

## Struktur repository

```text
ProofOfPlayKmp/
├── build-logic/             # convention plugin untuk konfigurasi build library
├── gradle/                  # version catalog dan Gradle wrapper
├── androidApp/              # aplikasi contoh Android dari wizard KMP
├── desktopApp/              # aplikasi contoh desktop dari wizard KMP
├── shared/                  # UI Compose bersama untuk kedua aplikasi contoh
├── proof-of-play/
│   ├── build.gradle.kts     # menerapkan com.apex.proofofplay.library
│   ├── schemas/             # skema Room yang dilacak Git
│   └── src/
│       ├── commonMain/      # API, outbox, transport, dan logika delivery
│       ├── androidMain/     # WorkManager, Room Android, HTTP OkHttp
│       ├── jvmMain/         # scheduler desktop, Room JVM, HTTP CIO
│       ├── commonTest/
│       └── jvmTest/
└── LICENSE                 # MIT
```

Konfigurasi plugin library terpusat di `build-logic`, sedangkan versi dan dependensi ada di `gradle/libs.versions.toml`. `androidApp` dan `desktopApp` memakai UI dari `shared`. Ketiga modul contoh tersebut terpisah dari `proof-of-play`; source library tidak bergantung pada aplikasi contoh atau project DSS Player. Aplikasi contoh belum menyediakan credential POP atau mengirim event playback.

## Parameter `init`

`ProofOfPlayConfig` menerima:

| Parameter | Wajib | Keterangan |
| --- | --- | --- |
| `deviceId` | Ya | ID perangkat, 1–128 karakter tanpa spasi di awal/akhir; dipakai pada header dan body batch |
| `appVersion` | Ya | Versi aplikasi pemakai yang masuk ke payload batch |
| `cloud` | Salah satu tujuan | `CloudEndpoint(baseUrl, credentials)`; hanya HTTPS |
| `local` | Salah satu tujuan | `LocalEndpoint(baseUrl)`; hanya loopback dan tanpa token |

Minimal satu dari `cloud` atau `local` harus diisi. `baseUrl` adalah alamat dasar server; jangan sertakan `/v1/pop/batches` atau `/v1/pop/auth/token`. Query, fragment, dan credential di dalam URL ditolak.

Credential Cloud dipilih melalui salah satu dari:

- `CloudCredentials.ProvisionKey(key)`: library meminta token perangkat melalui `POST /v1/pop/auth/token`, lalu memakai token tersebut untuk batch.
- `CloudCredentials.DeviceToken(token)`: aplikasi sudah mempunyai token perangkat dan memberikannya langsung.

Local mengikuti kontrak FA Vision Client saat ini: `POST /v1/pop/batches` tanpa bearer token, hanya ke `localhost`, `127.0.0.1`, atau alamat loopback IPv6. `127.0.0.1` menunjuk ke perangkat yang menjalankan library. Library sengaja menolak alamat LAN untuk Local tanpa autentikasi.

Parameter platform pada `init`:

- Android: `context`, `config`, dan `credentialStore` opsional.
- Desktop JVM: `baseDirectory` absolut, `config`, dan `credentialStore` opsional.

`credentialStore` bawaan hanya menyimpan token dalam memori proses. Jika ingin memakai ulang token setelah restart, aplikasi dapat menyediakan implementasi `PopCredentialStore` yang menyimpan token secara aman. Provision key tidak ditulis oleh library ke database. Aplikasi harus memanggil `init` lagi pada setiap proses baru; pada Android, lakukan dari startup `Application` agar pekerjaan WorkManager dapat mengakses konfigurasi runtime. `init` adalah fungsi `suspend`; jalankan dari coroutine milik aplikasi, bukan dengan memblokir thread utama untuk menunggu jaringan.

Inisialisasi Android kedua kali dengan konfigurasi berbeda dalam proses yang sama ditolak. Untuk mengganti URL atau credential, panggil `AndroidProofOfPlay.shutdown()` lalu `init` kembali; event yang belum terkirim tetap ada di penyimpanan perangkat tersebut.

### Contoh Android (XML atau Compose)

Panggil dari coroutine pada startup aplikasi. `cloudUrl`, `provisionKey`, dan `deviceId` dalam contoh ini harus berasal dari konfigurasi aplikasi Anda; jangan hardcode nilai produksi di repository publik.

```kotlin
val pop = AndroidProofOfPlay.init(
    context = applicationContext,
    config = ProofOfPlayConfig(
        deviceId = deviceId,
        appVersion = BuildConfig.VERSION_NAME,
        cloud = CloudEndpoint(
            baseUrl = cloudUrl,
            credentials = CloudCredentials.ProvisionKey(provisionKey),
        ),
        local = LocalEndpoint("http://127.0.0.1:7777"), // opsional
    ),
)
```

Jika hanya memakai Cloud, hilangkan `local`. Jika token sudah tersedia, ganti credential menjadi `CloudCredentials.DeviceToken(token)`. Untuk hanya memakai Local pada desktop atau perangkat yang menjalankan server POP sendiri, hilangkan `cloud`.

### Contoh desktop JVM

```kotlin
val pop = DesktopProofOfPlay.init(
    baseDirectory = appDataDirectory.absolutePath,
    config = ProofOfPlayConfig(
        deviceId = deviceId,
        appVersion = appVersion,
        local = LocalEndpoint("http://127.0.0.1:7777"),
    ),
)
```

### Mencatat playback

Kode pemutar, baik pada XML maupun Compose, memanggil API yang sama:

```kotlin
pop.recordStart(
    PlaybackStartedInput(
        playbackToken = playbackId, // unik untuk satu pemutaran aktif
        mediaType = "VIDEO",
        contentId = contentId,     // string; tidak harus berupa angka
        occurredAtEpochMs = startTimeMillis,
        displayId = displayId,     // ID numerik positif; 0 berarti tidak dikirim
    ),
)

pop.recordEnd(
    PlaybackEndedInput(
        playbackToken = playbackId,
        reason = PlaybackEndReason.COMPLETED,
        occurredAtEpochMs = endTimeMillis,
    ),
)
```

`recordStart` dan `recordEnd` adalah fungsi `suspend`. `playbackToken` harus sama pada START dan END. Parameter `contentId` wajib tidak kosong. ID opsional seperti `displayId`, `scheduleId`, `layoutId`, dan `widgetId` dikirim hanya jika positif. `queueSnapshot()` memberi jumlah `pending`, `inFlight`, `authBlocked`, dan `quarantined`. `clearLocalData()` menghapus event dan sesi perangkat ini jika aplikasi memang meminta reset. Panggil `close()` pada desktop saat aplikasi berhenti, atau `AndroidProofOfPlay.shutdown()` bila Android sengaja menghentikan layanan POP; kedua metode penutupan itu tetap mempertahankan data outbox.

## Pengiriman dan penyimpanan

Payload memakai `payload_version = 2`, `X-Device-Id` sama dengan `device_id` dalam body, dan path endpoint tetap. Cloud mengirim `Authorization: Bearer <token>`; Local tidak mengirim header Authorization. Batch dihapus dari outbox untuk suatu tujuan hanya setelah respons `200`/`202` berisi `batch_id` dan `accepted` yang cocok. Kegagalan sementara diulang, kesalahan autentikasi diblokir, dan payload invalid dikarantina.

Database disimpan di direktori milik aplikasi, dipisahkan berdasarkan hash SHA-256 dari `deviceId` agar event perangkat lama tidak terkirim sebagai perangkat baru. Library tidak menyimpan credential di tabel POP. Pada Android, HTTP Local tanpa TLS mungkin memerlukan pengaturan *cleartext traffic* pada aplikasi pemakai; library tidak mengubah kebijakan jaringan aplikasi.

## Build dan tes

Gunakan JDK dan Android SDK yang kompatibel dengan versi di `gradle/libs.versions.toml` (saat ini Kotlin 2.3.20, Gradle 9.1.0, AGP 9.0.1, `compileSdk 36`). Gradle wrapper sudah tersedia. Aplikasi pemakai perlu compiler Kotlin yang dapat membaca metadata Kotlin 2.3; kompatibilitas perlu diuji pada versi Kotlin aplikasi target.

```bash
./gradlew :proof-of-play:jvmTest
./gradlew :proof-of-play:compileAndroidMain
./gradlew :proof-of-play:publishToMavenLocal
./gradlew :androidApp:assembleDebug
./gradlew :desktopApp:classes
```

Pada Windows, gunakan `gradlew.bat`. Tes JVM mencakup outbox, mapping payload, transport, autentikasi, dan integrasi terhadap server loopback lokal. Build Android memverifikasi source Android, tetapi tes pada perangkat Android serta pengiriman ke server produksi tetap diperlukan sebelum rilis.

## Memakai dari project lain

Modul Gradle bernama `:proof-of-play` dan package API utamanya `com.apex.proofofplay`. **Publikasi Maven lokal** tersedia untuk mencoba library dari repository terpisah. Perintah `publishToMavenLocal` menghasilkan root KMP metadata, AAR Android, dan JAR JVM dengan versi awal `0.1.0-SNAPSHOT`.

Pada project pemakai, tambahkan `mavenLocal()` ke daftar repository dan dependency berikut:

```kotlin
implementation("com.apex.proofofplay:proof-of-play:0.1.0-SNAPSHOT")
```

Pada aplikasi Android XML/Jetpack Compose, dependency ini dipasang di modul aplikasi Android. Pada aplikasi KMP, pasang pada source set yang hanya menargetkan Android/JVM; library belum memiliki varian iOS atau Web. Versi dapat diganti saat build dengan `-PpopVersion=...` untuk uji lokal. **Belum ada rilis Maven Central atau artefak versi stabil**; pengguna lain belum dapat mengambil dependency ini dari internet. Untuk pengembangan dalam satu Gradle build, gunakan `implementation(project(":proof-of-play"))` setelah modul disertakan dalam `settings.gradle.kts`.

## Keamanan dan batasan

- Jangan menaruh provision key atau token produksi di source, dokumentasi, log, atau berkas yang di-commit. Memberikan provision key kepada aplikasi klien tetap memungkinkan key diekstrak dari proses atau binary; server harus membatasi hak dan laju provisioning.
- Gunakan HTTPS untuk Cloud. Local tanpa autentikasi hanya boleh diakses melalui loopback pada perangkat yang sama.
- Inisialisasi Android dari `Application` pada setiap proses baru. Worker akan mencoba ulang jika aplikasi belum menyediakan konfigurasi runtime.
- Library belum memberi UI untuk melihat atau memulihkan batch yang dikarantina. Statusnya tersedia melalui `queueSnapshot()`.
- Kontrak POP V2 dan contoh server produksi masih perlu diverifikasi secara end-to-end sebelum rilis stabil.

## Lisensi

MIT. Lihat [LICENSE](LICENSE). Header source mencantumkan Muhamad Syafii sebagai pemegang hak cipta dan `SPDX-License-Identifier: MIT`.
