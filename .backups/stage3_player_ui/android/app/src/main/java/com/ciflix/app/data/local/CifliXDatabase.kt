package com.ciflix.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "plugins")
data class PluginEntity(
    @PrimaryKey val id: String,
    val manifestId: String,
    val name: String,
    val description: String,
    val url: String,
    val baseUrl: String,
    val logoUrl: String?,
    val protocol: String,
    val version: String,
    val enabled: Boolean,
    val supportsCatalog: Boolean,
    val supportsSearch: Boolean,
    val supportsMeta: Boolean,
    val supportsStream: Boolean,
    val isMetadataOnly: Boolean,
    val connectionStatus: String,
    val runtimeConstraint: String?,
    val lastError: String?,
    val lastCheckedAtEpochMs: Long
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val mediaKey: String,
    val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val episodeId: String?,
    val season: Int?,
    val episode: Int?,
    val episodeTitle: String?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "library_bookmarks")
data class BookmarkEntity(
    @PrimaryKey val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val type: String,
    val isFavorite: Boolean,
    val isWatchLater: Boolean
)

@Dao
interface CifliXDao {
    @Query("SELECT * FROM plugins ORDER BY lastCheckedAtEpochMs DESC")
    fun observePlugins(): Flow<List<PluginEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlugin(plugin: PluginEntity)

    @Query("UPDATE plugins SET enabled = :enabled WHERE id = :pluginId")
    suspend fun setPluginEnabled(pluginId: String, enabled: Boolean)

    @Query("DELETE FROM plugins WHERE id = :pluginId")
    suspend fun deletePlugin(pluginId: String)

    @Query("SELECT * FROM watch_history ORDER BY updatedAtEpochMs DESC LIMIT 40")
    fun observeHistory(): Flow<List<WatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE mediaKey = :mediaKey")
    suspend fun deleteHistory(mediaKey: String)

    @Query("SELECT * FROM library_bookmarks WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getBookmark(mediaId: String): BookmarkEntity?

    @Query("SELECT * FROM library_bookmarks WHERE isFavorite = 1")
    fun observeFavorites(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM library_bookmarks WHERE isWatchLater = 1")
    fun observeWatchLater(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM library_bookmarks WHERE mediaId = :mediaId")
    suspend fun deleteBookmark(mediaId: String)

    // --- CloudStream Repositories & CS3 Plugins ---
    @Query("SELECT * FROM cs_repositories ORDER BY updatedAtEpochMs DESC")
    fun observeCsRepositories(): Flow<List<CsRepositoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCsRepository(repo: CsRepositoryEntity)

    @Query("DELETE FROM cs_repositories WHERE id = :repoId")
    suspend fun deleteCsRepository(repoId: String)

    @Query("SELECT * FROM cs_plugins ORDER BY CASE WHEN installState = 'INSTALLED' THEN 0 ELSE 1 END, name ASC")
    fun observeCsPlugins(): Flow<List<CsPluginEntity>>

    @Query("SELECT * FROM cs_plugins WHERE pluginKey = :pluginKey LIMIT 1")
    suspend fun getCsPlugin(pluginKey: String): CsPluginEntity?

    @Query("SELECT * FROM cs_plugins WHERE repoId = :repoId")
    suspend fun getCsPluginsByRepo(repoId: String): List<CsPluginEntity>

    @Query("SELECT * FROM cs_plugins WHERE installState = 'INSTALLED' AND enabled = 1")
    suspend fun getEnabledInstalledCsPlugins(): List<CsPluginEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCsPlugin(plugin: CsPluginEntity)

    @Query("DELETE FROM cs_plugins WHERE pluginKey = :pluginKey")
    suspend fun deleteCsPlugin(pluginKey: String)

    @Query("DELETE FROM cs_plugins WHERE repoId = :repoId")
    suspend fun deleteCsPluginsByRepo(repoId: String)
}

@Entity(tableName = "cs_repositories")
data class CsRepositoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val iconUrl: String?,
    val repoUrl: String,
    val manifestVersion: Int,
    val pluginListsJson: String,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "cs_plugins")
data class CsPluginEntity(
    @PrimaryKey val pluginKey: String,
    val repoId: String,
    val internalName: String,
    val name: String,
    val description: String,
    val version: Int,
    val installedVersion: Int?,
    val apiVersion: Int,
    val language: String,
    val tvTypesJson: String,
    val iconUrl: String?,
    val downloadUrl: String,
    val authorsJson: String,
    val fileSize: Long?,
    val remoteStatus: Int,
    val installState: String,
    val compatibilityStatus: String,
    val enabled: Boolean,
    val userConsentAccepted: Boolean,
    val archiveSha256: String?,
    val dexPath: String?,
    val pluginClassName: String?,
    val flaggedApisJson: String,
    val lastError: String?,
    val updatedAtEpochMs: Long
)

@Database(
    entities = [
        PluginEntity::class,
        WatchHistoryEntity::class,
        BookmarkEntity::class,
        CsRepositoryEntity::class,
        CsPluginEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class CifliXDatabase : RoomDatabase() {
    abstract fun ciflixDao(): CifliXDao
}
