package com.ibraprogram.qitv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileResolverTest {

    private fun facts(
        tv: Boolean = false, leanback: Boolean = false, car: Boolean = false, auto: Boolean = false,
        pc: Boolean = false, mouse: Boolean = false, touch: Boolean = true, sw: Int = 400,
    ) = DeviceFacts(tv, leanback, car, auto, pc, mouse, touch, sw, sw, sw * 2)

    @Test fun phoneIsMobile() = assertEquals(DeviceProfile.MOBILE, DeviceProfileResolver.resolve(DeviceProfile.AUTO, facts()))
    @Test fun wideIsTablet() = assertEquals(DeviceProfile.TABLET, DeviceProfileResolver.resolve(DeviceProfile.AUTO, facts(sw = 720)))
    @Test fun tvUiModeIsTv() = assertEquals(DeviceProfile.TV, DeviceProfileResolver.resolve(DeviceProfile.AUTO, facts(tv = true, sw = 540)))
    @Test fun leanbackBoxWithoutTouchIsTv() = assertEquals(DeviceProfile.TV, DeviceProfileResolver.resolve(DeviceProfile.AUTO, facts(leanback = true, touch = false)))
    @Test fun carUiModeIsCar() = assertEquals(DeviceProfile.CAR, DeviceProfileResolver.resolve(DeviceProfile.AUTO, facts(car = true)))
    @Test fun automotiveIsCar() = assertEquals(DeviceProfile.CAR, DeviceProfileResolver.resolve(DeviceProfile.AUTO, facts(auto = true, tv = true)))
    @Test fun mouseOnlyIsDesktop() = assertEquals(DeviceProfile.DESKTOP, DeviceProfileResolver.resolve(DeviceProfile.AUTO, facts(mouse = true, touch = false, sw = 800)))
    @Test fun pcFeatureIsDesktop() = assertEquals(DeviceProfile.DESKTOP, DeviceProfileResolver.resolve(DeviceProfile.AUTO, facts(pc = true)))
    @Test fun manualChoiceWins() = assertEquals(DeviceProfile.TV, DeviceProfileResolver.resolve(DeviceProfile.TV, facts()))

    @Test fun scaleIsClamped() {
        assertEquals(75, DeviceProfileResolver.clampScale(10))
        assertEquals(200, DeviceProfileResolver.clampScale(500))
        assertEquals(130, DeviceProfileResolver.clampScale(130))
    }

    @Test fun tvAndCarPreferLandscape() {
        assertTrue(DeviceProfileResolver.prefersLandscape(DeviceProfile.TV))
        assertTrue(DeviceProfileResolver.prefersLandscape(DeviceProfile.CAR))
    }

    @Test fun profileKeysRoundTrip() {
        DeviceProfile.entries.forEach { assertEquals(it, DeviceProfile.fromKey(it.key)) }
        assertEquals(DeviceProfile.AUTO, DeviceProfile.fromKey("nonsense"))
    }
}
