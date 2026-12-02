<div align="center">
  <h1>🎬 Proof of Play KMP</h1>
  <p><strong>Bukti pemutaran yang andal untuk Android dan desktop JVM.</strong></p>
  <p>Library Kotlin Multiplatform tanpa UI untuk mencatat dan mengirim event Proof of Play (POP).</p>
  <p>
    <a href="https://central.sonatype.com/artifact/io.github.muhamadsyafii/proof-of-play/0.1.0"><img alt="Maven Central 0.1.0" src="https://img.shields.io/badge/Maven_Central-0.1.0-2563EB?style=flat-square"></a>
    <a href="#dukungan-platform"><img alt="Android API 24+" src="https://img.shields.io/badge/Android-API_24%2B-3DDC84?style=flat-square&amp;logo=android&amp;logoColor=white"></a>
    <a href="#dukungan-platform"><img alt="Desktop JVM" src="https://img.shields.io/badge/Desktop-JVM-7C3AED?style=flat-square"></a>
    <a href="LICENSE"><img alt="Lisensi MIT" src="https://img.shields.io/badge/License-MIT-64748B?style=flat-square"></a>
  </p>
  <p>
    <a href="#mulai-cepat">🚀 Mulai cepat</a> · <a href="#panduan-menurut-jenis-proyek">📱 Panduan platform</a> · <a href="#pratinjau-sample">🖼️ Sample</a> · <a href="docs/MAVEN_CENTRAL.id.md">📦 Panduan Maven</a> · <a href="README.md">🇬🇧 English</a>
  </p>
</div>

> [!NOTE]
> **Pratinjau publik `0.1.0`** tersedia di Maven Central untuk Android dan desktop JVM. Build JVM dan Android serta tes JVM berhasil selama pengembangan, dan contoh Local dijalankan pada perangkat Android fisik. Integrasi Cloud produksi belum diverifikasi.

<a id="mulai-cepat"></a>

## 🚀 Mulai cepat

Tambahkan `mavenCentral()` ke repository dependency. Untuk aplikasi Android XML atau Jetpack Compose, pasang dependency ini pada modul aplikasi:

```kotlin
dependencies {
    implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
}
```

