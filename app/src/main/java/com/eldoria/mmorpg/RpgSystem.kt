package com.eldoria.mmorpg

import kotlin.random.Random

enum class Gender(val displayName: String) {
    MALE("Male"),
    FEMALE("Female")
}

enum class Restriction(val label: String) {
    NO_MAGIC("Cannot Cast Magic"),
    NO_HEAVY_ARMOR("Cannot Wear Heavy Armor"),
    NO_COOKING("Cannot Cook"),
    NO_MINING("Cannot Mine"),
    NO_FARMING("Cannot Farm"),
    NO_SPIRIT_SUMMON("Cannot Summon Spirits"),
    FRAGILE_BODY("Fragile Body (-35% Max HP)"),
    NO_FORGE("Cannot Forge Weapons/Armor"),
    NO_GROW("Cannot Farm/Grow Crops"),
    CONSTANT_HUNGER("Endless Hunger (2x Hunger Drain)"),
    RELIC_BOUND("Relic-Bound (Starter Gear 50% DMG; Need Relic/Market Weapon)")
}

enum class Race(
    val displayName: String,
    val baseHp: Int,
    val baseAtk: Int,
    val baseMagic: Int,
    val baseSpeed: Float,
    val affinityText: String,
    val restrictionText: String,
    val restrictions: Set<Restriction>
) {
    HUMAN(
        displayName = "Human",
        baseHp = 110,
        baseAtk = 14,
        baseMagic = 12,
        baseSpeed = 210f,
        affinityText = "Balanced & Adaptable: Can become Warrior->Knight->Royal Knight or Mage->Royal Magician->Sage.",
        restrictionText = "No extreme racial stat bonus.",
        restrictions = emptySet()
    ),
    ELF(
        displayName = "Elf",
        baseHp = 85,
        baseAtk = 10,
        baseMagic = 26,
        baseSpeed = 235f,
        affinityText = "High Arcane & Spirit Affinity: Arcanist or Sylvan Ranger paths.",
        restrictionText = "Fragile melee frame; cannot wear heavy plate armor.",
        restrictions = setOf(Restriction.NO_HEAVY_ARMOR, Restriction.FRAGILE_BODY)
    ),
    ORC(
        displayName = "Orc",
        baseHp = 165,
        baseAtk = 24,
        baseMagic = 0,
        baseSpeed = 195f,
        affinityText = "Warlord's Might: Brawler->Berserker->Warlord or Bonehunter->Ironhide->Bloodchieftain.",
        restrictionText = "Zero magic affinity: Cannot cast spells or summon spirits.",
        restrictions = setOf(Restriction.NO_MAGIC, Restriction.NO_SPIRIT_SUMMON)
    ),
    BEAST_HUMAN(
        displayName = "Beast-Human",
        baseHp = 120,
        baseAtk = 19,
        baseMagic = 6,
        baseSpeed = 255f,
        affinityText = "Feral Instinct: Prowler->Shadowclaw->Alpha Predator or Tracker->Beastcaller->Primal Sovereign.",
        restrictionText = "Wild nature: Cannot wear heavy armor or cast arcane magic.",
        restrictions = setOf(Restriction.NO_HEAVY_ARMOR, Restriction.NO_MAGIC)
    ),
    DWARF(
        displayName = "Dwarf",
        baseHp = 145,
        baseAtk = 18,
        baseMagic = 8,
        baseSpeed = 175f,
        affinityText = "Forge & Stone Master: Shieldbearer->Ironbreaker->Mountain King or Runesmith->Geomancer->Grand Forgelord.",
        restrictionText = "Slow movement speed; cannot summon spirits.",
        restrictions = setOf(Restriction.NO_SPIRIT_SUMMON)
    )
}

data class ClassPath(
    val id: String,
    val race: Race,
    val tier1Name: String,
    val tier2Name: String,
    val tier3Name: String,
    val atkBonusPerTier: Int,
    val magBonusPerTier: Int,
    val hpBonusPerTier: Int
) {
    fun titleForLevel(level: Int): String = when {
        level >= 10 -> tier3Name
        level >= 5 -> tier2Name
        else -> tier1Name
    }

    fun tierForLevel(level: Int): Int = when {
        level >= 10 -> 3
        level >= 5 -> 2
        else -> 1
    }
}

object ClassCatalog {
    val allPaths = listOf(
        // Novice starters (1 per race - unlock real classes in villages via Mastery + Master Quests!)
        ClassPath("novice_human", Race.HUMAN, "Adventurer", "Adventurer", "Adventurer", 0, 0, 0),
        ClassPath("novice_elf", Race.ELF, "Adventurer", "Adventurer", "Adventurer", 0, 0, 0),
        ClassPath("novice_orc", Race.ORC, "Adventurer", "Adventurer", "Adventurer", 0, 0, 0),
        ClassPath("novice_beast", Race.BEAST_HUMAN, "Adventurer", "Adventurer", "Adventurer", 0, 0, 0),
        ClassPath("novice_dwarf", Race.DWARF, "Adventurer", "Adventurer", "Adventurer", 0, 0, 0),
        // Human Master Classes
        ClassPath("h_war", Race.HUMAN, "Swordmaster", "Knight", "Royal Knight", atkBonusPerTier = 6, magBonusPerTier = 0, hpBonusPerTier = 25),
        ClassPath("h_arc", Race.HUMAN, "Archer", "Royal Archer", "Grand Marksman", atkBonusPerTier = 6, magBonusPerTier = 2, hpBonusPerTier = 18),
        ClassPath("h_mag", Race.HUMAN, "Mage", "Royal Magician", "Sage", atkBonusPerTier = 1, magBonusPerTier = 8, hpBonusPerTier = 10),
        // Elf Master Classes
        ClassPath("e_arc", Race.ELF, "Arcanist", "Moonweaver", "Arch-Druid", atkBonusPerTier = 1, magBonusPerTier = 10, hpBonusPerTier = 8),
        ClassPath("e_rng", Race.ELF, "Ranger", "Windblade", "Sylvan Sovereign", atkBonusPerTier = 6, magBonusPerTier = 3, hpBonusPerTier = 15),
        // Orc Master Classes
        ClassPath("o_brt", Race.ORC, "Brawler", "Berserker", "Warlord", atkBonusPerTier = 9, magBonusPerTier = 0, hpBonusPerTier = 35),
        ClassPath("o_rdr", Race.ORC, "Bonehunter", "Ironhide", "Bloodchieftain", atkBonusPerTier = 7, magBonusPerTier = 0, hpBonusPerTier = 40),
        // Beast-Human Master Classes
        ClassPath("b_prw", Race.BEAST_HUMAN, "Prowler", "Shadowclaw", "Alpha Predator", atkBonusPerTier = 8, magBonusPerTier = 0, hpBonusPerTier = 20),
        ClassPath("b_trk", Race.BEAST_HUMAN, "Tracker", "Beastcaller", "Primal Sovereign", atkBonusPerTier = 5, magBonusPerTier = 4, hpBonusPerTier = 25),
        // Dwarf Master Classes
        ClassPath("d_shd", Race.DWARF, "Shieldbearer", "Ironbreaker", "Mountain King", atkBonusPerTier = 6, magBonusPerTier = 0, hpBonusPerTier = 40),
        ClassPath("d_run", Race.DWARF, "Runesmith", "Geomancer", "Grand Forgelord", atkBonusPerTier = 4, magBonusPerTier = 6, hpBonusPerTier = 25)
    )

