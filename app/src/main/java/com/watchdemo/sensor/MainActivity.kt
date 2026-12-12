package com.watchdemo.sensor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.wear.compose.foundation.BasicSwipeToDismissBox
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.PagerDefaults
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.foundation.rememberSwipeToDismissBoxState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.PagerScaffoldDefaults
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.MealSlot
import com.watchdemo.sensor.service.HomeSensorHelper
import com.watchdemo.sensor.ui.ActivityScreen
import com.watchdemo.sensor.ui.BarcodeScreen
import com.watchdemo.sensor.ui.BodyFatScreen
import com.watchdemo.sensor.ui.BurnCalcScreen
import com.watchdemo.sensor.ui.CanteenScreen
import com.watchdemo.sensor.ui.CompactWatchTopBar
import com.watchdemo.sensor.ui.FavoritesScreen
import com.watchdemo.sensor.ui.FoodLogDeck
import com.watchdemo.sensor.ui.FoodScreen
import com.watchdemo.sensor.ui.HeartRateBurnDeck
import com.watchdemo.sensor.ui.MealPlannerScreen
import com.watchdemo.sensor.ui.MicroWorkoutScreen
import com.watchdemo.sensor.ui.MonetThemeStore
import com.watchdemo.sensor.ui.PlanScreen
import com.watchdemo.sensor.ui.ProfileScreen
import com.watchdemo.sensor.ui.ProgressDeck
import com.watchdemo.sensor.ui.QuickKcalScreen
import com.watchdemo.sensor.ui.SettingsMonetDeck
import com.watchdemo.sensor.ui.TodayDeck
import com.watchdemo.sensor.ui.TodayDiaryScreen
import com.watchdemo.sensor.ui.TrayBuilderScreen
import com.watchdemo.sensor.ui.TutorialScreen
import com.watchdemo.sensor.ui.WatchRoute
import com.watchdemo.sensor.ui.WatchWearM3Theme
import com.watchdemo.sensor.ui.WeeklyReportScreen
import com.watchdemo.sensor.ui.WeightScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    private lateinit var repository: FitRepository
    private lateinit var homeSensorHelper: HomeSensorHelper
    private val routeStackFlow = MutableStateFlow(listOf(WatchRoute.HOME))
    private val activeDeckFlow = MutableStateFlow(0)
    private val canteenSlotFlow = MutableStateFlow(MealSlot.currentByClock())
    private val canteenSceneFlow = MutableStateFlow<String?>(null)
    private var debugDemoMode = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        homeSensorHelper.startForegroundSteps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MonetThemeStore.init(this)
        repository = FitRepository.getInstance(this)
        homeSensorHelper = HomeSensorHelper(this, repository)
        if (BuildConfig.DEBUG) {
            handleDebugIntent(intent)
        }

        setContent {
            WatchWearM3Theme {
                AppScaffold(
                    timeText = {},
                ) {
                    WearAppRouter(
                        routeStackFlow = routeStackFlow,
                        deckFlow = activeDeckFlow,
                        canteenSlotFlow = canteenSlotFlow,
                        canteenSceneFlow = canteenSceneFlow,
                        repository = repository,
                        sensorHelper = homeSensorHelper,
                        hasPermissions = ::hasSensorPermissions,
                        onRequestPermissions = ::requestSensorPermissions,
                        onSelectSlot = { slot -> canteenSlotFlow.value = slot },
                        onOpenScene = { sceneId, slot ->
                            canteenSlotFlow.value = slot
                            canteenSceneFlow.value = sceneId
                            pushRoute(WatchRoute.CANTEEN)
                        },
                        onOpenTrayBuilder = { slot ->
                            canteenSlotFlow.value = slot
                            pushRoute(WatchRoute.TRAY_BUILDER)
                        },
                        onPushRoute = ::pushRoute,
                        onPopRoute = ::popRoute,
                        onResetHome = { resetToHome() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (BuildConfig.DEBUG) {
            handleDebugIntent(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!(BuildConfig.DEBUG && debugDemoMode)) {
            repository.reloadAll()
            homeSensorHelper.startForegroundSteps()
        }
    }

    override fun onPause() {
        homeSensorHelper.stopForegroundSteps()
        homeSensorHelper.cancelQuickHrCheck()
        super.onPause()
    }

    override fun onStop() {
        homeSensorHelper.cancelQuickHrCheck()
        super.onStop()
    }

    override fun onDestroy() {
        homeSensorHelper.release()
        super.onDestroy()
    }

    private fun pushRoute(target: WatchRoute) {
        if (target == WatchRoute.HOME) {
            resetToHome()
            return
        }
        val cur = routeStackFlow.value
        if (cur.lastOrNull() != target) {
            routeStackFlow.value = cur + target
        }
    }

    private fun popRoute() {
        val cur = routeStackFlow.value
        if (cur.size > 1) {
            routeStackFlow.value = cur.dropLast(1)
        }
    }

    private fun resetToHome() {
        routeStackFlow.value = listOf(WatchRoute.HOME)
    }

    private fun hasSensorPermissions(): Boolean {
        val body = ContextCompat.checkSelfPermission(this, Manifest.permission.BODY_SENSORS) == PackageManager.PERMISSION_GRANTED
        val act = ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        return body && act
    }

    private fun requestSensorPermissions() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.BODY_SENSORS,
                Manifest.permission.ACTIVITY_RECOGNITION,
            )
        )
    }

    /**
     * Strictly gated by BuildConfig.DEBUG so R8 strips all screenshot/demo code from release builds.
     */
    private fun handleDebugIntent(intent: Intent?) {
        if (!BuildConfig.DEBUG || intent == null) return
        if (intent.getBooleanExtra("demo_mode", false)) {
            debugDemoMode = true
            repository.applyDebugDemoState()
        }
        val page = intent.getIntExtra("open_page", -1)
        if (page in 0..4) {
            activeDeckFlow.value = page
            resetToHome()
        }
        val target = intent.getStringExtra("open_screen")?.uppercase()
        canteenSceneFlow.value = intent.getStringExtra("open_scene")
        if (target != null) {
            WatchRoute.entries.firstOrNull { it.name == target }?.let { route ->
                pushRoute(route)
            }
        }
        val rawDumpName = intent.getStringExtra("dump_png")
        if (!rawDumpName.isNullOrBlank()) {
            val safeName = File(rawDumpName).name.takeIf { it.endsWith(".png") } ?: return
            scheduleDebugCapture(safeName)
        }
    }

    private fun scheduleDebugCapture(safeFileName: String) {
        if (!BuildConfig.DEBUG) return
        val mainHandler = Handler(Looper.getMainLooper())
        mainHandler.postDelayed({
            val view = window?.decorView ?: return@postDelayed
            if (view.width <= 0 || view.height <= 0) return@postDelayed
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bmp)
                view.draw(canvas)
                val outDir = externalCacheDir ?: cacheDir
                val outFile = File(outDir, safeFileName)
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                Log.i("WatchCapture", "SAVED ${outFile.absolutePath} (${bmp.width}x${bmp.height})")
            } catch (e: Exception) {
                Log.w("WatchCapture", "Draw err=${e.message}")
            } finally {
                bmp.recycle()
            }
        }, 1800L)
    }
}

