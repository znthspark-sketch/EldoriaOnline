package com.eldoria.mmorpg

import android.graphics.Color

enum class WeaponCategory(val label: String) {
    CLOSE("Close"),
    RANGE("Range"),
    MAGICAL("Magic")
}

enum class WeaponSubType(val label: String) {
    SWORD("Sword"),
    AXE("Axe"),
    DAGGER("Dagger"),
    SPEAR("Spear"),
    HAMMER("Hammer"),
    BOW("Bow"),
    CROSSBOW("Crossbow"),
    WAND("Wand"),
    STAFF("Staff"),
    TOME("Tome"),
    ORB("Orb")
}

enum class MaterialType(val displayName: String, val basePrice: Int, val tier: Int) {
    STONE("Rough Stone", 8, 1),
    OAK_WOOD("Oak Wood", 10, 1),
    FLINT("Flint", 12, 1),
    ROPE("Rope", 11, 1),
    RAW_MEAT("Prime Meat", 14, 2),
    FISH_CARP("River Carp", 12, 1),
    FISH_TROUT("Silver Trout", 18, 2),
    FISH_SALMON("Crimson Salmon", 28, 3),
    FISH_CATFISH("Golden Catfish", 42, 4),
    FISH_LUNAR_KOI("Arcane Lunar Koi", 75, 5),
    RARE_PELT("Hunt Pelt", 22, 3),
    LEATHER("Leather", 15, 2),
    LINEN_FABRIC("Linen Fabric", 16, 2),
    IRON_ORE("Iron Ore", 18, 2),
    ELDER_WOOD("Elderwood", 24, 3),
    SILK_FABRIC("Silk Fabric", 26, 3),
    STEEL_INGOT("Steel", 32, 3),
    MANA_CRYSTAL("Mana Crystal", 40, 4),
    MANAWEAVE_FABRIC("Manaweave", 44, 4),
    MITHRIL_ORE("Mithril", 52, 4),
    BLOODSTONE_ORE("Bloodstone [Orc]", 65, 5),
    HERB_MOONLEAF("Moonleaf Herb", 16, 1),
    HERB_BLOODROOT("Bloodroot", 22, 2),
    HERB_MANA_BLOSSOM("Mana Blossom", 28, 3),
    HERB_SUNBERRY("Sunberry", 36, 4)
}

data class WeaponDef(
    val id: String,
    val name: String,
    val ownerRace: Race,
    val category: WeaponCategory,
    val baseDamage: Int,
    val rangePx: Float,
    val recipe: Map<MaterialType, Int>,
    val subType: WeaponSubType = when (category) {
        WeaponCategory.CLOSE -> WeaponSubType.SWORD
        WeaponCategory.RANGE -> WeaponSubType.BOW
        WeaponCategory.MAGICAL -> WeaponSubType.STAFF
    },
    val tier: Int = 1,
    val resourceCost: Int = when (category) {
        WeaponCategory.CLOSE -> 8
        WeaponCategory.RANGE -> 1
        WeaponCategory.MAGICAL -> 12
    },
    val projectileColor: Int = when (category) {
        WeaponCategory.MAGICAL -> Color.CYAN
        WeaponCategory.RANGE -> Color.rgb(255, 225, 130)
        WeaponCategory.CLOSE -> Color.WHITE
    }
)

data class ArmorDef(
    val id: String,
    val name: String,
    val ownerRace: Race,
    val defBonus: Int,
    val hpBonus: Int,
    val isHeavy: Boolean,
    val recipe: Map<MaterialType, Int>
)

object GearCatalog {
    fun effectivePowerMultiplier(wearer: Race, owner: Race): Float {
        return if (wearer == owner) 1.0f else 0.55f
    }

    private fun guessCloseSubType(name: String): WeaponSubType = when {
        name.contains("Axe", true) || name.contains("Cleaver", true) || name.contains("Halberd", true) || name.contains("Scythe", true) -> WeaponSubType.AXE
        name.contains("Dagger", true) || name.contains("Claw", true) || name.contains("Katar", true) || name.contains("Kukri", true) || name.contains("Knuckles", true) -> WeaponSubType.DAGGER
        name.contains("Spear", true) || name.contains("Glaive", true) || name.contains("Pike", true) || name.contains("Lance", true) -> WeaponSubType.SPEAR
        name.contains("Hammer", true) || name.contains("Maul", true) || name.contains("Mace", true) || name.contains("Club", true) || name.contains("Flail", true) -> WeaponSubType.HAMMER
        else -> WeaponSubType.SWORD
    }

