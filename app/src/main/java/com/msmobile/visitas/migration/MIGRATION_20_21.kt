package com.msmobile.visitas.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Adds the `isAgreed` flag to `visit` and its `visit_snapshot` mirror, and recreates the
 * `visit_householder` view to expose it. Existing visits start as not agreed.
 *
 * Room does not recreate views automatically during a migration, and it compares the view SQL
 * character-by-character with the @DatabaseView annotation, so this must match VisitHouseholder.kt
 * exactly. We use trimMargin() to keep the code readable while preserving that format.
 */
val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `visit` ADD COLUMN `isAgreed` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `visit_snapshot` ADD COLUMN `isAgreed` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("DROP VIEW IF EXISTS visit_householder")
        db.execSQL(
            """
            |CREATE VIEW `visit_householder` AS SELECT
            |        v.id as visitId,
            |        v.subject as subject,
            |        v.date as date,
            |        v.isDone as isDone,
            |        v.isAgreed as isAgreed,
            |        (h.isDraft OR EXISTS(SELECT 1 FROM visit vd WHERE vd.householderId = v.householderId AND vd.isDraft)) as hasDrafts,
            |        v.householderId as householderId,
            |        v.visitType as type,
            |        h.name as householderName,
            |        h.address as householderAddress,
            |        h.addressLatitude as householderLatitude,
            |        h.addressLongitude as householderLongitude,
            |        h.neighborhood as householderNeighborhood,
            |        h.city as householderCity
            |    FROM visit v
            |    JOIN householder h ON v.householderId = h.id
            |    INNER JOIN (
            |        SELECT householderId, MAX(date) as max_date
            |        FROM visit
            |        GROUP BY householderId
            |    ) latest ON v.householderId = latest.householderId
            |        AND v.date = latest.max_date
            |    ORDER BY v.householderId, v.date DESC
            |    """.trimMargin()
        )
    }
}
