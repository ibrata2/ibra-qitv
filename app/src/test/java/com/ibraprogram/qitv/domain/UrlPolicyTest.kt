package com.ibraprogram.qitv.domain

import com.ibraprogram.qitv.domain.UrlPolicy.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlPolicyTest {
    private val host = "wolfin.app"
    private fun d(url: String?) = UrlPolicy.decide(url, host)

    @Test fun httpsSiteLoadsInApp() = assertEquals(Decision.LOAD_IN_APP, d("https://wolfin.app/tv"))
    @Test fun subdomainLoadsInApp() = assertEquals(Decision.LOAD_IN_APP, d("https://cdn.wolfin.app/x"))
    @Test fun plainHttpOnSiteIsBlocked() = assertEquals(Decision.BLOCK, d("http://wolfin.app/tv"))
    @Test fun lookalikeHostIsExternal() = assertEquals(Decision.OPEN_EXTERNALLY, d("https://wolfin.app.evil.com/"))
    @Test fun suffixTrickIsExternal() = assertEquals(Decision.OPEN_EXTERNALLY, d("https://notwolfin.app/"))
    @Test fun otherSiteIsExternal() = assertEquals(Decision.OPEN_EXTERNALLY, d("https://example.com"))
    @Test fun fileSchemeBlocked() = assertEquals(Decision.BLOCK, d("file:///sdcard/a.html"))
    @Test fun javascriptSchemeBlocked() = assertEquals(Decision.BLOCK, d("javascript:alert(1)"))
    @Test fun intentSchemeBlocked() = assertEquals(Decision.BLOCK, d("intent://x#Intent;end"))
    @Test fun contentSchemeBlocked() = assertEquals(Decision.BLOCK, d("content://x/y"))
    @Test fun emptyBlocked() = assertEquals(Decision.BLOCK, d(""))
    @Test fun nullBlocked() = assertEquals(Decision.BLOCK, d(null))
    @Test fun telIsExternal() = assertEquals(Decision.OPEN_EXTERNALLY, d("tel:07700000000"))

    @Test fun restorable() {
        assertTrue(UrlPolicy.isRestorable("https://wolfin.app/tv/live", host))
        assertFalse(UrlPolicy.isRestorable("https://example.com", host))
    }
}
