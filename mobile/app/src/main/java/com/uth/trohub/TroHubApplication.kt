package com.uth.trohub

import android.app.Application
import android.content.pm.ApplicationInfo
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.data.network.RetrofitClient
import com.uth.trohub.data.repository.RepositoryProvider
import com.uth.trohub.data.sync.NetworkMonitor
import com.uth.trohub.data.sync.SyncScheduler

class TroHubApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        TokenManager.init(this)
        RetrofitClient.setHttpLogging((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0)
        NetworkMonitor.init(this)
        RepositoryProvider.init(this)
        SyncScheduler.schedulePeriodicSync(this)
    }
}