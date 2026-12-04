# Privacy section — design

**Date:** 2026-12-03
**Status:** Approved

## Goal

Give users a privacy area they can reach at any time: a readable privacy policy, switches for
every way data can leave the phone, a way to delete everything, and a one-time notice explaining
all of this. It follows PR #448, which stopped OSRM and Sentry screen capture from sending
householder data off the device.

## Scope

In scope:

1. Privacy switches: crash reporting, address lookup, online map.
2. Delete all data.
3. In-app privacy policy screen (English, Portuguese (BR), Spanish (419)).
4. First-launch privacy notice.

Out of scope:

- A public web copy of the policy. Google Play requires one in the listing; the in-app text is
  written so it can be published as-is later.
- The Play Console Location Permissions declaration and Data Safety form (Play Console work, not
  app code).

## 1. Storage and startup

Four columns are added to the Room `Preference` entity. `@Database` goes from version 19 to 20 with
`MIGRATION_19_20` in `migration/`, registered in `VisitasDatabase.MIGRATIONS`, and the new
`app/schemas/.../20.json` is committed.

| Column | Type | Default (`@ColumnInfo` and migration) |
|---|---|---|
| `crashReportingEnabled` | Boolean | `1` |
| `addressLookupEnabled` | Boolean | `1` |
| `onlineMapEnabled` | Boolean | `1` |
| `hasSeenPrivacyNotice` | Boolean | `0` |

Existing installs therefore keep every feature on and see the notice once.

`privacy/PrivacyPreferences` is the single place the app reads and writes these values. It wraps
`PreferenceRepository`, exposes them as a `Flow`, and provides suspend setters.

**Sentry startup.** `VisitasApp` no longer calls `SentryAndroid.init` unconditionally. On launch it
collects `crashReportingEnabled` on an application-scoped coroutine (`dispatcherProvider.io`):

- `true` → initialise Sentry with the current options (no screenshots, view hierarchy or replay).
- `false` → `Sentry.close()` if it is running.

Turning the switch on or off takes effect immediately, with no restart. A crash in the moment
before the first read completes is not reported; this is accepted.

**Backups.** `BackupHandler` already copies the whole preference row, so a backup carries these
choices and restoring it applies them. Sentry follows the restored value through the same flow.

## 2. Privacy section in Settings

A new **Privacy** section is the first section of `SettingsScreen`. Settings is already reachable
from the top menu of both tabs, which is what makes the policy available at any time.

| Item | Subtitle | When off |
|---|---|---|
| Crash reporting (switch) | Send crash reports and diagnostics to help fix problems. | Sentry is closed; nothing further is sent. Data already sent stays at Sentry. |
| Address lookup (switch) | Use Google to fill in the address from a location. | See below. |
| Online map (switch) | Load map images from online map servers. | The visit list hides its map button and the map sheet cannot open. The nearby filter keeps working (distance is computed on the device). |
| Privacy policy (row) | — | Opens the policy screen. |
| Delete all data (red button) | — | See section 5. |

**Address lookup off:**

- `VisitDetailViewModel`'s "use current location" still captures and stores the coordinates (the
  nearby filter and map need them). It does not call `AddressProvider.getAddressListFromCurrentLocation`
  or `getAddressFromLatLong`. The address field stays editable and a hint says the address must be
  typed because address lookup is off.
- `HouseholderLocalityBackfill` returns without calling `lookupLocality`, so neighbourhood and city
  are not filled in. It must not mark the backfill as done, so turning lookup back on lets it run.

The compass "navigate" button, which hands an address to Google Maps or Uber, is unchanged: it runs
only on the user's tap. The policy mentions it.

## 3. Privacy policy screen

- New key `AppDestination.PrivacyPolicy` (`data object`), an `entry<…>` in `appEntryProvider` with
  `DetailScreenStyle.metadata(motionScheme)`, and a title case in `AppScaffold`. Back arrow, no
  actions.
- Opened from the Settings row and from the first-launch notice.
- The text is string resources — one heading and one or more paragraphs per part — in `values`,
  `values-pt-rBR` and `values-b+es+419`. It renders as a scrollable column; headings carry
  `semantics { heading() }` for TalkBack. A "Last updated: <date>" line sits at the top, from a
  string resource.

Parts, in order:

1. **Who we are** — MSMOBILE, contact `msmobile.ltda@gmail.com` (string resource
   `privacy_contact_email`, not translated).
2. **What stays on your phone** — visits, householders, conversations, notes and coordinates.
   Backups are encrypted files the user creates and shares themselves.
3. **Location** — precise location, only while the app is open, to capture a visit's location
   and to show nearby visits and the map. Never in the background.
