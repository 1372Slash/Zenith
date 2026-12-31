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

    fun isFaceDown(x: Float, y: Float, z: Float): Boolean {
        val norm = sqrt((x * x + y * y + z * z).toDouble())
        if (norm < 1.0) return false
        val normalizedZ = z / norm
        return normalizedZ <= -0.65
    }

    fun isFaceUp(x: Float, y: Float, z: Float): Boolean {
        val norm = sqrt((x * x + y * y + z * z).toDouble())
        if (norm < 1.0) return false
        val normalizedZ = z / norm
        return normalizedZ >= 0.35
    }
}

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

class FaceDownMonitor(
    context: Context,
    private val onFaceDownChanged: (Boolean) -> Unit,
    private val onFaceUpDetectedWhenArmed: () -> Unit = {}
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val proximitySensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY, true)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    @Volatile
    var isRunning: Boolean = false
        private set

    @Volatile
    var isFaceDown: Boolean = false
        private set

    @Volatile
    var wakeOnFaceUpArmed: Boolean = false
        private set

    private var accelRegistered = false
    private var proximityRegistered = false
    private var sawProximityNear = false
    private var hasReceivedFirstReading = false

    val hasSensor: Boolean
        get() = accelSensor != null

    fun start() {
        if (isRunning || sensorManager == null || accelSensor == null) return
        isRunning = true
        hasReceivedFirstReading = false
        registerAccel()
    }

    fun stop() {
        if (!isRunning) return
        isRunning = false
        disarmFaceUpWake(resumeAccel = false)
        unregisterAccel()
        isFaceDown = false
        hasReceivedFirstReading = false
        SharedMonitoringState.isDeviceFaceDown = false
    }

    private fun registerAccel() {
        val accel = accelSensor ?: return
        if (accelRegistered || sensorManager == null) return
        try {
            sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_NORMAL, 500_000)
            accelRegistered = true
        } catch (_: Exception) {
            accelRegistered = false
        }
    }

    private fun unregisterAccel() {
        val accel = accelSensor ?: return
        if (!accelRegistered || sensorManager == null) return
        try {
            sensorManager.unregisterListener(this, accel)
        } catch (_: Exception) {
        }
        accelRegistered = false
    }

    fun armFaceUpWake() {
        wakeOnFaceUpArmed = true
        sawProximityNear = false
        val prox = proximitySensor ?: return
        if (!proximityRegistered && sensorManager != null) {
            try {
                if (sensorManager.registerListener(this, prox, SensorManager.SENSOR_DELAY_NORMAL)) {
                    proximityRegistered = true
                    unregisterAccel()
                }
            } catch (_: Exception) {
            }
        }
    }

    fun disarmFaceUpWake(resumeAccel: Boolean = isRunning) {
        wakeOnFaceUpArmed = false
        sawProximityNear = false
        if (proximityRegistered && sensorManager != null && proximitySensor != null) {
            try {
                sensorManager.unregisterListener(this, proximitySensor)
            } catch (_: Exception) {
            }
            proximityRegistered = false
        }
        if (resumeAccel && isRunning) {
            registerAccel()
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.values.isEmpty()) return
        when (event.sensor.type) {
            Sensor.TYPE_PROXIMITY -> {
                if (!wakeOnFaceUpArmed) return
                val distance = event.values[0]
                val maxRange = event.sensor.maximumRange.coerceAtLeast(1f)
                val isNear = distance < maxRange && distance < 5f
                if (isNear) {
                    sawProximityNear = true
                } else if (sawProximityNear) {
                    disarmFaceUpWake(resumeAccel = isRunning)
                    isFaceDown = false
                    SharedMonitoringState.isDeviceFaceDown = false
                    onFaceDownChanged(false)
                    onFaceUpDetectedWhenArmed()
                }
            }
            Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GRAVITY -> {
                if (event.values.size < 3) return
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val faceDownNow = FaceDownMath.isFaceDown(x, y, z)
                val changed = !hasReceivedFirstReading || faceDownNow != isFaceDown
                hasReceivedFirstReading = true
                if (changed) {
                    isFaceDown = faceDownNow
                    SharedMonitoringState.isDeviceFaceDown = faceDownNow
                    onFaceDownChanged(faceDownNow)
                }
                if (wakeOnFaceUpArmed && !faceDownNow && FaceDownMath.isFaceUp(x, y, z)) {
                    disarmFaceUpWake(resumeAccel = isRunning)
                    onFaceUpDetectedWhenArmed()
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
