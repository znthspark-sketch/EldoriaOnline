package com.eldoria.mmorpg

import kotlin.random.Random

data class MarketListing(
    val id: String,
    val itemName: String,
    val categoryLabel: String,
    val priceGold: Int,
    val sellerName: String,
    val materialType: MaterialType? = null,
    val weapon: WeaponDef? = null,
    val armor: ArmorDef? = null
)

data class TownBuff(
    val title: String,
    val favoredRace: Race,
    val atkBonusPct: Int,
    val speedBonusPct: Int,
    val shopFeeDiscountPct: Int,
    var remainingSec: Float
)

data class GuildTask(
    val id: String,
    val posterName: String,
    val title: String,
    val requiredMat: MaterialType?,
    val requiredQty: Int,
    val killTarget: Int,
    val rewardGold: Int,
    val rewardXp: Int,
    val isPlayerPosted: Boolean = false
)

data class HostileBounty(
    val name: String,
    val race: String,
    var lastTx: Int,
    var lastTy: Int,
    val bountyGold: Int
)

object AdventureHouse {
    val guildTasks = mutableListOf<GuildTask>()
    val hostileBounties = mutableListOf<HostileBounty>()
    val npcCustomerNames = listOf(
        "Villager Elena", "Knight Gareth", "Alchemist Lyra", "Blacksmith Torin",
        "Merchant Galen", "Scholar Mira", "Ranger Kael", "Innkeeper Bram", "Traveler Sera"
    )

    private val questNpcs = listOf(
        "Captain Rowan", "Herbalist Lyra", "Blacksmith Torin",
        "Guildmaster Vance", "Scholar Mira", "Quartermaster Bram"
    )

    init {
        seedTasks()
    }

    fun generateRandomQuest(): GuildTask {
        val npc = questNpcs.random()
        val id = "nq_${System.currentTimeMillis()}_${Random.nextInt(1000, 9999)}"
        return if (Random.nextInt(100) < 38) {
            val kills = Random.nextInt(2, 6)
            val goldR = 45 + kills * 22
            val xpR = 65 + kills * 28
            GuildTask(id, npc, "Slay $kills Wild Monsters", null, 0, kills, goldR, xpR)
        } else {
            val mat = listOf(
                MaterialType.OAK_WOOD, MaterialType.STONE, MaterialType.IRON_ORE,
                MaterialType.FLINT, MaterialType.RAW_MEAT, MaterialType.ROPE,
                MaterialType.LINEN_FABRIC, MaterialType.FISH_CARP
            ).random()
            val qty = Random.nextInt(2, 5)
            val goldR = (mat.basePrice * qty * 1.6f).toInt().coerceAtLeast(35)
            val xpR = 50 + qty * 22
            GuildTask(id, npc, "Deliver $qty ${mat.displayName}", mat, qty, 0, goldR, xpR)
        }
    }

    fun refreshRandomQuests() {
        guildTasks.clear()
        repeat(4) {
            guildTasks.add(generateRandomQuest())
        }
    }

    fun seedTasks() {
        if (guildTasks.isNotEmpty()) return
        refreshRandomQuests()
    }

    fun updateHostileBounty(name: String, race: String, tx: Int, ty: Int) {}
    fun removeHostileBounty(name: String) {}
}

