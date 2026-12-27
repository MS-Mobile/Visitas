# AGENTS.md — Visitas Codebase Guide

## Architecture Overview

**MVVM + Unidirectional Data Flow (UDF).** Every screen has a dedicated ViewModel exposing a single `StateFlow<UiState>`. User actions flow in as `UiEvent`, and one-time side effects are modeled via `UiEventState` (Idle / Loading / Success / Error). The three nested classes (`UiState`, `UiEvent`, `UiEventState`) live **at the bottom** of each ViewModel file.

```
Screen composable ──UiEvent──▶ ViewModel.onEvent()
                  ◀──UiState── ViewModel._uiState (StateFlow)
```

Key files: `VisitListViewModel.kt`, `VisitDetailViewModel.kt`, `ConversationDetailViewModel.kt`.

## Package Structure

```
com.msmobile.visitas/
├── visit/          # Core feature: visit list & detail (largest feature)
├── householder/    # Householder entity, DAO, repository
├── conversation/   # Conversation list & detail
├── fieldservice/   # Field service timer tracking
├── summary/        # Monthly statistics summary
├── backup/         # Backup/restore ViewModel + Sheet composable
├── routing/        # On-device visit route ordering (RouteOptimizer)
├── migration/      # Room migration objects (MIGRATION_1_2 … MIGRATION_5_6)
├── serialization/  # Moshi adapters (LocalDateTime, UUID, SerializationFactory)
├── preference/     # Single-row user preferences (Room entity)
├── privacy/        # Privacy switches (PrivacyPreferences), crash-reporting gate, delete-all-data, policy screen, first-launch notice
├── navigation/     # AppDestination — Navigation 3 keys for every screen
├── di/             # ApplicationModule.kt
├── util/           # Helpers (StringResource, DispatcherProvider, BackupHandler, etc.)
├── extension/      # Kotlin extension functions
└── ui/             # theme/ + views/ (reusable composables)
```

## Critical Patterns

### ViewModel Construction
All nested classes go at the **bottom** of the ViewModel file. The `onEvent` function contains a flat `when` expression dispatching to private handlers.

```kotlin
@HiltViewModel
class FeatureViewModel @Inject constructor(...) : ViewModel() {
    private val _uiState = MutableStateFlow(UiState(...))
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) { when (event) { ... } }

    // --- bottom of file ---
    sealed class UiEvent { ... }
    sealed class UiEventState { data object Idle : UiEventState() }
    data class UiState(val eventState: UiEventState = UiEventState.Idle, ...)
}
```

### Screen Composable Pattern
Screens receive `uiState` and `onEvent` in a private `*Content` composable. The public composable takes navigation callbacks and its ViewModels (defaulted to `hiltViewModel()`).

```kotlin
@Composable
fun FeatureScreen(
    onNavigateUp: () -> Unit,
    viewModel: FeatureViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    FeatureScreenContent(uiState = uiState, onEvent = viewModel::onEvent)
}
```

### Navigation (Navigation 3)
Navigation uses the official **Jetpack Navigation 3** library. Every screen has a `@Serializable` key in
`navigation/AppDestination.kt` (a sealed `NavKey`); screen arguments are key properties (`UUID`s use
`serialization/UUIDSerializer`). `Main.kt` keeps **one back stack per bottom-navigation tab**
(`rememberNavBackStack` each), decorates each separately with `rememberDecoratedNavEntries`, and hands only the
selected tab's entries to `NavDisplay` — so a tab's screens keep their ViewModels and UI state while another tab
is shown. Each tab's root is the bottom of its own stack. The shared `appEntryProvider` maps each key to its screen,
attaching `ListScreenStyle.metadata(motionScheme)` or `DetailScreenStyle.metadata(motionScheme)` for transitions.
Transition timing comes from `MaterialTheme.motionScheme`, never hard-coded durations. Screens register no back
callbacks of their own, so the predictive back gesture reaches `NavDisplay` and animates. Chrome (back arrow, actions,
FAB, subtitle) lives in an `AppScaffoldState` per **back-stack entry**: each tab's `AppScaffoldStateHolder` adds an
`entryDecorator` (modelled on the ViewModel-store decorator) that provides the entry's state as `LocalAppScaffoldState`
and drops it in `onPop` — once the entry is off the stack *and* its content has left composition. Entry content passes
`LocalAppScaffoldState.current` to its screen, which publishes with `PublishChrome` (nothing is cleared on dispose), and
the scaffold shows the selected tab's top entry's state — never a single shared state, since the screen underneath
composes during the gesture. Never key chrome by `NavKey`: a screen popped and re-pushed mid-animation is reused and
does not publish again, so only the entry's own lifetime keeps its back arrow.
Entries are remembered by
back-stack contents, so entry content must read changing values through `State` (see `intentState`), not capture
them. ViewModels are scoped to their back-stack entry by `rememberViewModelStoreNavEntryDecorator`, so screens
obtain them with `hiltViewModel()` — a screen may take several (e.g. `VisitListScreen` takes
`VisitListViewModel`, `SummaryViewModel` and `BackupViewModel`). To add a screen: add a key to `AppDestination`,
add an `entry<…>` in `appEntryProvider`, and handle the key in `AppScaffold`'s title `when`.

