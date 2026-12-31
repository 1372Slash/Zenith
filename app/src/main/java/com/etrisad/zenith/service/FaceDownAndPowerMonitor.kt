package com.etrisad.zenith.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import kotlin.math.sqrt

object BedtimeChargingPolicy {
    fun isDeviceCharging(context: Context): Boolean {
        return try {
            val batteryStatus = context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            ) ?: return SharedMonitoringState.isDeviceCharging
            val status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = batteryStatus.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                plugged != 0
        } catch (_: Exception) {
            SharedMonitoringState.isDeviceCharging
        }
    }

    fun shouldActivateBedtime(
        inScheduleWindow: Boolean,
        onlyWhenCharging: Boolean,
        isCharging: Boolean
    ): Boolean {
        if (!inScheduleWindow) return false
        return !onlyWhenCharging || isCharging
    }
}

object FaceDownMath {
    const val DEFAULT_GRACE_MILLIS = 5_000L

    /**
     * In Android's sensor coordinate system, +Z points out of the screen toward the user.
     * When lying face-down on a flat or slightly cushioned surface (bed/desk), Z is strongly
     * negative (~ -9.8 m/s^2). Requiring z <= -6.8f (~44° cone from perfectly flat face-down)
     * tolerates pillows/mattresses while reliably rejecting upright or face-up posture.
     */
    fun isFaceDown(x: Float, y: Float, z: Float): Boolean {
        val norm = sqrt((x * x + y * y + z * z).toDouble())
        if (norm < 1.0) return false
        val normalizedZ = z / norm
        return normalizedZ <= -0.70
    }
}

/**
 * Deterministic state machine for face-down counting with a configurable grace period (default 5s).
 *
 * - If started while face-up, counting remains paused until the device is placed face-down.
 * - Once face-down, counting runs immediately.
 * - When lifted / flipped face-up, counting continues during [graceMillis] before pausing.
 * - Placing face-down again immediately cancels the grace timer and resumes counting.
 */
class FaceDownGraceTracker(
    val graceMillis: Long = FaceDownMath.DEFAULT_GRACE_MILLIS
) {
    private var hasEverBeenFaceDown = false
    private var faceUpSinceMs: Long = 0L

    fun reset(initiallyFaceDown: Boolean = false) {
        hasEverBeenFaceDown = initiallyFaceDown
        faceUpSinceMs = 0L
    }

    fun update(isFaceDown: Boolean, nowMillis: Long): Boolean {
        if (isFaceDown) {
            hasEverBeenFaceDown = true
            faceUpSinceMs = 0L
            return true
        }
        if (!hasEverBeenFaceDown) {
            return false
        }
        if (faceUpSinceMs == 0L) {
            faceUpSinceMs = nowMillis
        }
        return (nowMillis - faceUpSinceMs) < graceMillis
    }

    fun isInGracePeriod(isFaceDown: Boolean, nowMillis: Long): Boolean {
        if (isFaceDown || !hasEverBeenFaceDown || faceUpSinceMs == 0L) return false
        return (nowMillis - faceUpSinceMs) < graceMillis
    }
}

/**
 * Lightweight gravity/accelerometer listener that tracks whether the phone is lying face-down.
 * Only registers hardware sensors when [start] is called so there is zero battery impact when unused.
 */
class FaceDownMonitor(
    context: Context,
    private val onFaceDownChanged: (Boolean) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    @Volatile
    var isRunning: Boolean = false
        private set

    @Volatile
    var isFaceDown: Boolean = false
        private set

    val hasSensor: Boolean
        get() = sensor != null

    fun start() {
        if (isRunning || sensorManager == null || sensor == null) return
        isRunning = true
        try {
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        } catch (_: Exception) {
            isRunning = false
        }
    }

    fun stop() {
        if (!isRunning) return
        isRunning = false
        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Exception) {
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.values.size < 3) return
        val faceDownNow = FaceDownMath.isFaceDown(
            event.values[0],
            event.values[1],
            event.values[2]
        )
        if (faceDownNow != isFaceDown) {
            isFaceDown = faceDownNow
            SharedMonitoringState.isDeviceFaceDown = faceDownNow
            onFaceDownChanged(faceDownNow)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
