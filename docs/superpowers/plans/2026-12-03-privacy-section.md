# Privacy Section Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a Privacy area to Visitas — switches for crash reporting, address lookup and the online map, Delete all data, an in-app privacy policy, and a one-time first-launch notice.

**Architecture:** Four new columns on the Room `Preference` row (migration 19→20) hold the choices. `privacy/PrivacyPreferences` is the only reader/writer and exposes them as a `Flow`; every feature that sends data off the device checks it. Sentry is started and stopped by `privacy/CrashReportingManager` following that flow. New UI lives in `privacy/` (policy screen, notice sheet) and in the existing Settings screen.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Room, Hilt, Navigation 3, Sentry Android, JUnit4 + mockito-kotlin, Compose Preview screenshot tests.

**Spec:** `docs/superpowers/specs/2026-12-03-privacy-section-design.md`

**Conventions every task follows** (from `AGENTS.md`):
- ViewModel nested classes (`UiEvent`, `UiEventState`, `UiState`) stay at the bottom of the file; `onEvent` is a flat `when`.
- Unit tests: `@get:Rule val mainDispatcherRule = MainDispatcherRule()`; all mocks configured inside the factory function; `MockReferenceHolder<T>` to verify after creation; no `whenever` inside `@Test`.
- Never call `Dispatchers.*`, `UUID.randomUUID()`, `LocalDate.now()` in DI classes — use the injected providers.
- Dependencies only via `gradle/libs.versions.toml` (none are needed here).
- **Every UI change gets a preview** so its screenshot renders: new screens get their own `@PreviewPhone` preview plus a `*ScreenshotTest`; changes to existing screens get a new variant **appended at the end** of that screen's `PreviewParameterProvider` (never edit the shared preview state). Then run `:app:updateDebugScreenshotTest` and commit the new reference PNGs with the task.
- Run Gradle from the repo root `C:\Users\Fabricio\Projects\Visitas`.

---

## File map

| File | Status | Responsibility |
|---|---|---|
| `app/src/main/java/com/msmobile/visitas/preference/Preference.kt` | modify | 4 new columns |
| `app/src/main/java/com/msmobile/visitas/preference/PreferenceDao.kt` | modify | `observePreference()` flow |
| `app/src/main/java/com/msmobile/visitas/preference/PreferenceRepository.kt` | modify | `observe()` flow, shared default |
| `app/src/main/java/com/msmobile/visitas/migration/MIGRATION_19_20.kt` | create | add the 4 columns |
| `app/src/main/java/com/msmobile/visitas/VisitasDatabase.kt` | modify | version 20, migration, `dataErasureDao()` |
| `app/schemas/com.msmobile.visitas.VisitasDatabase/20.json` | generated | Room schema export |
| `app/src/main/java/com/msmobile/visitas/privacy/PrivacyPreferences.kt` | create | read/write privacy choices |
| `app/src/main/java/com/msmobile/visitas/privacy/SentryController.kt` | create | start/stop Sentry (Android impl) |
| `app/src/main/java/com/msmobile/visitas/privacy/CrashReportingManager.kt` | create | follow the switch, start/stop Sentry |
| `app/src/main/java/com/msmobile/visitas/privacy/DataErasureDao.kt` | create | counts + transactional delete |
| `app/src/main/java/com/msmobile/visitas/privacy/DeleteAllDataUseCase.kt` | create | calendar events + DB wipe |
| `app/src/main/java/com/msmobile/visitas/privacy/PrivacyPolicyScreen.kt` | create | policy screen + preview |
| `app/src/main/java/com/msmobile/visitas/privacy/PrivacyNoticeSheet.kt` | create | first-launch bottom sheet + preview |
| `app/src/main/java/com/msmobile/visitas/VisitasApp.kt` | modify | use `CrashReportingManager` |
| `app/src/main/java/com/msmobile/visitas/di/ApplicationModule.kt` | modify | provide `SentryController`, `DataErasureDao` |
| `app/src/main/java/com/msmobile/visitas/util/AddressProvider.kt` | modify | `getCurrentLatLong()` |
| `app/src/main/java/com/msmobile/visitas/visit/VisitDetailViewModel.kt` / `VisitDetailScreen.kt` | modify | address lookup off |
| `app/src/main/java/com/msmobile/visitas/householder/HouseholderLocalityBackfill.kt` | modify | skip while lookup off |
| `app/src/main/java/com/msmobile/visitas/visit/VisitListViewModel.kt` / `VisitListScreen.kt` | modify | online map off |
| `app/src/main/java/com/msmobile/visitas/settings/SettingsDetailViewModel.kt` / `SettingsScreen.kt` / `SettingsPreviewConfigProvider.kt` | modify | Privacy section + delete flow |
| `app/src/main/java/com/msmobile/visitas/navigation/AppDestination.kt` | modify | `PrivacyPolicy` key |
| `app/src/main/java/com/msmobile/visitas/AppScaffold.kt` | modify | title for `PrivacyPolicy` |
| `app/src/main/java/com/msmobile/visitas/Main.kt` | modify | policy entry, notice sheet, post-delete stack trim |
| `app/src/main/java/com/msmobile/visitas/MainActivityViewModel.kt` | modify | notice state |
| `app/src/main/res/values*/strings.xml` | modify | all new strings, 3 locales |
| `app/src/screenshotTest/kotlin/com/msmobile/visitas/privacy/*ScreenshotTest.kt` | create | policy + notice screenshots |
| `AGENTS.md` | modify | `privacy/` package line |

---

### Task 1: Preference columns and migration 19→20

**Files:**
- Modify: `app/src/main/java/com/msmobile/visitas/preference/Preference.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/preference/PreferenceDao.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/preference/PreferenceRepository.kt`
- Create: `app/src/main/java/com/msmobile/visitas/migration/MIGRATION_19_20.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/VisitasDatabase.kt`
- Test: `app/src/test/java/com/msmobile/visitas/preference/PreferenceRepositoryTest.kt`

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/com/msmobile/visitas/preference/PreferenceRepositoryTest.kt`:

```kotlin
package com.msmobile.visitas.preference