    private fun guessRangeSubType(name: String): WeaponSubType = when {
        name.contains("Crossbow", true) || name.contains("Arbalest", true) || name.contains("Repeater", true) || name.contains("Bolt", true) || name.contains("Handcannon", true) || name.contains("Blunderbuss", true) -> WeaponSubType.CROSSBOW
        else -> WeaponSubType.BOW
    }

    private fun guessMagicSubType(name: String): WeaponSubType = when {
        name.contains("Wand", true) || name.contains("Charm", true) -> WeaponSubType.WAND
        name.contains("Tome", true) || name.contains("Grimoire", true) -> WeaponSubType.TOME
        name.contains("Orb", true) || name.contains("Prism", true) -> WeaponSubType.ORB
        else -> WeaponSubType.STAFF
    }

    private fun buildRaceWeapons(
        race: Race,
        closeNames: List<String>,
        rangeNames: List<String>,
        magicNames: List<String>
    ): List<WeaponDef> {
        val list = mutableListOf<WeaponDef>()
        closeNames.forEachIndexed { idx, name ->
            val tier = (idx + 1).coerceAtMost(5)
            val sub = guessCloseSubType(name)
            val reach = when (sub) {
                WeaponSubType.SPEAR -> 112f
                WeaponSubType.DAGGER -> 82f
                WeaponSubType.HAMMER, WeaponSubType.AXE -> 98f
                else -> 92f
            }
            val recipe = when {
                idx == 0 -> mapOf(MaterialType.OAK_WOOD to 2)
                tier <= 2 -> mapOf(MaterialType.IRON_ORE to 2, MaterialType.OAK_WOOD to 1)
                tier == 3 -> mapOf(MaterialType.STEEL_INGOT to 2, MaterialType.LEATHER to 1)
                tier == 4 -> mapOf(MaterialType.MITHRIL_ORE to 2, MaterialType.STEEL_INGOT to 1)
                else -> mapOf(MaterialType.MITHRIL_ORE to 3, MaterialType.MANA_CRYSTAL to 2, MaterialType.BLOODSTONE_ORE to 1)
            }
            list.add(
                WeaponDef(
                    id = "${race.name.lowercase()}_c_$idx",
                    name = name,
                    ownerRace = race,
                    category = WeaponCategory.CLOSE,
                    baseDamage = 11 + idx * 5,
                    rangePx = reach,
                    recipe = recipe,
                    subType = sub,
                    tier = tier,
                    resourceCost = (7 + tier).coerceAtMost(12)
                )
            )
        }
        rangeNames.forEachIndexed { idx, name ->
            val tier = (idx + 1).coerceAtMost(5)
            val sub = guessRangeSubType(name)
            val range = 360f + idx * 35f
            val recipe = when {
                idx == 0 -> mapOf(MaterialType.OAK_WOOD to 2, MaterialType.ROPE to 1)
                tier <= 2 -> mapOf(MaterialType.OAK_WOOD to 2, MaterialType.IRON_ORE to 1, MaterialType.ROPE to 1)
                tier == 3 -> mapOf(MaterialType.ELDER_WOOD to 2, MaterialType.STEEL_INGOT to 1, MaterialType.ROPE to 1)
                tier == 4 -> mapOf(MaterialType.ELDER_WOOD to 2, MaterialType.MITHRIL_ORE to 2)
                else -> mapOf(MaterialType.MITHRIL_ORE to 3, MaterialType.ELDER_WOOD to 2, MaterialType.MANA_CRYSTAL to 1)
            }
            list.add(
                WeaponDef(
                    id = "${race.name.lowercase()}_r_$idx",
                    name = name,
                    ownerRace = race,
                    category = WeaponCategory.RANGE,
                    baseDamage = 10 + idx * 5,
                    rangePx = range.coerceAtMost(580f),
                    recipe = recipe,
                    subType = sub,
                    tier = tier,
                    resourceCost = 1, // 1 Arrow per shot
                    projectileColor = if (tier >= 4) Color.rgb(120, 255, 210) else Color.rgb(255, 225, 130)
                )
            )
        }
        magicNames.forEachIndexed { idx, name ->
            val tier = (idx + 1).coerceAtMost(5)
            val sub = guessMagicSubType(name)
            val range = 340f + idx * 32f
            val recipe = when {
                idx == 0 -> mapOf(MaterialType.OAK_WOOD to 2, MaterialType.FLINT to 1)
                tier <= 2 -> mapOf(MaterialType.ELDER_WOOD to 1, MaterialType.MANA_CRYSTAL to 1)
                tier == 3 -> mapOf(MaterialType.ELDER_WOOD to 2, MaterialType.MANA_CRYSTAL to 2, MaterialType.MANAWEAVE_FABRIC to 1)
                tier == 4 -> mapOf(MaterialType.MITHRIL_ORE to 1, MaterialType.MANA_CRYSTAL to 3, MaterialType.MANAWEAVE_FABRIC to 1)
                else -> mapOf(MaterialType.MITHRIL_ORE to 2, MaterialType.MANA_CRYSTAL to 4, MaterialType.BLOODSTONE_ORE to 1)
            }
            val orbColor = when (tier) {
                1 -> Color.rgb(120, 220, 255)
                2 -> Color.rgb(90, 255, 220)
                3 -> Color.rgb(175, 130, 255)
                4 -> Color.rgb(255, 120, 220)
                else -> Color.rgb(255, 210, 90)
            }
            list.add(
                WeaponDef(
                    id = "${race.name.lowercase()}_m_$idx",
                    name = name,
                    ownerRace = race,
                    category = WeaponCategory.MAGICAL,
                    baseDamage = 12 + idx * 6,
                    rangePx = range.coerceAtMost(540f),
                    recipe = recipe,
                    subType = sub,
                    tier = tier,
                    resourceCost = 10 + tier * 2, // Mana cost
                    projectileColor = orbColor
                )
            )
        }
        return list
    }

