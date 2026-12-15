package com.eldoria.mmorpg

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

enum class WorldZoneId(
    val title: String,
    val levelRange: String,
    val isTown: Boolean,
    val biome: BiomeType,
    val cols: Int,
    val rows: Int,
    val isInterior: Boolean = false
) {
    TOWN_OAKHAVEN("Oakhaven City", "Safe Town", true, BiomeType.MEADOWS, 72, 58),
    TOWN_SILVERLEAF("Silverleaf Grove", "Safe Town", true, BiomeType.FOREST, 72, 58),
    TOWN_GRIMFORT("Grimfort Bastion", "Safe Town", true, BiomeType.OBSIDIAN, 72, 58),
    TOWN_WILDFANG("Wildfang Haven", "Safe Town", true, BiomeType.FOREST, 72, 58),
    TOWN_IRONHOLD("Ironhold Citadel", "Safe Town", true, BiomeType.HIGHLANDS, 72, 58),

    ZONE_MEADOWS("Whispering Meadows", "Lv. 1-5", false, BiomeType.MEADOWS, 100, 74),
    ZONE_FOREST("Whispering Pine Forest", "Lv. 5-10", false, BiomeType.FOREST, 104, 76),
    ZONE_GOBLINS("Goblin Outskirts", "Lv. 10-15", false, BiomeType.HIGHLANDS, 106, 76),
    ZONE_CRYSTAL("Crystal Caverns", "Lv. 15-22", false, BiomeType.CRYSTAL_CAVE, 106, 78),
    ZONE_FROST("Frostpeak Highlands", "Lv. 22-28", false, BiomeType.HIGHLANDS, 108, 80),
    ZONE_CITADEL("Malakor's Obsidian Citadel", "Lv. 28-35", false, BiomeType.OBSIDIAN, 112, 82),

    INTERIOR_COTTAGE("Elder's Cottage", "Safe Interior", false, BiomeType.MEADOWS, 26, 18, true),
    INTERIOR_MANOR("Hero's Manor", "Safe Interior", false, BiomeType.MEADOWS, 28, 20, true),
    INTERIOR_BLACKSMITH("Blacksmith Forge", "Safe Interior", false, BiomeType.HIGHLANDS, 28, 20, true),
    INTERIOR_TAVERN("Grand Tavern & Inn", "Safe Interior", false, BiomeType.MEADOWS, 30, 22, true),
    INTERIOR_GUILD("Arcane Guild Hall", "Safe Interior", false, BiomeType.CRYSTAL_CAVE, 28, 20, true);

    companion object {
        fun townForRace(race: Race): WorldZoneId = when (race) {
            Race.HUMAN -> TOWN_OAKHAVEN
            Race.ELF -> TOWN_SILVERLEAF
            Race.ORC -> TOWN_GRIMFORT
            Race.BEAST_HUMAN -> TOWN_WILDFANG
            Race.DWARF -> TOWN_IRONHOLD
        }
    }
}

data class TownInfo(
    val name: String,
    val dominantRace: Race,
    val centerTx: Int,
    val centerTy: Int,
    val market: TownMarket,
    val zoneId: WorldZoneId
)

data class LivingNpc(
    val id: String,
    val name: String,
    val role: String,
    var x: Float,
    var y: Float,
    val homeX: Float,
    val homeY: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var moveTimer: Float = 0f,
    var facingX: Float = 1f,
    var walkPhase: Float = 0f,
    var chatText: String? = null,
    var chatTimer: Float = 0f,
    val spriteType: Int = 0 // 0=Guard/Kaelen, 1=Villager/Lyra, 2=Elder/Merchant
)

data class LeveledEnemy(
    val id: String,
    val name: String,
    val type: Int,
    val level: Int,
    var x: Float,
    var y: Float,
    var hp: Int,
    val maxHp: Int,
    val atk: Int,
    var frame: Int = 0,
    var attackCooldown: Float = 0f,
    val isEventBoss: Boolean = false,
    val requiredWeaponId: String? = null,
    val passiveName: String = "",
    val skillName: String = "",
    var skillCooldown: Float = 3.5f,
    var hitFlashTimer: Float = 0f,
    var vxKnock: Float = 0f,
    var vyKnock: Float = 0f,
    val isHuntable: Boolean = false,
    var aggroed: Boolean = false,
    val spawnX: Float = x,
    val spawnY: Float = y,
    var patrolTimer: Float = 0f,
    var patrolDx: Float = 0f,
    var patrolDy: Float = 0f,
    var facingX: Float = 1f,
    var walkPhase: Float = 0f,
    var telegraphTimer: Float = 0f,
    var telegraphDuration: Float = 1.0f,
    var telegraphX: Float = 0f,
    var telegraphY: Float = 0f,
    var telegraphRadius: Float = 115f,
    var telegraphAngle: Float = 0f,
    var telegraphShape: Int = 0, // 0=Circle AoE, 1=Cone Cleave, 2=Line Dash/Beam
    var animState: Int = 0, // 0=Idle, 1=Stride, 2=Windup, 3=Strike
    var animTimer: Float = 0f,
    val def: Int = 0,
    val critChance: Int = 8,
    val secondarySkillName: String = "",
    var skillIndex: Int = 0,
    var enraged: Boolean = false,
    var summonedMinions: Boolean = false,
    var bleedTimer: Float = 0f,
    var bleedDmg: Int = 0,
    var bleedTickTimer: Float = 0f,
    var burnTimer: Float = 0f,
    var chillTimer: Float = 0f,
    var stunTimer: Float = 0f,
    var basicWindupTimer: Float = 0f
)

data class Projectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val damage: Int,
    val color: Int,
    var life: Float = 1.25f,
    val isEnemy: Boolean = false,
    val style: Int = 0, // 0=Arrow, 1=Magic Bolt, 2=Acid/Briar, 3=Bone Spear
    val trailX: FloatArray = FloatArray(6),
    val trailY: FloatArray = FloatArray(6),
    var trailCount: Int = 0,
    val maxRangePx: Float = 520f,
    var traveledPx: Float = 0f,
    val targetEnemyId: String? = null,
    val homingStrength: Float = 0f,
    val speed: Float = 540f,
    val isCrit: Boolean = false,
    var pierceLeft: Int = 0,
    val spriteCell: Int = -1,
    val armorPierce: Float = 0f,
    val statusType: Int = 0, // 0=None, 1=Bleed, 2=Burn, 3=Chill, 4=Stun
    val hitIds: MutableSet<String> = mutableSetOf()
)

