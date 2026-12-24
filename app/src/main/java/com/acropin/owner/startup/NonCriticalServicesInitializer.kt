package com.acropin.owner.startup

import android.content.Context
import android.util.Log
import coil.Coil
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lazily initializes non-critical startup services (diagnostics logging, image cache warm-up,
 * and background HTTP client preparation) after the splash screen completes so cold-start
 * Activity.onCreate() stays focused on rendering the primary UI immediately.
 */
class NonCriticalServicesInitializer(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val started = AtomicBoolean(false)

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    fun scheduleAfterSplash(
        context: Context,
        scope: CoroutineScope,
        versionName: String,
        versionCode: Int,
        buildTime: String,
        isDebug: Boolean,
        onWarmUpServices: () -> Unit = {}
    ) {
        if (!started.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        scope.launch(ioDispatcher) {
            runCatching {
                // 1. Deferred structured startup diagnostics logging
                if (isDebug) {
                    Log.i(
                        TAG,
                        "Deferred services initialized post-splash: v$versionName ($versionCode) built $buildTime"
                    )
                }

                // 2. Warm Coil image pipeline singleton off the main thread
                Coil.imageLoader(appContext)

                // 3. Warm lazy HTTP/API clients for subsequent screens
                onWarmUpServices()
            }
            _isInitialized.value = true
        }
    }

    companion object {
        private const val TAG = "AcropinStartup"
    }
}
