package com.ibraprogram.qitv.ui.main

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.ibraprogram.qitv.R
import com.ibraprogram.qitv.core.AppConfig
import com.ibraprogram.qitv.data.SettingsRepository
import com.ibraprogram.qitv.domain.DeviceFacts
import com.ibraprogram.qitv.domain.DeviceProfile
import com.ibraprogram.qitv.domain.DeviceProfileResolver
import com.ibraprogram.qitv.domain.UrlPolicy
import com.ibraprogram.qitv.domain.VideoFit
import com.ibraprogram.qitv.domain.WebError
import com.ibraprogram.qitv.domain.WebErrorMapper
import com.ibraprogram.qitv.ui.settings.SettingsActivity
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private val vm: MainViewModel by viewModels()
    private lateinit var settings: SettingsRepository

    private lateinit var root: FrameLayout
    private lateinit var webHolder: FrameLayout
    private lateinit var web: WebView
    private lateinit var progress: LinearProgressIndicator
    private lateinit var gateView: View
    private lateinit var errorView: View
    private lateinit var errorIcon: ImageView
    private lateinit var errorTitle: TextView
    private lateinit var errorMessage: TextView
    private lateinit var errorRetry: MaterialButton
    private lateinit var errorShowPage: MaterialButton
    private lateinit var rail: LinearLayout
    private lateinit var railHandle: ImageButton
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var railButtons: List<ImageButton>

    private var webDead = false
    private var customView: View? = null
    private var customCallback: WebChromeClient.CustomViewCallback? = null
    private var pageError = false
    private var systemInsets = WindowInsetsCompat.Builder().build()

    private val handler = Handler(Looper.getMainLooper())
    private val autoHideRail = Runnable { if (vm.railOpen && vm.inputMode != InputMode.REMOTE) toggleRail(false) }
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    // ---------------------------------------------------------------- lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setOnExitAnimationListener { provider ->
            provider.view.animate().alpha(0f).setDuration(220L).withEndAction { provider.remove() }.start()
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)
        settings = SettingsRepository(this)
        bindViews()
        setupInsets()
        setupRail()
        setupErrorScreen()
        setupWebView()
        registerNetworkWatcher()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handleBack()
        })

        applySettings(force = true)
        vm.error?.let { showError(it, vm.errorFromHttp) }
        if (vm.railOpen) showRail(animate = false)

        if (settings.safetyNoticeAccepted) {
            loadInitial(savedInstanceState)
        } else {
            gateView.isVisible = true
            findViewById<View>(R.id.gateContinue).apply {
                setOnClickListener { showSafetyNotice(savedInstanceState) }
                requestFocus()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!webDead) web.resumeTimers()
    }

    override fun onResume() {
        super.onResume()
        if (!webDead) web.onResume()
        applySettings(force = false)
    }

    override fun onPause() {
        if (!webDead) {
            web.onPause()
            rememberUrl(web.url)
        }
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onStop() {
        if (!webDead) web.pauseTimers()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!webDead) web.saveState(outState)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        networkCallback?.let {
            runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it) }
        }
        if (!webDead) {
            web.stopLoading()
            (web.parent as? ViewGroup)?.removeView(web)
            web.destroy()
        }
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The window was resized, rotated or moved to another display: adapt without reloading.
        applySettings(force = true)
        customView?.let { root.post { applyVideoFit() } }
    }

    // ---------------------------------------------------------------- setup

    private fun bindViews() {
        root = findViewById(R.id.root)
        webHolder = findViewById(R.id.webHolder)
        web = findViewById(R.id.web)
        progress = findViewById(R.id.progress)
        gateView = findViewById(R.id.gateView)
        errorView = findViewById(R.id.errorView)
        errorIcon = findViewById(R.id.errorIcon)
        errorTitle = findViewById(R.id.errorTitle)
        errorMessage = findViewById(R.id.errorMessage)
        errorRetry = findViewById(R.id.errorRetry)
        errorShowPage = findViewById(R.id.errorShowPage)
        rail = findViewById(R.id.rail)
        railHandle = findViewById(R.id.railHandle)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)
        railButtons = listOf(
            R.id.btnHome, R.id.btnBack, R.id.btnForward, R.id.btnRefresh,
            R.id.btnFullscreen, R.id.btnSettings, R.id.btnExit,
        ).map { findViewById(it) }
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            systemInsets = insets
            layoutForInsets()
            insets
        }
    }

    /** Keeps content out of system bars and display cutouts; adds overscan margins on TV. */
    private fun layoutForInsets() {
        val bars = systemInsets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        if (vm.immersive || customView != null) {
            webHolder.updatePadding(0, 0, 0, 0)
        } else {
            webHolder.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
        }
        val overscanH = if (vm.profile == DeviceProfile.TV) dp(48) else 0
        val overscanV = if (vm.profile == DeviceProfile.TV) dp(27) else 0
        val startInset = if (isRtl()) bars.right else bars.left
        rail.updateLayoutParams<FrameLayout.LayoutParams> {
            marginStart = dp(12) + startInset + overscanH
        }
        railHandle.updateLayoutParams<FrameLayout.LayoutParams> {
            marginStart = dp(10) + startInset + overscanH
            topMargin = dp(10) + bars.top + overscanV
        }
    }

    private fun setupRail() {
        railHandle.setOnClickListener { toggleRail(!vm.railOpen) }
        val actions: Map<Int, () -> Unit> = mapOf<Int, () -> Unit>(
            R.id.btnHome to { loadHome() },
            R.id.btnBack to { if (web.canGoBack()) web.goBack() },
            R.id.btnForward to { if (web.canGoForward()) web.goForward() },
            R.id.btnRefresh to { reloadOrRetry() },
            R.id.btnFullscreen to { toggleImmersive() },
            R.id.btnSettings to { startActivity(Intent(this, SettingsActivity::class.java)) },
            R.id.btnExit to { finishAndRemoveTask() },
        )
        railButtons.forEach { button ->
            button.setOnClickListener {
                val keepOpen = button.id == R.id.btnBack || button.id == R.id.btnForward
                actions[button.id]?.invoke()
                if (!keepOpen) toggleRail(false) else scheduleRailAutoHide()
            }
            button.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    vm.lastFocusedRailId = v.id
                    scheduleRailAutoHide()
                }
            }
            button.tooltipText = button.contentDescription
        }
        railHandle.tooltipText = railHandle.contentDescription
    }

    private fun setupErrorScreen() {
        errorRetry.setOnClickListener { reloadOrRetry() }
        findViewById<View>(R.id.errorBack).setOnClickListener {
            hideError()
            if (web.canGoBack()) web.goBack() else loadHome()
        }
        errorShowPage.setOnClickListener { hideError(); web.requestFocus() }
        findViewById<View>(R.id.errorExit).setOnClickListener { finishAndRemoveTask() }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        with(web.settings) {
            javaScriptEnabled = true            // the site's player needs it
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
            // Hardening: no local files, no content providers, no mixed content, no pop-up windows.
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            safeBrowsingEnabled = true
            setGeolocationEnabled(false)
            // The user agent is left untouched: nothing is spoofed.
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, false)   // first-party cookies only
        }
        web.isVerticalScrollBarEnabled = true
        web.setDownloadListener { _, _, _, _, _ -> toast(R.string.download_blocked) }
        web.webViewClient = QitvWebViewClient()
        web.webChromeClient = QitvChromeClient()
    }

    private fun registerNetworkWatcher() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                handler.post {
                    if (vm.error == WebError.NO_INTERNET && settings.safetyNoticeAccepted) reloadOrRetry()
                }
            }
        }
        if (runCatching { cm.registerDefaultNetworkCallback(cb) }.isSuccess) networkCallback = cb
    }

    // ---------------------------------------------------------------- loading

    private fun showSafetyNotice(savedInstanceState: Bundle?) {
        MaterialAlertDialogBuilder(this)
            .setIcon(R.drawable.ic_shield)
            .setTitle(R.string.safety_title)
            .setMessage(R.string.safety_message)
            .setPositiveButton(R.string.safety_accept) { _, _ ->
                settings.safetyNoticeAccepted = true
                gateView.isVisible = false
                loadInitial(savedInstanceState)
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun loadInitial(savedInstanceState: Bundle?) {
        if (savedInstanceState != null && web.restoreState(savedInstanceState) != null) return
        val last = settings.lastUrl
        val url = if (settings.restoreLastPage && UrlPolicy.isRestorable(last, AppConfig.TRUSTED_HOST)) last!!
        else AppConfig.HOME_URL
        web.loadUrl(url)
        web.requestFocus()
        maybeShowTvHint()
    }

    private fun loadHome() {
        hideError()
        web.loadUrl(AppConfig.HOME_URL)
    }

    private fun reloadOrRetry() {
        if (!settings.safetyNoticeAccepted) return
        hideError()
        val url = web.url
        if (url.isNullOrBlank() || url == "about:blank") loadHome() else web.reload()
    }

    private fun rememberUrl(url: String?) {
        if (UrlPolicy.isRestorable(url, AppConfig.TRUSTED_HOST)) settings.lastUrl = url
    }

    private fun isOnline(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun openExternally(url: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.external_link_title)
            .setMessage(getString(R.string.external_link_message, url))
            .setPositiveButton(R.string.action_open) { _, _ -> launchUri(url) }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun launchUri(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (e: ActivityNotFoundException) {
            toast(R.string.no_app_for_link)
        }
    }

    // ---------------------------------------------------------------- errors

    private fun showError(error: WebError, fromHttp: Boolean = false) {
        vm.error = error
        vm.errorFromHttp = fromHttp
        pageError = true
        val (title, message, icon) = when (error) {
            WebError.NO_INTERNET -> Triple(R.string.err_no_internet_title, R.string.err_no_internet_msg, R.drawable.ic_wifi_off)
            WebError.UNAVAILABLE -> Triple(R.string.err_unavailable_title, R.string.err_unavailable_msg, R.drawable.ic_error)
            WebError.FORBIDDEN -> Triple(R.string.err_403_title, R.string.err_403_msg, R.drawable.ic_shield)
            WebError.NOT_FOUND -> Triple(R.string.err_404_title, R.string.err_404_msg, R.drawable.ic_error)
            WebError.BAD_GATEWAY -> Triple(R.string.err_502_title, R.string.err_502_msg, R.drawable.ic_error)
            WebError.TIMEOUT -> Triple(R.string.err_timeout_title, R.string.err_timeout_msg, R.drawable.ic_error)
            WebError.SSL -> Triple(R.string.err_ssl_title, R.string.err_ssl_msg, R.drawable.ic_shield)
            WebError.VIDEO -> Triple(R.string.err_video_title, R.string.err_video_msg, R.drawable.ic_error)
            WebError.SECURITY -> Triple(R.string.err_security_title, R.string.err_security_msg, R.drawable.ic_shield)
        }
        errorTitle.setText(title)
        errorMessage.setText(message)
        errorIcon.setImageResource(icon)
        errorShowPage.isVisible = fromHttp
        errorView.isVisible = true
        progress.isVisible = false
        if (!vm.railOpen) errorRetry.requestFocus()
    }

    private fun hideError() {
        vm.error = null
        vm.errorFromHttp = false
        pageError = false
        errorView.isVisible = false
    }

    // ---------------------------------------------------------------- settings & profiles

    private fun collectFacts(): DeviceFacts {
        val config = resources.configuration
        val uiType = config.uiMode and Configuration.UI_MODE_TYPE_MASK
        val pm = packageManager
        val hasMouse = InputDevice.getDeviceIds().any { id ->
            InputDevice.getDevice(id)?.let { d -> !d.isVirtual && d.supportsSource(InputDevice.SOURCE_MOUSE) } == true
        }
        return DeviceFacts(
            isTelevisionUiMode = uiType == Configuration.UI_MODE_TYPE_TELEVISION,
            hasLeanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK),
            isCarUiMode = uiType == Configuration.UI_MODE_TYPE_CAR,
            hasAutomotive = pm.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE),
            isDesktopMode = pm.hasSystemFeature("android.hardware.type.pc"),
            hasMouse = hasMouse,
            hasTouchscreen = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN),
            smallestWidthDp = config.smallestScreenWidthDp,
            widthDp = config.screenWidthDp,
            heightDp = config.screenHeightDp,
        )
    }

    private fun snapshot(): String = listOf(
        settings.profile.key, settings.uiScale, settings.orientation, settings.videoFit.key,
        resources.configuration.screenWidthDp, resources.configuration.screenHeightDp,
    ).joinToString("|")

    /** Re-reads settings and adapts the whole screen. Never reloads the page. */
    private fun applySettings(force: Boolean) {
        val snap = snapshot()
        if (!force && snap == vm.settingsSnapshot) return
        vm.settingsSnapshot = snap

        vm.profile = DeviceProfileResolver.resolve(settings.profile, collectFacts())
        val scale = settings.uiScale
        if (!webDead) web.settings.textZoom = scale

        val factor = DeviceProfileResolver.controlScale(vm.profile) * scale / 100f
        val size = (resources.getDimension(R.dimen.rail_button) * factor).roundToInt()
        val pad = (resources.getDimension(R.dimen.rail_icon_padding) * factor).roundToInt()
        (railButtons + railHandle).forEach { b ->
            b.updateLayoutParams<ViewGroup.LayoutParams> { width = size; height = size }
            b.setPadding(pad, pad, pad, pad)
        }

        // TV and car screens stay on while the app is in front (no screensaver over live TV).
        val keepOn = vm.profile == DeviceProfile.TV || vm.profile == DeviceProfile.CAR || customView != null
        if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        applyOrientation()
        applyInputLook()
        applySystemBars()
        root.requestApplyInsets()
        layoutForInsets()
    }

    private fun applyOrientation() {
        requestedOrientation = when {
            settings.orientation == "landscape" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            settings.orientation == "portrait" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            customView != null -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            DeviceProfileResolver.prefersLandscape(vm.profile) -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun applySystemBars() {
        val controller = WindowInsetsControllerCompat(window, root)
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
        if (vm.immersive || customView != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun toggleImmersive(force: Boolean? = null) {
        vm.immersive = force ?: !vm.immersive
        applySystemBars()
        layoutForInsets()
    }

    private fun maybeShowTvHint() {
        if (vm.profile != DeviceProfile.TV && vm.profile != DeviceProfile.CAR) return
        if (settings.prefs.getBoolean(KEY_TV_HINT, false)) return
        settings.prefs.edit { putBoolean(KEY_TV_HINT, true) }
        Toast.makeText(this, R.string.tv_menu_hint, Toast.LENGTH_LONG).show()
    }

    // ---------------------------------------------------------------- control rail

    private fun toggleRail(open: Boolean) {
        if (open == vm.railOpen && rail.isVisible == open) return
        vm.railOpen = open
        if (open) showRail(animate = true) else hideRail()
    }

    private fun showRail(animate: Boolean) {
        if (customView != null) return
        updateNavButtons()
        rail.isVisible = true
        railHandle.isVisible = false
        if (animate) {
            val dir = if (isRtl()) 1f else -1f
            rail.alpha = 0f
            rail.translationX = dir * dp(24)
            rail.animate().alpha(1f).translationX(0f).setDuration(180L).start()
        }
        val target = railButtons.firstOrNull { it.id == vm.lastFocusedRailId } ?: railButtons.first()
        target.requestFocus()
        scheduleRailAutoHide()
    }

    private fun hideRail() {
        handler.removeCallbacks(autoHideRail)
        rail.animate().cancel()
        rail.isVisible = false
        railHandle.isVisible = customView == null
        if (errorView.isVisible) errorRetry.requestFocus() else web.requestFocus()
    }

    private fun scheduleRailAutoHide() {
        handler.removeCallbacks(autoHideRail)
        if (vm.inputMode != InputMode.REMOTE) handler.postDelayed(autoHideRail, 7000L)
    }

    private fun updateNavButtons() {
        if (webDead) return
        findViewById<View>(R.id.btnBack).alpha = if (web.canGoBack()) 1f else 0.4f
        findViewById<View>(R.id.btnForward).alpha = if (web.canGoForward()) 1f else 0.4f
    }

    // ---------------------------------------------------------------- video fullscreen

    private fun requestVideoFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (vm.profile == DeviceProfile.CAR) {
            // Parked-only viewing on car displays. Android Automotive enforces its own
            // driving restrictions on top of this; nothing here bypasses them.
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.car_parked_title)
                .setMessage(R.string.car_parked_message)
                .setPositiveButton(R.string.car_parked_yes) { _, _ -> enterVideoFullscreen(view, callback) }
                .setNegativeButton(R.string.action_cancel) { _, _ -> callback.onCustomViewHidden() }
                .setOnCancelListener { callback.onCustomViewHidden() }
                .show()
        } else {
            enterVideoFullscreen(view, callback)
        }
    }

    private fun enterVideoFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (customView != null) {
            callback.onCustomViewHidden()
            return
        }
        customView = view
        customCallback = callback
        if (vm.railOpen) { vm.railOpen = false; hideRail() }
        railHandle.isVisible = false
        fullscreenContainer.addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER)
        )
        fullscreenContainer.isVisible = true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applySystemBars()
        applyOrientation()
        layoutForInsets()
        fullscreenContainer.post { applyVideoFit() }
        view.isFocusable = true
        view.requestFocus()
    }

    private fun exitVideoFullscreen() {
        val view = customView ?: return
        val cb = customCallback
        customView = null
        customCallback = null
        fullscreenContainer.removeView(view)
        fullscreenContainer.isVisible = false
        cb?.onCustomViewHidden()
        applySettings(force = true)   // restores orientation, bars, keep-screen-on
        railHandle.isVisible = !vm.railOpen
        web.requestFocus()
    }

    /** Keeps proportions: only "Zoom to fill" crops; nothing is ever stretched. */
    private fun applyVideoFit() {
        val view = customView ?: return
        val scale = VideoFit.scaleFor(settings.videoFit, fullscreenContainer.width, fullscreenContainer.height)
        view.scaleX = scale
        view.scaleY = scale
    }

    // ---------------------------------------------------------------- input

    private fun handleBack() {
        when {
            customView != null -> exitVideoFullscreen()
            vm.railOpen -> toggleRail(false)
            !settings.safetyNoticeAccepted -> finishAndRemoveTask()
            errorView.isVisible && !webDead && web.canGoBack() -> { hideError(); web.goBack() }
            !errorView.isVisible && !webDead && web.canGoBack() -> web.goBack()
            vm.immersive -> toggleImmersive(false)
            else -> {
                val now = System.currentTimeMillis()
                if (now - vm.lastBackPress < 2000L) finishAndRemoveTask()
                else {
                    vm.lastBackPress = now
                    toast(R.string.press_back_again)
                }
            }
        }
    }

    private fun setInputMode(mode: InputMode) {
        if (vm.inputMode == mode) return
        vm.inputMode = mode
        applyInputLook()
        if (vm.railOpen) scheduleRailAutoHide()
    }

    /** Adapts to the last-used input: remote/keyboard get a solid, focusable handle. */
    private fun applyInputLook() {
        railHandle.alpha = when (vm.inputMode) {
            InputMode.REMOTE, InputMode.KEYBOARD -> 1f
            InputMode.TOUCH -> 0.85f
            InputMode.MOUSE -> 0.7f
        }
        railHandle.isFocusable = true
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            setInputMode(if (ev.getToolType(0) == MotionEvent.TOOL_TYPE_MOUSE) InputMode.MOUSE else InputMode.TOUCH)
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (ev.isFromSource(InputDevice.SOURCE_MOUSE)) setInputMode(InputMode.MOUSE)
        // Rotary controllers on car head units: move focus in the menu, scroll the page otherwise.
        if (ev.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER) && ev.action == MotionEvent.ACTION_SCROLL) {
            setInputMode(InputMode.REMOTE)
            val delta = -ev.getAxisValue(MotionEvent.AXIS_SCROLL)
            if (vm.railOpen) {
                currentFocus?.focusSearch(if (delta > 0) View.FOCUS_DOWN else View.FOCUS_UP)?.requestFocus()
            } else if (!webDead && customView == null) {
                web.scrollBy(0, (delta * dp(64)).roundToInt())
            }
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    @SuppressLint("InlinedApi") // KEYCODE_REFRESH simply never arrives on Android 8.x
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val keyboard = event.device?.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
        val navKey = code in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER ||
            code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_TAB
        if (event.action == KeyEvent.ACTION_DOWN && (navKey || keyboard)) {
            setInputMode(if (keyboard) InputMode.KEYBOARD else InputMode.REMOTE)
        }

        val handled = code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_F11 ||
            code == KeyEvent.KEYCODE_F5 || code == KeyEvent.KEYCODE_REFRESH || code == KeyEvent.KEYCODE_FORWARD
        if (handled) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                when (code) {
                    KeyEvent.KEYCODE_MENU -> if (settings.safetyNoticeAccepted) toggleRail(!vm.railOpen)
                    KeyEvent.KEYCODE_F11 -> toggleImmersive()
                    KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_REFRESH -> reloadOrRetry()
                    KeyEvent.KEYCODE_FORWARD -> if (!webDead && web.canGoForward()) web.goForward()
                }
            }
            return true
        }
        // Escape leaves fullscreen / closes the menu; otherwise the page receives it.
        if (code == KeyEvent.KEYCODE_ESCAPE && (customView != null || vm.railOpen || vm.immersive)) {
            if (event.action == KeyEvent.ACTION_UP) handleBack()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyLongPress(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && customView == null && settings.safetyNoticeAccepted) {
            toggleRail(true)
            return true
        }
        return super.onKeyLongPress(keyCode, event)
    }

    // ---------------------------------------------------------------- helpers

    private fun isRtl() = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()
    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

    // ---------------------------------------------------------------- web clients

    private inner class QitvWebViewClient : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()
            return when (UrlPolicy.decide(url, AppConfig.TRUSTED_HOST)) {
                UrlPolicy.Decision.LOAD_IN_APP -> false
                UrlPolicy.Decision.OPEN_EXTERNALLY -> {
                    if (request.isForMainFrame) {
                        if (request.hasGesture()) openExternally(url) else toast(R.string.popup_blocked)
                        true
                    } else {
                        false // sub-frames (embedded players) keep the site's normal behaviour
                    }
                }
                UrlPolicy.Decision.BLOCK -> {
                    if (request.isForMainFrame) toast(R.string.link_blocked)
                    true
                }
            }
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            pageError = false
            progress.isVisible = true
        }

        override fun onPageFinished(view: WebView, url: String?) {
            progress.isVisible = false
            if (!pageError && errorView.isVisible && vm.error != null && !vm.errorFromHttp) hideError()
            rememberUrl(url)
            updateNavButtons()
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            rememberUrl(url)
            updateNavButtons()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame) return
            showError(WebErrorMapper.fromNetworkError(error.errorCode, isOnline()))
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (!request.isForMainFrame) return
            WebErrorMapper.fromHttpStatus(response.statusCode)?.let { showError(it, fromHttp = true) }
        }

        @SuppressLint("WebViewClientOnReceivedSslError")
        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel()   // never proceed on a bad certificate
            showError(WebError.SSL)
        }

        @RequiresApi(Build.VERSION_CODES.O_MR1)
        override fun onSafeBrowsingHit(
            view: WebView, request: WebResourceRequest, threatType: Int, callback: SafeBrowsingResponse,
        ) {
            callback.backToSafety(true)
            if (request.isForMainFrame) showError(WebError.SECURITY)
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            // The web engine crashed or was killed for memory: rebuild the screen instead of a black view.
            webDead = true
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
            recreate()
            return true
        }
    }

    private inner class QitvChromeClient : WebChromeClient() {

        override fun onProgressChanged(view: WebView, newProgress: Int) {
            progress.setProgressCompat(newProgress, true)
            progress.isVisible = newProgress in 1..99 && !errorView.isVisible
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            requestVideoFullscreen(view, callback)
        }

        override fun onHideCustomView() {
            exitVideoFullscreen()
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            request.deny()   // no camera, microphone or protected-media identifiers
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback) {
            callback.invoke(origin, false, false)
        }

        override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
            val msg = consoleMessage.message() ?: return false
            if (consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR &&
                (msg.contains("MEDIA_ERR_SRC_NOT_SUPPORTED") || msg.contains("NotSupportedError"))
            ) {
                Toast.makeText(this@MainActivity, R.string.err_video_msg, Toast.LENGTH_LONG).show()
            }
            return false
        }

        override fun getDefaultVideoPoster(): Bitmap =
            Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)   // no grey placeholder before playback
    }

    companion object {
        private const val KEY_TV_HINT = "tv_hint_shown"
    }
}
