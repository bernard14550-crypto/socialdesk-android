package com.socialdesk.android.slot

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * Orchestre jusqu'à 5 slots GeckoView isolés en arrière-plan.
 * Chaque slot = un processus Android + un foreground service + une notification.
 */
class SlotManager(private val context: Context) {

    data class SlotInfo(val slotId: Int, val profileId: String, val url: String)

    private val active = mutableMapOf<Int, SlotInfo>()

    /** Plafond de slots actifs simultanément (RedMagic OS = 3 conseillé). */
    var maxActiveSlots: Int = 5

    private val hostClasses = listOf(
        Slot1Host::class.java,
        Slot2Host::class.java,
        Slot3Host::class.java,
        Slot4Host::class.java,
        Slot5Host::class.java
    )

    /**
     * Démarre un slot en arrière-plan (foreground service).
     * @return slotId (1..5) ou -1 si échec.
     */
    fun startSlot(profileId: String, startUrl: String = ""): Int {
        if (active.size >= maxActiveSlots) {
            Log.w(TAG, "Plafond atteint ($maxActiveSlots) — refus pour $profileId")
            return -1
        }
        val slotId = nextFreeSlotId()
        if (slotId == -1) {
            Log.w(TAG, "Tous les slots physiques occupés")
            return -1
        }
        val hostClass = hostClasses[slotId - 1]
        val intent = Intent(context, hostClass).apply {
            putExtra(SlotHostService.EXTRA_PROFILE_ID, profileId)
            putExtra(SlotHostService.EXTRA_START_URL, startUrl)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        active[slotId] = SlotInfo(slotId, profileId, startUrl)
        Log.i(TAG, "Slot $slotId démarré (profil=$profileId, url=$startUrl)")
        return slotId
    }

    fun stopSlot(slotId: Int) {
        if (slotId !in 1..5) return
        context.stopService(Intent(context, hostClasses[slotId - 1]))
        active.remove(slotId)
        Log.i(TAG, "Slot $slotId arrêté")
    }

    fun stopAll() {
        active.keys.toList().forEach { stopSlot(it) }
    }

    fun activeSlots(): List<SlotInfo> = active.values.toList()

    fun isActive(slotId: Int): Boolean = slotId in active

    private fun nextFreeSlotId(): Int {
        for (i in 1..5) if (i !in active.keys) return i
        return -1
    }

    companion object {
        const val TAG = "SlotManager"
    }
}
