package com.foldworkout.app

import android.app.Application
import com.foldworkout.app.data.local.AppDatabase

class FoldWorkoutApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
}