    fun noviceFor(race: Race): ClassPath = when (race) {
        Race.HUMAN -> allPaths.first { it.id == "novice_human" }
        Race.ELF -> allPaths.first { it.id == "novice_elf" }
        Race.ORC -> allPaths.first { it.id == "novice_orc" }
        Race.BEAST_HUMAN -> allPaths.first { it.id == "novice_beast" }
        Race.DWARF -> allPaths.first { it.id == "novice_dwarf" }
    }

    fun pathsFor(race: Race): List<ClassPath> = allPaths.filter { it.race == race && !it.id.startsWith("novice_") }

    fun heroSpriteCell(race: Race, classPath: ClassPath): Int = when (classPath.id) {
        "h_war" -> 0
        "h_arc" -> 1
        "h_mag" -> 2
        "e_rng" -> 5
        "e_arc" -> 6
        "o_brt" -> 8
        "o_rdr" -> 9
        "b_prw" -> 12
        "b_trk" -> 13
        "d_shd" -> 14
        "d_run" -> 15
        else -> when (race) {
            Race.HUMAN -> 0
            Race.ELF -> 4
            Race.ORC -> 8
            Race.BEAST_HUMAN -> 12
            Race.DWARF -> 14
        }
    }
}

enum class DebuffType(val label: String) {
    STOMACH_ACHE("Stomach Ache (-35% Speed)"),
    NAUSEA_POISON("Food Poisoning (-HP/sec)"),
    DIZZY("Dizzy (-40% ATK & MAG)"),
    MAGIC_JAM("Indigestion (Magic Locked)")
}

data class ActiveDebuff(
    val type: DebuffType,
    var remainingSec: Float
)

data class FoodItem(
    val id: String,
    val name: String,
    val hungerRestore: Int,
    val hpRestore: Int,
    val safeRaces: Set<Race>,
    val description: String
)

object FoodCatalog {
    val allFoods = listOf(
        FoodItem("honey_loaf", "Traveler's Honey Loaf", 25, 15, Race.values().toSet(), "Safe for all races."),
        FoodItem("moonberry_tart", "Elven Moonberry Tart", 35, 25, setOf(Race.ELF, Race.HUMAN), "Loved by Elves & Humans."),
        FoodItem("bloodpepper_stew", "Orcish Bloodpepper Stew", 45, 30, setOf(Race.ORC, Race.BEAST_HUMAN), "Fiery meat stew for Orcs & Beast-Humans."),
        FoodItem("ironroot_roast", "Dwarven Ironroot Roast", 40, 28, setOf(Race.DWARF, Race.HUMAN), "Hearty stone-oven meal for Dwarves & Humans."),
        FoodItem("feral_jerky", "Raw Feral Jerky", 30, 18, setOf(Race.BEAST_HUMAN, Race.ORC), "Wild raw cuts for Beast-Humans & Orcs."),
        FoodItem("prime_steak", "Roasted Prime Steak", 50, 38, Race.values().toSet(), "Cooked from hunted Prime Meat. Safe for all races."),
        FoodItem("grilled_fish", "Grilled River Fish", 42, 30, Race.values().toSet(), "Freshly caught & grilled fish. Safe for all races."),
        FoodItem("spiced_stew", "Spiced Meat Stew", 55, 42, Race.values().toSet(), "Hearty meat & herb stew. Safe for all races."),
        FoodItem("berry_pie", "Golden Berry Pie", 48, 35, Race.values().toSet(), "Sweet baked pie. Safe for all races."),
        FoodItem("smoked_jerky", "Smoked Travel Jerky", 38, 22, Race.values().toSet(), "Long-lasting smoked meat. Safe for all races.")
    )

    fun randomCookedFoodFor(race: Race): FoodItem {
        return if (Random.nextInt(100) < 65) {
            allFoods.filter { race in it.safeRaces }.random()
        } else {
            allFoods.random()
        }
    }

    fun rollRandomDebuff(): ActiveDebuff {
        val kind = DebuffType.values().random()
        val duration = Random.nextInt(8, 21).toFloat()
        return ActiveDebuff(kind, duration)
    }
}

data class RandomCurse(
    val name: String,
    val severity: String,
    val description: String,
    val restriction: Restriction
)

data class Blessing(
    val name: String,
    val rarity: String,
    val potentialText: String,
    val abilityName: String,
    val hpMult: Float,
    val atkMult: Float,
    val magicMult: Float,
    val speedMult: Float,
    val xpMult: Float = 1.0f,
    val tradeGoldMult: Float = 1.0f,
    val farmMult: Float = 1.0f,
    val mineMult: Float = 1.0f,
    val restrictions: Set<Restriction> = emptySet()
)

object BlessingPool {
    private val blessings = listOf(
        // Mythic (3%): Highest power, rolls Severe Curse
        Blessing("Astral Prodigy", "Mythic", "+60% Magic Power & 1.5x XP", "Arcane Nova", 0.85f, 0.9f, 1.6f, 1.08f, xpMult = 1.5f),
        Blessing("Delicate Genius", "Mythic", "+50% ATK & +50% Magic Power", "Glass Burst", 0.75f, 1.5f, 1.5f, 1.15f),
        // Epic (12%): High gameplay multipliers, rolls Major Curse
        Blessing("Scholar's Crown", "Epic", "2x XP from all Monsters & Shrines", "Wisdom Surge", 1.0f, 1.05f, 1.15f, 1.0f, xpMult = 2.0f),
        Blessing("Merchant Prince", "Epic", "2x Gold from Town Market Trades", "Golden Ledger", 1.0f, 1.0f, 1.0f, 1.05f, tradeGoldMult = 2.0f),
        Blessing("Titan's Oath", "Epic", "+45% Max HP & +25% Melee ATK", "Earthsplitter", 1.45f, 1.25f, 0.6f, 0.94f),
        Blessing("Bloodlust Fang", "Epic", "+35% ATK & +18% Move Speed", "Feral Dash", 1.0f, 1.35f, 0.5f, 1.18f),
        // Rare (30%): Focused trade/craft boosts, rolls Moderate Curse
        Blessing("Verdant Touch", "Rare", "2x Crops & Fabrics when Farming", "Nature's Gift", 1.05f, 1.0f, 1.1f, 1.0f, farmMult = 2.0f),
        Blessing("Deepvein Prospector", "Rare", "2x Ore Yield when Mining", "Ore Sense", 1.15f, 1.1f, 0.9f, 0.96f, mineMult = 2.0f),
        Blessing("Food Bringer", "Rare", "Food restores 2x HP & Hunger", "Feast Aura", 1.05f, 0.95f, 1.0f, 1.05f),
        // Common (55%): Balanced starter edge, rolls Mild Curse
        Blessing("Swift Stride", "Common", "+12% Move Speed & +10% ATK", "Wind Step", 1.0f, 1.10f, 1.0f, 1.12f),
        Blessing("Iron Stomach", "Common", "+15% Max HP & Steady Stamina", "Vitality", 1.15f, 1.0f, 1.0f, 1.0f)
    )

