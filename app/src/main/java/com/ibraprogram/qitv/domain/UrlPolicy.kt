package com.ibraprogram.qitv.domain

import java.net.URI

/** Decides what happens to every navigation the website asks for. */
object UrlPolicy {

    enum class Decision { LOAD_IN_APP, OPEN_EXTERNALLY, BLOCK }

    fun decide(url: String?, trustedHost: String): Decision {
        if (url.isNullOrBlank()) return Decision.BLOCK
        val uri = try { URI(url.trim()) } catch (e: Exception) { return Decision.BLOCK }
        return when (uri.scheme?.lowercase()) {
            "https" -> if (isTrustedHost(uri.host, trustedHost)) Decision.LOAD_IN_APP else Decision.OPEN_EXTERNALLY
            "http" -> if (isTrustedHost(uri.host, trustedHost)) Decision.BLOCK else Decision.OPEN_EXTERNALLY
            "mailto", "tel" -> Decision.OPEN_EXTERNALLY
            // file:, content:, javascript:, intent:, data: and anything unknown are never followed.
            else -> Decision.BLOCK
        }
    }

    fun isTrustedHost(host: String?, trustedHost: String): Boolean {
        if (host.isNullOrBlank()) return false
        val h = host.lowercase().trimEnd('.')
        val t = trustedHost.lowercase()
        return h == t || h.endsWith(".$t")
    }

    /** Only https pages on the trusted site are worth restoring after a restart. */
    fun isRestorable(url: String?, trustedHost: String): Boolean =
        decide(url, trustedHost) == Decision.LOAD_IN_APP
}