import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class PreferenceRepositoryTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `observe emits the default preference while no row exists`() = runTest {
        val repository = createRepository(stored = null)

        val preference = repository.observe().first()

        assertTrue(preference.crashReportingEnabled)
        assertTrue(preference.addressLookupEnabled)
        assertTrue(preference.onlineMapEnabled)
        assertFalse(preference.hasSeenPrivacyNotice)
    }

    @Test
    fun `observe emits the stored preference`() = runTest {
        val stored = Preference(
            visitListDateFilterOption = VisitListDateFilterOption.All,
            visitListDistanceFilterOption = VisitListDistanceFilterOption.All,
            onlineMapEnabled = false
        )
        val repository = createRepository(stored = stored)

        assertEquals(stored, repository.observe().first())
    }

    private fun createRepository(stored: Preference?): PreferenceRepository {
        val dao = mock<PreferenceDao> {
            on { observePreference() } doReturn MutableStateFlow(stored)
        }
        return PreferenceRepository(dao)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.preference.PreferenceRepositoryTest"`
Expected: compilation FAIL — `observePreference`, `observe`, `crashReportingEnabled` unresolved.

- [ ] **Step 3: Add the columns to `Preference`**

In `Preference.kt`, after `bibleStudyDurationMillis`, add (keep the comma on the previous line):

```kotlin
    @ColumnInfo(defaultValue = "1")
    val crashReportingEnabled: Boolean = true,
    @ColumnInfo(defaultValue = "1")
    val addressLookupEnabled: Boolean = true,
    @ColumnInfo(defaultValue = "1")
    val onlineMapEnabled: Boolean = true,
    @ColumnInfo(defaultValue = "0")
    val hasSeenPrivacyNotice: Boolean = false
```

- [ ] **Step 4: Add the flow query to `PreferenceDao`**

```kotlin
    @Query("SELECT * FROM preference LIMIT 1")
    fun observePreference(): Flow<Preference?>
```

with `import kotlinx.coroutines.flow.Flow`.

- [ ] **Step 5: Add `observe()` to `PreferenceRepository`**

Replace the class body with:

```kotlin
class PreferenceRepository(private val preferenceDao: PreferenceDao) {
    suspend fun get(): Preference {
        return preferenceDao.getPreference() ?: defaultPreference()
    }

    /** The preference row as it changes; the default until a row is first saved. */
    fun observe(): Flow<Preference> {
        return preferenceDao.observePreference().map { it ?: defaultPreference() }
    }

    suspend fun save(preference: Preference) {
        preferenceDao.save(preference)
    }

    private fun defaultPreference(): Preference = Preference(
        visitListDateFilterOption = VisitListDateFilterOption.All,
        visitListDistanceFilterOption = VisitListDistanceFilterOption.All
    )
}
```

with imports `kotlinx.coroutines.flow.Flow` and `kotlinx.coroutines.flow.map`.

- [ ] **Step 6: Create the migration**

`app/src/main/java/com/msmobile/visitas/migration/MIGRATION_19_20.kt`:

```kotlin
package com.msmobile.visitas.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Adds the privacy choices to the single preference row. Defaults mirror the `@ColumnInfo`
 * defaults on [com.msmobile.visitas.preference.Preference]: every online feature stays on and the
 * first-launch privacy notice has not been seen, so existing users see it once.
 */
val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `preference` ADD COLUMN `crashReportingEnabled` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `preference` ADD COLUMN `addressLookupEnabled` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `preference` ADD COLUMN `onlineMapEnabled` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `preference` ADD COLUMN `hasSeenPrivacyNotice` INTEGER NOT NULL DEFAULT 0")
    }
}
```

- [ ] **Step 7: Register it in `VisitasDatabase.kt`**

- `version = 19` → `version = 20`
- Add `import com.msmobile.visitas.migration.MIGRATION_19_20`
- Append `MIGRATION_19_20` after `MIGRATION_18_19` in `MIGRATIONS` (add the comma).

- [ ] **Step 8: Run the test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.preference.PreferenceRepositoryTest"`
Expected: PASS (2 tests).

- [ ] **Step 9: Export the schema and verify it**

Run: `sh scripts/verify-room-schemas.sh --export-only` then `sh scripts/verify-room-schemas.sh`
Expected: `app/schemas/com.msmobile.visitas.VisitasDatabase/20.json` created; the verify run passes.

Backups need no code change: `BackupHandler` opens a backup file as a `VisitasDatabase`, so migration 19→20 runs on old backups and their preference row gets the same defaults (all on, notice unseen) before it is copied.

- [ ] **Step 10: Commit**

The pre-commit hook runs `BackupHandlerTest` because `VisitasDatabase.kt` changed — start the emulator first (`emulator -avd Pixel_10a`, wait for `adb shell getprop sys.boot_completed` = 1).

```bash
git add app/src/main/java/com/msmobile/visitas/preference app/src/main/java/com/msmobile/visitas/migration/MIGRATION_19_20.kt app/src/main/java/com/msmobile/visitas/VisitasDatabase.kt app/schemas app/src/test/java/com/msmobile/visitas/preference/PreferenceRepositoryTest.kt
git commit -m "Add privacy columns to the preference row (migration 19 to 20)"
```

---

### Task 2: `PrivacyPreferences`

**Files:**
- Create: `app/src/main/java/com/msmobile/visitas/privacy/PrivacyPreferences.kt`
- Test: `app/src/test/java/com/msmobile/visitas/privacy/PrivacyPreferencesTest.kt`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.msmobile.visitas.privacy

import com.msmobile.visitas.preference.Preference
import com.msmobile.visitas.preference.PreferenceRepository
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import com.msmobile.visitas.visit.VisitListDateFilterOption
import com.msmobile.visitas.visit.VisitListDistanceFilterOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking

class PrivacyPreferencesTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `settings maps the preference row`() = runTest {
        val privacyPreferences = createPrivacyPreferences(
            stored = basePreference.copy(addressLookupEnabled = false, hasSeenPrivacyNotice = true)
        )

        assertEquals(
            PrivacySettings(
                crashReportingEnabled = true,
                addressLookupEnabled = false,
                onlineMapEnabled = true,
                hasSeenPrivacyNotice = true
            ),
            privacyPreferences.settings.first()
        )
    }

    @Test
    fun `setAddressLookupEnabled saves only that field`() = runTest {
        val repositoryRef = MockReferenceHolder<PreferenceRepository>()
        val privacyPreferences = createPrivacyPreferences(stored = basePreference, repositoryRef = repositoryRef)

        privacyPreferences.setAddressLookupEnabled(false)

        verifyBlocking(requireNotNull(repositoryRef.value)) {
            save(basePreference.copy(addressLookupEnabled = false))
        }
    }

    @Test
    fun `markPrivacyNoticeSeen saves the flag`() = runTest {
        val repositoryRef = MockReferenceHolder<PreferenceRepository>()
        val privacyPreferences = createPrivacyPreferences(stored = basePreference, repositoryRef = repositoryRef)

        privacyPreferences.markPrivacyNoticeSeen()

        verifyBlocking(requireNotNull(repositoryRef.value)) {
            save(basePreference.copy(hasSeenPrivacyNotice = true))
        }
    }

    private fun createPrivacyPreferences(
        stored: Preference,
        repositoryRef: MockReferenceHolder<PreferenceRepository>? = null
    ): PrivacyPreferences {
        val repository = mock<PreferenceRepository> {
            on { observe() } doReturn MutableStateFlow(stored)
            onBlocking { get() } doReturn stored
        }
        repositoryRef?.value = repository
        return PrivacyPreferences(repository)
    }

    private companion object {
        val basePreference = Preference(
            visitListDateFilterOption = VisitListDateFilterOption.All,
            visitListDistanceFilterOption = VisitListDistanceFilterOption.All
        )
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.privacy.PrivacyPreferencesTest"`
Expected: compilation FAIL — `PrivacyPreferences`, `PrivacySettings` unresolved.

- [ ] **Step 3: Implement**

`app/src/main/java/com/msmobile/visitas/privacy/PrivacyPreferences.kt`:

```kotlin
package com.msmobile.visitas.privacy

import com.msmobile.visitas.preference.Preference
import com.msmobile.visitas.preference.PreferenceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class PrivacySettings(
    val crashReportingEnabled: Boolean,
    val addressLookupEnabled: Boolean,
    val onlineMapEnabled: Boolean,
    val hasSeenPrivacyNotice: Boolean
)

/**
 * The single place the app reads and writes the user's privacy choices. Every feature that sends
 * data off the device checks it before doing so.
 */
@Singleton
class PrivacyPreferences @Inject constructor(
    private val preferenceRepository: PreferenceRepository
) {
    private val writeLock = Mutex()

    val settings: Flow<PrivacySettings> = preferenceRepository.observe()
        .map { it.privacySettings }
        .distinctUntilChanged()

    suspend fun get(): PrivacySettings = preferenceRepository.get().privacySettings

    suspend fun setCrashReportingEnabled(enabled: Boolean) = update { copy(crashReportingEnabled = enabled) }

    suspend fun setAddressLookupEnabled(enabled: Boolean) = update { copy(addressLookupEnabled = enabled) }

    suspend fun setOnlineMapEnabled(enabled: Boolean) = update { copy(onlineMapEnabled = enabled) }

    suspend fun markPrivacyNoticeSeen() = update { copy(hasSeenPrivacyNotice = true) }

    private suspend fun update(change: Preference.() -> Preference) {
        writeLock.withLock {
            preferenceRepository.save(preferenceRepository.get().change())
        }
    }

    private val Preference.privacySettings: PrivacySettings
        get() = PrivacySettings(
            crashReportingEnabled = crashReportingEnabled,
            addressLookupEnabled = addressLookupEnabled,
            onlineMapEnabled = onlineMapEnabled,
            hasSeenPrivacyNotice = hasSeenPrivacyNotice
        )
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.privacy.PrivacyPreferencesTest"`
Expected: PASS (3 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/privacy/PrivacyPreferences.kt app/src/test/java/com/msmobile/visitas/privacy/PrivacyPreferencesTest.kt
git commit -m "Add PrivacyPreferences"
```

---

### Task 3: Strings (English, Portuguese, Spanish)

**Files:**
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-pt-rBR/strings.xml`
- Modify: `app/src/main/res/values-b+es+419/strings.xml`

All later tasks use these names. Add each block just before `</resources>`.

- [ ] **Step 1: English (`values/strings.xml`)**

```xml
    <!-- Privacy -->
    <string name="privacy_contact_email" translatable="false">msmobile.ltda@gmail.com</string>
    <string name="settings_section_privacy">Privacy</string>
    <string name="privacy_crash_reporting_title">Crash reporting</string>
    <string name="privacy_crash_reporting_subtitle">Send crash reports and diagnostics to help fix problems.</string>
    <string name="privacy_address_lookup_title">Address lookup</string>
    <string name="privacy_address_lookup_subtitle">Use Google to fill in the address from a location.</string>
    <string name="privacy_online_map_title">Online map</string>
    <string name="privacy_online_map_subtitle">Load map images from online map servers.</string>
    <string name="privacy_policy_title">Privacy policy</string>
    <string name="delete_all_data">Delete all data</string>
    <string name="delete_all_data_title">Delete all data?</string>
    <string name="delete_all_data_message">This deletes from this phone:\n• Visits: %1$d\n• Householders: %2$d\n• Conversations: %3$d\n\nIt can\'t be undone. Backup files you created and crash reports already sent aren\'t affected.</string>
    <string name="delete_all_data_confirm">Delete</string>
    <string name="delete_all_data_success">All data deleted</string>
    <string name="delete_all_data_failure">Couldn\'t delete the data. Nothing was removed.</string>
    <string name="address_lookup_disabled_message">Location saved. Address lookup is off, so type the address.</string>
    <string name="privacy_notice_title">Your data stays on your phone</string>
    <string name="privacy_notice_point_storage">Visits, householders and notes are stored only on this phone.</string>
    <string name="privacy_notice_point_services">Crash reports, address lookup and map images use online services. All are on by default.</string>
    <string name="privacy_notice_point_controls">You can turn each of these off in Settings → Privacy.</string>
    <string name="privacy_notice_got_it">Got it</string>
    <string name="privacy_notice_open_settings">Privacy settings</string>
    <string name="privacy_notice_read_policy">Read privacy policy</string>
    <string name="privacy_policy_last_updated">Last updated: December 3, 2026</string>
    <string name="privacy_policy_who_heading">Who we are</string>
    <string name="privacy_policy_who_body">Visitas is published by MSMOBILE. For any privacy question or request, write to %1$s.</string>
    <string name="privacy_policy_stays_heading">What stays on your phone</string>
    <string name="privacy_policy_stays_body">Visits, householders, conversations, notes and saved locations are stored only in the app on this phone. We have no server and never receive them. Backups are encrypted files that you create and share yourself.</string>
    <string name="privacy_policy_location_heading">Location</string>
    <string name="privacy_policy_location_body">Visitas uses your precise location only while the app is open: to save where a visit takes place, to show visits near you and to draw your route on the map. It never uses your location in the background.</string>
    <string name="privacy_policy_leaves_heading">What leaves your phone</string>
    <string name="privacy_policy_leaves_body">Some features use online services. Each one can be turned off in Settings → Privacy.\n• Google receives a location\'s coordinates when address lookup fills in an address.\n• Map image providers (OpenFreeMap, OpenStreetMap and CARTO) see which area of the map you are viewing. They don\'t receive names, notes or your visit list.\n• Sentry receives crash reports and diagnostics, such as the device model and what the app was doing. It never receives screenshots or what is shown on screen.\nWhen you tap the navigation button, the address is sent to the navigation app you choose, such as Google Maps or Uber.\n• If you turn on “Add visits to calendar”, each return visit and Bible study is added to the calendar you pick, with the householder\'s name and the subject. Your calendar app may sync it to your calendar account, such as Google Calendar.\n• If you ask Gemini about your visits, Gemini receives the names and addresses it asks for and handles them under Google\'s terms.</string>
    <string name="privacy_policy_controls_heading">Your controls</string>
    <string name="privacy_policy_controls_body">In Settings → Privacy you can turn off crash reporting, address lookup and the online map, and delete all data from this phone at any time. Calendar events are controlled by “Add visits to calendar” in Settings → Calendar.</string>
    <string name="privacy_policy_people_heading">People you visit</string>
    <string name="privacy_policy_people_body">The app stores details about other people. Record only what you need for your visits, and delete householders and notes you no longer need.</string>
    <string name="privacy_policy_rights_heading">Your rights</string>
    <string name="privacy_policy_rights_body">Under Brazil\'s General Data Protection Law (LGPD) you can access, correct and delete your data. Everything the app stores is on your phone, where you can change or delete it yourself. To ask about crash reports already sent, write to %1$s.</string>
    <string name="privacy_policy_changes_heading">Changes to this policy</string>
    <string name="privacy_policy_changes_body">If this policy changes, the app shows the new version here with a new date.</string>
```

- [ ] **Step 2: Portuguese (`values-pt-rBR/strings.xml`)**

```xml
    <!-- Privacy -->
    <string name="settings_section_privacy">Privacidade</string>
    <string name="privacy_crash_reporting_title">Relatórios de falhas</string>
    <string name="privacy_crash_reporting_subtitle">Enviar relatórios de falhas e diagnósticos para ajudar a corrigir problemas.</string>
    <string name="privacy_address_lookup_title">Busca de endereço</string>
    <string name="privacy_address_lookup_subtitle">Usar o Google para preencher o endereço a partir de uma localização.</string>
    <string name="privacy_online_map_title">Mapa online</string>
    <string name="privacy_online_map_subtitle">Carregar as imagens do mapa de servidores online.</string>
    <string name="privacy_policy_title">Política de privacidade</string>
    <string name="delete_all_data">Apagar todos os dados</string>
    <string name="delete_all_data_title">Apagar todos os dados?</string>
    <string name="delete_all_data_message">Isto apaga deste celular:\n• Visitas: %1$d\n• Moradores: %2$d\n• Conversas: %3$d\n\nNão é possível desfazer. Os arquivos de backup que você criou e os relatórios de falhas já enviados não são afetados.</string>
    <string name="delete_all_data_confirm">Apagar</string>
    <string name="delete_all_data_success">Todos os dados foram apagados</string>
    <string name="delete_all_data_failure">Não foi possível apagar os dados. Nada foi removido.</string>
    <string name="address_lookup_disabled_message">Localização salva. A busca de endereço está desligada, então digite o endereço.</string>
    <string name="privacy_notice_title">Seus dados ficam no seu celular</string>
    <string name="privacy_notice_point_storage">Visitas, moradores e anotações ficam guardados só neste celular.</string>
    <string name="privacy_notice_point_services">Relatórios de falhas, busca de endereço e imagens do mapa usam serviços online. Todos vêm ligados.</string>
    <string name="privacy_notice_point_controls">Você pode desligar cada um em Configurações → Privacidade.</string>
    <string name="privacy_notice_got_it">Entendi</string>
    <string name="privacy_notice_open_settings">Configurações de privacidade</string>
    <string name="privacy_notice_read_policy">Ler a política de privacidade</string>
    <string name="privacy_policy_last_updated">Última atualização: 3 de dezembro de 2026</string>
    <string name="privacy_policy_who_heading">Quem somos</string>
    <string name="privacy_policy_who_body">O Visitas é publicado pela MSMOBILE. Para qualquer dúvida ou pedido sobre privacidade, escreva para %1$s.</string>
    <string name="privacy_policy_stays_heading">O que fica no seu celular</string>
    <string name="privacy_policy_stays_body">Visitas, moradores, conversas, anotações e localizações salvas ficam guardados só no app, neste celular. Não temos servidor e nunca recebemos esses dados. Os backups são arquivos criptografados que você mesmo cria e compartilha.</string>
    <string name="privacy_policy_location_heading">Localização</string>
    <string name="privacy_policy_location_body">O Visitas usa sua localização precisa só enquanto o app está aberto: para salvar onde a visita acontece, para mostrar visitas perto de você e para traçar seu trajeto no mapa. Ele nunca usa sua localização em segundo plano.</string>
    <string name="privacy_policy_leaves_heading">O que sai do seu celular</string>
    <string name="privacy_policy_leaves_body">Alguns recursos usam serviços online. Cada um pode ser desligado em Configurações → Privacidade.\n• O Google recebe as coordenadas de uma localização quando a busca de endereço preenche um endereço.\n• Os provedores de imagens do mapa (OpenFreeMap, OpenStreetMap e CARTO) veem qual área do mapa você está olhando. Eles não recebem nomes, anotações nem sua lista de visitas.\n• O Sentry recebe relatórios de falhas e diagnósticos, como o modelo do aparelho e o que o app estava fazendo. Ele nunca recebe capturas de tela nem o que aparece na tela.\nQuando você toca no botão de navegação, o endereço é enviado ao app de navegação que você escolher, como Google Maps ou Uber.\n• Se você ligar “Adicionar visitas à agenda”, cada revisita e estudo bíblico é adicionado à agenda escolhida, com o nome do morador e o assunto. Seu app de agenda pode sincronizá-lo com sua conta, como o Google Agenda.\n• Se você perguntar ao Gemini sobre suas visitas, o Gemini recebe os nomes e endereços que pedir e os trata segundo os termos do Google.</string>
    <string name="privacy_policy_controls_heading">Seus controles</string>
    <string name="privacy_policy_controls_body">Em Configurações → Privacidade você pode desligar os relatórios de falhas, a busca de endereço e o mapa online, e apagar todos os dados deste celular a qualquer momento. Os eventos da agenda são controlados por “Adicionar visitas à agenda”, em Configurações → Agenda.</string>
    <string name="privacy_policy_people_heading">Pessoas que você visita</string>
    <string name="privacy_policy_people_body">O app guarda informações sobre outras pessoas. Registre só o que você precisa para as visitas e apague moradores e anotações que não forem mais necessários.</string>
    <string name="privacy_policy_rights_heading">Seus direitos</string>
    <string name="privacy_policy_rights_body">Pela Lei Geral de Proteção de Dados (LGPD), você pode acessar, corrigir e apagar seus dados. Tudo o que o app guarda está no seu celular, onde você mesmo pode alterar ou apagar. Para perguntar sobre relatórios de falhas já enviados, escreva para %1$s.</string>
    <string name="privacy_policy_changes_heading">Mudanças nesta política</string>
    <string name="privacy_policy_changes_body">Se esta política mudar, o app mostra a nova versão aqui, com uma nova data.</string>
```

- [ ] **Step 3: Spanish (`values-b+es+419/strings.xml`)**

```xml
    <!-- Privacy -->
    <string name="settings_section_privacy">Privacidad</string>
    <string name="privacy_crash_reporting_title">Informes de fallos</string>
    <string name="privacy_crash_reporting_subtitle">Enviar informes de fallos y diagnósticos para ayudar a corregir problemas.</string>
    <string name="privacy_address_lookup_title">Búsqueda de dirección</string>
    <string name="privacy_address_lookup_subtitle">Usar Google para completar la dirección a partir de una ubicación.</string>
    <string name="privacy_online_map_title">Mapa en línea</string>
    <string name="privacy_online_map_subtitle">Cargar las imágenes del mapa desde servidores en línea.</string>
    <string name="privacy_policy_title">Política de privacidad</string>
    <string name="delete_all_data">Borrar todos los datos</string>
    <string name="delete_all_data_title">¿Borrar todos los datos?</string>
    <string name="delete_all_data_message">Esto borra de este teléfono:\n• Visitas: %1$d\n• Residentes: %2$d\n• Conversaciones: %3$d\n\nNo se puede deshacer. Las copias de seguridad que creaste y los informes de fallos ya enviados no se ven afectados.</string>
    <string name="delete_all_data_confirm">Borrar</string>
    <string name="delete_all_data_success">Se borraron todos los datos</string>
    <string name="delete_all_data_failure">No se pudieron borrar los datos. No se eliminó nada.</string>
    <string name="address_lookup_disabled_message">Ubicación guardada. La búsqueda de dirección está desactivada, así que escribe la dirección.</string>
    <string name="privacy_notice_title">Tus datos se quedan en tu teléfono</string>
    <string name="privacy_notice_point_storage">Las visitas, los residentes y las notas se guardan solo en este teléfono.</string>
    <string name="privacy_notice_point_services">Los informes de fallos, la búsqueda de dirección y las imágenes del mapa usan servicios en línea. Todos vienen activados.</string>
    <string name="privacy_notice_point_controls">Puedes desactivar cada uno en Configuración → Privacidad.</string>
    <string name="privacy_notice_got_it">Entendido</string>
    <string name="privacy_notice_open_settings">Configuración de privacidad</string>
    <string name="privacy_notice_read_policy">Leer la política de privacidad</string>
    <string name="privacy_policy_last_updated">Última actualización: 3 de diciembre de 2026</string>
    <string name="privacy_policy_who_heading">Quiénes somos</string>
    <string name="privacy_policy_who_body">Visitas es publicada por MSMOBILE. Para cualquier pregunta o solicitud sobre privacidad, escribe a %1$s.</string>
    <string name="privacy_policy_stays_heading">Lo que se queda en tu teléfono</string>
    <string name="privacy_policy_stays_body">Las visitas, los residentes, las conversaciones, las notas y las ubicaciones guardadas se almacenan solo en la app, en este teléfono. No tenemos servidor y nunca los recibimos. Las copias de seguridad son archivos cifrados que tú mismo creas y compartes.</string>
    <string name="privacy_policy_location_heading">Ubicación</string>
    <string name="privacy_policy_location_body">Visitas usa tu ubicación precisa solo mientras la app está abierta: para guardar dónde ocurre una visita, para mostrar las visitas cercanas y para trazar tu ruta en el mapa. Nunca usa tu ubicación en segundo plano.</string>
    <string name="privacy_policy_leaves_heading">Lo que sale de tu teléfono</string>
    <string name="privacy_policy_leaves_body">Algunas funciones usan servicios en línea. Cada una se puede desactivar en Configuración → Privacidad.\n• Google recibe las coordenadas de una ubicación cuando la búsqueda de dirección completa una dirección.\n• Los proveedores de imágenes del mapa (OpenFreeMap, OpenStreetMap y CARTO) ven qué zona del mapa estás mirando. No reciben nombres, notas ni tu lista de visitas.\n• Sentry recibe informes de fallos y diagnósticos, como el modelo del dispositivo y lo que la app estaba haciendo. Nunca recibe capturas de pantalla ni lo que se muestra en pantalla.\nCuando tocas el botón de navegación, la dirección se envía a la app de navegación que elijas, como Google Maps o Uber.\n• Si activas “Agregar visitas al calendario”, cada revisita y estudio bíblico se agrega al calendario que elijas, con el nombre del residente y el tema. Tu app de calendario puede sincronizarlo con tu cuenta, como Google Calendar.\n• Si le preguntas a Gemini sobre tus visitas, Gemini recibe los nombres y direcciones que pida y los trata según los términos de Google.</string>
    <string name="privacy_policy_controls_heading">Tus controles</string>
    <string name="privacy_policy_controls_body">En Configuración → Privacidad puedes desactivar los informes de fallos, la búsqueda de dirección y el mapa en línea, y borrar todos los datos de este teléfono en cualquier momento. Los eventos del calendario se controlan con “Agregar visitas al calendario”, en Configuración → Calendario.</string>
    <string name="privacy_policy_people_heading">Personas que visitas</string>
    <string name="privacy_policy_people_body">La app guarda información sobre otras personas. Registra solo lo que necesitas para tus visitas y borra los residentes y las notas que ya no necesites.</string>
    <string name="privacy_policy_rights_heading">Tus derechos</string>
    <string name="privacy_policy_rights_body">Según la Ley General de Protección de Datos de Brasil (LGPD), puedes acceder a tus datos, corregirlos y borrarlos. Todo lo que guarda la app está en tu teléfono, donde puedes cambiarlo o borrarlo tú mismo. Para preguntar sobre informes de fallos ya enviados, escribe a %1$s.</string>
    <string name="privacy_policy_changes_heading">Cambios en esta política</string>
    <string name="privacy_policy_changes_body">Si esta política cambia, la app muestra aquí la nueva versión con una nueva fecha.</string>
```

The quoted setting names in `privacy_policy_leaves_body` / `privacy_policy_controls_body` match the existing `settings_add_visits_to_calendar` and `settings_section_calendar` strings in each locale; keep them in sync if those labels change.

- [ ] **Step 4: Verify resources compile**

Run: `./gradlew :app:processDebugResources`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/res/values/strings.xml app/src/main/res/values-pt-rBR/strings.xml app/src/main/res/values-b+es+419/strings.xml
git commit -m "Add privacy strings in English, Portuguese and Spanish"
```

---

### Task 4: Crash reporting follows the switch

**Files:**
- Create: `app/src/main/java/com/msmobile/visitas/privacy/SentryController.kt`
- Create: `app/src/main/java/com/msmobile/visitas/privacy/CrashReportingManager.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/VisitasApp.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/di/ApplicationModule.kt`
- Test: `app/src/test/java/com/msmobile/visitas/privacy/CrashReportingManagerTest.kt`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class CrashReportingManagerTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `starts Sentry when crash reporting is on`() = runTest {
        val controller = RecordingSentryController()
        createCrashReporting(MutableStateFlow(settings(crashReportingManager = true)), controller, backgroundScope)
            .start()
        runCurrent()

        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun `stops Sentry when the switch is turned off and starts it again when turned on`() = runTest {
        val controller = RecordingSentryController()
        val flow = MutableStateFlow(settings(crashReportingManager = true))
        createCrashReporting(flow, controller, backgroundScope).start()
        runCurrent()

        // StateFlow conflates: let the collector see each value before setting the next.
        flow.value = settings(crashReportingManager = false)
        runCurrent()
        flow.value = settings(crashReportingManager = true)
        runCurrent()

        assertEquals(listOf("start", "stop", "start"), controller.calls)
    }

    @Test
    fun `ignores changes to other privacy settings`() = runTest {
        val controller = RecordingSentryController()
        val flow = MutableStateFlow(settings(crashReportingManager = true))
        createCrashReporting(flow, controller, backgroundScope).start()
        runCurrent()

        flow.value = settings(crashReportingManager = true).copy(onlineMapEnabled = false)
        runCurrent()

        assertEquals(listOf("start"), controller.calls)
    }

    private fun createCrashReporting(
        settings: MutableStateFlow<PrivacySettings>,
        controller: SentryController,
        scope: CoroutineScope
    ): CrashReportingManager {
        val privacyPreferences = mock<PrivacyPreferences> {
            on { this.settings } doReturn settings
        }
        val dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher, main = mainDispatcherRule.dispatcher)
        return CrashReportingManager(privacyPreferences, controller, dispatchers, scope)
    }

    private fun settings(crashReportingManager: Boolean) = PrivacySettings(
        crashReportingEnabled = crashReportingManager,
        addressLookupEnabled = true,
        onlineMapEnabled = true,
        hasSeenPrivacyNotice = true
    )

    private class RecordingSentryController : SentryController {
        val calls = mutableListOf<String>()
        override fun start() { calls += "start" }
        override fun stop() { calls += "stop" }
    }
}
```

`backgroundScope` runs on the test scheduler, so each `runCurrent()` lets the collector process what was emitted.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.privacy.CrashReportingManagerTest"`
Expected: compilation FAIL — `SentryController`, `CrashReportingManager` unresolved.

- [ ] **Step 3: Create `SentryController.kt`**

The options are moved unchanged from `VisitasApp.initSentry`.

```kotlin
package com.msmobile.visitas.privacy

import android.content.Context
import com.msmobile.visitas.BuildConfig
import io.sentry.Sentry
import io.sentry.android.core.SentryAndroid

/** Starts and stops the Sentry SDK. An interface so [CrashReportingManager] can be tested without it. */
interface SentryController {
    fun start()
    fun stop()
}

class AndroidSentryController(private val context: Context) : SentryController {
    override fun start() {
        val dsn = BuildConfig.SENTRY_DSN
        if (dsn.isBlank() || Sentry.isEnabled()) return

        SentryAndroid.init(context) { options ->
            options.dsn = dsn
            options.environment = BuildConfig.BUILD_TYPE
            options.tracesSampleRate = if (BuildConfig.DEBUG) 1.0 else 0.2
            options.profileSessionSampleRate = if (BuildConfig.DEBUG) 1.0 else 0.1
            // Householder names, addresses, notes and the visits map are on screen most of the time.
            // Nothing that captures the screen may be sent, so they never leave the device.
            options.sessionReplay.sessionSampleRate = 0.0
            options.sessionReplay.onErrorSampleRate = 0.0
            options.isAttachScreenshot = false
            options.isAttachViewHierarchy = false
            options.logs.isEnabled = true
            options.isDebug = BuildConfig.DEBUG
        }
    }

    override fun stop() {
        if (Sentry.isEnabled()) Sentry.close()
    }
}
```

- [ ] **Step 4: Create `CrashReportingManager.kt`**

```kotlin
package com.msmobile.visitas.privacy

import com.msmobile.visitas.di.ApplicationScope
import com.msmobile.visitas.util.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps Sentry running only while the user allows crash reporting. Sentry starts after the
 * preference is first read, so a crash in that first moment of startup is not reported.
 */
@Singleton
class CrashReportingManager @Inject constructor(
    private val privacyPreferences: PrivacyPreferences,
    private val sentryController: SentryController,
    private val dispatchers: DispatcherProvider,
    @ApplicationScope private val scope: CoroutineScope
) {
    fun start(): Job {
        return privacyPreferences.settings
            .map { it.crashReportingEnabled }
            .distinctUntilChanged()
            .onEach { enabled ->
                withContext(dispatchers.main) {
                    if (enabled) sentryController.start() else sentryController.stop()
                }
            }
            .launchIn(scope)
    }
}
```

- [ ] **Step 5: Provide `SentryController` in `ApplicationModule.kt`**

Add next to the other providers:

```kotlin
    @Provides
    @Singleton
    fun sentryController(@ApplicationContext context: Context): SentryController {
        return AndroidSentryController(context)
    }
```

with imports `com.msmobile.visitas.privacy.AndroidSentryController` and `com.msmobile.visitas.privacy.SentryController`.

- [ ] **Step 6: Use it in `VisitasApp.kt`**

Replace the file body with:

```kotlin
@HiltAndroidApp
class VisitasApp : Application(), AppFunctionConfiguration.Provider {

    @Inject lateinit var visitAppFunctions: VisitAppFunctions

    @Inject lateinit var householderLocalityBackfill: HouseholderLocalityBackfill

    @Inject lateinit var crashReportingManager: CrashReportingManager

    override val appFunctionConfiguration: AppFunctionConfiguration
        get() = AppFunctionConfiguration.Builder()
            .addEnclosingClassFactory(VisitAppFunctions::class.java) { visitAppFunctions }
            .build()

    override fun onCreate() {
        super.onCreate()
        crashReportingManager.start()
        householderLocalityBackfill.start()
    }
}
```

Imports: remove `io.sentry.android.core.SentryAndroid`; add `com.msmobile.visitas.privacy.CrashReportingManager`.

- [ ] **Step 7: Run tests and build**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.privacy.CrashReportingManagerTest" assembleDebug`
Expected: PASS (3 tests), BUILD SUCCESSFUL.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/privacy/SentryController.kt app/src/main/java/com/msmobile/visitas/privacy/CrashReportingManager.kt app/src/main/java/com/msmobile/visitas/VisitasApp.kt app/src/main/java/com/msmobile/visitas/di/ApplicationModule.kt app/src/test/java/com/msmobile/visitas/privacy/CrashReportingManagerTest.kt
git commit -m "Start Sentry only while crash reporting is allowed"
```

---

### Task 5: Privacy switches in `SettingsDetailViewModel`

**Files:**
- Modify: `app/src/main/java/com/msmobile/visitas/settings/SettingsDetailViewModel.kt`
- Modify: `app/src/test/java/com/msmobile/visitas/settings/SettingsDetailViewModelTest.kt`

- [ ] **Step 1: Extend the test factory**

In `SettingsDetailViewModelTest.createViewModel`, add parameters

```kotlin
        savedPrivacySettings: PrivacySettings = PrivacySettings(
            crashReportingEnabled = true,
            addressLookupEnabled = true,
            onlineMapEnabled = true,
            hasSeenPrivacyNotice = true
        ),
        privacyPreferencesRef: MockReferenceHolder<PrivacyPreferences>? = null,
```

create the mock before `return`:

```kotlin
        val privacyPreferences = mock<PrivacyPreferences> {
            onBlocking { get() } doReturn savedPrivacySettings
        }
        privacyPreferencesRef?.value = privacyPreferences
```

and pass `privacyPreferences = privacyPreferences` to the constructor. Imports: `com.msmobile.visitas.privacy.PrivacyPreferences`, `com.msmobile.visitas.privacy.PrivacySettings`.

- [ ] **Step 2: Write the failing tests**

Add to `SettingsDetailViewModelTest`:

```kotlin
    @Test
    fun `ViewCreated loads the privacy switches`() {
        // Arrange
        val viewModel = createViewModel(
            savedPrivacySettings = PrivacySettings(
                crashReportingEnabled = false,
                addressLookupEnabled = true,
                onlineMapEnabled = false,
                hasSeenPrivacyNotice = true
            )
        )

        // Act
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.ViewCreated)

        // Assert
        val state = viewModel.uiState.value
        assertFalse(state.crashReportingEnabled)
        assertTrue(state.addressLookupEnabled)
        assertFalse(state.onlineMapEnabled)
    }

    @Test
    fun `CrashReportingToggled saves the choice and updates the state`() {
        // Arrange
        val privacyRef = MockReferenceHolder<PrivacyPreferences>()
        val viewModel = createViewModel(privacyPreferencesRef = privacyRef)

        // Act
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.CrashReportingToggled(enabled = false))

        // Assert
        verifyBlocking(requireNotNull(privacyRef.value)) { setCrashReportingEnabled(false) }
        assertFalse(viewModel.uiState.value.crashReportingEnabled)
    }

    @Test
    fun `AddressLookupToggled saves the choice and updates the state`() {
        // Arrange
        val privacyRef = MockReferenceHolder<PrivacyPreferences>()
        val viewModel = createViewModel(privacyPreferencesRef = privacyRef)

        // Act
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.AddressLookupToggled(enabled = false))

        // Assert
        verifyBlocking(requireNotNull(privacyRef.value)) { setAddressLookupEnabled(false) }
        assertFalse(viewModel.uiState.value.addressLookupEnabled)
    }

    @Test
    fun `OnlineMapToggled saves the choice and updates the state`() {
        // Arrange
        val privacyRef = MockReferenceHolder<PrivacyPreferences>()
        val viewModel = createViewModel(privacyPreferencesRef = privacyRef)

        // Act
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.OnlineMapToggled(enabled = false))

        // Assert
        verifyBlocking(requireNotNull(privacyRef.value)) { setOnlineMapEnabled(false) }
        assertFalse(viewModel.uiState.value.onlineMapEnabled)
    }
