package ir.kashi.live

import android.app.ActivityManager
import android.content.Context

internal enum class DeviceProfile(val bufferMiB:Int, val logoKiB:Int, val logoEdge:Int, val guideHours:Int, val label:String) {
    LOW(4,512,72,24,"اقتصادی"),
    NORMAL(8,1024,96,48,"معمولی"),
    HIGH(12,2048,128,72,"قدرتمند");

    companion object {
        @Volatile private var cached: DeviceProfile? = null
        fun of(context: Context): DeviceProfile = cached ?: run {
            val am = context.getSystemService(ActivityManager::class.java)
            val memory = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memory)
            select(am.isLowRamDevice, memory.totalMem / (1024*1024),am.memoryClass).also { cached = it }
        }

        fun select(low: Boolean, ramMiB: Long, heapMiB: Int) = when {
            low || ramMiB in 1..1536 || heapMiB in 1..96 -> LOW
            ramMiB >= 3584 && heapMiB >= 256 -> HIGH
            else -> NORMAL
        }
    }
}