    // Progression from Wooden starter gear -> Endgame Magical Ore weapons across Close, Range, and Magic
    val allWeapons: List<WeaponDef> = buildList {
        addAll(
            buildRaceWeapons(
                Race.HUMAN,
                closeNames = listOf("Wooden Practice Sword", "Iron Broadsword", "Vanguard Halberd", "Templar Mace", "Royal Steel Rapier", "Paladin Greatsword", "Starforged Ore Blade"),
                rangeNames = listOf("Wooden Shortbow", "Scout Crossbow", "Falconer Longbow", "Repeating Arbalest", "Marksman Mithril Bow", "Starforged Ore Longbow"),
                magicNames = listOf("Apprentice Wood Wand", "Crystal Scepter", "Sunfire Runestaff", "Chronicle Tome", "Archmage Mithril Rod", "Astral Ore Scepter")
            )
        )
        addAll(
            buildRaceWeapons(
                Race.ELF,
                closeNames = listOf("Wooden Training Sabre", "Iron Sylvan Blade", "Moonblade Twin-Dagger", "Glade Spear", "Winddancer Estoc", "Mithril Crescent Sword", "Starforged Sylvan Glaive"),
                rangeNames = listOf("Oak Hunting Bow", "Whisperwind Recurve", "Elven Longbow", "Moonbeam Windbow", "Mithril Canopy Bow", "Starforged Astral Bow"),
                magicNames = listOf("Elderwood Spark Wand", "Crystal Grove Staff", "Spiritweaver Harp-Staff", "Moonwell Grimoire", "Mithril Aether Prism", "Astral Ore Spire")
            )
        )
        addAll(
            buildRaceWeapons(
                Race.ORC,
                closeNames = listOf("Wooden Warclub", "Iron Cleaver", "Tuskgrip Battleaxe", "Skullcrusher Maul", "Steel Rageblade", "Mithril Warlord Greataxe", "Bloodstone Ore Doomblade"),
                rangeNames = listOf("Crude Wood Bow", "Heavy Bonebow", "Siege Crossbow", "Jagged Spearthrower", "Mithril Siege Bow", "Bloodstone Ore Repeater"),
                magicNames = listOf("Charred Wood Totem", "Shaman Crystal Rod", "Cinder Skull-Staff", "Blooddrum Grimoire", "Mithril Ash-Orb", "Bloodstone Ore Scepter")
            )
        )
        addAll(
            buildRaceWeapons(
                Race.BEAST_HUMAN,
                closeNames = listOf("Wooden Claw-Knuckles", "Iron Panther Scimitar", "Wolf-Fang Katar", "Feral Twin-Daggers", "Steel Lionheart Pike", "Mithril Alpha Claws", "Starforged Ore Scythe"),
                rangeNames = listOf("Sapling Hunter Bow", "Prowler Composite Bow", "Talon Crossbow", "Wildwood Longbow", "Mithril Gale Bow", "Starforged Predator Bow"),
                magicNames = listOf("Carved Wood Charm", "Moonhowl Crystal Wand", "Primal Fang-Staff", "Wildshape Tome", "Mithril Stormclaw Orb", "Astral Ore Totem")
            )
        )
        addAll(
            buildRaceWeapons(
                Race.DWARF,
                closeNames = listOf("Wooden Quarry Mallet", "Iron Forgehammer", "Runic Steel Battleaxe", "Deepdelver Warhammer", "Mithril Anvil Greataxe", "Starforged Ore Hammer"),
                rangeNames = listOf("Oak Bolt-Sling", "Iron Crossbow", "Steam-Powered Repeater", "Dwarven Heavy Arbalest", "Mithril Handcannon", "Starforged Ore Ballista"),
                magicNames = listOf("Runed Wood Rod", "Crystal Forge-Staff", "Magma Core Scepter", "Obsidian Rune-Tome", "Mithril Geomancer Orb", "Astral Ore Runestaff")
            )
        )
    }