```

Add `assertFalse`/`assertTrue`/`verifyBlocking` imports if the file lacks them.

- [ ] **Step 3: Run tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.settings.SettingsDetailViewModelTest"`
Expected: compilation FAIL — unknown constructor parameter and events.

- [ ] **Step 4: Implement in `SettingsDetailViewModel`**

1. Constructor: add `private val privacyPreferences: PrivacyPreferences` (import `com.msmobile.visitas.privacy.PrivacyPreferences`).
2. `onEvent` — add branches:

```kotlin
            is UiEvent.CrashReportingToggled -> crashReportingToggled(event.enabled)
            is UiEvent.AddressLookupToggled -> addressLookupToggled(event.enabled)
            is UiEvent.OnlineMapToggled -> onlineMapToggled(event.enabled)
```

3. In `viewCreated()`, inside the `launch`, after `val preference = preferenceRepository.get()`:

```kotlin
            val privacy = privacyPreferences.get()
```

and add to the `copy(...)`:

```kotlin
                    crashReportingEnabled = privacy.crashReportingEnabled,
                    addressLookupEnabled = privacy.addressLookupEnabled,
                    onlineMapEnabled = privacy.onlineMapEnabled,
```

4. Handlers (place after `mapEngineSelected`):

```kotlin
    private fun crashReportingToggled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) { privacyPreferences.setCrashReportingEnabled(enabled) }
        _uiState.update { it.copy(crashReportingEnabled = enabled) }
    }

    private fun addressLookupToggled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) { privacyPreferences.setAddressLookupEnabled(enabled) }
        _uiState.update { it.copy(addressLookupEnabled = enabled) }
    }

    private fun onlineMapToggled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) { privacyPreferences.setOnlineMapEnabled(enabled) }
        _uiState.update { it.copy(onlineMapEnabled = enabled) }
    }
```

