package com.socialdesk.android

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import java.io.File

data class SystemSample(
    val appRamMb: Float = 0f,
    val availRamMb: Float = 0f,
    val totalRamMb: Float = 0f,
    val cpuPercent: Float = -1f,
    val gpuPercent: Float = -1f
)

class SystemMonitor(private val context: Context) {
    private val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private var lastCpuTotal: Long = 0L
    private var lastCpuIdle: Long = 0L

    fun sample(): SystemSample {
        val appRamMb = try {
            val mi = Debug.MemoryInfo()
            Debug.getMemoryInfo(mi)
            mi.totalPss / 1024f
        } catch (_: Exception) { 0f }

        var availMb = 0f
        var totalMb = 0f
        try {
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            availMb = mi.availMem / 1024f / 1024f
            totalMb = mi.totalMem / 1024f / 1024f
        } catch (_: Exception) {}

        return SystemSample(
            appRamMb = appRamMb,
            availRamMb = availMb,
            totalRamMb = totalMb,
            cpuPercent = readCpuPercent(),
            gpuPercent = readGpuPercent()
        )
    }

    private fun readCpuPercent(): Float {
        try {
            val f = File("/proc/stat")
            if (!f.exists()) return -1f
            val cpuLine = f.readLines().firstOrNull { it.startsWith("cpu ") } ?: return -1f
            val parts = cpuLine.split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size < 4) return -1f
            val idle = parts[3] + (if (parts.size > 4) parts[4] else 0L)
            val total = parts.sum()
            if (lastCpuTotal == 0L) {
                lastCpuTotal = total
                lastCpuIdle = idle
                return 0f
            }
            val dTotal = total - lastCpuTotal
            val dIdle = idle - lastCpuIdle
            lastCpuTotal = total
            lastCpuIdle = idle
            if (dTotal <= 0) return 0f
            return ((dTotal - dIdle).toFloat() / dTotal * 100f).coerceIn(0f, 100f)
        } catch (_: Exception) {
            return -1f
        }
    }

    private fun readGpuPercent(): Float {
        val paths = listOf(
            "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
            "/sys/class/kgsl/kgsl-3d0/gpubusy",
            "/sys/kernel/gpu/gpu_utilization",
            "/sys/devices/platform/mali.0/utilisation",
            "/sys/class/misc/mali0/device/utilisation",
            "/sys/devices/platform/13000000.mali/utilisation"
        )
        for (p in paths) {
            try {
                val f = File(p)
                if (!f.exists() || !f.canRead()) continue
                val text = f.readText().trim()
                if (text.contains(" ")) {
                    val parts = text.split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }
                    if (parts.size >= 2 && parts[1] > 0) {
                        return (parts[0].toFloat() / parts[1].toFloat() * 100f).coerceIn(0f, 100f)
                    }
                } else {
                    val v = text.replace("%", "").trim().toFloatOrNull()
                    if (v != null) return v.coerceIn(0f, 100f)
                }
            } catch (_: Exception) {}
        }
        return -1f
    }
}
