package com.ibraprogram.qitv.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ibraprogram.qitv.BuildConfig
import com.ibraprogram.qitv.QitvApp
import com.ibraprogram.qitv.R
import com.ibraprogram.qitv.core.AppConfig
import com.ibraprogram.qitv.data.SettingsRepository

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_settings)
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }
        val content = findViewById<android.view.View>(R.id.settingsRoot)
        ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(left = b.left, top = b.top, right = b.right, bottom = b.bottom)
            insets
        }
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.settingsContainer, SettingsFragment())
                .commit()
        }
    }
}

class SettingsFragment : PreferenceFragmentCompat(), SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var repo: SettingsRepository

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)
        repo = SettingsRepository(requireContext())

        findPreference<Preference>("version")?.summary = BuildConfig.VERSION_NAME
        link("site", AppConfig.DEVELOPER_SITE)
        link("telegram", AppConfig.TELEGRAM)
        link("tiktok", AppConfig.TIKTOK)
        link("github", AppConfig.GITHUB_REPO)
        link("check_update", AppConfig.GITHUB_RELEASES)

        findPreference<Preference>("clear_cache")?.setOnPreferenceClickListener {
            WebView(requireContext()).apply { clearCache(true); destroy() }
            toast(R.string.cleared_cache)
            true
        }
        findPreference<Preference>("clear_cookies")?.setOnPreferenceClickListener {
            confirm(R.string.clear_cookies_confirm) {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
                repo.lastUrl = null
                toast(R.string.cleared_cookies)
            }
            true
        }
        findPreference<Preference>("reset_defaults")?.setOnPreferenceClickListener {
            confirm(R.string.reset_confirm) {
                repo.resetToDefaults()
                toast(R.string.reset_done)
                QitvApp.applyTheme(true)
                QitvApp.applyLanguage("ar")
                activity?.recreate()
            }
            true
        }
    }

    override fun onResume() {
        super.onResume()
        preferenceManager.sharedPreferences?.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onPause() {
        preferenceManager.sharedPreferences?.unregisterOnSharedPreferenceChangeListener(this)
        super.onPause()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        when (key) {
            SettingsRepository.KEY_LANGUAGE -> QitvApp.applyLanguage(repo.language)
            SettingsRepository.KEY_DARK -> QitvApp.applyTheme(repo.darkTheme)
        }
    }

    private fun link(key: String, url: String) {
        findPreference<Preference>(key)?.setOnPreferenceClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
            } catch (e: ActivityNotFoundException) {
                toast(R.string.no_app_for_link)
            }
            true
        }
    }

    private fun confirm(message: Int, action: () -> Unit) {
        MaterialAlertDialogBuilder(requireContext())
            .setMessage(message)
            .setPositiveButton(R.string.action_continue) { _, _ -> action() }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun toast(res: Int) = Toast.makeText(requireContext(), res, Toast.LENGTH_SHORT).show()
}