data class BuildingStructure(
    val id: String,
    val name: String,
    val spriteIndex: Int,
    val tileX: Int,
    val tileY: Int,
    val widthTiles: Int,
    val heightTiles: Int,
    val doorTx: Int,
    val doorTy: Int,
    val interiorZone: WorldZoneId
)

data class FarmPlot(
    val id: String,
    val tx: Int,
    val ty: Int,
    var state: Int = 0, // 0=Untilled, 1=Tilled/Seeded
    var cropType: Int = 0, // 0=Turnip, 1=Wheat, 2=Pumpkin, 3=Starfruit
    var stage: Int = 0, // 0..3
    var watered: Boolean = false,
    var growthTimer: Float = 0f
)

data class ZoneData(
    val zoneId: WorldZoneId,
    val map: Array<IntArray>,
    val stations: MutableList<WorldStation>,
    val enemies: MutableList<LeveledEnemy>,
    val npcs: MutableList<LivingNpc>,
    val spawnTx: Int,
    val spawnTy: Int,
    val demonCastleTx: Int = -1,
    val demonCastleTy: Int = -1,
    val buildings: List<BuildingStructure> = emptyList(),
    val farmPlots: MutableList<FarmPlot> = mutableListOf()
)

object WorldGenerator {
    const val TILE_SIZE = 64f
    const val MAX_MONSTER_LEVEL = 35
    const val TOWN_HALF_W = 26
    const val TOWN_HALF_H = 20

    private val raceTownPresets = listOf(
        Triple(Race.HUMAN, "Oakhaven", WorldZoneId.TOWN_OAKHAVEN),
        Triple(Race.ELF, "Silverleaf", WorldZoneId.TOWN_SILVERLEAF),
        Triple(Race.ORC, "Grimfort", WorldZoneId.TOWN_GRIMFORT),
        Triple(Race.BEAST_HUMAN, "Wildfang", WorldZoneId.TOWN_WILDFANG),
        Triple(Race.DWARF, "Ironhold", WorldZoneId.TOWN_IRONHOLD)
    )

    fun createTowns(): List<TownInfo> {
        return raceTownPresets.map { (race, name, zId) ->
            TownInfo(name, race, zId.cols / 2, zId.rows / 2, TownMarket(name, race), zId)
        }
    }

    fun isSolidTile(tid: Int): Boolean {
        return tid == 4 || tid == 6 || tid == 7 || tid == 10 || tid == 11 || tid == 16 || tid == 17
    }

    fun isInsideAnyTown(tx: Int, ty: Int, towns: List<TownInfo>, margin: Int = 2): Boolean {
        return towns.any {
            abs(tx - it.centerTx) <= TOWN_HALF_W + margin &&
            abs(ty - it.centerTy) <= TOWN_HALF_H + margin
        }
    }

    fun isInsideAnyTownPx(wx: Float, wy: Float, towns: List<TownInfo>, margin: Int = 1): Boolean {
        val tx = (wx / TILE_SIZE).toInt()
        val ty = (wy / TILE_SIZE).toInt()
        return isInsideAnyTown(tx, ty, towns, margin)
    }

    fun generateZone(zoneId: WorldZoneId, towns: List<TownInfo>): ZoneData {
        return when {
            zoneId.isInterior -> generateInteriorZone(zoneId)
            zoneId.isTown -> generateTownZone(zoneId, towns)
            else -> generateMonsterZone(zoneId)
        }
    }