    val allArmors: List<ArmorDef> = listOf(
        // Human
        ArmorDef("h_a1", "Human Linen Tunic", Race.HUMAN, 3, 15, false, mapOf(MaterialType.LINEN_FABRIC to 2)),
        ArmorDef("h_a2", "Human Chainmail", Race.HUMAN, 7, 35, false, mapOf(MaterialType.IRON_ORE to 3, MaterialType.LEATHER to 1)),
        ArmorDef("h_a3", "Royal Knight Plate", Race.HUMAN, 14, 65, true, mapOf(MaterialType.STEEL_INGOT to 3, MaterialType.SILK_FABRIC to 1)),
        // Elf
        ArmorDef("e_a1", "Elven Silk Cloak", Race.ELF, 4, 15, false, mapOf(MaterialType.SILK_FABRIC to 2)),
        ArmorDef("e_a2", "Sylvan Leather Vest", Race.ELF, 7, 30, false, mapOf(MaterialType.LEATHER to 2, MaterialType.LINEN_FABRIC to 2)),
        ArmorDef("e_a3", "Manaweave Archrobe", Race.ELF, 11, 45, false, mapOf(MaterialType.MANAWEAVE_FABRIC to 3, MaterialType.MANA_CRYSTAL to 1)),
        // Orc
        ArmorDef("o_a1", "Orcish Hide Harness", Race.ORC, 5, 25, false, mapOf(MaterialType.LEATHER to 3)),
        ArmorDef("o_a2", "Ironjaw Warplate", Race.ORC, 12, 60, true, mapOf(MaterialType.IRON_ORE to 4, MaterialType.LEATHER to 2)),
        ArmorDef("o_a3", "Warchief Mithril Plate", Race.ORC, 18, 90, true, mapOf(MaterialType.MITHRIL_ORE to 3, MaterialType.STEEL_INGOT to 2)),
        // Beast-Human
        ArmorDef("b_a1", "Feral Pelt Wrap", Race.BEAST_HUMAN, 4, 20, false, mapOf(MaterialType.LEATHER to 2, MaterialType.ROPE to 1)),
        ArmorDef("b_a2", "Stalker Silk-Hide", Race.BEAST_HUMAN, 8, 40, false, mapOf(MaterialType.LEATHER to 2, MaterialType.SILK_FABRIC to 2)),
        ArmorDef("b_a3", "Alpha Primal Brigandine", Race.BEAST_HUMAN, 12, 55, false, mapOf(MaterialType.IRON_ORE to 2, MaterialType.MANAWEAVE_FABRIC to 2)),
        // Dwarf
        ArmorDef("d_a1", "Miner's Canvas Coat", Race.DWARF, 5, 25, false, mapOf(MaterialType.LINEN_FABRIC to 3, MaterialType.LEATHER to 1)),
        ArmorDef("d_a2", "Ironhold Scale Mail", Race.DWARF, 12, 55, true, mapOf(MaterialType.IRON_ORE to 4, MaterialType.OAK_WOOD to 1)),
        ArmorDef("d_a3", "Deepforge Mithril Armor", Race.DWARF, 19, 95, true, mapOf(MaterialType.MITHRIL_ORE to 4, MaterialType.STEEL_INGOT to 2))
    )