### VisitHouseholder is a Database View
`VisitHouseholder` is annotated `@DatabaseView`, not `@Entity`. It joins `visit` and `householder` and is registered in `VisitasDatabase` under `views = [VisitHouseholder::class]`. Do not add it to `entities`.

### StringResource Utility
ViewModels pass `StringResource(@StringRes textResId: Int, arguments: List<Any>)` to `UiState` to keep UI strings out of the data layer. Resolve it in the composable with `stringResource`.

### Injected Providers — never call static platform APIs in a DI class
In any class that participates in Hilt DI (ViewModel, repository, AppFunctions, …), use the injected
provider wrapper instead of the static call. This keeps tests deterministic — time, locale, IDs and
dispatchers can all be mocked, with no reflection.

| Instead of | Use |
|---|---|
| `LocalDate.now()` | `dateTimeProvider.nowLocalDate()` |
| `LocalDateTime.now()` | `dateTimeProvider.nowLocalDateTime()` |
| `Date()` / `System.nanoTime()` | `dateTimeProvider.nowDate()` / `dateTimeProvider.nanoTime()` |
| `Locale.getDefault()` | `localeProvider.getLocale()` |
| `UUID.randomUUID()` | `idProvider.generateId()` |
| `Dispatchers.IO` / `Dispatchers.Main` | `dispatcherProvider.io` / `dispatcherProvider.main` |

All are `@Singleton`s provided in `di/ApplicationModule.kt`, declared in `util/`, and taken via
`@Inject constructor`. There is no static-analysis rule enforcing this yet — it is review-enforced.

### Database Migrations
Add new migrations in `migration/` following the `MIGRATION_N_(N+1).kt` naming convention, then register them in `VisitasDatabase.MIGRATIONS`.

Bumping the `@Database` version also produces a new exported schema JSON in `app/schemas/`,
which must be committed alongside the migration. Room exports these during **KSP compilation**
(the `androidx.room` plugin's `copyRoomSchemas` task copies them into the `schemaDirectory` set in
`app/build.gradle.kts`) — the app does not need to be installed or launched:

```bash
sh scripts/verify-room-schemas.sh                # export + assert committed schemas match
sh scripts/verify-room-schemas.sh --export-only   # just regenerate app/schemas/
```

**A plain `assembleDebug` is not enough to regenerate them.** The directory KSP writes schemas to
is not a declared cacheable output of the KSP task, so whenever `kspDebugKotlin` is restored
`FROM-CACHE` (the norm on CI) `copyRoomSchemas` reports `NO-SOURCE` and no schema is exported.
The script therefore runs both tasks with `--rerun` and fails if nothing was written.

The PR build runs that same check (`Verify Room Schemas Are Committed`) against the schemas the
build just regenerated, so a forgotten or stale schema JSON fails the PR. To fix it without
building locally, dispatch the **Regenerate Room Schemas** workflow
(`.github/workflows/regenerate-room-schemas.yml`) for your branch and it commits them for you.

## Build & Developer Workflows

### Build Commands
```bash
./gradlew assembleDebug            # debug build
./gradlew assembleRelease          # requires env vars (see below)
./gradlew test                     # unit tests
./gradlew connectedAndroidTest     # instrumented tests (device required)
./gradlew installGitHooks          # install pre-commit hook
```

### No Gradle in Claude Code web/remote sessions
Those sessions run behind an egress proxy that denies `services.gradle.org`, so the very first
`./gradlew` call fails at *"Downloading gradle-*-bin.zip … 403 Forbidden"* — before any task runs.
The container also ships no `~/.gradle` dependency cache, so nothing builds offline either. **Do not
retry, swap distribution URLs, or route around the proxy** (a 403 is an org egress policy, not a
flake). Push the branch and let the PR Build workflow compile, run `test`, and run
`validateDebugScreenshotTest` — then read the failures off the check run and fix forward. State
plainly in the PR that nothing was verified locally and why. A local checkout with network access is
unaffected: build normally there. (The `verify` skill's emulator run is unavailable for the same
reason — no SDK downloads, no emulator.)

### Required Environment Variables (release only)
`VERSION_CODE`, `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEYSTORE_ALIAS`, `ENCRYPTION_PASSPHRASE`, `SENTRY_DSN`. Sentry source-map upload also needs `SENTRY_ORG`, `SENTRY_PROJECT`, `SENTRY_AUTH_TOKEN`.

### Version Name
Comes from `version.properties` (root). `versionCode` is the `VERSION_CODE` env var.

### Dependencies
All dependencies are declared in `gradle/libs.versions.toml`. Never add them directly to `build.gradle.kts`.

`android-compile-sdk` accepts a minor SDK level (e.g. `"37.1"`). When an AndroidX bump fails
`checkDebugAarMetadata` with "requires … compile against version 37.1 or later", raise only that
value — `targetSdk` and `minSdk` stay put.

