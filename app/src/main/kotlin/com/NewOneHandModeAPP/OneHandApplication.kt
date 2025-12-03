package com.NewOneHandModeAPP

import android.app.Application
import android.content.Context
import android.content.res.Configuration

class OneHandApplication : Application() {

    private lateinit var languageManager: LanguageManager

    override fun onCreate() {
        super.onCreate()
        languageManager = LanguageManager.getInstance()
        languageManager.initializeLanguage(this)
    }

    override fun attachBaseContext(base: Context?) {
        super.attachBaseContext(base)
        // This is important for applying language changes to the context
        // before any activities are created.
        languageManager = LanguageManager.getInstance()
        languageManager.initializeLanguage(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        languageManager.initializeLanguage(this) // Re-apply language on config changes
    }
}