5. `UiEvent` — add:

```kotlin
        data class CrashReportingToggled(val enabled: Boolean) : UiEvent()
        data class AddressLookupToggled(val enabled: Boolean) : UiEvent()
        data class OnlineMapToggled(val enabled: Boolean) : UiEvent()
```

6. `UiState` — add (after `versionName`):

```kotlin
        val crashReportingEnabled: Boolean = true,
        val addressLookupEnabled: Boolean = true,
        val onlineMapEnabled: Boolean = true,
```

- [ ] **Step 5: Run tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.settings.SettingsDetailViewModelTest"`
Expected: PASS (all, including 4 new).

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/settings/SettingsDetailViewModel.kt app/src/test/java/com/msmobile/visitas/settings/SettingsDetailViewModelTest.kt
git commit -m "Add privacy switches to the settings ViewModel"
```

---

### Task 6: Address lookup off in visit detail

**Files:**
- Modify: `app/src/main/java/com/msmobile/visitas/util/AddressProvider.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/visit/VisitDetailViewModel.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/visit/VisitDetailScreen.kt`
- Modify: `app/src/test/java/com/msmobile/visitas/visit/VisitDetailViewModelTest.kt`

- [ ] **Step 1: Extend the test factory**

In `VisitDetailViewModelTest.createViewModel` add parameters:

```kotlin
        addressLookupEnabled: Boolean = true,
        currentLatLong: LatLong? = null,
        addressProviderRef: MockReferenceHolder<AddressProvider>? = null,
```

Extend the `addressProvider` mock and add a privacy mock:

```kotlin
        val addressProvider = mock<AddressProvider> {
            onBlocking { getAddressFromLatLong(any(), any()) } doReturn addressFromLatLong
            onBlocking { getCurrentLatLong() } doReturn currentLatLong
        }
        addressProviderRef?.value = addressProvider
        val privacyPreferences = mock<PrivacyPreferences> {
            onBlocking { get() } doReturn PrivacySettings(
                crashReportingEnabled = true,
                addressLookupEnabled = addressLookupEnabled,
                onlineMapEnabled = true,
                hasSeenPrivacyNotice = true
            )
        }
```

Pass `privacyPreferences = privacyPreferences` to `VisitDetailViewModel(...)`. Imports: `com.msmobile.visitas.privacy.PrivacyPreferences`, `com.msmobile.visitas.privacy.PrivacySettings`, `com.msmobile.visitas.util.LatLong`.

If the factory's `permissionChecker` mock does not already grant location by default, add a `hasLocationPermission: Boolean = true` parameter wired to `on { hasPermissions(any(), any()) } doReturn hasLocationPermission`.

- [ ] **Step 2: Write the failing tests**

```kotlin
    @Test
    fun `LoadAddressClicked with address lookup off stores the coordinates without geocoding`() {
        // Arrange
        val addressRef = MockReferenceHolder<AddressProvider>()
        val viewModel = createViewModel(
            addressLookupEnabled = false,
            currentLatLong = LatLong(latitude = -28.66, longitude = -49.42),
            addressProviderRef = addressRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = null))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LoadAddressClicked)

        // Assert
        val state = viewModel.uiState.value
        assertEquals(-28.66, state.householder.editable.addressLatitude)
        assertEquals(-49.42, state.householder.editable.addressLongitude)
        assertFalse(state.householder.isLoadingAddress)
        assertEquals(VisitDetailViewModel.UiEventState.AddressLookupDisabled, state.eventState)
        verifyBlocking(requireNotNull(addressRef.value), never()) { getAddressListFromCurrentLocation() }
    }

    @Test
    fun `LookUpAddressFromLatLongClicked with address lookup off keeps the coordinates and skips Google`() {
        // Arrange
        val addressRef = MockReferenceHolder<AddressProvider>()
        val viewModel = createViewModel(
            addressLookupEnabled = false,
            useRealLatLongParser = true,
            addressProviderRef = addressRef
        )
        viewModel.onEvent(VisitDetailViewModel.UiEvent.ViewCreated(householderId = null))
        viewModel.onEvent(VisitDetailViewModel.UiEvent.HouseholderAddressChanged("-28.66, -49.42"))

        // Act
        viewModel.onEvent(VisitDetailViewModel.UiEvent.LookUpAddressFromLatLongClicked)

        // Assert
        val state = viewModel.uiState.value
        assertEquals(-28.66, state.householder.editable.addressLatitude)
        assertFalse(state.householder.isLoadingAddress)
        assertEquals(VisitDetailViewModel.UiEventState.AddressLookupDisabled, state.eventState)
        verifyBlocking(requireNotNull(addressRef.value), never()) { getAddressFromLatLong(any(), any()) }
    }
