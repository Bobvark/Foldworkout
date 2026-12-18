package com.foldworkout.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.foldworkout.app.data.local.dao.AppSettingsDao
import com.foldworkout.app.data.local.dao.ConflictDao
import com.foldworkout.app.data.local.dao.ExerciseBaselineDao
import com.foldworkout.app.data.local.dao.PlannedWorkoutDao
import com.foldworkout.app.data.local.dao.WorkoutLogDao
import com.foldworkout.app.data.local.entity.AppSettingsEntity
import com.foldworkout.app.data.local.entity.ConflictPairEntity
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.data.local.entity.PlannedWorkoutEntity
import com.foldworkout.app.data.local.entity.WorkoutLogEntity

@Database(
    entities = [
        ExerciseBaselineEntity::class,
        WorkoutLogEntity::class,
        ConflictPairEntity::class,
        PlannedWorkoutEntity::class,
        AppSettingsEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseBaselineDao(): ExerciseBaselineDao
    abstract fun workoutLogDao(): WorkoutLogDao
    abstract fun conflictDao(): ConflictDao
    abstract fun plannedWorkoutDao(): PlannedWorkoutDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN cardioTargetSeconds INTEGER NOT NULL DEFAULT 600")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "fold_workout.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
