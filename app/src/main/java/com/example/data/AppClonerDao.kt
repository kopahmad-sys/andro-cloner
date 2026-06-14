package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppClonerDao {
    @Query("SELECT * FROM cloned_instances ORDER BY lastLaunchedTimestamp DESC, createdTimestamp DESC")
    fun getAllClones(): Flow<List<ClonedAppInstance>>

    @Query("SELECT * FROM cloned_instances WHERE id = :id LIMIT 1")
    suspend fun getCloneById(id: Int): ClonedAppInstance?

    @Query("SELECT * FROM cloned_instances WHERE id = :id LIMIT 1")
    fun getCloneByIdFlow(id: Int): Flow<ClonedAppInstance?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClone(clone: ClonedAppInstance): Long

    @Update
    suspend fun updateClone(clone: ClonedAppInstance)

    @Delete
    suspend fun deleteClone(clone: ClonedAppInstance)

    @Query("SELECT * FROM saved_credentials WHERE cloneId = :cloneId ORDER BY lastUpdatedTimestamp DESC")
    fun getCredentialsForClone(cloneId: Int): Flow<List<SavedCredential>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCredential(credential: SavedCredential): Long

    @Update
    suspend fun updateCredential(credential: SavedCredential)

    @Delete
    suspend fun deleteCredential(credential: SavedCredential)
}
