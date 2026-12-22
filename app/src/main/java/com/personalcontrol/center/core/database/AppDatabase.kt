package com.personalcontrol.center.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WidgetConfigEntity::class,
        CodexUsageEntity::class,
        CodexExecutionEntity::class,
        SpotifyPlaybackEntity::class,
        MuseAlertEntity::class,
        DotRecordEntity::class,
        CalendarEventEntity::class,
        RedmineIssueEntity::class,
        ReminderEntity::class,
        SyncStatusEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun widgetConfigDao(): WidgetConfigDao
    abstract fun codexDao(): CodexDao
    abstract fun spotifyDao(): SpotifyDao
    abstract fun museDao(): MuseDao
    abstract fun dotDao(): DotDao
    abstract fun calendarDao(): CalendarDao
    abstract fun redmineDao(): RedmineDao
    abstract fun reminderDao(): ReminderDao
    abstract fun syncStatusDao(): SyncStatusDao

    companion object {
        const val DB_NAME = "personal_control_center.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN remoteId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE reminders ADD COLUMN remoteListId TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE redmine_issues ADD COLUMN versionId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE redmine_issues ADD COLUMN versionName TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE redmine_issues ADD COLUMN isAssignedToMe INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE redmine_issues ADD COLUMN customFieldsJson TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE redmine_issues ADD COLUMN relationsJson TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE redmine_issues ADD COLUMN attachmentsJson TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE redmine_issues ADD COLUMN remoteUpdatedAtMs INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE redmine_issues ADD COLUMN hasUnreadActivity INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE redmine_issues ADD COLUMN isWatchedByMe INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
