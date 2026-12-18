package com.foldworkout.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.foldworkout.app.data.local.entity.ConflictPairEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ConflictDao {
    @Query("SELECT * FROM conflicts ORDER BY exerciseA ASC, exerciseB ASC")
    fun observeAll(): Flow<List<ConflictPairEntity>>

    @Query("SELECT * FROM conflicts")
    suspend fun getAll(): List<ConflictPairEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(pair: ConflictPairEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(pairs: List<ConflictPairEntity>)

    @Query("DELETE FROM conflicts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM conflicts")
    suspend fun deleteAll()
}
