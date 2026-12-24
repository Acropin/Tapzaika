package com.acropin.owner

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.acropin.owner.startup.NonCriticalServicesInitializer
import com.acropin.owner.data.local.SilentGoogleCredentialSignInEffect
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.OwnerTab
import com.acropin.owner.ui.components.AcropinBottomNavBar
import com.acropin.owner.ui.components.AcropinNavigationRail
import com.acropin.owner.ui.components.AcropinNotificationHost
import com.acropin.owner.ui.components.LocalAcropinBottomClearance
import com.acropin.owner.ui.components.LocalAcropinTopClearance
import com.acropin.owner.ui.screens.*
import com.acropin.owner.ui.theme.AcropinTheme
import kotlinx.coroutines.flow.StateFlow

class MainActivity : ComponentActivity() {

    private val viewModel: AcropinOwnerViewModel by viewModels()
    private val nonCriticalServicesInitializer = NonCriticalServicesInitializer()
    internal val nonCriticalServicesInitialized: StateFlow<Boolean>
        get() = nonCriticalServicesInitializer.isInitialized
    private var splashAlreadyDismissed: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        enableEdgeToEdge()
        clearStaleDebugPrefsIfNewBuild()
        viewModel.attachContext(this)

        handleIncomingIntent(intent)

        val appearancePreferences = getSharedPreferences("acropin_owner_appearance", MODE_PRIVATE)
        val showCustomSplash = true
        val deferNonCriticalUntilSplashFinishes = shouldDeferNonCriticalServices(
            savedInstanceState = savedInstanceState,
            showSplashScreen = showCustomSplash
        )
        splashAlreadyDismissed = !deferNonCriticalUntilSplashFinishes