    val campRecipe: Map<MaterialType, Int> = mapOf(
        MaterialType.OAK_WOOD to 2,
        MaterialType.LINEN_FABRIC to 1,
        MaterialType.ROPE to 1,
        MaterialType.FLINT to 1
    )

    val arrowBundleRecipe: Map<MaterialType, Int> = mapOf(
        MaterialType.OAK_WOOD to 1,
        MaterialType.FLINT to 1
    )

    fun starterWeaponFor(race: Race, classPath: ClassPath? = null): WeaponDef {
        val desiredCat = when {
            classPath == null -> WeaponCategory.CLOSE
            classPath.id in listOf("h_mag", "e_arc", "d_run") -> WeaponCategory.MAGICAL
            classPath.id in listOf("e_rng", "b_trk") -> WeaponCategory.RANGE
            else -> WeaponCategory.CLOSE
        }
        return allWeapons.firstOrNull { it.ownerRace == race && it.category == desiredCat }
            ?: allWeapons.first { it.ownerRace == race }
    }

    fun starterArmorFor(race: Race): ArmorDef = allArmors.first { it.ownerRace == race }

    // Area Boss-Slayer Relic Weapons (Found in Lv.10, Lv.20, Lv.30 Boss Areas)
    val relicWeapons: Map<Int, WeaponDef> = mapOf(
        10 to WeaponDef("relic_lv10", "Sunblade of Oakhaven", Race.HUMAN, WeaponCategory.CLOSE, 42, 98f, emptyMap(), WeaponSubType.SWORD, 4, 10),
        20 to WeaponDef("relic_lv20", "Stormpiercer Greatbow", Race.ELF, WeaponCategory.RANGE, 58, 520f, emptyMap(), WeaponSubType.BOW, 5, 1, Color.rgb(120, 255, 255)),
        30 to WeaponDef("relic_lv30", "Astral Dawnbreaker", Race.DWARF, WeaponCategory.CLOSE, 82, 108f, emptyMap(), WeaponSubType.HAMMER, 5, 12)
    )
}

data class NormalClothesDef(
    val id: String,
    val name: String,
    val hpBonus: Int,
    val speedBonusPct: Int,
    val spriteCol: Int,
    val spriteRow: Int,
    val minCraftLv: Int,
    val recipe: Map<MaterialType, Int>
)

data class FurnitureRecipe(
    val furniture: FurnitureType,
    val minCraftLv: Int,
    val recipe: Map<MaterialType, Int>
)


enum class ToolKind(val displayName: String) {
    HOE("Hoe"),
    AXE("Axe"),
    PICKAXE("Pickaxe"),
    FISHING_ROD("Fishing Rod")
}

data class GatheringToolDef(
    val id: String,
    val kind: ToolKind,
    val name: String,
    val tier: Int,
    val minCraftLv: Int,
    val speedBonusPct: Int,
    val yieldBonus: Int,
    val spriteCell: Int,
    val recipe: Map<MaterialType, Int>
)

