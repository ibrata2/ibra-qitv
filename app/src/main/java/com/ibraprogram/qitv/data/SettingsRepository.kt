package com.ibraprogram.qitv.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.ibraprogram.qitv.domain.DeviceProfile
import com.ibraprogram.qitv.domain.DeviceProfileResolver
import com.ibraprogram.qitv.domain.VideoFit

/** Single place that reads and writes user settings (keys match res/xml/preferences.xml). */
class SettingsRepository(context: Context) {

    val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    var language: String
        get() = prefs.getString(KEY_LANGUAGE, "ar") ?: "ar"
        set(v) = prefs.edit { putString(KEY_LANGUAGE, v) }

    val darkTheme: Boolean get() = prefs.getBoolean(KEY_DARK, true)

    val profile: DeviceProfile get() = DeviceProfile.fromKey(prefs.getString(KEY_PROFILE, "auto"))

    /** "auto", "landscape" or "portrait". */
    val orientation: String get() = prefs.getString(KEY_ORIENTATION, "auto") ?: "auto"

    val uiScale: Int get() = DeviceProfileResolver.clampScale(prefs.getInt(KEY_SCALE, 100))

    val videoFit: VideoFit get() = VideoFit.fromKey(prefs.getString(KEY_VIDEO_FIT, "auto"))

    val restoreLastPage: Boolean get() = prefs.getBoolean(KEY_RESTORE, true)

    var lastUrl: String?
        get() = prefs.getString(KEY_LAST_URL, null)
        set(v) = prefs.edit { putString(KEY_LAST_URL, v) }

    var safetyNoticeAccepted: Boolean
        get() = prefs.getBoolean(KEY_SAFETY_ACCEPTED, false)
        set(v) = prefs.edit { putBoolean(KEY_SAFETY_ACCEPTED, v) }

    fun resetToDefaults() {
        val accepted = safetyNoticeAccepted
        prefs.edit {
            clear()
            putBoolean(KEY_SAFETY_ACCEPTED, accepted)
        }
    }

    companion object {
        const val KEY_LANGUAGE = "language"
        const val KEY_DARK = "dark_theme"
        const val KEY_PROFILE = "display_profile"
        const val KEY_ORIENTATION = "orientation"
        const val KEY_SCALE = "ui_scale"
        const val KEY_VIDEO_FIT = "video_fit"
        const val KEY_RESTORE = "restore_last_page"
        const val KEY_LAST_URL = "last_url"
        const val KEY_SAFETY_ACCEPTED = "safety_notice_accepted"
    }
}