        setContent {
            var darkTheme by remember {
                mutableStateOf(appearancePreferences.getBoolean("dark_theme", false))
            }
            AcropinTheme(darkTheme = darkTheme) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = darkTheme,
                    onDarkThemeChange = { selected ->
                        darkTheme = selected
                        appearancePreferences.edit().putBoolean("dark_theme", selected).apply()
                    },
                    showSplashScreen = showCustomSplash,
                    showEasySetupWhenPending = true,
                    onSplashCompleted = {
                        splashAlreadyDismissed = true
                        initializeNonCriticalServicesAfterSplash()
                    }
                )
            }
        }

        // Schedule non-critical service warm-up immediately after the first UI frame.
        if (!deferNonCriticalUntilSplashFinishes) {
            window.decorView.post {
                initializeNonCriticalServicesAfterSplash()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SPLASH_DISMISSED, splashAlreadyDismissed)
    }

    private fun initializeNonCriticalServicesAfterSplash() {
        nonCriticalServicesInitializer.scheduleAfterSplash(
            context = this,
            scope = lifecycleScope,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildTime = BuildConfig.BUILD_TIME,
            isDebug = BuildConfig.DEBUG,
            onWarmUpServices = { viewModel.warmUpNonCriticalServices() }
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        if (Intent.ACTION_SEND == intent.action) {
            val sharedText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
            val looksLikeJson = sharedText?.trimStart()?.let { it.startsWith("{") || it.startsWith("```") } == true
            val sharedJsonUri = if (intent.type?.contains("json", ignoreCase = true) == true) {
                @Suppress("DEPRECATION")
                (intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri)
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            } else null
            if (looksLikeJson) {
                viewModel.receiveSharedMenuJson(sharedText.orEmpty())
                viewModel.switchTab(OwnerTab.MENU)
            } else if (sharedJsonUri != null) {
                viewModel.receiveSharedMenuJsonUri(sharedJsonUri)
                viewModel.switchTab(OwnerTab.MENU)
            }
        }

        // Handle Deep Linking (e.g. acropin://owner?tab=orders)
        val data = intent.data
        if (data != null) {
            val path = data.path ?: ""
            val tabParam = data.getQueryParameter("tab")
            if (path.contains("order") || tabParam == "orders") {
                viewModel.switchTab(OwnerTab.ORDERS)
            } else if (path.contains("menu") || tabParam == "menu") {
                viewModel.switchTab(OwnerTab.MENU)
            } else if (path.contains("payment") || tabParam == "payment") {
                viewModel.switchTab(OwnerTab.PAYMENT)
            } else if (path.contains("table") || tabParam == "tables") {
                viewModel.openTablesFromSettings()
            }
        }
    }

    private fun clearStaleDebugPrefsIfNewBuild() {
        resetDebugPrefsIfBuildChanged(
            context = this,
            currentStamp = "${BuildConfig.VERSION_CODE}|${BuildConfig.BUILD_TIME}",
            isDebugBuild = BuildConfig.DEBUG
        )
    }

    companion object {
        private const val DEBUG_BUILD_TRACKER_PREFS = "acropin_debug_build_tracker"
        private const val KEY_LAST_BUILD_STAMP = "last_build_stamp"
        internal const val KEY_SPLASH_DISMISSED = "acropin_splash_dismissed"

        internal fun shouldDeferNonCriticalServices(
            savedInstanceState: Bundle?,
            showSplashScreen: Boolean = true
        ): Boolean {
            if (!showSplashScreen) return false
            return savedInstanceState?.getBoolean(KEY_SPLASH_DISMISSED, false) != true
        }

        internal fun resetDebugPrefsIfBuildChanged(
            context: Context,
            currentStamp: String,
            isDebugBuild: Boolean = BuildConfig.DEBUG
        ): Boolean {
            if (!isDebugBuild) return false
            val tracker = context.getSharedPreferences(DEBUG_BUILD_TRACKER_PREFS, Context.MODE_PRIVATE)
            val previousStamp = tracker.getString(KEY_LAST_BUILD_STAMP, null)
            if (previousStamp == currentStamp) {
                return false
            }
            context.getSharedPreferences("acropin_owner_prefs", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
            context.getSharedPreferences("acropin_owner_appearance", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
            context.deleteDatabase("acropin_owner.db")
            tracker.edit()
                .putString(KEY_LAST_BUILD_STAMP, currentStamp)
                .commit()
            return true
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AcropinOwnerApp(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    showSplashScreen: Boolean = false,
    showEasySetupWhenPending: Boolean = false,
    onSplashCompleted: () -> Unit = {}
) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val attentionCount by viewModel.attentionCount.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val selectedOrder by viewModel.selectedOrder.collectAsStateWithLifecycle()
    val isAppInitialized by viewModel.isAppInitialized.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ownerSession by viewModel.session.collectAsStateWithLifecycle()
    SilentGoogleCredentialSignInEffect(
        session = ownerSession,
        onSuccess = { outcome ->
            viewModel.authenticateWithGoogle(
                displayName = outcome.displayName,
                photoUrl = outcome.photoUrl,
                idToken = outcome.idToken,
                showConfirmationToast = false
            )
        }
    )
    val easySetupCompleted by viewModel.easySetupCompleted.collectAsStateWithLifecycle()
    val forceShowEasySetup by viewModel.forceShowEasySetup.collectAsStateWithLifecycle()

    var splashDismissed by rememberSaveable(showSplashScreen) {
        mutableStateOf(!showSplashScreen)
    }
    var mountMainContent by rememberSaveable(showSplashScreen) {
        mutableStateOf(!showSplashScreen)
    }

    val view = LocalView.current
    val splashVisible = !splashDismissed
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                val lightBars = !splashVisible && !darkTheme
                controller.isAppearanceLightStatusBars = lightBars
                controller.isAppearanceLightNavigationBars = lightBars
            }
        }
    }

    val tabStateHolder = rememberSaveableStateHolder()
    var activeContentTab by remember { mutableStateOf(currentTab) }
    val visitedTabs = remember { mutableStateMapOf(currentTab to true) }

    LaunchedEffect(currentTab) {
        if (activeContentTab != currentTab) {
            if (visitedTabs[currentTab] != true) {
                // Yield one frame so the bottom bar highlight responds instantaneously before heavy tab composition.
                withFrameNanos { }
                visitedTabs[currentTab] = true
            }
            activeContentTab = currentTab
        }
    }

    val easySetupVisible = mountMainContent &&
        (forceShowEasySetup || (showEasySetupWhenPending && !easySetupCompleted))

    // Handle Back Press: if in details modal, dismiss; if in other tabs, navigate back to default tab
    BackHandler(enabled = splashDismissed && !easySetupVisible && (selectedOrder != null || currentTab != OwnerTab.HOME)) {
        if (selectedOrder != null) {
            viewModel.selectOrder(null)
        } else if (currentTab != OwnerTab.HOME) {
            viewModel.switchTab(OwnerTab.HOME)
        }
    }

    val useNavigationRail = LocalConfiguration.current.screenWidthDp >= 700
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomClearance = if (useNavigationRail) navBottom + 24.dp else navBottom + 88.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (!splashDismissed) AcropinSplashDarkBase else MaterialTheme.colorScheme.background)
    ) {
        if (mountMainContent) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { _ ->
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavigationRail) {
                            AcropinNavigationRail(
                                currentTab = currentTab,
                                onTabSelected = { viewModel.switchTab(it) },
                                pendingAttentionCount = attentionCount
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 1320.dp)
                                    .fillMaxWidth()
                            ) {
                                CompositionLocalProvider(
                                    LocalAcropinTopClearance provides statusTop,
                                    LocalAcropinBottomClearance provides bottomClearance
                                ) {
                                    tabStateHolder.SaveableStateProvider(key = activeContentTab.name) {
                                        when (activeContentTab) {
                                            OwnerTab.HOME -> HomeScreen(viewModel = viewModel, darkTheme = darkTheme)
                                            OwnerTab.ORDERS -> OrdersScreen(viewModel = viewModel)
                                            OwnerTab.MENU -> MenuScreen(viewModel = viewModel, darkTheme = darkTheme)
                                            OwnerTab.PAYMENT -> PaymentScreen(viewModel = viewModel, darkTheme = darkTheme)
                                            OwnerTab.SETTINGS -> SettingsScreen(viewModel = viewModel, darkTheme = darkTheme, onDarkThemeChange = onDarkThemeChange)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!useNavigationRail) {
                        AcropinBottomNavBar(
                            currentTab = currentTab,
                            onTabSelected = { viewModel.switchTab(it) },
                            pendingAttentionCount = attentionCount,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = easySetupVisible,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(420)) + scaleOut(targetScale = 1.03f, animationSpec = tween(420))
            ) {
                EasySetupScreen(
                    viewModel = viewModel,
                    darkTheme = darkTheme,
                    isReopenedFromApp = forceShowEasySetup,
                    onComplete = { viewModel.completeEasySetup() },
                    onPrintTableQrs = { viewModel.completeEasySetupAndOpenTables() },
                    onSkipOrClose = {
                        if (forceShowEasySetup) {
                            viewModel.closeEasySetup()
                        } else {
                            viewModel.skipEasySetup()
                        }
                    }
                )
            }

            AcropinNotificationHost(
                message = toastMessage,
                onDismiss = { viewModel.dismissToast() },
                bottomBaseClearance = if (easySetupVisible || useNavigationRail) 16.dp else 86.dp,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        if (!splashDismissed) {
            AcropinSplashOverlay(
                isAppInitialized = isAppInitialized && mountMainContent,
                onEntranceFinished = {
                    mountMainContent = true
                },
                onSplashFinished = {
                    splashDismissed = true
                    onSplashCompleted()
                }
            )
        }
    }
}
