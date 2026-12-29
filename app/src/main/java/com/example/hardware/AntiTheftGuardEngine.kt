package com.example.hardware

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

data class AntiTheftState(
    val touchAlertArmed: Boolean = false,
    val chargerShieldArmed: Boolean = false,
    val intruderSelfieEnabled: Boolean = true,
    val alarmTriggered: Boolean = false,
    val triggerReason: String = ""
)

/**
 * Real hardware Anti-Theft Guard using Android Accelerometer (Touch Alert Alarm),
 * Power Disconnect BroadcastReceiver (Charger Disconnect Shield), Alarm ToneGenerator,
 * and Intruder Selfie trigger callback.
 */
class AntiTheftGuardEngine(
    private val context: Context,
    private val onAlarmTriggered: (reason: String, requestIntruderSelfie: Boolean) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var baselineMagnitude = -1f
    private var toneGenerator: ToneGenerator? = null
    private var receiverRegistered = false

    private val _state = MutableStateFlow(AntiTheftState())
    val state: StateFlow<AntiTheftState> = _state.asStateFlow()

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_POWER_DISCONNECTED && _state.value.chargerShieldArmed) {
                fireAlarm("Charger disconnected while shield armed!")
            }
        }
    }

    fun setTouchAlertArmed(armed: Boolean) {
        baselineMagnitude = -1f
        _state.value = _state.value.copy(
            touchAlertArmed = armed,
            alarmTriggered = if (!armed) false else _state.value.alarmTriggered,
            triggerReason = if (!armed) "" else _state.value.triggerReason
        )
        if (armed && accelerometer != null) {
            sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager?.unregisterListener(this)
            if (!_state.value.chargerShieldArmed) stopAlarmSound()
        }
    }

    fun setChargerShieldArmed(armed: Boolean) {
        _state.value = _state.value.copy(
            chargerShieldArmed = armed,
            alarmTriggered = if (!armed) false else _state.value.alarmTriggered
        )
        if (armed && !receiverRegistered) {
            val filter = IntentFilter(Intent.ACTION_POWER_DISCONNECTED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(powerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(powerReceiver, filter)
            }
            receiverRegistered = true
        } else if (!armed && receiverRegistered) {
            runCatching { context.unregisterReceiver(powerReceiver) }
            receiverRegistered = false
            if (!_state.value.touchAlertArmed) stopAlarmSound()
        }
    }

    fun setIntruderSelfieEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(intruderSelfieEnabled = enabled)
    }

    fun disarmAll() {
        setTouchAlertArmed(false)
        setChargerShieldArmed(false)
        stopAlarmSound()
        _state.value = _state.value.copy(alarmTriggered = false, triggerReason = "")
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (!_state.value.touchAlertArmed || event == null) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val mag = sqrt(x * x + y * y + z * z)
        if (baselineMagnitude < 0f) {
            baselineMagnitude = mag
            return
        }
        if (abs(mag - baselineMagnitude) > 2.4f && !_state.value.alarmTriggered) {
            fireAlarm("Unauthorized movement detected by accelerometer!")
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun fireAlarm(reason: String) {
        _state.value = _state.value.copy(alarmTriggered = true, triggerReason = reason)
        playSiren()
        vibrateAlert()
        onAlarmTriggered(reason, _state.value.intruderSelfieEnabled)
    }

    private fun playSiren() {
        runCatching {
            stopAlarmSound()
            val tg = ToneGenerator(AudioManager.STREAM_ALARM, 100)
            toneGenerator = tg
            tg.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 4000)
        }
    }

    private fun stopAlarmSound() {
        runCatching {
            toneGenerator?.stopTone()
            toneGenerator?.release()
            toneGenerator = null
        }
    }

    private fun vibrateAlert() {
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createOneShot(700L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(700L)
            }
        }
    }

    fun shutdown() {
        disarmAll()
    }
}
