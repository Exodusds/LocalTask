package com.localtask.app

import android.app.Application
import com.localtask.app.data.AppDatabase
import com.localtask.app.data.Repository
import com.localtask.app.data.Settings
import com.localtask.app.work.RolloverWorker

class LocalTaskApp : Application() {
    val repository by lazy { Repository(AppDatabase.create(this), Settings(this)) }

    override fun onCreate() {
        super.onCreate()
        RolloverWorker.schedule(this)
    }
}
