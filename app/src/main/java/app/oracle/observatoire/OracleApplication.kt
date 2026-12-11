package app.oracle.observatoire

import android.app.Application
import app.oracle.observatoire.data.sync.ContentSyncManager

class OracleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ContentSyncManager.schedulePeriodicSync(this)
    }
}
