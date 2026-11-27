package com.example.data.model

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import com.example.R

enum class ProductCategory(
    val id: String,
    val displayName: String,
    val shortName: String,
    @DrawableRes val iconRes: Int,
    @DrawableRes val defaultImageRes: Int
) {
    AGRICULTURAL_SEEDS(
        id = "agricultural_seeds",
        displayName = "Agricultural Seeds",
        shortName = "Seeds",
        iconRes = R.drawable.ic_cat_leaf,
        defaultImageRes = R.drawable.img_cat_seeds_nutrition
    ),
    ORGANIC_MANURE(
        id = "organic_manure",
        displayName = "Organic Manure",
        shortName = "Manure",
        iconRes = R.drawable.ic_cat_leaf,
        defaultImageRes = R.drawable.img_cat_seeds_nutrition
    ),
    FERTILIZERS_NUTRITION(
        id = "fertilizers_nutrition",
        displayName = "Fertilizers & Plant Nutrition",
        shortName = "Fertilizers",
        iconRes = R.drawable.ic_cat_leaf,
        defaultImageRes = R.drawable.img_cat_seeds_nutrition
    ),
    FARMING_TOOLS(
        id = "farming_tools",
        displayName = "Farming Tools",
        shortName = "Tools",
        iconRes = R.drawable.ic_cat_tools,
        defaultImageRes = R.drawable.img_cat_tools_irrigation
    ),
    IRRIGATION_ACCESSORIES(
        id = "irrigation_accessories",
        displayName = "Irrigation Accessories",
        shortName = "Irrigation",
        iconRes = R.drawable.ic_cat_water,
        defaultImageRes = R.drawable.img_cat_tools_irrigation
    ),
    GARDENING_SUPPLIES(
        id = "gardening_supplies",
        displayName = "Gardening Supplies",
        shortName = "Gardening",
        iconRes = R.drawable.ic_cat_leaf,
        defaultImageRes = R.drawable.img_cat_nursery_protection
    ),
    PLANT_NURSERY(
        id = "plant_nursery",
        displayName = "Plant Nursery Products",
        shortName = "Nursery",
        iconRes = R.drawable.ic_cat_leaf,
        defaultImageRes = R.drawable.img_cat_nursery_protection
    ),
    AGRICULTURAL_ACCESSORIES(
        id = "agricultural_accessories",
        displayName = "Agricultural Accessories",
        shortName = "Accessories",
        iconRes = R.drawable.ic_cat_tools,
        defaultImageRes = R.drawable.img_cat_tools_irrigation
    ),
    FARM_EQUIPMENT_PARTS(
        id = "farm_equipment_parts",
        displayName = "Farm Equipment Parts",
        shortName = "Equip. Parts",
        iconRes = R.drawable.ic_cat_tools,
        defaultImageRes = R.drawable.img_cat_tools_irrigation
    ),
    CROP_PROTECTION(
        id = "crop_protection",
        displayName = "Crop Protection Products",
        shortName = "Protection",
        iconRes = R.drawable.ic_cat_shield,
        defaultImageRes = R.drawable.img_cat_nursery_protection
    );

    companion object {
        fun fromId(id: String): ProductCategory =
            entries.firstOrNull { it.id == id } ?: AGRICULTURAL_SEEDS
    }
}

enum class PaymentMethod(val displayName: String) {
    CASH_ON_DELIVERY("Cash on Delivery (COD)")
}

enum class PaymentStatus(val displayName: String) {
    PENDING_COD("Pending (Cash on Delivery)"),
    COLLECTED_CONFIRMED("Collected & Confirmed"),
    CANCELLED("Cancelled")
}

enum class OrderStatus(val displayName: String, val stepIndex: Int) {
    PLACED("Order Placed", 0),
    CONFIRMED("Confirmed by Store", 1),
    PACKED("Packed & Ready", 2),
    OUT_FOR_DELIVERY("Out for Delivery", 3),
    DELIVERED("Delivered", 4),
    CANCELLED("Cancelled", -1);

    companion object {
        fun fromName(name: String): OrderStatus =
            entries.firstOrNull { it.name == name } ?: PLACED
    }
}

enum class InvoiceTaxPoint(
    val displayName: String,
    val description: String
) {
    ON_ORDER_CONFIRMATION(
        displayName = "On Store Confirmation",
        description = "Tax invoice may be generated once the store confirms the order."
    ),
    ON_DELIVERY_SUPPLY(
        displayName = "On Delivery / Supply Completion",
        description = "Tax invoice is generated upon delivery/supply completion (suitable when title & supply finalize at delivery)."
    ),
    AUTHORIZED_MANUAL_ISSUE(
        displayName = "Manual Authorized Issue Only",
        description = "Tax invoice is generated only when explicitly triggered by authorized billing staff according to GST time-of-supply rules."
    );

    companion object {
        fun fromName(name: String): InvoiceTaxPoint =
            entries.firstOrNull { it.name == name } ?: ON_ORDER_CONFIRMATION
    }
}

enum class ProductSortOption(val displayName: String) {
    FEATURED("Featured"),
    PRICE_LOW_TO_HIGH("Price: Low to High"),
    PRICE_HIGH_TO_LOW("Price: High to Low"),
    NAME_ASC("Name: A to Z"),
    GST_RATE_ASC("GST Rate: Low to High")
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode");

