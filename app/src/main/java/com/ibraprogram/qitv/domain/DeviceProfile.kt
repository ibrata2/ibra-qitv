package com.ibraprogram.qitv.domain

/** Display profiles. AUTO resolves to one of the concrete ones at runtime. */
enum class DeviceProfile(val key: String) {
    AUTO("auto"), MOBILE("mobile"), TABLET("tablet"), TV("tv"), CAR("car"), DESKTOP("desktop");

    companion object {
        fun fromKey(key: String?): DeviceProfile = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

/** Plain facts about the device, gathered by the activity, so the decision stays testable. */
data class DeviceFacts(
    val isTelevisionUiMode: Boolean,
    val hasLeanback: Boolean,
    val isCarUiMode: Boolean,
    val hasAutomotive: Boolean,
    val isDesktopMode: Boolean,
    val hasMouse: Boolean,
    val hasTouchscreen: Boolean,
    val smallestWidthDp: Int,
    val widthDp: Int,
    val heightDp: Int,
)

object DeviceProfileResolver {

    /** Resolves the profile to use. A manual choice always wins over detection. */
    fun resolve(manual: DeviceProfile, facts: DeviceFacts): DeviceProfile {
        if (manual != DeviceProfile.AUTO) return manual
        return when {
            facts.isCarUiMode || facts.hasAutomotive -> DeviceProfile.CAR
            facts.isTelevisionUiMode || (facts.hasLeanback && !facts.hasTouchscreen) -> DeviceProfile.TV
            facts.isDesktopMode || (facts.hasMouse && !facts.hasTouchscreen) -> DeviceProfile.DESKTOP
            facts.smallestWidthDp >= 600 -> DeviceProfile.TABLET
            else -> DeviceProfile.MOBILE
        }
    }

    /** Size multiplier for native controls; the user scale (75..200 %) is applied on top. */
    fun controlScale(profile: DeviceProfile): Float = when (profile) {
        DeviceProfile.TV -> 1.25f
        DeviceProfile.CAR -> 1.4f
        DeviceProfile.TABLET -> 1.1f
        DeviceProfile.DESKTOP -> 0.9f
        else -> 1.0f
    }

    /** TV and car screens are landscape-first. */
    fun prefersLandscape(profile: DeviceProfile): Boolean =
        profile == DeviceProfile.TV || profile == DeviceProfile.CAR

    fun clampScale(percent: Int): Int = percent.coerceIn(75, 200)
}