## Testing Conventions

### Unit Tests (app/src/test/)
- Always include `@get:Rule val mainDispatcherRule = MainDispatcherRule()`.
- Mock all dependencies inside a `createViewModel()` factory. Never configure mocks outside it.
- Use `MockReferenceHolder<T>` when a test needs to verify or interact with a mock after VM creation.
- No `whenever(...)` stubbing inside `@Test` methods — use factory parameters instead.

```kotlin
private fun createViewModel(
    loadResult: List<Item> = emptyList(),
    repoRef: MockReferenceHolder<FeatureRepository>? = null
): FeatureViewModel {
    val repo = mock<FeatureRepository> { on { getAll() } doReturn MutableStateFlow(loadResult) }
    repoRef?.value = repo
    return FeatureViewModel(repo, DispatcherProvider(UnconfinedTestDispatcher()))
}
```

### Instrumented Tests (app/src/androidTest/)
Use `@HiltAndroidTest` + `HiltAndroidRule`. Test runner is `HiltTestRunner`.

### Screenshot Tests (app/src/screenshotTest/)
Compose Preview screenshot tests (`*ScreenshotTest.kt`) render each case supplied by a
`PreviewParameterProvider` (e.g. `VisitListPreviewConfigProvider`) and diff against reference
PNGs in `app/src/screenshotTestDebug/reference/`. The PR build runs `validateDebugScreenshotTest`.

- **To exercise a new rendering, add a new variant at the end of the provider — never edit the
  shared preview state.** Providers build most variants from one shared `UiState` (e.g.
  `previewVisitListUiState`), so mutating that shared value ripples into *every* variant's
  baseline and produces a huge, noisy screenshot diff. Adding a variant (via `.copy(...)` of
  the shared state) only creates new reference images and leaves existing baselines untouched.
- Reference PNGs are regenerated and committed by the **Regenerate Screenshots** workflow
  (`.github/workflows/regenerate-screenshots.yml`, runs `updateDebugScreenshotTest`), dispatched
  per branch. Dispatch it after any intended UI change so `validateDebugScreenshotTest` passes.

### README Gallery (the "showcase catalog")
The `## Screenshots` grid in `README.md` shows curated copies of the light-theme reference PNGs.
`scripts/sync-readme-screenshots.sh` holds the selection (its `MANIFEST`) and writes
`docs/screenshots/`; never edit those images by hand.

**Selection rules**
- One shot per main feature, about 8 in total, in rows of 4 (`width="200"`). Enough to highlight
  what the app does, never overwhelming: to add a feature at the limit, replace or merge a weaker shot.
- Pick the preview variant that shows the feature in use, with realistic data (e.g. the "Agreed" and
  "Overdue" pills), not the empty or default state. Index 0 is often the wrong choice.
- No near-duplicates (a list beside its own detail) and no minor states: loading, errors, snackbars,
  permission prompts, drafts, dark mode.
- Captions name the feature in 1–4 words, and the `alt` text matches the caption.

**To update it**
1. Check what shipped since the gallery last changed:
   `git log --oneline "$(git log -1 --format=%H -- docs/screenshots)"..HEAD -- app/src/main`.
   A new user-facing feature needs a shot, or a variant that shows it in an existing one.
2. Find the variant in the `*PreviewConfigProvider.kt` files and open its reference PNG to confirm
   the index. Several `@PreviewTest` methods can share one test directory, each with its own indices.
3. Edit the `MANIFEST` row and the README grid together, and delete any `docs/screenshots/` file no
   longer listed (the script only adds and overwrites).
4. Run `sh scripts/sync-readme-screenshots.sh` and look at every resulting image.

If no preview shows the feature, add a variant first (see Screenshot Tests above). The map has no
preview, so it is not in the gallery.

## Tech Debt
Tech-debt and code-smell findings are tracked **as GitHub issues** labeled `tech-debt` (plus `bug`
for live defects) — deliberately not as a committed markdown registry. Query the live label for the
current backlog; never work from a remembered list of issue numbers. Fix one issue per session and
close it with `Fixes #N` in the PR. File new items with `.github/ISSUE_TEMPLATE/tech_debt.yml`. The
audit methodology (no findings) is at `docs/superpowers/specs/2026-06-12-code-smell-audit-design.md`.

## Pre-commit Hook
Modifying `VisitasDatabase.kt` triggers `BackupHandlerTest` automatically (requires a connected device). Run `./gradlew installGitHooks` once after cloning.

## External Integrations
| Concern | Library / Service |
|---|---|
| Error monitoring | Sentry (`sentry-android`, `sentry-compose`, `sentry-android-sqlite`) — no screenshots, view hierarchy or session replay, so Sentry never receives what is on screen |
| Location | Google Play Services `FusedLocationProviderClient` |
| Backup encryption | `androidx.security:security-crypto` via `EncryptionHandler` |
| In-app update | Google Play `app-update-ktx` |