private val DECK_LABELS = listOf("今日", "记餐", "心率", "进度", "设置")

@Composable
private fun WearAppRouter(
    routeStackFlow: MutableStateFlow<List<WatchRoute>>,
    deckFlow: MutableStateFlow<Int>,
    canteenSlotFlow: MutableStateFlow<MealSlot>,
    canteenSceneFlow: MutableStateFlow<String?>,
    repository: FitRepository,
    sensorHelper: HomeSensorHelper,
    hasPermissions: () -> Boolean,
    onRequestPermissions: () -> Unit,
    onSelectSlot: (MealSlot) -> Unit,
    onOpenScene: (String, MealSlot) -> Unit,
    onOpenTrayBuilder: (MealSlot) -> Unit,
    onPushRoute: (WatchRoute) -> Unit,
    onPopRoute: () -> Unit,
    onResetHome: () -> Unit,
) {
    val stack by routeStackFlow.collectAsState()
    val route = stack.lastOrNull() ?: WatchRoute.HOME
    val requestedDeck by deckFlow.collectAsState()
    val canteenSlot by canteenSlotFlow.collectAsState()
    val canteenScene by canteenSceneFlow.collectAsState()

    val pagerState = rememberPagerState(initialPage = requestedDeck.coerceIn(0, 4)) { DECK_LABELS.size }
    val scope = rememberCoroutineScope()

    LaunchedEffect(requestedDeck) {
        val target = requestedDeck.coerceIn(0, 4)
        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
    }

    // Battery safety: immediately shut off PPG sensor whenever user leaves Heart-Rate deck
    LaunchedEffect(pagerState.currentPage, route) {
        if (!(route == WatchRoute.HOME && pagerState.currentPage == 2)) {
            sensorHelper.cancelQuickHrCheck()
        }
    }

    BackHandler(enabled = stack.size > 1) {
        onPopRoute()
    }

    val motion = MaterialTheme.motionScheme
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = stack,
            transitionSpec = {
                val isBack = targetState.size < initialState.size
                val spatial = motion.fastSpatialSpec<IntOffset>()
                val effects = motion.fastEffectsSpec<Float>()
                (slideInHorizontally(animationSpec = spatial) { w -> if (isBack) -w / 4 else w / 3 } +
                    fadeIn(animationSpec = effects)) togetherWith
                    (slideOutHorizontally(animationSpec = spatial) { w -> if (isBack) w / 4 else -w / 5 } +
                        fadeOut(animationSpec = effects))
            },
            label = "WearM3RouteStack",
        ) { targetStack ->
            val target = targetStack.lastOrNull() ?: WatchRoute.HOME
            when (target) {
                WatchRoute.HOME -> {
                    HorizontalPager(
                        state = pagerState,
                        flingBehavior = PagerDefaults.snapFlingBehavior(
                            state = pagerState,
                            maxFlingPages = 1,
                            snapPositionalThreshold = PagerScaffoldDefaults.HighSnapPositionalThreshold,
                            snapAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>(),
                        ),
                        rotaryScrollableBehavior = null,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val offset = abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                                    val s = 1f - 0.06f * offset
                                    scaleX = s
                                    scaleY = s
                                    alpha = 1f - 0.22f * offset
                                },
                        ) {
                            when (page) {
                                0 -> TodayDeck(
                                    repository = repository,
                                    onJumpToDeck = { dest ->
                                        scope.launch { pagerState.animateScrollToPage(dest.coerceIn(0, 4)) }
                                    },
                                    onOpenCanteenForSlot = { slot ->
                                        onSelectSlot(slot)
                                        scope.launch { pagerState.animateScrollToPage(1) }
                                    },
                                    onNavigate = onPushRoute,
                                )
                                1 -> FoodLogDeck(
                                    repository = repository,
                                    activeSlot = canteenSlot,
                                    onSelectSlot = onSelectSlot,
                                    onOpenScene = onOpenScene,
                                    onOpenTrayBuilder = onOpenTrayBuilder,
                                    onNavigate = onPushRoute,
                                )
                                2 -> HeartRateBurnDeck(
                                    repository = repository,
                                    sensorHelper = sensorHelper,
                                    hasPermissions = hasPermissions,
                                    onRequestPermissions = onRequestPermissions,
                                    onNavigate = onPushRoute,
                                )
                                3 -> ProgressDeck(
                                    repository = repository,
                                    onNavigate = onPushRoute,
                                )
                                else -> SettingsMonetDeck(
                                    repository = repository,
                                    onNavigate = onPushRoute,
                                )
                            }
                        }
                    }
                }
                else -> key(target, targetStack.size) {
                    val dismissState = rememberSwipeToDismissBoxState()
                    BasicSwipeToDismissBox(
                        state = dismissState,
                        onDismissed = { onPopRoute() },
                        modifier = Modifier.fillMaxSize(),
                    ) { isBackground ->
                        if (isBackground) {
                            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                        } else {
                            when (target) {
                                WatchRoute.CANTEEN -> CanteenScreen(
                                    repository = repository,
                                    initialSlot = canteenSlot,
                                    initialSceneId = canteenScene,
                                    onOpenTrayBuilder = onOpenTrayBuilder,
                                    onOpenTodayDiary = { onPushRoute(WatchRoute.TODAY_DIARY) },
                                    onOpenFoodSearch = { onPushRoute(WatchRoute.FOOD) },
                                    onOpenQuickKcal = { onPushRoute(WatchRoute.QUICK_KCAL) },
                                    onOpenFavorites = { onPushRoute(WatchRoute.FAVORITES) },
                                    onBack = onPopRoute,
                                )
                                WatchRoute.TRAY_BUILDER -> TrayBuilderScreen(
                                    repository = repository,
                                    initialSlot = canteenSlot,
                                    onOpenQuickKcal = { onPushRoute(WatchRoute.QUICK_KCAL) },
                                    onBack = onPopRoute,
                                )
                                WatchRoute.TODAY_DIARY -> TodayDiaryScreen(
                                    repository = repository,
                                    onOpenCanteen = {
                                        onResetHome()
                                        scope.launch { pagerState.animateScrollToPage(1) }
                                    },
                                    onBack = onPopRoute,
                                )
                                WatchRoute.FAVORITES -> FavoritesScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.QUICK_KCAL -> QuickKcalScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.MEAL_PLANNER -> MealPlannerScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.BURN_CALC -> BurnCalcScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.MICRO_WORKOUT -> MicroWorkoutScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.WEEKLY_REPORT -> WeeklyReportScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.BODY_FAT -> BodyFatScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.ACTIVITY -> ActivityScreen(
                                    repository = repository,
                                    sensorHelper = sensorHelper,
                                    hasPermissions = hasPermissions,
                                    onRequestPermissions = onRequestPermissions,
                                    onOpenHrLab = {
                                        onResetHome()
                                        scope.launch { pagerState.animateScrollToPage(2) }
                                    },
                                    onBack = onPopRoute,
                                )
                                WatchRoute.WEIGHT -> WeightScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.FOOD -> FoodScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.BARCODE -> BarcodeScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.PLAN -> PlanScreen(
                                    repository = repository,
                                    onOpenProfile = { onPushRoute(WatchRoute.PROFILE) },
                                    onBack = onPopRoute,
                                )
                                WatchRoute.PROFILE -> ProfileScreen(
                                    repository = repository,
                                    onBack = onPopRoute,
                                )
                                WatchRoute.TUTORIAL -> TutorialScreen(
                                    onOpenProfile = { onPushRoute(WatchRoute.PROFILE) },
                                    onOpenCanteen = {
                                        onResetHome()
                                        scope.launch { pagerState.animateScrollToPage(1) }
                                    },
                                    onOpenBurnCalc = { onPushRoute(WatchRoute.BURN_CALC) },
                                    onOpenWeekly = { onPushRoute(WatchRoute.WEEKLY_REPORT) },
                                    onBack = onPopRoute,
                                )
                                WatchRoute.HOME -> Unit
                            }
                        }
                    }
                }
            }
        }

        // Single-row compact rectangular-watch status bar (replaces circular TimeText + stacked pill)
        CompactWatchTopBar(
            currentPage = if (route == WatchRoute.HOME) pagerState.currentPage else null,
            deckLabels = DECK_LABELS,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 4.dp),
        )
    }
}
