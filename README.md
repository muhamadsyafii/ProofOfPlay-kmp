<div align="center">
  <h1>🎬 Proof of Play KMP</h1>
  <p><strong>Reliable playback evidence for Android and desktop JVM.</strong></p>
  <p>A headless Kotlin Multiplatform library that records and delivers Proof of Play (POP) events.</p>
  <p>
    <a href="https://central.sonatype.com/artifact/io.github.muhamadsyafii/proof-of-play/0.1.0"><img alt="Maven Central 0.1.0" src="https://img.shields.io/badge/Maven_Central-0.1.0-2563EB?style=flat-square"></a>
    <a href="#platform-support"><img alt="Android API 24+" src="https://img.shields.io/badge/Android-API_24%2B-3DDC84?style=flat-square&amp;logo=android&amp;logoColor=white"></a>
    <a href="#platform-support"><img alt="Desktop JVM" src="https://img.shields.io/badge/Desktop-JVM-7C3AED?style=flat-square"></a>
    <a href="LICENSE"><img alt="MIT License" src="https://img.shields.io/badge/License-MIT-64748B?style=flat-square"></a>
  </p>
  <p>
    <a href="#quick-start">🚀 Quick start</a> · <a href="#guides-by-project-type">📱 Platform guides</a> · <a href="#sample-previews">🖼️ Samples</a> · <a href="docs/MAVEN_CENTRAL.md">📦 Maven guide</a> · <a href="README.id.md">🇮🇩 Bahasa Indonesia</a>
  </p>
</div>

> [!NOTE]
> **Public preview `0.1.0`** is available on Maven Central for Android and desktop JVM. JVM and Android builds and JVM tests passed during development, and the Local sample ran on a physical Android device. Production Cloud integration has not yet been verified.

<a id="quick-start"></a>

## 🚀 Quick start

Add `mavenCentral()` to your dependency repositories. For an Android XML or Jetpack Compose app, add this to the app module:

```kotlin
dependencies {
    implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
}
```

