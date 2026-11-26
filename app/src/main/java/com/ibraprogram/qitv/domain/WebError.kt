package com.ibraprogram.qitv.domain

enum class WebError {
    NO_INTERNET, UNAVAILABLE, FORBIDDEN, NOT_FOUND, BAD_GATEWAY, TIMEOUT, SSL, VIDEO, SECURITY
}

/** Maps raw WebView signals to the native error screens. Codes mirror WebViewClient.ERROR_*. */
object WebErrorMapper {
    const val ERROR_HOST_LOOKUP = -2
    const val ERROR_CONNECT = -6
    const val ERROR_TIMEOUT = -8
    const val ERROR_FAILED_SSL_HANDSHAKE = -11

    fun fromHttpStatus(status: Int): WebError? = when (status) {
        403 -> WebError.FORBIDDEN
        404 -> WebError.NOT_FOUND
        502 -> WebError.BAD_GATEWAY
        in 500..599 -> WebError.UNAVAILABLE
        else -> null
    }

    fun fromNetworkError(code: Int, online: Boolean): WebError = when {
        !online -> WebError.NO_INTERNET
        code == ERROR_TIMEOUT -> WebError.TIMEOUT
        code == ERROR_FAILED_SSL_HANDSHAKE -> WebError.SSL
        code == ERROR_HOST_LOOKUP || code == ERROR_CONNECT -> WebError.UNAVAILABLE
        else -> WebError.UNAVAILABLE
    }
}

enum class VideoFit(val key: String) {
    AUTO("auto"), FIT("fit"), ORIGINAL("original"), ZOOM("zoom"), FULLSCREEN("fullscreen");

    companion object {
        fun fromKey(key: String?): VideoFit = entries.firstOrNull { it.key == key } ?: AUTO

        /**
         * Scale for the fullscreen video surface. The website player already letterboxes
         * correctly, so only ZOOM changes anything: it fills the screen by cropping the edges
         * of a 16:9 picture, never by stretching it.
         */
        fun scaleFor(fit: VideoFit, screenW: Int, screenH: Int, contentAspect: Float = 16f / 9f): Float {
            if (fit != ZOOM || screenW <= 0 || screenH <= 0) return 1f
            val screenAspect = screenW.toFloat() / screenH
            return if (screenAspect > contentAspect) screenAspect / contentAspect else contentAspect / screenAspect
        }
    }
}