class TownMarket(
    val townName: String,
    val dominantRace: Race
) {
    val listings = mutableListOf<MarketListing>()
    var activeBuff: TownBuff = rollRandomBuff(dominantRace)
    val hourlyPrices = mutableMapOf<MaterialType, Int>()
    val priceTrends = mutableMapOf<MaterialType, Int>()

    init {
        MaterialType.values().forEach { mat ->
            val mult = directSellMultiplier(mat)
            hourlyPrices[mat] = (mat.basePrice * mult).toInt().coerceAtLeast(4)
            priceTrends[mat] = 0
        }
        seedStarterListings()
    }

    fun fluctuateHourlyPrices() {
        MaterialType.values().forEach { mat ->
            val anchor = (mat.basePrice * directSellMultiplier(mat)).toInt().coerceAtLeast(5)
            val current = hourlyPrices[mat] ?: anchor
            // Mean-reverting bounded hourly swing (-18% to +18%) for a stable economy
            val pull = ((anchor - current) * 0.35f).toInt()
            val swingPct = Random.nextInt(-16, 17)
            val nextPrice = ((current + pull) * (100 + swingPct) / 100f).toInt()
                .coerceIn((anchor * 0.65f).toInt().coerceAtLeast(4), (anchor * 1.45f).toInt())
            val pctChange = (((nextPrice - current).toFloat() / current.coerceAtLeast(1)) * 100).toInt()
            hourlyPrices[mat] = nextPrice
            priceTrends[mat] = pctChange
        }
    }

    fun estimatedPrice(mat: MaterialType): Int = hourlyPrices[mat] ?: mat.basePrice

    fun priceTrendPct(mat: MaterialType): Int = priceTrends[mat] ?: 0

    fun estimatedWeaponPrice(w: WeaponDef): Int = 25 + w.baseDamage * 2

    private fun seedStarterListings() {
        val raceWeapon = GearCatalog.allWeapons.filter { it.ownerRace == dominantRace }.take(3).random()
        val raceArmor = GearCatalog.allArmors.filter { it.ownerRace == dominantRace }.random()
        listings.add(
            MarketListing(
                id = "${townName}_w1",
                itemName = raceWeapon.name,
                categoryLabel = "${dominantRace.displayName} ${raceWeapon.category.label}",
                priceGold = estimatedWeaponPrice(raceWeapon),
                sellerName = "${dominantRace.displayName} Merchant",
                weapon = raceWeapon
            )
        )
        listings.add(
            MarketListing(
                id = "${townName}_a1",
                itemName = raceArmor.name,
                categoryLabel = "${dominantRace.displayName} Armor",
                priceGold = 55,
                sellerName = "${dominantRace.displayName} Smith",
                armor = raceArmor
            )
        )
        val mat = MaterialType.values().random()
        listings.add(
            MarketListing(
                id = "${townName}_m1",
                itemName = mat.displayName,
                categoryLabel = "Material",
                priceGold = estimatedPrice(mat),
                sellerName = "Caravan Trader",
                materialType = mat
            )
        )
    }

    fun directSellMultiplier(mat: MaterialType): Float {
        return when (dominantRace) {
            Race.DWARF -> if (mat == MaterialType.SILK_FABRIC || mat == MaterialType.MANAWEAVE_FABRIC || mat == MaterialType.OAK_WOOD) 1.35f else 1.0f
            Race.ELF -> if (mat == MaterialType.IRON_ORE || mat == MaterialType.STEEL_INGOT || mat == MaterialType.STONE) 1.35f else 1.0f
            Race.ORC -> if (mat == MaterialType.MANA_CRYSTAL || mat == MaterialType.LINEN_FABRIC) 1.35f else 1.0f
            Race.BEAST_HUMAN -> if (mat == MaterialType.MITHRIL_ORE || mat == MaterialType.FLINT) 1.35f else 1.0f
            Race.HUMAN -> 1.15f
        }
    }

    companion object {
        fun rollRandomBuff(race: Race): TownBuff {
            val events = when (race) {
                Race.HUMAN -> listOf(
                    TownBuff("Royal Trade Fair", Race.HUMAN, 10, 10, 35, 90f),
                    TownBuff("Vanguard Parade", Race.HUMAN, 20, 5, 20, 90f)
                )
                Race.ELF -> listOf(
                    TownBuff("Moonwell Resonance", Race.ELF, 25, 15, 30, 90f),
                    TownBuff("Silverleaf Festival", Race.ELF, 15, 20, 40, 90f)
                )
                Race.ORC -> listOf(
                    TownBuff("Bloodhorn Warcry", Race.ORC, 30, 10, 25, 90f),
                    TownBuff("Ironjaw Arena", Race.ORC, 25, 15, 35, 90f)
                )
                Race.BEAST_HUMAN -> listOf(
                    TownBuff("Full Moon Hunt", Race.BEAST_HUMAN, 20, 25, 30, 90f),
                    TownBuff("Feral Pack Rally", Race.BEAST_HUMAN, 25, 20, 25, 90f)
                )
                Race.DWARF -> listOf(
                    TownBuff("Masterforge Day", Race.DWARF, 15, 5, 50, 90f),
                    TownBuff("Deepdelver's Toast", Race.DWARF, 25, 10, 30, 90f)
                )
            }
            return events[Random.nextInt(events.size)]
        }
    }
}

