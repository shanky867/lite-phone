package com.litephone.app.system

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.roundToLong

/**
 * Observes the hardware [Sensor.TYPE_STEP_COUNTER] while the launcher is visible so today's
 * step count updates cleanly without keeping a persistent background wake lock.
 */
class StepCounterTracker(context: Context) {

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(SensorManager::class.java)

    private val stepSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    val hasStepSensor: Boolean
        get() = stepSensor != null

    /**
     * Registers a listener for total steps since device boot and returns an unregister callback.
     */
    fun register(onTotalStepsSinceBoot: (Long) -> Unit): () -> Unit {
        val manager = sensorManager ?: return {}
        val sensor = stepSensor ?: return {}

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val raw = event?.values?.firstOrNull() ?: return
                if (!raw.isFinite() || raw < 0f) return
                onTotalStepsSinceBoot(raw.roundToLong())
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = runCatching {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }.getOrDefault(false)

        if (!registered) {
            return {}
        }
        return {
            runCatching { manager.unregisterListener(listener) }
        }
    }
}
