package com.moamen.thabat

import android.app.Application
import com.moamen.thabat.data.Repository
import com.moamen.thabat.data.ThabatDb
import com.moamen.thabat.notify.PrayerScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ThabatApp : Application() {
    lateinit var repository: Repository
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun seedBooks() {
        val json = assets.open("books.json").use { it.readBytes().decodeToString() }
        repository.ensureSeedBooks(json)
    }

    override fun onCreate() {
        super.onCreate()
        repository = Repository(ThabatDb.get(this))
        PrayerScheduler.createChannel(this)
        appScope.launch {
            repository.ensureAdhkarHabits()
            seedBooks()
        }
    }
}