    private val mildCurses = listOf(
        RandomCurse("Endless Hunger", "Mild", "Hunger drains 2x faster", Restriction.CONSTANT_HUNGER),
        RandomCurse("Clumsy Harvester", "Mild", "Cannot Farm or Grow Crops", Restriction.NO_GROW),
        RandomCurse("Rusty Pick", "Mild", "Cannot Mine Ore Nodes", Restriction.NO_MINING)
    )

    private val moderateCurses = listOf(
        RandomCurse("Shattered Anvil", "Moderate", "Cannot Forge Gear — Must Buy or Find Relic Weapons", Restriction.NO_FORGE),
        RandomCurse("Sealed Mana", "Moderate", "Cannot Cast Magic Spells", Restriction.NO_MAGIC),
        RandomCurse("Iron Allergy", "Moderate", "Cannot Wear Heavy Armor", Restriction.NO_HEAVY_ARMOR)
    )

    private val severeCurses = listOf(
        RandomCurse("Relic-Bound Seal", "Severe", "Starter/Basic Weapons deal 50% DMG — Need Relic/Market Weapon!", Restriction.RELIC_BOUND),
        RandomCurse("Anvil Banishment", "Severe", "Cannot Forge Weapons/Armor — Must Hunt Area Relics!", Restriction.NO_FORGE),
        RandomCurse("Glass Vessel", "Severe", "Fragile Body (-35% Max HP) — Stay Ranged or Geared!", Restriction.FRAGILE_BODY)
    )

    fun findBlessing(name: String): Blessing? = blessings.firstOrNull { it.name == name }
    fun findCurse(name: String): RandomCurse? = (mildCurses + moderateCurses + severeCurses).firstOrNull { it.name == name }

    fun rollOneBlessingAndCurse(): Pair<Blessing, RandomCurse> {
        val roll = Random.nextInt(100)
        // Higher blessings have lower probability: Mythic 3%, Epic 12%, Rare 30%, Common 55%
        val targetRarity = when {
            roll < 3 -> "Mythic"
            roll < 15 -> "Epic"
            roll < 45 -> "Rare"
            else -> "Common"
        }
        val pool = blessings.filter { it.rarity == targetRarity }
        val chosen = if (pool.isNotEmpty()) pool.random() else blessings.random()
        // Higher blessings roll higher debuffs!
        val curse = when (chosen.rarity) {
            "Mythic" -> severeCurses.random()
            "Epic" -> (severeCurses + moderateCurses).random()
            "Rare" -> moderateCurses.random()
            else -> mildCurses.random()
        }
        return chosen.copy(restrictions = setOf(curse.restriction)) to curse
    }
}

data class CharacterProfile(
    val name: String,
    val race: Race,
    val classPath: ClassPath,
    val blessing: Blessing,
    val curse: RandomCurse,
    val gender: Gender = Gender.MALE
) {
    val allRestrictions: Set<Restriction> = race.restrictions + blessing.restrictions

    val maxHp: Int = run {
        val raw = (race.baseHp * blessing.hpMult).toInt()
        if (Restriction.FRAGILE_BODY in allRestrictions && !race.restrictions.contains(Restriction.FRAGILE_BODY)) {
            (raw * 0.8f).toInt().coerceAtLeast(45)
        } else {
            raw.coerceAtLeast(45)
        }
    }

    val attackPower: Int = (race.baseAtk * blessing.atkMult).toInt().coerceAtLeast(5)

    val magicPower: Int = if (Restriction.NO_MAGIC in allRestrictions) {
        0
    } else {
        (race.baseMagic * blessing.magicMult).toInt()
    }

    val moveSpeed: Float = race.baseSpeed * blessing.speedMult

    fun hasRestriction(r: Restriction): Boolean = r in allRestrictions
}


enum class SkillEffectType {
    AOE_MELEE,
    MAGIC_BOLT,
    HEAL_SHIELD,
    FURY_BUFF,
    DASH_STRIKE
}

data class SkillDef(
    val id: String,
    val name: String,
    val shortLabel: String,
    val effectType: SkillEffectType,
    val powerMult: Float,
    val cooldownSec: Float,
    val isMagical: Boolean,
    val description: String,
    val minLevel: Int = 1,
    val iconCell: Int = 0,
    val vfxRow: Int = 0,
    val sfxName: String = "SKILL_AOE",
    val treeTier: Int = 1,
    val treeCost: Int = 1,
    val isRacial: Boolean = false
)

data class RacePassive(
    val name: String,
    val description: String
)

data class ClassMasterTrial(
    val id: String,
    val masterName: String,
    val masterTitle: String,
    val masterSpriteCell: Int,
    val targetRace: Race,
    val unlockClassId: String,
    val requiredMastery: MasteryType,
    val requiredMasteryLv: Int,
    val requiredKills: Int,
    val questTitle: String,
    val questPrompt: String
)

object ClassMasterCatalog {
    val trials = listOf(
        // Human Town (Oakhaven): Swordmaster, Bowmaster, Archmage
        ClassMasterTrial("m_h_war", "Swordmaster Gareth", "Swordsmanship Master", 0, Race.HUMAN, "h_war", MasteryType.MELEE, 2, 5, "Way of the Blade", "Train Melee Mastery Lv.2 & slay 5 monsters to earn Swordmaster!"),
        ClassMasterTrial("m_h_arc", "Bowmaster Sylvia", "Archery Master", 1, Race.HUMAN, "h_arc", MasteryType.RANGED, 2, 5, "Eagle-Eye Trial", "Train Ranged Mastery Lv.2 & slay 5 monsters to earn Royal Archer!"),
        ClassMasterTrial("m_h_mag", "Archmage Ignis", "Arcane Master", 2, Race.HUMAN, "h_mag", MasteryType.MAGIC, 2, 5, "Spark of the Arcane", "Train Magic Mastery Lv.2 & slay 5 monsters to earn Arcane Magus!"),
        // Elf Town (Silverleaf): Windblade Ranger, Astral Arcanist
        ClassMasterTrial("m_e_rng", "Master Thalor", "Windblade Master", 4, Race.ELF, "e_rng", MasteryType.RANGED, 2, 5, "Gale Dance Trial", "Train Ranged Mastery Lv.2 & slay 5 monsters to earn Windblade Ranger!"),
        ClassMasterTrial("m_e_arc", "Astral Sage Elyra", "Lunar Magic Master", 5, Race.ELF, "e_arc", MasteryType.MAGIC, 2, 5, "Moonweaver Trial", "Train Magic Mastery Lv.2 & slay 5 monsters to earn Astral Arcanist!"),
        // Orc Town (Grimfort): Berserker, Bonehunter Raider
        ClassMasterTrial("m_o_brt", "Warlord Krag", "Berserker Master", 6, Race.ORC, "o_brt", MasteryType.MELEE, 2, 5, "Bloodhorn Trial", "Train Melee Mastery Lv.2 & slay 5 monsters to earn Berserker!"),
        ClassMasterTrial("m_o_rdr", "Captain Vex", "Raider Master", 7, Race.ORC, "o_rdr", MasteryType.RANGED, 2, 5, "Ironhide Trial", "Train Ranged Mastery Lv.2 & slay 5 monsters to earn Bonehunter Raider!"),
        // Beast-Human Town (Wildfang): Shadowclaw Prowler, Moonhowl Tracker
        ClassMasterTrial("m_b_prw", "Alpha Fenris", "Shadowclaw Master", 8, Race.BEAST_HUMAN, "b_prw", MasteryType.MELEE, 2, 5, "Nightfang Trial", "Train Melee Mastery Lv.2 & slay 5 monsters to earn Shadowclaw Prowler!"),
        ClassMasterTrial("m_b_trk", "Huntress Nyla", "Beastcaller Master", 9, Race.BEAST_HUMAN, "b_trk", MasteryType.RANGED, 2, 5, "Moonhowl Trial", "Train Ranged Mastery Lv.2 & slay 5 monsters to earn Beastcaller Tracker!"),
        // Dwarf Town (Ironhold): Shieldbearer, Runesmith
        ClassMasterTrial("m_d_shd", "Thane Borin", "Shieldbreaker Master", 10, Race.DWARF, "d_shd", MasteryType.MELEE, 2, 5, "Stonewall Trial", "Train Melee Mastery Lv.2 & slay 5 monsters to earn Ironbreaker!"),
        ClassMasterTrial("m_d_run", "Runelord Durin", "Runeforge Master", 11, Race.DWARF, "d_run", MasteryType.MAGIC, 2, 5, "Molten Rune Trial", "Train Magic Mastery Lv.2 & slay 5 monsters to earn Runesmith!")
    )

