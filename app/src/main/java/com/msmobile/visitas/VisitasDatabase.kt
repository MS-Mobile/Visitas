package com.msmobile.visitas

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.msmobile.visitas.conversation.Conversation
import com.msmobile.visitas.conversation.ConversationDao
import com.msmobile.visitas.conversation.ConversationSnapshot
import com.msmobile.visitas.conversation.ConversationSnapshotDao
import com.msmobile.visitas.householder.Householder
import com.msmobile.visitas.householder.HouseholderDao
import com.msmobile.visitas.migration.MIGRATION_1_2
import com.msmobile.visitas.migration.MIGRATION_2_3
import com.msmobile.visitas.migration.MIGRATION_3_4
import com.msmobile.visitas.migration.MIGRATION_4_5
import com.msmobile.visitas.migration.MIGRATION_5_6
import com.msmobile.visitas.migration.MIGRATION_6_7
import com.msmobile.visitas.migration.MIGRATION_7_8
import com.msmobile.visitas.migration.MIGRATION_8_9
import com.msmobile.visitas.migration.MIGRATION_9_10
import com.msmobile.visitas.migration.MIGRATION_10_11
import com.msmobile.visitas.migration.MIGRATION_11_12
import com.msmobile.visitas.migration.MIGRATION_12_13
import com.msmobile.visitas.migration.MIGRATION_13_14
import com.msmobile.visitas.migration.MIGRATION_14_15
import com.msmobile.visitas.migration.MIGRATION_15_16
import com.msmobile.visitas.migration.MIGRATION_16_17
import com.msmobile.visitas.migration.MIGRATION_17_18
import com.msmobile.visitas.migration.MIGRATION_18_19
import com.msmobile.visitas.migration.MIGRATION_19_20
import com.msmobile.visitas.migration.MIGRATION_20_21
import com.msmobile.visitas.privacy.DataErasureDao
import com.msmobile.visitas.preference.Preference
import com.msmobile.visitas.preference.PreferenceDao
import com.msmobile.visitas.preference.PreferenceTypeConverters
import com.msmobile.visitas.summary.SummaryDao
import com.msmobile.visitas.util.RoomLocalDateTimeConverter
import com.msmobile.visitas.util.RoomUUIDConverter
import com.msmobile.visitas.visit.SnapshotDao
import com.msmobile.visitas.householder.HouseholderSnapshot
import com.msmobile.visitas.visit.Visit
import com.msmobile.visitas.visit.VisitDao
import com.msmobile.visitas.visit.VisitSnapshot
import com.msmobile.visitas.visit.VisitHouseholder
import com.msmobile.visitas.visit.VisitHouseholderDao
import java.io.File

@Database(
    entities = [
        Conversation::class,
        Householder::class,
        Visit::class,
        Preference::class,
        HouseholderSnapshot::class,
        VisitSnapshot::class,
        ConversationSnapshot::class
    ],
    views = [
        VisitHouseholder::class
    ],
    version = 21
)
@TypeConverters(RoomUUIDConverter::class, RoomLocalDateTimeConverter::class, PreferenceTypeConverters::class)
abstract class VisitasDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun householderDao(): HouseholderDao
    abstract fun summaryDao(): SummaryDao
    abstract fun visitDao(): VisitDao
    abstract fun draftSnapshotDao(): SnapshotDao
    abstract fun visitHouseholderDao(): VisitHouseholderDao
    abstract fun preferenceDao(): PreferenceDao
    abstract fun conversationSnapshotDao(): ConversationSnapshotDao
    abstract fun dataErasureDao(): DataErasureDao

    companion object {
        const val DATABASE_NAME = "visitas"

        private val MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21
        )

        fun build(context: Context): VisitasDatabase {
            return Room.databaseBuilder(context, VisitasDatabase::class.java, DATABASE_NAME)
                .addMigrations(*MIGRATIONS)
                .build()
        }

        fun buildFromFile(context: Context, file: File): VisitasDatabase {
            return Room.databaseBuilder(context, VisitasDatabase::class.java, file.absolutePath)
                .createFromFile(file)
                .addMigrations(*MIGRATIONS)
                .build()
        }
    }
}