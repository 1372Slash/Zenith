package com.etrisad.zenith.service.neuro

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Pure Kotlin math for classifying upright phone posture and pickup motion from gravity/accel vectors.
 */
object WakePostureMath {
    const val UPRIGHT_MIN_PITCH_DEG = 22.0
    const val FLAT_MAX_PITCH_DEG = 15.0
    const val PICKUP_PITCH_DELTA_DEG = 24.0
    const val PICKUP_ACCEL_DELTA_MS2 = 1.6

    /**
     * Computes tilt/pitch angle in degrees from horizontal (0 deg = lying flat on bed/table,
     * 90 deg = held vertically upright). Works in both portrait and landscape orientations.
     */
    fun tiltFromHorizontalDegrees(x: Float, y: Float, z: Float): Double {
        val norm = sqrt((x * x + y * y + z * z).toDouble()).coerceAtLeast(0.001)
        val horizontalPlane = sqrt((x * x + y * y).toDouble())
        val vertical = abs(z.toDouble())
        val angleRad = atan2(horizontalPlane, vertical.coerceAtLeast(0.0001))
        // Clamp to 0..90 degrees
        return Math.toDegrees(angleRad).coerceIn(0.0, 90.0).takeIf { norm > 1.0 } ?: 0.0
    }

    fun isUprightTilt(tiltDeg: Double): Boolean = tiltDeg >= UPRIGHT_MIN_PITCH_DEG

    fun isLyingFlat(tiltDeg: Double): Boolean = tiltDeg <= FLAT_MAX_PITCH_DEG
}

data class WakeSensorUiState(
    val hasPostureSensor: Boolean = true,
    val hasLightSensor: Boolean = true,
    val tiltDegrees: Float = 45f,
    val isUpright: Boolean = true,
    val pickedUp: Boolean = false,
    val baselineLux: Float = 0f,
    val currentLux: Float = 0f,
    val roomLightBoostReached: Boolean = false
)

data class RelapseSensorSnapshot(
    val isInteractive: Boolean,
    val hasLightSensor: Boolean,
    val ambientLux: Float,
    val hasPostureSensor: Boolean,
    val tiltDegrees: Float,
    val motionDelta: Float
) {
    /**
     * Digital-wellbeing-friendly wakefulness check (no app scrolling required):
     * User is considered awake if screen is interactive, room lights are on (>= 15 lux),
     * phone is held upright (>= 25 deg), or active physical movement is detected.
     */
    val indicatesUserAwake: Boolean
        get() = isInteractive ||
            (hasLightSensor && ambientLux >= 15f) ||
            (hasPostureSensor && tiltDegrees >= 25f) ||
            motionDelta >= 1.2f
}

/**
 * Monitors accelerometer/gravity and ambient light sensors during Sentinel Neuro-Wake.
 * Gracefully degrades if any hardware sensor is absent on a device.
 */
