package com.example.ui.settings

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.R
import com.example.data.model.AccentPalette
import com.example.data.model.PrimaryPalette
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePreferences
import com.example.databinding.ActivityThemeSettingsBinding
import com.example.databinding.ItemColorSwatchBinding
import com.example.ui.adapters.ColorSwatchOption
import com.example.ui.common.BaseThemedActivity
import com.example.ui.theme.ThemeManager
import kotlinx.coroutines.launch

class ThemeSettingsActivity : BaseThemedActivity() {

    private lateinit var binding: ActivityThemeSettingsBinding
    private lateinit var currentPrefs: ThemePreferences
    private var isUpdatingTheme = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityThemeSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTopSystemBarInsets(binding.toolbar)
        applyBottomSystemBarInsets(binding.scrollThemeSettings)
        binding.toolbar.setNavigationOnClickListener { finish() }

        // Load persisted preferences synchronously BEFORE attaching any UI listeners
        currentPrefs = appContainer.themePreferencesRepository.getCurrentPreferencesBlocking()

        val dynamicSupported = ThemeManager.isDynamicColorSupported()
        binding.switchDynamicColor.isEnabled = dynamicSupported
        binding.tvDynamicColorDesc.setText(
            if (dynamicSupported) R.string.theme_dynamic_desc_supported
            else R.string.theme_dynamic_desc_unsupported
        )

        renderAllControls(currentPrefs)
        attachListeners()
    }

    private fun renderAllControls(prefs: ThemePreferences) {
        val targetBtn = when (prefs.themeMode) {
            ThemeMode.SYSTEM -> R.id.btnModeSystem
            ThemeMode.LIGHT -> R.id.btnModeLight
            ThemeMode.DARK -> R.id.btnModeDark
        }
        binding.toggleThemeMode.check(targetBtn)
        binding.switchDynamicColor.isChecked = prefs.useDynamicColor && ThemeManager.isDynamicColorSupported()

        val customActive = !(prefs.useDynamicColor && ThemeManager.isDynamicColorSupported())
        binding.tvPrimaryPickerNote.text = if (customActive) {
            "Applies across toolbars, buttons, highlights, and navigation indicators."
        } else {
            "Material You Dynamic Color is active. Tap any swatch to switch back to custom brand colors."
        }

        val primaryOptions = PrimaryPalette.entries.map { p ->
            ColorSwatchOption(
                key = p.name,
                label = p.displayName,
                colorRes = p.swatchColorRes,
                isSelected = customActive && p == prefs.primaryPalette
            )
        }
        populateSwatchGrid(binding.containerPrimaryColors, primaryOptions) { option ->
            onPrimarySelected(PrimaryPalette.fromName(option.key))
        }

        val accentOptions = AccentPalette.entries.map { a ->
            ColorSwatchOption(
                key = a.name,
                label = a.displayName,
                colorRes = a.swatchColorRes,
                isSelected = customActive && a == prefs.accentPalette
            )
        }
        populateSwatchGrid(binding.containerAccentColors, accentOptions) { option ->
            onAccentSelected(AccentPalette.fromName(option.key))
        }
    }

    private fun populateSwatchGrid(
        container: LinearLayout,
        options: List<ColorSwatchOption>,
        onSelect: (ColorSwatchOption) -> Unit
    ) {
        container.removeAllViews()
        val columns = 3
        val outlineColor = ContextCompat.getColor(this, R.color.md_theme_outlineVariant)

        options.chunked(columns).forEach { rowOptions ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            rowOptions.forEach { option ->
                val swatchBinding = ItemColorSwatchBinding.inflate(layoutInflater, row, false)
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                val marginPx = (4 * resources.displayMetrics.density).toInt()
                lp.setMargins(marginPx, marginPx, marginPx, marginPx)
                swatchBinding.root.layoutParams = lp

                val swatchColor = ContextCompat.getColor(this, option.colorRes)
                swatchBinding.viewSwatchCircle.setCardBackgroundColor(swatchColor)
                swatchBinding.ivSwatchCheck.visibility = if (option.isSelected) View.VISIBLE else View.GONE
                swatchBinding.tvSwatchName.text = option.label
                swatchBinding.cardSwatch.strokeWidth = if (option.isSelected) 4 else 1
                swatchBinding.cardSwatch.strokeColor = if (option.isSelected) swatchColor else outlineColor
                swatchBinding.root.contentDescription = "${option.label} color"
                swatchBinding.root.setOnClickListener { onSelect(option) }

                row.addView(swatchBinding.root)
            }
            container.addView(row)
        }
    }

    private fun attachListeners() {
        binding.toggleThemeMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isUpdatingTheme || !isChecked) return@addOnButtonCheckedListener
            val mode = when (checkedId) {
                R.id.btnModeLight -> ThemeMode.LIGHT
                R.id.btnModeDark -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
            if (mode == currentPrefs.themeMode) return@addOnButtonCheckedListener

            isUpdatingTheme = true
            currentPrefs = currentPrefs.copy(themeMode = mode)
            lifecycleScope.launch {
                appContainer.themePreferencesRepository.setThemeMode(mode)
                // AppCompatDelegate handles Activity recreation cleanly on night mode change.
                // Never call recreate() manually here to prevent double black flicker.
                val changed = ThemeManager.applyNightMode(mode)
                if (!changed) {
                    isUpdatingTheme = false
                }
            }
        }

        binding.switchDynamicColor.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingTheme || isChecked == currentPrefs.useDynamicColor) return@setOnCheckedChangeListener
            isUpdatingTheme = true
            currentPrefs = currentPrefs.copy(useDynamicColor = isChecked)
            lifecycleScope.launch {
                appContainer.themePreferencesRepository.setUseDynamicColor(isChecked)
                recreate()
            }
        }
    }

    private fun onPrimarySelected(selected: PrimaryPalette) {
        if (isUpdatingTheme) return
        if (selected == currentPrefs.primaryPalette && !currentPrefs.useDynamicColor) return
        isUpdatingTheme = true
        currentPrefs = currentPrefs.copy(useDynamicColor = false, primaryPalette = selected)
        lifecycleScope.launch {
            appContainer.themePreferencesRepository.setUseDynamicColor(false)
            appContainer.themePreferencesRepository.setPrimaryPalette(selected)
            recreate()
        }
    }

    private fun onAccentSelected(selected: AccentPalette) {
        if (isUpdatingTheme) return
        if (selected == currentPrefs.accentPalette && !currentPrefs.useDynamicColor) return
        isUpdatingTheme = true
        currentPrefs = currentPrefs.copy(useDynamicColor = false, accentPalette = selected)
        lifecycleScope.launch {
            appContainer.themePreferencesRepository.setUseDynamicColor(false)
            appContainer.themePreferencesRepository.setAccentPalette(selected)
            recreate()
        }
    }
}