    fun mastersForRace(race: Race): List<ClassMasterTrial> = trials.filter { it.targetRace == race }
}

object SkillCatalog {

    fun masteryFor(race: Race): String = when (race) {
        Race.HUMAN -> "Royal Agronomist: Grows 3x Golden Crops & extra Fabrics when farming"
        Race.ELF -> "Grand Alchemist: Brews Elven Moon-Elixirs (+85 HP & cures all debuffs)"
        Race.ORC -> "Bloodstone Miner: Only race able to mine Bloodstone Ore (+5 ATK infuse or 45G)"
        Race.BEAST_HUMAN -> "Master Skinner: +2 Leather/Silk & +50% Gold from monster hunts"
        Race.DWARF -> "Master Forger: +35% Masterwork Weapon/Armor stats when crafting"
    }

    fun passiveFor(race: Race): RacePassive = when (race) {
        Race.HUMAN -> RacePassive("Versatile Spirit", "+15% XP from all kills & quests")
        Race.ELF -> RacePassive("Arcane Flow", "+25% Magic Power & 20% faster skill cooldowns")
        Race.ORC -> RacePassive("Unbreakable Fury", "+25% Melee ATK when HP is below 50%")
        Race.BEAST_HUMAN -> RacePassive("Nimble Reflexes", "15% chance to Dodge enemy hits & +10% Speed")
        Race.DWARF -> RacePassive("Stonekin", "-3 flat damage taken & 2x Mining ore")
    }

    fun raceActiveSkill(race: Race): SkillDef = racialSkillTree(race).first()

