# Changelog

All notable changes to the CineStream Android client are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

## [2.2.0] - 2026-12-11

CineStream now runs fully on Blueprint's stock components: all builds request schema 2 screens, and CineStream's own schema 1 components are removed (`share_action` stays custom). **Breaking:** the app no longer reads schema 1 responses, and older app versions will show an "Update required" screen once the backend drops schema 1.

### Changed

- Every build, release included, asks the backend for schema 2 (stock Blueprint) screens with `X-SDUI-Schema: 2` and `X-Blueprint-Version`.
- A "movie not found" error from `api_call` offers Close instead of Go back.
- The account avatar is disk-cached by the stock image.

### Removed

- CineStream's own schema 1 components, models and `api_action`: screens are drawn by Blueprint's stock components and actions, plus `share_action`. Favorites go through `api_call`.
- The `SDUI_V2` build flag.
- Coil 2; images load with Coil 3.

### Build

- All ProGuard rules live in `app/proguard-rules.pro`; the empty per-module files are removed.

## [2.1.0] - 2026-12-10

The first step of moving CineStream onto Blueprint's stock components. Screens look and behave as before.

### Added

- The app can render the backend's v2 (stock Blueprint) screens. Only debug builds made with `-PSDUI_V2=true` ask for them; release builds always get v1.
- `api_call` support with in-place updates (the favorite heart), with the same endpoint rules, error dialog and sign-out as `api_action`.
- A stock `top_bar`, whose back icon follows the gesture-navigation rule.
- `share_action` is registered as a custom action.

### Changed

- Blueprint is updated from 0.5.0 to 0.7.1, and `blueprint-defaults` and `blueprint-actions` are now included.
- Coil 3.4.0 is added next to Coil 2.
- okio (3.6.0 to 3.16.4) and exifinterface (1.3.6 to 1.4.2) come in at newer versions through Coil 3.

### Fixed

- A network failure of a v2 `api_call` shows the error dialog.

### Docs

- The README is rewritten to match the backend's.

### Build

- 26 new unit tests (298 in total).

## [2.0.3] - 2026-12-02 (Hygiene)

A hygiene release with code and build cleanup and no new features.

### Changed

- Blueprint is updated from 0.4.0 to 0.5.0.
- The version list now states kotlinx-serialization 1.11.0, which is what already shipped.
- The release APK is about 2.5 MB smaller, because unused dependencies were removed: gson, navigation-compose in the feature modules, coil in `:app`, material, constraintlayout, and appcompat outside `:app`.
- The player module declares its own network permission. The app's permissions are unchanged.

### Fixed

- Lint errors in `:feature:player` (`MissingPermission`).
- Small lint cleanups.

### Build

- CI runs lint and fails on lint errors.
- The Gradle heap is raised to 4 GB.

## [2.0.2] - 2026-12-02

### Added

- The account icon on the home screen is always shown. When you are signed out, its menu offers "Sign in".
- A new CineStream launcher icon: adaptive, themed (monochrome) and legacy, at all densities.

### Fixed

- The share button now opens the system share sheet with the text sent by the server, and works on any screen.

### Changed

- A shorter README and project structure guide.
- Compose BOM 2026.05.00 (Material 3 1.4.0), pulled in by Media3.

### Internal

- Not visible to users yet: the playback foundation (`:feature:player`, Media3 1.11.1, the playback API models, the policy sanitizer and `NetworkTypeProvider`).
- New manifest permissions: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` and `ACCESS_NETWORK_STATE`, plus `WAKE_LOCK` from Media3. None of them prompts the user.

## [2.0.1] - 2026-11-30

This release needs backend v1.3.0 or newer.

### Added

- Account page, opened from "Account" in the home account menu when you are signed in, showing your TMDB avatar or initials and your username.
- Horizontal rows of your favorite movies and favorite TV shows on the Account page. An empty row says so.
- The Account page refreshes when you return to it and with pull-to-refresh.
- The Account page's top-bar back arrow is hidden when the device uses gesture navigation.

### Changed

- A movie card without an action is no longer clickable.
- A missing poster shows a placeholder.

### Security

- The Account page is kept in memory only, and is dropped on sign-out or when the server rejects the session (401).
- Your avatar is never written to disk, and a new sign-in always reloads the page.

## [2.0.0] - 2026-11-28

### Added

- Failed loads now open a dialog with a plain-language title and message, and offer Retry when trying again can help.
- Error dialogs show the server's own explanation and requested waiting time when it sends them.
- Every pull request is now built and unit-tested automatically, including the release variant.
- Tests for screen decoding, rendering, error handling and navigation.
- Favorites: the heart on a movie's detail page saves it to, or removes it from, your TMDB account's favorites.
- Sign in with TMDB on its own page in a browser tab, so the app never sees your password.
- When you are signed in, an account icon on the home screen shows who you are and offers Sign out.
- **For maintainers:** release builds can be signed using a properties file kept outside the repository (see the README).

### Changed

- The server-driven UI engine is rebuilt on [Blueprint](https://github.com/AmmarAlGhifary/blueprint) 0.4.0, using the same backend field names as before.
- A component the app cannot recognise or read is now left out on its own instead of failing the whole screen.
- Search queries are limited to 200 characters.
- **Breaking for developers:** building the app now requires Kotlin 2.3 or newer (Kotlin 2.3.21, KSP 2.3.9, Hilt 2.58).
- **For developers:** debug builds now default to a backend on your own machine and release builds to production; `-PBASE_URL` overrides either.
- The README and project structure guide are expanded and brought up to date.

### Removed

- The classic comparison app and its feature modules.

### Fixed

- A screen that failed to load can now be retried, and on home, detail and movie lists pulling to refresh works too.
- A failed refresh keeps the content already on screen.
- Opening a movie list that has no movie ID no longer sends the text "null" to the server.
- Server layouts that nest columns or lists inside a scrolling area no longer crash the app.

### Security

- Release builds use the production server over HTTPS only, and cannot be built with an unencrypted server address.
- The sign-in session is stored encrypted with an Android Keystore key, left out of backups and device transfer, sent only to the CineStream server and never written to logs.
- A sign-in link is accepted only for a sign-in the app itself started, and completing it requires a one-time secret.
- Error messages in release builds no longer show exception text, server addresses or URLs.
- Release builds no longer log network requests or responses.
- Taps and actions no longer write their contents or destinations to the device log.
- The client no longer contains or needs a TMDB API key.

[Unreleased]: https://github.com/AmmarAlGhifary/cinestream-sdui/compare/v2.2.0...development
[2.2.0]: https://github.com/AmmarAlGhifary/cinestream-sdui/compare/v2.1.0...v2.2.0
[2.1.0]: https://github.com/AmmarAlGhifary/cinestream-sdui/compare/v2.0.3...v2.1.0
[2.0.3]: https://github.com/AmmarAlGhifary/cinestream-sdui/compare/v2.0.2...v2.0.3
[2.0.2]: https://github.com/AmmarAlGhifary/cinestream-sdui/compare/v2.0.1...v2.0.2
[2.0.1]: https://github.com/AmmarAlGhifary/cinestream-sdui/releases/tag/v2.0.1
[2.0.0]: https://github.com/AmmarAlGhifary/cinestream-sdui/releases/tag/v2.0.0
