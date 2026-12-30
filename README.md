# Visitas

[![PR Build](https://github.com/MS-Mobile/Visitas/actions/workflows/pull-request-build.yml/badge.svg)](https://github.com/MS-Mobile/Visitas/actions/workflows/pull-request-build.yml)

An Android application for managing visits and householder records.

## Screenshots

| Agreed and overdue visits | Monthly summary | Directions | Visit detail |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/visit-list.png" width="200" alt="Agreed and overdue visits" /> | <img src="docs/screenshots/visit-list-summary.png" width="200" alt="Monthly summary" /> | <img src="docs/screenshots/visit-list-address-options.png" width="200" alt="Directions" /> | <img src="docs/screenshots/visit-detail.png" width="200" alt="Visit detail" /> |

| Call or message | Conversations | Calendar sync | Settings |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/visit-phone-options.png" width="200" alt="Call or message" /> | <img src="docs/screenshots/conversation-detail.png" width="200" alt="Conversations" /> | <img src="docs/screenshots/settings-calendar.png" width="200" alt="Calendar sync" /> | <img src="docs/screenshots/settings.png" width="200" alt="Settings" /> |

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose with Material 3
- **Architecture:** MVVM with Unidirectional Data Flow (UDF)
- **Dependency Injection:** Hilt
- **Database:** Room
- **Navigation:** Jetpack Navigation 3
- **Async:** Kotlin Coroutines & Flow
- **Serialization:** Moshi

## Requirements

- Android Studio Ladybug or later
- JDK 17
- Android SDK 36 (minimum SDK 26)

## Getting Started

1. Clone the repository
2. Open the project in Android Studio
3. Sync Gradle dependencies
4. Run the app on an emulator or physical device

## Project Structure

```
com.msmobile.visitas/
├── di/                 # Hilt dependency injection modules
├── extension/          # Kotlin extension functions
├── ui/
│   ├── theme/          # Material 3 theming
│   └── views/          # Reusable Compose components
├── util/               # Utility classes and helpers
└── [feature]/          # Feature packages
    ├── Entity.kt       # Room entity
    ├── Dao.kt          # Room DAO interface
    ├── Repository.kt   # Data repository
    ├── ViewModel.kt    # Screen ViewModel
    └── Screen.kt       # Compose screen
```

## Development

See [GUIDELINES.md](.github/GUIDELINES.md) for detailed development conventions and patterns.

The screenshots above are curated from the Compose screenshot-test reference
renders, following the selection rules in [AGENTS.md](AGENTS.md#readme-gallery-the-showcase-catalog).
After changing a screen, refresh them with:

```
./gradlew :app:updateDebugScreenshotTest   # regenerate reference renders
sh scripts/sync-readme-screenshots.sh       # copy curated shots into docs/screenshots/
```

Enable the pre-commit hook once per clone to keep the gallery in sync
automatically whenever the reference renders change:

```
git config core.hooksPath .githooks
```

## License

All rights reserved.
