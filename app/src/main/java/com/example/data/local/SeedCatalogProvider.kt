package com.example.data.local

import com.example.data.local.entity.ProductEntity
import com.example.data.model.ProductCategory

/**
 * Sample agricultural catalog covering all 10 HEMAN KRISHI KENDRA categories.
 * Every record is explicitly marked [ProductEntity.isDemoSample] = true so sample pricing and
 * inventory are clearly distinguished from live store catalog data until configured or synced.
 */
object SeedCatalogProvider {

    fun buildSampleCatalog(): List<ProductEntity> = listOf(
        // 1. Agricultural Seeds (HSN 1209 - Agricultural seeds exempt 0% GST)
        ProductEntity(
            id = "seed_hybrid_tomato",
            sku = "HKK-SD-101",
            name = "Hybrid Tomato Field Seeds",
            categoryId = ProductCategory.AGRICULTURAL_SEEDS.id,
            shortDescription = "High-germination F1 hybrid tomato seeds suited for open-field cultivation.",
            fullDescription = "Selected F1 hybrid tomato seed lot bred for uniform fruit size, firm pericarp, and consistent crop stand across Kharif and Rabi planting windows. Sample catalog entry — confirm cultivar lot details and live store rate before ordering.",
            usageGuidance = "Raise nursery seedlings in sterilized coco-peat trays; transplant at 25–28 days with 60 × 45 cm spacing.",
            unitLabel = "10 g Pouch",
            basePriceExclTax = 240.00,
            gstRatePercent = 0.0,
            hsnCode = "12099190",
            stockQuantity = 45,
            imageResName = "img_cat_seeds_nutrition",
            isFeatured = true,
            isDemoSample = true
        ),
        ProductEntity(
            id = "seed_wheat_certified",
            sku = "HKK-SD-102",
            name = "Certified Wheat Sowing Seeds",
            categoryId = ProductCategory.AGRICULTURAL_SEEDS.id,
            shortDescription = "Cleaned, graded wheat sowing seed pack with high germination purity.",
            fullDescription = "Certified agricultural wheat seed pack intended strictly for sowing. Graded for uniform germination and vigorous early tillering. Sample price shown until HEMAN KRISHI KENDRA seasonal rates are updated.",
            usageGuidance = "Sow in well-prepared moist seedbed at 4–5 cm depth using standard seed drill.",
            unitLabel = "20 kg Bag",
            basePriceExclTax = 960.00,
            gstRatePercent = 0.0,
            hsnCode = "10019910",
            stockQuantity = 28,
            imageResName = "img_cat_seeds_nutrition",
            isFeatured = false,
            isDemoSample = true
        ),

        // 2. Organic Manure (HSN 3101 - Unbranded/Organic Manure; packaged branded organic manure 5%)
        ProductEntity(
            id = "manure_vermicompost",
            sku = "HKK-OM-201",
            name = "Screened Organic Vermicompost",
            categoryId = ProductCategory.ORGANIC_MANURE.id,
            shortDescription = "Fine dark earthworm compost rich in humus and beneficial soil microbes.",
            fullDescription = "Moisture-balanced, sieved organic vermicompost prepared from decomposed farm residues to improve soil structure, aeration, and water retention in field crops, orchards, and kitchen gardens.",
            usageGuidance = "Incorporate 1–2 kg per fruit plant basin or 1–2 tonnes per acre prior to sowing.",
            unitLabel = "25 kg Bag",
            basePriceExclTax = 320.00,
            gstRatePercent = 5.0,
            hsnCode = "31010099",
            stockQuantity = 60,
            imageResName = "img_cat_seeds_nutrition",
            isFeatured = true,
            isDemoSample = true
        ),
        ProductEntity(
            id = "manure_neem_cake",
            sku = "HKK-OM-202",
            name = "Cold-Pressed Neem Cake Manure",
            categoryId = ProductCategory.ORGANIC_MANURE.id,
            shortDescription = "Natural neem seed cake soil conditioner for slow nitrogen release.",
            fullDescription = "Organic neem seed cake enriched with natural botanical compounds that nourish rhizosphere health while conditioning soil fertility across vegetables, fruit trees, and floriculture.",
            usageGuidance = "Mix evenly into basal soil preparation at 100–200 kg per acre or 100 g per pot.",
            unitLabel = "5 kg Pack",
            basePriceExclTax = 260.00,
            gstRatePercent = 5.0,
            hsnCode = "23069018",
            stockQuantity = 34,
            imageResName = "img_cat_seeds_nutrition",
            isFeatured = false,
            isDemoSample = true
        ),

        // 3. Fertilizers & Plant Nutrition (HSN 3105 - 5% GST)
        ProductEntity(
            id = "fert_npk_19_19_19",
            sku = "HKK-FN-301",
            name = "Water-Soluble NPK 19:19:19",
            categoryId = ProductCategory.FERTILIZERS_NUTRITION.id,
            shortDescription = "Balanced 100% water-soluble plant nutrition for vegetative growth.",
            fullDescription = "Balanced Nitrogen, Phosphorus, and Potassium water-soluble formulation suited for foliar spray and drip fertigation during early vegetative and establishment stages.",
            usageGuidance = "Dissolve 5 g per litre of water for foliar spray or apply via drip venturi per agronomist schedule.",
            unitLabel = "1 kg Pouch",
            basePriceExclTax = 180.00,
            gstRatePercent = 5.0,
            hsnCode = "31052000",
            stockQuantity = 52,
            imageResName = "img_cat_seeds_nutrition",
            isFeatured = true,
            isDemoSample = true
        ),
        ProductEntity(
            id = "fert_chelated_micro",
            sku = "HKK-FN-302",
            name = "Chelated Micronutrient Mix (Zn, Fe, B)",
            categoryId = ProductCategory.FERTILIZERS_NUTRITION.id,
            shortDescription = "EDTA chelated trace elements to correct micronutrient deficiencies.",
            fullDescription = "Multi-micronutrient plant nutrition blend containing Zinc, Iron, Manganese, Copper, and Boron in readily absorbable form for uniform flowering and fruit set.",
            usageGuidance = "Foliar application at 1–1.5 g per litre during early morning or late afternoon.",
            unitLabel = "500 g Pack",
            basePriceExclTax = 290.00,
            gstRatePercent = 5.0,
            hsnCode = "31059090",
            stockQuantity = 19,
            imageResName = "img_cat_seeds_nutrition",
            isFeatured = false,
            isDemoSample = true
        ),

        // 4. Farming Tools (HSN 8201 - Agricultural hand tools)
        ProductEntity(
            id = "tool_pruning_secateur",
            sku = "HKK-FT-401",
            name = "Carbon Steel Bypass Pruning Secateur",
            categoryId = ProductCategory.FARMING_TOOLS.id,
            shortDescription = "Ergonomic forged bypass pruner with safety lock for orchards and vines.",
            fullDescription = "Heat-treated high-carbon steel blades deliver clean, non-crushing cuts on branches up to 20 mm diameter. Non-slip cushioned grip reduces hand fatigue during extended orchard pruning.",
            usageGuidance = "Clean and lightly oil blades after each pruning session; lock latch when stored.",
            unitLabel = "1 Piece (8 inch)",
            basePriceExclTax = 380.00,
            gstRatePercent = 12.0,
            hsnCode = "82015000",
            stockQuantity = 24,
            imageResName = "img_cat_tools_irrigation",
            isFeatured = true,
            isDemoSample = true
        ),
        ProductEntity(
            id = "tool_khurpi_set",
            sku = "HKK-FT-402",
            name = "Forged Iron Weeding Khurpi & Hand Hoe",
            categoryId = ProductCategory.FARMING_TOOLS.id,
            shortDescription = "Durable wooden-handle weeding khurpi and 2-prong cultivator duo.",
            fullDescription = "Traditional forged steel agricultural hand tools crafted for precision inter-row weeding, crust breaking, and bed preparation in vegetable plots and nurseries.",
            usageGuidance = "Rinse soil off after field use and dry thoroughly to prevent surface rust.",
            unitLabel = "Set of 2 Tools",
            basePriceExclTax = 220.00,
            gstRatePercent = 12.0,
            hsnCode = "82013000",
            stockQuantity = 38,
            imageResName = "img_cat_tools_irrigation",
            isFeatured = false,
            isDemoSample = true
        ),

        // 5. Irrigation Accessories (HSN 8424 - Drip / Micro-irrigation 12% GST)
        ProductEntity(
            id = "irrig_drip_emitters",
            sku = "HKK-IR-501",
            name = "Pressure-Compensating Drip Emitters (4 LPH)",
            categoryId = ProductCategory.IRRIGATION_ACCESSORIES.id,
            shortDescription = "UV-stabilized 4 LPH inline/online drippers for uniform water delivery.",
            fullDescription = "Precision molded agricultural drip emitters engineered for consistent 4 litres-per-hour discharge across undulating terrain, reducing water waste and ensuring root-zone uniformity.",
            usageGuidance = "Punch 3 mm hole in 16 mm LLDPE lateral pipe and snap-fit emitter securely.",
            unitLabel = "Pack of 100 Emitters",
            basePriceExclTax = 350.00,
            gstRatePercent = 12.0,
            hsnCode = "84248200",
            stockQuantity = 40,
            imageResName = "img_cat_tools_irrigation",
            isFeatured = true,
            isDemoSample = true
        ),
        ProductEntity(
            id = "irrig_screen_filter",
            sku = "HKK-IR-502",
            name = "2-Inch Drip Screen Filter (120 Mesh)",
            categoryId = ProductCategory.IRRIGATION_ACCESSORIES.id,
            shortDescription = "Heavy-duty polypropylene screen filter to prevent dripper clogging.",
            fullDescription = "120-mesh stainless steel filtration cartridge inside a UV-resistant body with flush valve port. Protects micro-irrigation laterals from sand and silt.",
            usageGuidance = "Install downstream of pump/venturi; flush screen cartridge weekly during peak irrigation.",
            unitLabel = "1 Unit",
            basePriceExclTax = 1250.00,
            gstRatePercent = 12.0,
            hsnCode = "84212190",
            stockQuantity = 12,
            imageResName = "img_cat_tools_irrigation",
            isFeatured = false,
            isDemoSample = true
        ),

        // 6. Gardening Supplies
        ProductEntity(
            id = "garden_cocopeat_block",
            sku = "HKK-GS-601",
            name = "Low-EC Washed Cocopeat Block",
            categoryId = ProductCategory.GARDENING_SUPPLIES.id,
            shortDescription = "Compressed 5 kg coconut coir pith block expanding up to ~65 litres.",
            fullDescription = "Triple-washed low-electrical-conductivity cocopeat medium offering high moisture holding capacity and root aeration for terrace gardens, raised beds, and seedling mixes.",
            usageGuidance = "Hydrate block in 20–25 litres of clean water for 20 minutes and fluff before blending with compost.",
            unitLabel = "5 kg Compressed Block",
            basePriceExclTax = 260.00,
            gstRatePercent = 5.0,
            hsnCode = "53050040",
            stockQuantity = 30,
            imageResName = "img_cat_nursery_protection",
            isFeatured = false,
            isDemoSample = true
        ),
        ProductEntity(
            id = "garden_grow_bags",
            sku = "HKK-GS-602",
            name = "UV-Stabilized HDPE Grow Bags (12 × 12 in)",
            categoryId = ProductCategory.GARDENING_SUPPLIES.id,
            shortDescription = "Breathable heavy-gauge green grow bags with drainage eyelets.",
            fullDescription = "260 GSM UV-treated HDPE agricultural grow bags ideal for vegetables, herbs, and dwarf fruit plants on terraces, patios, and protected shade nets.",
            usageGuidance = "Fill with 40% garden soil, 30% vermicompost, and 30% cocopeat for optimal drainage.",
            unitLabel = "Pack of 10 Bags",
            basePriceExclTax = 420.00,
            gstRatePercent = 18.0,
            hsnCode = "39232100",
            stockQuantity = 27,
            imageResName = "img_cat_nursery_protection",
            isFeatured = false,
            isDemoSample = true
        ),

        // 7. Plant Nursery Products
        ProductEntity(
            id = "nursery_protray_98",
            sku = "HKK-PN-701",
            name = "98-Cell Seedling Pro-Trays",
            categoryId = ProductCategory.PLANT_NURSERY.id,
            shortDescription = "Reusable thermoformed nursery germination trays for uniform plugs.",
            fullDescription = "98-cavity agricultural nursery plug trays with root-training ribs and bottom drainage holes to raise disease-free vegetable and flower seedlings.",
            usageGuidance = "Fill cells gently with moist cocopeat-vermicompost media; avoid over-compacting.",
            unitLabel = "Pack of 10 Trays",
            basePriceExclTax = 280.00,
            gstRatePercent = 18.0,
            hsnCode = "39269099",
            stockQuantity = 33,
            imageResName = "img_cat_nursery_protection",
            isFeatured = true,
            isDemoSample = true
        ),
        ProductEntity(
            id = "nursery_grafting_tape",
            sku = "HKK-PN-702",
            name = "Biodegradable Nursery Grafting Tape",
            categoryId = ProductCategory.PLANT_NURSERY.id,
            shortDescription = "Stretchable moisture-seal grafting film for fruit tree propagation.",
            fullDescription = "Flexible translucent polyethylene grafting tape that seals scion-rootstock unions tightly against desiccation while allowing natural cambium expansion.",
            usageGuidance = "Wrap snugly from below union upwards with 50% overlap; remove once graft calluses.",
            unitLabel = "2 Rolls (30 mm × 100 m)",
            basePriceExclTax = 190.00,
            gstRatePercent = 18.0,
            hsnCode = "39191000",
            stockQuantity = 41,
            imageResName = "img_cat_nursery_protection",
            isFeatured = false,
            isDemoSample = true
        ),

        // 8. Agricultural Accessories
        ProductEntity(
            id = "acc_shade_net_50",
            sku = "HKK-AA-801",
            name = "UV Green Agro Shade Net (50% Shade)",
            categoryId = ProductCategory.AGRICULTURAL_ACCESSORIES.id,
            shortDescription = "Knitted HDPE 50% shade cloth for nurseries and vegetable crops.",
            fullDescription = "UV-stabilized monofilament agro shade net engineered to regulate heat stress, shield young seedlings from harsh sun, and reduce evapotranspiration.",
            usageGuidance = "Tension evenly over GI pipe or bamboo framework using UV shade-net clips.",
            unitLabel = "3 m × 10 m Sheet",
            basePriceExclTax = 880.00,
            gstRatePercent = 12.0,
            hsnCode = "60059000",
            stockQuantity = 16,
            imageResName = "img_cat_tools_irrigation",
            isFeatured = false,
            isDemoSample = true
        ),
        ProductEntity(
            id = "acc_sticky_traps",
            sku = "HKK-AA-802",
            name = "Yellow & Blue Insect Sticky Traps",
            categoryId = ProductCategory.AGRICULTURAL_ACCESSORIES.id,
            shortDescription = "Weather-resistant non-toxic pest monitoring traps for whiteflies and thrips.",
            fullDescription = "Dual-sided UV-resistant adhesive monitoring cards in scientifically selected wavelengths to monitor and reduce sucking pest pressure in greenhouses and open fields.",
            usageGuidance = "Hang 15–20 traps per acre just above crop canopy height using included ties.",
            unitLabel = "Pack of 25 Cards",
            basePriceExclTax = 250.00,
            gstRatePercent = 18.0,
            hsnCode = "38089990",
            stockQuantity = 48,
            imageResName = "img_cat_nursery_protection",
            isFeatured = false,
            isDemoSample = true
        ),

        // 9. Farm Equipment Parts
        ProductEntity(
            id = "part_sprayer_brass_nozzle",
            sku = "HKK-EP-901",
            name = "Hollow-Cone Brass Sprayer Nozzle Kit",
            categoryId = ProductCategory.FARM_EQUIPMENT_PARTS.id,
            shortDescription = "Precision brass spray nozzles with washers for knapsack sprayers.",
            fullDescription = "Corrosion-resistant machined brass hollow-cone nozzles producing fine uniform droplets for manual and battery-operated agricultural knapsack sprayers.",
            usageGuidance = "Match thread pitch (standard 1/4 in BSP) and inspect O-ring seal before pressurizing.",
            unitLabel = "Kit of 4 Nozzles",
            basePriceExclTax = 210.00,
            gstRatePercent = 18.0,
            hsnCode = "84249000",
            stockQuantity = 35,
            imageResName = "img_cat_tools_irrigation",
            isFeatured = false,
            isDemoSample = true
        ),
        ProductEntity(
            id = "part_battery_sprayer_pump",
            sku = "HKK-EP-902",
            name = "12V Diaphragm Pump for Battery Sprayer",
            categoryId = ProductCategory.FARM_EQUIPMENT_PARTS.id,
            shortDescription = "High-pressure 12V DC replacement diaphragm pump with auto cut-off.",
            fullDescription = "Replacement agricultural battery sprayer diaphragm pump rated for reliable field pressure with built-in pressure switch cut-off to conserve battery life.",
            usageGuidance = "Disconnect 12V battery terminals prior to replacement; verify polarity and clamp inlet hose tightly.",
            unitLabel = "1 Replacement Pump",
            basePriceExclTax = 690.00,
            gstRatePercent = 18.0,
            hsnCode = "84135090",
            stockQuantity = 0, // Demonstrates Out-of-Stock badge & filter accurately!
            imageResName = "img_cat_tools_irrigation",
            isFeatured = false,
            isDemoSample = true
        ),

        // 10. Crop Protection Products (HSN 3808 - 18% GST)
        ProductEntity(
            id = "prot_neem_oil_1500",
            sku = "HKK-CP-1001",
            name = "Azadirachtin 1500 PPM Botanical Neem Oil",
            categoryId = ProductCategory.CROP_PROTECTION.id,
            shortDescription = "Emulsifiable neem-based botanical crop protectant for integrated pest care.",
            fullDescription = "Water-emulsifiable neem formulation standardized to 1500 PPM Azadirachtin for broad-spectrum integrated pest management across vegetables, pulses, and orchards.",
            usageGuidance = "Dilute 2–3 ml per litre of water. Always follow label safety directions and wear protective gloves while spraying.",
            unitLabel = "500 ml Bottle",
            basePriceExclTax = 310.00,
            gstRatePercent = 18.0,
            hsnCode = "38089199",
            stockQuantity = 29,
            imageResName = "img_cat_nursery_protection",
            isFeatured = true,
            isDemoSample = true
        ),
        ProductEntity(
            id = "prot_trichoderma_bio",
            sku = "HKK-CP-1002",
            name = "Trichoderma Viride Bio-Fungicide Powder",
            categoryId = ProductCategory.CROP_PROTECTION.id,
            shortDescription = "Beneficial biological root-zone protectant for seed treatment and drenching.",
            fullDescription = "Talc-based biological Trichoderma viride formulation used in organic and conventional agriculture to protect roots against soil-borne fungal stress.",
            usageGuidance = "Use 10 g per kg of seed for seed treatment, or enrich 1 kg in 100 kg moist compost before soil application.",
            unitLabel = "1 kg Pack",
            basePriceExclTax = 230.00,
            gstRatePercent = 18.0,
            hsnCode = "38089290",
            stockQuantity = 22,
            imageResName = "img_cat_nursery_protection",
            isFeatured = false,
            isDemoSample = true
        )
    )
}
