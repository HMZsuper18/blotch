# Blotch

Blotch is a local multiplayer drawing and guessing game for Android. Everyone joins the same Wi-Fi network, one player hosts a room, and the rest join with a code, QR invite, or manual address. No accounts, cloud services, or internet connection are required.

**[Download the latest APK](https://github.com/HMZsuper18/blotch/releases/latest)**

## Features

- 2–8 players on the same Wi-Fi network
- Host-authoritative game server running inside the app
- Room discovery, six-character room codes, QR invites, and manual `IP:port` joining
- Host-selectable English or Arabic word packs
- English and Egyptian Arabic UI; the UI language follows the device
- Drawing canvas with color swatches, a wide hue picker, thickness slider, eraser, undo, and clear
- Timed word choices, progressive hints, scoring, and reconnect support
- Full-screen three-second word reveal with the next drawer
- In-game and post-game leaderboards
- Custom blob avatars and an original pastel visual theme
- Tajawal typography and Tabler icons

## Requirements

- Android 8.0 (API 26) or newer
- Two or more Android devices on the same Wi-Fi network
- Camera access only when scanning a QR invite
- Android 17+ requires the local-network permission prompt to be accepted

## Install

1. Download `Blotch-v1.0.0.apk` from [Releases](https://github.com/HMZsuper18/blotch/releases).
2. Allow installation from your browser or file manager when prompted.
3. Install the same APK on every device that will play.

The published APK is signed with the project's debug signing key for sideloading. Use your own release key before distributing through an app store.

## How to play

1. Connect all devices to the same Wi-Fi network.
2. On one device, choose a blob, enter a name, and tap **Create room**.
3. Other players tap **Join room** and use the room code, QR invite, or manual address.
4. The host chooses English or Arabic words and starts the game.
5. The drawer picks one of three words and draws it. Everyone else guesses.
6. Faster correct guesses earn more points. The drawer earns points for each correct guess.
7. A leaderboard is shown after the game, with the option to play again.

## Build

The project uses Gradle 9.4.1, AGP 9.2.1, Kotlin 2.4, and JDK 21.

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk

# Debug build
./gradlew :app:assembleDebug

# Signed release build
./gradlew :app:assembleRelease
```

Create `local.properties` with your SDK path:

```properties
sdk.dir=/path/to/android-sdk
```

Build outputs:

- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

The release build is currently signed with the debug signing config so the GitHub release APK is directly installable. Replace this with a dedicated release keystore for production distribution.

## Tests

```bash
./gradlew :core:test :net:test :app:testDebugUnitTest :app:lintDebug
```

The suite covers game rules, scoring, Arabic hints, reconnect behavior, real Ktor WebSocket games, Compose screens, RTL layouts, and drawing input.

## Project structure

```text
app/    Android app, Compose UI, networking glue, QR/NSD, local storage
core/   Pure Kotlin game engine, protocol models, word packs, tests
net/    Ktor WebSocket host server and reconnecting client
```

## Third-party

- [Tajawal](https://fonts.google.com/specimen/Tajawal) font, SIL Open Font License. License text is included in `app/src/main/res/raw/tajawal_ofl.txt`.
- [Tabler Icons](https://tabler.io/icons), MIT License, via `io.github.lyxnx.compose.ui:tabler-icons-android`.
- Jetpack Compose, AndroidX, Ktor, CameraX, ML Kit, and kotlinx libraries under their respective licenses.

Blotch is an original project and is not affiliated with Gartic.io.