object CraftBranchCatalog {
    val normalClothes = listOf(
        NormalClothesDef("cl_tunic", "Traveler Tunic", 8, 0, 0, 2, 1, mapOf(MaterialType.LINEN_FABRIC to 1, MaterialType.LEATHER to 1)),
        NormalClothesDef("cl_velvet", "Noble Velvet Coat", 14, 4, 1, 2, 2, mapOf(MaterialType.SILK_FABRIC to 2, MaterialType.LEATHER to 1)),
        NormalClothesDef("cl_winter", "Fur-Lined Winter Coat", 24, 2, 2, 2, 4, mapOf(MaterialType.LEATHER to 2, MaterialType.RARE_PELT to 1)),
        NormalClothesDef("cl_boots", "Adventurer Boots & Belt", 12, 8, 3, 2, 3, mapOf(MaterialType.LEATHER to 2, MaterialType.ROPE to 1))
    )

    val masterworkWeapons = listOf(
        Triple(1, WeaponDef("mw_blade", "Artisan Iron Sabre", Race.HUMAN, WeaponCategory.CLOSE, 22, 94f, mapOf(MaterialType.IRON_ORE to 2, MaterialType.OAK_WOOD to 1), WeaponSubType.SWORD, 2, 8), "All-Race Close"),
        Triple(3, WeaponDef("mw_bow", "Hunter's Recurve Bow", Race.ELF, WeaponCategory.RANGE, 28, 450f, mapOf(MaterialType.ELDER_WOOD to 2, MaterialType.ROPE to 2), WeaponSubType.BOW, 3, 1), "All-Race Range"),
        Triple(5, WeaponDef("mw_staff", "Runic Battle Staff", Race.DWARF, WeaponCategory.MAGICAL, 35, 430f, mapOf(MaterialType.ELDER_WOOD to 2, MaterialType.MANA_CRYSTAL to 2), WeaponSubType.STAFF, 4, 14, Color.rgb(175, 130, 255)), "All-Race Magic"),
        Triple(8, WeaponDef("mw_great", "Starforged Mithril Greatsword", Race.ORC, WeaponCategory.CLOSE, 54, 108f, mapOf(MaterialType.MITHRIL_ORE to 3, MaterialType.STEEL_INGOT to 2), WeaponSubType.SWORD, 5, 12), "Lv.8 Masterpiece")
    )

    val masterworkArmors = listOf(
        Triple(1, ArmorDef("ma_jerkin", "Reinforced Leather Jerkin", Race.BEAST_HUMAN, 6, 24, false, mapOf(MaterialType.LEATHER to 2, MaterialType.LINEN_FABRIC to 1)), "Light"),
        Triple(3, ArmorDef("ma_brig", "Artisan Steel Brigandine", Race.HUMAN, 11, 45, false, mapOf(MaterialType.STEEL_INGOT to 2, MaterialType.LEATHER to 2)), "Medium"),
        Triple(5, ArmorDef("ma_robe", "Starweave Mystic Robe", Race.ELF, 13, 55, false, mapOf(MaterialType.MANAWEAVE_FABRIC to 2, MaterialType.SILK_FABRIC to 2)), "Arcane"),
        Triple(8, ArmorDef("ma_plate", "Dragonscale Mithril Plate", Race.DWARF, 21, 105, true, mapOf(MaterialType.MITHRIL_ORE to 4, MaterialType.STEEL_INGOT to 2)), "Lv.8 Masterpiece")
    )