    private fun generateTownZone(zoneId: WorldZoneId, towns: List<TownInfo>): ZoneData {
        val cols = zoneId.cols
        val rows = zoneId.rows
        val cx = cols / 2
        val cy = rows / 2
        val town = towns.first { it.zoneId == zoneId }
        val tName = town.name

        val outerGrass = when (zoneId) {
            WorldZoneId.TOWN_GRIMFORT -> 15
            WorldZoneId.TOWN_IRONHOLD -> 9
            WorldZoneId.TOWN_SILVERLEAF -> 13
            else -> 0
        }

        val map = Array(rows) { r ->
            IntArray(cols) { c ->
                val dr = abs(r - cy)
                val dc = abs(c - cx)
                val isOuterWall = (dr == TOWN_HALF_H || dc == TOWN_HALF_W) && dr <= TOWN_HALF_H && dc <= TOWN_HALF_W
                val isCornerTower = (dr in (TOWN_HALF_H - 1)..TOWN_HALF_H && dc in (TOWN_HALF_W - 1)..TOWN_HALF_W)
                val isGate = (r in (cy - 1)..(cy + 1) || c in (cx - 1)..(cx + 1))
                val isAvenue = (dr <= TOWN_HALF_H && dc <= TOWN_HALF_W) && (r in (cy - 1)..(cy + 1) || c in (cx - 1)..(cx + 1))
                val isInnerPlaza = (dr <= 2 && dc <= 3)
                val isPlaza = (dr <= 4 && dc <= 6)
                val isRingRoad = (dr in 8..9 && dc <= 15) || (dc in 13..14 && dr <= 9)
                when {
                    r <= 1 || r >= rows - 2 || c <= 1 || c >= cols - 2 -> 10
                    isCornerTower -> 17
                    isOuterWall && !isGate -> 7
                    isInnerPlaza -> 9
                    isPlaza || isAvenue || isRingRoad -> 3
                    dr <= TOWN_HALF_H && dc <= TOWN_HALF_W -> outerGrass
                    else -> outerGrass
                }
            }
        }

        // Cobblestone district courtyards around major stations & shops
        val districts = listOf(
            cx - 14 to cy - 6, cx - 10 to cy - 4, cx - 20 to cy - 3,
            cx + 14 to cy - 6,
            cx - 14 to cy + 6, cx - 10 to cy + 4,
            cx + 14 to cy + 6, cx + 10 to cy + 4, cx + 20 to cy + 7, cx + 20 to cy - 3,
            cx to cy - 11
        )
        for ((dx, dy) in districts) {
            for (pr in (dy - 2)..(dy + 2)) {
                for (pc in (dx - 2)..(dx + 2)) {
                    if (pr in 3 until rows - 3 && pc in 3 until cols - 3 && !isSolidTile(map[pr][pc])) {
                        map[pr][pc] = 3
                    }
                }
            }
        }

        // Lush park tree clusters & Timber Grove trees inside safe corners
        val treeSpots = listOf(
            cx - 22 to cy - 15, cx - 20 to cy - 16, cx - 23 to cy - 13,
            cx + 22 to cy - 15, cx + 20 to cy - 16, cx + 23 to cy - 13,
            cx - 22 to cy + 16, cx - 24 to cy + 14,
            cx + 5 to cy + 14, cx + 10 to cy + 15, cx + 12 to cy + 13, cx + 7 to cy + 16,
            cx + 22 to cy + 15, cx + 20 to cy + 16, cx + 23 to cy + 13
        )
        for ((tx, ty) in treeSpots) {
            if (tx in 3 until cols - 3 && ty in 3 until rows - 3 && map[ty][tx] == outerGrass) {
                map[ty][tx] = 6
            }
        }

        // Wheat fields outside South Gate
        for (fr in (cy + TOWN_HALF_H + 1)..(cy + TOWN_HALF_H + 2).coerceAtMost(rows - 3)) {
            for (fc in (cx - 6)..(cx + 6)) {
                if (fc !in (cx - 1)..(cx + 1)) map[fr][fc] = 12
            }
        }

        val stations = mutableListOf<WorldStation>()
        val idx = towns.indexOf(town)
        stations.add(WorldStation("t${idx}_mkt", "Adventurer's Market", cx, cy, "MARKET", tName))
        stations.add(WorldStation("t${idx}_spirit", "Grand Shrine", cx, cy - 3, "SPIRIT", tName))
        stations.add(WorldStation("t${idx}_elder", "Town Elder", cx - 4, cy, "NPC_ELDER", tName))
        stations.add(WorldStation("t${idx}_npc", "Town Herald", cx + 4, cy, "NPC_TOWN", tName))
        stations.add(WorldStation("t${idx}_cook", "Plaza Campfire", cx, cy + 3, "COOK", tName))

        stations.add(WorldStation("t${idx}_wpn", "Weapon Shop", cx - 10, cy - 4, "WEAPON_SHOP", tName))
        stations.add(WorldStation("t${idx}_arm", "Armor Shop", cx - 10, cy + 4, "ARMOR_SHOP", tName))
        stations.add(WorldStation("t${idx}_mine", "Quarry Mine", cx - 20, cy - 3, "MINE", tName))

        stations.add(WorldStation("t${idx}_tavern", "Tavern & Shops", cx + 10, cy + 4, "PROFESSION_HUB", tName))
        stations.add(WorldStation("t${idx}_sleep", "Inn Bed", cx + 20, cy + 7, "SLEEP", tName))
        stations.add(WorldStation("t${idx}_prison", "Town Prison", cx + 20, cy - 3, "PRISON", tName))

        stations.add(WorldStation("t${idx}_farm", "Farm & Loom", cx - 16, cy + 12, "FARM", tName))
        stations.add(WorldStation("t${idx}_wood", "Timber Grove", cx + 8, cy + 13, "WOOD", tName))

        // 3 Residential House Plots in dedicated residential lots
        val plotOffsets = listOf(Triple(8, -13, 120), Triple(18, -13, 150), Triple(-8, 13, 180))
        plotOffsets.forEachIndexed { pIdx, (ox, oy, price) ->
            val ptx = cx + ox
            val pty = cy + oy
            for (pr in (pty - 1)..(pty + 1)) {
                for (pc in (ptx - 1)..(ptx + 1)) {
                    if (!isSolidTile(map[pr][pc])) map[pr][pc] = 2
                }
            }
            stations.add(WorldStation("plot_${tName}_${pIdx + 1}", "${tName} Plot #${pIdx + 1} (${price}G)", ptx, pty, "HOUSE_PLOT", tName))
        }

        // Albion-style Zone Gates at the city walls
        val (eastDest, westDest, northDest) = when (zoneId) {
            WorldZoneId.TOWN_OAKHAVEN -> Triple(WorldZoneId.ZONE_MEADOWS, WorldZoneId.ZONE_FOREST, WorldZoneId.ZONE_GOBLINS)
            WorldZoneId.TOWN_SILVERLEAF -> Triple(WorldZoneId.ZONE_CRYSTAL, WorldZoneId.ZONE_MEADOWS, WorldZoneId.ZONE_FOREST)
            WorldZoneId.TOWN_GRIMFORT -> Triple(WorldZoneId.ZONE_CITADEL, WorldZoneId.ZONE_FROST, WorldZoneId.ZONE_GOBLINS)
            WorldZoneId.TOWN_WILDFANG -> Triple(WorldZoneId.ZONE_FOREST, WorldZoneId.ZONE_MEADOWS, WorldZoneId.ZONE_CRYSTAL)
            else -> Triple(WorldZoneId.ZONE_FROST, WorldZoneId.ZONE_GOBLINS, WorldZoneId.ZONE_CRYSTAL)
        }
        stations.add(WorldStation("gate_e", "Gate -> ${eastDest.title} (${eastDest.levelRange})", cx + TOWN_HALF_W, cy, "ZONE_GATE", targetZone = eastDest))
        stations.add(WorldStation("gate_w", "Gate -> ${westDest.title} (${westDest.levelRange})", cx - TOWN_HALF_W, cy, "ZONE_GATE", targetZone = westDest))
        stations.add(WorldStation("gate_n", "Gate -> ${northDest.title} (${northDest.levelRange})", cx, cy - TOWN_HALF_H, "ZONE_GATE", targetZone = northDest))

        // Living Town NPCs distributed naturally across districts & gates
        val npcs = mutableListOf<LivingNpc>()
        val guardQuotes = listOf("All clear at the gates!", "Monsters stay outside our walls.", "Stay sharp out in the wilds!")
        val villagerQuotes = listOf("Fresh bread at the Tavern!", "Lovely day in $tName.", "Heard the Adventurer's Market is booming!", "Have you seen the new plots?")
        val customerQuotes = listOf("Looking for fine ore gear!", "Any potions for sale today?", "Good prices at the Market!")

        val npcSeeds = listOf(
            Triple("Guard Aldric", "City Guard", 0) to (cx - 22 to cy - 1),
            Triple("Captain Rowan", "Gate Captain", 1) to (cx + 22 to cy + 1),
            Triple("Sentry Brynn", "Crossbow Sentry", 2) to (cx - 2 to cy - 17),
            Triple("Baker Bram", "Town Baker", 3) to (cx + 12 to cy + 9),
            Triple("Artisan Faye", "Master Weaver", 4) to (cx - 15 to cy + 10),
            Triple("Scholar Mira", "Lorekeeper", 5) to (cx + 3 to cy - 9),
            Triple("Merchant Galen", "Spice Trader", 6) to (cx - 3 to cy - 2),
            Triple("Customer Lyra", "Town Shopper", 7) to (cx + 3 to cy + 2),
            Triple("Barmaid Clara", "Tavern Server", 8) to (cx + 15 to cy + 9),
            Triple("Bard Cedric", "Wandering Bard", 10) to (cx - 4 to cy + 3),
            Triple("Apprentice Leo", "Forge Helper", 14) to (cx - 12 to cy - 4),
            Triple("Lady Evelyn", "Town Noble", 15) to (cx + 12 to cy - 4)
        )
        npcSeeds.forEachIndexed { nIdx, (meta, pos) ->
            val quote = when (meta.third) {
                0 -> guardQuotes[nIdx % guardQuotes.size]
                1 -> villagerQuotes[nIdx % villagerQuotes.size]
                else -> customerQuotes[nIdx % customerQuotes.size]
            }
            npcs.add(
                LivingNpc(
                    id = "npc_${zoneId.name}_$nIdx",
                    name = meta.first,
                    role = meta.second,
                    x = pos.first * TILE_SIZE,
                    y = pos.second * TILE_SIZE,
                    homeX = pos.first * TILE_SIZE,
                    homeY = pos.second * TILE_SIZE,
                    chatText = if (nIdx % 3 == 0) quote else null,
                    chatTimer = if (nIdx % 3 == 0) 4.0f else 0f,
                    spriteType = meta.third
                )
            )
        }

        val buildings = listOf(
            BuildingStructure("b_${idx}_forge", "Blacksmith Forge", 1, cx - 14, cy - 6, 5, 4, cx - 14, cy - 5, WorldZoneId.INTERIOR_BLACKSMITH),
            BuildingStructure("b_${idx}_tavern", "Grand Tavern & Inn", 2, cx + 14, cy + 6, 5, 4, cx + 14, cy + 7, WorldZoneId.INTERIOR_TAVERN),
            BuildingStructure("b_${idx}_guild", "Arcane Guild Hall", 3, cx, cy - 11, 5, 4, cx, cy - 10, WorldZoneId.INTERIOR_GUILD),
            BuildingStructure("b_${idx}_manor", "Hero's Manor", 0, cx + 14, cy - 6, 4, 4, cx + 14, cy - 5, WorldZoneId.INTERIOR_MANOR),
            BuildingStructure("b_${idx}_cottage", "Elder's Cottage", 0, cx - 14, cy + 6, 4, 4, cx - 14, cy + 7, WorldZoneId.INTERIOR_COTTAGE)
        )
        for (b in buildings) {
            val left = (b.tileX - b.widthTiles / 2).coerceIn(2, cols - 3)
            val right = (b.tileX + b.widthTiles / 2).coerceIn(2, cols - 3)
            val top = (b.tileY - b.heightTiles + 1).coerceIn(2, rows - 3)
            val bottom = (b.tileY - 1).coerceIn(2, rows - 3)
            for (br in top..bottom) {
                for (bc in left..right) {
                    map[br][bc] = 7
                }
            }
            if (b.doorTy in 2 until rows - 2 && b.doorTx in 2 until cols - 2) {
                map[b.doorTy][b.doorTx] = 3
            }
            stations.add(WorldStation("door_${b.id}", "Enter ${b.name}", b.doorTx, b.doorTy, "BUILDING_DOOR", tName, targetZone = b.interiorZone))
        }

        // Medieval Town Props (Lanterns along roads, Tavern Patio, Statues, Flowerbeds, Railings)
        val decorList = listOf(
            Triple(cx - 6, cy - 4, "DECOR_LANTERN"),
            Triple(cx + 6, cy - 4, "DECOR_LANTERN"),
            Triple(cx - 6, cy + 4, "DECOR_LANTERN"),
            Triple(cx + 6, cy + 4, "DECOR_LANTERN"),
            Triple(cx - 2, cy - 15, "DECOR_LANTERN"),
            Triple(cx + 2, cy - 15, "DECOR_LANTERN"),
            Triple(cx - 18, cy - 2, "DECOR_LANTERN"),
            Triple(cx + 18, cy - 2, "DECOR_LANTERN"),
            Triple(cx + 11, cy + 8, "DECOR_TAVERN_PATIO"),
            Triple(cx + 17, cy + 8, "DECOR_TAVERN_PATIO"),
            Triple(cx - 3, cy - 9, "DECOR_BRAZIER"),
            Triple(cx + 3, cy - 9, "DECOR_BRAZIER"),
            Triple(cx - 5, cy - 2, "DECOR_STATUE"),
            Triple(cx + 5, cy - 2, "DECOR_STATUE"),
            Triple(cx - 8, cy + 2, "DECOR_FLOWERS"),
            Triple(cx + 8, cy + 2, "DECOR_FLOWERS"),
            Triple(cx - 8, cy - 2, "DECOR_FLOWERS"),
            Triple(cx + 8, cy - 2, "DECOR_FLOWERS"),
            Triple(cx - 3, cy + 5, "DECOR_RAIL"),
            Triple(cx + 3, cy + 5, "DECOR_RAIL")
        )
        decorList.forEachIndexed { dIdx, (dx, dy, dKind) ->
            if (dx in 3 until cols - 3 && dy in 3 until rows - 3) {
                stations.add(WorldStation("tdecor_${idx}_$dIdx", dKind, dx, dy, dKind, tName))
            }
        }

        // Spawn Village Class Masters neatly around the Grand Plaza
        val masters = ClassMasterCatalog.mastersForRace(town.dominantRace)
        masters.forEachIndexed { mIdx, m ->
            val mx = (cx - 5 + mIdx * 5) * TILE_SIZE
            val my = (cy + 6) * TILE_SIZE
            npcs.add(
                LivingNpc(
                    id = m.id,
                    name = m.masterName,
                    role = m.masterTitle,
                    x = mx,
                    y = my,
                    homeX = mx,
                    homeY = my,
                    chatText = "Seek ${m.requiredMastery.displayName} Lv.${m.requiredMasteryLv}!",
                    chatTimer = 4.5f,
                    spriteType = 100 + m.masterSpriteCell
                )
            )
        }

        // Stardew-style 3x4 Interactive Farm Plots + Shipping Bin in Southwest Homestead
        val farmPlots = mutableListOf<FarmPlot>()
        val farmBaseTx = cx - 21
        val farmBaseTy = cy + 9
        for (fr in 0..2) {
            for (fc in 0..3) {
                val ftx = farmBaseTx + fc
                val fty = farmBaseTy + fr
                if (ftx in 2 until cols - 2 && fty in 2 until rows - 2) {
                    map[fty][ftx] = 2 // Rich dirt patch
                    farmPlots.add(FarmPlot("fp_${zoneId.name}_${fr}_$fc", ftx, fty, state = if (fr == 0 && fc < 2) 1 else 0, cropType = fc % 4, stage = if (fr == 0 && fc < 2) 2 else 0, watered = false))
                }
            }
        }
        stations.add(WorldStation("ship_${zoneId.name}", "Shipping Bin", farmBaseTx + 4, farmBaseTy + 1, "SHIPPING_BIN", tName))

        return ZoneData(zoneId, map, stations, mutableListOf(), npcs, cx, cy + 2, buildings = buildings, farmPlots = farmPlots)
    }