```

Match the `ViewCreated` / `HouseholderAddressChanged` event signatures to the ones already used elsewhere in this test file (search for `UiEvent.ViewCreated(` and `HouseholderAddressChanged(`); adjust argument names if they differ.

- [ ] **Step 3: Run tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.visit.VisitDetailViewModelTest"`
Expected: compilation FAIL — `getCurrentLatLong`, `privacyPreferences`, `AddressLookupDisabled` unresolved.

- [ ] **Step 4: Add `getCurrentLatLong()` to `AddressProvider`**

After `getAddressFromLatLong`:

```kotlin
    /** The device's current position, without asking a geocoder for its address. */
    suspend fun getCurrentLatLong(): LatLong? {
        val location = getCurrentLocationWithRetry() ?: return null
        return LatLong(latitude = location.latitude, longitude = location.longitude)
    }
```

(`LatLong` is in the same package.)

- [ ] **Step 5: Gate the lookups in `VisitDetailViewModel`**

1. Constructor: add `private val privacyPreferences: PrivacyPreferences` (import `com.msmobile.visitas.privacy.PrivacyPreferences`).
2. In `lookUpAddressFromLatLongClicked()`, at the start of the `viewModelScope.launch(dispatchers.io) {` block, before `val addressInfo = ...`:

```kotlin
            if (!privacyPreferences.get().addressLookupEnabled) {
                newState {
                    copy(
                        householder = householder.copy(isLoadingAddress = false),
                        eventState = UiEventState.AddressLookupDisabled
                    )
                }
                return@launch
            }
```

3. In `loadAddress()`, at the start of its `viewModelScope.launch(dispatchers.io) {` block, before `val addressList = ...`:

```kotlin
            if (!privacyPreferences.get().addressLookupEnabled) {
                val latLong = addressProvider.getCurrentLatLong()
                newState {
                    if (latLong == null) {
                        copy(
                            householder = householder.copy(isLoadingAddress = false),
                            eventState = UiEventState.NoAddressFound
                        )
                    } else {
                        copy(
                            householder = householder.copy(
                                editable = householder.editable.copy(
                                    addressLatitude = latLong.latitude,
                                    addressLongitude = latLong.longitude,
                                    neighborhood = null,
                                    city = null
                                ),
                                isLoadingAddress = false
                            ),
                            eventState = UiEventState.AddressLookupDisabled
                        )
                    }
                }
                return@launch
            }
```

4. `UiEventState` — add `data object AddressLookupDisabled : UiEventState()` after `NoAddressFound`.

- [ ] **Step 6: Show the message in `VisitDetailScreen.kt`**

Generalise the snackbar: rename `NoAddressFoundSnackbar` to `AddressMessageSnackbar` and give it a `message: String` parameter used in place of `stringResource(R.string.houlseholder_no_address_found)`. Update the existing call and add a branch next to it:

```kotlin
        is VisitDetailViewModel.UiEventState.NoAddressFound -> {
            AddressMessageSnackbar(
                modifier = Modifier.snackbarPadding(),
                message = stringResource(R.string.houlseholder_no_address_found),
                onSnackbarDismissed = {
                    onEvent(VisitDetailViewModel.UiEvent.SnackbarDismissed)
                }
            )
        }

        is VisitDetailViewModel.UiEventState.AddressLookupDisabled -> {
            AddressMessageSnackbar(
                modifier = Modifier.snackbarPadding(),
                message = stringResource(R.string.address_lookup_disabled_message),
                onSnackbarDismissed = {
                    onEvent(VisitDetailViewModel.UiEvent.SnackbarDismissed)
                }
            )
        }
```

If any other `when (eventState)` in the file is exhaustive, add `VisitDetailViewModel.UiEventState.AddressLookupDisabled` to its "do nothing" branch (the compiler lists them).

- [ ] **Step 7: Preview variant (appended at the end of the provider)**

In `app/src/main/java/com/msmobile/visitas/visit/VisitDetailPreviewConfigProvider.kt`, append after the last config ("Add visit to calendar message"):

```kotlin
        VisitDetailPreviewConfig(
            configName = "Address Lookup Disabled Snackbar",
            mainActivityUiState = previewMainActivityUiState,
            householderId = UUID.randomUUID(),
            uiState = previewVisitDetailUiState.copy(
                visitList = listOf(previewFirstVisitUiState),
                eventState = VisitDetailViewModel.UiEventState.AddressLookupDisabled
            ),
            isDarkMode = false
        ),
```

- [ ] **Step 8: Run tests, build and record the new reference**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.visit.VisitDetailViewModelTest" assembleDebug :app:updateDebugScreenshotTest`
Expected: PASS, BUILD SUCCESSFUL; `git status` shows only new PNGs for "Address Lookup Disabled Snackbar" under `app/src/screenshotTestDebug/reference/`. The "No Address Found Snackbar" reference must be unchanged (the snackbar was only renamed).

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/util/AddressProvider.kt app/src/main/java/com/msmobile/visitas/visit app/src/test/java/com/msmobile/visitas/visit/VisitDetailViewModelTest.kt app/src/screenshotTestDebug/reference
git commit -m "Skip Google address lookup when the user turned it off"
```

---

### Task 7: Locality backfill skips while lookup is off

**Files:**
- Modify: `app/src/main/java/com/msmobile/visitas/householder/HouseholderLocalityBackfill.kt`
- Modify: `app/src/test/java/com/msmobile/visitas/householder/HouseholderLocalityBackfillTest.kt`

- [ ] **Step 1: Extend the factory**

In `createBackfill(...)` add `addressLookupEnabled: Boolean = true,` and:

```kotlin
        val privacyPreferences = mock<PrivacyPreferences> {
            onBlocking { get() } doReturn PrivacySettings(
                crashReportingEnabled = true,
                addressLookupEnabled = addressLookupEnabled,
                onlineMapEnabled = true,
                hasSeenPrivacyNotice = true
            )
        }
```

Pass `privacyPreferences = privacyPreferences` to `HouseholderLocalityBackfill(...)`.

- [ ] **Step 2: Write the failing test**

Copy the scope setup used by the neighbouring tests in this file (they pass a `TestScope`/`backgroundScope` as `scope` and `join()` the returned job):

```kotlin
    @Test
    fun `does nothing and leaves the flag unset while address lookup is off`() = runTest {
        // Arrange
        val addressRef = MockReferenceHolder<AddressProvider>()
        val flagRef = MockReferenceHolder<LocalityBackfillFlag>()
        val backfill = createBackfill(
            scope = this,
            addressLookupEnabled = false,
            householders = listOf(householder(latitude = -28.66)),
            lookups = mapOf(-28.66 to LocalityLookup.Found(neighborhood = "Rio Maina", city = "Criciúma")),
            addressProviderRef = addressRef,
            flagRef = flagRef
        )

        // Act
        backfill.start().join()

        // Assert
        verifyBlocking(requireNotNull(addressRef.value), never()) { lookupLocality(any(), any()) }
        verify(requireNotNull(flagRef.value), never()).markDone()
    }
```

If `LocalityLookup.Found` takes different parameter names, use the ones in `AddressProvider.LocalityLookup`.

- [ ] **Step 3: Run to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.householder.HouseholderLocalityBackfillTest"`
Expected: compilation FAIL — unknown parameter `privacyPreferences`.

- [ ] **Step 4: Implement**

Constructor: add `private val privacyPreferences: PrivacyPreferences,` (import `com.msmobile.visitas.privacy.PrivacyPreferences`). In `backfill()`, right after `if (backfillFlag.isDone()) return`:

```kotlin
            // Not marked done: turning address lookup back on lets the next launch fill them in.
            if (!privacyPreferences.get().addressLookupEnabled) return
```

- [ ] **Step 5: Run to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.householder.HouseholderLocalityBackfillTest"`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/householder/HouseholderLocalityBackfill.kt app/src/test/java/com/msmobile/visitas/householder/HouseholderLocalityBackfillTest.kt
git commit -m "Pause the locality backfill while address lookup is off"
```

---

### Task 8: Online map off in the visit list

**Files:**
- Modify: `app/src/main/java/com/msmobile/visitas/visit/VisitListViewModel.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/visit/VisitListScreen.kt`
- Modify: `app/src/test/java/com/msmobile/visitas/visit/VisitListViewModelTest.kt`

- [ ] **Step 1: Extend the factory**

In `VisitListViewModelTest.createViewModel` add `onlineMapEnabled: Boolean = true,` and:

```kotlin
        val privacyPreferences = mock<PrivacyPreferences> {
            on { settings } doReturn MutableStateFlow(
                PrivacySettings(
                    crashReportingEnabled = true,
                    addressLookupEnabled = true,
                    onlineMapEnabled = onlineMapEnabled,
                    hasSeenPrivacyNotice = true
                )
            )
        }
```

Pass `privacyPreferences = privacyPreferences` to `VisitListViewModel(...)`.

- [ ] **Step 2: Write the failing tests**

```kotlin
    @Test
    fun `online map off is reflected in the state`() {
        // Arrange
        val viewModel = createViewModel(onlineMapEnabled = false)

        // Assert
        assertFalse(viewModel.uiState.value.isOnlineMapEnabled)
    }

    @Test
    fun `VisitMapSheetClicked does not open the map while the online map is off`() {
        // Arrange
        val viewModel = createViewModel(
            hasLocationPermission = true,
            userLocation = USER_LOCATION,
            onlineMapEnabled = false
        )
        viewModel.onEvent(VisitListViewModel.UiEvent.ViewCreated)

        // Act
        viewModel.onEvent(VisitListViewModel.UiEvent.VisitMapSheetClicked)

        // Assert
        assertFalse(viewModel.uiState.value.showVisitMapSheet)
    }
```

- [ ] **Step 3: Run to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.visit.VisitListViewModelTest"`
Expected: compilation FAIL.

- [ ] **Step 4: Implement in `VisitListViewModel`**

1. Constructor: add `private val privacyPreferences: PrivacyPreferences,` (import `com.msmobile.visitas.privacy.PrivacyPreferences`).
2. At the end of the existing `init { ... }` block:

```kotlin
        privacyPreferences.settings
            .map { it.onlineMapEnabled }
            .distinctUntilChanged()
            .onEach { enabled ->
                newState {
                    copy(
                        isOnlineMapEnabled = enabled,
                        showVisitMapSheet = showVisitMapSheet && enabled
                    )
                }
            }
            .flowOn(dispatchers.io)
            .launchIn(viewModelScope)
```

3. First line of `handleVisitMapSheetClicked()`:

```kotlin
        if (!_uiState.value.isOnlineMapEnabled) return
```

4. `UiState`: add `val isOnlineMapEnabled: Boolean = true` after `isTrackingLocation`.

- [ ] **Step 5: Hide the action in `VisitListScreen.kt`**

In `visitListTopBarActions(...)`, build the map action only when enabled:

```kotlin
    return listOfNotNull(
        TopBarAction(
            contentDescription = stringResource(R.string.show_visits_map_content_description),
            icon = Icons.Rounded.Map,
            onClick = onMapClick
        ).takeIf { visitListUiState.isOnlineMapEnabled },
        TopBarAction(
            // … unchanged summary action …
        ),
    )
```

(Change `listOf(` to `listOfNotNull(` and add `.takeIf { … }` to the first element; leave the rest unchanged.)

Then key the chrome on it so it updates: change `DisposableEffect(Unit) {` in `VisitListScreen` to `DisposableEffect(visitListUiState.isOnlineMapEnabled) {`.

- [ ] **Step 6: Preview variant (appended at the end of the provider)**

`VisitListScreenPreview` builds its top bar with `visitListTopBarActions(...)`, so the hidden map button shows in the screenshot. In `app/src/main/java/com/msmobile/visitas/visit/VisitListPreviewConfigProvider.kt`, append after the last config ("Pending visit menu expanded"):

```kotlin
        VisitListPreviewConfig(
            configName = "Online map off",
            mainActivityUiState = previewMainActivityUiState,
            summaryUiState = previewSummaryUiState,
            // No map button in the top bar.
            visitListUiState = previewVisitListUiState.copy(isOnlineMapEnabled = false)
        ),
```

(Add the comma after the previous last entry.)

- [ ] **Step 7: Run tests, build and record the new reference**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.visit.VisitListViewModelTest" assembleDebug :app:updateDebugScreenshotTest`
Expected: PASS, BUILD SUCCESSFUL; `git status` shows only new PNGs for "Online map off".

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/visit app/src/test/java/com/msmobile/visitas/visit/VisitListViewModelTest.kt app/src/screenshotTestDebug/reference
git commit -m "Hide the visits map while the online map is off"
```

---

### Task 9: Privacy policy screen

A static, stateless screen, so it has no ViewModel.

**Files:**
- Modify: `app/src/main/java/com/msmobile/visitas/navigation/AppDestination.kt`
- Create: `app/src/main/java/com/msmobile/visitas/privacy/PrivacyPolicyScreen.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/AppScaffold.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/Main.kt`
- Create: `app/src/screenshotTest/kotlin/com/msmobile/visitas/privacy/PrivacyPolicyScreenshotTest.kt`

- [ ] **Step 1: Add the key**

In `AppDestination.kt`, after `Settings`:

```kotlin
    @Serializable
    data object PrivacyPolicy : AppDestination
```

- [ ] **Step 2: Create the screen**

```kotlin
package com.msmobile.visitas.privacy

import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.msmobile.visitas.AppScaffold
import com.msmobile.visitas.MainActivityViewModel
import com.msmobile.visitas.R
import com.msmobile.visitas.navigation.AppDestination
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.util.IntentState
import com.msmobile.visitas.util.borderPadding
import com.msmobile.visitas.util.cardInnerPadding
import com.msmobile.visitas.util.scaffold.AppScaffoldState
import com.msmobile.visitas.util.scaffold.topNavigationActions

private data class PolicySection(@StringRes val heading: Int, @StringRes val body: Int)

private val POLICY_SECTIONS = listOf(
    PolicySection(R.string.privacy_policy_who_heading, R.string.privacy_policy_who_body),
    PolicySection(R.string.privacy_policy_stays_heading, R.string.privacy_policy_stays_body),
    PolicySection(R.string.privacy_policy_location_heading, R.string.privacy_policy_location_body),
    PolicySection(R.string.privacy_policy_leaves_heading, R.string.privacy_policy_leaves_body),
    PolicySection(R.string.privacy_policy_controls_heading, R.string.privacy_policy_controls_body),
    PolicySection(R.string.privacy_policy_people_heading, R.string.privacy_policy_people_body),
    PolicySection(R.string.privacy_policy_rights_heading, R.string.privacy_policy_rights_body),
    PolicySection(R.string.privacy_policy_changes_heading, R.string.privacy_policy_changes_body)
)

@Composable
fun PrivacyPolicyScreen(
    onNavigateUp: () -> Unit,
    appScaffoldState: AppScaffoldState
) {
    val topNavigationActions = topNavigationActions(onNavigateUp = onNavigateUp)
    val chromeOwner = remember { Any() }
    DisposableEffect(Unit) {
        appScaffoldState.setUiState(
            owner = chromeOwner,
            uiState = AppScaffoldState.UiState(topNavigationActions = topNavigationActions)
        )
        onDispose { appScaffoldState.clearUiState(chromeOwner) }
    }
    PrivacyPolicyContent()
}

@Composable
private fun PrivacyPolicyContent() {
    val contactEmail = stringResource(R.string.privacy_contact_email)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = borderPadding + cardInnerPadding)
    ) {
        Text(
            modifier = Modifier.padding(top = 16.dp),
            text = stringResource(R.string.privacy_policy_last_updated),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        POLICY_SECTIONS.forEach { section ->
            Text(
                modifier = Modifier
                    .padding(top = 24.dp, bottom = 8.dp)
                    .semantics { heading() },
                text = stringResource(section.heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            // Bodies without a placeholder ignore the extra argument.
            Text(
                text = stringResource(section.body, contactEmail),
                style = MaterialTheme.typography.bodyLarge
            )
        }
        Spacer(modifier = Modifier.navigationBarsPadding().height(24.dp))
    }
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun PrivacyPolicyScreenPreview() {
    VisitasTheme {
        AppScaffold(
            uiState = MainActivityViewModel.UiState(
                intentState = IntentState.None,
                eventState = MainActivityViewModel.UiEventState.Idle
            ),
            currentDestination = AppDestination.PrivacyPolicy,
            onEvent = {},
            onNavigateToTab = {},
            onNavigate = {},
            topNavigationActions = topNavigationActions(onNavigateUp = {})
        ) {
            PrivacyPolicyContent()
        }
    }
}
```

- [ ] **Step 3: Title in `AppScaffold.kt`**

In the title `when` (near line 91), add:

```kotlin
        is AppDestination.PrivacyPolicy -> stringResource(id = R.string.privacy_policy_title)
```

- [ ] **Step 4: Entry in `Main.kt`**

In `appEntryProvider`, after the `Settings` entry:

```kotlin
        entry<AppDestination.PrivacyPolicy>(metadata = detailMetadata) { key ->
            PrivacyPolicyScreen(
                onNavigateUp = onNavigateUp,
                appScaffoldState = appScaffoldStateHolder.stateFor(key)
            )
        }
```

with `import com.msmobile.visitas.privacy.PrivacyPolicyScreen`.

- [ ] **Step 5: Screenshot test**

`app/src/screenshotTest/kotlin/com/msmobile/visitas/privacy/PrivacyPolicyScreenshotTest.kt`:

```kotlin
package com.msmobile.visitas.privacy

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.msmobile.visitas.ui.theme.PreviewPhone

class PrivacyPolicyScreenshotTest {

    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun PrivacyPolicyScreenPreviewTest() {
        PrivacyPolicyScreenPreview()
    }
}
```

- [ ] **Step 6: Build and record the new reference**

Run: `./gradlew assembleDebug :app:updateDebugScreenshotTest`
Expected: BUILD SUCCESSFUL; `git status` shows only new PNGs under `app/src/screenshotTestDebug/reference/com/msmobile/visitas/privacy/`.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/navigation/AppDestination.kt app/src/main/java/com/msmobile/visitas/privacy/PrivacyPolicyScreen.kt app/src/main/java/com/msmobile/visitas/AppScaffold.kt app/src/main/java/com/msmobile/visitas/Main.kt app/src/screenshotTest/kotlin/com/msmobile/visitas/privacy app/src/screenshotTestDebug/reference
git commit -m "Add the in-app privacy policy screen"
```

---

### Task 10: Delete-all-data data layer

**Files:**
- Create: `app/src/main/java/com/msmobile/visitas/privacy/DataErasureDao.kt`
- Create: `app/src/main/java/com/msmobile/visitas/privacy/DeleteAllDataUseCase.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/VisitasDatabase.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/di/ApplicationModule.kt`
- Test: `app/src/test/java/com/msmobile/visitas/privacy/DeleteAllDataUseCaseTest.kt`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.Logger
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verifyBlocking

class DeleteAllDataUseCaseTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `counts reports visits, householders and conversations`() = runTest {
        val useCase = createUseCase(visits = 4, householders = 3, conversations = 2)

        assertEquals(DataCounts(visits = 4, householders = 3, conversations = 2), useCase.counts())
    }

    @Test
    fun `deletes every calendar event and then the data`() = runTest {
        val calendarRef = MockReferenceHolder<CalendarEventManager>()
        val daoRef = MockReferenceHolder<DataErasureDao>()
        val useCase = createUseCase(
            calendarEventIds = listOf(10L, 11L),
            calendarRef = calendarRef,
            daoRef = daoRef
        )

        val result = useCase()

        assertTrue(result.isSuccess)
        verifyBlocking(requireNotNull(calendarRef.value)) { deleteEvent(10L) }
        verifyBlocking(requireNotNull(calendarRef.value)) { deleteEvent(11L) }
        verifyBlocking(requireNotNull(daoRef.value)) { deleteAll() }
    }

    @Test
    fun `skips calendar events without calendar permission`() = runTest {
        val calendarRef = MockReferenceHolder<CalendarEventManager>()
        val useCase = createUseCase(
            calendarEventIds = listOf(10L),
            hasCalendarPermission = false,
            calendarRef = calendarRef
        )

        useCase()

        verifyBlocking(requireNotNull(calendarRef.value), never()) { deleteEvent(any()) }
    }

    @Test
    fun `returns failure when the database delete fails`() = runTest {
        val useCase = createUseCase(deleteFails = true)

        assertTrue(useCase().isFailure)
    }

    private fun createUseCase(
        visits: Int = 0,
        householders: Int = 0,
        conversations: Int = 0,
        calendarEventIds: List<Long> = emptyList(),
        hasCalendarPermission: Boolean = true,
        deleteFails: Boolean = false,
        calendarRef: MockReferenceHolder<CalendarEventManager>? = null,
        daoRef: MockReferenceHolder<DataErasureDao>? = null
    ): DeleteAllDataUseCase {
        val dao = mock<DataErasureDao> {
            onBlocking { countVisits() } doReturn visits
            onBlocking { countHouseholders() } doReturn householders
            onBlocking { countConversations() } doReturn conversations
            onBlocking { listCalendarEventIds() } doReturn calendarEventIds
            if (deleteFails) {
                onBlocking { deleteAll() } doAnswer { throw IllegalStateException("db") }
            }
        }
        val calendar = mock<CalendarEventManager> {
            on { hasCalendarPermission() } doReturn hasCalendarPermission
            onBlocking { deleteEvent(any()) } doReturn true
        }
        calendarRef?.value = calendar
        daoRef?.value = dao
        return DeleteAllDataUseCase(dao, calendar, mock<Logger>())
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.privacy.DeleteAllDataUseCaseTest"`
Expected: compilation FAIL.

- [ ] **Step 3: Create `DataErasureDao.kt`**

```kotlin
package com.msmobile.visitas.privacy

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

/** Counts and erases everything the user recorded. Settings (`preference`) are never touched. */
@Dao
abstract class DataErasureDao {
    @Query("SELECT COUNT(*) FROM visit")
    abstract suspend fun countVisits(): Int

    @Query("SELECT COUNT(*) FROM householder")
    abstract suspend fun countHouseholders(): Int

    @Query("SELECT COUNT(*) FROM conversation")
    abstract suspend fun countConversations(): Int

    @Query("SELECT calendarEventId FROM visit WHERE calendarEventId IS NOT NULL")
    abstract suspend fun listCalendarEventIds(): List<Long>

    @Query("DELETE FROM visit_snapshot")
    protected abstract suspend fun deleteVisitSnapshots()

    @Query("DELETE FROM householder_snapshot")
    protected abstract suspend fun deleteHouseholderSnapshots()

    @Query("DELETE FROM conversation_snapshot")
    protected abstract suspend fun deleteConversationSnapshots()

    @Query("DELETE FROM visit")
    protected abstract suspend fun deleteVisits()

    @Query("DELETE FROM conversation")
    protected abstract suspend fun deleteConversations()

    @Query("DELETE FROM householder")
    protected abstract suspend fun deleteHouseholders()

    /** Children before parents, in one transaction: a failure deletes nothing. */
    @Transaction
    open suspend fun deleteAll() {
        deleteVisitSnapshots()
        deleteHouseholderSnapshots()
        deleteConversationSnapshots()
        deleteVisits()
        deleteConversations()
        deleteHouseholders()
    }
}
```

- [ ] **Step 4: Create `DeleteAllDataUseCase.kt`**

```kotlin
package com.msmobile.visitas.privacy

import com.msmobile.visitas.util.CalendarEventManager
import com.msmobile.visitas.util.Logger
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

data class DataCounts(val visits: Int, val householders: Int, val conversations: Int)

class DeleteAllDataUseCase @Inject constructor(
    private val dataErasureDao: DataErasureDao,
    private val calendarEventManager: CalendarEventManager,
    private val logger: Logger
) {
    suspend fun counts(): DataCounts = DataCounts(
        visits = dataErasureDao.countVisits(),
        householders = dataErasureDao.countHouseholders(),
        conversations = dataErasureDao.countConversations()
    )

    /**
     * Removes the calendar events the app created, then every visit, householder and conversation.
     * A calendar event that cannot be removed is logged and skipped; a database failure deletes
     * nothing and is returned as a failure.
     */
    suspend operator fun invoke(): Result<Unit> {
        return try {
            if (calendarEventManager.hasCalendarPermission()) {
                dataErasureDao.listCalendarEventIds().forEach { eventId ->
                    if (!calendarEventManager.deleteEvent(eventId)) {
                        logger.error(TAG, "Calendar event was not deleted")
                    }
                }
            }
            dataErasureDao.deleteAll()
            Result.success(Unit)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            logger.error(TAG, "Failed to delete all data", error)
            Result.failure(error)
        }
    }

    private companion object {
        const val TAG = "DeleteAllDataUseCase"
    }
}
```

- [ ] **Step 5: Register the DAO**

`VisitasDatabase.kt`: add `abstract fun dataErasureDao(): DataErasureDao` after `conversationSnapshotDao()` (import `com.msmobile.visitas.privacy.DataErasureDao`). This adds no table, so the schema version stays 20.

`ApplicationModule.kt`, next to `preferenceDao`:

```kotlin
    @Provides
    @Singleton
    fun dataErasureDao(roomDatabase: VisitasDatabase): DataErasureDao {
        return roomDatabase.dataErasureDao()
    }
```

- [ ] **Step 6: Run tests and build**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.privacy.DeleteAllDataUseCaseTest" assembleDebug`
Expected: PASS (4 tests), BUILD SUCCESSFUL.

- [ ] **Step 7: Commit** (emulator running — pre-commit hook)

```bash
git add app/src/main/java/com/msmobile/visitas/privacy/DataErasureDao.kt app/src/main/java/com/msmobile/visitas/privacy/DeleteAllDataUseCase.kt app/src/main/java/com/msmobile/visitas/VisitasDatabase.kt app/src/main/java/com/msmobile/visitas/di/ApplicationModule.kt app/src/test/java/com/msmobile/visitas/privacy/DeleteAllDataUseCaseTest.kt
git commit -m "Add DeleteAllDataUseCase"
```

---

### Task 11: Delete flow in the settings ViewModel

**Files:**
- Modify: `app/src/main/java/com/msmobile/visitas/settings/SettingsDetailViewModel.kt`
- Modify: `app/src/test/java/com/msmobile/visitas/settings/SettingsDetailViewModelTest.kt`

- [ ] **Step 1: Extend the factory**

Add parameters `dataCounts: DataCounts = DataCounts(0, 0, 0)`, `deleteResult: Result<Unit> = Result.success(Unit)` and:

```kotlin
        val deleteAllData = mock<DeleteAllDataUseCase> {
            onBlocking { counts() } doReturn dataCounts
            onBlocking { invoke() } doReturn deleteResult
        }
```

Pass `deleteAllData = deleteAllData` to the constructor. Imports: `com.msmobile.visitas.privacy.DataCounts`, `com.msmobile.visitas.privacy.DeleteAllDataUseCase`.

- [ ] **Step 2: Write the failing tests**

```kotlin
    @Test
    fun `DeleteAllDataClicked asks for confirmation with the counts`() {
        // Arrange
        val viewModel = createViewModel(dataCounts = DataCounts(visits = 4, householders = 3, conversations = 2))

        // Act
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataClicked)

        // Assert
        assertEquals(
            SettingsDetailViewModel.DeleteAllDataState.Confirming(DataCounts(4, 3, 2)),
            viewModel.uiState.value.deleteAllDataState
        )
    }

    @Test
    fun `DeleteAllDataConfirmed ends in Deleted on success`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataConfirmed)

        // Assert
        assertEquals(SettingsDetailViewModel.DeleteAllDataState.Deleted, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataConfirmed ends in Failed when deletion fails`() {
        // Arrange
        val viewModel = createViewModel(deleteResult = Result.failure(IllegalStateException("db")))
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataConfirmed)

        // Assert
        assertEquals(SettingsDetailViewModel.DeleteAllDataState.Failed, viewModel.uiState.value.deleteAllDataState)
    }

    @Test
    fun `DeleteAllDataDismissed closes the confirmation`() {
        // Arrange
        val viewModel = createViewModel()
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataClicked)

        // Act
        viewModel.onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataDismissed)

        // Assert
        assertEquals(SettingsDetailViewModel.DeleteAllDataState.Hidden, viewModel.uiState.value.deleteAllDataState)
    }
```

- [ ] **Step 3: Run to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.settings.SettingsDetailViewModelTest"`
Expected: compilation FAIL.

- [ ] **Step 4: Implement**

1. Constructor: add `private val deleteAllData: DeleteAllDataUseCase` (import `com.msmobile.visitas.privacy.DeleteAllDataUseCase`, `com.msmobile.visitas.privacy.DataCounts`).
2. `onEvent` branches:

```kotlin
            is UiEvent.DeleteAllDataClicked -> deleteAllDataClicked()
            is UiEvent.DeleteAllDataConfirmed -> deleteAllDataConfirmed()
            is UiEvent.DeleteAllDataDismissed,
            is UiEvent.DeleteAllDataResultAcknowledged -> deleteAllDataStateCleared()
```

3. Handlers:

```kotlin
    private fun deleteAllDataClicked() {
        viewModelScope.launch(dispatchers.io) {
            val counts = deleteAllData.counts()
            _uiState.update { it.copy(deleteAllDataState = DeleteAllDataState.Confirming(counts)) }
        }
    }

    private fun deleteAllDataConfirmed() {
        _uiState.update { it.copy(deleteAllDataState = DeleteAllDataState.Deleting) }
        viewModelScope.launch(dispatchers.io) {
            val result = deleteAllData()
            _uiState.update {
                it.copy(
                    deleteAllDataState = if (result.isSuccess) {
                        DeleteAllDataState.Deleted
                    } else {
                        DeleteAllDataState.Failed
                    }
                )
            }
        }
    }

    private fun deleteAllDataStateCleared() {
        _uiState.update { it.copy(deleteAllDataState = DeleteAllDataState.Hidden) }
    }
```

4. Nested classes (bottom of file):

```kotlin
        data object DeleteAllDataClicked : UiEvent()
        data object DeleteAllDataConfirmed : UiEvent()
        data object DeleteAllDataDismissed : UiEvent()
        data object DeleteAllDataResultAcknowledged : UiEvent()
```

```kotlin
    sealed class DeleteAllDataState {
        data object Hidden : DeleteAllDataState()
        data class Confirming(val counts: DataCounts) : DeleteAllDataState()
        data object Deleting : DeleteAllDataState()
        data object Deleted : DeleteAllDataState()
        data object Failed : DeleteAllDataState()
    }
```

and in `UiState`: `val deleteAllDataState: DeleteAllDataState = DeleteAllDataState.Hidden,`.

- [ ] **Step 5: Run to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.settings.SettingsDetailViewModelTest"`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/settings/SettingsDetailViewModel.kt app/src/test/java/com/msmobile/visitas/settings/SettingsDetailViewModelTest.kt
git commit -m "Add the delete-all-data flow to the settings ViewModel"
```

---

### Task 12: Privacy section UI in Settings and navigation wiring

**Files:**
- Modify: `app/src/main/java/com/msmobile/visitas/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/settings/SettingsPreviewConfigProvider.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/Main.kt`

- [ ] **Step 1: New parameters on `SettingsScreen`**

```kotlin
@Composable
fun SettingsScreen(
    onNavigate: (AppDestination) -> Unit,
    onNavigateUp: () -> Unit,
    onAllDataDeleted: () -> Unit,
    appScaffoldState: AppScaffoldState,
    viewModel: SettingsDetailViewModel = hiltViewModel()
)
```

Pass them on: `SettingsScreenContent(uiState = uiState, onEvent = onEvent, onOpenPrivacyPolicy = { onNavigate(AppDestination.PrivacyPolicy) }, onAllDataDeleted = onAllDataDeleted)`. Add the two lambda parameters to `SettingsScreenContent` and pass `onOpenPrivacyPolicy = {}`, `onAllDataDeleted = {}` from `SettingsScreenPreview`.

- [ ] **Step 2: Privacy section**

In `SettingsScreenContent`, insert before the Backup section:

```kotlin
            SettingsSection(title = stringResource(R.string.settings_section_privacy)) {
                PrivacySwitchRow(
                    title = stringResource(R.string.privacy_crash_reporting_title),
                    subtitle = stringResource(R.string.privacy_crash_reporting_subtitle),
                    checked = uiState.crashReportingEnabled,
                    onCheckedChange = { onEvent(SettingsDetailViewModel.UiEvent.CrashReportingToggled(it)) }
                )
                PrivacySwitchRow(
                    title = stringResource(R.string.privacy_address_lookup_title),
                    subtitle = stringResource(R.string.privacy_address_lookup_subtitle),
                    checked = uiState.addressLookupEnabled,
                    onCheckedChange = { onEvent(SettingsDetailViewModel.UiEvent.AddressLookupToggled(it)) }
                )
                PrivacySwitchRow(
                    title = stringResource(R.string.privacy_online_map_title),
                    subtitle = stringResource(R.string.privacy_online_map_subtitle),
                    checked = uiState.onlineMapEnabled,
                    onCheckedChange = { onEvent(SettingsDetailViewModel.UiEvent.OnlineMapToggled(it)) }
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenPrivacyPolicy
                ) {
                    Text(text = stringResource(R.string.privacy_policy_title))
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    onClick = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataClicked) }
                ) {
                    Text(text = stringResource(R.string.delete_all_data))
                }
            }
