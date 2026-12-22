package com.personalcontrol.center.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DB_NAME,
        )
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
            )
            .build()

    @Provides fun provideWidgetConfigDao(db: AppDatabase): WidgetConfigDao = db.widgetConfigDao()
    @Provides fun provideCodexDao(db: AppDatabase): CodexDao = db.codexDao()
    @Provides fun provideSpotifyDao(db: AppDatabase): SpotifyDao = db.spotifyDao()
    @Provides fun provideMuseDao(db: AppDatabase): MuseDao = db.museDao()
    @Provides fun provideDotDao(db: AppDatabase): DotDao = db.dotDao()
    @Provides fun provideCalendarDao(db: AppDatabase): CalendarDao = db.calendarDao()
    @Provides fun provideRedmineDao(db: AppDatabase): RedmineDao = db.redmineDao()
    @Provides fun provideReminderDao(db: AppDatabase): ReminderDao = db.reminderDao()
    @Provides fun provideSyncStatusDao(db: AppDatabase): SyncStatusDao = db.syncStatusDao()
}