    private fun generateMonsterZone(zoneId: WorldZoneId): ZoneData {
        val cols = zoneId.cols
        val rows = zoneId.rows
        val map = Array(rows) { r ->
            IntArray(cols) { c ->
                when {
                    r <= 1 || r >= rows - 2 || c <= 1 || c >= cols - 2 -> 10
                    // River running down the east side of Meadows/Forest
                    (zoneId == WorldZoneId.ZONE_MEADOWS || zoneId == WorldZoneId.ZONE_FOREST) && c == cols - 12 && r !in (rows / 2 - 1)..(rows / 2 + 1) -> 4
                    (zoneId == WorldZoneId.ZONE_MEADOWS || zoneId == WorldZoneId.ZONE_FOREST) && c == cols - 12 && r in (rows / 2 - 1)..(rows / 2 + 1) -> 5
                    zoneId == WorldZoneId.ZONE_MEADOWS -> if (Random.nextInt(100) < 5) 6 else if (Random.nextInt(100) < 16) 1 else 0
                    zoneId == WorldZoneId.ZONE_FOREST -> if (Random.nextInt(100) < 13) 11 else if (Random.nextInt(100) < 15) 1 else 0
                    zoneId == WorldZoneId.ZONE_GOBLINS -> if (Random.nextInt(100) < 10) 10 else if (Random.nextInt(100) < 20) 2 else 9
                    zoneId == WorldZoneId.ZONE_CRYSTAL -> if (Random.nextInt(100) < 9) 17 else if (Random.nextInt(100) < 40) 14 else 13
                    zoneId == WorldZoneId.ZONE_FROST -> if (Random.nextInt(100) < 12) 10 else 9
                    else -> if (Random.nextInt(100) < 10) 10 else 15 // Obsidian Citadel
                }
            }
        }

        // Clear central road & boss arena
        val midY = rows / 2
        for (c in 3 until cols - 3) {
            if (map[midY][c] != 4 && map[midY][c] != 5) map[midY][c] = 2
            if (map[midY - 1][c] != 4 && map[midY - 1][c] != 5) map[midY - 1][c] = 2
        }

        val bossTx = cols - 16
        val bossTy = midY
        for (r in (bossTy - 6)..(bossTy + 6)) {
            for (c in (bossTx - 6)..(bossTx + 6)) {
                map[r][c] = 15
            }
        }

        // Ancient Temple Courtyard & World-Tree Shrine Landmark in every Adventure Zone
        val shrineTx = cols / 2
        val shrineTy = midY - 12
        for (sr in (shrineTy - 4)..(shrineTy + 4)) {
            for (sc in (shrineTx - 5)..(shrineTx + 5)) {
                if (sr in 3 until rows - 3 && sc in 3 until cols - 3) map[sr][sc] = 3
            }
        }

        val stations = mutableListOf<WorldStation>()
        // Zone Gates (West returns to Town/Prev Zone, East advances to Next Zone)
        val (westGate, eastGate, northGate) = when (zoneId) {
            WorldZoneId.ZONE_MEADOWS -> Triple(WorldZoneId.TOWN_OAKHAVEN, WorldZoneId.ZONE_FOREST, WorldZoneId.TOWN_SILVERLEAF)
            WorldZoneId.ZONE_FOREST -> Triple(WorldZoneId.ZONE_MEADOWS, WorldZoneId.ZONE_GOBLINS, WorldZoneId.TOWN_WILDFANG)
            WorldZoneId.ZONE_GOBLINS -> Triple(WorldZoneId.ZONE_FOREST, WorldZoneId.ZONE_CRYSTAL, WorldZoneId.TOWN_OAKHAVEN)
            WorldZoneId.ZONE_CRYSTAL -> Triple(WorldZoneId.ZONE_GOBLINS, WorldZoneId.ZONE_FROST, WorldZoneId.TOWN_SILVERLEAF)
            WorldZoneId.ZONE_FROST -> Triple(WorldZoneId.ZONE_CRYSTAL, WorldZoneId.ZONE_CITADEL, WorldZoneId.TOWN_IRONHOLD)
            else -> Triple(WorldZoneId.ZONE_FROST, WorldZoneId.TOWN_GRIMFORT, WorldZoneId.TOWN_OAKHAVEN)
        }
        stations.add(WorldStation("zgate_w", "Portal -> ${westGate.title}", 4, midY, "ZONE_GATE", targetZone = westGate))
        stations.add(WorldStation("zgate_e", "Portal -> ${eastGate.title}", cols - 5, midY, "ZONE_GATE", targetZone = eastGate))
        stations.add(WorldStation("zgate_n", "Portal -> ${northGate.title}", cols / 2, 4, "ZONE_GATE", targetZone = northGate))
        // Drakantos-style Ancient Ruin & Temple Props in Adventure Zones
        stations.add(WorldStation("shrine_tree_${zoneId.name}", "Ancient World Tree", shrineTx, shrineTy - 2, "DECOR_WORLD_TREE"))
        stations.add(WorldStation("shrine_rune_${zoneId.name}", "Runic Sanctuary", shrineTx, shrineTy + 1, "DECOR_RUNE_CIRCLE"))
        stations.add(WorldStation("shrine_braz_l_${zoneId.name}", "Temple Brazier", shrineTx - 3, shrineTy + 1, "DECOR_BRAZIER"))
        stations.add(WorldStation("shrine_braz_r_${zoneId.name}", "Temple Brazier", shrineTx + 3, shrineTy + 1, "DECOR_BRAZIER"))
        stations.add(WorldStation("shrine_pil_l_${zoneId.name}", "Runestone", shrineTx - 4, shrineTy - 2, "DECOR_RUNESTONE"))
        stations.add(WorldStation("shrine_pil_r_${zoneId.name}", "Runestone", shrineTx + 4, shrineTy - 2, "DECOR_RUNESTONE"))
        stations.add(WorldStation("boss_braz_1_${zoneId.name}", "Boss Brazier", bossTx - 5, bossTy - 4, "DECOR_BRAZIER"))
        stations.add(WorldStation("boss_braz_2_${zoneId.name}", "Boss Brazier", bossTx + 5, bossTy - 4, "DECOR_BRAZIER"))
        stations.add(WorldStation("boss_braz_3_${zoneId.name}", "Boss Brazier", bossTx - 5, bossTy + 4, "DECOR_BRAZIER"))
        stations.add(WorldStation("boss_braz_4_${zoneId.name}", "Boss Brazier", bossTx + 5, bossTy + 4, "DECOR_BRAZIER"))
        repeat(10) { fIdx ->
            val fx = Random.nextInt(8, cols - 8)
            val fy = Random.nextInt(6, rows - 6)
            if (!isSolidTile(map[fy][fx])) {
                stations.add(WorldStation("zfern_${zoneId.name}_$fIdx", "Lush Fern", fx, fy, if (fIdx % 3 == 0) "DECOR_RUNESTONE" else "DECOR_FERN"))
            }
        }

        // Resource nodes (Wood, Ore, Fishing, Relics)
        repeat(8) { idx ->
            val rx = Random.nextInt(8, cols - 8)
            val ry = Random.nextInt(6, rows - 6)
            if (!isSolidTile(map[ry][rx])) {
                stations.add(WorldStation("zw_${zoneId.name}_$idx", "Wild Timber Tree", rx, ry, "WOOD"))
            }
        }
        repeat(8) { idx ->
            val rx = Random.nextInt(8, cols - 8)
            val ry = Random.nextInt(6, rows - 6)
            if (!isSolidTile(map[ry][rx])) {
                stations.add(WorldStation("zm_${zoneId.name}_$idx", "Wild Ore Vein", rx, ry, "MINE"))
            }
        }
        if (zoneId == WorldZoneId.ZONE_MEADOWS || zoneId == WorldZoneId.ZONE_FOREST) {
            stations.add(WorldStation("zfish_1", "Fishing Spot", cols - 13, midY - 4, "FISH"))
            stations.add(WorldStation("zfish_2", "Fishing Spot", cols - 13, midY + 4, "FISH"))
        }
        if (zoneId == WorldZoneId.ZONE_FOREST) {
            stations.add(WorldStation("relic_10", "Relic: Sunblade of Oakhaven", 26, 12, "RELIC_10"))
            stations.add(WorldStation("npc_scholar", "Wandering Scholar (Day)", 18, 16, "NPC_SCHOLAR"))
        }
        if (zoneId == WorldZoneId.ZONE_CRYSTAL) {
            stations.add(WorldStation("relic_20", "Relic: Stormpiercer Greatbow", 28, 12, "RELIC_20"))
            stations.add(WorldStation("cave_shrine", "Crystal Cavern Altar", 34, 14, "SPIRIT"))
            stations.add(WorldStation("npc_hermit", "Crystal Hermit (Night)", 24, 30, "NPC_HERMIT"))
        }
        if (zoneId == WorldZoneId.ZONE_CITADEL) {
            stations.add(WorldStation("relic_30", "Relic: Astral Dawnbreaker", 22, 16, "RELIC_30"))
        }

        // Dedicated Monsters + Zone Boss
        val enemies = mutableListOf<LeveledEnemy>()
        val count = 18
        for (i in 0 until count) {
            val mx = Random.nextInt(9, cols - 9)
            val my = Random.nextInt(7, rows - 7)
            if (isSolidTile(map[my][mx]) || hypot((mx - 4).toFloat(), (my - midY).toFloat()) < 5f) continue
            enemies.add(spawnZoneMonster("zm_${zoneId.name}_$i", mx, my, zoneId))
        }

        // Zone Boss (MMORPG Raid Stats, Defenses, Crit & Dual Signature Skills)
        val boss = when (zoneId) {
            WorldZoneId.ZONE_MEADOWS -> LeveledEnemy("boss_meadows", "Boss: King Slime", 10, 5, bossTx * TILE_SIZE, bossTy * TILE_SIZE, 420, 420, 20, isEventBoss = true, passiveName = "Gelatinous Crown", skillName = "Royal Acid Fan", secondarySkillName = "Crown Slam", def = 5, critChance = 10)
            WorldZoneId.ZONE_FOREST -> LeveledEnemy("boss_10", "Boss: Mossclaw Titan", 10, 10, bossTx * TILE_SIZE, bossTy * TILE_SIZE, 920, 920, 38, isEventBoss = true, requiredWeaponId = "relic_lv10", passiveName = "Barkskin Thorns", skillName = "Briar Barrage", secondarySkillName = "Rootquake Slam", def = 10, critChance = 12)
            WorldZoneId.ZONE_GOBLINS -> LeveledEnemy("boss_goblins", "Boss: Goblin Warchief", 11, 15, bossTx * TILE_SIZE, bossTy * TILE_SIZE, 1380, 1380, 54, isEventBoss = true, passiveName = "Bloodhorn Rage", skillName = "Warlord Charge", secondarySkillName = "Whirlwind Cleave", def = 14, critChance = 20)
            WorldZoneId.ZONE_CRYSTAL -> LeveledEnemy("boss_20", "Boss: Crystal Guardian", 12, 20, bossTx * TILE_SIZE, bossTy * TILE_SIZE, 2050, 2050, 72, isEventBoss = true, requiredWeaponId = "relic_lv20", passiveName = "Prism Barrier", skillName = "Prism Laser", secondarySkillName = "Crystal Nova", def = 18, critChance = 15)
            WorldZoneId.ZONE_FROST -> LeveledEnemy("boss_frost", "Boss: Ironjaw Warlord", 11, 26, bossTx * TILE_SIZE, bossTy * TILE_SIZE, 2900, 2900, 92, isEventBoss = true, requiredWeaponId = "relic_lv20", passiveName = "Glacial Armor", skillName = "Glacial Breaker", secondarySkillName = "Frostpeak Charge", def = 24, critChance = 18)
            else -> {
                enemies.add(LeveledEnemy("boss_30", "Boss: Dread Lich Vaelor", 12, 30, (bossTx - 12) * TILE_SIZE, bossTy * TILE_SIZE, 3400, 3400, 104, isEventBoss = true, requiredWeaponId = "relic_lv30", passiveName = "Phylactery Ward", skillName = "Necro Nova", secondarySkillName = "Soul Harvest", def = 20, critChance = 22))
                LeveledEnemy("boss_demon_lord", "Demon Lord Malakor", 12, 35, bossTx * TILE_SIZE, bossTy * TILE_SIZE, 5600, 5600, 132, isEventBoss = true, requiredWeaponId = "relic_lv30", passiveName = "Crown of Ash", skillName = "Abyssal Cleave", secondarySkillName = "Doom Nova", def = 28, critChance = 25)
            }
        }
        enemies.add(boss)

        val castleTx = if (zoneId == WorldZoneId.ZONE_CITADEL) bossTx else -1
        val castleTy = if (zoneId == WorldZoneId.ZONE_CITADEL) bossTy else -1
        return ZoneData(zoneId, map, stations, enemies, mutableListOf(), 7, midY, castleTx, castleTy)
    }