```

Add the row composable next to `AddVisitsToCalendarCheckbox`:

```kotlin
@Composable
private fun PrivacySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        // The row is the toggle target, so the switch itself takes no clicks (one TalkBack stop).
        Switch(checked = checked, onCheckedChange = null)
    }
}
```

Imports: `androidx.compose.foundation.BorderStroke`, `androidx.compose.foundation.selection.toggleable`, `androidx.compose.foundation.layout.width`, `androidx.compose.material3.ButtonDefaults`, `androidx.compose.material3.Switch`, `androidx.compose.ui.semantics.Role` (skip any already imported).

- [ ] **Step 3: Confirmation dialog, result snackbar, stack trim trigger**

After the `PermissionRationaleSheet(...)` call in `SettingsScreenContent`:

```kotlin
    when (val deleteState = uiState.deleteAllDataState) {
        is SettingsDetailViewModel.DeleteAllDataState.Confirming -> {
            AlertDialog(
                onDismissRequest = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataDismissed) },
                title = { Text(text = stringResource(R.string.delete_all_data_title)) },
                text = {
                    Text(
                        text = stringResource(
                            R.string.delete_all_data_message,
                            deleteState.counts.visits,
                            deleteState.counts.householders,
                            deleteState.counts.conversations
                        )
                    )
                },
                confirmButton = {
                    TextButton(
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        onClick = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataConfirmed) }
                    ) {
                        Text(text = stringResource(R.string.delete_all_data_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataDismissed) }) {
                        Text(text = stringResource(R.string.cancel))
                    }
                }
            )
        }

        SettingsDetailViewModel.DeleteAllDataState.Deleted -> {
            LaunchedEffect(Unit) { onAllDataDeleted() }
        }

        SettingsDetailViewModel.DeleteAllDataState.Hidden,
        SettingsDetailViewModel.DeleteAllDataState.Deleting,
        SettingsDetailViewModel.DeleteAllDataState.Failed -> Unit
    }
