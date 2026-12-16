package vn.lobie.universemusic.data.database

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.events.DatabaseEvents
import vn.lobie.universemusic.data.datasources.local.LocalPlaylistDataSource
import vn.lobie.universemusic.data.datasources.local.LocalSongDataSource
import vn.lobie.universemusic.data.datasources.local.VersionDataSource
import vn.lobie.universemusic.models.PlaylistInfo
import vn.lobie.universemusic.models.PlaylistSongCrossRef
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.Version

@Database(
    entities = [Song::class, PlaylistInfo::class, PlaylistSongCrossRef::class, Version::class],
    version = Constants.Database.VERSION,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songRepository(): LocalSongDataSource
    abstract fun playlistRepository(): LocalPlaylistDataSource
    abstract fun versionRepository(): VersionDataSource

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }

        suspend fun clearDownloads(context: Context) {
            val instance = getInstance(context)

            instance.songRepository().deleteAll()
            instance.playlistRepository().deleteAll()
        }

        private fun buildDatabase(context: Context) =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java, Constants.Database.NAME
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .addCallback(object : Callback() {
                    override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
                        super.onDestructiveMigration(db)
                        ContextCompat.getMainExecutor(context).execute {
                            DatabaseEvents.notifyDestructiveMigration()
                        }
                    }
                })
                .build()
    }
}