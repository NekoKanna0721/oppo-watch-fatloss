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
import androidx.wear.compose.material3.TimeText
import kotlin.math.abs
import com.watchdemo.sensor.data.FitRepository
import com.watchdemo.sensor.data.MealSlot
import com.watchdemo.sensor.service.HomeSensorHelper
import com.watchdemo.sensor.ui.ActivityScreen
import com.watchdemo.sensor.ui.BarcodeScreen
import com.watchdemo.sensor.ui.BodyFatScreen
import com.watchdemo.sensor.ui.BurnCalcScreen
import com.watchdemo.sensor.ui.CanteenScreen
import com.watchdemo.sensor.ui.DeckPagerBar
import com.watchdemo.sensor.ui.FavoritesScreen
import com.watchdemo.sensor.ui.FoodLogDeck
import com.watchdemo.sensor.ui.FoodScreen
import com.watchdemo.sensor.ui.HeartRateBurnDeck
import com.watchdemo.sensor.ui.HeartRateBurnLabScreen
import com.watchdemo.sensor.ui.MealPlannerScreen
import com.watchdemo.sensor.ui.MicroWorkoutScreen
import com.watchdemo.sensor.ui.MonetThemeScreen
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

class MainActivity : ComponentActivity() {

    private lateinit var repository: FitRepository
    private lateinit var homeSensorHelper: HomeSensorHelper
    private val currentRouteFlow = MutableStateFlow(WatchRoute.HOME)
    private val activeDeckFlow = MutableStateFlow(0)
    private val canteenSlotFlow = MutableStateFlow(MealSlot.currentByClock())
    private val canteenSceneFlow = MutableStateFlow<String?>(null)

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
        handleNavigationIntent(intent)

