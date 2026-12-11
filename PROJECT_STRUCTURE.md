# Project Structure

## Modules

- **`:app`** (`com.ammar.cinestream`): `MainApplication` sets up Hilt; `MainActivity` holds the navigation graph and
  receives the sign-in link. `auth` has `SignInViewModel`, `SignInHost` and the Custom Tab launcher.
- **`:core:sdui`** (`com.ammar.sdui`): `data/repository` fetches, decodes and sends actions; `domain` has the
  component and action models, repository interfaces and use cases; `presentation` has `SduiScreenRenderer`, the
  Compose `components`, `CineStreamRegistry` (in `registry`) and `ErrorMapper` (in `error`).
- **`:core:network`** (`com.ammar.network`): `source` has the API services, data sources and interceptors; `error`
  has `AppError` and `HttpErrorParser`; `session` has TMDB sign-in (`SessionRepository`, `SessionStore`); `di`
  provides them. The backend URL is compiled in here.
- **`:core:designsystems`** (`com.ammar.designsystems`): `CinestreamTheme`, colors, `ErrorDialog` and
  `RetryPlaceholder`.

Feature packages are `com.ammar.<name>` (lowercase), each split into `ui`, `viewmodel` and `state`.

- **`:feature:home`**: the `home` screen, with an account menu added to its toolbar: Sign in when signed out, the account and Sign out otherwise.
- **`:feature:detail`**: `movie_detail_screen`, including server actions such as saving a favorite.
- **`:feature:listMovie`**: `movie_list_screen`, by `list_type` and an optional `movie_id`.
- **`:feature:search`**: a search field with a 500 ms delay and a 200-character limit.
- **`:feature:account`**: `account_screen`, refreshed on return, held in memory and dropped on sign-out or a 401.
- **`:feature:player`**: playback models, `PlaybackRepository` for `api/v1/playback/{mediaId}`, the policy sanitizer and Media3; no player yet.

Features depend on `:core:sdui` and `:core:designsystems`; `:core:sdui` also exposes `:core:network` to them.

## Patterns

- Screens are JSON from the backend, decoded by [Blueprint](https://github.com/AmmarAlGhifary/blueprint) with
  `CineStreamRegistry` (Blueprint's stock components and actions, and `share_action`) and drawn by
  `SduiScreenRenderer`. A broken or unknown node inside the body degrades alone; an unreadable screen or body
  root is an error.
- A server-sent `api_call` may only call a path under `/api/` on the backend, never a sign-in endpoint.
- Each feature has its own ViewModel and UiState, and reacts when the user signs in or out.
- Failures become an `AppError`; `ErrorMapper` chooses the text and whether to retry, and `ErrorDialog` shows it.
- The session is stored encrypted with an Android Keystore key and left out of backups and device transfer.
  `AuthInterceptor` adds it only to requests for the backend origin and drops it when the backend rejects it.