Initialize once when the app process starts, then record playback `START` and `END` with the same client. CMP/KMP projects place the dependency in their Android/JVM source sets; see the [platform guides](#guides-by-project-type). The [Maven guide](docs/MAVEN_CENTRAL.md#install-from-maven-central) covers repository setup, and the [configuration guide](#getting-started) covers Cloud, Local, or both.

<a id="features"></a>

## ✨ Features

- Record `START` and `END` events, playback end reasons, and actual duration.
- Persist events and active sessions in Room/SQLite before upload. Sessions left open after process termination are closed with `PROCESS_RESTARTED` on the next initialization.
- Send POP V2 batches of up to 50 events to Cloud and/or Local, with separate queues and acknowledgements. The same event keeps the same `event_id` at both destinations.
- Retain `batch_id` across retries, honor `Retry-After`, and quarantine permanently rejected payloads.
- Use WorkManager on Android and a coroutine reconciliation loop on desktop JVM.
- Accept all server URLs and credentials at runtime. The library binary contains no default base URL, provision key, or token.

The library does not play media, determine when playback starts, or provide UI components. The host application reports events from its own player.

<a id="platform-support"></a>

## 🧩 Platform support

| Consumer                       | Library target | Status                                   |
| ------------------------------ | -------------- | ---------------------------------------- |
| Android Kotlin + XML           | Android        | Supported through the regular Kotlin API |
| Android + Jetpack Compose      | Android        | Supported through the same API           |
| Compose Multiplatform Android  | Android        | Supported                                |
| Compose Multiplatform desktop  | JVM            | Supported                                |
| KMP without shared UI          | Android/JVM    | Supported on those targets               |
| iOS, Web, other Native targets | —              | No target or implementation yet          |

Android configuration in this repository:

| Setting         | Value   | Applies to              | Meaning                                                            |
| --------------- | ------- | ----------------------- | ------------------------------------------------------------------ |
| `minSdk`        | 24      | Library and sample apps | Lowest supported Android API level                                 |
| `compileSdk`    | 36      | Library and sample apps | API level used for compilation; **not** the maximum device version |
| `targetSdk`     | 36      | Sample apps only        | Android behavior target; consumers set their own value             |
| `maxSdkVersion` | Not set | Library and sample apps | No upper Android version limit declared in the manifest            |

The library has not been tested on every Android version newer than API 36; verify runtime compatibility on your target devices. The `:proof-of-play` module does not use Compose, so XML apps do not need Compose to use POP. Android and desktop consumers receive their respective KMP target artifacts.

<a id="sample-previews"></a>

## 🖼️ Sample previews

The Android Kotlin + XML sample records START and END, then shows the accepted event count and queue state. Its debug build opens Chucker to inspect the two Local API calls:

<table>
  <tr><th>Android sample dashboard</th><th>Chucker HTTP inspector</th></tr>
  <tr>
    <td><img src="docs/media/android-sample.png" width="300" alt="Android sample showing two accepted events and an empty queue"></td>
    <td><img src="docs/media/android-chucker.png" width="300" alt="Chucker showing two POST requests with HTTP 202 responses"></td>
  </tr>
</table>

The desktop sample is a command-line program. This screenshot was captured from its installed Linux launcher after a successful run; the same JVM source is intended for Windows, where runtime behavior has not yet been verified:

![Linux terminal running the POP desktop sample, showing an HTTP 202 response and an empty queue](docs/media/desktop-sample.png)

<a id="maven-installation-and-publishing"></a>

## 📦 Maven installation and publishing

The [Maven guide](docs/MAVEN_CENTRAL.md) covers installation of `io.github.muhamadsyafii:proof-of-play:0.1.0`, local Maven testing, and publishing future versions.

Read the [0.1.0 release notes](docs/releases/0.1.0.md).

<a id="getting-started"></a>

## ⚙️ Getting started

The platform examples below use the published `0.1.0` release. Add `mavenCentral()` to your dependency repositories as shown in the [Maven installation guide](docs/MAVEN_CENTRAL.md#install-from-maven-central).

Flow: **prepare configuration → call `init` once when the app process starts → reuse the same client during playback**. Activities, fragments, composables, and player classes do not each need to call `init`. After Android recreates the process, `Application` initializes the library again.

### Values passed to `init`

`ProofOfPlayConfig` accepts:

| Parameter         | Required                 | Description                                                                               |
| ----------------- | ------------------------ | ----------------------------------------------------------------------------------------- |
| `deviceId`        | Yes                      | Device ID, 1–128 characters without surrounding spaces; used in the header and batch body |
| `appVersion`      | Yes                      | Host application version included in the batch payload                                    |
| `cloud`           | At least one destination | `CloudEndpoint(baseUrl, credentials)`; HTTPS only                                         |
| `local`           | At least one destination | `LocalEndpoint(baseUrl)`; loopback only, without a token                                  |
| `networkObserver` | No                       | Optional sanitized HTTP request/response events for diagnostics                           |

Set at least one of `cloud` or `local`. `baseUrl` is the server base address; do not include `/v1/pop/batches` or `/v1/pop/auth/token`. URLs containing a query, fragment, or credentials are rejected.

Choose one Cloud credential type:

- `CloudCredentials.ProvisionKey(value, headerName)`: the host supplies the provision key and the HTTP header name required by the server. The library obtains a device token through `POST /v1/pop/auth/token`, then uses it for batches. The header name is required and must be valid; there is no default provision header name.
- `CloudCredentials.DeviceToken(token)`: the host already has a device token and supplies it directly.

`value` is the **secret credential**; `headerName` is the **header name**, such as `"X-Provision-Key"` if the server expects it. The library sends `headerName: value` only when requesting a Cloud token. Cloud batches then use `Authorization: Bearer <token>`; Local remains unauthenticated. `DeviceToken` does not require a header name.

Local follows the current FA Vision Client contract: `POST /v1/pop/batches` without a bearer token, only to `localhost`, `127.0.0.1`, or an IPv6 loopback address. `127.0.0.1` points to the device running the library. Unauthenticated LAN addresses are rejected for Local.

Platform-specific `init` parameters:

- Android: `context`, `config`, optional `credentialStore`, and optional OkHttp `networkInterceptor` for host-owned diagnostics such as Chucker.
- Desktop JVM: absolute `baseDirectory`, `config`, and optional `credentialStore`.

The default `credentialStore` keeps tokens only in process memory. To reuse a token after restart, provide a secure host-owned `PopCredentialStore`. The library does not write the provision key to its database. On Android, initializing from `Application` startup makes runtime configuration available to WorkManager. `init` is a `suspend` function; call it from an application coroutine without blocking the main thread.

`networkObserver = PopNetworkObserver { trace -> ... }` provides optional POP HTTP diagnostics on Android and desktop JVM. A trace contains the destination, request/response/failure phase, endpoint path, HTTP status when available, and batch event count. It contains no URL, device ID, headers, token, or payload. The callback runs during delivery and should return promptly; observer failures do not stop delivery.

For full request inspection of Local test traffic in an Android debug app, add Chucker's `library` dependency to `debugImplementation` and `library-no-op` to `releaseImplementation`, then pass `ChuckerInterceptor.Builder(applicationContext).redactHeaders("Authorization", "Cookie").build()` as `networkInterceptor` in `AndroidProofOfPlay.init()`. The [Android sample](samples/android/src/main/kotlin/com/apex/proofofplay/sample/android/SampleApplication.kt) shows a working Local setup. Chucker captures bodies and device data, so enable it only in development builds.

Header redaction does **not** hide a device token returned in the Cloud token response body. The sample only uses Local; for tests with real Cloud credentials, use the sanitized `networkObserver` instead of capturing full traffic.

A second Android initialization with a different configuration in the same process is rejected. To change URLs or credentials, call `AndroidProofOfPlay.shutdown()` and then `init` again; unsent events remain in that device’s storage.

### Choose a Cloud/Local configuration

Choose **one** configuration below based on your delivery destinations. The host supplies `deviceId`, `cloudUrl`, and `provisionKey`; do not put production credentials in source or a public repository. The Android examples use the host application’s `BuildConfig.VERSION_NAME`. On desktop JVM, pass your desktop application version as `appVersion`.

#### Cloud only

Events are sent only to the Cloud server. `X-Provision-Key` below is an example server contract; replace it if your server requires another header name. `provisionKey` is the **secret value** supplied by the host at runtime.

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

If the host already has a Cloud device token, use `credentials = CloudCredentials.DeviceToken(token)` instead of `ProvisionKey`; no `headerName` is needed. In this mode, the host must supply a new token if the old one is rejected because the library has no provision key to obtain a replacement.

#### Local only

Events are sent only to a POP server **on the same device**. No Cloud endpoint, provision key, or bearer token is needed.

```kotlin
val popConfig = ProofOfPlayConfig(
    deviceId = deviceId,
    appVersion = BuildConfig.VERSION_NAME,
    local = LocalEndpoint(baseUrl = "http://127.0.0.1:7777"),
)
```

In an Android emulator, `127.0.0.1` points to the emulator itself. A server running on the host computer is not a same-device Local server under this library’s contract.

If Local uses HTTP, the Android host may need to allow cleartext traffic for that address.

#### Cloud and Local

Provide both endpoints when the same event must reach both destinations. The library tracks delivery state independently for each destination.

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

How the three configurations differ:

| Configuration   | Authentication                                                          | Delivery destination                         | If delivery fails                                                                            |
| --------------- | ----------------------------------------------------------------------- | -------------------------------------------- | -------------------------------------------------------------------------------------------- |
| Cloud only      | Exchange a provision key for a device token, or supply a token directly | Cloud                                        | The event remains in the Cloud queue for retry or is marked according to the server response |
| Local only      | No token                                                                | Same-device loopback server                  | The event remains in the Local queue for retry or is marked according to the server response |
| Cloud and Local | Cloud uses a token; Local does not                                      | Both receive a copy with the same `event_id` | Destination states are separate; one failure does not clear the other queue                  |

With `ProvisionKey`, the library sends `POST /v1/pop/auth/token` using the supplied `headerName` and `value`. The returned device token becomes the bearer token for `POST /v1/pop/batches`. `init` prepares storage and delivery scheduling; network requests may happen later as the queue drains. To check Cloud authentication early, call `pop.ensureProvisioned()` after `init`; results are `READY`, `RETRYABLE_FAILURE`, `REJECTED`, or `NOT_CONFIGURED`. Local-only configuration returns `READY` without a Cloud request.

<a id="guides-by-project-type"></a>

## 📱 Guides by project type

All project types use one of the `ProofOfPlayConfig` options above. They differ in where `init` is called and how `ProofOfPlayClient` is passed to the player.

- [Android Kotlin with XML layouts](#android-kotlin-with-xml-layouts)
- [Android Jetpack Compose](#android-jetpack-compose)
- [Compose Multiplatform (CMP)](#compose-multiplatform-cmp)
- [Kotlin Multiplatform (KMP) without Compose UI](#kotlin-multiplatform-kmp-without-compose-ui)

<a id="android-kotlin-with-xml-layouts"></a>

### Android Kotlin with XML layouts

1. Add the library dependency to the Android app module. XML apps do not need to enable Compose.
2. Call `AndroidProofOfPlay.init()` **once per process** from `Application`, then retain the client for activities or player classes.
3. Call `recordStart`/`recordEnd` in a coroutine from callbacks that report actual media start/end.

The following `Application` retains the result of `init` as a `Deferred` so activities can await initialization. `loadPopConfig()` belongs to the host and returns one of the configurations above; the library does not read credentials from `BuildConfig` automatically.

```kotlin
class PlayerApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val popClient: Deferred<ProofOfPlayClient> by lazy {
        appScope.async(start = CoroutineStart.LAZY) {
            AndroidProofOfPlay.init(
                context = this@PlayerApplication,
                config = loadPopConfig(), // implemented by the host application
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        popClient.start()
    }
}
```

Add `android:name` to the existing `<application>` element in the host manifest:

```xml
<application android:name=".PlayerApplication" />
```

Example from an XML-based Activity (`lifecycleScope` comes from AndroidX Lifecycle):

```kotlin
lifecycleScope.launch {
    val pop = (application as PlayerApplication).popClient.await()
    pop.recordStart(startInput) // call when playback actually starts
}
```

When playback ends, call `recordEnd(endInput)` with the same `playbackToken`. `popClient.await()` can fail if configuration or initialization fails; handle that in the host’s normal error flow. If URLs or credentials become available only after login or device activation, call `init` once after obtaining them. Do not use empty strings as placeholders. Do not call `shutdown()` from `Activity.onDestroy()`.

<a id="android-jetpack-compose"></a>

### Android Jetpack Compose

Use **the same Android initialization in `Application`** as the XML example. Compose needs no separate library configuration. Pass `popClient` from `Application` to a ViewModel or player layer, then report events from actual playback callbacks:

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

Provide `popClient` to the ViewModel through a factory or the host’s dependency injection. A composable calls ViewModel methods when the player reports START/END; do not call `init` inside a composable or record START merely because of recomposition. `viewModelScope` comes from AndroidX Lifecycle.

<a id="compose-multiplatform-cmp"></a>

### Compose Multiplatform (CMP)

For CMP projects targeting **only Android and desktop JVM**, add the library to the CMP module’s `commonMain` so shared code can use `ProofOfPlayClient`:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
        }
    }
}
```

Use the same Cloud/Local configuration and select the entry point for each platform:

| CMP target  | Initialization location                                            | Entry point                                      |
| ----------- | ------------------------------------------------------------------ | ------------------------------------------------ |
| Android     | Once per process from Android `Application`, as in the XML example | `AndroidProofOfPlay.init(context, config)`       |
| Desktop JVM | Once from a desktop startup coroutine                              | `DesktopProofOfPlay.init(baseDirectory, config)` |

Desktop Local-only example; `baseDirectory` must be an absolute application-owned directory:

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

Desktop Cloud-only example:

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

Retain the client while the app runs and call `pop.close()` when the desktop app exits.

Shared CMP code can receive `ProofOfPlayClient` from its Android/JVM host and call the same recording API. If the CMP project also targets iOS or Web, do not place this dependency in `commonMain` shared by all targets; the library has no variants for those targets. Add it to Android/JVM source sets and create a host abstraction where needed.

<a id="kotlin-multiplatform-kmp-without-compose-ui"></a>

### Kotlin Multiplatform (KMP) without Compose UI

KMP does not need Compose to use this library. For projects with **only Android and JVM targets**, add it to `commonMain` as shown in the CMP Gradle example. Shared recording logic can use the same `ProofOfPlayClient` on both targets. Each host still initializes its own client: `AndroidProofOfPlay.init()` in `androidMain` and `DesktopProofOfPlay.init()` in `jvmMain`.

```kotlin
// Example in commonMain of an Android/JVM-only KMP project.
class PlaybackReporter(private val pop: ProofOfPlayClient) {
    suspend fun started(input: PlaybackStartedInput) = pop.recordStart(input)
    suspend fun ended(input: PlaybackEndedInput) = pop.recordEnd(input)
}
```

The Android/JVM host creates `PlaybackReporter` after `init` completes and passes it to shared logic. If the KMP project also targets iOS, Web, or other Native platforms, do not add POP to `commonMain` for every target. Add it only to the Android/JVM source sets:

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

In this layout, library types are unavailable in `commonMain`; use host-owned models and interfaces to connect shared code to Android/JVM implementations. The library has no iOS, Web, or other Native target yet.

<a id="recording-playback"></a>

## 🎞️ Recording playback

Player code uses the same API with XML or Compose:

```kotlin
pop.recordStart(
    PlaybackStartedInput(
        playbackToken = playbackId, // unique to one active playback
        mediaType = "VIDEO",
        contentId = contentId,     // string; it need not be numeric
        occurredAtEpochMs = startTimeMillis,
        displayId = displayId,     // positive numeric ID; 0 means omitted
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

`recordStart` and `recordEnd` are `suspend` functions. Use the same `playbackToken` for START and END. `contentId` must be non-blank. Optional IDs such as `displayId`, `scheduleId`, `layoutId`, and `widgetId` are sent only when positive.

Player integration sequence:

1. Create a unique `playbackToken` for one playback, such as a UUID. Retain it until that playback ends.
2. When media actually begins playing, call `recordStart` with the event time in `occurredAtEpochMs` (`System.currentTimeMillis()` on Android/JVM). This persists the event before scheduling upload. Its return value is a POP session ID, **not** a replacement for `playbackToken`.
3. When media completes, fails, or is skipped, call `recordEnd` with the same `playbackToken`, the appropriate reason, and the actual end time. END for an inactive token is ignored.
4. If the whole player is paused or resumed, use `pauseAll`/`resumeAll` to keep actual durations accurate. If all playback stops without per-item END events, use `interruptAll` with the appropriate reason. All three operations apply to every active session.

Example of inspecting the queue after recording events:

```kotlin
val snapshot = pop.queueSnapshot()
println("Pending: ${snapshot.pending}, blocked: ${snapshot.authBlocked}")
snapshot.destinations.forEach { destination ->
    println("${destination.destination}: ${destination.pending} pending")
}
```

`pending` counts events awaiting delivery or retry; `inFlight` counts events claimed for a batch; `authBlocked` counts authentication-blocked events; and `quarantined` counts permanently rejected events. `activeSessions` counts playbacks without END. With Cloud and Local enabled, inspect `snapshot.destinations` for each queue. `clearLocalData()` deletes this device’s local POP data; use it only for an intentional reset.

Call `close()` when a desktop app exits. On Android, call `AndroidProofOfPlay.shutdown()` only when intentionally stopping POP or changing its configuration; do not call it from `Activity.onDestroy()`. Closing preserves the outbox in device storage.

<a id="delivery-and-storage"></a>

## 🔄 Delivery and storage

Payloads use `payload_version = 2`; `X-Device-Id` matches `device_id` in the body; endpoint paths are fixed. Cloud sends `Authorization: Bearer <token>`; Local sends no Authorization header. A destination batch leaves the outbox only after a `200`/`202` response with matching `batch_id` and `accepted` count. Temporary failures are retried, authentication failures are blocked, and invalid payloads are quarantined.

The database lives in an application-owned directory, separated by a SHA-256 hash of `deviceId` so events from an old device identity are not sent as a new one. The library stores no credentials in POP tables. On Android, HTTP Local without TLS may require a cleartext traffic setting in the host app; the library does not change the host’s network policy.

<a id="build-and-test"></a>

## 🧪 Build and test

Use a JDK and Android SDK compatible with `gradle/libs.versions.toml` (currently Kotlin 2.3.20, Gradle 9.1.0, AGP 9.0.1, and `compileSdk 36`). The Gradle wrapper is included. Consumer apps need a Kotlin compiler that can read Kotlin 2.3 metadata; verify compatibility with the app’s Kotlin version.

```bash
./gradlew :proof-of-play:jvmTest
./gradlew :proof-of-play:compileAndroidMain
./gradlew :proof-of-play:publishToMavenLocal
./gradlew :androidApp:assembleDebug
./gradlew :desktopApp:classes
```

On Windows, use `gradlew.bat`. JVM tests cover the outbox, payload mapping, transport, authentication, and integration with a local loopback server. The Android Local sample was tested on a physical device; delivery to a production Cloud server still needs verification before production use.

<a id="repository-structure"></a>

## 🗂️ Repository structure

```text
ProofOfPlayKmp/
├── README.md                # English documentation (default)
├── README.id.md             # Indonesian documentation
├── build-logic/             # convention plugin for the library build
├── docs/MAVEN_CENTRAL.md    # dependency installation and publishing guide
├── docs/MAVEN_CENTRAL.id.md # Indonesian Maven guide
├── docs/media/              # sample screenshots and terminal preview
├── gradle/                  # version catalog and Gradle wrapper
├── androidApp/              # Android app generated by the KMP wizard
├── desktopApp/              # desktop app generated by the KMP wizard
├── shared/                  # shared Compose UI for the wizard apps
├── proof-of-play/
│   ├── build.gradle.kts     # applies com.apex.proofofplay.library
│   ├── schemas/             # Room schemas tracked in Git
│   └── src/
│       ├── commonMain/      # API, outbox, transport, and delivery logic
│       ├── androidMain/     # WorkManager, Android Room, OkHttp
│       ├── jvmMain/         # desktop scheduler, JVM Room, CIO
│       ├── commonTest/
│       └── jvmTest/
├── samples/android/        # Android Kotlin + XML sample and Local receiver
├── samples/desktop/        # Linux/Windows JVM sample and Local receiver
└── LICENSE                 # MIT
```

The library convention plugin lives in `build-logic`; versions and dependencies live in `gradle/libs.versions.toml`. `androidApp` and `desktopApp` use the UI in `shared`. These three wizard modules are separate from `proof-of-play`; the library does not depend on the samples or the DSS Player project. The wizard apps do not yet configure POP credentials or report playback events.

Working POP examples are available in `:samples:android` and `:samples:desktop`. Both consume the local Maven artifact, run a temporary Local receiver, and exercise START/END without Cloud credentials. See the [Maven guide](docs/MAVEN_CENTRAL.md#run-the-android-linux-and-windows-samples) for commands.

<a id="security-and-limitations"></a>

## 🔐 Security and limitations

- Do not put production provision keys or tokens in source, documentation, logs, or committed files. A provision key supplied to a client app can still be extracted from its process or binary; the server should limit provisioning privileges and rate.
- With `ProvisionKey`, Cloud obtains a device token before the first batch and retries provisioning after a batch returns HTTP 401. No token expiry time is returned by the current contract, so expiry is detected through 401 rather than proactively.
- Device tokens are checked against Bearer token syntax before use. Error response bodies and exception messages are not written to the outbox or POP diagnostics; only HTTP status or a generic failure is retained.
- The default token store is process memory. A host-supplied persistent `PopCredentialStore` must protect the token; the library does not encrypt that store for the host.
- Use HTTPS for Cloud. Unauthenticated Local must be reachable only through same-device loopback.
- Initialize Android from `Application` in each new process. Workers retry if the host has not supplied runtime configuration yet.
- The library does not provide a UI to inspect or recover quarantined batches. Their status is available through `queueSnapshot()`.
- The POP V2 contract and production server integration still need end-to-end verification before a stable release.

<a id="license"></a>

## 📄 License

MIT. See [LICENSE](LICENSE). Source headers identify Muhamad Syafii as copyright holder and include `SPDX-License-Identifier: MIT`.
