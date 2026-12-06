package com.watchdemo.sensor.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.content.ContextCompat
import com.watchdemo.sensor.data.FitRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

enum class QuickHrPhase {
    IDLE,
    WARMING_UP,
    LOCKING,
    DONE,
    OFF_BODY,
    NO_PERMISSION,
    TIMEOUT,
}

data class QuickHrState(
    val phase: QuickHrPhase = QuickHrPhase.IDLE,
    val liveBpm: Int? = null,
    val lockedBpm: Int? = null,
    val elapsedSec: Int = 0,
    val message: String = "点击一键测静息心率",
)

/**
 * Low-power watch sensor helper for Home screen:
 * 1) Single-shot hardware MCU TYPE_STEP_COUNTER read on resume (~0 mA extra power).
 * 2) 1-tap Resting Heart Rate (RHR) spot-check using LLOB(34, wakeUp=true) + TYPE_HEART_RATE
 *    on a dedicated HandlerThread, auto-stopping immediately once locked to preserve battery.
 */
class HomeSensorHelper(
    context: Context,
    private val repository: FitRepository,
) {
    companion object {
        private const val TAG = "HomeSensorHelper"
        private const val MAX_HR_CHECK_SEC = 28
        private const val REQUIRED_VALID_SAMPLES = 5
    }

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val workerThread = HandlerThread("HomeSensorWorker").apply { start() }
    private val workerHandler = Handler(workerThread.looper)

    private val stepSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER, false)
        ?: sensorManager.getSensorList(Sensor.TYPE_STEP_COUNTER).firstOrNull()
    private val hrSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE, false)
        ?: sensorManager.getSensorList(Sensor.TYPE_HEART_RATE).firstOrNull()
    // OPPO Watch 4 Pro LLOB is wakeUp=true
    private val llobSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT, true)
        ?: sensorManager.getDefaultSensor(Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT, false)

    private val _quickHr = MutableStateFlow(QuickHrState())
    val quickHr: StateFlow<QuickHrState> = _quickHr.asStateFlow()

    @Volatile
    private var stepSampling = false

    @Volatile
    private var hrChecking = false
    private var hrStartElapsedMs = 0L
    private val validHrSamples = ArrayList<Float>(REQUIRED_VALID_SAMPLES)

    private val stepListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val bootTotal = event.values.firstOrNull()?.toLong() ?: return
            Log.i(TAG, "Step_Sensor hardware update: bootTotal=$bootTotal")
            repository.onHardwareStepCounter(bootTotal)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val hrTickerRunnable = object : Runnable {
        override fun run() {
            if (!hrChecking) return
            val sec = ((SystemClock.elapsedRealtime() - hrStartElapsedMs) / 1000L).toInt().coerceAtLeast(1)
            if (sec >= MAX_HR_CHECK_SEC) {
                stopQuickHrOnWorker(
                    QuickHrState(
                        phase = QuickHrPhase.TIMEOUT,
                        elapsedSec = sec,
                        message = "未锁定有效心率 · 请贴紧表带重试",
                    )
                )
                return
            }
            val cur = _quickHr.value
            val msg = if (cur.phase == QuickHrPhase.LOCKING) {
                "正在锁定心率 (${validHrSamples.size}/$REQUIRED_VALID_SAMPLES) · 保持静止"
            } else {
                "PPG 绿光预热中 ${sec}s · 保持手腕放松"
            }
            _quickHr.value = cur.copy(elapsedSec = sec, message = msg)
            workerHandler.postDelayed(this, 1000L)
        }
    }

    private val llobListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (!hrChecking) return
            val raw = event.values.firstOrNull() ?: return
            if (raw < 0.5f) {
                Log.i(TAG, "Quick HR aborted: OFF_BODY")
                stopQuickHrOnWorker(
                    QuickHrState(
                        phase = QuickHrPhase.OFF_BODY,
                        message = "检测到离腕 · 已自动停测省电",
                    )
                )
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val hrListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (!hrChecking) return
            val bpm = event.values.firstOrNull() ?: return
            val acc = event.accuracy
            if (acc == SensorManager.SENSOR_STATUS_NO_CONTACT) {
                return
            }
            if (bpm in 40f..210f) {
                validHrSamples.add(bpm)
                val bpmInt = bpm.roundToInt()
                if (validHrSamples.size >= REQUIRED_VALID_SAMPLES) {
                    val avg = validHrSamples.average().roundToInt()
                    repository.recordRestingHr(avg)
                    vibrateLockSuccess()
                    Log.i(TAG, "Quick RHR locked & saved: $avg BPM")
                    stopQuickHrOnWorker(
                        QuickHrState(
                            phase = QuickHrPhase.DONE,
                            liveBpm = avg,
                            lockedBpm = avg,
                            elapsedSec = ((SystemClock.elapsedRealtime() - hrStartElapsedMs) / 1000L).toInt(),
                            message = "已测得 $avg BPM · 传感器已自动关闭省电",
                        )
                    )
                } else {
                    _quickHr.value = _quickHr.value.copy(
                        phase = QuickHrPhase.LOCKING,
                        liveBpm = bpmInt,
                        message = "锁定中 (${validHrSamples.size}/$REQUIRED_VALID_SAMPLES) · $bpmInt BPM",
                    )
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    /**
     * Subscribes to the watch hardware MCU step counter while foregrounded (~0 extra mA,
     * on-change only) and flushes buffered events so steps update live on Home.
     */
    fun startForegroundSteps() {
        val hasAct = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACTIVITY_RECOGNITION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasAct || stepSensor == null) return

        workerHandler.post {
            if (stepSampling) return@post
            stepSampling = true
            val ok = sensorManager.registerListener(
                stepListener,
                stepSensor,
                SensorManager.SENSOR_DELAY_NORMAL,
                workerHandler,
            )
            if (ok) {
                sensorManager.flush(stepListener)
            } else {
                stepSampling = false
            }
        }
    }

    fun stopForegroundSteps() {
        workerHandler.post {
            stopStepSampleOnWorker()
        }
    }

    fun startQuickHrCheck() {
        val workoutLive = WorkoutStateHolder.state.value
        if (workoutLive.isRunning) {
            val bpm = workoutLive.currentHrBpm?.roundToInt()
            _quickHr.value = QuickHrState(
                phase = QuickHrPhase.DONE,
                liveBpm = bpm,
                lockedBpm = bpm,
                message = if (bpm != null && bpm >= 40) "运动中实时心率 $bpm BPM" else "运动心率采集中，请看运动页",
            )
            return
        }

        val hasBody = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.BODY_SENSORS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasBody) {
            _quickHr.value = QuickHrState(
                phase = QuickHrPhase.NO_PERMISSION,
                message = "需要心率传感器权限才能测量",
            )
            return
        }
        if (hrSensor == null) {
            _quickHr.value = QuickHrState(
                phase = QuickHrPhase.TIMEOUT,
                message = "未检测到心率传感器",
            )
            return
        }

        workerHandler.post {
            if (hrChecking) return@post
            hrChecking = true
            hrStartElapsedMs = SystemClock.elapsedRealtime()
            validHrSamples.clear()
            _quickHr.value = QuickHrState(
                phase = QuickHrPhase.WARMING_UP,
                elapsedSec = 0,
                message = "PPG 绿光启动中 · 请保持手腕静止",
            )

            llobSensor?.let {
                sensorManager.registerListener(llobListener, it, SensorManager.SENSOR_DELAY_NORMAL, workerHandler)
            }
            val hrOk = sensorManager.registerListener(hrListener, hrSensor, SensorManager.SENSOR_DELAY_NORMAL, workerHandler)
            if (!hrOk) {
                stopQuickHrOnWorker(
                    QuickHrState(
                        phase = QuickHrPhase.NO_PERMISSION,
                        message = "系统弹窗未授权心率 · 请点允许后重试",
                    )
                )
                return@post
            }
            workerHandler.postDelayed(hrTickerRunnable, 1000L)
        }
    }

    fun cancelQuickHrCheck() {
        workerHandler.post {
            if (hrChecking) {
                stopQuickHrOnWorker(QuickHrState(phase = QuickHrPhase.IDLE, message = "点击一键测静息心率"))
            }
        }
    }

    fun release() {
        workerHandler.post {
            stopStepSampleOnWorker()
            if (hrChecking) {
                stopQuickHrOnWorker(QuickHrState())
            }
            workerThread.quitSafely()
        }
    }

    private fun stopStepSampleOnWorker() {
        if (stepSampling) {
            sensorManager.unregisterListener(stepListener)
            stepSampling = false
        }
    }

    private fun stopQuickHrOnWorker(finalState: QuickHrState) {
        hrChecking = false
        workerHandler.removeCallbacks(hrTickerRunnable)
        sensorManager.unregisterListener(hrListener)
        sensorManager.unregisterListener(llobListener)
        _quickHr.value = finalState
    }

    private fun vibrateLockSuccess() {
        val vib = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        vib.vibrate(VibrationEffect.createOneShot(40L, 160))
    }
}