    companion object {
        fun fromName(name: String): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class PrimaryPalette(
    val displayName: String,
    @ColorRes val swatchColorRes: Int,
    @StyleRes val overlayRes: Int
) {
    FOREST("Forest Green", R.color.palette_forest_primary, R.style.ThemeOverlay_HemanKrishi_Primary_Forest),
    EMERALD("Emerald Leaf", R.color.palette_emerald_primary, R.style.ThemeOverlay_HemanKrishi_Primary_Emerald),
    OLIVE("Field Olive", R.color.palette_olive_primary, R.style.ThemeOverlay_HemanKrishi_Primary_Olive),
    OCHRE("Harvest Ochre", R.color.palette_ochre_primary, R.style.ThemeOverlay_HemanKrishi_Primary_Ochre),
    TERRACOTTA("Terracotta Soil", R.color.palette_terracotta_primary, R.style.ThemeOverlay_HemanKrishi_Primary_Terracotta),
    MONSOON("Monsoon Teal", R.color.palette_monsoon_primary, R.style.ThemeOverlay_HemanKrishi_Primary_Monsoon);

    companion object {
        fun fromName(name: String): PrimaryPalette =
            entries.firstOrNull { it.name == name } ?: FOREST
    }
}

enum class AccentPalette(
    val displayName: String,
    @ColorRes val swatchColorRes: Int,
    @StyleRes val overlayRes: Int
) {
    HARVEST_GOLD("Harvest Gold", R.color.accent_harvest_gold, R.style.ThemeOverlay_HemanKrishi_Accent_HarvestGold),
    SPROUT_LIME("Sprout Lime", R.color.accent_sprout_lime, R.style.ThemeOverlay_HemanKrishi_Accent_SproutLime),
    COPPER_CLAY("Copper Clay", R.color.accent_copper_clay, R.style.ThemeOverlay_HemanKrishi_Accent_CopperClay),
    IRRIGATION_BLUE("Irrigation Blue", R.color.accent_irrigation_blue, R.style.ThemeOverlay_HemanKrishi_Accent_IrrigationBlue),
    MARIGOLD_AMBER("Marigold Amber", R.color.accent_marigold_amber, R.style.ThemeOverlay_HemanKrishi_Accent_MarigoldAmber),
    DEEP_SLATE("Deep Slate", R.color.accent_deep_slate, R.style.ThemeOverlay_HemanKrishi_Accent_DeepSlate);

    companion object {
        fun fromName(name: String): AccentPalette =
            entries.firstOrNull { it.name == name } ?: HARVEST_GOLD
    }
}

data class ThemePreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val primaryPalette: PrimaryPalette = PrimaryPalette.FOREST,
    val accentPalette: AccentPalette = AccentPalette.HARVEST_GOLD
)

data class BusinessConfig(
    val legalBusinessName: String = "HEMAN KRISHI KENDRA (Configure Legal Name)",
    val tradeName: String = "Heman Krishi Kendra",
    val gstin: String = "",
    val businessStateName: String = "",
    val businessStateCode: String = "",
    val businessAddress: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val supportHours: String = "",
    val shippingChargeInr: Double = 0.0,
    val freeShippingThresholdInr: Double = 0.0,
    val invoicePrefix: String = "HKK-INV",
    val invoiceTaxPoint: InvoiceTaxPoint = InvoiceTaxPoint.ON_ORDER_CONFIRMATION,
    val isDemoCatalogActive: Boolean = true,
    val privacyPolicyVersion: String = "1.0 (Editable Store Template)"
) {
    val isGstinConfigured: Boolean
        get() = gstin.isNotBlank()

    val isContactConfigured: Boolean
        get() = contactPhone.isNotBlank() || contactEmail.isNotBlank() || businessAddress.isNotBlank()
}

data class IndianGstState(
    val code: String,
    val name: String
) {
    fun displayLabel(): String = "$code - $name"
}

object IndianStates {
    val ALL: List<IndianGstState> = listOf(
        IndianGstState("01", "Jammu & Kashmir"),
        IndianGstState("02", "Himachal Pradesh"),
        IndianGstState("03", "Punjab"),
        IndianGstState("04", "Chandigarh"),
        IndianGstState("05", "Uttarakhand"),
        IndianGstState("06", "Haryana"),
        IndianGstState("07", "Delhi"),
        IndianGstState("08", "Rajasthan"),
        IndianGstState("09", "Uttar Pradesh"),
        IndianGstState("10", "Bihar"),
        IndianGstState("11", "Sikkim"),
        IndianGstState("12", "Arunachal Pradesh"),
        IndianGstState("13", "Nagaland"),
        IndianGstState("14", "Manipur"),
        IndianGstState("15", "Mizoram"),
        IndianGstState("16", "Tripura"),
        IndianGstState("17", "Meghalaya"),
        IndianGstState("18", "Assam"),
        IndianGstState("19", "West Bengal"),
        IndianGstState("20", "Jharkhand"),
        IndianGstState("21", "Odisha"),
        IndianGstState("22", "Chhattisgarh"),
        IndianGstState("23", "Madhya Pradesh"),
        IndianGstState("24", "Gujarat"),
        IndianGstState("26", "Dadra & Nagar Haveli and Daman & Diu"),
        IndianGstState("27", "Maharashtra"),
        IndianGstState("29", "Karnataka"),
        IndianGstState("30", "Goa"),
        IndianGstState("31", "Lakshadweep"),
        IndianGstState("32", "Kerala"),
        IndianGstState("33", "Tamil Nadu"),
        IndianGstState("34", "Puducherry"),
        IndianGstState("35", "Andaman & Nicobar Islands"),
        IndianGstState("36", "Telangana"),
        IndianGstState("37", "Andhra Pradesh"),
        IndianGstState("38", "Ladakh")
    )

    fun findByCode(code: String): IndianGstState? = ALL.firstOrNull { it.code == code.trim() }
    fun findByName(name: String): IndianGstState? = ALL.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
}

sealed class UiState<out T> {
    data object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
    data object Empty : UiState<Nothing>()
}
