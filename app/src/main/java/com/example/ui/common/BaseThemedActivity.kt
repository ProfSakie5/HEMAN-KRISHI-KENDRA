package com.example.ui.common

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.HemanKrishiApplication
import com.example.data.model.ThemePreferences
import com.example.ui.theme.ThemeManager

/**
 * Base Activity extending AppCompatActivity that applies persisted Material 3 themes,
 * Dynamic Color, primary/accent overlays, and edge-to-edge WindowInsets consistently.
 */
abstract class BaseThemedActivity : AppCompatActivity() {

    private var appliedColorSignature: Triple<Boolean, String, String>? = null

    protected val appContainer: HemanKrishiApplication
        get() = application as HemanKrishiApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = appContainer.themePreferencesRepository.getCurrentPreferencesBlocking()
        appliedColorSignature = colorSignatureOf(prefs)
        ThemeManager.applyColorOverlayToActivity(this, prefs)

        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val barStyle = if (isNight) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        val latest = appContainer.themePreferencesRepository.getCurrentPreferencesBlocking()
        // Night mode changes are already handled natively by AppCompatDelegate across the back stack.
        // Only recreate when Dynamic Color or Primary/Accent color palette changed while paused.
        if (appliedColorSignature != null && appliedColorSignature != colorSignatureOf(latest)) {
            recreate()
        }
    }

    private fun colorSignatureOf(prefs: ThemePreferences): Triple<Boolean, String, String> =
        Triple(prefs.useDynamicColor, prefs.primaryPalette.name, prefs.accentPalette.name)

    protected fun applyTopSystemBarInsets(view: View) {
        val initialTop = view.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(top = initialTop + bars.top)
            insets
        }
    }

    protected fun applyBottomSystemBarInsets(view: View) {
        val initialBottom = view.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime())
            v.updatePadding(bottom = initialBottom + bars.bottom)
            insets
        }
    }
}