Inisialisasi sekali saat proses aplikasi dimulai, lalu catat `START` dan `END` playback dengan client yang sama. Pada CMP/KMP, tempatkan dependency pada source set Android/JVM sesuai [panduan platform](#panduan-menurut-jenis-proyek). [Panduan Maven](docs/MAVEN_CENTRAL.id.md#instalasi-dari-maven-central) menjelaskan pengaturan repository, sedangkan [panduan konfigurasi](#mulai-menggunakan-library) menjelaskan Cloud, Local, atau keduanya.

<a id="kemampuan"></a>

## ✨ Kemampuan

- Mencatat event `START` dan `END` beserta alasan akhir playback dan durasi aktual.
- Menyimpan event serta sesi aktif dalam Room/SQLite sebelum mencoba upload. Sesi yang tertinggal setelah proses berhenti ditutup sebagai `PROCESS_RESTARTED` saat inisialisasi berikutnya.
- Mengirim batch POP V2 (maksimal 50 event) ke Cloud dan/atau Local dengan antrean serta acknowledgement terpisah. Event yang sama menggunakan `event_id` yang sama pada kedua tujuan.
- Mempertahankan `batch_id` untuk pengiriman ulang, menghormati `Retry-After`, dan mengarantina payload yang ditolak secara permanen.
- Menggunakan WorkManager di Android dan loop rekonsiliasi coroutine di desktop JVM.
- Menerima semua alamat server dan credential pada runtime. Tidak ada base URL, provision key, atau token bawaan dalam binary library.

Library tidak memutar media, menentukan kapan playback dimulai, maupun menyediakan komponen UI. Aplikasi pemakai mengirim event sesuai kejadian pada player miliknya.

<a id="dukungan-platform"></a>

## 🧩 Dukungan platform

| Pemakai                       | Target library | Status                            |
| ----------------------------- | -------------- | --------------------------------- |
| Android Kotlin + XML          | Android        | Didukung melalui API Kotlin biasa |
| Android + Jetpack Compose     | Android        | Didukung melalui API yang sama    |
| Compose Multiplatform Android | Android        | Didukung                          |
| Compose Multiplatform desktop | JVM            | Didukung                          |
| KMP tanpa shared UI           | Android/JVM    | Didukung pada target tersebut     |
| iOS, Web, Native lain         | —              | Belum ada target dan implementasi |

Konfigurasi Android di repository ini:

| Pengaturan      | Nilai            | Berlaku untuk               | Arti                                                                           |
| --------------- | ---------------- | --------------------------- | ------------------------------------------------------------------------------ |
| `minSdk`        | 24               | Library dan aplikasi contoh | Versi API Android paling rendah yang didukung                                  |
| `compileSdk`    | 36               | Library dan aplikasi contoh | Versi API yang dipakai saat kompilasi; **bukan** batas maksimum perangkat      |
| `targetSdk`     | 36               | Aplikasi contoh saja        | Target perilaku Android aplikasi; aplikasi pemakai menetapkan nilainya sendiri |
| `maxSdkVersion` | Tidak ditetapkan | Library dan aplikasi contoh | Tidak ada batas atas versi Android yang dinyatakan oleh manifest               |

Library belum diuji di semua versi Android yang lebih baru dari API 36, sehingga kompatibilitas runtime tetap perlu diuji pada perangkat target. Modul `:proof-of-play` tidak memakai Compose; aplikasi XML tidak perlu menambahkan Compose untuk menggunakan POP. Modul ini merupakan library KMP, dan aplikasi Android serta desktop memakai artefak target masing-masing.

<a id="pratinjau-sample"></a>

## 🖼️ Pratinjau sample

Contoh Android Kotlin + XML mencatat START dan END, lalu menampilkan jumlah event yang diterima serta status antrean. Build debug membuka Chucker untuk melihat dua pemanggilan API Local:

<table>
  <tr><th>Dashboard sample Android</th><th>Pemeriksa HTTP Chucker</th></tr>
  <tr>
    <td><img src="docs/media/android-sample.png" width="300" alt="Sample Android menampilkan dua event diterima dan antrean kosong"></td>
    <td><img src="docs/media/android-chucker.png" width="300" alt="Chucker menampilkan dua request POST dengan respons HTTP 202"></td>
  </tr>
</table>

Sample desktop adalah program terminal. Tangkapan layar ini diambil dari launcher Linux hasil instalasi setelah pengujian berhasil; source JVM yang sama disiapkan untuk Windows, tetapi runtime di Windows belum diverifikasi:

![Terminal Linux menjalankan sample POP desktop dengan respons HTTP 202 dan antrean kosong](docs/media/desktop-sample.png)

<a id="instalasi-dan-publikasi-maven"></a>

## 📦 Instalasi dan publikasi Maven

Panduan instalasi `io.github.muhamadsyafii:proof-of-play:0.1.0`, uji dengan Maven lokal, dan publikasi versi berikutnya tersedia di [docs/MAVEN_CENTRAL.id.md](docs/MAVEN_CENTRAL.id.md).

Baca [catatan rilis 0.1.0](docs/releases/0.1.0.id.md).

<a id="mulai-menggunakan-library"></a>

## ⚙️ Mulai menggunakan library

Contoh pada bagian platform di bawah memakai rilis publik `0.1.0`. Tambahkan `mavenCentral()` pada repository dependency sesuai [panduan instalasi Maven](docs/MAVEN_CENTRAL.id.md#instalasi-dari-maven-central).

Alurnya: **siapkan konfigurasi → panggil `init` sekali saat proses aplikasi dimulai → gunakan client yang sama saat playback**. Activity, Fragment, composable, dan kelas player tidak perlu memanggil `init` masing-masing. Setelah proses Android dibuat ulang, `Application` akan menginisialisasi library lagi.

### Nilai yang diberikan saat `init`

`ProofOfPlayConfig` menerima:

| Parameter         | Wajib             | Keterangan                                                                                 |
| ----------------- | ----------------- | ------------------------------------------------------------------------------------------ |
| `deviceId`        | Ya                | ID perangkat, 1–128 karakter tanpa spasi di awal/akhir; dipakai pada header dan body batch |
| `appVersion`      | Ya                | Versi aplikasi pemakai yang masuk ke payload batch                                         |
| `cloud`           | Salah satu tujuan | `CloudEndpoint(baseUrl, credentials)`; hanya HTTPS                                         |
| `local`           | Salah satu tujuan | `LocalEndpoint(baseUrl)`; hanya loopback dan tanpa token                                   |
| `networkObserver` | Tidak             | Event HTTP request/response yang disanitasi untuk diagnostik                               |

Minimal satu dari `cloud` atau `local` harus diisi. `baseUrl` adalah alamat dasar server; jangan sertakan `/v1/pop/batches` atau `/v1/pop/auth/token`. Query, fragment, dan credential di dalam URL ditolak.

Credential Cloud dipilih melalui salah satu dari:

- `CloudCredentials.ProvisionKey(value, headerName)`: aplikasi memberi nilai provision key sekaligus nama header HTTP yang diminta server. Library meminta token perangkat melalui `POST /v1/pop/auth/token`, lalu memakai token tersebut untuk batch. Nama header wajib diisi dan harus valid; tidak ada nama header provision bawaan.
- `CloudCredentials.DeviceToken(token)`: aplikasi sudah mempunyai token perangkat dan memberikannya langsung.

`value` adalah **credential rahasia**; `headerName` adalah **nama header**, misalnya `"X-Provision-Key"` bila itu yang diminta server. Library mengirim `headerName: value` hanya saat meminta token Cloud. Setelah mendapat token, batch Cloud memakai `Authorization: Bearer <token>`; Local tetap tanpa token. Nama header tidak perlu diisi ketika memakai `DeviceToken`.

Local mengikuti kontrak FA Vision Client saat ini: `POST /v1/pop/batches` tanpa bearer token, hanya ke `localhost`, `127.0.0.1`, atau alamat loopback IPv6. `127.0.0.1` menunjuk ke perangkat yang menjalankan library. Library sengaja menolak alamat LAN untuk Local tanpa autentikasi.

Parameter platform pada `init`:

- Android: `context`, `config`, `credentialStore` opsional, serta `networkInterceptor` OkHttp opsional untuk diagnostik milik aplikasi seperti Chucker.
- Desktop JVM: `baseDirectory` absolut, `config`, dan `credentialStore` opsional.

`credentialStore` bawaan hanya menyimpan token dalam memori proses. Jika ingin memakai ulang token setelah restart, aplikasi dapat menyediakan implementasi `PopCredentialStore` yang menyimpan token secara aman. Provision key tidak ditulis oleh library ke database. Pada Android, inisialisasi dari startup `Application` membuat konfigurasi runtime tersedia bagi pekerjaan WorkManager. `init` adalah fungsi `suspend`; jalankan dari coroutine milik aplikasi, bukan dengan memblokir thread utama untuk menunggu jaringan.

`networkObserver = PopNetworkObserver { trace -> ... }` menyediakan diagnostik HTTP POP opsional di Android dan desktop JVM. Trace berisi tujuan, fase request/response/kegagalan, path endpoint, status HTTP bila ada, dan jumlah event batch. Trace tidak berisi URL, ID perangkat, header, token, atau payload. Callback berjalan saat pengiriman dan sebaiknya selesai cepat; kegagalan observer tidak menghentikan pengiriman.

Untuk melihat request lengkap dari trafik Local uji coba pada aplikasi Android debug, tambahkan dependency Chucker `library` ke `debugImplementation` dan `library-no-op` ke `releaseImplementation`, lalu kirim `ChuckerInterceptor.Builder(applicationContext).redactHeaders("Authorization", "Cookie").build()` sebagai `networkInterceptor` saat `AndroidProofOfPlay.init()`. [Contoh Android](samples/android/src/main/kotlin/com/apex/proofofplay/sample/android/SampleApplication.kt) menunjukkan setup Local yang dapat dijalankan. Chucker merekam body dan data perangkat, jadi aktifkan hanya pada build pengembangan.

Penyamaran header **tidak** menyembunyikan token perangkat yang dikembalikan di body respons token Cloud. Sample hanya memakai Local; saat menguji dengan credential Cloud sungguhan, gunakan `networkObserver` yang disanitasi daripada merekam seluruh trafik.

Inisialisasi Android kedua kali dengan konfigurasi berbeda dalam proses yang sama ditolak. Untuk mengganti URL atau credential, panggil `AndroidProofOfPlay.shutdown()` lalu `init` kembali; event yang belum terkirim tetap ada di penyimpanan perangkat tersebut.

### Pilih konfigurasi Cloud/Local

Pilih **satu** konfigurasi di bawah, sesuai tujuan pengiriman Anda. `deviceId`, `cloudUrl`, dan `provisionKey` berasal dari aplikasi pemakai; jangan menaruh credential produksi dalam source atau repository publik. Contoh memakai `BuildConfig.VERSION_NAME` milik aplikasi Android. Untuk desktop JVM, gunakan versi aplikasi desktop Anda sebagai `appVersion`.

#### Cloud saja

Event hanya dikirim ke server Cloud. Nama `X-Provision-Key` di bawah adalah contoh kontrak server; ganti jika server Anda meminta nama header lain. `provisionKey` adalah **nilai rahasia** yang diberikan aplikasi saat runtime.

```kotlin
val popConfig = ProofOfPlayConfig(
    deviceId = deviceId,
    appVersion = BuildConfig.VERSION_NAME,
    cloud = CloudEndpoint(
        baseUrl = cloudUrl,
        credentials = CloudCredentials.ProvisionKey(
            value = provisionKey,
            headerName = "X-Provision-Key",
        ),
    ),
)
```

Jika aplikasi sudah memiliki token perangkat Cloud, gunakan `credentials = CloudCredentials.DeviceToken(token)` sebagai pengganti `ProvisionKey`; `headerName` tidak diperlukan. Pada mode ini aplikasi pemakai perlu menyediakan token baru bila token lama ditolak, karena library tidak memiliki provision key untuk membuat penggantinya.

#### Local saja

Event hanya dikirim ke server POP **di perangkat yang sama**. Tidak ada Cloud, provision key, atau bearer token.

```kotlin
val popConfig = ProofOfPlayConfig(
    deviceId = deviceId,
    appVersion = BuildConfig.VERSION_NAME,
    local = LocalEndpoint(baseUrl = "http://127.0.0.1:7777"),
)
```

Di Android emulator, `127.0.0.1` menunjuk ke emulator itu sendiri. Server yang berjalan di laptop/komputer host bukan server Local pada perangkat yang sama menurut kontrak library ini.

Jika endpoint Local memakai HTTP, aplikasi Android pemakai mungkin perlu mengizinkan cleartext traffic untuk alamat tersebut.

#### Cloud dan Local

Isi kedua endpoint bila event yang sama harus dikirim ke keduanya. Library mengelola status pengiriman masing-masing tujuan secara terpisah.

```kotlin
val popConfig = ProofOfPlayConfig(
    deviceId = deviceId,
    appVersion = BuildConfig.VERSION_NAME,
    cloud = CloudEndpoint(
        baseUrl = cloudUrl,
        credentials = CloudCredentials.ProvisionKey(
            value = provisionKey,
            headerName = "X-Provision-Key",
        ),
    ),
    local = LocalEndpoint(baseUrl = "http://127.0.0.1:7777"),
)
```

Perbedaan ketiga pilihan:

| Konfigurasi     | Autentikasi                                                                           | Tujuan pengiriman                                           | Jika tujuan gagal                                                                         |
| --------------- | ------------------------------------------------------------------------------------- | ----------------------------------------------------------- | ----------------------------------------------------------------------------------------- |
| Cloud saja      | Provision key ditukar menjadi token perangkat, atau token langsung diberikan aplikasi | Cloud                                                       | Event tetap di antrean Cloud untuk dicoba lagi atau ditandai sesuai respons server        |
| Local saja      | Tidak ada token                                                                       | Server loopback pada perangkat yang sama                    | Event tetap di antrean Local untuk dicoba lagi atau ditandai sesuai respons server        |
| Cloud dan Local | Cloud memakai token; Local tanpa token                                                | Keduanya menerima salinan event dengan `event_id` yang sama | Status kedua tujuan terpisah; kegagalan salah satu tidak menghapus antrean tujuan lainnya |

Saat memakai `ProvisionKey`, library mengirim `POST /v1/pop/auth/token` dengan header yang Anda isi melalui `headerName` dan `value`. Token perangkat dari respons dipakai sebagai bearer token untuk `POST /v1/pop/batches`. `init` menyiapkan penyimpanan dan jadwal pengiriman; permintaan jaringan dapat terjadi kemudian saat antrean diproses. Bila ingin memeriksa autentikasi Cloud lebih awal, panggil `pop.ensureProvisioned()` setelah `init`; hasilnya `READY`, `RETRYABLE_FAILURE`, `REJECTED`, atau `NOT_CONFIGURED`. Untuk konfigurasi Local saja, hasilnya `READY` tanpa permintaan Cloud.

<a id="panduan-menurut-jenis-proyek"></a>

## 📱 Panduan menurut jenis proyek

Semua jenis proyek memakai `ProofOfPlayConfig` dari pilihan Cloud/Local di atas. Perbedaannya ada pada tempat memanggil `init` dan cara memberikan `ProofOfPlayClient` ke kode player.

- [Android Kotlin dengan layout XML](#android-kotlin-dengan-layout-xml)
- [Android Jetpack Compose](#android-jetpack-compose)
- [Compose Multiplatform (CMP)](#compose-multiplatform-cmp)
- [Kotlin Multiplatform (KMP) tanpa UI Compose](#kotlin-multiplatform-kmp-tanpa-ui-compose)

<a id="android-kotlin-dengan-layout-xml"></a>

### Android Kotlin dengan layout XML

1. Pasang dependency library pada modul aplikasi Android. Aplikasi XML tidak perlu mengaktifkan Compose.
2. Panggil `AndroidProofOfPlay.init()` **sekali per proses** dari `Application`, lalu simpan client untuk digunakan Activity atau kelas player.
3. Dari callback player yang benar-benar memulai/mengakhiri media, panggil `recordStart`/`recordEnd` dalam coroutine.

Contoh `Application` berikut menyimpan hasil `init` sebagai `Deferred` agar Activity dapat menunggu inisialisasi selesai. `loadPopConfig()` adalah fungsi milik aplikasi Anda yang mengembalikan salah satu contoh konfigurasi di atas; library tidak mengambil credential dari `BuildConfig` secara otomatis.

```kotlin
class PlayerApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val popClient: Deferred<ProofOfPlayClient> by lazy {
        appScope.async(start = CoroutineStart.LAZY) {
            AndroidProofOfPlay.init(
                context = this@PlayerApplication,
                config = loadPopConfig(), // implementasi milik aplikasi
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        popClient.start()
    }
}
```

Tambahkan `android:name` pada elemen `<application>` yang sudah ada di manifest aplikasi:

```xml
<application android:name=".PlayerApplication" />
```

Contoh dari Activity berbasis XML (`lifecycleScope` berasal dari AndroidX Lifecycle):

```kotlin
lifecycleScope.launch {
    val pop = (application as PlayerApplication).popClient.await()
    pop.recordStart(startInput) // panggil saat player benar-benar mulai
}
```

Saat playback selesai, panggil `recordEnd(endInput)` dengan `playbackToken` yang sama. `popClient.await()` dapat gagal jika konfigurasi atau inisialisasi gagal; tangani kegagalan itu sesuai alur aplikasi Anda. Jika URL/credential baru tersedia setelah login atau aktivasi perangkat, lakukan `init` sekali setelah nilainya tersedia. Jangan mengisi konfigurasi dengan string kosong. Jangan panggil `shutdown()` dari `Activity.onDestroy()`.

<a id="android-jetpack-compose"></a>

### Android Jetpack Compose

Gunakan **inisialisasi Android yang sama di `Application`** seperti contoh XML. UI Compose tidak perlu library atau konfigurasi tersendiri. Berikan `popClient` dari `Application` ke ViewModel atau lapisan player, lalu kirim event dari callback playback nyata:

```kotlin
class PlayerViewModel(
    private val popClient: Deferred<ProofOfPlayClient>
) : ViewModel() {
    fun onPlaybackStarted(input: PlaybackStartedInput) {
        viewModelScope.launch {
            popClient.await().recordStart(input)
        }
    }

    fun onPlaybackEnded(input: PlaybackEndedInput) {
        viewModelScope.launch {
            popClient.await().recordEnd(input)
        }
    }
}
```

Sediakan `popClient` ke ViewModel melalui factory atau dependency injection aplikasi Anda. Composable memanggil metode ViewModel ketika player melaporkan START/END; jangan panggil `init` di dalam composable atau mencatat START hanya karena recomposition. `viewModelScope` berasal dari AndroidX Lifecycle.

<a id="compose-multiplatform-cmp"></a>

### Compose Multiplatform (CMP)

Untuk CMP yang menargetkan **Android dan desktop JVM saja**, pasang dependency library di `commonMain` modul CMP agar kode bersama dapat memakai `ProofOfPlayClient`:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
        }
    }
}
```

Gunakan konfigurasi Cloud/Local yang sama dan pilih entry point sesuai platform:

| Target CMP  | Tempat inisialisasi                                             | Entry point                                      |
| ----------- | --------------------------------------------------------------- | ------------------------------------------------ |
| Android     | Sekali per proses dari `Application` Android seperti contoh XML | `AndroidProofOfPlay.init(context, config)`       |
| Desktop JVM | Sekali dari coroutine startup aplikasi desktop                  | `DesktopProofOfPlay.init(baseDirectory, config)` |

Contoh desktop Local saja; `baseDirectory` harus berupa direktori absolut milik aplikasi:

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

Contoh desktop Cloud saja:

```kotlin
val pop = DesktopProofOfPlay.init(
    baseDirectory = appDataDirectory.absolutePath,
    config = ProofOfPlayConfig(
        deviceId = deviceId,
        appVersion = appVersion,
        cloud = CloudEndpoint(
            baseUrl = cloudUrl,
            credentials = CloudCredentials.ProvisionKey(
                value = provisionKey,
                headerName = "X-Provision-Key",
            ),
        ),
    ),
)
```

Simpan client selama aplikasi berjalan dan panggil `pop.close()` ketika aplikasi desktop berhenti.

Kode bersama CMP dapat menerima `ProofOfPlayClient` dari host Android/JVM lalu memanggil API pencatatan yang sama. Jika project CMP Anda juga menargetkan iOS atau Web, jangan letakkan dependency POP ini di `commonMain` yang dipakai semua target; library belum memiliki varian untuk target tersebut. Pasang dependency pada source set Android/JVM dan buat abstraksi aplikasi sendiri bila diperlukan.

<a id="kotlin-multiplatform-kmp-tanpa-ui-compose"></a>

### Kotlin Multiplatform (KMP) tanpa UI Compose

KMP tidak memerlukan Compose untuk memakai library ini. Pada project dengan target **Android dan JVM saja**, pasang dependency pada `commonMain` dengan contoh Gradle yang sama seperti bagian CMP. Logika pencatatan dapat memakai `ProofOfPlayClient` yang sama di kedua target. Inisialisasi tetap dilakukan oleh host masing-masing: `AndroidProofOfPlay.init()` di `androidMain` dan `DesktopProofOfPlay.init()` di `jvmMain`.

```kotlin
// Contoh di commonMain project KMP yang hanya menargetkan Android/JVM.
class PlaybackReporter(private val pop: ProofOfPlayClient) {
    suspend fun started(input: PlaybackStartedInput) = pop.recordStart(input)
    suspend fun ended(input: PlaybackEndedInput) = pop.recordEnd(input)
}
```

Host Android/JVM membuat `PlaybackReporter` setelah `init` selesai dan memberikannya ke logika bersama. Jika project KMP juga menargetkan iOS, Web, atau Native lain, jangan pasang dependency POP di `commonMain` untuk semua target. Pasang di source set Android/JVM saja:

```kotlin
kotlin {
    sourceSets {
        androidMain.dependencies {
            implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
        }
        jvmMain.dependencies {
            implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
        }
    }
}
```

Pada susunan ini, tipe library tidak tersedia di `commonMain`; gunakan model dan antarmuka milik aplikasi sendiri untuk menghubungkan kode bersama ke implementasi Android/JVM. Library belum menyediakan target iOS, Web, atau Native lain.

<a id="mencatat-playback"></a>

## 🎞️ Mencatat playback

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

`recordStart` dan `recordEnd` adalah fungsi `suspend`. `playbackToken` harus sama pada START dan END. Parameter `contentId` wajib tidak kosong. ID opsional seperti `displayId`, `scheduleId`, `layoutId`, dan `widgetId` dikirim hanya jika positif.

Urutan integrasi player:

1. Buat `playbackToken` yang unik untuk satu pemutaran, misalnya UUID. Simpan token itu sampai pemutaran tersebut selesai.
2. Setelah media benar-benar mulai diputar, panggil `recordStart` dengan `occurredAtEpochMs` dari waktu kejadian sebenarnya (`System.currentTimeMillis()` di Android/JVM). Fungsi ini menyimpan event sebelum menjadwalkan upload; nilai baliknya adalah ID sesi POP, **bukan** pengganti `playbackToken`.
3. Saat media selesai, gagal, atau dilewati, panggil `recordEnd` memakai `playbackToken` yang sama, alasan yang sesuai, dan waktu akhir sebenarnya. END untuk token yang tidak lagi aktif akan diabaikan.
4. Jika seluruh player dijeda/dilanjutkan, gunakan `pauseAll`/`resumeAll` agar durasi aktual tepat. Saat seluruh playback dihentikan tanpa END per item, gunakan `interruptAll` dengan alasan yang sesuai. Ketiga operasi ini berlaku untuk semua sesi aktif.

Contoh memeriksa antrean setelah merekam event:

```kotlin
val snapshot = pop.queueSnapshot()
println("Pending: ${snapshot.pending}, blocked: ${snapshot.authBlocked}")
snapshot.destinations.forEach { destination ->
    println("${destination.destination}: ${destination.pending} pending")
}
```

`pending` berarti event masih menunggu kirim atau percobaan ulang, `inFlight` sedang diklaim untuk batch, `authBlocked` terhalang autentikasi, dan `quarantined` ditolak permanen oleh server. `activeSessions` adalah pemutaran yang belum mendapat END. Pada mode Cloud dan Local, lihat `snapshot.destinations` untuk membedakan antrean tiap tujuan. `clearLocalData()` menghapus data POP lokal perangkat tersebut; gunakan hanya untuk reset yang memang dikehendaki aplikasi.

Panggil `close()` pada desktop saat aplikasi berhenti. Di Android, panggil `AndroidProofOfPlay.shutdown()` hanya bila layanan POP sengaja dihentikan atau konfigurasinya akan diganti; jangan panggil dari `Activity.onDestroy()`. Penutupan tetap mempertahankan outbox di penyimpanan perangkat.

<a id="pengiriman-dan-penyimpanan"></a>

## 🔄 Pengiriman dan penyimpanan

Payload memakai `payload_version = 2`, `X-Device-Id` sama dengan `device_id` dalam body, dan path endpoint tetap. Cloud mengirim `Authorization: Bearer <token>`; Local tidak mengirim header Authorization. Batch dihapus dari outbox untuk suatu tujuan hanya setelah respons `200`/`202` berisi `batch_id` dan `accepted` yang cocok. Kegagalan sementara diulang, kesalahan autentikasi diblokir, dan payload invalid dikarantina.

Database disimpan di direktori milik aplikasi, dipisahkan berdasarkan hash SHA-256 dari `deviceId` agar event perangkat lama tidak terkirim sebagai perangkat baru. Library tidak menyimpan credential di tabel POP. Pada Android, HTTP Local tanpa TLS mungkin memerlukan pengaturan _cleartext traffic_ pada aplikasi pemakai; library tidak mengubah kebijakan jaringan aplikasi.

<a id="build-dan-tes"></a>

## 🧪 Build dan tes

Gunakan JDK dan Android SDK yang kompatibel dengan versi di `gradle/libs.versions.toml` (saat ini Kotlin 2.3.20, Gradle 9.1.0, AGP 9.0.1, `compileSdk 36`). Gradle wrapper sudah tersedia. Aplikasi pemakai perlu compiler Kotlin yang dapat membaca metadata Kotlin 2.3; kompatibilitas perlu diuji pada versi Kotlin aplikasi target.

```bash
./gradlew :proof-of-play:jvmTest
./gradlew :proof-of-play:compileAndroidMain
./gradlew :proof-of-play:publishToMavenLocal
./gradlew :androidApp:assembleDebug
./gradlew :desktopApp:classes
```

Pada Windows, gunakan `gradlew.bat`. Tes JVM mencakup outbox, mapping payload, transport, autentikasi, dan integrasi terhadap server loopback lokal. Sample Local Android sudah diuji di perangkat fisik; pengiriman ke server Cloud produksi masih perlu diverifikasi sebelum dipakai di produksi.

<a id="struktur-repository"></a>

## 🗂️ Struktur repository

```text
ProofOfPlayKmp/
├── README.md                # dokumentasi Inggris (utama)
├── README.id.md             # dokumentasi Indonesia
├── build-logic/             # convention plugin untuk konfigurasi build library
├── docs/MAVEN_CENTRAL.md    # panduan Maven bahasa Inggris
├── docs/MAVEN_CENTRAL.id.md # panduan Maven bahasa Indonesia
├── docs/media/              # tangkapan layar dan pratinjau terminal sample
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
├── samples/android/        # contoh Android Kotlin + XML dan penerima Local
├── samples/desktop/        # contoh JVM Linux/Windows dan penerima Local
└── LICENSE                 # MIT
```

Konfigurasi plugin library terpusat di `build-logic`, sedangkan versi dan dependensi ada di `gradle/libs.versions.toml`. `androidApp` dan `desktopApp` memakai UI dari `shared`. Ketiga modul contoh tersebut terpisah dari `proof-of-play`; source library tidak bergantung pada aplikasi contoh atau project DSS Player. Aplikasi contoh belum menyediakan credential POP atau mengirim event playback.

Contoh POP yang memakai artefak Maven lokal tersedia di `:samples:android` dan `:samples:desktop`. Keduanya memiliki penerima Local sementara dan menguji START/END tanpa credential Cloud. Perintah menjalankannya ada di [panduan Maven](docs/MAVEN_CENTRAL.id.md#uji-contoh-android-linux-dan-windows).

<a id="keamanan-dan-batasan"></a>

## 🔐 Keamanan dan batasan

- Jangan menaruh provision key atau token produksi di source, dokumentasi, log, atau berkas yang di-commit. Memberikan provision key kepada aplikasi klien tetap memungkinkan key diekstrak dari proses atau binary; server harus membatasi hak dan laju provisioning.
- Dengan `ProvisionKey`, Cloud memperoleh token perangkat sebelum batch pertama dan mencoba provisioning ulang jika batch mendapat HTTP 401. Kontrak saat ini tidak mengembalikan waktu kedaluwarsa token, sehingga kedaluwarsa diketahui dari 401, bukan diperiksa lebih awal.
- Token perangkat divalidasi sesuai format Bearer sebelum dipakai. Body respons error dan pesan exception tidak ditulis ke outbox atau diagnostik POP; yang disimpan hanya status HTTP atau kegagalan umum.
- Penyimpanan token bawaan hanya ada di memori proses. Jika aplikasi menyediakan `PopCredentialStore` persisten, aplikasi wajib melindungi tokennya; library tidak mengenkripsi penyimpanan milik aplikasi tersebut.
- Gunakan HTTPS untuk Cloud. Local tanpa autentikasi hanya boleh diakses melalui loopback pada perangkat yang sama.
- Inisialisasi Android dari `Application` pada setiap proses baru. Worker akan mencoba ulang jika aplikasi belum menyediakan konfigurasi runtime.
- Library belum memberi UI untuk melihat atau memulihkan batch yang dikarantina. Statusnya tersedia melalui `queueSnapshot()`.
- Kontrak POP V2 dan contoh server produksi masih perlu diverifikasi secara end-to-end sebelum rilis stabil.

<a id="lisensi"></a>

## 📄 Lisensi

MIT. Lihat [LICENSE](LICENSE). Header source mencantumkan Muhamad Syafii sebagai pemegang hak cipta dan `SPDX-License-Identifier: MIT`.
