package com.ibraprogram.qitv.ui.main

import android.view.View
import androidx.lifecycle.ViewModel
import com.ibraprogram.qitv.domain.DeviceProfile
import com.ibraprogram.qitv.domain.WebError

enum class InputMode { TOUCH, MOUSE, KEYBOARD, REMOTE }

/** Screen state that must survive configuration changes. The WebView itself stays in the activity. */
class MainViewModel : ViewModel() {
    var profile: DeviceProfile = DeviceProfile.MOBILE
    var error: WebError? = null
    var errorFromHttp: Boolean = false
    var immersive: Boolean = false
    var railOpen: Boolean = false
    var lastFocusedRailId: Int = View.NO_ID
    var inputMode: InputMode = InputMode.TOUCH
    var settingsSnapshot: String = ""
    var lastBackPress: Long = 0L
}
