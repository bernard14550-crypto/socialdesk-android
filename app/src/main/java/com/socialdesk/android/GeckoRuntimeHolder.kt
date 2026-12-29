package com.socialdesk.android

import android.content.Context
import android.util.Log
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

internal object GeckoRuntimeHolder {
    @Volatile
    private var instance: GeckoRuntime? = null

    @Volatile
    private var extensionInstalled = false

    fun get(context: Context): GeckoRuntime =
        instance ?: synchronized(this) {
            instance ?: run {
                val builder = GeckoRuntimeSettings.Builder()
                trySetBool(builder, listOf("fingerprintingProtection", "setFingerprintingProtection"), true)
                trySetBool(builder, listOf("fingerprintingProtectionPrivateBrowsing", "setFingerprintingProtectionPrivateBrowsing"), true)
                trySetBool(builder, listOf("remoteDebuggingEnabled", "setRemoteDebuggingEnabled"), false)
                trySetBool(builder, listOf("consoleOutput", "setConsoleOutput"), false)
                trySetBool(builder, listOf("aboutConfigEnabled", "setAboutConfigEnabled"), false)
                trySetBool(builder, listOf("webFontsEnabled", "setWebFontsEnabled"), false)
                trySetBool(builder, listOf("loginAutofillEnabled", "setLoginAutofillEnabled"), false)
                trySetBool(builder, listOf("httpsOnly", "setHttpsOnly"), true)
                trySetBool(builder, listOf("globalPrivacyControl", "setGlobalPrivacyControl"), true)

                val settings = builder.build()
                trySetBool(settings, listOf("setFingerprintingProtection", "fingerprintingProtection"), true)
                GeckoRuntime.create(context.applicationContext, settings).also { instance = it }
            }
        }

    fun ensurePbnetExtension(runtime: GeckoRuntime) {
        if (extensionInstalled) return
        synchronized(this) {
            if (extensionInstalled) return
            runtime.webExtensionController.ensureBuiltIn(
                "resource://android/assets/extensions/pbnet/",
                "pbnet@socialdesk"
            )
            extensionInstalled = true
            Log.d("SD-Ext", "pbnet extension installed")
        }
    }

    private fun trySetBool(target: Any, names: List<String>, value: Boolean) {
        for (name in names) {
            try {
                val method = target.javaClass.getMethod(name, Boolean::class.javaPrimitiveType)
                method.invoke(target, value)
                return
            } catch (_: ReflectiveOperationException) {
                // GeckoView settings vary between versions.
            }
        }
    }
}
