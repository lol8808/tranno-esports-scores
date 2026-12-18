package com.example

import android.app.Application
import com.example.data.source.RiotKeyStore

/**
 * Binds the encrypted key store once, before anything can ask for a key.
 *
 * It lives here rather than in the activity because the widget and the notification
 * receivers run without an activity: they build their own source registry, and that
 * registry reads the same key. A store installed only from the activity would leave a
 * widget draw with no key and report Riot as unconfigured.
 */
class NexusApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RiotKeyStore.install(this)
    }
}
