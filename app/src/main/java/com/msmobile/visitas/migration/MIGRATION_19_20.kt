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
