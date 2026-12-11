# CineStream Android Client

The Android client of CineStream: browse and search movies, and sign in with TMDB to keep favorites.

CineStream is a server-driven UI (SDUI) movie app. The backend turns TMDB data into screen JSON, and the
Android app renders it natively with [Blueprint](https://github.com/AmmarAlGhifary/blueprint).

## Links

| | |
|---|---|
| Backend | [cinestream-sdui-backend](https://github.com/AmmarAlGhifary/cinestream-sdui-backend) · https://sdui-backend.vercel.app |
| Android app | [cinestream-sdui](https://github.com/AmmarAlGhifary/cinestream-sdui) |
| UI library | [Blueprint](https://github.com/AmmarAlGhifary/blueprint) |
| Data | [TMDB](https://www.themoviedb.org/) |

## How it fits together

```
TMDB ──> Backend (Vercel, TypeScript) ──SDUI JSON──> Android app (Kotlin, Compose + Blueprint)
```

The app asks the backend for a screen (home, search, a list, detail, account). The backend fetches TMDB,
builds the screen and returns JSON. The app draws whatever the JSON describes, so most UI changes ship from
the backend without an app update.

**Screen formats.** The backend serves two formats:
- **v1**: CineStream's own components, sent to apps that do not ask for v2.
- **v2**: stock Blueprint 0.7 components, sent only when the app asks with `X-SDUI-Schema: 2` and
  `X-Blueprint-Version` 0.7.0 or newer. This app asks for it.

Every screen response sends `Vary` on both headers and echoes the format served in `X-SDUI-Schema`.

## Requirements

- JDK 17 and Android Studio.
- Android SDK: `compileSdk` 36, `minSdk` 26 (Android 8.0), `targetSdk` 36.
- Blueprint 0.7.1, and a backend at v1.3.0 or newer.

## Run locally

The app needs no TMDB key. The backend address comes from `gradle.properties`: `DEBUG_BASE_URL` (a local
backend, seen from the emulator) and `RELEASE_BASE_URL` (production). `-PBASE_URL` overrides both.

```bash
./gradlew assembleDebug                                   # build the debug APK
./gradlew :app:installDebug                               # install on an emulator or device
./gradlew :app:installDebug -PBASE_URL=https://sdui-backend.vercel.app/
```

Debug builds allow plain HTTP only to `10.0.2.2` and `localhost`; on a physical device, use
`adb reverse tcp:3000 tcp:3000` with `-PBASE_URL=http://localhost:3000/`. Release builds require `https://`.
Every build asks for v2 screens; `-PSDUI_V2=false` makes a debug build get v1.

## Tests

```bash
./gradlew testDebugUnitTest lintDebug
```

Unit tests cover networking and sign-in, screen decoding, rendering and actions; lint errors fail the run.

## Project layout

| Module | What it holds |
|---|---|
| `:app` | Activity, navigation and sign-in |
| `:core:sdui` | Screen decoding, Blueprint registry, rendering and actions |
| `:core:network` | API calls, errors and the TMDB session |
| `:core:designsystems` | Theme and shared Compose UI |
| `:feature:home` | Home screen and account menu |
| `:feature:detail` | Movie detail |
| `:feature:listMovie` | Movie lists |
| `:feature:search` | Search |
| `:feature:account` | Account page and favorites |
| `:feature:player` | Playback foundation; no player screen yet |

See [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md) for more.

## Releases

Set the version in `app/build.gradle.kts` and add it to [CHANGELOG.md](CHANGELOG.md), open a release PR to
`master`, tag `vX.Y.Z`, then publish a GitHub Release with the signed APK.

Signing values (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) are read from
`~/Documents/AgentStuff/cinestream-release-signing.properties`, or the file named by
`-PCINESTREAM_SIGNING_PROPERTIES`. Without it the release APK is unsigned. Release certificate SHA-256:
`A4:55:82:9E:6A:01:04:00:55:27:61:F5:9A:DB:5D:35:EC:0C:B1:3F:45:AA:7E:93:FC:27:6D:EA:D7:42:7A:A5`