class WakeSensorMonitor(
    context: Context,
    private val onPhonePickedUp: () -> Unit = {},
    private val onFlatRelapseDetected: () -> Unit = {}
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gravitySensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    private val _state = MutableStateFlow(
        WakeSensorUiState(
            hasPostureSensor = gravitySensor != null,
            hasLightSensor = lightSensor != null
        )
    )
    val state: StateFlow<WakeSensorUiState> = _state.asStateFlow()

    private var registered = false
    private var startedAtMs = 0L
    private var baselineTiltDeg: Double? = null
    private var baselineLuxRecorded = false
    private var baselineLux = 0f
    private var pickupCandidateSinceMs = 0L
    private var recentMotionPeakMs = 0L
    private var flatSinceMs = 0L
    private var flatRelapseEmitted = false
    private var lastAccelMag = SensorManager.GRAVITY_EARTH

    fun start() {
        if (registered || sensorManager == null) return
        registered = true
        startedAtMs = System.currentTimeMillis()
        baselineTiltDeg = null
        baselineLuxRecorded = false
        pickupCandidateSinceMs = 0L
        recentMotionPeakMs = 0L
        flatSinceMs = 0L
        flatRelapseEmitted = false

        gravitySensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        if (accelSensor != null && accelSensor !== gravitySensor) {
            sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI)
        }
        lightSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        if (!registered) return
        registered = false
        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Exception) { }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val now = System.currentTimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val mag = sqrt(x * x + y * y + z * z)
                val accelDelta = abs(mag - lastAccelMag).toDouble()
                lastAccelMag = mag

                // Use gravity sensor if present, otherwise accelerometer
                if (event.sensor === gravitySensor) {
                    val tilt = WakePostureMath.tiltFromHorizontalDegrees(x, y, z)
                    if (baselineTiltDeg == null) {
                        baselineTiltDeg = tilt
                    }
                    val current = _state.value
                    val upright = WakePostureMath.isUprightTilt(tilt)

                    // Pickup detection (vibration-immune):
                    // Wait 2.0s arming window so resting baseline settles & user hears initial looming pulse.
                    // Require real tilt change (>=20 deg) OR upright + tilt>=8 deg + strong grab impulse (>=2.2 m/s^2)
                    // so high-frequency vibration buzz with deltaTilt~0 never causes false pickup.
                    var pickedUp = current.pickedUp
                    if (accelDelta >= 2.2) {
                        recentMotionPeakMs = now
                    }
                    if (!pickedUp && (now - startedAtMs) >= PICKUP_ARM_DELAY_MS) {
                        val deltaTilt = abs(tilt - (baselineTiltDeg ?: tilt))
                        val hasRecentGrabMotion = recentMotionPeakMs > 0L && (now - recentMotionPeakMs) <= 800L
                        val looksPickedUp = deltaTilt >= 20.0 || (upright && deltaTilt >= 8.0 && hasRecentGrabMotion)
                        if (looksPickedUp) {
                            if (pickupCandidateSinceMs == 0L) pickupCandidateSinceMs = now
                            if (now - pickupCandidateSinceMs >= 400L) {
                                pickedUp = true
                                onPhonePickedUp()
                            }
                        } else {
                            pickupCandidateSinceMs = 0L
                        }
                    } else if (pickedUp) {
                        // Track if user drops the phone flat onto bed during the Readiness Gate
                        if (WakePostureMath.isLyingFlat(tilt)) {
                            if (flatSinceMs == 0L) flatSinceMs = now
                            if (now - flatSinceMs >= 2_500L && !flatRelapseEmitted) {
                                flatRelapseEmitted = true
                                onFlatRelapseDetected()
                            }
                        } else {
                            flatSinceMs = 0L
                            flatRelapseEmitted = false
                        }
                    }

                    _state.value = current.copy(
                        tiltDegrees = tilt.toFloat(),
                        isUpright = upright,
                        pickedUp = pickedUp
                    )
                }
            }

            Sensor.TYPE_LIGHT -> {
                val lux = event.values.getOrNull(0)?.coerceAtLeast(0f) ?: return
                if (!baselineLuxRecorded) {
                    baselineLuxRecorded = true
                    baselineLux = lux
                }
                val boostReached = lux >= AdaptivePvtEngine.ROOM_LIGHT_ABS_LUX ||
                    (lux - baselineLux) >= AdaptivePvtEngine.ROOM_LIGHT_DELTA_LUX
                _state.value = _state.value.copy(
                    baselineLux = baselineLux,
                    currentLux = lux,
                    roomLightBoostReached = _state.value.roomLightBoostReached || boostReached
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        const val PICKUP_ARM_DELAY_MS = 2_000L

        /**
         * Takes a lightweight ~1.5 second sensor snapshot for Digital-Wellbeing Relapse Guard
         * (no persistent background listener or battery drain).
         */
        suspend fun captureRelapseSnapshot(context: Context): RelapseSensorSnapshot {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val isInteractive = try { powerManager?.isInteractive == true } catch (_: Exception) { false }
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val light = sm?.getDefaultSensor(Sensor.TYPE_LIGHT)
            val grav = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

            if (sm == null || (light == null && grav == null)) {
                return RelapseSensorSnapshot(
                    isInteractive = isInteractive,
                    hasLightSensor = false,
                    ambientLux = 0f,
                    hasPostureSensor = false,
                    tiltDegrees = 0f,
                    motionDelta = 0f
                )
            }

            var latestLux = 0f
            var latestTilt = 0f
            var maxMotionDelta = 0f
            var prevMag: Float? = null

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    when (event.sensor.type) {
                        Sensor.TYPE_LIGHT -> {
                            latestLux = maxOf(latestLux, event.values.getOrNull(0) ?: 0f)
                        }
                        Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                            val x = event.values[0]
                            val y = event.values[1]
                            val z = event.values[2]
                            latestTilt = maxOf(
                                latestTilt,
                                WakePostureMath.tiltFromHorizontalDegrees(x, y, z).toFloat()
                            )
                            val mag = sqrt(x * x + y * y + z * z)
                            prevMag?.let { p ->
                                maxMotionDelta = maxOf(maxMotionDelta, abs(mag - p))
                            }
                            prevMag = mag
                        }
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            try {
                light?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
                grav?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
                delay(1_400L)
            } catch (_: Exception) {
            } finally {
                try { sm.unregisterListener(listener) } catch (_: Exception) { }
            }

            return RelapseSensorSnapshot(
                isInteractive = isInteractive,
                hasLightSensor = light != null,
                ambientLux = latestLux,
                hasPostureSensor = grav != null,
                tiltDegrees = latestTilt,
                motionDelta = maxMotionDelta
            )
        }
    }
}
