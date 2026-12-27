package com.socialdesk.android.browser

import android.content.Context
import org.mozilla.geckoview.GeckoRuntime

object GeckoRuntimeHolder {
    @Volatile private var instance: GeckoRuntime? = null

    fun get(context: Context): GeckoRuntime =
        instance ?: synchronized(this) {
            instance ?: run {
                // Keep the repository's existing GeckoView protection settings unchanged.
                val runtimeSettings = org.mozilla.geckoview.GeckoRuntimeSettings.Builder()
                    .build()
                    .apply {
                        setFingerprintingProtection(true)
                        setFingerprintingProtectionPrivateBrowsing(true)
                        setFdlibmMathEnabled(true)
                    }

                GeckoRuntime.create(context.applicationContext, runtimeSettings)
                    .also { instance = it }
            }
        }
}
