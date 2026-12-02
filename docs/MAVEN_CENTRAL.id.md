# Instalasi dan publikasi Maven

**Bahasa:** [English](MAVEN_CENTRAL.md) | Bahasa Indonesia · [README utama](../README.id.md)

Panduan ini menjelaskan cara memasang Proof of Play KMP dari Maven Central, mencoba artefak melalui Maven lokal, dan menerbitkan versi berikutnya. Versi `0.1.0` sudah tersedia di Maven Central.

## Instalasi dari Maven Central

Tambahkan repository berikut pada `settings.gradle.kts` aplikasi pemakai:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

Tambahkan dependency pada modul aplikasi Android XML/Jetpack Compose, atau pada source set Android/JVM aplikasi CMP/KMP seperti dijelaskan dalam [README](../README.id.md#mulai-menggunakan-library):

```kotlin
dependencies {
    implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
}
```

`io.github.muhamadsyafii` adalah Maven group yang sudah diterbitkan. Pengguna Maven Central tidak memerlukan `mavenLocal()`. Package API Kotlin tetap `com.apex.proofofplay`.

## Instalasi untuk uji lokal

Modul Gradle bernama `:proof-of-play` dan package API utamanya `com.apex.proofofplay`. `mavenLocal()` hanya tersedia di komputer tempat perintah publish dijalankan. Pengguna lain tidak dapat mengambil artefak lokal melalui internet.

Jalankan `./gradlew :proof-of-play:publishToMavenLocal` di repository ini. Perintah tersebut menghasilkan root KMP metadata, AAR Android, dan JAR JVM dengan versi awal `0.1.0-SNAPSHOT`.

Pada `settings.gradle.kts` project pemakai, tambahkan `mavenLocal()` ke repository dependency:

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenLocal()
        google()
        mavenCentral()
    }
}
```

Lalu tambahkan dependency pada `build.gradle.kts` modul pemakai:

```kotlin
dependencies {
    implementation("com.apex.proofofplay:proof-of-play:0.1.0-SNAPSHOT")
}
```

Pada aplikasi Android XML/Jetpack Compose, dependency dipasang di modul aplikasi Android. Pada aplikasi KMP, pasang pada source set yang hanya menargetkan Android/JVM; library belum memiliki varian iOS atau Web. Versi dapat diganti saat build dengan `-PpopVersion=...` untuk uji lokal. Untuk pengembangan dalam satu Gradle build, gunakan `implementation(project(":proof-of-play"))` setelah modul disertakan dalam `settings.gradle.kts`.

### Uji contoh Android, Linux, dan Windows

Kedua modul contoh memakai koordinat rilis publik, dengan `mavenLocal()` didahulukan jika ada salinan lokal yang sudah dipasang. Mereka membuat server POP Local pada `127.0.0.1` dengan port acak. Tidak perlu token Cloud atau server eksternal.

Contoh desktop mencetak trace HTTP POP yang disanitasi ke konsol. Contoh Android debug memasang [Chucker](https://github.com/ChuckerTeam/chucker) pada klien OkHttp internal library; tekan **Open Chucker** untuk melihat request dan response yang sebenarnya. Dashboard juga menampilkan ringkasan trace yang disanitasi. Chucker hanya menjadi dependency aplikasi contoh, bukan library POP yang diterbitkan. Varian Android release memakai artefak no-op Chucker.

Lihat [tangkapan layar sample dan pratinjau terminal desktop](../README.id.md#pratinjau-sample).

Dari root repository, publikasikan dahulu artefak ke Maven lokal dengan koordinat yang sama. Untuk Linux:

```bash
./gradlew :proof-of-play:jvmTest :proof-of-play:publishToMavenLocal -PpopGroup=io.github.muhamadsyafii -PpopVersion=0.1.0
./gradlew :samples:desktop:run
```

Untuk Windows, jalankan perintah yang sama memakai wrapper Windows:

```bat
gradlew.bat :proof-of-play:jvmTest :proof-of-play:publishToMavenLocal -PpopGroup=io.github.muhamadsyafii -PpopVersion=0.1.0
gradlew.bat :samples:desktop:run
```

Output sukses desktop: `POP desktop sample passed: START and END delivered, queue empty.` Contoh ini menghapus database sementara setelah selesai. Karena memakai JVM, source contoh yang sama berlaku di Linux dan Windows. Build dan run di Windows tetap perlu diuji pada mesin Windows.

Untuk menjalankan launcher Linux hasil instalasi yang terlihat pada [tangkapan layar sample](../README.id.md#pratinjau-sample):

```bash
./gradlew :samples:desktop:installDist
./samples/desktop/build/install/desktop/bin/desktop
```

Untuk Android, setelah publikasi lokal di atas, sambungkan perangkat atau jalankan emulator, lalu instal contoh Kotlin + XML:

```bash
./gradlew :samples:android:installDebug
```

Di Windows gunakan `gradlew.bat :samples:android:installDebug`. Buka **POP Android Sample**, tekan **Start playback**, lalu **End playback**. Dashboard menampilkan event yang diterima dan yang masih tertunda; **Refresh delivery status** memperbarui angkanya. Tekan **Open Chucker** untuk melihat transaksi `POST /v1/pop/batches`. Aplikasi ini memulai penerima Local di proses Android sendiri, sehingga alamat `127.0.0.1` mengarah ke perangkat/emulator itu sendiri. Contoh Android mengaktifkan cleartext untuk pengujian loopback; aplikasi produksi menetapkan kebijakan jaringannya sendiri. Notifikasi Chucker bersifat opsional dan di Android 13+ mungkin perlu izin notifikasi; tombol dalam aplikasi membuka UI secara langsung.

## Publikasi versi berikutnya ke Maven Central

Hanya modul `:proof-of-play` yang dipublikasikan. `androidApp`, `desktopApp`, `shared`, `:samples:android`, dan `:samples:desktop` tidak ikut diterbitkan. Konfigurasi ada di convention plugin `build-logic`, menggunakan plugin Maven Publish dari Vanniktech untuk menghasilkan metadata KMP, AAR Android, JAR JVM, sources, Javadoc, POM, dan tanda tangan rilis. Javadoc JAR yang dihasilkan saat ini masih kosong.

Sebelum menerbitkan versi berikutnya:

1. Pastikan `io.github.muhamadsyafii` masih terverifikasi di [Central Portal](https://central.sonatype.com/) dan user token Portal masih aktif.
2. Simpan private key GPG dan user token Portal di luar repository. Public key untuk `0.1.0` sudah didistribusikan; publikasikan public key baru jika kunci penandatanganan berubah.
3. Tetapkan versi baru tanpa akhiran `-SNAPSHOT`. Versi yang sudah diterbitkan tidak bisa diubah; jangan unggah `0.1.0` lagi. Periksa hasil build dan POM sebelum mengunggah.

Sediakan credential sebagai environment variable Gradle pada sesi terminal yang aman:

```bash
export ORG_GRADLE_PROJECT_mavenCentralUsername="<username-user-token>"
export ORG_GRADLE_PROJECT_mavenCentralPassword="<password-user-token>"
export ORG_GRADLE_PROJECT_signingInMemoryKey="<private-key-GPG-ASCII-armored>"
export ORG_GRADLE_PROJECT_signingInMemoryKeyPassword="<passphrase-kunci>"
```

Alternatifnya, simpan nilai tersebut di `~/.gradle/gradle.properties` milik pengguna, bukan di `gradle.properties` repository. Jangan masukkan nilai rahasia dalam argumen perintah, source, log, atau commit. `signingInMemoryKeyPassword` boleh dihilangkan jika kuncinya tidak memakai passphrase.

Verifikasi artefak pada Maven lokal terlebih dahulu:

```bash
./gradlew :proof-of-play:jvmTest :proof-of-play:publishToMavenLocal -PpopGroup=io.github.muhamadsyafii -PpopVersion=X.Y.Z
```

Setelah namespace, credential, dan artefak siap, unggah **hanya** modul library ke Central Portal:

```bash
./gradlew :proof-of-play:publishToMavenCentral -PpopGroup=io.github.muhamadsyafii -PpopVersion=X.Y.Z --no-configuration-cache
```

Ganti `X.Y.Z` dengan versi baru di kedua perintah. Perintah upload membuat deployment untuk divalidasi; publikasi final dilakukan secara manual dari halaman **Deployments** di Central Portal. Setelah statusnya published dan artefak bisa diunduh melalui `mavenCentral()`, buat tag Git yang sesuai dan umumkan koordinat rilis.

Referensi: [persyaratan Maven Central](https://central.sonatype.org/publish/requirements/), [verifikasi namespace](https://central.sonatype.org/register/namespace/), dan [panduan plugin publikasi](https://vanniktech.github.io/gradle-maven-publish-plugin/central/).
