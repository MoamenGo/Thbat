package com.moamen.thabat

import android.app.Application
import com.moamen.thabat.data.Repository
import com.moamen.thabat.data.ThabatDb
import com.moamen.thabat.notify.PrayerScheduler

class ThabatApp : Application() {
    lateinit var repository: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = Repository(ThabatDb.get(this))
        PrayerScheduler.createChannel(this)
    }
}
