package com.foldworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "conflicts",
    indices = [Index(value = ["exerciseA", "exerciseB"], unique = true)]
)
data class ConflictPairEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseA: String,
    val exerciseB: String
) {
    companion object {
        fun normalized(first: String, second: String): ConflictPairEntity {
            return if (first <= second) {
                ConflictPairEntity(exerciseA = first, exerciseB = second)
            } else {
                ConflictPairEntity(exerciseA = second, exerciseB = first)
            }
        }
    }
}
