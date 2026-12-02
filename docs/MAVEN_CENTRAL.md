# Maven installation and publishing

**Language:** English | [Bahasa Indonesia](MAVEN_CENTRAL.id.md) · [Main README](../README.md)

This guide covers installing Proof of Play KMP from Maven Central, testing a local Maven artifact, and publishing future versions. Version `0.1.0` is available from Maven Central.

## Install from Maven Central

Add Maven Central to the consumer app's `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

Add the dependency to an Android XML/Jetpack Compose app module, or to Android/JVM source sets in CMP/KMP as described in the [README](../README.md#getting-started):

```kotlin
dependencies {
    implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
}
```

`io.github.muhamadsyafii` is the published Maven group. Maven Central consumers do not need `mavenLocal()`. The Kotlin API package remains `com.apex.proofofplay`.

## Install for local testing

The Gradle module is `:proof-of-play`, and its main API package is `com.apex.proofofplay`. `mavenLocal()` is available only on the machine that runs the publish command. Other users cannot download that local artifact over the internet.

Run `./gradlew :proof-of-play:publishToMavenLocal` in this repository. It produces root KMP metadata, an Android AAR, and a JVM JAR with the default version `0.1.0-SNAPSHOT`.

In the consumer project's `settings.gradle.kts`, add `mavenLocal()` to dependency repositories:

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenLocal()
        google()
        mavenCentral()
    }
}
```

Then add the dependency to the consumer module's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.apex.proofofplay:proof-of-play:0.1.0-SNAPSHOT")
}
```

In an Android XML/Jetpack Compose app, add the dependency to the Android app module. In a KMP app, add it to source sets targeting only Android/JVM; the library has no iOS or Web variants. Override the local test version with `-PpopVersion=...` if needed. For development within one Gradle build, use `implementation(project(":proof-of-play"))` after including the module in `settings.gradle.kts`.

### Run the Android, Linux, and Windows samples

Both sample modules use the published release coordinates, with `mavenLocal()` taking precedence when a local copy has been installed. They run a POP Local receiver on `127.0.0.1` with a random port. No Cloud token or external server is needed.

The desktop sample prints sanitized POP HTTP traces to its console. The Android debug sample attaches [Chucker](https://github.com/ChuckerTeam/chucker) to the library's internal OkHttp client; tap **Open Chucker** to inspect the actual request and response. Its dashboard also shows a short sanitized trace. Chucker is a dependency of the sample app, not the published POP library. The Android release variant uses Chucker's no-op artifact.

See the [sample screenshots and desktop terminal preview](../README.md#sample-previews).

From the repository root, first publish artifacts to Maven local with matching coordinates. On Linux:

```bash
./gradlew :proof-of-play:jvmTest :proof-of-play:publishToMavenLocal -PpopGroup=io.github.muhamadsyafii -PpopVersion=0.1.0
./gradlew :samples:desktop:run
```

On Windows, use the Windows wrapper:

```bat
gradlew.bat :proof-of-play:jvmTest :proof-of-play:publishToMavenLocal -PpopGroup=io.github.muhamadsyafii -PpopVersion=0.1.0
gradlew.bat :samples:desktop:run
```

Successful desktop output: `POP desktop sample passed: START and END delivered, queue empty.` The sample deletes its temporary database afterward. The same JVM source runs on Linux and Windows. Build and runtime behavior still need verification on a Windows machine.

To run the installed Linux launcher shown in the [sample screenshot](../README.md#sample-previews):

```bash
./gradlew :samples:desktop:installDist
./samples/desktop/build/install/desktop/bin/desktop
```

For Android, after publishing locally, connect a device or start an emulator, then install the Kotlin + XML sample:

```bash
./gradlew :samples:android:installDebug
```

On Windows, use `gradlew.bat :samples:android:installDebug`. Open **POP Android Sample**, tap **Start playback**, then **End playback**. The dashboard shows accepted and pending events; **Refresh delivery status** updates the counts. Tap **Open Chucker** to see the `POST /v1/pop/batches` transaction. The app starts the Local receiver in its own Android process, so `127.0.0.1` refers to the device or emulator itself. The Android sample enables cleartext for loopback testing; production apps set their own network policy. A Chucker notification is optional and may require notification permission on Android 13+; the in-app button opens its UI directly.

## Publish a future version to Maven Central

Only `:proof-of-play` is published. `androidApp`, `desktopApp`, `shared`, `:samples:android`, and `:samples:desktop` are excluded. The `build-logic` convention plugin uses Vanniktech Maven Publish to produce KMP metadata, an Android AAR, a JVM JAR, sources, Javadoc, a POM, and release signatures. The generated Javadoc JAR is currently empty.

Before publishing another version:

1. Confirm that `io.github.muhamadsyafii` remains verified in [Central Portal](https://central.sonatype.com/) and that your Portal user token is active.
2. Keep the GPG private key and Portal user token outside the repository. The public key used for `0.1.0` has already been distributed; publish a new public key if the signing key changes.
3. Choose a new version without `-SNAPSHOT`. Released versions are immutable; do not upload `0.1.0` again. Inspect the build output and POM before uploading.

Provide credentials as Gradle environment variables in a secure terminal session:

```bash
export ORG_GRADLE_PROJECT_mavenCentralUsername="<username-user-token>"
export ORG_GRADLE_PROJECT_mavenCentralPassword="<password-user-token>"
export ORG_GRADLE_PROJECT_signingInMemoryKey="<private-key-GPG-ASCII-armored>"
export ORG_GRADLE_PROJECT_signingInMemoryKeyPassword="<key-passphrase>"
```

Alternatively, put them in the user's `~/.gradle/gradle.properties`, not the repository's `gradle.properties`. Do not put secrets in command arguments, source, logs, or commits. Omit `signingInMemoryKeyPassword` if the key has no passphrase.

First verify the artifacts in Maven local:

```bash
./gradlew :proof-of-play:jvmTest :proof-of-play:publishToMavenLocal -PpopGroup=io.github.muhamadsyafii -PpopVersion=X.Y.Z
```

After the namespace, credentials, and artifacts are ready, upload **only** the library module to Central Portal:

```bash
./gradlew :proof-of-play:publishToMavenCentral -PpopGroup=io.github.muhamadsyafii -PpopVersion=X.Y.Z --no-configuration-cache
```

Replace `X.Y.Z` with the new version in both commands. The upload command creates a deployment for validation; perform final publishing manually on the Central Portal **Deployments** page. After its status is published and the artifact resolves through `mavenCentral()`, create the corresponding Git tag and announce the release coordinates.

References: [Maven Central requirements](https://central.sonatype.org/publish/requirements/), [namespace verification](https://central.sonatype.org/register/namespace/), and the [publishing plugin guide](https://vanniktech.github.io/gradle-maven-publish-plugin/central/).
