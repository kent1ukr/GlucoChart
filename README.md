# GlucoChart

> ## Before you use it
>
> **Not a medical device; not for treatment decisions.** This app is a personal project. It is
> not certified, approved or cleared as a medical device, and its values, trends and alarms can be
> late, wrong or missing. Don't use it to decide on insulin, food or any other treatment. Always
> confirm with the official app or a blood glucose meter.
>
> **Unofficial.** This app is not affiliated with, made, endorsed or supported by Abbott. It has
> no server of its own: it signs in to LibreLinkUp with your own account details, the same ones
> the official LibreLinkUp app uses, and shows the data shared there. FreeStyle Libre, LibreLinkUp
> and LibreView are trademarks of Abbott.
>
> **Alerts can be late.** The app can't connect to the official alert service, so it checks for
> new readings once a minute: alerts can be up to a minute late, and later with a poor
> connection.
>
> Both apps show these three statements on the first start, before every sign-in and once a
> week.

Glucose data shared through LibreLinkUp (the follower service for FreeStyle Libre sensors), on a
Wear OS watch and on an Android phone.

The project has two apps: one for the watch and one for the phone. Each is standalone: it signs
in to LibreLinkUp itself and fetches the data over its own connection. The watch app doesn't need
the phone app, and the phone app doesn't need a watch; use either one or both.

## Screenshots