    // 10 Unique Racial Skill Tree Skills per Race (50 total!)
    fun racialSkillTree(race: Race): List<SkillDef> = when (race) {
        Race.HUMAN -> listOf(
            SkillDef("rh_1", "Rallying Banner", "RALLY", SkillEffectType.FURY_BUFF, 1.35f, 11f, false, "+35% ATK & heals 20 HP", 1, 12, 0, "SKILL_FURY", 1, 1, true),
            SkillDef("rh_2", "Vanguard Dash", "DASH", SkillEffectType.DASH_STRIKE, 1.45f, 5.5f, false, "Swift human lunge strike", 1, 0, 0, "SKILL_SWORD", 1, 1, true),
            SkillDef("rh_3", "Squire's Guard", "GUARD", SkillEffectType.HEAL_SHIELD, 1.25f, 8.5f, false, "Heal & bash nearby foes", 2, 1, 0, "SKILL_HEAL", 2, 1, true),
            SkillDef("rh_4", "Silver Cross", "CROSS", SkillEffectType.AOE_MELEE, 1.65f, 6.0f, false, "Twin-arc blade wave", 3, 0, 0, "SKILL_SWORD", 2, 1, true),
            SkillDef("rh_5", "Lionheart Surge", "LION", SkillEffectType.FURY_BUFF, 1.50f, 12f, false, "Inspire +40% ATK & 35 HP", 4, 1, 0, "SKILL_FURY", 3, 1, true),
            SkillDef("rh_6", "Sunburst Bolt", "SUN", SkillEffectType.MAGIC_BOLT, 1.75f, 4.5f, true, "Radiant human light bolt", 5, 4, 2, "SKILL_METEOR", 3, 1, true),
            SkillDef("rh_7", "Valor Tempest", "VALOR", SkillEffectType.AOE_MELEE, 1.95f, 7.5f, false, "Wide heroic shockwave", 6, 0, 0, "SKILL_SWORD", 4, 1, true),
            SkillDef("rh_8", "Crown's Sanctuary", "SANC", SkillEffectType.HEAL_SHIELD, 1.60f, 10f, false, "Restore HP & push enemies", 7, 1, 3, "SKILL_HEAL", 4, 1, true),
            SkillDef("rh_9", "Sovereign Charge", "SOVRN", SkillEffectType.DASH_STRIKE, 2.30f, 7.0f, false, "Unstoppable royal charge", 9, 15, 0, "SKILL_SWORD", 5, 2, true),
            SkillDef("rh_10", "Judgment of Eldoria", "JUDGE", SkillEffectType.AOE_MELEE, 2.75f, 11f, false, "Ultimate golden nova", 10, 15, 2, "SKILL_METEOR", 5, 2, true)
        )
        Race.ELF -> listOf(
            SkillDef("re_1", "Astral Nova", "NOVA", SkillEffectType.AOE_MELEE, 1.65f, 8.0f, true, "Lunar burst around you", 1, 4, 2, "SKILL_METEOR", 1, 1, true),
            SkillDef("re_2", "Leafwind Step", "LEAF", SkillEffectType.DASH_STRIKE, 1.45f, 5.0f, false, "Weightless elven dash", 1, 2, 1, "SKILL_ARROW", 1, 1, true),
            SkillDef("re_3", "Silver Arrow", "SILVR", SkillEffectType.MAGIC_BOLT, 1.60f, 3.8f, false, "Piercing moonlit arrow", 2, 2, 1, "SKILL_ARROW", 2, 1, true),
            SkillDef("re_4", "Dewdrop Mend", "DEW", SkillEffectType.HEAL_SHIELD, 1.35f, 8.5f, true, "Forest spirit healing", 3, 12, 1, "SKILL_HEAL", 2, 1, true),
            SkillDef("re_5", "Starlight Lance", "STAR", SkillEffectType.MAGIC_BOLT, 1.85f, 4.2f, true, "High-velocity astral lance", 4, 4, 2, "SKILL_BOLT", 3, 1, true),
            SkillDef("re_6", "Gale Spiral", "GALE", SkillEffectType.AOE_MELEE, 1.85f, 6.5f, false, "Cyclone of wind blades", 5, 3, 1, "SKILL_ARROW", 3, 1, true),
            SkillDef("re_7", "Moonwell Blessing", "WELL", SkillEffectType.FURY_BUFF, 1.45f, 11f, true, "Channel +35% power & HP", 6, 13, 2, "SKILL_HEAL", 4, 1, true),
            SkillDef("re_8", "Sylvan Rain", "RAIN", SkillEffectType.AOE_MELEE, 2.15f, 7.5f, false, "Hail of emerald arrows", 7, 3, 1, "SKILL_ARROW", 4, 1, true),
            SkillDef("re_9", "Nebula Flash", "NEBLA", SkillEffectType.DASH_STRIKE, 2.25f, 6.5f, true, "Blink-strike arcane flash", 9, 5, 2, "SKILL_METEOR", 5, 2, true),
            SkillDef("re_10", "Celestial Eclipse", "ECLPS", SkillEffectType.AOE_MELEE, 2.80f, 10.5f, true, "Ultimate starfall tempest", 10, 15, 2, "SKILL_METEOR", 5, 2, true)
        )
        Race.ORC -> listOf(
            SkillDef("ro_1", "Bloodlust Roar", "ROAR", SkillEffectType.AOE_MELEE, 1.70f, 7.5f, false, "Fierce shockwave shout", 1, 6, 3, "SKILL_FURY", 1, 1, true),
            SkillDef("ro_2", "Brute Tackle", "TAKLE", SkillEffectType.DASH_STRIKE, 1.55f, 5.5f, false, "Heavy shoulder ram", 1, 7, 3, "SKILL_SWORD", 1, 1, true),
            SkillDef("ro_3", "Skull Toss", "TOSS", SkillEffectType.MAGIC_BOLT, 1.50f, 4.0f, false, "Hurl jagged war-hatchet", 2, 6, 3, "SKILL_SWORD", 2, 1, true),
            SkillDef("ro_4", "War Drum Rage", "DRUM", SkillEffectType.FURY_BUFF, 1.45f, 11f, false, "+40% ATK & battle heal", 3, 6, 3, "SKILL_FURY", 2, 1, true),
            SkillDef("ro_5", "Sunder Earth", "SUNDR", SkillEffectType.AOE_MELEE, 1.95f, 6.5f, false, "Crack the ground beneath", 4, 7, 3, "SKILL_RUNE", 3, 1, true),
            SkillDef("ro_6", "Thick Hide", "HIDE", SkillEffectType.HEAL_SHIELD, 1.45f, 9.0f, false, "Shrug off wounds & slam", 5, 1, 3, "SKILL_HEAL", 3, 1, true),
            SkillDef("ro_7", "Gore Cleave", "GORE", SkillEffectType.AOE_MELEE, 2.15f, 7.0f, false, "Brutal twin-axe sweep", 6, 6, 3, "SKILL_SWORD", 4, 1, true),
            SkillDef("ro_8", "Juggernaut Rush", "RUSH", SkillEffectType.DASH_STRIKE, 2.25f, 6.8f, false, "Unstoppable warlord rush", 7, 7, 3, "SKILL_FURY", 4, 1, true),
            SkillDef("ro_9", "Crimson Frenzy", "FRNZY", SkillEffectType.FURY_BUFF, 1.65f, 12f, false, "Peak berserk bloodlust", 9, 15, 3, "SKILL_FURY", 5, 2, true),
            SkillDef("ro_10", "Cataclysm Stomp", "STOMP", SkillEffectType.AOE_MELEE, 2.85f, 10.5f, false, "Ultimate earth-shatter", 10, 15, 3, "SKILL_RUNE", 5, 2, true)
        )
        Race.BEAST_HUMAN -> listOf(
            SkillDef("rb_1", "Predator Pounce", "POUNC", SkillEffectType.DASH_STRIKE, 1.65f, 5.5f, false, "Leap forward & slash", 1, 9, 0, "SKILL_BEAST", 1, 1, true),
            SkillDef("rb_2", "Razor Claw", "CLAW", SkillEffectType.AOE_MELEE, 1.55f, 5.0f, false, "360-degree feral swipe", 1, 8, 0, "SKILL_BEAST", 1, 1, true),
            SkillDef("rb_3", "Spine Needle", "SPINE", SkillEffectType.MAGIC_BOLT, 1.55f, 3.8f, false, "Rapid thrown fang-dart", 2, 2, 1, "SKILL_ARROW", 2, 1, true),
            SkillDef("rb_4", "Hunter's Instinct", "INST", SkillEffectType.FURY_BUFF, 1.40f, 10f, false, "+35% ATK & agile heal", 3, 9, 0, "SKILL_BEAST", 2, 1, true),
            SkillDef("rb_5", "Shadow Ambush", "AMBSH", SkillEffectType.DASH_STRIKE, 1.90f, 6.0f, false, "Blink behind & shred", 4, 8, 0, "SKILL_BEAST", 3, 1, true),
            SkillDef("rb_6", "Wild Mend", "MEND", SkillEffectType.HEAL_SHIELD, 1.45f, 8.5f, false, "Regenerate & claw burst", 5, 12, 1, "SKILL_HEAL", 3, 1, true),
            SkillDef("rb_7", "Pack Cyclone", "CYCLN", SkillEffectType.AOE_MELEE, 2.10f, 7.0f, false, "Whirling claw tornado", 6, 8, 0, "SKILL_BEAST", 4, 1, true),
            SkillDef("rb_8", "Moonfang Volley", "FANGS", SkillEffectType.MAGIC_BOLT, 2.15f, 4.5f, false, "Twin lunar fang bolts", 7, 9, 2, "SKILL_ARROW", 4, 1, true),
            SkillDef("rb_9", "Bloodmoon Dash", "BLDMN", SkillEffectType.DASH_STRIKE, 2.45f, 6.5f, false, "Phantom alpha strike", 9, 15, 0, "SKILL_BEAST", 5, 2, true),
            SkillDef("rb_10", "Apex Frenzy", "APEX", SkillEffectType.AOE_MELEE, 2.80f, 10f, false, "Ultimate predator storm", 10, 15, 3, "SKILL_BEAST", 5, 2, true)
        )
        Race.DWARF -> listOf(
            SkillDef("rd_1", "Iron Bastion", "BASTN", SkillEffectType.HEAL_SHIELD, 1.45f, 9.5f, false, "Heal 35 HP & shield slam", 1, 1, 3, "SKILL_HEAL", 1, 1, true),
            SkillDef("rd_2", "Anvil Smash", "ANVIL", SkillEffectType.AOE_MELEE, 1.65f, 5.5f, false, "Heavy hammer shockwave", 1, 10, 3, "SKILL_RUNE", 1, 1, true),
            SkillDef("rd_3", "Spark Hammer", "SPARK", SkillEffectType.MAGIC_BOLT, 1.60f, 4.0f, true, "Thrown lightning rune", 2, 10, 3, "SKILL_RUNE", 2, 1, true),
            SkillDef("rd_4", "Forge Stance", "FORGE", SkillEffectType.FURY_BUFF, 1.40f, 11f, false, "+35% ATK & armor mend", 3, 11, 3, "SKILL_FURY", 2, 1, true),
            SkillDef("rd_5", "Magma Ring", "MAGMA", SkillEffectType.AOE_MELEE, 1.95f, 7.0f, true, "Molten runic ring burst", 4, 11, 3, "SKILL_RUNE", 3, 1, true),
            SkillDef("rd_6", "Battering Ram", "RAM", SkillEffectType.DASH_STRIKE, 1.90f, 6.5f, false, "Shield-first bull charge", 5, 1, 0, "SKILL_SWORD", 3, 1, true),
            SkillDef("rd_7", "Thunderstrike", "THNDR", SkillEffectType.AOE_MELEE, 2.20f, 7.5f, true, "Storm-forged hammer slam", 6, 10, 2, "SKILL_RUNE", 4, 1, true),
            SkillDef("rd_8", "Mountain Vow", "VOW", SkillEffectType.HEAL_SHIELD, 1.75f, 10f, false, "Massive stone heal & slam", 7, 1, 3, "SKILL_HEAL", 4, 1, true),
            SkillDef("rd_9", "Volcanic Surge", "VOLCN", SkillEffectType.AOE_MELEE, 2.50f, 8.5f, true, "Erupting lava shockwave", 9, 11, 3, "SKILL_RUNE", 5, 2, true),
            SkillDef("rd_10", "Worldforge Titan", "WORLD", SkillEffectType.AOE_MELEE, 2.85f, 11f, false, "Ultimate dwarven cataclysm", 10, 15, 3, "SKILL_RUNE", 5, 2, true)
        )
    }