4. **What leaves the phone, and to whom:**
   - Google — coordinates, when address lookup is on.
   - Map tile providers (OpenFreeMap, OpenStreetMap, Carto) — the area being viewed, when the
     online map is on.
   - Sentry — crash reports and diagnostics, without screen content, when crash reporting is on.
   - The navigation app the user chooses — the address the user sends it.
   - The user's calendar (and its sync account) — householder name and subject of return visits
     and Bible studies, when "Add visits to calendar" is on.
   - Gemini — names and addresses it requests through the app's AppFunctions.
5. **Your controls** — the three switches and Delete all data.
6. **People you visit** — the user records other people's details; keep notes to what is needed
   and delete them when no longer useful.
7. **Your rights (LGPD)** — seeing, correcting and deleting data on the phone; how to ask about
   crash data already sent.
8. **Changes to this policy** and **Contact**.

## 4. First-launch notice

- A bottom sheet (`privacy/PrivacyNoticeSheet`, built on `ui/views/PreviewCompatModalSheet`) shown at app level in `Main.kt` whenever
  `hasSeenPrivacyNotice` is `false`. `MainActivityViewModel` holds the state, so it appears
  whichever tab or opened file the app starts on.
- The value is read asynchronously from Room. `MainActivityViewModel` models it as
  unknown / seen / unseen and shows the sheet only for **unseen**; while the preference row is
  still loading it is hidden, so it never flashes up for someone who has already seen it.
- Title: "Your data stays on your phone". Three points:
  - Visits, householders and notes are stored only on this phone.
  - Crash reports, address lookup and map images use online services, all on by default.
  - You can turn each of these off in Settings → Privacy.
- Buttons: **Got it** (close), **Privacy settings** (navigate to Settings), **Read privacy policy**
  (navigate to the policy screen).
- Any button, swipe-down or back sets `hasSeenPrivacyNotice = true`. It never shows again.

## 5. Delete all data

- `privacy/DeleteAllDataUseCase`, invoked from `SettingsDetailViewModel`.
- Confirmation dialog shows current counts, e.g. "Delete 42 visits, 30 householders and 18
  conversations from this phone? This can't be undone. Backup files you created and crash reports
  already sent aren't affected." Buttons: red **Delete**, **Cancel**.
- Order of work:
  1. If calendar permission is granted, delete the calendar event of each visit with a
     `calendarEventId` via `CalendarEventManager.deleteEvent`. A failed event deletion is logged
     and skipped.
  2. In one Room transaction, delete all rows of `visit`, `visit_snapshot`, `householder`,
     `householder_snapshot`, `conversation` and `conversation_snapshot`. `preference` is kept.
- If the transaction fails, nothing is deleted and an error snackbar is shown
  (`DeleteAllDataState.Failed`).
- On success, `Main.kt` removes every entry from both tabs' back stacks except each tab's root and
  `Settings`, so no screen stays open on deleted data while Settings (and its ViewModel) remains
  to show the "All data deleted" snackbar.

## Code layout

New package `privacy/`: `PrivacyPreferences`, `CrashReportingManager` (wraps `SentryAndroid.init` /
`Sentry.close` so `VisitasApp`'s gating is testable), `DeleteAllDataUseCase`,
`PrivacyPolicyScreen`, `PrivacyNoticeSheet`. AGENTS.md's package list gets a `privacy/` line.

## Testing

Unit tests (project conventions: `MainDispatcherRule`, mocks only inside factories):

- `SettingsDetailViewModel` — each switch writes its preference; delete flow goes
  Hidden → Confirming → Deleting → Deleted, and Failed when the use case fails.
- `DeleteAllDataUseCase` — deletes calendar events only with permission, continues past a failed
  event, clears all six tables and keeps `preference`.
- `VisitDetailViewModel` — with address lookup off, "use current location" stores coordinates and
  never calls the geocoding methods.
- `VisitListViewModel` — with the online map off, the map button state is hidden and the map
  cannot open.
- `HouseholderLocalityBackfill` — skips and does not mark itself done while lookup is off.
- `MainActivityViewModel` — notice hidden while the preference is loading, shown when unseen;
  any dismissal marks it seen.
- Sentry gating — a small `CrashReportingManager` wrapper around `SentryAndroid.init` / `Sentry.close`
  so the start/stop logic is unit-testable.

Screenshot tests: new variants appended at the end of the relevant providers for the Privacy
section, the policy screen and the notice; references regenerated with
`:app:updateDebugScreenshotTest`.

Room: `sh scripts/verify-room-schemas.sh` for migration 19→20. The pre-commit hook runs
`BackupHandlerTest` on the emulator because `VisitasDatabase.kt` changes.
