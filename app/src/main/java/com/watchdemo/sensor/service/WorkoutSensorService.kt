package com.watchdemo.sensor.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.content.ContextCompat
import com.watchdemo.sensor.MainActivity
import com.watchdemo.sensor.R
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.WorkoutSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt

enum class WearStatus(val label: String) {
    UNKNOWN("检测中"),
    ON_BODY("佩戴中"),
    OFF_BODY("已离腕"),
}

data class WorkoutLiveState(
    val isRunning: Boolean = false,
    val isRegistering: Boolean = false,
    val autoPauseHrOnOffBody: Boolean = true,
    val goalName: String = "快走燃脂",
    val targetKcal: Int = 150,
    val goalReached: Boolean = false,
    val coachCue: String = "选择目标后开始燃脂",
    val hrRegistered: Boolean = false,
    val hrPausedByOffBody: Boolean = false,
    val stepRegistered: Boolean = false,
    val wearStatus: WearStatus = WearStatus.UNKNOWN,
    val currentHrBpm: Float? = null,
    val hrAccuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE,
    val avgHrBpm: Int = 0,
    val maxHrBpm: Int = 0,
    val elapsedSec: Long = 0L,
    val sessionSteps: Long = 0L,
    val activeKcal: Float = 0f,
    val currentKcalPerMin: Float = 0f,
    val hrHistory: List<Int> = emptyList(),
    val zoneSeconds: List<Int> = listOf(0, 0, 0, 0, 0),
    val calorieSource: String = "等待数据",
    val currentDrawMa: Float? = null,
    val warningMessage: String? = null,
)

object WorkoutStateHolder {
    private val _state = MutableStateFlow(WorkoutLiveState())
    val state: StateFlow<WorkoutLiveState> = _state.asStateFlow()

    internal fun update(transform: (WorkoutLiveState) -> WorkoutLiveState) {
        _state.update(transform)
    }

    internal fun reset(autoPause: Boolean) {
        _state.value = WorkoutLiveState(autoPauseHrOnOffBody = autoPause)
    }
}

class WorkoutSensorService : Service() {