```

Inside the existing overlay `Box` (the one wrapping `RestoreBackupSnackbar`), after the `when (uiState.backupResult)` block, add:

```kotlin
            when (uiState.deleteAllDataState) {
                SettingsDetailViewModel.DeleteAllDataState.Deleted -> RestoreBackupSnackbar(
                    modifier = Modifier.snackbarPadding(),
                    message = stringResource(R.string.delete_all_data_success)
                )
                SettingsDetailViewModel.DeleteAllDataState.Failed -> RestoreBackupSnackbar(
                    modifier = Modifier.snackbarPadding(),
                    message = stringResource(R.string.delete_all_data_failure)
                )
                else -> Unit
            }
```

and acknowledge it after a few seconds, mirroring a standard snackbar duration — add at the top level of `SettingsScreenContent`:

```kotlin
    val deleteResultShown = uiState.deleteAllDataState is SettingsDetailViewModel.DeleteAllDataState.Deleted ||
        uiState.deleteAllDataState is SettingsDetailViewModel.DeleteAllDataState.Failed
    LaunchedEffect(deleteResultShown) {
        if (!deleteResultShown) return@LaunchedEffect
        delay(4_000)
        onEvent(SettingsDetailViewModel.UiEvent.DeleteAllDataResultAcknowledged)
    }
```

(`kotlinx.coroutines.delay`). Show `CircularProgressIndicator` while deleting by changing the loading condition to `if (uiState.isLoading || uiState.deleteAllDataState is SettingsDetailViewModel.DeleteAllDataState.Deleting)`. Imports as needed: `AlertDialog`, `TextButton`, `LaunchedEffect`.

- [ ] **Step 4: Wire navigation in `Main.kt`**

1. `appEntryProvider` gets a new parameter `onAllDataDeleted: () -> Unit`, and the Settings entry becomes:

```kotlin
        entry<AppDestination.Settings>(metadata = detailMetadata) { key ->
            SettingsScreen(
                onNavigate = onNavigate,
                onNavigateUp = onNavigateUp,
                onAllDataDeleted = onAllDataDeleted,
                appScaffoldState = appScaffoldStateHolder.stateFor(key)
            )
        }
```

2. In `MainContent`, define (after the two back stacks) and pass `onAllDataDeleted = trimStacksAfterDataDeletion` into `entryProviderFor`'s `appEntryProvider(...)` call:

```kotlin
    // After Delete all data no screen may stay open on a deleted visit or conversation. Settings is
    // kept (with its ViewModel) so it can confirm the deletion.
    val trimStacksAfterDataDeletion = {
        visitsBackStack.removeAll { it != Tab.Visits.root && it != AppDestination.Settings }
        conversationsBackStack.removeAll { it != Tab.Conversations.root && it != AppDestination.Settings }
        Unit
    }
```

- [ ] **Step 5: Preview variants (appended at the end of the provider)**

In `SettingsPreviewConfigProvider.values`, append after the last config:

```kotlin
        SettingsPreviewConfig(
            configName = "Privacy Switches Off",
            mainActivityUiState = previewMainActivityUiState,
            uiState = SettingsDetailViewModel.UiState(
                selectedMapEngine = VisitMapEngineOption.MapLibre,
                versionName = APP_VERSION,
                crashReportingEnabled = false,
                addressLookupEnabled = false,
                onlineMapEnabled = false
            )
        ),
        SettingsPreviewConfig(
            configName = "Delete All Data Confirmation",
            mainActivityUiState = previewMainActivityUiState,
            uiState = SettingsDetailViewModel.UiState(
                selectedMapEngine = VisitMapEngineOption.MapLibre,
                versionName = APP_VERSION,
                deleteAllDataState = SettingsDetailViewModel.DeleteAllDataState.Confirming(
                    DataCounts(visits = 42, householders = 30, conversations = 18)
                )
            )
        ),
        SettingsPreviewConfig(
            configName = "Deleting All Data",
            mainActivityUiState = previewMainActivityUiState,
            uiState = SettingsDetailViewModel.UiState(
                selectedMapEngine = VisitMapEngineOption.MapLibre,
                versionName = APP_VERSION,
                deleteAllDataState = SettingsDetailViewModel.DeleteAllDataState.Deleting
            )
        ),
        SettingsPreviewConfig(
            configName = "All Data Deleted Snackbar",
            mainActivityUiState = previewMainActivityUiState,
            uiState = SettingsDetailViewModel.UiState(
                selectedMapEngine = VisitMapEngineOption.MapLibre,
                versionName = APP_VERSION,
                deleteAllDataState = SettingsDetailViewModel.DeleteAllDataState.Deleted
            )
        ),
        SettingsPreviewConfig(
            configName = "Delete All Data Failed Snackbar",
            mainActivityUiState = previewMainActivityUiState,
            uiState = SettingsDetailViewModel.UiState(
                selectedMapEngine = VisitMapEngineOption.MapLibre,
                versionName = APP_VERSION,
                deleteAllDataState = SettingsDetailViewModel.DeleteAllDataState.Failed
            )
        )
