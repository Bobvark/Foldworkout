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
import com.foldworkout.app.data.local.dao.WorkoutAlarmDao
import com.foldworkout.app.data.local.dao.WorkoutLogDao
import com.foldworkout.app.data.local.entity.AppSettingsEntity
import com.foldworkout.app.data.local.entity.ConflictPairEntity
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.data.local.entity.PlannedWorkoutEntity
import com.foldworkout.app.data.local.entity.WorkoutAlarmEntity
import com.foldworkout.app.data.local.entity.WorkoutLogEntity

@Database(
    entities = [
        ExerciseBaselineEntity::class,
        WorkoutLogEntity::class,
        ConflictPairEntity::class,
        PlannedWorkoutEntity::class,
        AppSettingsEntity::class,
        WorkoutAlarmEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseBaselineDao(): ExerciseBaselineDao
    abstract fun workoutLogDao(): WorkoutLogDao
    abstract fun conflictDao(): ConflictDao
    abstract fun plannedWorkoutDao(): PlannedWorkoutDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun workoutAlarmDao(): WorkoutAlarmDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN cardioTargetSeconds INTEGER NOT NULL DEFAULT 600")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS workout_alarms (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "hour INTEGER NOT NULL, " +
                        "minute INTEGER NOT NULL, " +
                        "daysCsv TEXT NOT NULL, " +
                        "label TEXT NOT NULL, " +
                        "enabled INTEGER NOT NULL)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN preferredMusicPackage TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "fold_workout.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }
        }
    }
}
