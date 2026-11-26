package com.ibraprogram.qitv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebErrorMapperTest {
    @Test fun http403() = assertEquals(WebError.FORBIDDEN, WebErrorMapper.fromHttpStatus(403))
    @Test fun http404() = assertEquals(WebError.NOT_FOUND, WebErrorMapper.fromHttpStatus(404))
    @Test fun http502() = assertEquals(WebError.BAD_GATEWAY, WebErrorMapper.fromHttpStatus(502))
    @Test fun http503() = assertEquals(WebError.UNAVAILABLE, WebErrorMapper.fromHttpStatus(503))
    @Test fun http200() = assertNull(WebErrorMapper.fromHttpStatus(200))
    @Test fun offline() = assertEquals(WebError.NO_INTERNET, WebErrorMapper.fromNetworkError(WebErrorMapper.ERROR_TIMEOUT, online = false))
    @Test fun timeout() = assertEquals(WebError.TIMEOUT, WebErrorMapper.fromNetworkError(WebErrorMapper.ERROR_TIMEOUT, online = true))
    @Test fun ssl() = assertEquals(WebError.SSL, WebErrorMapper.fromNetworkError(WebErrorMapper.ERROR_FAILED_SSL_HANDSHAKE, online = true))
    @Test fun hostLookup() = assertEquals(WebError.UNAVAILABLE, WebErrorMapper.fromNetworkError(WebErrorMapper.ERROR_HOST_LOOKUP, online = true))

    @Test fun zoomFillsWideScreenWithoutStretch() {
        // 21:9 screen, 16:9 video: scale up uniformly so the width is filled.
        val s = VideoFit.scaleFor(VideoFit.ZOOM, 2520, 1080)
        assertEquals(2520f / 1080f / (16f / 9f), s, 0.001f)
    }
    @Test fun fitNeverScales() = assertEquals(1f, VideoFit.scaleFor(VideoFit.FIT, 2520, 1080), 0f)
    @Test fun matchingAspectNoZoom() = assertEquals(1f, VideoFit.scaleFor(VideoFit.ZOOM, 1920, 1080), 0.001f)
    @Test fun zeroSizeSafe() = assertEquals(1f, VideoFit.scaleFor(VideoFit.ZOOM, 0, 0), 0f)
}