    companion object {
        const val TAG = "FitWatchWorkout"
        private const val CHANNEL_ID = "fitwatch_workout_channel"
        private const val NOTIF_ID = 1001

        const val ACTION_START = "com.watchdemo.sensor.action.START_WORKOUT"
        const val ACTION_STOP_SAVE = "com.watchdemo.sensor.action.STOP_SAVE_WORKOUT"
        const val ACTION_STOP_DISCARD = "com.watchdemo.sensor.action.STOP_DISCARD_WORKOUT"
        const val ACTION_SET_AUTO_PAUSE = "com.watchdemo.sensor.action.SET_AUTO_PAUSE"
        const val EXTRA_AUTO_PAUSE = "extra_auto_pause"
        const val EXTRA_GOAL_NAME = "extra_goal_name"
        const val EXTRA_TARGET_KCAL = "extra_target_kcal"

        fun startWorkout(
            context: Context,
            autoPauseOnOffBody: Boolean,
            goalName: String = "快走燃脂",
            targetKcal: Int = 150,
        ) {
            val intent = Intent(context, WorkoutSensorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_AUTO_PAUSE, autoPauseOnOffBody)
                putExtra(EXTRA_GOAL_NAME, goalName)
                putExtra(EXTRA_TARGET_KCAL, targetKcal)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopWorkout(context: Context, save: Boolean) {
            val intent = Intent(context, WorkoutSensorService::class.java).apply {
                action = if (save) ACTION_STOP_SAVE else ACTION_STOP_DISCARD
            }
            context.startService(intent)
        }

        fun setAutoPause(context: Context, enabled: Boolean) {
            WorkoutStateHolder.update { it.copy(autoPauseHrOnOffBody = enabled) }
            if (WorkoutStateHolder.state.value.isRunning) {
                val intent = Intent(context, WorkoutSensorService::class.java).apply {
                    action = ACTION_SET_AUTO_PAUSE
                    putExtra(EXTRA_AUTO_PAUSE, enabled)
                }
                context.startService(intent)
            }
        }
    }

    private lateinit var sensorManager: SensorManager
    private lateinit var batteryManager: BatteryManager
    private lateinit var notifManager: NotificationManager
    private lateinit var powerManager: PowerManager
    private lateinit var repository: FitRepository
    private var wakeLock: PowerManager.WakeLock? = null

    private val workerThread = HandlerThread("WorkoutSensorWorker").apply { start() }
    private lateinit var workerHandler: Handler

    private var heartRateSensor: Sensor? = null
    private var stepCounterSensor: Sensor? = null
    private var offBodySensor: Sensor? = null

    // Worker-thread state
    private var running = false
    private var startWallMs = 0L
    private var startElapsedMs = 0L
    private var lastTickElapsedMs = 0L
    private var autoPauseHr = true
    private var hrRegistered = false
    private var stepRegistered = false
    private var llobRegistered = false
    private var wearStatus = WearStatus.UNKNOWN

    private var latestHrBpm: Float? = null
    private var latestHrAcc = SensorManager.SENSOR_STATUS_UNRELIABLE
    private var latestHrTimestampMs = 0L
    private var hrSum = 0.0
    private var hrValidSamples = 0
    private var maxHr = 0
    private var latestKcalPerMin = 0f
    private val hrHistoryBuf = ArrayList<Int>(64)
    private val zoneSecCounts = IntArray(5)

    private var stepBaseline: Long? = null
    private var latestBootSteps: Long = -1L
    private var sessionSteps = 0L
    private var lastKcalStepCount = 0L
    private var accumulatedKcal = 0f
    private var tickCounter = 0

    // Guided coaching state
    private var goalName = "快走燃脂"
    private var targetKcal = 150
    private var goalReachedNotified = false
    private var fatBurnEnteredNotified = false
    private var highHrStreakSec = 0
    private var lastAlertElapsedSec = -60L
    private var latestCoachCue = "热身起步 · 正在锁定心率"

    private val tickerRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            onSecondTick()
            workerHandler.postDelayed(this, 1000L)
        }
    }

    private val hrListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val bpm = event.values.firstOrNull() ?: return
            val acc = event.accuracy
            val now = SystemClock.elapsedRealtime()
            latestHrBpm = bpm
            latestHrAcc = acc
            latestHrTimestampMs = now

            // OPPO Watch pushes HR at ~5Hz (200ms); keep HR listener ultra-lightweight and
            // publish throttled UI updates from the 1Hz ticker (plus immediate change when valid).
            if (bpm >= 40f && acc != SensorManager.SENSOR_STATUS_NO_CONTACT) {
                val bpmInt = bpm.roundToInt()
                if (bpmInt > maxHr) maxHr = bpmInt
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            latestHrAcc = accuracy
        }
    }

    private val stepListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val total = event.values.firstOrNull()?.toLong() ?: return
            latestBootSteps = total
            val base = stepBaseline ?: total.also {
                stepBaseline = it
                repository.onHardwareStepCounter(total)
            }
            sessionSteps = (total - base).coerceAtLeast(0L)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val offBodyListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val raw = event.values.firstOrNull() ?: return
            val nextWear = if (raw >= 0.5f) WearStatus.ON_BODY else WearStatus.OFF_BODY
            if (nextWear != wearStatus) {
                wearStatus = nextWear
                Log.i(TAG, "LLOB changed -> $wearStatus (raw=$raw)")
                applyOffBodyPolicy()
                pushStateToUi(calorieSourceLabel())
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    override fun onCreate() {
        super.onCreate()
        workerHandler = Handler(workerThread.looper)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        batteryManager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        repository = FitRepository.getInstance(this)

        heartRateSensor = findSensor(Sensor.TYPE_HEART_RATE, preferWakeUp = false)
        stepCounterSensor = findSensor(Sensor.TYPE_STEP_COUNTER, preferWakeUp = false)
        // LLOB on OPPO Watch 4 Pro is wakeUp=true; must query wakeUp=true explicitly!
        offBodySensor = findSensor(Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT, preferWakeUp = true)

        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val autoPause = intent.getBooleanExtra(EXTRA_AUTO_PAUSE, true)
                val gName = intent.getStringExtra(EXTRA_GOAL_NAME) ?: "快走燃脂"
                val tKcal = intent.getIntExtra(EXTRA_TARGET_KCAL, 150).coerceAtLeast(30)
                startForeground(NOTIF_ID, buildNotification("正在启动传感器...", 0L, 0))
                workerHandler.post { beginWorkoutOnWorker(autoPause, gName, tKcal) }
            }
            ACTION_SET_AUTO_PAUSE -> {
                val enabled = intent.getBooleanExtra(EXTRA_AUTO_PAUSE, true)
                workerHandler.post {
                    autoPauseHr = enabled
                    applyOffBodyPolicy()
                    pushStateToUi(calorieSourceLabel())
                }
            }
            ACTION_STOP_SAVE -> {
                workerHandler.post { endWorkoutOnWorker(save = true) }
            }
            ACTION_STOP_DISCARD -> {
                workerHandler.post { endWorkoutOnWorker(save = false) }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        workerHandler.post {
            if (running) {
                endWorkoutOnWorker(save = false)
            }
            workerThread.quitSafely()
        }
        super.onDestroy()
    }

    private fun findSensor(type: Int, preferWakeUp: Boolean): Sensor? {
        return sensorManager.getDefaultSensor(type, preferWakeUp)
            ?: sensorManager.getDefaultSensor(type, !preferWakeUp)
            ?: sensorManager.getSensorList(type).firstOrNull()
    }

    private fun beginWorkoutOnWorker(autoPause: Boolean, gName: String, tKcal: Int) {
        if (running) return
        running = true
        autoPauseHr = autoPause
        goalName = gName
        targetKcal = tKcal
        goalReachedNotified = false
        fatBurnEnteredNotified = false
        highHrStreakSec = 0
        lastAlertElapsedSec = -60L
        latestCoachCue = "热身起步 · PPG 预热中"
        startWallMs = System.currentTimeMillis()
        startElapsedMs = SystemClock.elapsedRealtime()
        lastTickElapsedMs = startElapsedMs
        acquireWorkoutWakeLock()
        wearStatus = WearStatus.UNKNOWN
        latestHrBpm = null
        latestHrAcc = SensorManager.SENSOR_STATUS_UNRELIABLE
        latestHrTimestampMs = 0L
        hrSum = 0.0
        hrValidSamples = 0
        maxHr = 0
        latestKcalPerMin = 0f
        hrHistoryBuf.clear()
        zoneSecCounts.fill(0)
        stepBaseline = null
        sessionSteps = 0L
        lastKcalStepCount = 0L
        accumulatedKcal = 0f
        tickCounter = 0

        WorkoutStateHolder.update {
            WorkoutLiveState(
                isRunning = true,
                isRegistering = true,
                autoPauseHrOnOffBody = autoPauseHr,
                goalName = goalName,
                targetKcal = targetKcal,
                coachCue = latestCoachCue,
                calorieSource = "注册传感器中...",
            )
        }

        val hasBody = ContextCompat.checkSelfPermission(this, Manifest.permission.BODY_SENSORS) == PackageManager.PERMISSION_GRANTED
        val hasAct = ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

        llobRegistered = offBodySensor?.let {
            sensorManager.registerListener(offBodyListener, it, SensorManager.SENSOR_DELAY_NORMAL, workerHandler)
        } ?: false

        hrRegistered = if (hasBody && heartRateSensor != null && !(autoPauseHr && wearStatus == WearStatus.OFF_BODY)) {
            sensorManager.registerListener(hrListener, heartRateSensor, SensorManager.SENSOR_DELAY_NORMAL, workerHandler)
        } else {
            false
        }

        stepRegistered = if (hasAct && stepCounterSensor != null) {
            sensorManager.registerListener(stepListener, stepCounterSensor, SensorManager.SENSOR_DELAY_NORMAL, workerHandler)
        } else {
            false
        }

        if (!running) {
            unregisterAllOnWorker()
            return
        }

        val warning = when {
            !hasBody && !hasAct -> "请先授予心率与计步权限"
            (hasBody && !hrRegistered) || (hasAct && !stepRegistered) -> "传感器未获系统弹窗授权，请点允许后重试"
            else -> null
        }

        Log.i(TAG, "WORKOUT_START hrOk=$hrRegistered stepOk=$stepRegistered llobOk=$llobRegistered autoPause=$autoPauseHr")
        WorkoutStateHolder.update {
            it.copy(
                isRegistering = false,
                hrRegistered = hrRegistered,
                stepRegistered = stepRegistered,
                warningMessage = warning,
            )
        }

        applyOffBodyPolicy()
        workerHandler.postDelayed(tickerRunnable, 1000L)
    }

    private fun onSecondTick() {
        val now = SystemClock.elapsedRealtime()
        val elapsedSec = ((now - startElapsedMs) / 1000L).coerceAtLeast(1L)
        val dtSec = if (lastTickElapsedMs > 0L) {
            ((now - lastTickElapsedMs) / 1000f).coerceIn(0.2f, 15f)
        } else {
            1f
        }
        lastTickElapsedMs = now
        val profile = repository.profile.value

        val hr = latestHrBpm
        val hrFresh = (now - latestHrTimestampMs) <= 6000L
        val hrValid = hrRegistered &&
            wearStatus != WearStatus.OFF_BODY &&
            hr != null &&
            hr >= 45f &&
            latestHrAcc != SensorManager.SENSOR_STATUS_NO_CONTACT &&
            hrFresh

        val deltaSteps = (sessionSteps - lastKcalStepCount).coerceAtLeast(0L)
        lastKcalStepCount = sessionSteps

        val sourceLabel: String
        if (hrValid) {
            val validHr = hr!!
            hrSum += validHr
            hrValidSamples += 1
            // Net active burn (Keytel Gross EE minus BMR) avoids double-counting resting metabolism.
            val netKcalPerSec = FatLossMath.netActiveKcalPerSec(validHr, profile)
            accumulatedKcal += netKcalPerSec * dtSec
            latestKcalPerMin = netKcalPerSec * 60f
            sourceLabel = "心率Keytel净耗"

            if (hrHistoryBuf.size < 20 || tickCounter % 2 == 0) {
                hrHistoryBuf.add(validHr.roundToInt())
                if (hrHistoryBuf.size > 48) {
                    hrHistoryBuf.removeAt(0)
                }
            }

            val plan = FatLossMath.calculatePlan(profile)
            val pct = validHr / plan.maxHr.toFloat()
            val zIdx = when {
                pct < 0.50f -> 0
                pct < 0.60f -> 1
                pct <= 0.75f -> 2
                pct <= 0.85f -> 3
                else -> 4
            }
            zoneSecCounts[zIdx] += dtSec.roundToInt().coerceAtLeast(1)
            when {
                pct > 0.85f -> {
                    highHrStreakSec += dtSec.roundToInt().coerceAtLeast(1)
                    latestCoachCue = "心率偏高 · 放慢脚步深呼吸"
                    if (highHrStreakSec >= 8 && elapsedSec - lastAlertElapsedSec >= 45L) {
                        vibrateCoach(isWarning = true)
                        lastAlertElapsedSec = elapsedSec
                    }
                }
                pct >= 0.60f -> {
                    highHrStreakSec = 0
                    latestCoachCue = "正在燃脂区 · 保持当前节奏"
                    if (!fatBurnEnteredNotified) {
                        fatBurnEnteredNotified = true
                        vibrateCoach(isWarning = false)
                    }
                }
                else -> {
                    highHrStreakSec = 0
                    latestCoachCue = "心率偏低 · 加快步频进入 ${plan.fatBurnLowHr}+"
                }
            }
        } else {
            highHrStreakSec = 0
            if (deltaSteps > 0L) {
                accumulatedKcal += deltaSteps * FatLossMath.kcalPerStep(profile.currentWeightKg)
            }
            sourceLabel = when {
                wearStatus == WearStatus.OFF_BODY && autoPauseHr -> "离腕已省电暂停"
                wearStatus == WearStatus.OFF_BODY -> "已离腕(无接触)"
                !hrRegistered -> "计步估算"
                else -> "PPG预热·计步兜底"
            }
            latestCoachCue = when {
                wearStatus == WearStatus.OFF_BODY -> "手表已离腕 · 戴回自动恢复"
                else -> "热身起步 · 正在锁定心率"
            }
        }

        if (!goalReachedNotified && accumulatedKcal >= targetKcal) {
            goalReachedNotified = true
            latestCoachCue = "达成目标 $targetKcal kcal！太棒了"
            vibrateCelebrate()
        } else if (goalReachedNotified) {
            latestCoachCue = "已达标 $targetKcal kcal · 超额燃脂中"
        }

        tickCounter += 1
        var curMa = WorkoutStateHolder.state.value.currentDrawMa
        if (tickCounter == 1 || tickCounter % 4 == 0) {
            val rawUa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            curMa = if (rawUa != Int.MIN_VALUE) rawUa / 1000f else null
        }

        pushStateToUi(sourceLabel, elapsedSec, curMa)

        if (tickCounter % 5 == 0) {
            val hrStr = if (hrValid) "${hr!!.roundToInt()} BPM" else sourceLabel
            notifManager.notify(NOTIF_ID, buildNotification(hrStr, elapsedSec, accumulatedKcal.roundToInt()))
        }
    }

    private fun applyOffBodyPolicy() {
        if (!running) return
        val hasBody = ContextCompat.checkSelfPermission(this, Manifest.permission.BODY_SENSORS) == PackageManager.PERMISSION_GRANTED
        if (!hasBody || heartRateSensor == null) return

        if (autoPauseHr && wearStatus == WearStatus.OFF_BODY) {
            if (hrRegistered) {
                sensorManager.unregisterListener(hrListener)
                hrRegistered = false
                latestHrBpm = null
                Log.i(TAG, "Auto-paused HR on OFF_BODY")
            }
        } else if (wearStatus == WearStatus.ON_BODY || !autoPauseHr) {
            if (!hrRegistered) {
                hrRegistered = sensorManager.registerListener(
                    hrListener,
                    heartRateSensor,
                    SensorManager.SENSOR_DELAY_NORMAL,
                    workerHandler,
                )
                Log.i(TAG, "Resumed HR registration ok=$hrRegistered")
            }
        }
    }

    private fun pushStateToUi(
        source: String,
        elapsedSec: Long = ((SystemClock.elapsedRealtime() - startElapsedMs) / 1000L).coerceAtLeast(0L),
        curMa: Float? = WorkoutStateHolder.state.value.currentDrawMa,
    ) {
        val avgHr = if (hrValidSamples > 0) (hrSum / hrValidSamples).roundToInt() else 0
        WorkoutStateHolder.update {
            it.copy(
                isRunning = running,
                autoPauseHrOnOffBody = autoPauseHr,
                goalName = goalName,
                targetKcal = targetKcal,
                goalReached = goalReachedNotified,
                coachCue = latestCoachCue,
                hrRegistered = hrRegistered,
                hrPausedByOffBody = running && autoPauseHr && wearStatus == WearStatus.OFF_BODY && !hrRegistered,
                stepRegistered = stepRegistered,
                wearStatus = wearStatus,
                currentHrBpm = if (hrRegistered) latestHrBpm else null,
                hrAccuracy = latestHrAcc,
                avgHrBpm = avgHr,
                maxHrBpm = maxHr,
                elapsedSec = elapsedSec,
                sessionSteps = sessionSteps,
                activeKcal = accumulatedKcal,
                currentKcalPerMin = latestKcalPerMin,
                hrHistory = hrHistoryBuf.toList(),
                zoneSeconds = zoneSecCounts.toList(),
                calorieSource = source,
                currentDrawMa = curMa,
            )
        }
    }

    private fun vibrateCoach(isWarning: Boolean) {
        val vib = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (isWarning) {
            vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 80, 60), intArrayOf(0, 180, 0, 180), -1))
        } else {
            vib.vibrate(VibrationEffect.createOneShot(45, 150))
        }
    }

    private fun vibrateCelebrate() {
        val vib = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 50, 70, 60, 70, 90), intArrayOf(0, 160, 0, 200, 0, 255), -1))
    }

    private fun calorieSourceLabel(): String = when {
        wearStatus == WearStatus.OFF_BODY && autoPauseHr -> "离腕已省电暂停"
        wearStatus == WearStatus.OFF_BODY -> "已离腕"
        hrRegistered -> "心率Keytel算法"
        else -> "计步估算"
    }

    private fun endWorkoutOnWorker(save: Boolean) {
        running = false
        workerHandler.removeCallbacks(tickerRunnable)
        unregisterAllOnWorker()
        releaseWorkoutWakeLock()

        val elapsedSec = if (startElapsedMs > 0L) ((SystemClock.elapsedRealtime() - startElapsedMs) / 1000L).coerceAtLeast(0L) else 0L
        val avgHr = if (hrValidSamples > 0) (hrSum / hrValidSamples).roundToInt() else 0
        val kcalInt = accumulatedKcal.roundToInt()
        if (latestBootSteps >= 0L) {
            repository.onHardwareStepCounter(latestBootSteps)
        }

        if (save && elapsedSec >= 5L) {
            val zSummary = buildZoneSummary()
            repository.saveWorkoutSession(
                WorkoutSession(
                    id = 0,
                    dateKey = FitRepository.todayDateKey(),
                    startMs = startWallMs,
                    durationSec = elapsedSec,
                    avgHr = avgHr,
                    maxHr = maxHr,
                    steps = sessionSteps,
                    activeKcal = kcalInt,
                    fatBurnSec = zoneSecCounts[2].toLong(),
                    zoneSummary = zSummary,
                )
            )
            Log.i(TAG, "WORKOUT_SAVED sec=$elapsedSec avgHr=$avgHr maxHr=$maxHr steps=$sessionSteps kcal=$kcalInt zones=$zSummary")
        } else {
            Log.i(TAG, "WORKOUT_STOPPED save=$save sec=$elapsedSec")
        }

        WorkoutStateHolder.reset(autoPause = autoPauseHr)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildZoneSummary(): String {
        val parts = mutableListOf<String>()
        zoneSecCounts.forEachIndexed { idx, sec ->
            if (sec >= 10) {
                val label = if (sec >= 60) "${sec / 60}m" else "${sec}s"
                parts.add("Z${idx + 1}:$label")
            }
        }
        return parts.joinToString(" ")
    }

    private fun unregisterAllOnWorker() {
        sensorManager.unregisterListener(hrListener)
        sensorManager.unregisterListener(stepListener)
        sensorManager.unregisterListener(offBodyListener)
        hrRegistered = false
        stepRegistered = false
        llobRegistered = false
    }

    private fun acquireWorkoutWakeLock() {
        releaseWorkoutWakeLock()
        try {
            val wl = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "QingZhiWatch:WorkoutWakeLock")
            wl.setReferenceCounted(false)
            wl.acquire(3 * 60 * 60 * 1000L) // Hard 3-hour safety ceiling
            wakeLock = wl
        } catch (e: Exception) {
            Log.w(TAG, "WakeLock acquire err=${e.message}")
        }
    }

    private fun releaseWorkoutWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (e: Exception) {
            Log.w(TAG, "WakeLock release err=${e.message}")
        } finally {
            wakeLock = null
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "减脂运动记录",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "运动期间保持心率与步数采集"
            setShowBadge(false)
        }
        notifManager.createNotificationChannel(channel)
    }

    private fun buildNotification(hrText: String, elapsedSec: Long, kcal: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val mm = elapsedSec / 60
        val ss = elapsedSec % 60
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("轻脂运动 · %02d:%02d".format(mm, ss))
            .setContentText("$hrText · 消耗 $kcal kcal")
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
    }
}