The screenshots show made-up data from the demo build (see [Demo build](#demo-build)), not a real
patient.

### Phone

| | Light | Dark |
|---|---|---|
| Main screen | <img src="docs/screenshots/phone-main-light.png" width="240" alt="Phone main screen, light theme"> | <img src="docs/screenshots/phone-main-dark.png" width="240" alt="Phone main screen, dark theme"> |
| Logbook | <img src="docs/screenshots/phone-logbook-light.png" width="240" alt="Phone logbook, light theme"> | <img src="docs/screenshots/phone-logbook-dark.png" width="240" alt="Phone logbook, dark theme"> |
| Settings | <img src="docs/screenshots/phone-settings-light.png" width="240" alt="Phone settings, light theme"> | <img src="docs/screenshots/phone-settings-dark.png" width="240" alt="Phone settings, dark theme"> |
| Widgets | <img src="docs/screenshots/phone-widgets-light.png" width="240" alt="Glucose chart and glucose widgets, light theme"> | <img src="docs/screenshots/phone-widgets-dark.png" width="240" alt="Glucose chart and glucose widgets, dark theme"> |

### Watch face

| Active | Ambient |
|---|---|
| <img src="docs/screenshots/watch-face.png" width="200" alt="Watch face with the glucose complication"> | <img src="docs/screenshots/watch-face-ambient.png" width="200" alt="Watch face in ambient mode"> |

### Watch

| Main screen | Chart | Logbook | Tile |
|---|---|---|---|
| <img src="docs/screenshots/watch-main.png" width="180" alt="Watch app main screen"> | <img src="docs/screenshots/watch-chart.png" width="180" alt="Watch app chart"> | <img src="docs/screenshots/watch-logbook.png" width="180" alt="Watch app logbook"> | <img src="docs/screenshots/watch-tile.png" width="180" alt="Glucose tile"> |

## Features

### On the watch and the phone

- Sign in with a LibreLinkUp follower account, on the global or a regional server. "Remember me"
  stores the credentials encrypted with a key from the Android Keystore.
- Pick which shared patient to follow.
- The latest value with its trend arrow and age, and a chart of the last 12 hours with the
  patient's target range shown as bands.
- The patient's logbook (readings and high/low alarms) for about the last two weeks.
- Updates every minute through a foreground service, which starts again after the device restarts
  or the app is updated. Its ongoing notification shows the latest value and its age. Values older
  than 15 minutes are shown as `--`.
- Alarms:
  - High and low alarms for new logbook entries. Other new entries pop up as a normal
    notification, which Do Not Disturb silences.
  - An alarm when no new data has arrived for 15 minutes. It says whether the device has no
    connection or the data itself stopped coming.
  - A notice when the app signs itself out (for example, the session expired or the password
    changed), because updates and alarms stop until you sign in again.
  - Alarms use the alarm sound, so they also sound in Do Not Disturb modes that let alarms through.
  - The app warns when alarms may not sound: notifications are off, glucose alerts are muted, or
    Do Not Disturb blocks them.

### On the watch (Wear OS)

- A watch-face complication (short and long text) with the latest value, trend arrow and age.
- A tile with the latest value and the 12-hour chart.
- An analog watch face with a slot for the glucose complication.

### On the phone

- Home-screen widgets: a small one with the latest value, trend and age, and a large one that adds
  the 12-hour chart.
- Light, Dark or System theme.

## Project structure

| Module | Contents |
|--------|----------|
| `:wear` | The Wear OS app: Compose for Wear OS UI, complication, tile |
| `:phone` | The phone app: Compose Material 3 UI, home-screen widgets (Glance), Light/Dark/System theme |
| `:core:domain` | Plain Kotlin models and rules (no Android) |
| `:core:data` | LibreLinkUp API client (Retrofit, kotlinx.serialization), Room database, encrypted storage |
| `:core:presentation` | View models, the refresh loop and chart math, shared by apps |
| `:core:android` | Android code shared by apps: the update service, notifications and alarm checks, the chart bitmap |
| `:core:ui` | Compose UI shared by apps: the glucose chart |
| `:core:testing` | Fakes and no-op DAOs for unit tests |
| `:watchface` | An analog watch face (Watch Face Format) with a slot for the glucose complication |

Built with Kotlin, Jetpack Compose (for Wear OS and Material 3), Room, Koin, Retrofit, Wear Tiles /
ProtoLayout, Jetpack Glance and Tink.

## Building

Requirements: a recent Android Studio with Android Gradle Plugin 9.3 support. Gradle runs on
JDK 25, which it provisions automatically.

1. Clone the repository and open it in Android Studio.
2. Optional, debug builds only: prefill the login form by adding your own account to
   `local.properties`. The file is ignored by git; never commit it.

   ```properties
   debug.login.email=you@example.com
   debug.login.password=your-password
   ```

3. Run the `wear` configuration on a Wear OS watch or emulator (API 30+), and the `phone`
   configuration on a phone or phone emulator (API 31+). The watch face (`watchface`) needs
   API 36.

Debug builds are called "GlucoChart (debug)" and use the application ID
`com.kent1ukr.glucochart.debug`, so they install next to a release build with their own sign-in.

### Demo build

The `demo` build type signs in to a fake LibreLinkUp server with made-up data instead of the real
service; it's what the [screenshots](#screenshots) use. It installs as
`com.kent1ukr.glucochart.demo`, next to the debug and release builds.

1. Start the fake server (Python 3, standard library only): `python3 tools/mock-server/server.py`.
   It listens on port 8080 of the computer's loopback address.
2. Forward the port to each emulator or device: `adb reverse tcp:8080 tcp:8080`. The apps reach
   it at `127.0.0.1:8080`, because Android 17 keeps apps off local-network addresses such as the
   emulator's `10.0.2.2`.
3. Build and install: `./gradlew :phone:installDemo :wear:installDemo`.
4. Sign in with the prefilled demo account (any email and password work).

### Release builds

`./gradlew :wear:assembleRelease :phone:assembleRelease :watchface:assembleRelease` builds the APKs
with R8 (shrinking and optimization) and without debug logs; `bundleRelease` builds the app
bundles for Google Play. To sign them, create a keystore outside the project and add
`keystore.properties` to the project root (it's git-ignored):

```properties
storeFile=/path/to/glucochart-release.jks
storePassword=...
keyAlias=glucochart
keyPassword=...
```

Without that file, release builds are unsigned. The two apps and the watch face must be signed
with the same key.

**Version.** `version.properties` holds the version of the next release, shared by all three. After
every successful release build Gradle raises its patch number (1.0.0, then 1.0.1, 1.0.2, …): commit
the file with the release. Debug builds, tests and failed builds leave it alone. To start a new
minor or major version, edit the file and set the patch to 0. The version code follows from it:
(major × 10000 + minor × 100 + patch) × 10, plus 1 for the watch app, so the phone and watch builds
of one release differ and every release is higher than the last.

## Tests

```bash
./gradlew testDebugUnitTest :core:domain:test
```

Device tests:

- `:core:data:connectedDebugAndroidTest` is safe to run.
- For an app, install it and its test APK, then start the instrumentation directly. Running
  `:wear:connectedAndroidTest` or `:phone:connectedAndroidTest` uninstalls the app
  afterwards, which removes its sign-in.

Watch app, on a watch or watch emulator:

```bash
./gradlew :wear:installDebug :wear:installDebugAndroidTest
```

Phone app, on a phone or phone emulator:

```bash
./gradlew :phone:installDebug :phone:installDebugAndroidTest
```

Both apps use the application ID `com.kent1ukr.glucochart`; debug builds add `.debug`, so they
install next to a release build. The same command starts the tests of whichever app is installed:

```bash
adb shell am instrument -w com.kent1ukr.glucochart.debug.test/androidx.test.runner.AndroidJUnitRunner
```

With more than one device connected, pick one with `ANDROID_SERIAL=<serial>` before the Gradle
command and `adb -s <serial>` for `adb`.

## The LibreLinkUp API

LibreLinkUp has no public API. This app uses the same endpoints as the official mobile app, as
documented by the community. [Api_description.md](Api_description.md) lists the endpoints, what
is known about them, and where that knowledge comes from. The API can change or stop working
without notice.

## License

Copyright (C) 2026 Anatolii Shevchuk

GlucoChart is free software: you can redistribute it and/or modify it under the terms of the
[GNU General Public License](LICENSE) as published by the Free Software Foundation, either
version 3 of the License, or (at your option) any later version.

It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the
implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
Public License for more details.
