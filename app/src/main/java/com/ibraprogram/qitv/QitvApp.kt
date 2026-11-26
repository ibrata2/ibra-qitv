package com.ibraprogram.qitv

import android.app.Application
import android.webkit.WebView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.ibraprogram.qitv.data.SettingsRepository

class QitvApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val settings = SettingsRepository(this)
        applyLanguage(settings.language)
        applyTheme(settings.darkTheme)
        // Remote debugging of web content only in debug builds.
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
    }

    companion object {
        fun applyLanguage(tag: String) {
            val wanted = LocaleListCompat.forLanguageTags(tag)
            if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != wanted.toLanguageTags()) {
                AppCompatDelegate.setApplicationLocales(wanted)
            }
        }

        fun applyTheme(dark: Boolean) {
            val mode = if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            if (AppCompatDelegate.getDefaultNightMode() != mode) AppCompatDelegate.setDefaultNightMode(mode)
        }
    }
}