enum class FurnitureType(
    val displayName: String,
    val priceGold: Int,
    val spriteCol: Int,
    val spriteRow: Int,
    val desc: String,
    val useCraftSheet: Boolean = false
) {
    BED("Cozy Bed", 55, 0, 1, "Sleep safely at home (100% HP & Energy)"),
    COOKING_STOVE("Cooking Hearth", 70, 1, 1, "Cook Meat, Stew, Pie & Fish at home"),
    POTION_TABLE("Potion Table", 85, 2, 1, "Brew Healing Potions & Elixirs at home"),
    BUTCHERING_TABLE("Butchering Table", 80, 3, 1, "Cut Meat & Skin Carcasses for Clothes"),
    SEWING_LOOM("Tailoring Loom", 75, 1, 2, "Tailor Clothes, Cloaks & Coats from Hide"),
    FORGE_ANVIL("Forge & Anvil", 95, 0, 0, "Craft Weapons & Armor inside your house", true),
    CARPENTER_BENCH("Furniture Bench", 85, 1, 0, "Craft Furniture, Torches & Woodwork", true),
    WALL_TORCH("Wall Torch", 25, 2, 0, "Warm glowing torchlight for your home", true),
    OAK_TABLE("Oak Table & Chair", 45, 3, 0, "Cozy wooden dining set for your room", true),
    BOOKCASE("Oak Bookcase", 60, 0, 1, "Scholarly bookcase (+10% Mastery XP)", true),
    STORAGE_CHEST("Storage Chest", 50, 0, 2, "Safe home storage chest")
}

data class HousePlot(
    val id: String,
    val townName: String,
    val plotName: String,
    val tx: Int,
    val ty: Int,
    val buyPrice: Int,
    var owned: Boolean = false,
    var tier: Int = 0, // 0=Plot, 1=Cabin (1 Room), 2=Cottage (2 Rooms), 3=Manor (3 Rooms)
    val furniture: MutableList<FurnitureType> = mutableListOf(),
    var clothesDrying: Boolean = false,
    var dryingTimerSec: Float = 0f,
    var driedClothesReady: Int = 0
) {
    fun maxFurnitureSlots(): Int = when (tier) {
        1 -> 3
        2 -> 5
        3 -> 8
        else -> 0
    }

    fun tierTitle(): String = when (tier) {
        1 -> "Wooden Cabin (1 Room)"
        2 -> "Expanded Cottage (2 Rooms)"
        3 -> "Stone Manor (3 Rooms)"
        else -> "Empty House Plot"
    }
}

enum class ProfessionShopType(
    val title: String,
    val reqMastery: MasteryType,
    val reqLevel: Int,
    val spriteCol: Int,
    val spriteRow: Int,
    val desc: String
) {
    TAVERN_INN("Tavern & Inn", MasteryType.COOKING, 5, 0, 0, "Cook meals, pour ale & rent Sleep Rooms"),
    MASTER_SMITH("Lv.20 Master Forge", MasteryType.CRAFTING, 20, 1, 0, "Grandmaster Weapon & Armor Shop"),
    GRAND_ALCHEMIST("Lv.20 Apothecary", MasteryType.ALCHEMY, 20, 2, 0, "Grandmaster Potion & Elixir Shop"),
    ROYAL_TAILOR("Lv.20 Tailor Boutique", MasteryType.HUNTING, 20, 3, 0, "Grandmaster Outfit & Cloak Shop"),
    CARPENTER_GUILD("Lv.20 Furniture Shop", MasteryType.WOODCUTTING, 20, 3, 1, "Grandmaster Furniture Emporium")
}

enum class ShopFurnitureType(
    val displayName: String,
    val priceGold: Int,
    val spriteCol: Int,
    val spriteRow: Int,
    val bonusDesc: String
) {
    BAR_COUNTER("Tavern Bar Counter", 65, 0, 1, "+15G per Patron Meal/Ale"),
    DINING_TABLE("Dining Chair & Table", 45, 2, 1, "Sit/Eat/Drink (+10G Tip)"),
    TAVERN_HEARTH("Tavern Hearth Fire", 75, 2, 3, "+25% Tavern Dish Value"),
    COZY_ARMCHAIR("Velvet Armchair", 55, 3, 3, "+8 HP/s while Sitting"),
    OPEN_SIGN("Hanging OPEN Sign", 40, 0, 3, "+40% Patron Visit Speed")
}

data class TavernRoomDef(
    val roomNumber: Int,
    val title: String,
    val sleepPriceGold: Int,
    val craftGoldCost: Int,
    val oakCost: Int,
    val fabricCost: Int,
    val isLuxury: Boolean = false,
    var unlocked: Boolean = false
)