    private fun generateInteriorZone(zoneId: WorldZoneId): ZoneData {
        val cols = zoneId.cols
        val rows = zoneId.rows
        val cx = cols / 2
        val cy = rows / 2
        val map = Array(rows) { r ->
            IntArray(cols) { c ->
                when {
                    r <= 1 || r >= rows - 1 || c <= 1 || c >= cols - 2 -> 10
                    r in (cy - 2)..(cy + 2) && c in (cx - 3)..(cx + 3) -> 19
                    else -> 18
                }
            }
        }
        map[rows - 2][cx] = 19
        val stations = mutableListOf<WorldStation>()
        val npcs = mutableListOf<LivingNpc>()

        stations.add(WorldStation("exit_${zoneId.name}", "Exit to Town", cx, rows - 2, "EXIT_DOOR"))
        stations.add(WorldStation("prop_torch_l_${zoneId.name}", "Wall Torch", 4, 2, "INTERIOR_PROP", "11"))
        stations.add(WorldStation("prop_torch_r_${zoneId.name}", "Wall Torch", cols - 5, 2, "INTERIOR_PROP", "11"))
        stations.add(WorldStation("prop_hearth_${zoneId.name}", "Warm Hearth", cx, 2, "COOK"))
        stations.add(WorldStation("prop_plant_l_${zoneId.name}", "Indoor Fern", 3, rows - 3, "INTERIOR_PROP", "14"))
        stations.add(WorldStation("prop_plant_r_${zoneId.name}", "Indoor Fern", cols - 4, rows - 3, "INTERIOR_PROP", "14"))

        when (zoneId) {
            WorldZoneId.INTERIOR_TAVERN -> {
                stations.add(WorldStation("int_tavern_counter", "Tavern Bar", cx - 5, 4, "PROFESSION_HUB"))
                stations.add(WorldStation("int_tavern_bed", "Inn Bed (Rest)", cols - 4, 4, "SLEEP"))
                stations.add(WorldStation("prop_table_1", "Oak Table", cx + 4, cy, "INTERIOR_PROP", "6"))
                stations.add(WorldStation("prop_table_2", "Oak Table", cx - 5, cy + 1, "INTERIOR_PROP", "6"))
                stations.add(WorldStation("prop_barrels", "Ale Barrels", 3, 4, "INTERIOR_PROP", "15"))
                npcs.add(LivingNpc("npc_innkeeper", "Innkeeper Barnaby", "Tavern Host", (cx - 5) * TILE_SIZE, 5.4f * TILE_SIZE, (cx - 5) * TILE_SIZE, 5.4f * TILE_SIZE, chatText = "Welcome! Warm stew & soft beds!", chatTimer = 5f, spriteType = 10))
                npcs.add(LivingNpc("npc_patron", "Traveler Maeve", "Adventurer", (cx + 4) * TILE_SIZE, (cy + 1) * TILE_SIZE, (cx + 4) * TILE_SIZE, (cy + 1) * TILE_SIZE, chatText = "The Citadel Boss is fierce!", chatTimer = 4f, spriteType = 9))
            }
            WorldZoneId.INTERIOR_BLACKSMITH -> {
                stations.add(WorldStation("int_wpn_shop", "Forge Weapons", cx - 5, 4, "WEAPON_SHOP"))
                stations.add(WorldStation("int_arm_shop", "Forge Armor", cx + 5, 4, "ARMOR_SHOP"))
                stations.add(WorldStation("prop_rack_1", "Weapon Rack", 3, 4, "INTERIOR_PROP", "8"))
                stations.add(WorldStation("prop_chest_1", "Ore Chest", cols - 4, 4, "INTERIOR_PROP", "10"))
                stations.add(WorldStation("prop_barrels_2", "Supply Crates", 3, cy + 1, "INTERIOR_PROP", "15"))
                npcs.add(LivingNpc("npc_smith_orin", "Master Smith Orin", "Blacksmith", cx * TILE_SIZE, 5 * TILE_SIZE, cx * TILE_SIZE, 5 * TILE_SIZE, chatText = "Fine ore blades & bows forged here!", chatTimer = 5f, spriteType = 14))
            }
            WorldZoneId.INTERIOR_GUILD -> {
                stations.add(WorldStation("int_guild_shrine", "Arcane Altar", cx, 4, "SPIRIT"))
                stations.add(WorldStation("int_guild_market", "Guild Exchange", cx - 5, 5, "MARKET"))
                stations.add(WorldStation("prop_books_1", "Lore Shelf", 3, 3, "INTERIOR_PROP", "7"))
                stations.add(WorldStation("prop_books_2", "Lore Shelf", cols - 4, 3, "INTERIOR_PROP", "7"))
                stations.add(WorldStation("prop_alchemy", "Alchemy Bench", cx + 5, 5, "INTERIOR_PROP", "9"))
                npcs.add(LivingNpc("npc_guildmaster", "Archmage Vaelen", "Guild Master", (cx + 2) * TILE_SIZE, 6 * TILE_SIZE, (cx + 2) * TILE_SIZE, 6 * TILE_SIZE, chatText = "Study the arcane arts, hero.", chatTimer = 5f, spriteType = 12))
            }
            WorldZoneId.INTERIOR_MANOR -> {
                stations.add(WorldStation("int_manor_bed", "Master Bed (Sleep)", cols - 4, 4, "SLEEP"))
                stations.add(WorldStation("int_manor_tv", "Scrying TV (Forecast)", cx - 3, 2, "TV_FORECAST", "9"))
                stations.add(WorldStation("int_manor_wardrobe", "Hero Wardrobe (Style)", cols - 4, cy, "WARDROBE", "8"))
                stations.add(WorldStation("prop_manor_books", "Study Shelf (Lore)", 3, 3, "BOOKSHELF", "7"))
                stations.add(WorldStation("prop_manor_chest", "Hero's Chest", 3, 5, "INTERIOR_PROP", "10"))
                stations.add(WorldStation("prop_manor_table", "Dining Table", cx - 4, cy, "INTERIOR_PROP", "6"))
            }
            else -> {
                stations.add(WorldStation("int_cot_bed", "Cozy Cot (Sleep)", cols - 4, 4, "SLEEP"))
                stations.add(WorldStation("int_cot_tv", "Scrying TV (Forecast)", cx - 3, 2, "TV_FORECAST", "9"))
                stations.add(WorldStation("prop_cot_table", "Kitchen Table", cx - 4, cy, "INTERIOR_PROP", "6"))
                stations.add(WorldStation("prop_cot_books", "Elder's Books (Lore)", 3, 3, "BOOKSHELF", "7"))
                npcs.add(LivingNpc("npc_elder_inside", "Elder Aldous", "Village Elder", cx * TILE_SIZE, 5 * TILE_SIZE, cx * TILE_SIZE, 5 * TILE_SIZE, chatText = "Make yourself at home, traveler.", chatTimer = 5f, spriteType = 15))
            }
        }
        return ZoneData(zoneId, map, stations, mutableListOf(), npcs, cx, rows - 3)
    }