    // 5 Unique Skills for EVERY unlockable class (empty for Novice!)
    fun classSkillsFor(classPath: ClassPath): List<SkillDef> = when (classPath.id) {
        "h_war" -> listOf(
            SkillDef("hw_1", "Whirlwind Slash", "SPIN", SkillEffectType.AOE_MELEE, 1.55f, 5f, false, "Spinning sword arc around you", 1, 0, 0, "SKILL_SWORD"),
            SkillDef("hw_2", "Royal Aegis", "AEGIS", SkillEffectType.HEAL_SHIELD, 1.35f, 8.5f, false, "Restore HP & shield bash", 2, 1, 0, "SKILL_HEAL"),
            SkillDef("hw_3", "Crescent Wave", "WAVE", SkillEffectType.MAGIC_BOLT, 1.65f, 4.2f, false, "Launch golden blade wave", 3, 0, 0, "SKILL_SWORD"),
            SkillDef("hw_4", "Crownbreaker", "CROWN", SkillEffectType.DASH_STRIKE, 2.15f, 6.5f, false, "Knight charge slam", 5, 1, 0, "SKILL_SWORD"),
            SkillDef("hw_5", "Excalibur Nova", "EXCAL", SkillEffectType.AOE_MELEE, 2.65f, 9.5f, false, "Master swordstorm burst", 7, 15, 0, "SKILL_SWORD")
        )
        "h_arc" -> listOf(
            SkillDef("ha_1", "Piercing Arrow", "PIERC", SkillEffectType.MAGIC_BOLT, 1.65f, 3.6f, false, "High-velocity armor arrow", 1, 2, 1, "SKILL_ARROW"),
            SkillDef("ha_2", "Arrow Rain", "RAIN", SkillEffectType.AOE_MELEE, 1.80f, 6.5f, false, "Volley of arrows around you", 2, 3, 1, "SKILL_ARROW"),
            SkillDef("ha_3", "Wind Evasion", "EVADE", SkillEffectType.DASH_STRIKE, 1.55f, 5.5f, false, "Acrobatic dash & shot", 3, 2, 1, "SKILL_ARROW"),
            SkillDef("ha_4", "Hawk's Focus", "FOCUS", SkillEffectType.FURY_BUFF, 1.45f, 10f, false, "+35% ATK & keen aim", 5, 12, 1, "SKILL_FURY"),
            SkillDef("ha_5", "Starfall Volley", "STRFL", SkillEffectType.AOE_MELEE, 2.55f, 9.0f, false, "Grand Marksman arrow storm", 7, 3, 1, "SKILL_ARROW")
        )
        "h_mag" -> listOf(
            SkillDef("hm_1", "Arcane Lance", "LANCE", SkillEffectType.MAGIC_BOLT, 1.75f, 3.6f, true, "Piercing sapphire bolt", 1, 4, 2, "SKILL_BOLT"),
            SkillDef("hm_2", "Sage Meteor", "METOR", SkillEffectType.AOE_MELEE, 2.05f, 7.5f, true, "Heavy meteor blast", 2, 5, 2, "SKILL_METEOR"),
            SkillDef("hm_3", "Mana Barrier", "BARIR", SkillEffectType.HEAL_SHIELD, 1.45f, 9.0f, true, "Arcane heal & shockwave", 3, 13, 2, "SKILL_HEAL"),
            SkillDef("hm_4", "Blink Surge", "BLINK", SkillEffectType.DASH_STRIKE, 1.95f, 6.5f, true, "Teleport dash & arcane pop", 5, 4, 2, "SKILL_METEOR"),
            SkillDef("hm_5", "Starfall Nova", "STAR", SkillEffectType.AOE_MELEE, 2.70f, 10f, true, "Royal Arcane cataclysm", 7, 15, 2, "SKILL_METEOR")
        )
        "e_arc" -> listOf(
            SkillDef("ea_1", "Moonbeam", "BEAM", SkillEffectType.MAGIC_BOLT, 1.80f, 3.6f, true, "Lunar projectile", 1, 4, 2, "SKILL_BOLT"),
            SkillDef("ea_2", "Sylvan Mend", "MEND", SkillEffectType.HEAL_SHIELD, 1.55f, 8.0f, true, "Nature heal + burst", 2, 12, 1, "SKILL_HEAL"),
            SkillDef("ea_3", "Astral Ring", "RING", SkillEffectType.AOE_MELEE, 1.95f, 6.5f, true, "Orbiting starlight burst", 3, 5, 2, "SKILL_METEOR"),
            SkillDef("ea_4", "Lunar Grace", "GRACE", SkillEffectType.FURY_BUFF, 1.45f, 10f, true, "+35% Power & serenity", 5, 13, 2, "SKILL_HEAL"),
            SkillDef("ea_5", "Eclipse Storm", "ECLPS", SkillEffectType.AOE_MELEE, 2.65f, 9.5f, true, "Moonweaver astral storm", 7, 15, 2, "SKILL_METEOR")
        )
        "e_rng" -> listOf(
            SkillDef("er_1", "Gale Volley", "VOLY", SkillEffectType.MAGIC_BOLT, 1.65f, 3.8f, false, "High-speed wind arrow", 1, 2, 1, "SKILL_ARROW"),
            SkillDef("er_2", "Windstep", "STEP", SkillEffectType.DASH_STRIKE, 1.60f, 5.5f, false, "Swift windblade dash", 2, 0, 1, "SKILL_ARROW"),
            SkillDef("er_3", "Zephyr Spin", "ZEPHR", SkillEffectType.AOE_MELEE, 1.85f, 6.0f, false, "Emerald blade whirlwind", 3, 3, 1, "SKILL_SWORD"),
            SkillDef("er_4", "Forest Song", "SONG", SkillEffectType.HEAL_SHIELD, 1.40f, 9.0f, false, "Nature heal + wind burst", 5, 12, 1, "SKILL_HEAL"),
            SkillDef("er_5", "Sylvan Barrage", "BARAG", SkillEffectType.AOE_MELEE, 2.50f, 8.5f, false, "Windblade arrow storm", 7, 3, 1, "SKILL_ARROW")
        )
        "o_brt" -> listOf(
            SkillDef("ob_1", "Skull Cleave", "CLEAV", SkillEffectType.AOE_MELEE, 1.85f, 5.2f, false, "Crushing melee cleave", 1, 6, 3, "SKILL_SWORD"),
            SkillDef("ob_2", "Berserk Fury", "FURY", SkillEffectType.FURY_BUFF, 1.45f, 9.5f, false, "+40% ATK burst", 2, 6, 3, "SKILL_FURY"),
            SkillDef("ob_3", "Bull Charge", "BULL", SkillEffectType.DASH_STRIKE, 2.00f, 6.5f, false, "Furious forward slam", 3, 7, 3, "SKILL_SWORD"),
            SkillDef("ob_4", "Iron Jaw", "JAW", SkillEffectType.HEAL_SHIELD, 1.50f, 9.0f, false, "Battle roar heal & hit", 5, 1, 3, "SKILL_HEAL"),
            SkillDef("ob_5", "Warlord Quake", "QUAKE", SkillEffectType.AOE_MELEE, 2.65f, 9.0f, false, "Berserker ground shatter", 7, 7, 3, "SKILL_RUNE")
        )
        "o_rdr" -> listOf(
            SkillDef("or_1", "Bone Toss", "TOSS", SkillEffectType.MAGIC_BOLT, 1.55f, 4.0f, false, "Heavy thrown bone-axe", 1, 6, 3, "SKILL_SWORD"),
            SkillDef("or_2", "Ironhide", "HIDE", SkillEffectType.HEAL_SHIELD, 1.40f, 8.5f, false, "Recover HP in battle", 2, 1, 3, "SKILL_HEAL"),
            SkillDef("or_3", "Bloodcharge", "CHARG", SkillEffectType.DASH_STRIKE, 2.15f, 6.5f, false, "Ironhide bullrush", 3, 7, 3, "SKILL_FURY"),
            SkillDef("or_4", "Spike Volley", "SPIKE", SkillEffectType.AOE_MELEE, 1.95f, 7.0f, false, "Shrapnel ring blast", 5, 6, 3, "SKILL_RUNE"),
            SkillDef("or_5", "Chieftain Doom", "DOOM", SkillEffectType.AOE_MELEE, 2.60f, 9.5f, false, "Bloodchieftain slam", 7, 15, 3, "SKILL_RUNE")
        )
        "b_prw" -> listOf(
            SkillDef("bp_1", "Shadowclaw", "CLAW", SkillEffectType.DASH_STRIKE, 1.70f, 4.5f, false, "Lunge & shred target", 1, 8, 0, "SKILL_BEAST"),
            SkillDef("bp_2", "Feral Howl", "HOWL", SkillEffectType.FURY_BUFF, 1.40f, 9.0f, false, "Boosts ferocity & speed", 2, 9, 0, "SKILL_BEAST"),
            SkillDef("bp_3", "Night Fang", "FANG", SkillEffectType.MAGIC_BOLT, 1.65f, 4.0f, false, "Shadow fang projectile", 3, 8, 2, "SKILL_BEAST"),
            SkillDef("bp_4", "Predator Mend", "MEND", SkillEffectType.HEAL_SHIELD, 1.45f, 8.5f, false, "Lifesteal claw burst", 5, 9, 0, "SKILL_HEAL"),
            SkillDef("bp_5", "Alpha Rend", "REND", SkillEffectType.AOE_MELEE, 2.55f, 8.0f, false, "Shadowclaw frenzy", 7, 15, 0, "SKILL_BEAST")
        )
        "b_trk" -> listOf(
            SkillDef("bt_1", "Thorn Dart", "DART", SkillEffectType.MAGIC_BOLT, 1.60f, 3.8f, false, "Ranged hunter dart", 1, 2, 1, "SKILL_ARROW"),
            SkillDef("bt_2", "Pack Strike", "PACK", SkillEffectType.AOE_MELEE, 1.75f, 6.2f, false, "Area claw sweep", 2, 8, 0, "SKILL_BEAST"),
            SkillDef("bt_3", "Primal Fang", "PRMAL", SkillEffectType.DASH_STRIKE, 2.10f, 6.8f, false, "Beastcaller pounce", 3, 9, 0, "SKILL_BEAST"),
            SkillDef("bt_4", "Wild Spirit", "SPRT", SkillEffectType.FURY_BUFF, 1.45f, 9.5f, false, "Pack fury +35% ATK", 5, 12, 1, "SKILL_FURY"),
            SkillDef("bt_5", "Sovereign Hunt", "HUNT", SkillEffectType.AOE_MELEE, 2.55f, 9.0f, false, "Primal apex barrage", 7, 15, 1, "SKILL_ARROW")
        )
        "d_shd" -> listOf(
            SkillDef("ds_1", "Earth Slam", "SLAM", SkillEffectType.AOE_MELEE, 1.70f, 5.2f, false, "Shockwave around you", 1, 10, 3, "SKILL_RUNE"),
            SkillDef("ds_2", "Mountain Guard", "GUARD", SkillEffectType.HEAL_SHIELD, 1.55f, 8.5f, false, "Fortify & heal 35 HP", 2, 1, 3, "SKILL_HEAL"),
            SkillDef("ds_3", "Shield Rush", "SHILD", SkillEffectType.DASH_STRIKE, 2.00f, 6.5f, false, "Armored shield charge", 3, 1, 0, "SKILL_SWORD"),
            SkillDef("ds_4", "Dwarven Roar", "ROAR", SkillEffectType.FURY_BUFF, 1.45f, 10f, false, "Ironclad +35% ATK", 5, 10, 3, "SKILL_FURY"),
            SkillDef("ds_5", "Titan Hammer", "TITAN", SkillEffectType.AOE_MELEE, 2.60f, 9.0f, false, "Ironbreaker shockwave", 7, 15, 3, "SKILL_RUNE")
        )
        "d_run" -> listOf(
            SkillDef("dr_1", "Rune Hammer", "RUNE", SkillEffectType.MAGIC_BOLT, 1.65f, 4.0f, true, "Runic projectile", 1, 10, 3, "SKILL_RUNE"),
            SkillDef("dr_2", "Magma Surge", "MAGMA", SkillEffectType.AOE_MELEE, 1.90f, 7.0f, true, "Molten ground burst", 2, 11, 3, "SKILL_RUNE"),
            SkillDef("dr_3", "Anvil Ward", "WARD", SkillEffectType.HEAL_SHIELD, 1.50f, 8.5f, true, "Runic heal & blast", 3, 11, 3, "SKILL_HEAL"),
            SkillDef("dr_4", "Forge Dash", "FDASH", SkillEffectType.DASH_STRIKE, 2.05f, 6.5f, true, "Molten charge strike", 5, 10, 3, "SKILL_RUNE"),
            SkillDef("dr_5", "Forge Eruption", "ERUPT", SkillEffectType.AOE_MELEE, 2.65f, 9.5f, true, "Grand Forgelord eruption", 7, 15, 3, "SKILL_RUNE")
        )
        else -> emptyList() // Novice starts with ALL skill slots LOCKED until unlocked in world!
    }