```

The preview passes `onEvent = {}` and `onAllDataDeleted = {}`, so the `Deleted` / `Failed` `LaunchedEffect`s do nothing there and the snackbars stay on screen for the screenshot.

(import `com.msmobile.visitas.privacy.DataCounts`).

- [ ] **Step 6: Build, regenerate screenshots, run all tests**

Run: `./gradlew assembleDebug testDebugUnitTest :app:updateDebugScreenshotTest`
Expected: BUILD SUCCESSFUL. Existing Settings references change because the Privacy section now sits at the top — that is intended; review the new PNGs under `app/src/screenshotTestDebug/reference/com/msmobile/visitas/settings/` before committing.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/settings app/src/main/java/com/msmobile/visitas/Main.kt app/src/screenshotTestDebug/reference
git commit -m "Add the Privacy section to Settings"
```

---

### Task 13: First-launch privacy notice

**Files:**
- Modify: `app/src/main/java/com/msmobile/visitas/MainActivityViewModel.kt`
- Create: `app/src/main/java/com/msmobile/visitas/privacy/PrivacyNoticeSheet.kt`
- Modify: `app/src/main/java/com/msmobile/visitas/Main.kt`
- Test: `app/src/test/java/com/msmobile/visitas/MainActivityViewModelTest.kt`
- Create: `app/src/screenshotTest/kotlin/com/msmobile/visitas/privacy/PrivacyNoticeSheetScreenshotTest.kt`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.msmobile.visitas

import com.msmobile.visitas.privacy.PrivacyPreferences
import com.msmobile.visitas.privacy.PrivacySettings
import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import com.msmobile.visitas.util.MockReferenceHolder
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking

class MainActivityViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `notice stays hidden while the preference is loading`() {
        val viewModel = createViewModel(settings = MutableSharedFlow())

        assertEquals(MainActivityViewModel.PrivacyNoticeState.Unknown, viewModel.uiState.value.privacyNotice)
    }

    @Test
    fun `notice shows when it has not been seen`() {
        val viewModel = createViewModel(settings = MutableStateFlow(settings(seen = false)))

        assertEquals(MainActivityViewModel.PrivacyNoticeState.Unseen, viewModel.uiState.value.privacyNotice)
    }

    @Test
    fun `notice stays hidden once seen`() {
        val viewModel = createViewModel(settings = MutableStateFlow(settings(seen = true)))

        assertEquals(MainActivityViewModel.PrivacyNoticeState.Seen, viewModel.uiState.value.privacyNotice)
    }

    @Test
    fun `dismissing the notice hides it and saves it as seen`() {
        val privacyRef = MockReferenceHolder<PrivacyPreferences>()
        val viewModel = createViewModel(
            settings = MutableStateFlow(settings(seen = false)),
            privacyPreferencesRef = privacyRef
        )

        viewModel.onEvent(MainActivityViewModel.UiEvent.PrivacyNoticeDismissed)

        assertEquals(MainActivityViewModel.PrivacyNoticeState.Seen, viewModel.uiState.value.privacyNotice)
        verifyBlocking(requireNotNull(privacyRef.value)) { markPrivacyNoticeSeen() }
    }

    private fun createViewModel(
        settings: kotlinx.coroutines.flow.Flow<PrivacySettings>,
        privacyPreferencesRef: MockReferenceHolder<PrivacyPreferences>? = null
    ): MainActivityViewModel {
        val privacyPreferences = mock<PrivacyPreferences> {
            on { this.settings } doReturn settings
        }
        privacyPreferencesRef?.value = privacyPreferences
        return MainActivityViewModel(
            privacyPreferences = privacyPreferences,
            dispatchers = DispatcherProvider(io = mainDispatcherRule.dispatcher, main = mainDispatcherRule.dispatcher)
        )
    }

    private fun settings(seen: Boolean) = PrivacySettings(
        crashReportingEnabled = true,
        addressLookupEnabled = true,
        onlineMapEnabled = true,
        hasSeenPrivacyNotice = seen
    )
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.MainActivityViewModelTest"`
Expected: compilation FAIL.

- [ ] **Step 3: Implement in `MainActivityViewModel`**

```kotlin
@HiltViewModel
class MainActivityViewModel
@Inject constructor(
    private val privacyPreferences: PrivacyPreferences,
    private val dispatchers: DispatcherProvider
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        UiState(
            intentState = IntentState.None,
            eventState = UiEventState.Idle
        )
    )
    val uiState: StateFlow<UiState> = _uiState

    init {
        privacyPreferences.settings
            .map { it.hasSeenPrivacyNotice }
            .distinctUntilChanged()
            .onEach { seen ->
                newState {
                    // Once dismissed here, a stale "unseen" emission must not bring it back.
                    if (privacyNotice == PrivacyNoticeState.Seen) this
                    else copy(privacyNotice = if (seen) PrivacyNoticeState.Seen else PrivacyNoticeState.Unseen)
                }
            }
            .flowOn(dispatchers.io)
            .launchIn(viewModelScope)
    }
```

Add to `onEvent`: `is UiEvent.PrivacyNoticeDismissed -> privacyNoticeDismissed()` and:

```kotlin
    private fun privacyNoticeDismissed() {
        newState { copy(privacyNotice = PrivacyNoticeState.Seen) }
        viewModelScope.launch(dispatchers.io) { privacyPreferences.markPrivacyNoticeSeen() }
    }
```

Nested classes: `data object PrivacyNoticeDismissed : UiEvent()`;

```kotlin
    enum class PrivacyNoticeState { Unknown, Unseen, Seen }
```

and in `UiState` add `val privacyNotice: PrivacyNoticeState = PrivacyNoticeState.Unknown` (defaulted, so previews keep compiling and their screenshots don't change).

Imports: `androidx.lifecycle.viewModelScope`, `com.msmobile.visitas.privacy.PrivacyPreferences`, `com.msmobile.visitas.util.DispatcherProvider`, `kotlinx.coroutines.flow.distinctUntilChanged`, `kotlinx.coroutines.flow.flowOn`, `kotlinx.coroutines.flow.launchIn`, `kotlinx.coroutines.flow.map`, `kotlinx.coroutines.flow.onEach`, `kotlinx.coroutines.launch`.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "com.msmobile.visitas.MainActivityViewModelTest"`
Expected: PASS (4 tests).

- [ ] **Step 5: Create the sheet**

`app/src/main/java/com/msmobile/visitas/privacy/PrivacyNoticeSheet.kt`:

```kotlin
package com.msmobile.visitas.privacy

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.msmobile.visitas.R
import com.msmobile.visitas.ui.theme.PreviewPhone
import com.msmobile.visitas.ui.theme.VisitasTheme
import com.msmobile.visitas.ui.views.PreviewCompatModalSheet
import com.msmobile.visitas.ui.views.PreviewOverlayHost

/**
 * One-time explanation of what stays on the phone and what doesn't. Every way of closing it —
 * a button, swipe-down or back — counts as seen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyNoticeSheet(
    onDismiss: () -> Unit,
    onOpenPrivacySettings: () -> Unit,
    onReadPrivacyPolicy: () -> Unit
) {
    // PreviewCompatModalSheet, not ModalBottomSheet: the real sheet's window isn't painted in
    // previews/screenshots.
    PreviewCompatModalSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        PrivacyNoticeContent(
            onDismiss = onDismiss,
            onOpenPrivacySettings = onOpenPrivacySettings,
            onReadPrivacyPolicy = onReadPrivacyPolicy
        )
    }
}

@Composable
private fun PrivacyNoticeContent(
    onDismiss: () -> Unit,
    onOpenPrivacySettings: () -> Unit,
    onReadPrivacyPolicy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .navigationBarsPadding()
    ) {
        Text(
            modifier = Modifier.semantics { heading() },
            text = stringResource(R.string.privacy_notice_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(16.dp))
        listOf(
            R.string.privacy_notice_point_storage,
            R.string.privacy_notice_point_services,
            R.string.privacy_notice_point_controls
        ).forEach { point ->
            Text(
                modifier = Modifier.padding(bottom = 8.dp),
                text = "• " + stringResource(point),
                style = MaterialTheme.typography.bodyLarge
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(modifier = Modifier.fillMaxWidth(), onClick = onDismiss) {
            Text(text = stringResource(R.string.privacy_notice_got_it))
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = onOpenPrivacySettings) {
            Text(text = stringResource(R.string.privacy_notice_open_settings))
        }
        TextButton(modifier = Modifier.fillMaxWidth(), onClick = onReadPrivacyPolicy) {
            Text(text = stringResource(R.string.privacy_notice_read_policy))
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@VisibleForTesting
@PreviewPhone
@Composable
internal fun PrivacyNoticeSheetPreview() {
    VisitasTheme {
        PreviewOverlayHost {
            PrivacyNoticeSheet(onDismiss = {}, onOpenPrivacySettings = {}, onReadPrivacyPolicy = {})
        }
    }
}
```

- [ ] **Step 6: Show it from `Main.kt`**

At the end of `MainContent`, after the `AppScaffold(...)` call:

```kotlin
    if (uiState.privacyNotice == MainActivityViewModel.PrivacyNoticeState.Unseen) {
        val dismissNotice = { onEvent(MainActivityViewModel.UiEvent.PrivacyNoticeDismissed) }
        PrivacyNoticeSheet(
            onDismiss = dismissNotice,
            onOpenPrivacySettings = {
                dismissNotice()
                currentBackStack.navigate(AppDestination.Settings)
            },
            onReadPrivacyPolicy = {
                dismissNotice()
                currentBackStack.navigate(AppDestination.PrivacyPolicy)
            }
        )
    }
```

(import `com.msmobile.visitas.privacy.PrivacyNoticeSheet`).

- [ ] **Step 7: Screenshot test**

`app/src/screenshotTest/kotlin/com/msmobile/visitas/privacy/PrivacyNoticeSheetScreenshotTest.kt`:

```kotlin
package com.msmobile.visitas.privacy

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.msmobile.visitas.ui.theme.PreviewPhone

class PrivacyNoticeSheetScreenshotTest {

    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun PrivacyNoticeSheetPreviewTest() {
        PrivacyNoticeSheetPreview()
    }
}
```

- [ ] **Step 8: Build, tests, screenshots**

Run: `./gradlew assembleDebug testDebugUnitTest :app:updateDebugScreenshotTest`
Expected: BUILD SUCCESSFUL; only new PNGs for the notice (existing ones unchanged, because `privacyNotice` defaults to `Unknown`).

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/com/msmobile/visitas/MainActivityViewModel.kt app/src/main/java/com/msmobile/visitas/privacy/PrivacyNoticeSheet.kt app/src/main/java/com/msmobile/visitas/Main.kt app/src/test/java/com/msmobile/visitas/MainActivityViewModelTest.kt app/src/screenshotTest/kotlin/com/msmobile/visitas/privacy app/src/screenshotTestDebug/reference
git commit -m "Show a one-time privacy notice on first launch"
```

---

### Task 14: Docs and end-to-end verification

**Files:**
- Modify: `AGENTS.md`

- [ ] **Step 1: AGENTS.md**

In the package tree add after `├── preference/ ...`:

```
├── privacy/        # Privacy switches (PrivacyPreferences), crash-reporting gate, delete-all-data, policy screen, first-launch notice
```

- [ ] **Step 2: Full verification**

Run, from the repo root:

```bash
./gradlew testDebugUnitTest assembleDebug validateDebugScreenshotTest
sh scripts/verify-room-schemas.sh
```

Expected: all green.

- [ ] **Step 3: Emulator check (`/verify`)**

With the emulator running and `adb emu geo fix -49.4222 -28.6655`:
1. `./gradlew :app:installDebug`; launch. The privacy notice appears once; **Got it** closes it; relaunch → it does not reappear.
2. Settings → Privacy shows three switches on, **Privacy policy** opens the policy (back returns), headings readable.
3. Turn **Online map** off → visit list's map button disappears; on → it returns.
4. Turn **Address lookup** off → in a new visit, "use current location" saves coordinates and shows the "Address lookup is off" snackbar; no address is filled.
5. Seed visits (see the verification notes in PR #448: pull `databases/visitas` with `run-as`, insert rows with Python `sqlite3`, push back), then **Delete all data** → dialog shows the counts → **Delete** → snackbar "All data deleted", visit list empty, Settings still open.
6. Restore the emulator: switches back on.

- [ ] **Step 4: Commit**

```bash
git add AGENTS.md
git commit -m "Document the privacy package"
```