    fun spawnZoneMonster(id: String, tx: Int, ty: Int, zoneId: WorldZoneId): LeveledEnemy {
        val (lvlRange, types) = when (zoneId) {
            WorldZoneId.ZONE_MEADOWS -> (1..5) to listOf(0, 0, 20, 22)
            WorldZoneId.ZONE_FOREST -> (5..10) to listOf(1, 0, 21, 23)
            WorldZoneId.ZONE_GOBLINS -> (10..15) to listOf(1, 1, 2, 23)
            WorldZoneId.ZONE_CRYSTAL -> (15..22) to listOf(3, 3, 2)
            WorldZoneId.ZONE_FROST -> (22..28) to listOf(2, 2, 3)
            else -> (28..34) to listOf(2, 3, 2)
        }
        val level = Random.nextInt(lvlRange.first, lvlRange.last + 1)
        val type = types.random()
        val isAnimal = type in 20..23
        val baseHp = if (type == 22) (60 + level * 15) else (48 + level * 22 + (level * level * 0.8f).toInt())
        val atk = if (isAnimal) (3 + level) else (8 + (level * 3.1f).toInt())
        val mName = when (type) {
            20 -> "Wild Rabbit [Hunt]"
            21 -> "Forest Deer [Hunt]"
            22 -> "Meadow Cow [Hunt]"
            23 -> "Wild Boar [Hunt]"
            0 -> if (level >= 4) "Acid Slime" else "Meadow Slime"
            1 -> if (level >= 11) "Goblin Raider" else "Goblin Scout"
            2 -> if (level >= 25) "Demon Knight" else "Skeleton Warrior"
            else -> if (level >= 25) "Abyssal Wraith" else "Crystal Wraith"
        }
        return LeveledEnemy(
            id = id,
            name = mName,
            type = type,
            level = level,
            x = tx * TILE_SIZE,
            y = ty * TILE_SIZE,
            hp = baseHp,
            maxHp = baseHp,
            atk = atk,
            isHuntable = isAnimal,
            passiveName = when (type) {
                0 -> "Gelatinous Regen"
                1 -> "Pack Ambush"
                2 -> "Bone Ward"
                else -> "Arcane Phase"
            },
            skillName = when (type) {
                0 -> "Acid Splash"
                1 -> "Dagger Lunge"
                2 -> "Bone Cleave"
                else -> "Prism Beam"
            },
            def = when (type) {
                0 -> 2 + level / 3
                1 -> 3 + level / 2
                2 -> 6 + level / 2
                else -> 4 + level / 2
            },
            critChance = when (type) {
                0 -> 6
                1 -> 15
                2 -> 12
                else -> 18
            }
        )
    }
}