    fun allSkillsFor(race: Race, classPath: ClassPath): List<SkillDef> =
        classSkillsFor(classPath) + racialSkillTree(race)

    fun findById(id: String): SkillDef? {
        Race.values().forEach { r ->
            racialSkillTree(r).firstOrNull { it.id == id }?.let { return it }
        }
        ClassCatalog.allPaths.forEach { cp ->
            classSkillsFor(cp).firstOrNull { it.id == id }?.let { return it }
        }
        return null
    }
}


data class HiddenTitle(
    val id: String,
    val title: String,
    val conditionText: String,
    val atkMult: Float = 1.0f,
    val magMult: Float = 1.0f,
    val hpBonus: Int = 0,
    val speedMult: Float = 1.0f,
    val harvestBonus: Int = 0
)

data class HiddenClassDef(
    val race: Race,
    val name: String,
    val bonusAtk: Int,
    val bonusMag: Int,
    val bonusHp: Int,
    val bonusSpeedPct: Int,
    val secretSkill: SkillDef
)

object HiddenCatalog {
    val titles = listOf(
        HiddenTitle("t_relic", "Relic Seeker", "Find an Area Relic Weapon", atkMult = 1.15f, magMult = 1.15f),
        HiddenTitle("t_slayer", "Giant Slayer", "Defeat any Area Boss (Lv.10/20/30)", atkMult = 1.12f, hpBonus = 45),
        HiddenTitle("t_harvester", "Master Harvester", "Gather/Mine/Farm 15+ times", harvestBonus = 1),
        HiddenTitle("t_hunter", "Bloodbound Hunter", "Slay 12+ Monsters or Gank a Rival", atkMult = 1.15f, speedMult = 1.15f),
        HiddenTitle("t_sage", "Moonlit Sage", "Commune at Crystal Cave Altar at Night", magMult = 1.25f),
        HiddenTitle("t_legend", "Awakened Legend", "Unlock a Secret Hidden Class", atkMult = 1.20f, magMult = 1.20f, hpBonus = 60)
    )

