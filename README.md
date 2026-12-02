# CineStream Android Client

CineStream is an Android movie app whose screens arrive as JSON from a backend-for-frontend (BFF) and are
drawn with Jetpack Compose through the [Blueprint](https://github.com/AmmarAlGhifary/blueprint)
server-driven UI library. Signing in with TMDB adds favorites and an Account page. It runs on Android 8.0
(API 26) or newer.

## Links

- [Backend repository](https://github.com/AmmarAlGhifary/cinestream-sdui-backend), which owns the API contract (v1.3.0 or newer is needed)
- [Production API](https://sdui-backend.vercel.app/)
- [Blueprint](https://github.com/AmmarAlGhifary/blueprint)
- [Project structure](PROJECT_STRUCTURE.md)
- [Changelog](CHANGELOG.md)

## Modules

The app is split into `:app`, `:core:sdui`, `:core:network`, `:core:designsystems` and the `:feature:` modules
`home`, `detail`, `listMovie`, `search`, `account` and `player`. See [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md).

## Build and run

You need JDK 17 and Android SDK 36.

```bash
./gradlew :app:installDebug    # build and install on a running emulator or device
./gradlew testDebugUnitTest    # run the unit tests
```

## Backend URL

`gradle.properties` sets `DEBUG_BASE_URL` (`http://10.0.2.2:3000/`, a local backend seen from the emulator) and
`RELEASE_BASE_URL` (`https://sdui-backend.vercel.app/`). `-PBASE_URL` overrides both for one build:

```bash
./gradlew :app:installDebug -PBASE_URL=https://sdui-backend.vercel.app/
```

Release builds require `https://`. Debug builds allow plain HTTP only to `10.0.2.2` and `localhost`; on a physical
device, use `adb reverse tcp:3000 tcp:3000` with `-PBASE_URL=http://localhost:3000/`.

## Release signing

- Signing values are read from `~/Documents/AgentStuff/cinestream-release-signing.properties`, outside the
  repository. `-PCINESTREAM_SIGNING_PROPERTIES=/path/to/file` uses another file.
- Its keys are `storeFile`, `storePassword`, `keyAlias` and `keyPassword`.
- Without the file, `./gradlew :app:assembleRelease` produces an unsigned APK. A file with a missing value or
  keystore fails the release build.
- Create a keystore with `keytool -genkeypair -storetype PKCS12 -keyalg RSA -keysize 4096 -validity 9125 -alias cinestream -keystore <path>`, and back it up with its password.
- Release certificate SHA-256:
  `A4:55:82:9E:6A:01:04:00:55:27:61:F5:9A:DB:5D:35:EC:0C:B1:3F:45:AA:7E:93:FC:27:6D:EA:D7:42:7A:A5`
