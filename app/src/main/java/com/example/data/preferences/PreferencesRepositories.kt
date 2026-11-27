package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentPalette
import com.example.data.model.BusinessConfig
import com.example.data.model.InvoiceTaxPoint
import com.example.data.model.PrimaryPalette
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private val Context.hkkPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hkk_app_preferences"
)

class ThemePreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val PRIMARY_PALETTE = stringPreferencesKey("primary_palette")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
    }

    @Volatile
    private var cachedPreferences: ThemePreferences? = null

    val themePreferencesFlow: Flow<ThemePreferences> = context.hkkPreferencesDataStore.data.map { prefs ->
        ThemePreferences(
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name),
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            primaryPalette = PrimaryPalette.fromName(prefs[Keys.PRIMARY_PALETTE] ?: PrimaryPalette.FOREST.name),
            accentPalette = AccentPalette.fromName(prefs[Keys.ACCENT_PALETTE] ?: AccentPalette.HARVEST_GOLD.name)
        ).also { cachedPreferences = it }
    }

    fun getCurrentPreferencesBlocking(): ThemePreferences {
        cachedPreferences?.let { return it }
        return runBlocking { themePreferencesFlow.first() }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.hkkPreferencesDataStore.edit { it[Keys.THEME_MODE] = mode.name }
        cachedPreferences = (cachedPreferences ?: ThemePreferences()).copy(themeMode = mode)
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.hkkPreferencesDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
        cachedPreferences = (cachedPreferences ?: ThemePreferences()).copy(useDynamicColor = enabled)
    }

    suspend fun setPrimaryPalette(palette: PrimaryPalette) {
        context.hkkPreferencesDataStore.edit { it[Keys.PRIMARY_PALETTE] = palette.name }
        cachedPreferences = (cachedPreferences ?: ThemePreferences()).copy(primaryPalette = palette)
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.hkkPreferencesDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
        cachedPreferences = (cachedPreferences ?: ThemePreferences()).copy(accentPalette = palette)
    }
}

class BusinessConfigRepository(private val context: Context) {

    private object Keys {
        val LEGAL_NAME = stringPreferencesKey("biz_legal_name")
        val TRADE_NAME = stringPreferencesKey("biz_trade_name")
        val GSTIN = stringPreferencesKey("biz_gstin")
        val STATE_NAME = stringPreferencesKey("biz_state_name")
        val STATE_CODE = stringPreferencesKey("biz_state_code")
        val ADDRESS = stringPreferencesKey("biz_address")
        val PHONE = stringPreferencesKey("biz_phone")
        val EMAIL = stringPreferencesKey("biz_email")
        val SUPPORT_HOURS = stringPreferencesKey("biz_support_hours")
        val SHIPPING_CHARGE = doublePreferencesKey("biz_shipping_charge")
        val FREE_SHIPPING_THRESHOLD = doublePreferencesKey("biz_free_shipping_threshold")
        val INVOICE_PREFIX = stringPreferencesKey("biz_invoice_prefix")
        val INVOICE_TAX_POINT = stringPreferencesKey("biz_invoice_tax_point")
        val IS_DEMO_CATALOG = booleanPreferencesKey("biz_is_demo_catalog")
    }

    val businessConfigFlow: Flow<BusinessConfig> = context.hkkPreferencesDataStore.data.map { prefs ->
        val defaults = BusinessConfig()
        BusinessConfig(
            legalBusinessName = prefs[Keys.LEGAL_NAME] ?: defaults.legalBusinessName,
            tradeName = prefs[Keys.TRADE_NAME] ?: defaults.tradeName,
            gstin = prefs[Keys.GSTIN] ?: defaults.gstin,
            businessStateName = prefs[Keys.STATE_NAME] ?: defaults.businessStateName,
            businessStateCode = prefs[Keys.STATE_CODE] ?: defaults.businessStateCode,
            businessAddress = prefs[Keys.ADDRESS] ?: defaults.businessAddress,
            contactPhone = prefs[Keys.PHONE] ?: defaults.contactPhone,
            contactEmail = prefs[Keys.EMAIL] ?: defaults.contactEmail,
            supportHours = prefs[Keys.SUPPORT_HOURS] ?: defaults.supportHours,
            shippingChargeInr = prefs[Keys.SHIPPING_CHARGE] ?: defaults.shippingChargeInr,
            freeShippingThresholdInr = prefs[Keys.FREE_SHIPPING_THRESHOLD] ?: defaults.freeShippingThresholdInr,
            invoicePrefix = prefs[Keys.INVOICE_PREFIX] ?: defaults.invoicePrefix,
            invoiceTaxPoint = InvoiceTaxPoint.fromName(
                prefs[Keys.INVOICE_TAX_POINT] ?: defaults.invoiceTaxPoint.name
            ),
            isDemoCatalogActive = prefs[Keys.IS_DEMO_CATALOG] ?: defaults.isDemoCatalogActive
        )
    }

    suspend fun getBusinessConfig(): BusinessConfig = businessConfigFlow.first()

    suspend fun saveBusinessConfig(config: BusinessConfig) {
        context.hkkPreferencesDataStore.edit { prefs ->
            prefs[Keys.LEGAL_NAME] = config.legalBusinessName.trim()
            prefs[Keys.TRADE_NAME] = config.tradeName.trim()
            prefs[Keys.GSTIN] = config.gstin.trim().uppercase()
            prefs[Keys.STATE_NAME] = config.businessStateName.trim()
            prefs[Keys.STATE_CODE] = config.businessStateCode.trim()
            prefs[Keys.ADDRESS] = config.businessAddress.trim()
            prefs[Keys.PHONE] = config.contactPhone.trim()
            prefs[Keys.EMAIL] = config.contactEmail.trim()
            prefs[Keys.SUPPORT_HOURS] = config.supportHours.trim()
            prefs[Keys.SHIPPING_CHARGE] = config.shippingChargeInr.coerceAtLeast(0.0)
            prefs[Keys.FREE_SHIPPING_THRESHOLD] = config.freeShippingThresholdInr.coerceAtLeast(0.0)
            prefs[Keys.INVOICE_PREFIX] = config.invoicePrefix.trim().ifBlank { "HKK-INV" }
            prefs[Keys.INVOICE_TAX_POINT] = config.invoiceTaxPoint.name
            prefs[Keys.IS_DEMO_CATALOG] = config.isDemoCatalogActive
        }
    }
}
