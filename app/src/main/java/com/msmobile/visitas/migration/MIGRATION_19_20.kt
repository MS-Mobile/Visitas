package com.msmobile.visitas.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Adds the privacy choices to the single preference row. The three switches are nullable with no
 * default: null means the user never chose, which behaves as on (see
 * [com.msmobile.visitas.privacy.PrivacyPreferences]). The first-launch privacy notice starts unseen,
 * mirroring its `@ColumnInfo` default on [com.msmobile.visitas.preference.Preference], so existing
 * users see it once.
 */
val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `preference` ADD COLUMN `crashReportingEnabled` INTEGER")
        db.execSQL("ALTER TABLE `preference` ADD COLUMN `addressLookupEnabled` INTEGER")
        db.execSQL("ALTER TABLE `preference` ADD COLUMN `onlineMapEnabled` INTEGER")
        db.execSQL("ALTER TABLE `preference` ADD COLUMN `hasSeenPrivacyNotice` INTEGER NOT NULL DEFAULT 0")
    }
}
