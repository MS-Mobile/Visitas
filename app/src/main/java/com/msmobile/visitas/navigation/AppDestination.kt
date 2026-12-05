package com.msmobile.visitas.navigation

import androidx.navigation3.runtime.NavKey
import com.msmobile.visitas.serialization.UUIDSerializer
import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * Every screen the app can navigate to. Keys are `@Serializable` so `rememberNavBackStack` can save
 * the back stack across configuration changes and process death.
 */
@Serializable
sealed interface AppDestination : NavKey {
    @Serializable
    data object VisitList : AppDestination

    @Serializable
    data class VisitDetail(
        @Serializable(with = UUIDSerializer::class)
        val householderId: UUID? = null
    ) : AppDestination

    @Serializable
    data object ConversationList : AppDestination

    @Serializable
    data class ConversationDetail(
        @Serializable(with = UUIDSerializer::class)
        val firstConversationId: UUID? = null
    ) : AppDestination

    /** The Settings hub; each of its rows opens one of the `Settings*` sub-screens below. */
    @Serializable
    data object Settings : AppDestination

    @Serializable
    data object SettingsPrivacy : AppDestination

    /** Reached from the bottom of the Privacy screen. */
    @Serializable
    data object SettingsDeleteAllData : AppDestination

    @Serializable
    data object SettingsBackup : AppDestination

    @Serializable
    data object SettingsMap : AppDestination

    @Serializable
    data object SettingsCalendar : AppDestination

    @Serializable
    data object PrivacyPolicy : AppDestination
}

/**
 * The Settings hub and its sub-screens. They show no visit or conversation, so Delete all data
 * leaves them open — the Delete all data screen has to stay to report how the deletion went.
 */
val AppDestination.isSettings: Boolean
    get() = when (this) {
        AppDestination.Settings,
        AppDestination.SettingsPrivacy,
        AppDestination.SettingsDeleteAllData,
        AppDestination.SettingsBackup,
        AppDestination.SettingsMap,
        AppDestination.SettingsCalendar -> true

        AppDestination.VisitList,
        is AppDestination.VisitDetail,
        AppDestination.ConversationList,
        is AppDestination.ConversationDetail,
        AppDestination.PrivacyPolicy -> false
    }
