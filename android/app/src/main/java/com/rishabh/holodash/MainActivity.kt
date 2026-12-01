package com.rishabh.holodash

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : ComponentActivity() {
    private val model by lazy { (application as HoloDashApp).model }

    /** What to run once the location prompt is answered. */
    private var afterPermission: (() -> Unit)? = null

    private val locationPrompt = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        model.locationPermissionChanged(granted)
        afterPermission?.invoke()
        afterPermission = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        hideSystemBars()

        // Launch extras for testing, like the iOS launch arguments: --ez demo true, --ez noMirror true.
        // Debug only: the light palette for portfolio screenshots (never in a release build).
        Factory.paper = BuildConfig.DEBUG && intent.getBooleanExtra("paper", false)
        if (savedInstanceState == null) handleExtras(intent)

        setContent {
            Crossfade(model.running, animationSpec = tween(300), label = "root") { running ->
                if (running) {
                    HudScreen(model, onSearch = ::navigateTo)
                } else {
                    SetupScreen(
                        model,
                        mapsInstalled = mapsInstalled(),
                        onDestination = ::navigateTo,
                        onStartLive = { withLocation { model.startLive() } },
                        onDemo = model::startDemo,
                        onAllowMaps = { openListenerSettings(this) },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleExtras(intent)
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        model.refreshMapsAccess()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun handleExtras(i: Intent) {
        if (i.getBooleanExtra("noMirror", false)) model.disableMirrorForSession()
        if (BuildConfig.DEBUG && i.getBooleanExtra("simGps", false)) model.bearingFromFixes = true
        if (BuildConfig.DEBUG && i.hasExtra("limit")) model.pinLimitForScreenshots(i.getIntExtra("limit", 50))
        i.getStringExtra("look")?.let { v -> runCatching { AppModel.Look.valueOf(v) }.onSuccess { model.look = it } }
        if (i.getBooleanExtra("demo", false)) model.startDemo()
        if (i.getBooleanExtra("live", false)) withLocation { model.startLive() }
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun withLocation(then: () -> Unit) {
        val fine = Manifest.permission.ACCESS_FINE_LOCATION
        if (checkSelfPermission(fine) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            then()
        } else {
            // Start straight away (the HUD shows speed once the prompt is answered), like iOS.
            then()
            locationPrompt.launch(arrayOf(fine, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    private fun mapsInstalled(): Boolean = try {
        packageManager.getPackageInfo(NavBus.MAPS, 0); true
    } catch (_: Exception) {
        false
    }

    /** Hands the destination to Google Maps, which routes and starts navigating; the HUD follows it. */
    private fun navigateTo(query: String) {
        withLocation { model.startLive(fromDestinationSearch = true) }
        val uri = Uri.parse("google.navigation:q=" + Uri.encode(query) + "&mode=d")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(NavBus.MAPS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Google Maps isn't installed", Toast.LENGTH_SHORT).show()
        }
    }
}

/** Opens Android's page for letting HoloDash read Google Maps' navigation notification. */
fun openListenerSettings(context: Context) {
    val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, NavBus.component(context).flattenToString())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(detail)
    } catch (_: Exception) {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
