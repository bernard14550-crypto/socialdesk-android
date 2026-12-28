package com.socialdesk.android

import kotlin.math.absoluteValue

object ProfileFingerprint {
    private val ANDROID_VERSIONS = listOf("11", "12", "13", "14", "15")
    private val RV_VERSIONS = listOf(137, 138, 139, 140)
    private val SCREENS = listOf(
        Pair(1080, 2400), Pair(1080, 2340), Pair(720, 1600),
        Pair(1080, 2412), Pair(1440, 3200), Pair(1080, 2376),
        Pair(720, 1560), Pair(1080, 2280)
    )
    private val HW_CONCURRENCY = listOf(6, 8, 8, 4, 6, 8, 8, 6)
    private val DEVICE_MEMORY = listOf(4.0f, 6.0f, 8.0f, 8.0f, 4.0f, 8.0f, 6.0f, 8.0f)

    fun buildUserAgent(profileId: String): String {
        val hash = profileId.hashCode().absoluteValue
        val androidVer = ANDROID_VERSIONS[hash % ANDROID_VERSIONS.size]
        val rv = RV_VERSIONS[(hash / ANDROID_VERSIONS.size) % RV_VERSIONS.size]
        return "Mozilla/5.0 (Android $androidVer; Mobile; rv:$rv.0) Gecko/$rv.0 Firefox/$rv.0"
    }

    fun buildScreen(profileId: String): Pair<Int, Int> {
        val hash = profileId.hashCode().absoluteValue
        return SCREENS[hash % SCREENS.size]
    }

    fun buildHardwareConcurrency(profileId: String): Int {
        val hash = profileId.hashCode().absoluteValue
        return HW_CONCURRENCY[hash % HW_CONCURRENCY.size]
    }

    fun buildDeviceMemory(profileId: String): Float {
        val hash = profileId.hashCode().absoluteValue
        return DEVICE_MEMORY[hash % DEVICE_MEMORY.size]
    }

    fun buildSeed(profileId: String): Long = profileId.hashCode().absoluteValue.toLong()
}