    val hiddenClasses = mapOf(
        Race.HUMAN to HiddenClassDef(
            Race.HUMAN, "Chrono Paladin", 45, 35, 120, 15,
            SkillDef("hc_human", "Time Rend", "CHRONO", SkillEffectType.AOE_MELEE, 2.8f, 7f, false, "Hidden Class: Temporal AoE cleave", 1)
        ),
        Race.ELF to HiddenClassDef(
            Race.ELF, "Astral Archon", 15, 65, 70, 18,
            SkillDef("hc_elf", "Celestial Collapse", "ARCHON", SkillEffectType.AOE_MELEE, 3.0f, 7.5f, true, "Hidden Class: Starfall arcane burst", 1)
        ),
        Race.ORC to HiddenClassDef(
            Race.ORC, "Apocalypse Behemoth", 70, 0, 200, 10,
            SkillDef("hc_orc", "Worldbreaker", "BEHEMOTH", SkillEffectType.AOE_MELEE, 3.1f, 8f, false, "Hidden Class: Earth-shattering slam", 1)
        ),
        Race.BEAST_HUMAN to HiddenClassDef(
            Race.BEAST_HUMAN, "Fenrir Eclipse", 55, 20, 110, 25,
            SkillDef("hc_beast", "Lunar Howl", "FENRIR", SkillEffectType.DASH_STRIKE, 2.9f, 6f, false, "Hidden Class: Phantom eclipse dash", 1)
        ),
        Race.DWARF to HiddenClassDef(
            Race.DWARF, "Starforge Colossus", 50, 30, 180, 10,
            SkillDef("hc_dwarf", "Starforge Anvil", "COLOSSUS", SkillEffectType.HEAL_SHIELD, 2.6f, 8f, false, "Hidden Class: Forges barrier & smashes foes", 1)
        )
    )
}


enum class MasteryType(val displayName: String) {
    WOODCUTTING("Woodcutting"),
    FARMING("Farming"),
    MINING("Mining"),
    HUNTING("Hunting"),
    COOKING("Cooking"),
    MELEE("Fighting"),
    RANGED("Shooting"),
    MAGIC("Magic"),
    CRAFTING("Crafting"),
    ALCHEMY("Potions"),
    TRADING("Trading"),
    FISHING("Fishing")
}

data class MasteryState(
    var level: Int = 1,
    var xp: Int = 0,
    val passives: MutableList<String> = mutableListOf()
) {
    fun xpNeeded(): Int = 25 + level * 15
}

object MasteryCatalog {
    private val passivePools = mapOf(
        MasteryType.WOODCUTTING to listOf("Swift Axe (+Speed)", "Double Timber", "Elderwood Sense", "Heartwood Core"),
        MasteryType.FARMING to listOf("Green Thumb (+Yield)", "Rapid Sprout", "Golden Crop", "Silk Weaver"),
        MasteryType.MINING to listOf("Deep Vein (+Ore)", "Mithril Eye", "Sparkling Pick", "Stonebreaker"),
        MasteryType.HUNTING to listOf("Clean Butcher (+Meat)", "Tracker's Eye", "Trophy Pelt", "Vital Shot"),
        MasteryType.COOKING to listOf("Master Chef (2x Dish)", "Rich Aroma (+HP)", "Feast Saver", "Spice Touch"),
        MasteryType.MELEE to listOf("Heavy Impact (+ATK)", "Blade Tempo", "Iron Grip", "Executioner"),
        MasteryType.RANGED to listOf("Eagle Eye (+DMG)", "Quick Draw", "Piercing Arrow", "Wind Fletching"),
        MasteryType.MAGIC to listOf("Arcane Surge (+MAG)", "Mana Flow (-CD)", "Spell Echo", "Astral Focus"),
        MasteryType.CRAFTING to listOf("Masterwork Edge", "Material Saver", "Artisan Polish", "Guild Stamp"),
        MasteryType.ALCHEMY to listOf("Double Brew", "Pure Essence (+HP)", "Elixir Touch", "Herbal Mastery"),
        MasteryType.TRADING to listOf("Silver Tongue (+Gold)", "Caravan Favor", "Tax Exempt", "Appraiser"),
        MasteryType.FISHING to listOf("Steady Bobber (+Bar)", "Lunar Bait", "Twin Catch", "Master Angler")
    )

    fun rollPassiveFor(type: MasteryType): String {
        return passivePools[type]?.random() ?: "Mastery Surge"
    }
}
