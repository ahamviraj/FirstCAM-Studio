package com.akihsnav.firstcam.metering

import android.content.Context
import android.os.BatteryManager
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs

enum class ThermalState {
    OK,
    WARM,
    HOT
}

data class DeviceHealth(
    val batteryPercent: Int,
    val freeStorageGb: Float,
    val thermalState: ThermalState
)

/**
 * Reads battery percentage, free internal storage, and thermal status.
 */
object DeviceHealthMonitor {

    fun read(context: Context): DeviceHealth {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val battery = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 } ?: -1

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = stat.availableBytes / (1024f * 1024f * 1024f)

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val thermal = when (powerManager?.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalState.WARM
            PowerManager.THERMAL_STATUS_SEVERE,
            PowerManager.THERMAL_STATUS_CRITICAL,
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalState.HOT
            else -> ThermalState.OK
        }

        return DeviceHealth(
            batteryPercent = battery,
            freeStorageGb = freeGb,
            thermalState = thermal
        )
    }
}
