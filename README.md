# CGM watch

A standalone Wear OS app that shows glucose data shared through LibreLinkUp (the follower service
for FreeStyle Libre sensors) on the watch, without a phone app in between.

> **Not a medical device.** This app is a personal project. It is not certified, approved or
> cleared as a medical device, and its values, trends and alarms can be late, wrong or missing.
>
> **Not for treatment decisions.** Don't use it to decide on insulin, food or any other treatment.
> Always confirm with the official app or a blood glucose meter.

## Features

- Sign in with a LibreLinkUp follower account, on the global or a regional server. "Remember me" stores the credentials encrypted with
  a key from the Android Keystore.
- Pick which shared patient to follow.
- A watch-face complication (short and long text) with the latest value, trend arrow and age.
- A tile with the latest value and a 12-hour chart.
- A live chart in the app, with the patient's target range shown as bands.
- The patient's logbook (readings and high/low alarms) for about the last two weeks.
- High and low alarms for new logbook entries.
- Updates every minute through a foreground service. Values older than 15 minutes are shown as `--`.

## Project structure

| Module | Contents |
|--------|----------|
| `:cgmprovider` | The Wear OS app: Compose UI, complication, tile |
| `:phone` | The phone app (in progress): Compose Material 3 UI, Light/Dark/System theme |
| `:core:domain` | Plain Kotlin models and rules (no Android) |
| `:core:data` | LibreLinkUp API client (Retrofit, kotlinx.serialization), Room database, encrypted storage |
| `:core:presentation` | View models, the refresh loop and chart math, shared by apps |
| `:core:android` | Android code shared by apps: the update service, notifications and alarm checks, the chart bitmap |
| `:core:ui` | Compose UI shared by apps: the glucose chart |
| `:core:testing` | Fakes and no-op DAOs for unit tests |
| `:watchface` | An analog watch face (Watch Face Format) with a slot for the glucose complication |

Built with Kotlin, Jetpack Compose for Wear OS, Room, Koin, Wear Tiles / ProtoLayout and Tink.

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

3. Run the `cgmprovider` configuration on a Wear OS device or emulator (API 30+), or the
   `phone` configuration on a phone or phone emulator (API 31+).

## Tests

```bash
./gradlew testDebugUnitTest :core:domain:test
```

Device tests:

- `:core:data:connectedDebugAndroidTest` is safe to run.
- For the app, install it and its test APK, then start the instrumentation directly. Running
  `:cgmprovider:connectedAndroidTest` uninstalls the app afterwards, which removes its sign-in.

```bash
./gradlew :cgmprovider:installDebug :cgmprovider:installDebugAndroidTest
```

```bash
adb shell am instrument -w com.kent1ukr.cgmprovider.test/androidx.test.runner.AndroidJUnitRunner
```

## The LibreLinkUp API

LibreLinkUp has no public API. This app uses the same endpoints as the official mobile app, as
documented by the community. [Api_description.md](Api_description.md) lists the endpoints, what
is known about them, and where that knowledge comes from. The API can change or stop working
without notice.

This project is not affiliated with, endorsed by or supported by Abbott. FreeStyle Libre,
LibreLinkUp and LibreView are trademarks of Abbott.

## License

[MIT](LICENSE)
