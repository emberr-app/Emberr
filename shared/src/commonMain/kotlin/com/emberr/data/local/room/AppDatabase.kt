// The Room database that holds all app data, with its tables and version.
package com.emberr.data.local.room

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import com.emberr.data.local.room.dao.BackupDao
import com.emberr.data.local.room.dao.BlockDao
import com.emberr.data.local.room.dao.BlockMergeBaseDao
import com.emberr.data.local.room.dao.BookmarkBlockDao
import com.emberr.data.local.room.dao.CalendarEventChangeDao
import com.emberr.data.local.room.dao.CalendarEventDao
import com.emberr.data.local.room.dao.CanvasDao
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.dao.ChatSessionDao
import com.emberr.data.local.room.dao.CloudItemDao
import com.emberr.data.local.room.dao.CloudMediaLockDao
import com.emberr.data.local.room.dao.MovieBlockDao
import com.emberr.data.local.room.dao.CloudSpaceDao
import com.emberr.data.local.room.dao.CustomPropertyDao
import com.emberr.data.local.room.dao.DocumentBlockDao
import com.emberr.data.local.room.dao.FolderDao
import com.emberr.data.local.room.dao.ImageBlockDao
import com.emberr.data.local.room.dao.MediaReferenceDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.PropertyTagDao
import com.emberr.data.local.room.dao.SelfHostDeletedApiConfigDao
import com.emberr.data.local.room.dao.SelfHostDeletedNoteDao
import com.emberr.data.local.room.dao.SpaceDao
import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.dao.UnappliedSyncChangeDao
import com.emberr.data.local.room.dao.UnusedMediaFileDao
import com.emberr.data.local.room.dao.InboxItemStateDao
import com.emberr.data.local.room.dao.BirthdayReminderSettingsDao
import com.emberr.data.local.room.dao.NewItemDefaultDao
import com.emberr.data.local.room.dao.PluginSettingDao
import com.emberr.data.local.room.entity.BlockMergeBaseEntity
import com.emberr.data.local.room.entity.BookmarkBlockEntity
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasStrokeEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.ChatSessionEntity
import com.emberr.data.local.room.entity.CloudItemEntity
import com.emberr.data.local.room.entity.CloudMediaLockEntity
import com.emberr.data.local.room.entity.MovieBlockEntity
import com.emberr.data.local.room.entity.CloudSpaceEntity
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.DocumentBlockEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.ImageBlockEntity
import com.emberr.data.local.room.entity.MediaReferenceEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.PropertyTagEntity
import com.emberr.data.local.room.entity.SelfHostDeletedApiConfigEntity
import com.emberr.data.local.room.entity.SelfHostDeletedNoteEntity
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.InboxItemStateEntity
import com.emberr.data.local.room.entity.BirthdayReminderSettingsEntity
import com.emberr.data.local.room.entity.NewItemDefaultEntity
import com.emberr.data.local.room.entity.PluginSettingEntity
import com.emberr.data.local.room.entity.UnappliedSyncChangeEntity
import com.emberr.data.local.room.entity.UnusedMediaFileEntity

const val APP_DATABASE_VERSION = 12

/** The app's Room database: every table and the DAO that reads each one. */
@Database(
    entities = [
        SpaceEntity::class,
        NoteMetadataEntity::class,
        FolderEntity::class,
        NoteBlockEntity::class,
        CalendarTaskEntity::class,
        ImageBlockEntity::class,
        DocumentBlockEntity::class,
        BookmarkBlockEntity::class,
        CategoryEntity::class,
        PropertyTagEntity::class,
        CustomPropertyEntity::class,
        SelfHostDeletedNoteEntity::class,
        ChatSessionEntity::class,
        SelfHostDeletedApiConfigEntity::class,
        TaskOccurrenceChangeEntity::class,
        MediaReferenceEntity::class,
        CanvasNodeEntity::class,
        CanvasEdgeEntity::class,
        CanvasStrokeEntity::class,
        UnappliedSyncChangeEntity::class,
        UnusedMediaFileEntity::class,
        CloudSpaceEntity::class,
        CloudItemEntity::class,
        MovieBlockEntity::class,
        CloudMediaLockEntity::class,
        BlockMergeBaseEntity::class,
        CalendarEventEntity::class,
        CalendarEventChangeEntity::class,
        InboxItemStateEntity::class,
        BirthdayReminderSettingsEntity::class,
        PluginSettingEntity::class,
        NewItemDefaultEntity::class
    ],
    version = APP_DATABASE_VERSION,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7, spec = RecognizePersonNotesSpec::class), AutoMigration(from = 7, to = 8), AutoMigration(from = 8, to = 9, spec = SeedBlockMergeBasesSpec::class), AutoMigration(from = 11, to = 12)]
)
/** The Room database that holds all app data except the AI index. */
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun spaceDao(): SpaceDao
    abstract fun noteDao(): NoteDao
    abstract fun folderDao(): FolderDao
    abstract fun blockDao(): BlockDao
    abstract fun calendarTaskDao(): CalendarTaskDao
    abstract fun taskOccurrenceChangeDao(): TaskOccurrenceChangeDao
    abstract fun imageBlockDao(): ImageBlockDao
    abstract fun documentBlockDao(): DocumentBlockDao
    abstract fun bookmarkBlockDao(): BookmarkBlockDao
    abstract fun categoryDao(): CategoryDao
    abstract fun propertyTagDao(): PropertyTagDao
    abstract fun customPropertyDao(): CustomPropertyDao
    abstract fun selfHostDeletedNoteDao(): SelfHostDeletedNoteDao
    abstract fun chatSessionDao(): ChatSessionDao
    abstract fun selfHostDeletedApiConfigDao(): SelfHostDeletedApiConfigDao
    abstract fun mediaReferenceDao(): MediaReferenceDao
    abstract fun canvasDao(): CanvasDao
    abstract fun unappliedSyncChangeDao(): UnappliedSyncChangeDao
    abstract fun backupDao(): BackupDao
    abstract fun unusedMediaFileDao(): UnusedMediaFileDao
    abstract fun cloudSpaceDao(): CloudSpaceDao
    abstract fun cloudItemDao(): CloudItemDao
    abstract fun movieBlockDao(): MovieBlockDao
    abstract fun cloudMediaLockDao(): CloudMediaLockDao
    abstract fun blockMergeBaseDao(): BlockMergeBaseDao
    abstract fun calendarEventDao(): CalendarEventDao
    abstract fun calendarEventChangeDao(): CalendarEventChangeDao
    abstract fun inboxItemStateDao(): InboxItemStateDao
    abstract fun birthdayReminderSettingsDao(): BirthdayReminderSettingsDao
    abstract fun pluginSettingDao(): PluginSettingDao
    /** What new events and to-dos start with. */
    abstract fun newItemDefaultDao(): NewItemDefaultDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase>