        setContent {
            WatchWearM3Theme {
                AppScaffold(
                    timeText = { TimeText() },
                ) {
                    WearAppRouter(
                        routeFlow = currentRouteFlow,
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
                            currentRouteFlow.value = WatchRoute.CANTEEN
                        },
                        onOpenCanteenForSlot = { slot ->
                            canteenSlotFlow.value = slot
                            canteenSceneFlow.value = null
                            currentRouteFlow.value = WatchRoute.CANTEEN
                        },
                        onOpenTrayBuilder = { slot ->
                            canteenSlotFlow.value = slot
                            currentRouteFlow.value = WatchRoute.TRAY_BUILDER
                        },
                        onNavigate = { target -> currentRouteFlow.value = target },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        repository.reloadAll()
        homeSensorHelper.startForegroundSteps()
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

    private fun handleNavigationIntent(intent: Intent?) {
        val page = intent?.getIntExtra("open_page", -1) ?: -1
        if (page in 0..4) {
            activeDeckFlow.value = page
            currentRouteFlow.value = WatchRoute.HOME
        }
        val target = intent?.getStringExtra("open_screen")?.uppercase()
        val sceneArg = intent?.getStringExtra("open_scene")
        canteenSceneFlow.value = sceneArg
        if (target != null) {
            WatchRoute.entries.firstOrNull { it.name == target }?.let { route ->
                currentRouteFlow.value = route
            }
        }
        val dumpName = intent?.getStringExtra("dump_png")
        if (!dumpName.isNullOrBlank()) {
            scheduleWindowCapture(dumpName)
        }
    }

    private fun scheduleWindowCapture(fileName: String) {
        val mainHandler = Handler(Looper.getMainLooper())
        mainHandler.postDelayed({
            val view = window?.decorView ?: return@postDelayed
            val w = if (view.width > 0) view.width else 378
            val h = if (view.height > 0) view.height else 496
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            try {
                if (view.width == 0 || view.height == 0) {
                    view.measure(
                        android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
                        android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY),
                    )
                    view.layout(0, 0, w, h)
                }
                val canvas = Canvas(bmp)
                view.draw(canvas)
                val outDir = externalCacheDir ?: cacheDir
                val outFile = File(outDir, fileName)
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                Log.i("WatchCapture", "SAVED ${outFile.absolutePath} (${bmp.width}x${bmp.height})")
            } catch (e: Exception) {
                Log.w("WatchCapture", "Draw err=${e.message}")
            } finally {
                bmp.recycle()
            }
        }, 700L)
    }
}

private val DECK_LABELS = listOf("今日", "记餐", "心率", "进度", "设置")

@Composable
private fun WearAppRouter(
    routeFlow: MutableStateFlow<WatchRoute>,
    deckFlow: MutableStateFlow<Int>,
    canteenSlotFlow: MutableStateFlow<MealSlot>,
    canteenSceneFlow: MutableStateFlow<String?>,
    repository: FitRepository,
    sensorHelper: HomeSensorHelper,
    hasPermissions: () -> Boolean,
    onRequestPermissions: () -> Unit,
    onSelectSlot: (MealSlot) -> Unit,
    onOpenScene: (String, MealSlot) -> Unit,
    onOpenCanteenForSlot: (MealSlot) -> Unit,
    onOpenTrayBuilder: (MealSlot) -> Unit,
    onNavigate: (WatchRoute) -> Unit,
) {
    val route by routeFlow.collectAsState()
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
        if (route != WatchRoute.HR_LAB && !(route == WatchRoute.HOME && pagerState.currentPage == 2)) {
            sensorHelper.cancelQuickHrCheck()
        }
    }

    BackHandler(enabled = route != WatchRoute.HOME) {
        onNavigate(WatchRoute.HOME)
    }

    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            val isBack = targetState == WatchRoute.HOME
            val spatial = motion.fastSpatialSpec<IntOffset>()
            val effects = motion.fastEffectsSpec<Float>()
            (slideInHorizontally(animationSpec = spatial) { w -> if (isBack) -w / 4 else w / 3 } +
                fadeIn(animationSpec = effects)) togetherWith
                (slideOutHorizontally(animationSpec = spatial) { w -> if (isBack) w / 4 else -w / 5 } +
                    fadeOut(animationSpec = effects))
        },
        label = "WearM3Route",
    ) { target ->
        when (target) {
            WatchRoute.HOME -> {
                Box(modifier = Modifier.fillMaxSize()) {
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
                                    onNavigate = onNavigate,
                                )
                                1 -> FoodLogDeck(
                                    repository = repository,
                                    activeSlot = canteenSlot,
                                    onSelectSlot = onSelectSlot,
                                    onOpenScene = onOpenScene,
                                    onOpenTrayBuilder = onOpenTrayBuilder,
                                    onNavigate = onNavigate,
                                )
                                2 -> HeartRateBurnDeck(
                                    repository = repository,
                                    sensorHelper = sensorHelper,
                                    hasPermissions = hasPermissions,
                                    onRequestPermissions = onRequestPermissions,
                                    onNavigate = onNavigate,
                                )
                                3 -> ProgressDeck(
                                    repository = repository,
                                    onNavigate = onNavigate,
                                )
                                else -> SettingsMonetDeck(
                                    repository = repository,
                                    onNavigate = onNavigate,
                                )
                            }
                        }
                    }

                    // Slim 5-Deck Indicator Pill cleanly tucked right beneath TimeText
                    DeckPagerBar(
                        currentPage = pagerState.currentPage,
                        deckLabels = DECK_LABELS,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 20.dp),
                    )
                }
            }
            else -> key(target) {
                val dismissState = rememberSwipeToDismissBoxState()
                BasicSwipeToDismissBox(
                    state = dismissState,
                    onDismissed = { onNavigate(WatchRoute.HOME) },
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
                                onOpenTodayDiary = { onNavigate(WatchRoute.TODAY_DIARY) },
                                onOpenFoodSearch = { onNavigate(WatchRoute.FOOD) },
                                onOpenQuickKcal = { onNavigate(WatchRoute.QUICK_KCAL) },
                                onOpenFavorites = { onNavigate(WatchRoute.FAVORITES) },
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.TRAY_BUILDER -> TrayBuilderScreen(
                                repository = repository,
                                initialSlot = canteenSlot,
                                onOpenQuickKcal = { onNavigate(WatchRoute.QUICK_KCAL) },
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.TODAY_DIARY -> TodayDiaryScreen(
                                repository = repository,
                                onOpenCanteen = {
                                    onNavigate(WatchRoute.HOME)
                                    scope.launch { pagerState.animateScrollToPage(1) }
                                },
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.FAVORITES -> FavoritesScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.QUICK_KCAL -> QuickKcalScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.MEAL_PLANNER -> MealPlannerScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.BURN_CALC -> BurnCalcScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.MICRO_WORKOUT -> MicroWorkoutScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.WEEKLY_REPORT -> WeeklyReportScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.BODY_FAT -> BodyFatScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.HR_LAB -> HeartRateBurnLabScreen(
                                repository = repository,
                                sensorHelper = sensorHelper,
                                onRequestPermissions = onRequestPermissions,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.MONET_THEME -> MonetThemeScreen(
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.TUTORIAL -> TutorialScreen(
                                onOpenProfile = { onNavigate(WatchRoute.PROFILE) },
                                onOpenCanteen = {
                                    onNavigate(WatchRoute.HOME)
                                    scope.launch { pagerState.animateScrollToPage(1) }
                                },
                                onOpenBurnCalc = { onNavigate(WatchRoute.BURN_CALC) },
                                onOpenWeekly = { onNavigate(WatchRoute.WEEKLY_REPORT) },
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.ACTIVITY -> ActivityScreen(
                                repository = repository,
                                sensorHelper = sensorHelper,
                                hasPermissions = hasPermissions,
                                onRequestPermissions = onRequestPermissions,
                                onOpenHrLab = {
                                    onNavigate(WatchRoute.HOME)
                                    scope.launch { pagerState.animateScrollToPage(2) }
                                },
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.WEIGHT -> WeightScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.FOOD -> FoodScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.BARCODE -> BarcodeScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.PLAN -> PlanScreen(
                                repository = repository,
                                onOpenProfile = { onNavigate(WatchRoute.PROFILE) },
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.PROFILE -> ProfileScreen(
                                repository = repository,
                                onBack = { onNavigate(WatchRoute.HOME) },
                            )
                            WatchRoute.HOME -> Unit
                        }
                    }
                }
            }
        }
    }
}