    val gatheringTools = listOf(
        // Tier 2 (Iron / Fiberglass)
        GatheringToolDef("tool_hoe_2", ToolKind.HOE, "Iron Hoe", 2, 2, 20, 1, 0, mapOf(MaterialType.IRON_ORE to 2, MaterialType.OAK_WOOD to 1)),
        GatheringToolDef("tool_axe_2", ToolKind.AXE, "Iron Axe", 2, 2, 20, 1, 3, mapOf(MaterialType.IRON_ORE to 2, MaterialType.OAK_WOOD to 1)),
        GatheringToolDef("tool_pick_2", ToolKind.PICKAXE, "Iron Pickaxe", 2, 2, 20, 1, 7, mapOf(MaterialType.IRON_ORE to 3, MaterialType.OAK_WOOD to 1)),
        GatheringToolDef("tool_rod_2", ToolKind.FISHING_ROD, "Fiberglass Rod", 2, 2, 20, 1, 11, mapOf(MaterialType.ELDER_WOOD to 2, MaterialType.ROPE to 2)),
        // Tier 3 (Steel / Iridium)
        GatheringToolDef("tool_hoe_3", ToolKind.HOE, "Steel Hoe", 3, 4, 35, 1, 0, mapOf(MaterialType.STEEL_INGOT to 2, MaterialType.ELDER_WOOD to 1)),
        GatheringToolDef("tool_axe_3", ToolKind.AXE, "Steel Axe", 3, 4, 35, 1, 3, mapOf(MaterialType.STEEL_INGOT to 2, MaterialType.ELDER_WOOD to 1)),
        GatheringToolDef("tool_pick_3", ToolKind.PICKAXE, "Steel Pickaxe", 3, 4, 35, 1, 7, mapOf(MaterialType.STEEL_INGOT to 3, MaterialType.ELDER_WOOD to 1)),
        GatheringToolDef("tool_rod_3", ToolKind.FISHING_ROD, "Iridium Rod", 3, 4, 35, 1, 11, mapOf(MaterialType.STEEL_INGOT to 2, MaterialType.MANA_CRYSTAL to 2, MaterialType.ROPE to 2)),
        // Tier 4 (Mithril / Starforged)
        GatheringToolDef("tool_hoe_4", ToolKind.HOE, "Mithril Hoe", 4, 7, 50, 2, 0, mapOf(MaterialType.MITHRIL_ORE to 3, MaterialType.ELDER_WOOD to 1)),
        GatheringToolDef("tool_axe_4", ToolKind.AXE, "Mithril Axe", 4, 7, 50, 2, 3, mapOf(MaterialType.MITHRIL_ORE to 3, MaterialType.ELDER_WOOD to 1)),
        GatheringToolDef("tool_pick_4", ToolKind.PICKAXE, "Mithril Pickaxe", 4, 7, 50, 2, 7, mapOf(MaterialType.MITHRIL_ORE to 3, MaterialType.ELDER_WOOD to 1)),
        GatheringToolDef("tool_rod_4", ToolKind.FISHING_ROD, "Starforged Angler Rod", 4, 7, 50, 2, 11, mapOf(MaterialType.MITHRIL_ORE to 3, MaterialType.MANA_CRYSTAL to 2, MaterialType.SILK_FABRIC to 2))
    )

    val furnitureRecipes = listOf(
        FurnitureRecipe(FurnitureType.WALL_TORCH, 1, mapOf(MaterialType.OAK_WOOD to 1, MaterialType.FLINT to 1)),
        FurnitureRecipe(FurnitureType.STORAGE_CHEST, 1, mapOf(MaterialType.OAK_WOOD to 2, MaterialType.IRON_ORE to 1)),
        FurnitureRecipe(FurnitureType.OAK_TABLE, 1, mapOf(MaterialType.OAK_WOOD to 3)),
        FurnitureRecipe(FurnitureType.BED, 2, mapOf(MaterialType.OAK_WOOD to 3, MaterialType.LINEN_FABRIC to 2)),
        FurnitureRecipe(FurnitureType.COOKING_STOVE, 2, mapOf(MaterialType.STONE to 4, MaterialType.IRON_ORE to 2)),
        FurnitureRecipe(FurnitureType.BUTCHERING_TABLE, 2, mapOf(MaterialType.OAK_WOOD to 3, MaterialType.IRON_ORE to 2)),
        FurnitureRecipe(FurnitureType.SEWING_LOOM, 3, mapOf(MaterialType.OAK_WOOD to 3, MaterialType.ROPE to 2, MaterialType.LINEN_FABRIC to 1)),
        FurnitureRecipe(FurnitureType.FORGE_ANVIL, 4, mapOf(MaterialType.IRON_ORE to 4, MaterialType.STONE to 4)),
        FurnitureRecipe(FurnitureType.POTION_TABLE, 4, mapOf(MaterialType.ELDER_WOOD to 2, MaterialType.MANA_CRYSTAL to 1)),
        FurnitureRecipe(FurnitureType.CARPENTER_BENCH, 3, mapOf(MaterialType.OAK_WOOD to 4, MaterialType.IRON_ORE to 2)),
        FurnitureRecipe(FurnitureType.BOOKCASE, 5, mapOf(MaterialType.ELDER_WOOD to 3, MaterialType.SILK_FABRIC to 1))
    )
}
