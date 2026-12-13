package com.example.controller

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.abs
import kotlin.math.sqrt

enum class AartiGestureType {
    CLAP_WAKE,
    HANDS_TOGETHER_NAMASTE,
    HAND_MOVEMENT_WAVE
}

class AartiGestureDetector(private val context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _gestureEvents = MutableSharedFlow<AartiGestureType>(extraBufferCapacity = 5)
    val gestureEvents: SharedFlow<AartiGestureType> = _gestureEvents.asSharedFlow()

    private var lastSpikeTime: Long = 0
    private var clapCount: Int = 0

    fun startListening() {
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stopListening() {
        sensorManager?.unregisterListener(this)
    }

    /**
     * Triggered when audio volume spikes twice in rapid succession (e.g. Double Clap)
     */
    fun onAudioAmplitudeSample(rmsDb: Float) {
        val now = System.currentTimeMillis()
        if (rmsDb > 0.82f) { // Sharp acoustic spike typical of hand clap
            if (now - lastSpikeTime in 150..700) {
                clapCount++
                if (clapCount >= 1) {
                    _gestureEvents.tryEmit(AartiGestureType.CLAP_WAKE)
                    clapCount = 0
                }
            } else {
                lastSpikeTime = now
            }
        }
    }

    /**
     * Hands together / Namaste or hand wave trigger from camera vision
     */
    fun triggerNamasteHandsTogether() {
        _gestureEvents.tryEmit(AartiGestureType.HANDS_TOGETHER_NAMASTE)
    }

    fun triggerHandWave() {
        _gestureEvents.tryEmit(AartiGestureType.HAND_MOVEMENT_WAVE)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val acceleration = sqrt((x * x + y * y + z * z).toDouble()).toFloat()

            // Detecting sharp double tap on desk / physical clap vibration
            if (acceleration > 18.0f) {
                val now = System.currentTimeMillis()
                if (now - lastSpikeTime in 180..650) {
                    _gestureEvents.tryEmit(AartiGestureType.CLAP_WAKE)
                }
                lastSpikeTime = now
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
