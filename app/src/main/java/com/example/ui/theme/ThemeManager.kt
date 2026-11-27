package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePreferences
import com.google.android.material.color.DynamicColors

/**
 * Applies persisted Light/Dark/System mode, Android 12+ Material You Dynamic Colors,
 * and selected primary & accent Material 3 theme overlays consistently across all Activities.
 *
 * Note: In-app theme customization is an optional customer experience feature, treated
 * independently of Google Play DDA Section 5.3 launcher icon theming.
 */
object ThemeManager {

    fun isDynamicColorSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun toNightModeFlag(mode: ThemeMode): Int = when (mode) {
        ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
    }

    /**
     * Updates global AppCompat night mode ONLY when the flag actually changes.
     * Note: AppCompatDelegate automatically recreates active Activities when night mode changes,
     * so callers must NOT manually call Activity.recreate() after calling this.
     *
     * @return true if night mode flag changed.
     */
    fun applyNightMode(mode: ThemeMode): Boolean {
        val target = toNightModeFlag(mode)
        if (AppCompatDelegate.getDefaultNightMode() != target) {
            AppCompatDelegate.setDefaultNightMode(target)
            return true
        }
        return false
    }

    /**
     * Applies color overlays (Material You Dynamic Color or custom Primary + Accent palettes)
     * to an Activity before super.onCreate(). Does NOT mutate AppCompatDelegate global night mode
     * inside Activity.onCreate to avoid redundant double recreations.
     */
    fun applyColorOverlayToActivity(activity: Activity, prefs: ThemePreferences) {
        if (prefs.useDynamicColor && isDynamicColorSupported()) {
            DynamicColors.applyToActivityIfAvailable(activity)
        } else {
            activity.theme.applyStyle(prefs.primaryPalette.overlayRes, true)
            activity.theme.applyStyle(prefs.accentPalette.overlayRes, true)
        }
    }
}
