package com.eldoria.mmorpg

import android.app.AlertDialog
import android.content.Context
import android.widget.EditText
import android.widget.LinearLayout
import android.graphics.*
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

data class VfxAnim(
    val x: Float,
    val y: Float,
    val row: Int,
    val useEnvSheet: Boolean = false,
    val size: Float = 84f,
    var timer: Float = 0f,
    val duration: Float = 0.36f,
    val useSkillVfx: Boolean = false,
    val useMagicVfx: Boolean = false,
    val useCombatSlashVfx: Boolean = false,
    val useRaceAuraVfx: Boolean = false,
    val useGatheringVfx: Boolean = false,
    val fixedCell: Int = -1
)

data class GatherNodeState(
    var hp: Int,
    val maxHp: Int,
    var shakeTimer: Float = 0f,
    var fallTimer: Float = 0f,
    var respawnTimer: Float = 0f
)

data class FloatingText(
    var x: Float,
    var y: Float,
    val text: String,
    val color: Int,
    var life: Float = 1.4f
)

data class WorldStation(
    val id: String,
    val label: String,
    val tx: Int,
    val ty: Int,
    val kind: String,
    val townName: String? = null,
    val targetZone: WorldZoneId? = null
)

class GameView(
    context: Context,
    private var profile: CharacterProfile,
    private val introReward: Boolean = false,
    private val saveSlotIndex: Int = 0,
    private val loadedSave: FullSaveData? = null
) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private var thread: Thread? = null
    @Volatile private var running = false

    private val heroSheet: Bitmap
    private val racesHeroSheet: Bitmap
    private val enemySheet: Bitmap
    private val bossMonsterSheet: Bitmap
    private val animalsSheet: Bitmap
    private val tileset: Bitmap
    private val itemsAtlas: Bitmap
    private val extraAtlas: Bitmap
    private val emblemsAtlas: Bitmap
    private val vfxSheet: Bitmap
    private val envAnimSheet: Bitmap
    private val prisonSprite: Bitmap
    private val housingSheet: Bitmap
    private val craftingGearSheet: Bitmap
    private val tavernShopsSheet: Bitmap
    private val storyCompanionsSheet: Bitmap
    private val demonLordCastle: Bitmap
    private val darkStructuresSheet: Bitmap
    private val darkInteriorSheet: Bitmap
    private val heroesMaleSheet: Bitmap
    private val heroesFemaleSheet: Bitmap
    private val darkNpcsVarietySheet: Bitmap
    private val darkMonstersSheet: Bitmap
    private val monstersAnimSheet: Bitmap
    private val bossesAnimSheet1: Bitmap
    private val bossesAnimSheet2: Bitmap
    private val skillIconsSheet: Bitmap
    private val skillVfxSheet: Bitmap
    private val classMastersSheet: Bitmap
    private val stardewCropsSheet: Bitmap
    private val mmorpgUiSheet: Bitmap
    private val bossAurasVfxSheet: Bitmap
    private val rewardChestsSheet: Bitmap
    private val captainRescuerSheet: Bitmap
    private val magicBooksHerbsSheet: Bitmap
    private val magicSpellsVfxSheet: Bitmap
    private val combatProjectilesSheet: Bitmap
    private val combatRaceAurasSheet: Bitmap
    private val drakantosHdTilesSheet: Bitmap
    private val drakantosBuildingsSheet: Bitmap
    private val stardewGatheringSheet: Bitmap
    private val gatherStates = mutableMapOf<String, GatherNodeState>()
    private var timedActionTimer = 0f
    private var timedActionDuration = 0f
    private var timedActionLabel = ""
    private var timedActionKind = 0 // 0=None, 1=Farm, 2=Chop, 3=Mine, 4=Potion, 5=Craft
    private var timedActionTickTimer = 0f
    private var timedActionAnchorX = 0f
    private var timedActionAnchorY = 0f
    private var pendingTimedAction: (() -> Unit)? = null

    private val tileSize = WorldGenerator.TILE_SIZE
    private var mapCols = 42
    private var mapRows = 34
    private var worldMap: Array<IntArray> = Array(34) { IntArray(42) }
    private val towns: List<TownInfo>
    private val stations = mutableListOf<WorldStation>()
    private var currentZoneId: WorldZoneId = WorldZoneId.townForRace(profile.race)
    private val livingNpcs = mutableListOf<LivingNpc>()
    private var demonCastleTx = -1
    private var demonCastleTy = -1
    private val zoneBuildings = mutableListOf<BuildingStructure>()
    private val currentFarmPlots = mutableListOf<FarmPlot>()
    private val zoneFarmCache = mutableMapOf<WorldZoneId, MutableList<FarmPlot>>()
    private val cropNames = listOf("Turnip", "Golden Wheat", "Sweet Pumpkin", "Starfruit", "Moonleaf Herb", "Bloodroot", "Mana Blossom", "Sunberry")
    private var selectedSeedType = 4 // Moonleaf Herb, or cycle 0..7
    private val spellBookNames = listOf("Tome of Inferno", "Frostbite Grimoire", "Arcane Storm Codex", "Solar Dawn Scroll")
    private val spellBookCosts = listOf(0, 120, 180, 240)
    private val ownedSpellBooks = mutableSetOf(0)
    private var activeSpellBookIdx = 0
    private var worldEventSpawnTimer = 38f
    private var activeWorldEventType = -1 // 0=Starfall, 1=Caravan, 2=TreasureChest, 3=MysticRift
    private var activeWorldEventX = 0f
    private var activeWorldEventY = 0f
    private var activeWorldEventTimer = 0f
    private val cropSellGold = listOf(18, 26, 40, 68)
    private var shippedCropsValue = 0
    private var returnZoneId: WorldZoneId = WorldZoneId.TOWN_OAKHAVEN
    private var returnPlayerX = 0f
    private var returnPlayerY = 0f
    private var zoneLoadingTimer = 0f
    private var zoneLoadingTitle = ""
    private var zoneLoadingSub = ""
    private var zoneGateCooldown = 0f
    private var autoSaveTimerSec = 300f

    // Player Position & Gear
    private var playerX: Float
    private var playerY: Float
    private var playerDir = 0
    private var equippedWeapon: WeaponDef = GearCatalog.starterWeaponFor(profile.race, profile.classPath)
    private var equippedArmor: ArmorDef = GearCatalog.starterArmorFor(profile.race)
    private val ownedWeapons = mutableListOf(equippedWeapon)
    private val ownedArmors = mutableListOf(equippedArmor)

    private val materials = mutableMapOf<MaterialType, Int>().apply {
        MaterialType.values().forEach { put(it, 3) }
    }

    // RPG Level & Upgradable Attributes (STR, INT, AGI, VIT)
    private var playerXp = 0
    private var playerLevel = 1
    private var statPoints = 3 // Starter points + 3 per level-up
    private var strPoints = 0
    private var intPoints = 0
    private var agiPoints = 0
    private var vitPoints = 0

    private var playerHp = profile.maxHp + equippedArmor.hpBonus
    private var hunger = 88f
    private var energy = 100f
    private var playerMana = 70f
    private var arrows = 60
    private var manaPotions = 2
    private var walkPhase = 0f
    private var facingX = 1f
    private var attackAnimLunge = 0f
    private var sleepOverlayTimer = 0f
    private var faintTimer = 0f
    private var hasBeenLootedThisFaint = false
    private var dashGlowTimer = 0f
    private var starveTickTimer = 0f
    private var poisonTickTimer = 0f

    private var rawCrops = 2
    private var standardPotions = 1
    private var elvenElixirs = 0
    private var bloodstoneBonusAtk = 0
    private val foodBag = mutableListOf<FoodItem>().apply {
        add(FoodCatalog.allFoods[0])
        add(FoodCatalog.allFoods[1])
        add(FoodCatalog.allFoods[2])
    }
    private val activeDebuffs = mutableListOf<ActiveDebuff>()

    private var gold = 60
    private var animTimer = 0f
    private var animFrame = 0
    private var attackTimer = 0f
    private var attackCooldown = 0f
    private var magicTimer = 0f
    private var magicCooldown = 0f
    private val skillSlots: MutableList<SkillDef?> = MutableList(4) { null }
    private val unlockedSkills = mutableSetOf<String>()
    private val skillCooldowns = FloatArray(4) { 0f }
    private var skillPoints = 2
    private var skillTreeTab = 0 // 0=Racial Tree (10), 1=Class Mastery (5)
    private var activeMasterTrialId: String? = null
    private var masterTrialKills = 0
    private var randomVillageQuestTarget = 0
    private var randomVillageQuestKills = 0
    private var furyBuffTimer = 0f
    private val racePassive = SkillCatalog.passiveFor(profile.race)

    private var eventTimer = 22f
    private var activeEventBanner = "Explore 5 Race Towns & Lv.10/20/30 Bosses"
    private val enemies = mutableListOf<LeveledEnemy>()
    private val projectiles = mutableListOf<Projectile>()
    private val floatingTexts = mutableListOf<FloatingText>()
    private val activeVfx = mutableListOf<VfxAnim>()
    private var worldAnimTime = 0f
    private val soundEngine = EldoriaAudio.engine
    private var timeOfDay = 9.0f // 0..24 hours (starts 09:00 AM)
    private var weatherMode = WeatherMode.CLEAR
    private var weatherTimer = 28f
    private var lightningFlash = 0f
    private val raindrops = Array(55) { FloatArray(3) } // x, y, speed
    private var muteBtnRect = RectF()
    private var pvpBtnRect = RectF()
    private var storyBtnRect = RectF()
    private var saveBtnRect = RectF()
    private var skillsBtnRect = RectF()
    private var closeModalRect = RectF()
    private val srcRect = Rect()
    private val dstRect = RectF()
    private var crimeCount = 0
    private var jailTimerSec = 0f
    private var jailAnchorX = 0f
    private var jailAnchorY = 0f
    private var playerKills = 0
    private var lastMarketHour = 9
    private val masteries = mutableMapOf<MasteryType, MasteryState>().apply {
        MasteryType.values().forEach { put(it, MasteryState()) }
    }
    private val marketListMats = listOf(
        MaterialType.STONE, MaterialType.OAK_WOOD, MaterialType.RAW_MEAT, MaterialType.RARE_PELT,
        MaterialType.FISH_CARP, MaterialType.FISH_SALMON, MaterialType.FISH_LUNAR_KOI,
        MaterialType.IRON_ORE, MaterialType.ELDER_WOOD, MaterialType.SILK_FABRIC, MaterialType.MITHRIL_ORE
    )
    private var marketMatIdx = 2
    private var unlockedTitle: HiddenTitle? = null
    private var unlockedHiddenClass: HiddenClassDef? = null
    private var hiddenQuestStep = 0 // 0=Not started, 1=Elder Riddle, 2=Scholar(Day), 3=Hermit(Night)+Boss, 4=Unlocked!
    private var bossKills = 0
    private var gatherCount = 0
    private var townNpcCooldown = 0f
    // Stardew-style Fishing Mini-Game State
    private var fishBarPos = 0.5f       // 0 (bottom) .. 1 (top)
    private var fishBarVel = 0f
    private var fishTargetPos = 0.5f
    private var fishTargetDir = 1f
    private var fishProgress = 0.35f    // 0 .. 1
    private var isReelingHeld = false
    private var fishCastTimer = 0f
    private var pendingCatchFish = MaterialType.FISH_CARP


    // Overlays: 0=None, 1=Craft, 2=Local Market, 3=Inventory/Bag, 4=Level/Stats, 5=Towns & Bosses
    private var activeOverlay = 0
    // Main Story, 200 Sub-Quests & 300 Cutscenes
    private var currentChapter = 1
    private var storyKills = 0
    private var demonLordDefeated = false
    private val completedSubQuests = mutableSetOf<Int>()
    private var storyTab = 0 // 0=Main Story, 1=200 Sub-Quests, 2=300 Cutscenes
    private var subQuestPage = 0
    private var cutscenePage = 0
    private var moodFilter: CutsceneMood? = null
    private var activeCutscene: StoryCutscene? = null
    private var activeCutsceneLine = 0
    private var activeCutsceneTimer = 0f
    private var cutsceneLineTimer = 0f
    private var rewardBannerTimer = 0f
    private var rewardBannerTitle = ""
    private var rewardBannerSub = ""
    private var rewardBannerCell = 4
    private var activeMarketTown: TownInfo? = null
    private var customListPrice = 25
    private var marketTab = 0 // 0=Goods & Gear, 1=Furniture & Home, 2=NPC Quests
    private var npcCustomerTimer = 6.0f
    private val npcSalesLog = mutableListOf<String>()
    private val housePlots = mutableListOf<HousePlot>()
    private val unplacedFurniture = mutableListOf<FurnitureType>()
    private var activeHousePlot: HousePlot? = null
    private var smallCarcasses = 0
    private var carriedCarcass: String? = null
    private var isDirty = false
    private var dirtyClothesCount = 0
    private var cleanClothesCount = 1
    private var craftBranch = 0 // 0=Weapons, 1=Armor, 2=Tailor, 3=Tools, 4=Furniture & Torch
    private var craftToolPage = 0
    private var hoeTier = 1
    private var axeTier = 1
    private var pickaxeTier = 1
    private var rodTier = 1
    private var miniCursor = 0.1f
    private var miniDir = 1f
    private var miniSweetCenter = 0.5f
    private var miniSweetHalf = 0.15f
    private var miniGameTapped = false
    private var miniGamePerfect = false
    private var torches = 1
    private var torchLit = false
    private var equippedClothesName = "Starter Tunic"
    private var clothesHpBonus = 0
    private var clothesSpeedPct = 0
    private var marketFurnPage = 0
    private var globalNotifBanner: String? = null
    private var globalNotifTimer = 0f
    private val viewRadiusPx = 1150f
    private var craftFurnPage = 0
    private var tavernTab = 0 // 0=Tavern & Rooms, 1=Lv.20 Shops, 2=Sit/Eat/Drink/Sleep
    private var tavernOpen = false
    private var tavernPatronTimer = 16f
    private var tavernMealsStock = 2
    private var tavernAleStock = 2
    private val tavernRooms = listOf(
        TavernRoomDef(1, "Room 1: Cozy Loft", 20, 40, 3, 2, false, false),
        TavernRoomDef(2, "Room 2: Oak Suite", 45, 90, 5, 3, false, false),
        TavernRoomDef(3, "Room 3: Noble Chamber", 85, 170, 5, 4, true, false),
        TavernRoomDef(4, "Room 4: Royal Penthouse", 150, 300, 6, 4, true, false)
    )
    private val shopFurniture = mutableListOf<ShopFurnitureType>()
    private val unlockedProfShops = mutableSetOf<ProfessionShopType>()
    private var isSitting = false
    private var sitRegenTimer = 0f
    private var eatAnimTimer = 0f
    private var drinkAnimTimer = 0f

    // Movement Joystick / D-Pad
    private var joyCenterX = 165f
    private var joyCenterY = 0f
    private var joyKnobX = 165f
    private var joyKnobY = 0f
    private var joyPointerId = -1
    private var joyDx = 0f
    private var joyDy = 0f

    // Bottom-Right Action Buttons
    private var atkBtnX = 0f
    private var atkBtnY = 0f
    private var dodgeBtnX = 0f
    private var dodgeBtnY = 0f
    private var sprintBtnX = 0f
    private var sprintBtnY = 0f
    private var sprintToggled = false
    private var isSprintingNow = false
    private var moveVelX = 0f
    private var moveVelY = 0f
    private var killRushTimer = 0f
    private var shrineAuraTickTimer = 0f
    private var lockedTargetId: String? = null
    private var comboStep = 0
    private var comboWindowTimer = 0f
    private var dodgeCooldown = 0f
    private var dodgeIframesTimer = 0f
    private var ambushCritReady = false
    private var screenShakeTimer = 0f
    private var screenShakeAmp = 0f
    private val skBtnX = FloatArray(4)
    private val skBtnY = FloatArray(4)
    private val skRadius = 42f
    private var actBtnX = 0f
    private var actBtnY = 0f
    private var eatBtnX = 0f
    private var eatBtnY = 0f
    private val btnRadius = 52f

    // Top-Right Dedicated Menu Toolbar Buttons
    private val menuBtnWidth = 112f
    private val menuBtnHeight = 46f
    private val menuBtnGap = 10f
    private var statsBtnRect = RectF()
    private var bagBtnRect = RectF()
    private var craftBtnRect = RectF()
    private var townsBtnRect = RectF()

    private val tmpSrc = Rect()
    private val tmpDst = RectF()
    private val tmpArc = RectF()
    private var lowSpecMode = (GameSettings.current.graphicsQuality == 0) || (Runtime.getRuntime().maxMemory() <= 256L * 1024L * 1024L)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 22f
        typeface = Typeface.DEFAULT_BOLD
    }

    init {
        holder.addCallback(this)
        isFocusable = true

        val opts = BitmapFactory.Options().apply { inScaled = false }
        heroSheet = BitmapFactory.decodeResource(resources, R.drawable.hero_sheet, opts)
        racesHeroSheet = BitmapFactory.decodeResource(resources, R.drawable.races_heroes_sheet, opts)
        enemySheet = BitmapFactory.decodeResource(resources, R.drawable.enemies_sheet, opts)
        bossMonsterSheet = BitmapFactory.decodeResource(resources, R.drawable.bosses_monsters_sheet, opts)
        animalsSheet = BitmapFactory.decodeResource(resources, R.drawable.animals_sheet, opts)
        val tileOpts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        tileset = BitmapFactory.decodeResource(resources, R.drawable.tileset, tileOpts)
        itemsAtlas = BitmapFactory.decodeResource(resources, R.drawable.items_atlas, opts)
        extraAtlas = BitmapFactory.decodeResource(resources, R.drawable.extra_resources_atlas, opts)
        emblemsAtlas = BitmapFactory.decodeResource(resources, R.drawable.race_class_emblems, opts)
        vfxSheet = BitmapFactory.decodeResource(resources, R.drawable.vfx_sheet, opts)
        envAnimSheet = BitmapFactory.decodeResource(resources, R.drawable.env_anim_sheet, opts)
        prisonSprite = BitmapFactory.decodeResource(resources, R.drawable.prison_cell, opts)
        housingSheet = BitmapFactory.decodeResource(resources, R.drawable.housing_sheet, opts)
        craftingGearSheet = BitmapFactory.decodeResource(resources, R.drawable.crafting_gear_sheet, opts)
        tavernShopsSheet = BitmapFactory.decodeResource(resources, R.drawable.tavern_shops_sheet, opts)
        storyCompanionsSheet = BitmapFactory.decodeResource(resources, R.drawable.story_companions_sheet, opts)
        demonLordCastle = BitmapFactory.decodeResource(resources, R.drawable.demon_lord_castle, opts)
        darkStructuresSheet = BitmapFactory.decodeResource(resources, R.drawable.dark_structures_sheet, opts)
        darkInteriorSheet = BitmapFactory.decodeResource(resources, R.drawable.dark_interior_tileset, opts)
        heroesMaleSheet = BitmapFactory.decodeResource(resources, R.drawable.heroes_male_sheet, opts)
        heroesFemaleSheet = BitmapFactory.decodeResource(resources, R.drawable.heroes_female_sheet, opts)
        darkNpcsVarietySheet = BitmapFactory.decodeResource(resources, R.drawable.dark_npcs_variety_sheet, opts)
        darkMonstersSheet = BitmapFactory.decodeResource(resources, R.drawable.dark_monsters_sheet, opts)
        monstersAnimSheet = BitmapFactory.decodeResource(resources, R.drawable.monsters_anim_sheet, opts)
        bossesAnimSheet1 = BitmapFactory.decodeResource(resources, R.drawable.bosses_anim_sheet_1, opts)
        bossesAnimSheet2 = BitmapFactory.decodeResource(resources, R.drawable.bosses_anim_sheet_2, opts)
        skillIconsSheet = BitmapFactory.decodeResource(resources, R.drawable.skill_icons_sheet, opts)
        skillVfxSheet = BitmapFactory.decodeResource(resources, R.drawable.skill_vfx_sheet, opts)
        classMastersSheet = BitmapFactory.decodeResource(resources, R.drawable.class_masters_sheet, opts)
        stardewCropsSheet = BitmapFactory.decodeResource(resources, R.drawable.stardew_crops_sheet, opts)
        mmorpgUiSheet = BitmapFactory.decodeResource(resources, R.drawable.mmorpg_ui_ornaments, opts)
        bossAurasVfxSheet = BitmapFactory.decodeResource(resources, R.drawable.boss_auras_vfx_sheet, opts)
        rewardChestsSheet = BitmapFactory.decodeResource(resources, R.drawable.reward_banners_and_chests, opts)
        captainRescuerSheet = BitmapFactory.decodeResource(resources, R.drawable.captain_rescuer, opts)
        magicBooksHerbsSheet = BitmapFactory.decodeResource(resources, R.drawable.magic_books_and_herbs_sheet, opts)
        magicSpellsVfxSheet = BitmapFactory.decodeResource(resources, R.drawable.magic_spells_vfx_sheet, opts)
        combatProjectilesSheet = BitmapFactory.decodeResource(resources, R.drawable.combat_projectiles_and_slashes_sheet, opts)
        combatRaceAurasSheet = BitmapFactory.decodeResource(resources, R.drawable.combat_race_auras_and_reticles, opts)
        drakantosHdTilesSheet = BitmapFactory.decodeResource(resources, R.drawable.drakantos_hd_tiles_and_props, opts)
        drakantosBuildingsSheet = BitmapFactory.decodeResource(resources, R.drawable.drakantos_buildings_and_interiors, opts)
        stardewGatheringSheet = BitmapFactory.decodeResource(resources, R.drawable.stardew_gathering_sheet, opts)

        towns = WorldGenerator.createTowns()
        for (t in towns) {
            val zData = WorldGenerator.generateZone(t.zoneId, towns)
            zData.stations.filter { it.kind == "HOUSE_PLOT" }.forEach { st ->
                val pNum = st.id.substringAfterLast("_").toIntOrNull() ?: 1
                val price = 90 + pNum * 30
                housePlots.add(HousePlot(st.id, t.name, "${t.name} Plot #$pNum", st.tx, st.ty, price))
            }
        }

        val homeTown = towns.firstOrNull { it.dominantRace == profile.race } ?: towns.first()
        playerX = homeTown.centerTx * tileSize
        playerY = (homeTown.centerTy + 2) * tileSize
        if (loadedSave != null) {
            playerLevel = loadedSave.level
            playerXp = loadedSave.xp
            gold = loadedSave.gold
            arrows = loadedSave.arrows
            currentChapter = loadedSave.storyChapter
            storyKills = loadedSave.storyKills
            unlockedSkills.clear()
            unlockedSkills.addAll(loadedSave.unlockedSkillIds)
            var slotFill = 0
            for (sid in loadedSave.unlockedSkillIds) {
                if (slotFill >= 4) break
                SkillCatalog.findById(sid)?.let { sk ->
                    skillSlots[slotFill++] = sk
                }
            }
            if (!profile.classPath.id.startsWith("novice_") && skillSlots.all { it == null }) {
                val cSkills = SkillCatalog.classSkillsFor(profile.classPath)
                cSkills.take(4).forEachIndexed { idx, sk ->
                    unlockedSkills.add(sk.id)
                    skillSlots[idx] = sk
                }
            }
            loadedSave.completedQuests.mapNotNull { it.toIntOrNull() }.forEach { completedSubQuests.add(it) }
            GearCatalog.allWeapons.firstOrNull { it.id == loadedSave.weaponId }?.let { equippedWeapon = it }
            GearCatalog.allArmors.firstOrNull { it.id == loadedSave.armorId }?.let { equippedArmor = it }
            val savedZone = runCatching { WorldZoneId.valueOf(loadedSave!!.zoneIdName) }.getOrDefault(homeTown.zoneId)
            val useCustomPos = savedZone != WorldZoneId.townForRace(profile.race) || (loadedSave.playerX > 0f && loadedSave.playerY > 0f)
            enterZone(savedZone, showLoading = false, customSpawnX = if (useCustomPos && !savedZone.isInterior) loadedSave.playerX else null, customSpawnY = if (useCustomPos && !savedZone.isInterior) loadedSave.playerY else null)
            playerHp = loadedSave.hp.coerceIn(1, effectiveMaxHp())
            playerMana = loadedSave.mana.toFloat().coerceIn(0f, effectiveMaxMana().toFloat())
            energy = loadedSave.energy.toFloat().coerceIn(0f, 100f)
        } else {
            if (!profile.classPath.id.startsWith("novice_") && skillSlots.all { it == null }) {
                val cSkills = SkillCatalog.classSkillsFor(profile.classPath)
                cSkills.take(4).forEachIndexed { idx, sk ->
                    unlockedSkills.add(sk.id)
                    skillSlots[idx] = sk
                }
            }
            enterZone(homeTown.zoneId, showLoading = false)
            saveCurrentGame(isAuto = false, silent = true)
        }

        for (i in raindrops.indices) {
            raindrops[i][0] = Random.nextFloat() * 1920f
            raindrops[i][1] = Random.nextFloat() * 1080f
            raindrops[i][2] = 650f + Random.nextFloat() * 350f
        }
        if (introReward) {
            gold += 150
            globalNotifBanner = "Soldier: Welcome to ${homeTown.name}! Take 150G and visit the Tavern & Shops!"
            globalNotifTimer = 6.5f
            floatingTexts.add(FloatingText(playerX, playerY - 62f, "+150G from Town Guard! Head to Tavern & Shops", Color.rgb(255, 220, 100), 3.0f))
        }
    }

    private fun xpNeededFor(lv: Int): Int = 120 + lv * lv * 35

    private fun mLevel(type: MasteryType): Int = masteries[type]?.level ?: 1

    private fun broadcastAchievement(text: String) {
        synchronized(this) {
            globalNotifBanner = "${profile.name} $text"
            globalNotifTimer = 5.5f
        }
        soundEngine.playSfx("LEVELUP")
    }

    private fun showRewardBanner(title: String, sub: String, cell: Int = 4) {
        rewardBannerTitle = title
        rewardBannerSub = sub
        rewardBannerCell = cell
        rewardBannerTimer = 3.4f
    }

    private fun awardPlayerXp(rawXp: Int, applyBlessing: Boolean = true) {
        if (rawXp <= 0) return
        val mult = if (applyBlessing) profile.blessing.xpMult else 1.0f
        val gained = (rawXp * mult).toInt().coerceAtLeast(1)
        playerXp += gained
        while (playerXp >= xpNeededFor(playerLevel)) {
            playerXp -= xpNeededFor(playerLevel)
            playerLevel++
            statPoints += 3
            skillPoints += 2
            playerHp = effectiveMaxHp()
            playerMana = effectiveMaxMana().toFloat()
            energy = 100f
            val newTitle = profile.classPath.titleForLevel(playerLevel)
            val msg = if (playerLevel == 5 || playerLevel == 10) {
                "PROMOTED TO $newTitle (Lv.$playerLevel)!"
            } else {
                "LEVEL UP Lv.$playerLevel!"
            }
            soundEngine.playSfx("LEVELUP")
            activeVfx.add(VfxAnim(playerX, playerY, row = 3, useEnvSheet = false, size = 165f, duration = 0.65f))
            floatingTexts.add(FloatingText(playerX, playerY - 62f, "$msg (+3 Stat, +2 SP)", Color.CYAN, 2.3f))
            showRewardBanner(msg, "+3 Stat Points & +2 Skill Points | Full HP/MP!", 6)
        }
    }

    private fun gainMastery(type: MasteryType, amount: Int) {
        val st = masteries[type] ?: return
        if (st.level >= 20) return
        st.xp += amount
        while (st.xp >= st.xpNeeded() && st.level < 20) {
            st.xp -= st.xpNeeded()
            st.level++
            val bonusXp = 25 + st.level * 12
            val bonusSp = if (st.level % 3 == 0) 1 else 0
            if (bonusSp > 0) skillPoints += bonusSp
            soundEngine.playSfx("MASTERY_UP")
            activeVfx.add(VfxAnim(playerX, playerY, row = 3, useEnvSheet = false, size = 140f, duration = 0.55f))
            if (st.level == 20) {
                val p = MasteryCatalog.rollPassiveFor(type)
                st.passives.add(p)
                broadcastAchievement("reached MAX Mastery: ${type.displayName} Lv.20!")
                floatingTexts.add(FloatingText(playerX, playerY - 78f, "MAX MASTERY ${type.displayName} Lv.20! +$bonusXp XP", Color.YELLOW, 3.0f))
                showRewardBanner("MAX MASTERY: ${type.displayName} Lv.20", "Passive: $p | +$bonusXp XP", 7)
            } else if (st.level % 5 == 0) {
                val p = MasteryCatalog.rollPassiveFor(type)
                st.passives.add(p)
                floatingTexts.add(FloatingText(playerX, playerY - 72f, "${type.displayName} Lv.${st.level}! Passive: $p (+$bonusXp XP)", Color.rgb(120, 255, 220), 2.7f))
                showRewardBanner("${type.displayName} Mastery Lv.${st.level}", "Passive: $p | +$bonusXp XP", 7)
            } else {
                val spNote = if (bonusSp > 0) " +1 SP" else ""
                floatingTexts.add(FloatingText(playerX, playerY - 58f, "${type.displayName} Mastery Lv.${st.level}! (+$bonusXp XP$spNote)", Color.CYAN, 1.9f))
            }
            awardPlayerXp(bonusXp)
        }
    }

    private fun tryUnlockTitle(titleId: String) {
        if (unlockedTitle?.id == titleId) return
        val t = HiddenCatalog.titles.firstOrNull { it.id == titleId } ?: return
        // Prefer keeping Awakened Legend if already earned
        if (unlockedTitle?.id == "t_legend" && titleId != "t_legend") return
        unlockedTitle = t
        soundEngine.playSfx("LEVELUP")
        broadcastAchievement("unlocked Hidden Title [${t.title}]!")
        floatingTexts.add(FloatingText(playerX, playerY - 75f, "HIDDEN TITLE UNLOCKED: [${t.title}]!", Color.rgb(255, 225, 90), 2.8f))
    }

    private fun arrestPlayerToNearestCell(arrestedBy: String, durationSec: Float = 3600f) {
        val prison = stations.filter { it.kind == "PRISON" }
            .minByOrNull { hypot(it.tx * tileSize - playerX, it.ty * tileSize - playerY) }
        if (prison != null) {
            jailAnchorX = prison.tx * tileSize
            jailAnchorY = prison.ty * tileSize
            playerX = jailAnchorX
            playerY = jailAnchorY
        }
        crimeCount = 0
        jailTimerSec = durationSec
        AdventureHouse.removeHostileBounty(profile.name)
        soundEngine.playSfx("FAINT")
        floatingTexts.add(FloatingText(playerX, playerY - 65f, "ARRESTED by $arrestedBy! 1 Hour in Village Prison!", Color.RED, 3.0f))
    }

    private fun isSafeZone(): Boolean {
        if (currentTown() != null) return true
        // Crystal Cavern Altar sanctuary (108, 46)
        if (hypot(playerX - 108f * tileSize, playerY - 46f * tileSize) < 4.5f * tileSize) return true
        return false
    }

    private fun processNpcCustomerPurchases() {
        for (town in towns) {
            val m = town.market
            val playerItems = m.listings.filter { it.sellerName == profile.name }
            if (playerItems.isEmpty()) continue
            val listing = playerItems.random()
            val fairPrice = listing.materialType?.let { m.estimatedPrice(it) } ?: listing.priceGold
            val ratio = listing.priceGold.toFloat() / fairPrice.coerceAtLeast(1)
            val buyChance = when {
                ratio <= 1.05f -> 85
                ratio <= 1.35f -> 60
                ratio <= 1.75f -> 30
                else -> 12
            }
            if (Random.nextInt(100) < buyChance) {
                m.listings.remove(listing)
                val tBonus = 1f + (mLevel(MasteryType.TRADING) - 1) * 0.05f
                val earned = (listing.priceGold * profile.blessing.tradeGoldMult * tBonus).toInt()
                gold += earned
                gainMastery(MasteryType.TRADING, 14)
                val buyer = AdventureHouse.npcCustomerNames.random()
                val msg = "$buyer bought ${listing.itemName} (+${earned}G)"
                synchronized(this) {
                    npcSalesLog.add(0, msg)
                    if (npcSalesLog.size > 3) npcSalesLog.removeAt(npcSalesLog.size - 1)
                }
                soundEngine.playSfx("COIN_REGISTER")
                floatingTexts.add(FloatingText(playerX, playerY - 58f, "NPC Sale: $msg!", Color.rgb(120, 255, 160), 2.5f))
                break
            }
        }
    }

    private fun playCutscene(id: Int) {
        val cs = StoryCatalog.getCutscene(id, profile.name, profile.race.displayName)
        activeCutscene = cs
        activeCutsceneLine = 0
        activeCutsceneTimer = 0f
        cutsceneLineTimer = 0f
        joyPointerId = -1
        joyDx = 0f
        joyDy = 0f
        soundEngine.inCutscene = true
        soundEngine.cutsceneMood = if (cs.companion == StoryActor.DEMON_LORD) 4 else when (cs.mood) {
            CutsceneMood.GOOD -> 0
            CutsceneMood.SAD -> 1
            CutsceneMood.FIGHTING -> 2
            CutsceneMood.FUNNY -> 3
        }
    }

    private fun drawActorSprite(canvas: Canvas, actor: StoryActor, cx: Float, cy: Float, size: Float) {
        val src = Rect()
        val dst = RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
        when (actor) {
            StoryActor.PLAYER -> {
                val hSheet = if (profile.gender == Gender.FEMALE) heroesFemaleSheet else heroesMaleSheet
                val hCell = ClassCatalog.heroSpriteCell(profile.race, profile.classPath)
                src.set((hCell % 4) * 256, (hCell / 4) * 256, ((hCell % 4) + 1) * 256, ((hCell / 4) + 1) * 256)
                canvas.drawBitmap(hSheet, src, dst, pixelPaint)
            }
            StoryActor.SOLDIER -> {
                src.set(0, 0, captainRescuerSheet.width, captainRescuerSheet.height)
                canvas.drawBitmap(captainRescuerSheet, src, dst, pixelPaint)
            }
            StoryActor.KAELEN -> {
                src.set(0, 0, 256, 256)
                canvas.drawBitmap(storyCompanionsSheet, src, dst, pixelPaint)
            }
            StoryActor.LYRA -> {
                src.set(256, 0, 512, 256)
                canvas.drawBitmap(storyCompanionsSheet, src, dst, pixelPaint)
            }
            StoryActor.INNKEEPER -> {
                src.set(0, 256, 256, 512)
                canvas.drawBitmap(storyCompanionsSheet, src, dst, pixelPaint)
            }
            StoryActor.DEMON_LORD -> {
                src.set(256, 256, 512, 512)
                canvas.drawBitmap(storyCompanionsSheet, src, dst, pixelPaint)
            }
        }
    }

    private fun drawCutsceneOverlay(canvas: Canvas, cs: StoryCutscene) {
        val w = width.toFloat()
        val h = height.toFloat()
        // Backdrop tint + pixel ground tiles
        val bgCol = when (cs.backdrop) {
            CutsceneBackdrop.TOWN -> Color.rgb(34, 48, 62)
            CutsceneBackdrop.FOREST -> Color.rgb(22, 42, 30)
            CutsceneBackdrop.TAVERN -> Color.rgb(48, 32, 22)
            CutsceneBackdrop.CAMPFIRE -> Color.rgb(18, 22, 38)
            CutsceneBackdrop.OBSIDIAN -> Color.rgb(28, 16, 30)
            CutsceneBackdrop.THRONE -> Color.rgb(36, 10, 18)
        }
        canvas.drawColor(bgCol)
        val tid = when (cs.backdrop) {
            CutsceneBackdrop.TOWN -> 3
            CutsceneBackdrop.FOREST -> 0
            CutsceneBackdrop.TAVERN -> 2
            CutsceneBackdrop.CAMPFIRE -> 0
            CutsceneBackdrop.OBSIDIAN, CutsceneBackdrop.THRONE -> 15
        }
        if (cs.backdrop == CutsceneBackdrop.THRONE || cs.backdrop == CutsceneBackdrop.OBSIDIAN) {
            val cSrc = Rect(0, 0, demonLordCastle.width, demonLordCastle.height)
            val cDst = RectF(0f, 0f, w, h)
            canvas.drawBitmap(demonLordCastle, cSrc, cDst, pixelPaint)
        } else {
            val tSrc = Rect((tid % 8) * 32, (tid / 8) * 32, (tid % 8) * 32 + 32, (tid / 8) * 32 + 32)
            val tDst = RectF()
            val groundTop = h * 0.42f
            var gy = groundTop
            while (gy < h) {
                var gx = 0f
                while (gx < w) {
                    tDst.set(gx, gy, gx + 64f, gy + 64f)
                    canvas.drawBitmap(tileset, tSrc, tDst, pixelPaint)
                    gx += 64f
                }
                gy += 64f
            }
        }

        // Mood atmospheric effects
        when (cs.mood) {
            CutsceneMood.SAD -> {
                canvas.drawColor(Color.argb(95, 10, 20, 48))
                paint.color = Color.argb(140, 140, 190, 255)
                paint.strokeWidth = 2f
                for (i in 0..22) {
                    val rx = ((i * 97 + (activeCutsceneTimer * 180).toInt()) % width).toFloat()
                    val ry = ((i * 67 + (activeCutsceneTimer * 420).toInt()) % height).toFloat()
                    canvas.drawLine(rx, ry, rx - 8f, ry + 20f, paint)
                }
            }
            CutsceneMood.GOOD -> {
                paint.color = Color.argb(170, 255, 220, 130)
                for (i in 0..10) {
                    val sx = ((i * 137) % width).toFloat()
                    val sy = (h * 0.25f) + kotlin.math.sin(activeCutsceneTimer * 2f + i) * 32f
                    canvas.drawCircle(sx, sy, 5f, paint)
                }
            }
            CutsceneMood.FIGHTING -> {
                val shake = if (activeCutsceneTimer < 0.6f) kotlin.math.sin(activeCutsceneTimer * 45f) * 6f else 0f
                canvas.translate(shake, 0f)
                val vf = ((activeCutsceneTimer * 8f).toInt() % 4)
                val vSrc = Rect(vf * 64, 0, (vf + 1) * 64, 64)
                val vDst = RectF(w * 0.5f - 64f, h * 0.46f - 64f, w * 0.5f + 64f, h * 0.46f + 64f)
                canvas.drawBitmap(vfxSheet, vSrc, vDst, pixelPaint)
            }
            CutsceneMood.FUNNY -> {
                paint.color = Color.argb(160, 255, 240, 120)
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 26f
                textPaint.color = Color.YELLOW
                val hop = kotlin.math.abs(kotlin.math.sin(activeCutsceneTimer * 6f)) * 14f
                canvas.drawText("?!", w * 0.64f, h * 0.34f - hop, textPaint)
            }
        }

        // Draw Player (true gender/race/class) & Companion with active speaker highlight
        val line = cs.lines[activeCutsceneLine.coerceIn(0, cs.lines.lastIndex)]
        val playerSpeaking = line.actor == StoryActor.PLAYER
        val pBounce = if (cs.mood == CutsceneMood.FUNNY || playerSpeaking) kotlin.math.abs(kotlin.math.sin(activeCutsceneTimer * 5.5f)) * (if (playerSpeaking) 7f else 11f) else 0f
        val cBounce = if (!playerSpeaking) kotlin.math.abs(kotlin.math.sin(activeCutsceneTimer * 5.5f)) * 7f else 0f
        paint.color = Color.argb(if (playerSpeaking) 95 else 45, 255, 215, 100)
        canvas.drawCircle(w * 0.34f, h * 0.56f, if (playerSpeaking) 68f else 52f, paint)
        paint.color = Color.argb(if (!playerSpeaking) 95 else 45, 140, 210, 255)
        canvas.drawCircle(w * 0.66f, h * 0.56f, if (!playerSpeaking) 68f else 52f, paint)
        drawActorSprite(canvas, StoryActor.PLAYER, w * 0.34f, h * 0.49f - pBounce, if (playerSpeaking) 148f else 132f)
        drawActorSprite(canvas, cs.companion, w * 0.66f, h * 0.49f - cBounce, if (cs.companion == StoryActor.DEMON_LORD) 176f else if (!playerSpeaking) 150f else 134f)

        // Top Title & Mood Pill + SKIP Button
        paint.color = Color.argb(195, 16, 22, 34)
        canvas.drawRoundRect(w / 2f - 280f, 18f, w / 2f + 280f, 66f, 12f, 12f, paint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 18f
        textPaint.color = Color.rgb(255, 215, 105)
        canvas.drawText("Cutscene #${cs.id}: ${cs.title} [${cs.mood.label}]", w / 2f, 49f, textPaint)

        paint.color = Color.argb(210, 48, 36, 62)
        canvas.drawRoundRect(w - 144f, 20f, w - 24f, 62f, 10f, 10f, paint)
        strokePaint.color = Color.rgb(215, 175, 90)
        canvas.drawRoundRect(w - 144f, 20f, w - 24f, 62f, 10f, 10f, strokePaint)
        textPaint.textSize = 16f
        textPaint.color = Color.WHITE
        canvas.drawText("SKIP >>", w - 84f, 47f, textPaint)

        // Dialogue Box with Typewriter Reveal & Word Wrap
        val left = 64f; val right = w - 64f; val top = h - 164f; val bottom = h - 22f
        paint.color = Color.argb(235, 16, 22, 36)
        canvas.drawRoundRect(left, top, right, bottom, 16f, 16f, paint)
        strokePaint.color = Color.rgb(215, 175, 90)
        canvas.drawRoundRect(left, top, right, bottom, 16f, 16f, strokePaint)

        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 20f
        textPaint.color = Color.rgb(255, 215, 100)
        canvas.drawText("${line.speaker} (${activeCutsceneLine + 1}/${cs.lines.size})", left + 26f, top + 36f, textPaint)

        val shownChars = (cutsceneLineTimer * 48f).toInt().coerceIn(1, line.text.length)
        val visText = line.text.substring(0, shownChars)
        val maxLineW = (right - left) - 56f
        textPaint.textSize = 17f
        textPaint.color = Color.WHITE
        val words = visText.split(" ")
        val row1 = StringBuilder()
        val row2 = StringBuilder()
        var onRow2 = false
        for (wd in words) {
            val cand = if (onRow2) (if (row2.isEmpty()) wd else "$row2 $wd") else (if (row1.isEmpty()) wd else "$row1 $wd")
            if (!onRow2 && textPaint.measureText(cand) > maxLineW) {
                onRow2 = true
                row2.append(wd)
            } else if (!onRow2) {
                if (row1.isNotEmpty()) row1.append(" ")
                row1.append(wd)
            } else {
                if (row2.isNotEmpty()) row2.append(" ")
                row2.append(wd)
            }
        }
        canvas.drawText(row1.toString(), left + 26f, top + 72f, textPaint)
        if (row2.isNotEmpty()) canvas.drawText(row2.toString(), left + 26f, top + 100f, textPaint)

        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.textSize = 14f
        textPaint.color = Color.rgb(170, 210, 250)
        val hint = if (activeCutsceneLine < cs.lines.lastIndex) "Tap anywhere to continue ▶" else "Tap to finish ▶"
        canvas.drawText(hint, right - 24f, bottom - 18f, textPaint)
    }

    private fun enterZone(target: WorldZoneId, showLoading: Boolean = true, customSpawnX: Float? = null, customSpawnY: Float? = null) {
        if (target.isInterior && !currentZoneId.isInterior) {
            returnZoneId = currentZoneId
            returnPlayerX = playerX
            returnPlayerY = playerY + 42f
        }
        val zd = WorldGenerator.generateZone(target, towns)
        synchronized(this) {
            currentZoneId = target
            worldMap = zd.map
            mapCols = target.cols
            mapRows = target.rows
            stations.clear()
            stations.addAll(zd.stations)
            zoneBuildings.clear()
            zoneBuildings.addAll(zd.buildings)
            val cachedPlots = zoneFarmCache.getOrPut(target) { zd.farmPlots.toMutableList() }
            currentFarmPlots.clear()
            currentFarmPlots.addAll(cachedPlots)
            enemies.clear()
            enemies.addAll(zd.enemies)
            livingNpcs.clear()
            livingNpcs.addAll(zd.npcs)
            projectiles.clear()
            activeVfx.clear()
            gatherStates.clear()
            demonCastleTx = zd.demonCastleTx
            demonCastleTy = zd.demonCastleTy
            playerX = customSpawnX ?: (zd.spawnTx * tileSize)
            playerY = customSpawnY ?: (zd.spawnTy * tileSize)
            zoneGateCooldown = 2.0f
        }
        val enteringOrExitingInterior = target.isInterior || currentZoneId.isInterior
        soundEngine.inTown = target.isTown || target.isInterior
        soundEngine.inInterior = target.isInterior
        soundEngine.currentBiome = target.biome
        if (showLoading) {
            zoneLoadingTimer = 0.75f
            zoneLoadingTitle = target.title
            zoneLoadingSub = target.levelRange
            soundEngine.playSfx(if (enteringOrExitingInterior) "DOOR_OPEN" else "ZONE_ENTER")
        }
    }

    private fun saveCurrentGame(isAuto: Boolean = false, silent: Boolean = false) {
        val safeZone = if (currentZoneId.isInterior) returnZoneId else currentZoneId
        val safeX = if (currentZoneId.isInterior) returnPlayerX else playerX
        val safeY = if (currentZoneId.isInterior) returnPlayerY else playerY
        val data = FullSaveData(
            profile = profile,
            slotIndex = saveSlotIndex,
            level = playerLevel,
            xp = playerXp,
            gold = gold,
            hp = playerHp,
            mana = playerMana.toInt(),
            energy = energy.toInt(),
            arrows = arrows,
            zoneIdName = safeZone.name,
            playerX = safeX,
            playerY = safeY,
            weaponId = equippedWeapon.id,
            armorId = equippedArmor.id,
            storyChapter = currentChapter,
            storyKills = storyKills,
            unlockedSkillIds = unlockedSkills.toList(),
            completedQuests = completedSubQuests.map { it.toString() }
        )
        SaveSystem.saveGame(context, data)
        if (!silent) {
            val tag = if (isAuto) "Auto-Saved" else "Game Saved"
            floatingTexts.add(FloatingText(playerX, playerY - 68f, "$tag (Slot ${saveSlotIndex + 1})", Color.rgb(140, 255, 175), 2.2f))
        }
    }

    private fun effectiveMaxMana(): Int = 50 + effectiveMagic() * 2 + playerLevel * 8

    private fun currentTown(): TownInfo? {
        val tx = (playerX / tileSize).toInt()
        val ty = (playerY / tileSize).toInt()
        if (!currentZoneId.isTown) return null
        return towns.firstOrNull { it.zoneId == currentZoneId }
    }

    private fun nearbyStation(kind: String? = null): WorldStation? {
        return stations.firstOrNull {
            (kind == null || it.kind == kind) &&
                hypot(it.tx * tileSize - playerX, it.ty * tileSize - playerY) < (if (it.kind == "HOUSE_PLOT") 125f else 95f)
        }
    }

    private fun activeTownAtkMult(): Float {
        val t = currentTown() ?: return 1.0f
        val b = t.market.activeBuff
        return if (b.favoredRace == profile.race) 1.0f + b.atkBonusPct / 100f else 1.0f
    }

    private fun activeTownSpeedMult(): Float {
        val t = currentTown() ?: return 1.0f
        val b = t.market.activeBuff
        return if (b.favoredRace == profile.race) 1.0f + b.speedBonusPct / 100f else 1.0f
    }

    private fun shopFeeGold(baseFee: Int = 15): Int {
        val t = currentTown() ?: return baseFee
        val b = t.market.activeBuff
        return if (b.favoredRace == profile.race) {
            (baseFee * (100 - b.shopFeeDiscountPct) / 100f).toInt().coerceAtLeast(1)
        } else {
            baseFee
        }
    }

    private fun effectiveMaxHp(): Int {
        val armorMult = GearCatalog.effectivePowerMultiplier(profile.race, equippedArmor.ownerRace)
        val tierBonus = (profile.classPath.tierForLevel(playerLevel) - 1) * profile.classPath.hpBonusPerTier
        val hcHp = unlockedHiddenClass?.bonusHp ?: 0
        val titleHp = unlockedTitle?.hpBonus ?: 0
        return profile.maxHp + tierBonus + hcHp + titleHp + (vitPoints * 12) + (equippedArmor.hpBonus * armorMult).toInt()
    }

    private fun effectiveDefense(): Int {
        val armorMult = GearCatalog.effectivePowerMultiplier(profile.race, equippedArmor.ownerRace)
        return (equippedArmor.defBonus * armorMult).toInt() + (vitPoints / 2)
    }

    private fun effectiveAttack(): Int {
        val classAtk = (profile.classPath.tierForLevel(playerLevel) - 1) * profile.classPath.atkBonusPerTier
        val orcFury = if (profile.race == Race.ORC && playerHp < effectiveMaxHp() / 2) 1.25f else 1.0f
        val buffMult = if (furyBuffTimer > 0f) 1.35f else 1.0f
        val hcAtk = unlockedHiddenClass?.bonusAtk ?: 0
        val meleeMastery = 1f + (mLevel(MasteryType.MELEE) - 1) * 0.04f
        val tMult = unlockedTitle?.atkMult ?: 1.0f
        return ((profile.attackPower + classAtk + hcAtk + (strPoints * 2) + bloodstoneBonusAtk) * orcFury * buffMult * tMult * meleeMastery).toInt()
    }

    private fun effectiveMagic(): Int {
        if (profile.hasRestriction(Restriction.NO_MAGIC)) return 0
        val classMag = (profile.classPath.tierForLevel(playerLevel) - 1) * profile.classPath.magBonusPerTier
        val elfMult = if (profile.race == Race.ELF) 1.25f else 1.0f
        val hcMag = unlockedHiddenClass?.bonusMag ?: 0
        val magMastery = 1f + (mLevel(MasteryType.MAGIC) - 1) * 0.04f
        val tMult = unlockedTitle?.magMult ?: 1.0f
        return ((profile.magicPower + classMag + hcMag + (intPoints * 3)) * elfMult * tMult * magMastery).toInt()
    }

    private fun effectiveMoveSpeed(): Float {
        val beastSpd = if (profile.race == Race.BEAST_HUMAN) 1.1f else 1.0f
        val hcSpd = 1f + (unlockedHiddenClass?.bonusSpeedPct ?: 0) / 100f
        val tSpd = unlockedTitle?.speedMult ?: 1.0f
        return (profile.moveSpeed + agiPoints * 4f) * 1.38f * beastSpd * activeTownSpeedMult() * hcSpd * tSpd * (1f + clothesSpeedPct / 100f)
    }

    private fun spawnWorldMonsters() {
        if (currentZoneId.isTown) { enemies.clear(); return }
        val zd = WorldGenerator.generateZone(currentZoneId, towns)
        enemies.clear()
        enemies.addAll(zd.enemies)
    }

    private fun triggerRandomWorldEvent() {
        if (currentZoneId.isTown) return
        activeEventBanner = "EVENT: Elite Ambush in ${currentZoneId.title}!"
        repeat(2) { i ->
            val tx = ((playerX / tileSize).toInt() + Random.nextInt(-6, 7)).coerceIn(4, mapCols - 5)
            val ty = ((playerY / tileSize).toInt() + Random.nextInt(-5, 6)).coerceIn(4, mapRows - 5)
            if (!WorldGenerator.isSolidTile(worldMap[ty][tx])) {
                enemies.add(WorldGenerator.spawnZoneMonster("ev_${System.currentTimeMillis()}_$i", tx, ty, currentZoneId))
            }
        }
        floatingTexts.add(FloatingText(playerX, playerY - 60f, activeEventBanner, Color.rgb(255, 190, 60), 2.5f))
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        updateControlPositions()
        soundEngine.isMenu = false
        GameSettings.applyToAudio()
        soundEngine.start()
        running = true
        thread = Thread(this).also { it.start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        updateControlPositions()
    }

    private fun updateControlPositions() {
        joyCenterY = height - 155f
        if (joyPointerId == -1) {
            joyKnobX = joyCenterX
            joyKnobY = joyCenterY
        }
        atkBtnX = width - 115f
        atkBtnY = height - 120f
        // 3 Skill Slots arranged cleanly in an arc around ATTACK
        skBtnX[0] = width - 245f
        skBtnY[0] = height - 80f
        skBtnX[1] = width - 235f
        skBtnY[1] = height - 178f
        skBtnX[2] = width - 155f
        skBtnY[2] = height - 245f
        skBtnX[3] = width - 65f
        skBtnY[3] = height - 250f
        // ACT & EAT shifted cleanly to the left of the skill arc
        actBtnX = width - 345f
        actBtnY = height - 110f
        eatBtnX = width - 340f
        eatBtnY = height - 210f
        dodgeBtnX = width - 440f
        dodgeBtnY = height - 115f
        sprintBtnX = width - 438f
        sprintBtnY = height - 210f

        // Top-right 2-row compact toolbar (never overlaps top-left status card)
        val topY = 16f
        val row2Y = topY + menuBtnHeight + 8f
        val rightEdge = width - 16f
        townsBtnRect.set(rightEdge - menuBtnWidth, topY, rightEdge, topY + menuBtnHeight)
        craftBtnRect.set(townsBtnRect.left - menuBtnGap - menuBtnWidth, topY, townsBtnRect.left - menuBtnGap, topY + menuBtnHeight)
        bagBtnRect.set(craftBtnRect.left - menuBtnGap - menuBtnWidth, topY, craftBtnRect.left - menuBtnGap, topY + menuBtnHeight)
        statsBtnRect.set(bagBtnRect.left - menuBtnGap - menuBtnWidth - 22f, topY, bagBtnRect.left - menuBtnGap, topY + menuBtnHeight)

        muteBtnRect.set(rightEdge - 92f, row2Y, rightEdge, row2Y + menuBtnHeight)
        pvpBtnRect.set(muteBtnRect.left - menuBtnGap - 114f, row2Y, muteBtnRect.left - menuBtnGap, row2Y + menuBtnHeight)
        storyBtnRect.set(pvpBtnRect.left - menuBtnGap - 96f, row2Y, pvpBtnRect.left - menuBtnGap, row2Y + menuBtnHeight)
        saveBtnRect.set(storyBtnRect.left - menuBtnGap - 86f, row2Y, storyBtnRect.left - menuBtnGap, row2Y + menuBtnHeight)
        skillsBtnRect.set(saveBtnRect.left - menuBtnGap - 110f, row2Y, saveBtnRect.left - menuBtnGap, row2Y + menuBtnHeight)
        closeModalRect.set(width - 122f, 82f, width - 78f, 118f)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        soundEngine.stop()
        try {
            thread?.join()
        } catch (_: InterruptedException) {}
    }

    override fun run() {
        var lastTime = System.nanoTime()
        while (running) {
            val frameStart = System.nanoTime()
            val dt = ((frameStart - lastTime) / 1_000_000_000f).coerceAtMost(0.05f)
            lastTime = frameStart
            update(dt)
            render()
            val targetMs = (1000L / GameSettings.current.targetFps.coerceIn(30, 120)).coerceAtLeast(8L)
            val elapsedMs = (System.nanoTime() - frameStart) / 1_000_000L
            val sleepMs = targetMs - elapsedMs
            if (sleepMs > 1L) {
                try { Thread.sleep(sleepMs) } catch (_: InterruptedException) {}
            }
        }
    }

    private fun isBlocked(wx: Float, wy: Float): Boolean {
        val c = (wx / tileSize).toInt()
        val r = (wy / tileSize).toInt()
        if (c < 0 || c >= mapCols || r < 0 || r >= mapRows) return true
        val t = worldMap[r][c]
        return WorldGenerator.isSolidTile(t)
    }

    private fun canEntityMoveTo(wx: Float, wy: Float, padX: Float = 15f, padY: Float = 11f): Boolean {
        if (isBlocked(wx - padX, wy - padY) ||
            isBlocked(wx + padX, wy - padY) ||
            isBlocked(wx - padX, wy + padY) ||
            isBlocked(wx + padX, wy + padY)
        ) return false

        for (b in zoneBuildings) {
            val doorCx = b.doorTx * tileSize + tileSize * 0.5f
            val doorCy = b.doorTy * tileSize + tileSize * 0.35f
            if (hypot(wx - doorCx, wy - doorCy) < 44f) continue
            val bLeft = b.tileX * tileSize - (b.widthTiles * 0.44f) * tileSize
            val bRight = b.tileX * tileSize + (b.widthTiles * 0.44f) * tileSize
            val bTop = (b.tileY - b.heightTiles + 0.5f) * tileSize
            val bBottom = b.tileY * tileSize + 6f
            if (wx + padX > bLeft && wx - padX < bRight && wy + padY > bTop && wy - padY < bBottom) {
                return false
            }
        }

        for (st in stations) {
            val solidR = when (st.kind) {
                "DECOR_WORLD_TREE", "PRISON" -> 30f
                "DECOR_STATUE", "DECOR_BRAZIER", "DECOR_RUNESTONE", "DECOR_TAVERN_PATIO", "DECOR_RAIL", "SHIPPING_BIN" -> 22f
                else -> 0f
            }
            if (solidR > 0f) {
                val sx = st.tx * tileSize
                val sy = st.ty * tileSize
                if (hypot(wx - sx, wy - sy) < solidR + padX * 0.45f) return false
            }
        }
        return true
    }

    private fun canPlayerMoveTo(wx: Float, wy: Float): Boolean {
        return canEntityMoveTo(wx, wy, 13f, 10f)
    }

    private fun canNpcMoveTo(wx: Float, wy: Float): Boolean {
        return canEntityMoveTo(wx, wy, 18f, 14f)
    }

    private fun handlePlayerDeath(cause: String) {
        val xpLoss = (playerXp * 0.35f).toInt()
        playerXp = (playerXp - xpLoss).coerceAtLeast(0)
        val goldLoss = (gold * 0.25f).toInt()
        gold = (gold - goldLoss).coerceAtLeast(0)

        var lostItemName: String? = null
        val extraWeapons = ownedWeapons.filter { it != GearCatalog.starterWeaponFor(profile.race) }
        val extraArmors = ownedArmors.filter { it != GearCatalog.starterArmorFor(profile.race) }
        if (extraWeapons.isNotEmpty() && (extraArmors.isEmpty() || Random.nextBoolean())) {
            val lost = extraWeapons.random()
            ownedWeapons.remove(lost)
            if (equippedWeapon == lost) equippedWeapon = ownedWeapons.firstOrNull() ?: GearCatalog.starterWeaponFor(profile.race)
            lostItemName = lost.name
        } else if (extraArmors.isNotEmpty()) {
            val lost = extraArmors.random()
            ownedArmors.remove(lost)
            if (equippedArmor == lost) equippedArmor = ownedArmors.firstOrNull() ?: GearCatalog.starterArmorFor(profile.race)
            lostItemName = lost.name
        } else {
            val mat = MaterialType.values().firstOrNull { (materials[it] ?: 0) > 0 }
            if (mat != null) {
                materials[mat] = (materials[mat] ?: 1) - 1
                lostItemName = "1 ${mat.displayName}"
            }
        }

        val town = towns.firstOrNull { it.dominantRace == profile.race } ?: towns.first()
        enterZone(town.zoneId, showLoading = true)
        playerHp = effectiveMaxHp()
        hunger = 65f
        energy = 75f
        faintTimer = 0f
        soundEngine.playSfx("STARVE_DEATH")
        val lossDesc = if (lostItemName != null) "-${xpLoss} XP, -${goldLoss}G, Lost $lostItemName!" else "-${xpLoss} XP, -${goldLoss}G!"
        floatingTexts.add(FloatingText(playerX, playerY - 55f, "$cause! $lossDesc", Color.RED, 2.8f))
    }

    private fun stealOneWeightedItem(thiefName: String) {
        if (hasBeenLootedThisFaint) return
        hasBeenLootedThisFaint = true

        // Higher-tier / higher-damage equipment has much lower probability to be stolen!
        val candidates = mutableListOf<Pair<Any, Double>>()
        val starterWpn = GearCatalog.starterWeaponFor(profile.race)
        val starterArm = GearCatalog.starterArmorFor(profile.race)

        ownedWeapons.filter { it != starterWpn }.forEach { w ->
            val tierFactor = (w.baseDamage / 8.0).coerceAtLeast(1.0)
            val relicPenalty = if (w.id.startsWith("relic_")) 8.0 else 1.0
            val weight = 100.0 / (tierFactor * tierFactor * relicPenalty)
            candidates.add(w to weight)
        }
        ownedArmors.filter { it != starterArm }.forEach { a ->
            val tierFactor = ((a.defBonus + a.hpBonus / 10.0) / 5.0).coerceAtLeast(1.0)
            val weight = 100.0 / (tierFactor * tierFactor)
            candidates.add(a to weight)
        }

        if (candidates.isNotEmpty()) {
            val totalW = candidates.sumOf { it.second }
            var roll = Random.nextDouble() * totalW
            var picked: Any? = candidates.last().first
            for ((item, w) in candidates) {
                roll -= w
                if (roll <= 0.0) { picked = item; break }
            }
            when (picked) {
                is WeaponDef -> {
                    ownedWeapons.remove(picked)
                    if (equippedWeapon == picked) equippedWeapon = ownedWeapons.firstOrNull() ?: starterWpn
                    floatingTexts.add(FloatingText(playerX, playerY - 65f, "$thiefName inspected bag & stole ${picked.name}!", Color.rgb(255, 120, 90), 2.8f))
                }
                is ArmorDef -> {
                    ownedArmors.remove(picked)
                    if (equippedArmor == picked) equippedArmor = ownedArmors.firstOrNull() ?: starterArm
                    floatingTexts.add(FloatingText(playerX, playerY - 65f, "$thiefName inspected bag & stole ${picked.name}!", Color.rgb(255, 120, 90), 2.8f))
                }
            }
        } else {
            val stolenGold = (gold / 4).coerceAtLeast(1).coerceAtMost(gold)
            gold = (gold - stolenGold).coerceAtLeast(0)
            floatingTexts.add(FloatingText(playerX, playerY - 65f, "$thiefName inspected bag & took ${stolenGold}G!", Color.rgb(255, 160, 90), 2.5f))
        }
    }

    private fun hungerStateLabel(): String = when {
        hunger >= 75f -> "Well-Fed"
        hunger >= 35f -> "Satisfied"
        hunger >= 15f -> "Hungry"
        else -> "STARVING!"
    }

    private fun hasDebuff(type: DebuffType): Boolean = activeDebuffs.any { it.type == type }

    private fun hurtVoiceSfx(): String {
        val g = if (profile.gender == Gender.FEMALE) "F" else "M"
        return when (profile.race) {
            Race.HUMAN -> "HURT_HUMAN_$g"
            Race.ELF -> "HURT_ELF_$g"
            Race.ORC -> "HURT_ORC_$g"
            Race.BEAST_HUMAN -> "HURT_BEAST_$g"
            Race.DWARF -> "HURT_DWARF_$g"
        }
    }

    private fun update(dt: Float) {
        worldAnimTime += dt
        if (rewardBannerTimer > 0f) rewardBannerTimer = (rewardBannerTimer - dt).coerceAtLeast(0f)
        if (timedActionTimer > 0f) {
            if (hypot(joyDx, joyDy) > 0.45f) {
                timedActionTimer = 0f
                timedActionDuration = 0f
                timedActionKind = 0
                pendingTimedAction = null
                floatingTexts.add(FloatingText(playerX, playerY - 46f, "Action cancelled (moved)!", Color.LTGRAY, 1.1f))
            } else {
                timedActionTimer -= dt
                miniCursor += miniDir * 1.55f * dt
                if (miniCursor >= 1f) { miniCursor = 1f; miniDir = -1f }
                if (miniCursor <= 0f) { miniCursor = 0f; miniDir = 1f }
                timedActionTickTimer -= dt
                if (timedActionTickTimer <= 0f && timedActionTimer > 0.08f) {
                    timedActionTickTimer = 0.42f
                    when (timedActionKind) {
                        1 -> {
                            attackTimer = 0.16f; attackAnimLunge = 0.55f
                            soundEngine.playSfx("FARM_HOE")
                            activeVfx.add(VfxAnim(timedActionAnchorX, timedActionAnchorY, row = 0, useEnvSheet = true, size = 48f, duration = 0.22f))
                        }
                        2 -> {
                            attackTimer = 0.16f; attackAnimLunge = 0.65f
                            soundEngine.playSfx("AXE_CHOP")
                            activeVfx.add(VfxAnim(timedActionAnchorX, timedActionAnchorY - 12f, row = 0, size = 60f, duration = 0.22f, useGatheringVfx = true, fixedCell = 3))
                        }
                        3 -> {
                            attackTimer = 0.16f; attackAnimLunge = 0.65f
                            soundEngine.playSfx("PICKAXE_HIT")
                            activeVfx.add(VfxAnim(timedActionAnchorX, timedActionAnchorY - 12f, row = 1, size = 60f, duration = 0.22f, useGatheringVfx = true, fixedCell = 7))
                        }
                        4 -> {
                            magicTimer = 0.22f
                            soundEngine.playSfx("POTION_BREW")
                            activeVfx.add(VfxAnim(timedActionAnchorX, timedActionAnchorY - 10f, row = 1, useEnvSheet = true, size = 50f, duration = 0.25f))
                        }
                        5 -> {
                            attackTimer = 0.18f; attackAnimLunge = 0.55f
                            soundEngine.playSfx("FORGE_HAMMER")
                            activeVfx.add(VfxAnim(timedActionAnchorX, timedActionAnchorY - 10f, row = 3, size = 58f, duration = 0.22f, useGatheringVfx = true, fixedCell = 14))
                        }
                    }
                }
                if (timedActionTimer <= 0f) {
                    timedActionTimer = 0f
                    val done = pendingTimedAction
                    pendingTimedAction = null
                    timedActionKind = 0
                    timedActionDuration = 0f
                    done?.invoke()
                }
            }
        }
        if (activeWorldEventType >= 0) {
            activeWorldEventTimer -= dt
            if (activeWorldEventTimer <= 0f) activeWorldEventType = -1
        } else {
            worldEventSpawnTimer -= dt
            if (worldEventSpawnTimer <= 0f && !currentZoneId.isInterior) {
                worldEventSpawnTimer = 46f + Random.nextFloat() * 18f
                val ang = Random.nextFloat() * 6.283f
                val ex = (playerX + kotlin.math.cos(ang) * 230f).coerceIn(tileSize * 4f, (mapCols - 4) * tileSize)
                val ey = (playerY + kotlin.math.sin(ang) * 230f).coerceIn(tileSize * 4f, (mapRows - 4) * tileSize)
                if (!isBlocked(ex, ey)) {
                    activeWorldEventType = Random.nextInt(4)
                    activeWorldEventX = ex
                    activeWorldEventY = ey
                    activeWorldEventTimer = 38f
                    val evTitles = listOf("Shooting Starfall!", "Traveling Merchant Caravan!", "Hidden Golden Chest!", "Mystic Portal Rift!")
                    val evTitle = evTitles[activeWorldEventType]
                    soundEngine.playSfx(if (activeWorldEventType == 1) "CARAVAN_BELL" else "SECRET_EVENT")
                    showRewardBanner("SECRET EVENT: $evTitle", "Check your Minimap & tap ACT nearby!", 8 + activeWorldEventType)
                }
            }
        }
        if (activeCutscene != null) { activeCutsceneTimer += dt; cutsceneLineTimer += dt; return }
        // Day/Night cycle: 24h in ~180 seconds
        timeOfDay = (timeOfDay + dt * 0.133f) % 24f
        val curHr = timeOfDay.toInt()
        npcCustomerTimer -= dt
        if (npcCustomerTimer <= 0f) {
            npcCustomerTimer = Random.nextFloat() * 4.0f + 5.0f
            processNpcCustomerPurchases()
        }
        if (curHr != lastMarketHour) {
            lastMarketHour = curHr
            towns.forEach { it.market.fluctuateHourlyPrices() }
            floatingTexts.add(FloatingText(playerX, playerY - 72f, "Hourly Market Prices Updated (${curHr}:00)!", Color.rgb(255, 215, 110), 2.0f))
        }
        if (isSafeZone() && crimeCount > 0 && jailTimerSec <= 0f) {
            arrestPlayerToNearestCell("Town Guards", 3600f)
        }
        soundEngine.isNight = (timeOfDay >= 19.5f || timeOfDay < 5.5f)
        val ptx = (playerX / tileSize).toInt().coerceIn(0, mapCols - 1)
        val pty = (playerY / tileSize).toInt().coerceIn(0, mapRows - 1)
        soundEngine.currentBiome = when {
            ptx in 94..116 && pty in 38..56 -> BiomeType.CRYSTAL_CAVE
            ptx > 64 && pty > 64 -> BiomeType.OBSIDIAN
            ptx > 64 && pty < 34 -> BiomeType.HIGHLANDS
            ptx < 54 && pty < 34 -> BiomeType.FOREST
            else -> BiomeType.MEADOWS
        }
        synchronized(this) {
            val nearBoss = enemies.filter { it.isEventBoss && hypot(playerX - it.x, playerY - it.y) < 480f }
                .minByOrNull { hypot(playerX - it.x, playerY - it.y) }
            soundEngine.inBossFight = nearBoss != null
            soundEngine.activeBossId = nearBoss?.id
            soundEngine.bossPhase2 = nearBoss?.enraged == true
            val nearMob = enemies.filter { !it.isEventBoss && !it.isHuntable && hypot(playerX - it.x, playerY - it.y) < 300f }
                .minByOrNull { hypot(playerX - it.x, playerY - it.y) }
            soundEngine.inCombat = nearMob != null
            soundEngine.activeMonsterType = nearMob?.type ?: 0
            // Keep target lock reticle synced to nearest in-range enemy
            val curLockOk = lockedTargetId?.let { id -> enemies.any { it.id == id && hypot(it.x - playerX, it.y - playerY) <= 560f } } == true
            if (!curLockOk) {
                lockedTargetId = nearBoss?.id ?: nearMob?.id
            }
        }

        // Weather cycle: CLEAR -> RAIN -> THUNDERSTORM
        weatherTimer -= dt
        if (weatherTimer <= 0f) {
            weatherTimer = 32f
            weatherMode = when (weatherMode) {
                WeatherMode.CLEAR -> WeatherMode.RAIN
                WeatherMode.RAIN -> WeatherMode.THUNDERSTORM
                WeatherMode.THUNDERSTORM -> WeatherMode.CLEAR
            }
            soundEngine.currentWeather = weatherMode
            val wMsg = when (weatherMode) {
                WeatherMode.CLEAR -> "Skies cleared!"
                WeatherMode.RAIN -> "Gentle rain begins... (Soothing Music)"
                WeatherMode.THUNDERSTORM -> "Thunderstorm approaching!"
            }
            floatingTexts.add(FloatingText(playerX, playerY - 65f, wMsg, Color.rgb(160, 215, 255), 2.2f))
        }

        for (fp in currentFarmPlots) {
            if (fp.state == 1) {
                if (weatherMode != WeatherMode.CLEAR) fp.watered = true
                if (fp.watered && fp.stage < 3) {
                    fp.growthTimer += dt
                    if (fp.growthTimer >= 12f) {
                        fp.growthTimer = 0f
                        fp.stage = (fp.stage + 1).coerceAtMost(3)
                    }
                }
            }
        }
        if (lightningFlash > 0f) lightningFlash = (lightningFlash - dt * 2.5f).coerceAtLeast(0f)
        if (weatherMode == WeatherMode.THUNDERSTORM && Random.nextInt(1000) < 6) {
            lightningFlash = 1.0f
            soundEngine.playSfx("THUNDER")
        }

        if (weatherMode != WeatherMode.CLEAR) {
            val w = width.coerceAtLeast(1280).toFloat()
            val h = height.coerceAtLeast(720).toFloat()
            for (drop in raindrops) {
                drop[0] -= drop[2] * 0.22f * dt
                drop[1] += drop[2] * dt
                if (drop[1] > h) {
                    drop[1] = -20f
                    drop[0] = Random.nextFloat() * (w + 200f)
                }
            }
        }
        val vIt = activeVfx.iterator()
        while (vIt.hasNext()) {
            val v = vIt.next()
            v.timer += dt
            if (v.timer >= v.duration) vIt.remove()
        }
        if (sleepOverlayTimer > 0f) {
            sleepOverlayTimer = (sleepOverlayTimer - dt).coerceAtLeast(0f)
        }

        for (t in towns) {
            t.market.activeBuff.remainingSec -= dt
            if (t.market.activeBuff.remainingSec <= 0f) {
                t.market.activeBuff = TownMarket.rollRandomBuff(t.dominantRace)
            }
        }

        eventTimer -= dt
        if (eventTimer <= 0f) {
            eventTimer = 38f
            triggerRandomWorldEvent()
        }

        val moving = abs(joyDx) > 0.1f || abs(joyDy) > 0.1f
        val hungerCurseMult = if (profile.hasRestriction(Restriction.CONSTANT_HUNGER)) 2.0f else 1.0f
        hunger = (hunger - dt * (if (moving) 0.48f else 0.18f) * hungerCurseMult).coerceAtLeast(0f)
        energy = (energy - dt * (if (moving) 0.36f else 0.12f)).coerceAtLeast(0f)

        if (energy <= 0f && faintTimer <= 0f && sleepOverlayTimer <= 0f) {
            faintTimer = 7.0f
            hasBeenLootedThisFaint = false
            soundEngine.playSfx("FAINT")
            floatingTexts.add(FloatingText(playerX, playerY - 60f, "EXHAUSTED & FAINTED! Vulnerable to Loot!", Color.rgb(255, 130, 130), 2.6f))
        }
        if (faintTimer > 0f) {
            faintTimer = (faintTimer - dt).coerceAtLeast(0f)
            if (faintTimer <= 0f) {
                energy = 35f
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "Woke up! Rest at an Inn/Camp!", Color.YELLOW, 2.0f))
            }
        }
        if (dashGlowTimer > 0f) dashGlowTimer = (dashGlowTimer - dt).coerceAtLeast(0f)
        if (townNpcCooldown > 0f) townNpcCooldown = (townNpcCooldown - dt).coerceAtLeast(0f)
        for (hp in housePlots) {
            if (hp.clothesDrying && hp.dryingTimerSec > 0f) {
                hp.dryingTimerSec = (hp.dryingTimerSec - dt).coerceAtLeast(0f)
                if (hp.dryingTimerSec <= 0f) {
                    hp.clothesDrying = false
                    hp.driedClothesReady++
                    floatingTexts.add(FloatingText(playerX, playerY - 60f, "Clothes dried at ${hp.plotName}!", Color.GREEN, 2.2f))
                }
            }
        }
        soundEngine.isFishing = (fishCastTimer > 0f || activeOverlay == 9)
        soundEngine.isSleeping = (sleepOverlayTimer > 0f)
        soundEngine.isTavern = (activeOverlay == 11 || isSitting)
        if (eatAnimTimer > 0f) eatAnimTimer = (eatAnimTimer - dt).coerceAtLeast(0f)
        if (drinkAnimTimer > 0f) drinkAnimTimer = (drinkAnimTimer - dt).coerceAtLeast(0f)
        if (isSitting) {
            sitRegenTimer += dt
            if (sitRegenTimer >= 1f) {
                sitRegenTimer = 0f
                val hpTick = if (ShopFurnitureType.COZY_ARMCHAIR in shopFurniture) 8 else 5
                playerHp = (playerHp + hpTick).coerceAtMost(effectiveMaxHp())
                energy = (energy + 6f).coerceAtMost(100f)
            }
        }
        if (tavernOpen) {
            val speedMult = if (ShopFurnitureType.OPEN_SIGN in shopFurniture) 0.6f else 1.0f
            tavernPatronTimer -= dt
            if (tavernPatronTimer <= 0f) {
                tavernPatronTimer = 16f * speedMult
                val bestRoom = tavernRooms.lastOrNull { it.unlocked }
                var earned = 0
                if (bestRoom != null) earned += bestRoom.sleepPriceGold
                if (tavernMealsStock > 0) {
                    tavernMealsStock--
                    earned += 18 + (if (ShopFurnitureType.BAR_COUNTER in shopFurniture) 15 else 0) + (if (ShopFurnitureType.TAVERN_HEARTH in shopFurniture) 8 else 0)
                }
                if (tavernAleStock > 0) {
                    tavernAleStock--
                    earned += 12 + (if (ShopFurnitureType.DINING_TABLE in shopFurniture) 10 else 0)
                }
                if (earned > 0) {
                    gold += earned
                    soundEngine.playSfx("COIN_REGISTER")
                    floatingTexts.add(FloatingText(playerX, playerY - 62f, "Tavern Patron Paid +${earned}G!", Color.rgb(255, 225, 90), 2.3f))
                }
            }
        }
        if (fishCastTimer > 0f) {
            fishCastTimer = (fishCastTimer - dt).coerceAtLeast(0f)
            if (fishCastTimer <= 0f) {
                activeOverlay = 9
            }
        }
        if (activeOverlay == 9) {
            // Stardew-style Fishing Bar Physics
            val grav = -1.15f
            val lift = 2.45f
            fishBarVel = (fishBarVel + (if (isReelingHeld) lift else grav) * dt).coerceIn(-1.4f, 1.4f)
            fishBarPos = (fishBarPos + fishBarVel * dt).coerceIn(0.12f, 0.88f)
            if (fishBarPos <= 0.12f || fishBarPos >= 0.88f) fishBarVel *= -0.3f

            val fishSpeed = when (pendingCatchFish) {
                MaterialType.FISH_LUNAR_KOI -> 0.85f
                MaterialType.FISH_CATFISH -> 0.68f
                MaterialType.FISH_SALMON -> 0.52f
                else -> 0.38f
            }
            fishTargetPos += fishTargetDir * fishSpeed * dt
            if (fishTargetPos > 0.90f) { fishTargetPos = 0.90f; fishTargetDir = -1f }
            if (fishTargetPos < 0.10f) { fishTargetPos = 0.10f; fishTargetDir = 1f }
            if (Random.nextInt(100) < 4) fishTargetDir = -fishTargetDir

            val barHalf = 0.14f + (mLevel(MasteryType.FISHING) * 0.008f).coerceAtMost(0.08f) + (rodTier - 1) * 0.024f
            val inside = abs(fishTargetPos - fishBarPos) <= barHalf
            val rodProgBonus = (rodTier - 1) * 0.05f
            fishProgress = (fishProgress + (if (inside) (0.32f + rodProgBonus) else -0.22f) * dt).coerceIn(0f, 1f)
            if (fishProgress >= 1f) {
                activeOverlay = 0
                isReelingHeld = false
                val qty = (if (mLevel(MasteryType.FISHING) >= 5 && Random.nextInt(100) < 30) 2 else 1) + (if (rodTier >= 4) 1 else 0)
                materials[pendingCatchFish] = (materials[pendingCatchFish] ?: 0) + qty
                gainMastery(MasteryType.FISHING, 18)
                soundEngine.playSfx("FISH_SPLASH")
                floatingTexts.add(FloatingText(playerX, playerY - 60f, "CAUGHT +$qty ${pendingCatchFish.displayName}!", Color.CYAN, 2.5f))
            } else if (fishProgress <= 0f) {
                activeOverlay = 0
                isReelingHeld = false
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "The fish got away!", Color.YELLOW, 2.0f))
            }
        }
        if (jailTimerSec > 0f) {
            jailTimerSec = (jailTimerSec - dt).coerceAtLeast(0f)
            if (jailTimerSec <= 0f) {
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "Sentence Served! Released from Prison!", Color.GREEN, 2.5f))
            }
        }

        val maxHp = effectiveMaxHp()
        starveTickTimer += dt
        if (starveTickTimer >= 2.0f) {
            starveTickTimer = 0f
            if (hunger <= 0f) {
                playerHp -= 8
                floatingTexts.add(FloatingText(playerX, playerY - 40f, "STARVING! -8 HP", Color.RED))
                if (playerHp <= 0) {
                    handlePlayerDeath("Died of Starvation")
                }
            } else if (hunger < 15f && playerHp > 5) {
                playerHp = (playerHp - 3).coerceAtLeast(1)
            } else if (hunger >= 75f && playerHp < maxHp) {
                playerHp = (playerHp + 2).coerceAtMost(maxHp)
            }
        }

        val debuffIt = activeDebuffs.iterator()
        var poisoned = false
        while (debuffIt.hasNext()) {
            val d = debuffIt.next()
            d.remainingSec -= dt
            if (d.type == DebuffType.NAUSEA_POISON) poisoned = true
            if (d.remainingSec <= 0f) debuffIt.remove()
        }
        if (poisoned) {
            poisonTickTimer += dt
            if (poisonTickTimer >= 1.2f) {
                poisonTickTimer = 0f
                playerHp = (playerHp - 3).coerceAtLeast(1)
            }
        }

        if (killRushTimer > 0f) killRushTimer = (killRushTimer - dt).coerceAtLeast(0f)
        for (gs in gatherStates.values) {
            if (gs.shakeTimer > 0f) gs.shakeTimer = (gs.shakeTimer - dt).coerceAtLeast(0f)
            if (gs.fallTimer > 0f) gs.fallTimer = (gs.fallTimer - dt).coerceAtLeast(0f)
            if (gs.respawnTimer > 0f) {
                gs.respawnTimer = (gs.respawnTimer - dt).coerceAtLeast(0f)
                if (gs.respawnTimer <= 0f) gs.hp = gs.maxHp
            }
        }
        // Sanctuary / World-Tree / Shrine passive regeneration aura
        val nearSanctuary = stations.any {
            (it.kind == "SPIRIT" || it.kind == "DECOR_RUNE_CIRCLE" || it.kind == "DECOR_WORLD_TREE") &&
                hypot(it.tx * tileSize - playerX, it.ty * tileSize - playerY) < 135f
        }
        if (nearSanctuary && sleepOverlayTimer <= 0f) {
            shrineAuraTickTimer += dt
            if (shrineAuraTickTimer >= 1.0f) {
                shrineAuraTickTimer = 0f
                playerHp = (playerHp + 4).coerceAtMost(effectiveMaxHp())
                playerMana = (playerMana + 8f).coerceAtMost(effectiveMaxMana().toFloat())
                energy = (energy + 6f).coerceAtMost(100f)
            }
        }

        val curTileId = worldMap[pty][ptx]
        val joyMag = hypot(joyDx, joyDy)
        val wantSprint = moving && (sprintToggled || joyMag > 0.88f) && energy > 12f && carriedCarcass == null && jailTimerSec <= 0f
        isSprintingNow = wantSprint
        if (wantSprint && !currentZoneId.isTown && !currentZoneId.isInterior) {
            energy = (energy - 2.6f * dt).coerceAtLeast(0f)
        }

        var speed = effectiveMoveSpeed()
        if (curTileId == 2 || curTileId == 3) speed *= 1.12f // Cobblestone & Road speed bonus
        if (wantSprint) speed *= 1.35f
        if (killRushTimer > 0f) speed *= 1.18f
        if (hunger < 15f) speed *= 0.72f
        if (hasDebuff(DebuffType.STOMACH_ACHE)) speed *= 0.65f
        if (carriedCarcass != null) speed *= 0.85f
        if (energy < 25f) speed *= 0.58f

        if (moving && isSitting) isSitting = false
        val canControl = sleepOverlayTimer <= 0f && faintTimer <= 0f && activeOverlay == 0
        val targetVx = if (moving && canControl) joyDx * speed else 0f
        val targetVy = if (moving && canControl) joyDy * speed else 0f
        val reversingX = moving && (moveVelX * targetVx < -100f)
        val reversingY = moving && (moveVelY * targetVy < -100f)
        val accelX = if (!moving) 16f else if (reversingX) 32f else 19f
        val accelY = if (!moving) 16f else if (reversingY) 32f else 19f
        moveVelX += (targetVx - moveVelX) * (accelX * dt).coerceIn(0f, 1f)
        moveVelY += (targetVy - moveVelY) * (accelY * dt).coerceIn(0f, 1f)
        if (!moving && abs(moveVelX) < 6f) moveVelX = 0f
        if (!moving && abs(moveVelY) < 6f) moveVelY = 0f

        val actualSpd = hypot(moveVelX, moveVelY)
        if (actualSpd > 8f && canControl) {
            val nx = playerX + moveVelX * dt
            val ny = playerY + moveVelY * dt
            if (jailTimerSec > 0f) {
                if (hypot(nx - jailAnchorX, playerY - jailAnchorY) <= 56f && !isBlocked(nx, playerY)) playerX = nx
                if (hypot(playerX - jailAnchorX, ny - jailAnchorY) <= 56f && !isBlocked(playerX, ny)) playerY = ny
            } else {
                if (canPlayerMoveTo(nx, playerY)) {
                    playerX = nx
                } else if (abs(moveVelX) > 8f) {
                    // Smooth corner-sliding around walls, trees & doorways
                    if (canPlayerMoveTo(nx, playerY - 14f)) playerY -= 150f * dt
                    else if (canPlayerMoveTo(nx, playerY + 14f)) playerY += 150f * dt
                }
                if (canPlayerMoveTo(playerX, ny)) {
                    playerY = ny
                } else if (abs(moveVelY) > 8f) {
                    if (canPlayerMoveTo(playerX - 14f, ny)) playerX -= 150f * dt
                    else if (canPlayerMoveTo(playerX + 14f, ny)) playerX += 150f * dt
                }
            }

            if (abs(moveVelX) > 14f) facingX = if (moveVelX >= 0f) 1f else -1f
            val speedRatio = (actualSpd / 260f).coerceIn(0.25f, 1.65f)
            walkPhase += dt * (4.2f + speedRatio * 9.8f)
            if (moving) {
                playerDir = if (abs(joyDx) > abs(joyDy)) {
                    if (joyDx < 0) 2 else 3
                } else {
                    if (joyDy < 0) 1 else 0
                }
            }

            animTimer += dt
            val stepInterval = if (wantSprint) 0.105f else 0.14f
            if (animTimer > stepInterval) {
                animTimer = 0f
                animFrame = (animFrame + 1) % 4
                if (animFrame == 1 || animFrame == 3) {
                    val tid = worldMap[pty][ptx]
                    val stepSfx = when (tid) {
                        5 -> "STEP_WOOD"
                        14 -> "STEP_CAVE"
                        3, 7, 9, 15 -> "STEP_STONE"
                        else -> "STEP_GRASS"
                    }
                    soundEngine.playSfx(stepSfx)
                }
            }
        } else {
            animFrame = 0
        }

        if (zoneLoadingTimer > 0f) zoneLoadingTimer = (zoneLoadingTimer - dt).coerceAtLeast(0f)
        if (zoneGateCooldown > 0f) zoneGateCooldown = (zoneGateCooldown - dt).coerceAtLeast(0f)
        if (attackAnimLunge > 0f) attackAnimLunge = (attackAnimLunge - dt * 4f).coerceAtLeast(0f)
        if (GameSettings.current.autoSaveEvery5Min) {
            autoSaveTimerSec -= dt
            if (autoSaveTimerSec <= 0f) {
                autoSaveTimerSec = 300f
                saveCurrentGame(isAuto = true)
            }
        }
        val manaRegen = if (isSitting) 14f else 4.8f
        playerMana = (playerMana + manaRegen * dt).coerceAtMost(effectiveMaxMana().toFloat())

        if (zoneGateCooldown <= 0f && zoneLoadingTimer <= 0f) {
            val gate = stations.firstOrNull {
                (it.kind == "ZONE_GATE" || it.kind == "BUILDING_DOOR" || it.kind == "EXIT_DOOR") &&
                    hypot(it.tx * tileSize - playerX, it.ty * tileSize - playerY) < 38f
            }
            if (gate != null) {
                when (gate.kind) {
                    "EXIT_DOOR" -> {
                        enterZone(returnZoneId, showLoading = true, customSpawnX = returnPlayerX, customSpawnY = returnPlayerY)
                        return
                    }
                    "BUILDING_DOOR", "ZONE_GATE" -> {
                        gate.targetZone?.let {
                            enterZone(it, showLoading = true)
                            return
                        }
                    }
                }
            }
        }

        // Living Town NPCs AI (proximity greeting, guard patrol, day/night routine, quest awareness)
        for (npc in livingNpcs) {
            val dPlayer = hypot(playerX - npc.x, playerY - npc.y)
            val isMaster = npc.spriteType >= 100
            if (npc.chatTimer > 0f) {
                npc.chatTimer -= dt
                if (npc.chatTimer <= 0f) npc.chatText = null
            } else if (dPlayer < 120f && Random.nextInt(1000) < 12) {
                val greet = when {
                    isMaster -> "Train hard, ${profile.name}! Tap ACT for my trial."
                    npc.role.contains("Guard") && soundEngine.isNight -> "Stay alert, ${profile.name}! Night beasts prowl outside."
                    npc.role.contains("Guard") -> "All clear in ${currentZoneId.title}, ${profile.name}."
                    weatherMode != WeatherMode.CLEAR -> "Great weather for crops — no watering needed!"
                    else -> "Greetings, ${profile.name}! Tap ACT if you need a task."
                }
                npc.chatText = greet
                npc.chatTimer = 3.6f
            } else if (Random.nextInt(1000) < 3) {
                val lines = listOf(
                    "Welcome to ${currentZoneId.title}!",
                    "Market prices shift every hour—buy low, sell high!",
                    "Plant Moonleaf & Bloodroot to brew healing potions!",
                    "Watch for Shooting Stars & Merchant Caravans!",
                    "Spell Books unlock blazing Inferno & Frost magic!"
                )
                npc.chatText = lines.random()
                npc.chatTimer = 3.4f
            }

            // Ensure NPC never stays stuck inside a building or wall
            if (!canNpcMoveTo(npc.x, npc.y)) {
                val tx = (npc.homeX / tileSize).toInt().coerceIn(2, mapCols - 3)
                val ty = (npc.homeY / tileSize).toInt().coerceIn(2, mapRows - 3)
                for (rad in 1..4) {
                    var fixed = false
                    for (oy in -rad..rad) {
                        for (ox in -rad..rad) {
                            val cx = (tx + ox) * tileSize
                            val cy = (ty + oy) * tileSize
                            if (canNpcMoveTo(cx, cy)) {
                                npc.x = cx; npc.y = cy; fixed = true; break
                            }
                        }
                        if (fixed) break
                    }
                    if (fixed) break
                }
            }
            val isGuard = npc.role.contains("Guard") || npc.role.contains("Captain") || npc.role.contains("Sentry")
            val maxWander = when {
                isMaster -> 95f
                soundEngine.isNight && !isGuard -> 220f
                isGuard -> 540f
                else -> 660f
            }
            if (dPlayer < 105f) {
                // Pause & face the player respectfully when nearby
                npc.vx = 0f; npc.vy = 0f
                if (abs(playerX - npc.x) > 4f) npc.facingX = if (playerX >= npc.x) 1f else -1f
            } else {
                npc.moveTimer -= dt
                if (npc.moveTimer <= 0f) {
                    npc.moveTimer = if (isMaster) 2.8f else (2.2f + Random.nextFloat() * 3.4f)
                    val moveChance = if (isMaster) 28 else if (soundEngine.isNight && !isGuard) 42 else 82
                    if (Random.nextInt(100) < moveChance) {
                        val distHome = hypot(npc.x - npc.homeX, npc.y - npc.homeY)
                        val ang = if (distHome > maxWander) {
                            kotlin.math.atan2(npc.homeY - npc.y, npc.homeX - npc.x) + (Random.nextFloat() - 0.5f) * 0.6f
                        } else {
                            Random.nextFloat() * 6.283f
                        }
                        val spd = if (isGuard) 62f else 46f
                        npc.vx = kotlin.math.cos(ang) * spd
                        npc.vy = kotlin.math.sin(ang) * spd
                        if (abs(npc.vx) > 4f) npc.facingX = if (npc.vx >= 0f) 1f else -1f
                    } else {
                        npc.vx = 0f; npc.vy = 0f
                    }
                }
            }
            if (npc.vx != 0f || npc.vy != 0f) {
                val nx = npc.x + npc.vx * dt
                val ny = npc.y + npc.vy * dt
                var moved = false
                if (hypot(nx - npc.homeX, npc.y - npc.homeY) <= maxWander + 80f && canNpcMoveTo(nx, npc.y)) {
                    npc.x = nx; moved = true
                } else {
                    npc.vx = 0f
                }
                if (hypot(npc.x - npc.homeX, ny - npc.homeY) <= maxWander + 80f && canNpcMoveTo(npc.x, ny)) {
                    npc.y = ny; moved = true
                } else {
                    npc.vy = 0f
                }
                if (moved) {
                    npc.walkPhase += dt * (if (isGuard) 8.5f else 7.2f)
                } else {
                    // Pick a fresh clear direction immediately instead of bouncing into walls
                    npc.moveTimer = 0.05f
                }
            }
        }

        if (globalNotifTimer > 0f) globalNotifTimer = (globalNotifTimer - dt).coerceAtLeast(0f)
        if (attackTimer > 0f) attackTimer -= dt
        if (attackCooldown > 0f) attackCooldown -= dt
        if (magicTimer > 0f) magicTimer -= dt
        if (magicCooldown > 0f) magicCooldown -= dt
        if (furyBuffTimer > 0f) furyBuffTimer -= dt
        if (comboWindowTimer > 0f) {
            comboWindowTimer -= dt
            if (comboWindowTimer <= 0f) comboStep = 0
        }
        if (dodgeCooldown > 0f) dodgeCooldown = (dodgeCooldown - dt).coerceAtLeast(0f)
        if (dodgeIframesTimer > 0f) dodgeIframesTimer = (dodgeIframesTimer - dt).coerceAtLeast(0f)
        if (screenShakeTimer > 0f) screenShakeTimer = (screenShakeTimer - dt).coerceAtLeast(0f)
        for (i in 0..3) {
            if (skillCooldowns[i] > 0f) skillCooldowns[i] = (skillCooldowns[i] - dt).coerceAtLeast(0f)
        }

        val pIt = projectiles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            for (ti in (p.trailX.size - 1) downTo 1) {
                p.trailX[ti] = p.trailX[ti - 1]
                p.trailY[ti] = p.trailY[ti - 1]
            }
            p.trailX[0] = p.x
            p.trailY[0] = p.y
            if (p.trailCount < p.trailX.size) p.trailCount++

            // Smart MMORPG Auto-Aim Homing Steering for Range & Magic projectiles
            if (!p.isEnemy && p.homingStrength > 0f && p.targetEnemyId != null) {
                val target = synchronized(this) { enemies.firstOrNull { it.id == p.targetEnemyId } }
                if (target != null && target.id !in p.hitIds) {
                    val td = hypot(target.x - p.x, target.y - p.y).coerceAtLeast(1f)
                    if (td < 520f) {
                        val desiredVx = ((target.x - p.x) / td) * p.speed
                        val desiredVy = ((target.y - p.y) / td) * p.speed
                        val steer = (p.homingStrength * dt).coerceIn(0f, 0.45f)
                        p.vx += (desiredVx - p.vx) * steer
                        p.vy += (desiredVy - p.vy) * steer
                        val curSpd = hypot(p.vx, p.vy).coerceAtLeast(1f)
                        p.vx = (p.vx / curSpd) * p.speed
                        p.vy = (p.vy / curSpd) * p.speed
                    }
                }
            }

            val stepX = p.vx * dt
            val stepY = p.vy * dt
            p.x += stepX
            p.y += stepY
            p.traveledPx += hypot(stepX, stepY)
            p.life -= dt
            var removeProj = false
            if (p.isEnemy) {
                if (hypot(playerX - p.x, playerY - p.y) < 28f) {
                    if (dodgeIframesTimer > 0f) {
                        floatingTexts.add(FloatingText(playerX, playerY - 40f, "EVADED!", Color.CYAN))
                        activeVfx.add(VfxAnim(playerX, playerY, row = 3, size = 76f, duration = 0.25f, useCombatSlashVfx = true, fixedCell = 15))
                    } else {
                        val dwarfFlat = if (profile.race == Race.DWARF) 3 else 0
                        val blocked = profile.race == Race.DWARF && Random.nextInt(100) < 20
                        val rawTaken = (p.damage - effectiveDefense() - dwarfFlat).coerceAtLeast(1)
                        val dmgTaken = if (blocked) (rawTaken * 0.45f).toInt().coerceAtLeast(1) else rawTaken
                        playerHp -= dmgTaken
                        if (blocked) {
                            soundEngine.playSfx("SHIELD_BLOCK")
                            activeVfx.add(VfxAnim(playerX, playerY, row = 2, size = 84f, duration = 0.30f, useRaceAuraVfx = true, fixedCell = 9))
                            floatingTexts.add(FloatingText(playerX, playerY - 38f, "BLOCKED -$dmgTaken", Color.rgb(120, 200, 255)))
                        } else {
                            soundEngine.playSfx(hurtVoiceSfx())
                            activeVfx.add(VfxAnim(playerX, playerY, row = 2, useEnvSheet = false, size = 68f, duration = 0.25f))
                            floatingTexts.add(FloatingText(playerX, playerY - 35f, "-$dmgTaken HP", Color.RED))
                        }
                        if (playerHp <= 0) handlePlayerDeath("Slain by enemy projectile")
                    }
                    removeProj = true
                }
            } else {
                synchronized(this) {
                    for (e in enemies.toList()) {
                        if (e.id in p.hitIds) continue
                        val hitRadius = if (e.isEventBoss) 60f else 46f
                        if (hypot(e.x - p.x, e.y - p.y) < hitRadius) {
                            p.hitIds.add(e.id)
                            soundEngine.playSfx(if (p.isCrit) "CRIT_HIT" else if (p.style == 1) "MAGIC_HIT" else "ARROW_HIT")
                            damageEnemy(e, p.damage, p.vx, p.vy, isCrit = p.isCrit, armorPierce = p.armorPierce, statusType = p.statusType)
                            if (p.isCrit) {
                                activeVfx.add(VfxAnim(e.x, e.y, row = 3, size = 88f, duration = 0.28f, useCombatSlashVfx = true, fixedCell = 12))
                            } else {
                                activeVfx.add(VfxAnim(p.x, p.y, row = 1, useEnvSheet = false, size = 60f, duration = 0.22f))
                            }
                            if (p.pierceLeft > 0) {
                                p.pierceLeft--
                            } else {
                                removeProj = true
                            }
                            break
                        }
                    }
                }
            }
            if (removeProj || p.life <= 0f || p.traveledPx >= p.maxRangePx || isBlocked(p.x, p.y)) {
                pIt.remove()
            }
        }

        synchronized(this) {
            for (e in enemies.toList()) {
                val distP = hypot(e.x - playerX, e.y - playerY)
                if (!e.isEventBoss && distP > viewRadiusPx * 2.1f) {
                    val rtx = ((playerX / tileSize).toInt() + Random.nextInt(-10, 11)).coerceIn(4, mapCols - 5)
                    val rty = ((playerY / tileSize).toInt() + Random.nextInt(-8, 9)).coerceIn(4, mapRows - 5)
                    if (!currentZoneId.isTown && !WorldGenerator.isSolidTile(worldMap[rty][rtx])) {
                        enemies.remove(e)
                        enemies.add(WorldGenerator.spawnZoneMonster(e.id, rtx, rty, currentZoneId))
                    }
                    continue
                }
                if (distP > viewRadiusPx * 1.25f) continue
                if (e.attackCooldown > 0f) e.attackCooldown -= dt
                if (e.skillCooldown > 0f) e.skillCooldown -= dt
                if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)
                if (abs(e.vxKnock) > 2f || abs(e.vyKnock) > 2f) {
                    val kx = e.x + e.vxKnock * dt
                    val ky = e.y + e.vyKnock * dt
                    if (!isBlocked(kx, e.y)) e.x = kx
                    if (!isBlocked(e.x, ky)) e.y = ky
                    e.vxKnock *= 0.85f
                    e.vyKnock *= 0.85f
                }

                // Monster Passive: Slime Gelatinous Regen
                if (e.type == 0 && e.hp in 1 until e.maxHp && Random.nextInt(1000) < 12) {
                    e.hp = (e.hp + 1).coerceAtMost(e.maxHp)
                }

                if (e.animTimer > 0f) {
                    e.animTimer = (e.animTimer - dt).coerceAtLeast(0f)
                }
                val dist = hypot(playerX - e.x, playerY - e.y)
                val distFromSpawn = hypot(e.x - e.spawnX, e.y - e.spawnY)
                if (!e.aggroed && dist < (if (e.isEventBoss) 360f else 255f)) {
                    e.aggroed = true
                }
                if (e.aggroed && !e.isEventBoss && distFromSpawn > 580f) {
                    e.aggroed = false
                }

                // Telegraphed MMORPG Skill Hitbox Resolution (Circle, Cone Cleave, Line Dash/Beam)
                if (e.telegraphTimer > 0f) {
                    e.telegraphTimer -= dt
                    e.animState = 2 // Windup/Charge animation frame
                    if (e.telegraphTimer <= 0f) {
                        e.animState = 3 // Strike/Attack animation frame
                        e.animTimer = 0.42f
                        val skillSfx = when (e.id) {
                            "boss_meadows" -> "SLIME_BOUNCE"
                            "boss_frost" -> "ICE_SHATTER"
                            "boss_20" -> "VOID_BEAM"
                            "boss_demon_lord" -> "HELLFIRE_METEOR"
                            else -> if (e.isEventBoss) "BOSS_ROAR" else "MONSTER_SKILL"
                        }
                        soundEngine.playSfx(skillSfx)

                        // Execute shape-specific movement & VFX
                        val hitPlayer = when (e.telegraphShape) {
                            1 -> { // Cone Cleave (84-deg frontal arc)
                                val coneVfxX = e.telegraphX + kotlin.math.cos(e.telegraphAngle) * (e.telegraphRadius * 0.55f)
                                val coneVfxY = e.telegraphY + kotlin.math.sin(e.telegraphAngle) * (e.telegraphRadius * 0.55f)
                                activeVfx.add(VfxAnim(coneVfxX, coneVfxY, row = 0, useEnvSheet = false, size = e.telegraphRadius * 1.1f, duration = 0.38f))
                                val dToP = hypot(playerX - e.telegraphX, playerY - e.telegraphY)
                                val pAng = kotlin.math.atan2(playerY - e.telegraphY, playerX - e.telegraphX)
                                var diff = pAng - e.telegraphAngle
                                while (diff > Math.PI) diff -= (2.0 * Math.PI).toFloat()
                                while (diff < -Math.PI) diff += (2.0 * Math.PI).toFloat()
                                dToP <= e.telegraphRadius && abs(diff) <= 0.74f
                            }
                            2 -> { // Line Dash / Piercing Beam
                                val dirX = kotlin.math.cos(e.telegraphAngle)
                                val dirY = kotlin.math.sin(e.telegraphAngle)
                                if (e.id == "boss_goblins" || e.id == "boss_frost" || e.type == 1) {
                                    val dashStep = (e.telegraphRadius * 0.7f).coerceAtMost(150f)
                                    val tx = e.x + dirX * dashStep
                                    val ty = e.y + dirY * dashStep
                                    if (!isBlocked(tx, ty) && !WorldGenerator.isInsideAnyTownPx(tx, ty, towns, margin = 1)) {
                                        e.x = tx; e.y = ty
                                    }
                                }
                                val midX = e.telegraphX + dirX * (e.telegraphRadius * 0.5f)
                                val midY = e.telegraphY + dirY * (e.telegraphRadius * 0.5f)
                                activeVfx.add(VfxAnim(midX, midY, row = 1, useEnvSheet = false, size = 135f, duration = 0.36f))
                                val pxRel = playerX - e.telegraphX
                                val pyRel = playerY - e.telegraphY
                                val proj = (pxRel * dirX + pyRel * dirY).coerceIn(0f, e.telegraphRadius)
                                val closestX = e.telegraphX + dirX * proj
                                val closestY = e.telegraphY + dirY * proj
                                hypot(playerX - closestX, playerY - closestY) <= 44f
                            }
                            else -> { // Circle AoE Slam / Nova / Meteor
                                if (e.id == "boss_meadows") {
                                    if (!isBlocked(e.telegraphX, e.telegraphY) && !WorldGenerator.isInsideAnyTownPx(e.telegraphX, e.telegraphY, towns, margin = 1)) {
                                        e.x = e.telegraphX; e.y = e.telegraphY
                                    }
                                }
                                activeVfx.add(VfxAnim(e.telegraphX, e.telegraphY, row = 1, useEnvSheet = false, size = e.telegraphRadius * 1.55f, duration = 0.45f))
                                hypot(playerX - e.telegraphX, playerY - e.telegraphY) <= e.telegraphRadius
                            }
                        }

                        if (hitPlayer) {
                            if (dodgeIframesTimer > 0f) {
                                floatingTexts.add(FloatingText(playerX, playerY - 42f, "EVADED!", Color.CYAN))
                                activeVfx.add(VfxAnim(playerX, playerY, row = 3, size = 84f, duration = 0.28f, useCombatSlashVfx = true, fixedCell = 15))
                            } else if (profile.race == Race.BEAST_HUMAN && Random.nextInt(100) < 15) {
                                floatingTexts.add(FloatingText(playerX, playerY - 38f, "DODGED!", Color.CYAN))
                            } else {
                                val dwarfFlat = if (profile.race == Race.DWARF) 3 else 0
                                val isCrit = Random.nextInt(100) < e.critChance
                                val mult = (if (e.isEventBoss) 1.38f else 1.18f) * (if (e.enraged) 1.18f else 1f) * (if (isCrit) 1.4f else 1f)
                                val slamDmg = ((e.atk * mult).toInt() - effectiveDefense() - dwarfFlat).coerceAtLeast(3)
                                playerHp -= slamDmg
                                soundEngine.playSfx(hurtVoiceSfx())
                                val label = if (isCrit) "-$slamDmg CRIT!" else "-$slamDmg SKILL!"
                                floatingTexts.add(FloatingText(playerX, playerY - 45f, label, if (e.isEventBoss) Color.MAGENTA else Color.rgb(255, 130, 80), 1.75f))
                                // Dread Lich Vaelor: Soul Harvest life-steal
                                if (e.id == "boss_30") {
                                    val healAmt = (slamDmg * 3).coerceAtLeast(25)
                                    e.hp = (e.hp + healAmt).coerceAtMost(e.maxHp)
                                    floatingTexts.add(FloatingText(e.x, e.y - 68f, "+$healAmt Soul Harvest", Color.rgb(190, 120, 255)))
                                }
                                if (playerHp <= 0) handlePlayerDeath("Defeated by ${e.name}")
                            }
                        }
                    }
                }

                // MMORPG Boss Leash / Tether if pulled too far from lair
                if (e.isEventBoss && e.aggroed && hypot(e.x - e.spawnX, e.y - e.spawnY) > 760f) {
                    e.x = e.spawnX; e.y = e.spawnY
                    e.aggroed = false
                    e.telegraphTimer = 0f
                    e.hp = (e.hp + (e.maxHp * 0.10f).toInt()).coerceAtMost(e.maxHp)
                    floatingTexts.add(FloatingText(e.x, e.y - 68f, "${e.name} returned to lair!", Color.rgb(255, 195, 90), 2.0f))
                    continue
                }

                // MMORPG 3-Phase Boss Mechanics (Phase 2 at 60% HP, Phase 3 Cataclysm + Adds at 25% HP)
                if (e.isEventBoss && e.hp < (e.maxHp * 0.60f).toInt() && !e.enraged) {
                    e.enraged = true
                    e.animState = 3
                    e.animTimer = 0.65f
                    soundEngine.playSfx("BOSS_PHASE2")
                    activeVfx.add(VfxAnim(e.x, e.y, row = 0, useEnvSheet = false, size = 210f, duration = 0.65f, useSkillVfx = true))
                    val p2Text = if (e.id == "boss_demon_lord") "MALAKOR PHASE 2: ASCENDED INFERNO!" else "${e.name} PHASE 2: ENRAGED!"
                    floatingTexts.add(FloatingText(e.x, e.y - 78f, p2Text, Color.rgb(255, 110, 60), 2.3f))
                }
                if (e.isEventBoss && e.hp < (e.maxHp * 0.25f).toInt() && !e.summonedMinions && !currentZoneId.isTown) {
                    e.summonedMinions = true
                    soundEngine.playSfx("BOSS_ROAR")
                    floatingTexts.add(FloatingText(e.x, e.y - 88f, "${e.name} PHASE 3: DESPERATION!", Color.RED, 2.4f))
                    repeat(2) { mIdx ->
                        val sx = ((e.x / tileSize).toInt() + if (mIdx == 0) -2 else 2).coerceIn(3, mapCols - 4)
                        val sy = (e.y / tileSize).toInt().coerceIn(3, mapRows - 4)
                        enemies.add(WorldGenerator.spawnZoneMonster("bm_${System.currentTimeMillis()}_$mIdx", sx, sy, currentZoneId).apply { aggroed = true })
                    }
                }

                if (!e.aggroed) {
                    e.patrolTimer -= dt
                    if (e.patrolTimer <= 0f) {
                        e.patrolTimer = 1.8f + Random.nextFloat() * 2.2f
                        if (Random.nextInt(100) < 55) {
                            val ang = Random.nextFloat() * 6.283f
                            e.patrolDx = kotlin.math.cos(ang)
                            e.patrolDy = kotlin.math.sin(ang)
                            if (abs(e.patrolDx) > 0.1f) e.facingX = if (e.patrolDx >= 0f) 1f else -1f
                        } else {
                            e.patrolDx = 0f; e.patrolDy = 0f
                        }
                    }
                    if (e.patrolDx != 0f || e.patrolDy != 0f) {
                        val px = e.x + e.patrolDx * 36f * dt
                        val py = e.y + e.patrolDy * 36f * dt
                        if (hypot(px - e.spawnX, py - e.spawnY) < 170f && !isBlocked(px, py)) {
                            e.x = px; e.y = py
                            e.walkPhase += dt * 5f
                            if (e.animTimer <= 0f && e.telegraphTimer <= 0f) e.animState = 1
                        } else {
                            e.patrolDx = -e.patrolDx; e.patrolDy = -e.patrolDy
                        }
                    } else if (e.animTimer <= 0f && e.telegraphTimer <= 0f) {
                        e.animState = 0
                    }
                    continue
                }

                // Monster & Boss Active Combat Skills (MMORPG Telegraphs + Projectiles)
                if (dist in 48f..340f && e.skillCooldown <= 0f && e.telegraphTimer <= 0f) {
                    e.skillCooldown = if (e.isEventBoss) (if (e.summonedMinions) 2.1f else if (e.enraged) 2.6f else 3.4f) else 4.6f
                    val dx = (playerX - e.x) / dist
                    val dy = (playerY - e.y) / dist
                    val angleToPlayer = kotlin.math.atan2(dy, dx)
                    e.facingX = if (dx >= 0f) 1f else -1f
                    e.skillIndex++

                    if (e.isEventBoss) {
                        val useSecondary = (e.skillIndex % 2 == 0)
                        val activeSkill = if (useSecondary && e.secondarySkillName.isNotEmpty()) e.secondarySkillName else e.skillName
                        floatingTexts.add(FloatingText(e.x, e.y - 68f, "$activeSkill!", Color.rgb(255, 115, 95), 1.5f))
                        soundEngine.playSfx("MONSTER_CHARGE")
                        when (e.id) {
                            "boss_meadows" -> {
                                if (!useSecondary) {
                                    for (ang in listOf(-0.32f, 0f, 0.32f)) {
                                        val rx = dx * kotlin.math.cos(ang) - dy * kotlin.math.sin(ang)
                                        val ry = dx * kotlin.math.sin(ang) + dy * kotlin.math.cos(ang)
                                        projectiles.add(Projectile(e.x, e.y, rx * 280f, ry * 280f, e.atk, Color.rgb(100, 230, 120), 1.35f, isEnemy = true, style = 2))
                                    }
                                    e.animState = 3; e.animTimer = 0.4f
                                } else {
                                    e.telegraphShape = 0; e.telegraphRadius = 125f; e.telegraphDuration = 0.95f; e.telegraphTimer = 0.95f
                                    e.telegraphX = playerX; e.telegraphY = playerY
                                }
                            }
                            "boss_10" -> {
                                if (!useSecondary) {
                                    for (ang in listOf(-0.42f, -0.21f, 0f, 0.21f, 0.42f)) {
                                        val rx = dx * kotlin.math.cos(ang) - dy * kotlin.math.sin(ang)
                                        val ry = dx * kotlin.math.sin(ang) + dy * kotlin.math.cos(ang)
                                        projectiles.add(Projectile(e.x, e.y, rx * 330f, ry * 330f, e.atk, Color.rgb(120, 235, 90), 1.4f, isEnemy = true, style = 2))
                                    }
                                    e.animState = 3; e.animTimer = 0.4f
                                } else {
                                    e.telegraphShape = 0; e.telegraphRadius = 145f; e.telegraphDuration = 1.0f; e.telegraphTimer = 1.0f
                                    e.telegraphX = playerX; e.telegraphY = playerY
                                }
                            }
                            "boss_goblins" -> {
                                if (!useSecondary) {
                                    e.telegraphShape = 2; e.telegraphRadius = 225f; e.telegraphAngle = angleToPlayer
                                    e.telegraphDuration = 0.85f; e.telegraphTimer = 0.85f
                                    e.telegraphX = e.x; e.telegraphY = e.y
                                } else {
                                    e.telegraphShape = 0; e.telegraphRadius = 145f; e.telegraphDuration = 0.9f; e.telegraphTimer = 0.9f
                                    e.telegraphX = e.x; e.telegraphY = e.y
                                }
                            }
                            "boss_20" -> {
                                if (!useSecondary) {
                                    e.telegraphShape = 2; e.telegraphRadius = 275f; e.telegraphAngle = angleToPlayer
                                    e.telegraphDuration = 0.9f; e.telegraphTimer = 0.9f
                                    e.telegraphX = e.x; e.telegraphY = e.y
                                } else {
                                    for (k in 0 until 8) {
                                        val a = (k * Math.PI / 4.0).toFloat()
                                        projectiles.add(Projectile(e.x, e.y, kotlin.math.cos(a) * 330f, kotlin.math.sin(a) * 330f, e.atk, Color.CYAN, 1.45f, isEnemy = true, style = 1))
                                    }
                                    e.animState = 3; e.animTimer = 0.42f
                                }
                            }
                            "boss_frost" -> {
                                if (!useSecondary) {
                                    e.telegraphShape = 1; e.telegraphRadius = 160f; e.telegraphAngle = angleToPlayer
                                    e.telegraphDuration = 0.95f; e.telegraphTimer = 0.95f
                                    e.telegraphX = e.x; e.telegraphY = e.y
                                } else {
                                    e.telegraphShape = 2; e.telegraphRadius = 240f; e.telegraphAngle = angleToPlayer
                                    e.telegraphDuration = 0.85f; e.telegraphTimer = 0.85f
                                    e.telegraphX = e.x; e.telegraphY = e.y
                                }
                            }
                            "boss_30" -> {
                                if (!useSecondary) {
                                    for (k in 0 until 8) {
                                        val a = (k * Math.PI / 4.0).toFloat()
                                        projectiles.add(Projectile(e.x, e.y, kotlin.math.cos(a) * 320f, kotlin.math.sin(a) * 320f, (e.atk * 1.1f).toInt(), Color.MAGENTA, 1.5f, isEnemy = true, style = 1))
                                    }
                                    e.animState = 3; e.animTimer = 0.45f
                                } else {
                                    e.telegraphShape = 0; e.telegraphRadius = 150f; e.telegraphDuration = 1.0f; e.telegraphTimer = 1.0f
                                    e.telegraphX = playerX; e.telegraphY = playerY
                                }
                            }
                            else -> { // Demon Lord Malakor (Phase 1 & Phase 2 Enraged!)
                                if (e.enraged && e.skillIndex % 3 == 0) {
                                    floatingTexts.add(FloatingText(e.x, e.y - 84f, "HELLFIRE CATACLYSM!", Color.rgb(255, 80, 40), 1.8f))
                                    e.telegraphShape = 0; e.telegraphRadius = 175f; e.telegraphDuration = 1.05f; e.telegraphTimer = 1.05f
                                    e.telegraphX = playerX; e.telegraphY = playerY
                                    for (k in 0 until 10) {
                                        val a = (k * Math.PI / 5.0).toFloat()
                                        projectiles.add(Projectile(e.x, e.y, kotlin.math.cos(a) * 340f, kotlin.math.sin(a) * 340f, (e.atk * 1.1f).toInt(), Color.rgb(255, 90, 40), 1.55f, isEnemy = true, style = 1))
                                    }
                                } else if (!useSecondary) {
                                    e.telegraphShape = 1; e.telegraphRadius = 185f; e.telegraphAngle = angleToPlayer
                                    e.telegraphDuration = 0.9f; e.telegraphTimer = 0.9f
                                    e.telegraphX = e.x; e.telegraphY = e.y
                                } else {
                                    e.telegraphShape = 0; e.telegraphRadius = 155f; e.telegraphDuration = 0.95f; e.telegraphTimer = 0.95f
                                    e.telegraphX = playerX; e.telegraphY = playerY
                                }
                            }
                        }
                    } else if (!e.isHuntable) {
                        // Regular Monsters: Telegraphed Skills + Projectiles
                        when (e.type) {
                            0 -> { // Slime: Acid Splash AoE + Spit
                                e.telegraphShape = 0; e.telegraphRadius = 78f; e.telegraphDuration = 0.8f; e.telegraphTimer = 0.8f
                                e.telegraphX = playerX; e.telegraphY = playerY
                                projectiles.add(Projectile(e.x, e.y, dx * 260f, dy * 260f, (e.atk * 0.9f).toInt(), Color.GREEN, 1.1f, isEnemy = true, style = 2))
                            }
                            1 -> { // Goblin: Dagger Lunge Line Dash
                                e.telegraphShape = 2; e.telegraphRadius = 140f; e.telegraphAngle = angleToPlayer
                                e.telegraphDuration = 0.7f; e.telegraphTimer = 0.7f
                                e.telegraphX = e.x; e.telegraphY = e.y
                                floatingTexts.add(FloatingText(e.x, e.y - 42f, "Dagger Lunge!", Color.rgb(255, 180, 90)))
                            }
                            2 -> { // Skeleton / Demon Knight: Bone Cleave Cone + Bone Volley
                                e.telegraphShape = 1; e.telegraphRadius = 110f; e.telegraphAngle = angleToPlayer
                                e.telegraphDuration = 0.75f; e.telegraphTimer = 0.75f
                                e.telegraphX = e.x; e.telegraphY = e.y
                                projectiles.add(Projectile(e.x, e.y, dx * 340f, dy * 340f, e.atk, Color.WHITE, 1.2f, isEnemy = true, style = 3))
                            }
                            else -> { // Crystal / Abyssal Wraith: Prism Beam Line + Orb
                                e.telegraphShape = 2; e.telegraphRadius = 220f; e.telegraphAngle = angleToPlayer
                                e.telegraphDuration = 0.8f; e.telegraphTimer = 0.8f
                                e.telegraphX = e.x; e.telegraphY = e.y
                                projectiles.add(Projectile(e.x, e.y, dx * 380f, dy * 380f, (e.atk * 1.15f).toInt(), Color.CYAN, 1.3f, isEnemy = true, style = 1))
                            }
                        }
                    }
                }

                // Status Effects (Bleed, Burn, Chill, Stun)
                if (e.chillTimer > 0f) e.chillTimer = (e.chillTimer - dt).coerceAtLeast(0f)
                if (e.burnTimer > 0f) e.burnTimer = (e.burnTimer - dt).coerceAtLeast(0f)
                if (e.bleedTimer > 0f || e.burnTimer > 0f) {
                    if (e.bleedTimer > 0f) e.bleedTimer = (e.bleedTimer - dt).coerceAtLeast(0f)
                    e.bleedTickTimer -= dt
                    if (e.bleedTickTimer <= 0f) {
                        e.bleedTickTimer = 0.85f
                        val dotDmg = (if (e.bleedTimer > 0f) e.bleedDmg.coerceAtLeast(4) else 0) + (if (e.burnTimer > 0f) (4 + playerLevel / 2) else 0)
                        if (dotDmg > 0) {
                            soundEngine.playSfx("BLEED_TICK")
                            damageEnemy(e, dotDmg, isDot = true)
                            if (e.hp <= 0) continue
                        }
                    }
                }
                if (e.stunTimer > 0f) {
                    e.stunTimer = (e.stunTimer - dt).coerceAtLeast(0f)
                    if (!e.isEventBoss) e.telegraphTimer = 0f
                    e.basicWindupTimer = 0f
                    e.animState = 0
                    continue
                }

                // Monster Basic Attack Windup -> Strike with Slash VFX!
                if (e.basicWindupTimer > 0f) {
                    e.basicWindupTimer -= dt
                    e.animState = 2
                    if (e.basicWindupTimer <= 0f) {
                        e.animState = 3
                        e.animTimer = 0.32f
                        e.attackCooldown = (if (e.enraged) 0.90f else 1.15f) * (if (e.chillTimer > 0f) 1.35f else 1f)
                        val mSlashCell = when {
                            e.type == 1 -> 13 // Goblin Dagger Swipe
                            e.type == 2 -> 14 // Skeleton Bone Cleave
                            e.type == 3 -> 15 // Wraith Abyssal Claw
                            else -> 12 // Slime Acid Splat
                        }
                        val ang = kotlin.math.atan2(playerY - e.y, playerX - e.x)
                        val sx = e.x + kotlin.math.cos(ang) * 28f
                        val sy = e.y + kotlin.math.sin(ang) * 28f
                        if (!e.isHuntable) {
                            activeVfx.add(VfxAnim(sx, sy, row = 3, size = 76f, duration = 0.28f, useRaceAuraVfx = true, fixedCell = mSlashCell))
                        }
                        if (dist <= 68f) {
                            if (dodgeIframesTimer > 0f) {
                                floatingTexts.add(FloatingText(playerX, playerY - 40f, "EVADED!", Color.CYAN))
                                activeVfx.add(VfxAnim(playerX, playerY, row = 3, size = 78f, duration = 0.26f, useCombatSlashVfx = true, fixedCell = 15))
                            } else if (profile.race == Race.BEAST_HUMAN && Random.nextInt(100) < 15) {
                                floatingTexts.add(FloatingText(playerX, playerY - 35f, "DODGED!", Color.CYAN))
                            } else {
                                val dwarfFlat = if (profile.race == Race.DWARF) 3 else 0
                                val blocked = profile.race == Race.DWARF && Random.nextInt(100) < 20
                                val monsterSfx = when {
                                    e.type == 20 -> "ANIMAL_RABBIT"
                                    e.type == 21 -> "ANIMAL_DEER"
                                    e.type == 22 -> "ANIMAL_COW"
                                    e.type == 23 -> "ANIMAL_BOAR"
                                    e.isEventBoss || e.type in 10..12 -> "BOSS_ROAR"
                                    e.type == 3 -> "MONSTER_WRAITH"
                                    e.type == 2 -> "MONSTER_SKELETON"
                                    e.type == 1 -> "MONSTER_GOBLIN"
                                    else -> "MONSTER_SLIME"
                                }
                                soundEngine.playSfx(monsterSfx)
                                soundEngine.playSfx("MONSTER_BASIC_HIT")
                                val bossFury = if ((e.type == 11 || e.enraged) && e.hp < e.maxHp / 2) 1.28f else 1.0f
                                val isCrit = Random.nextInt(100) < e.critChance
                                val critMult = if (isCrit) 1.4f else 1.0f
                                val rawTaken = ((e.atk * bossFury * critMult).toInt() - effectiveDefense() - dwarfFlat).coerceAtLeast(1)
                                val dmgTaken = if (blocked) (rawTaken * 0.45f).toInt().coerceAtLeast(1) else rawTaken
                                playerHp -= dmgTaken
                                if (blocked) {
                                    soundEngine.playSfx("SHIELD_BLOCK")
                                    activeVfx.add(VfxAnim(playerX, playerY, row = 2, size = 84f, duration = 0.30f, useRaceAuraVfx = true, fixedCell = 9))
                                    floatingTexts.add(FloatingText(playerX, playerY - 38f, "BLOCKED -$dmgTaken", Color.rgb(120, 200, 255)))
                                } else {
                                    soundEngine.playSfx(hurtVoiceSfx())
                                    floatingTexts.add(FloatingText(playerX, playerY - 35f, if (isCrit) "-$dmgTaken CRIT!" else "-$dmgTaken HP", if (isCrit) Color.MAGENTA else Color.RED))
                                }
                                if (faintTimer > 0f && !hasBeenLootedThisFaint) stealOneWeightedItem(e.name)
                                if (playerHp <= 0) handlePlayerDeath("Defeated by ${e.name}")
                            }
                        }
                    }
                    continue
                }

                // Movement, Ranged Wraith Kiting & Basic Attack Trigger
                val chillMult = if (e.chillTimer > 0f) 0.65f else 1.0f
                if (e.telegraphTimer > 0f) {
                    // Hold ground briefly during windup telegraph so player can dodge!
                } else if (e.type == 3 && !e.isEventBoss && dist < 130f) {
                    // Crystal Wraith ranged kiting: step back to maintain casting range
                    val vx = (e.x - playerX) / dist.coerceAtLeast(1f)
                    val vy = (e.y - playerY) / dist.coerceAtLeast(1f)
                    e.facingX = if (playerX >= e.x) 1f else -1f
                    e.walkPhase += dt * 7f
                    if (e.animTimer <= 0f) e.animState = 1
                    val espeed = (75f + e.level * 1.4f) * chillMult
                    val nx = e.x + vx * espeed * dt
                    val ny = e.y + vy * espeed * dt
                    if (!isBlocked(nx, e.y) && !WorldGenerator.isInsideAnyTownPx(nx, e.y, towns, margin = 1)) e.x = nx
                    if (!isBlocked(e.x, ny) && !WorldGenerator.isInsideAnyTownPx(e.x, ny, towns, margin = 1)) e.y = ny
                } else if (dist < 480f && dist > (if (e.type == 3 && !e.isEventBoss) 210f else 48f)) {
                    val vx = (playerX - e.x) / dist
                    val vy = (playerY - e.y) / dist
                    if (abs(vx) > 0.1f) e.facingX = if (vx >= 0f) 1f else -1f
                    e.walkPhase += dt * 9f
                    if (e.animTimer <= 0f) e.animState = 1
                    val goblinBoost = if (e.type == 1 && e.hp < e.maxHp / 2) 1.25f else 1.0f
                    val enrageBoost = if (e.enraged) 1.30f else 1.0f
                    val espeed = ((72f + e.level * 1.6f) * goblinBoost * enrageBoost * chillMult).coerceAtMost(195f)
                    val nx = e.x + vx * espeed * dt
                    val ny = e.y + vy * espeed * dt
                    if (!isBlocked(nx, e.y) && !WorldGenerator.isInsideAnyTownPx(nx, e.y, towns, margin = 1)) e.x = nx
                    if (!isBlocked(e.x, ny) && !WorldGenerator.isInsideAnyTownPx(e.x, ny, towns, margin = 1)) e.y = ny
                } else if (dist <= 54f && e.attackCooldown <= 0f) {
                    e.facingX = if (playerX >= e.x) 1f else -1f
                    e.basicWindupTimer = if (e.isHuntable) 0.18f else 0.26f
                }
                e.frame = ((System.currentTimeMillis() / 220) % 4).toInt()
            }
        }

        val it = floatingTexts.iterator()
        while (it.hasNext()) {
            val ft = it.next()
            ft.y -= 34f * dt
            ft.life -= dt
            if (ft.life <= 0f) it.remove()
        }
    }

    private fun damageEnemy(
        e: LeveledEnemy,
        dmg: Int,
        kxDir: Float = 0f,
        kyDir: Float = 0f,
        isCrit: Boolean = false,
        armorPierce: Float = 0f,
        statusType: Int = 0,
        isDot: Boolean = false
    ) {
        // Crystal Wraith Passive: Arcane Phase (20% dodge on non-crit, non-DoT)
        if (!isDot && !isCrit && e.type == 3 && Random.nextInt(100) < 20) {
            floatingTexts.add(FloatingText(e.x, e.y - 34f, "PHASED!", Color.CYAN))
            return
        }
        e.aggroed = true
        val effDef = (e.def * (1f - armorPierce.coerceIn(0f, 0.9f)) * 0.45f).toInt()
        val defMitigated = (dmg - effDef).coerceAtLeast((dmg * 0.55f).toInt().coerceAtLeast(1))
        // Skeleton Passive: Bone Ward (20% block -> half damage)
        val finalDmg = if (e.type == 2 && Random.nextInt(100) < 20) {
            floatingTexts.add(FloatingText(e.x, e.y - 42f, "Bone Ward!", Color.LTGRAY))
            (defMitigated / 2).coerceAtLeast(1)
        } else defMitigated
        if (e.requiredWeaponId != null && equippedWeapon.id != e.requiredWeaponId) {
            val reqName = GearCatalog.relicWeapons.values.firstOrNull { it.id == e.requiredWeaponId }?.name ?: "Area Relic Weapon"
            floatingTexts.add(FloatingText(e.x, e.y - 45f, "Need $reqName!", Color.RED, 1.8f))
            return
        }
        e.hp -= finalDmg
        e.hitFlashTimer = 0.12f
        val kLen = hypot(kxDir, kyDir).coerceAtLeast(1f)
        if (!e.isEventBoss) {
            e.vxKnock = (kxDir / kLen) * 180f
            e.vyKnock = (kyDir / kLen) * 180f
        }
        // Boss Mossclaw Titan Passive: Barkskin Thorns (reflects 10% dmg)
        if (e.type == 10 && finalDmg >= 10) {
            val thorns = (finalDmg * 0.1f).toInt().coerceAtLeast(1)
            playerHp = (playerHp - thorns).coerceAtLeast(1)
            floatingTexts.add(FloatingText(playerX, playerY - 22f, "Thorns -$thorns", Color.rgb(150, 230, 100)))
        }
        if (!isDot) {
            soundEngine.playSfx(if (isCrit) "CRIT_HIT" else "HIT")
            val reactSfx = when {
                e.type == 20 -> "ANIMAL_RABBIT"
                e.type == 21 -> "ANIMAL_DEER"
                e.type == 22 -> "ANIMAL_COW"
                e.type == 23 -> "ANIMAL_BOAR"
                e.isEventBoss || e.type in 10..12 -> "BOSS_ROAR"
                e.type == 3 -> "MONSTER_WRAITH"
                e.type == 2 -> "MONSTER_SKELETON"
                e.type == 1 -> "MONSTER_GOBLIN"
                else -> "MONSTER_SLIME"
            }
            if (Random.nextInt(100) < 40) soundEngine.playSfx(reactSfx)
            activeVfx.add(VfxAnim(e.x, e.y, row = 3, useEnvSheet = true, size = 72f, duration = 0.28f))
            if (isCrit) {
                screenShakeTimer = 0.14f
                screenShakeAmp = 8.5f
                floatingTexts.add(FloatingText(e.x, e.y - 38f, "CRIT! -$finalDmg", Color.rgb(255, 215, 55), 1.6f))
            } else {
                floatingTexts.add(FloatingText(e.x, e.y - 30f, "-$finalDmg", Color.YELLOW))
            }
            when (statusType) {
                1 -> {
                    e.bleedTimer = 3.4f
                    e.bleedDmg = (finalDmg * 0.22f).toInt().coerceAtLeast(4)
                    activeVfx.add(VfxAnim(e.x, e.y, row = 3, size = 72f, duration = 0.26f, useCombatSlashVfx = true, fixedCell = 13))
                    floatingTexts.add(FloatingText(e.x, e.y - 52f, "BLEED!", Color.rgb(255, 75, 75)))
                }
                2 -> {
                    e.burnTimer = 3.2f
                    floatingTexts.add(FloatingText(e.x, e.y - 52f, "BURN!", Color.rgb(255, 145, 45)))
                }
                3 -> {
                    e.chillTimer = 3.0f
                    floatingTexts.add(FloatingText(e.x, e.y - 52f, "CHILL!", Color.rgb(120, 225, 255)))
                }
                4 -> {
                    if (!e.isEventBoss) {
                        e.stunTimer = 1.15f
                        soundEngine.playSfx("STUN_HIT")
                        activeVfx.add(VfxAnim(e.x, e.y - 32f, row = 2, size = 66f, duration = 0.55f, useRaceAuraVfx = true, fixedCell = 11))
                        floatingTexts.add(FloatingText(e.x, e.y - 54f, "STUNNED!", Color.rgb(255, 240, 80)))
                    }
                }
            }
        } else {
            floatingTexts.add(FloatingText(e.x, e.y - 26f, "-$finalDmg", Color.rgb(255, 110, 90), 0.9f))
        }
        if (e.hp <= 0) {
            if (lockedTargetId == e.id) lockedTargetId = null
            if (!e.isHuntable) {
                killRushTimer = 4.0f
            }
            if (profile.race == Race.ORC && !e.isHuntable) {
                val bloodHeal = (effectiveMaxHp() * 0.08f).toInt().coerceAtLeast(6)
                playerHp = (playerHp + bloodHeal).coerceAtMost(effectiveMaxHp())
                floatingTexts.add(FloatingText(playerX, playerY - 54f, "Bloodlust +$bloodHeal HP", Color.rgb(255, 100, 100)))
            }
            enemies.remove(e)
            val baseXp = if (e.isEventBoss) (85 + e.level * 28) else (18 + e.level * 8)
            val raceXp = if (profile.race == Race.HUMAN) 1.15f else 1.0f
            val totalXp = (baseXp * raceXp).toInt()
            val baseGold = if (e.isEventBoss) (65 + e.level * 18) else (7 + e.level * 3)
            val totalGold = if (profile.race == Race.BEAST_HUMAN) (baseGold * 1.5f).toInt() else baseGold
            val drop = if (e.isHuntable) MaterialType.RAW_MEAT else MaterialType.values().random()
            if (e.isHuntable) {
                if (e.type == 20) {
                    smallCarcasses++
                    floatingTexts.add(FloatingText(e.x, e.y - 72f, "+1 Rabbit Carcass (Bag)!", Color.rgb(255, 215, 145), 1.9f))
                } else {
                    val animalLabel = e.name.replace(" [Hunt]", "")
                    if (carriedCarcass == null) {
                        carriedCarcass = animalLabel
                        isDirty = true
                        soundEngine.playSfx("CARRY_HEAVY")
                        floatingTexts.add(FloatingText(e.x, e.y - 76f, "Carrying $animalLabel to House! (Bloody!)", Color.rgb(255, 115, 115), 2.3f))
                    } else {
                        materials[MaterialType.RAW_MEAT] = (materials[MaterialType.RAW_MEAT] ?: 0) + 2
                        isDirty = true
                        floatingTexts.add(FloatingText(e.x, e.y - 76f, "Already carrying $carriedCarcass! +2 Meat", Color.YELLOW, 1.9f))
                    }
                }
                val extraMeat = (mLevel(MasteryType.HUNTING) / 5)
                if (extraMeat > 0) materials[MaterialType.RAW_MEAT] = (materials[MaterialType.RAW_MEAT] ?: 0) + extraMeat
                gainMastery(MasteryType.HUNTING, 16)
            }

            val xpGain = totalXp
            val goldGain = totalGold

            if (profile.race == Race.BEAST_HUMAN) {
                materials[MaterialType.LEATHER] = (materials[MaterialType.LEATHER] ?: 0) + 1
                materials[MaterialType.SILK_FABRIC] = (materials[MaterialType.SILK_FABRIC] ?: 0) + 1
            }
            playerKills++
            storyKills++
            if (activeMasterTrialId != null) masterTrialKills++
            if (randomVillageQuestTarget > 0) randomVillageQuestKills++
            gold += goldGain
            val arrowDrop = if (!e.isHuntable) Random.nextInt(4, 12) else 0
            arrows += arrowDrop
            if (Random.nextInt(100) < 25) manaPotions++
            if (Random.nextInt(100) < 18) standardPotions++
            materials[drop] = (materials[drop] ?: 0) + (if (e.isEventBoss) 3 else 1)

            if (e.id == "boss_demon_lord") {
                demonLordDefeated = true
                bossKills++
                skillPoints += 3
                standardPotions += 3
                manaPotions += 3
                materials[MaterialType.MITHRIL_ORE] = (materials[MaterialType.MITHRIL_ORE] ?: 0) + 3
                soundEngine.playSfx("BOSS_DEFEAT")
                broadcastAchievement("defeated Demon Lord Malakor and saved Eldoria!")
                showRewardBanner("DEMON LORD DEFEATED!", "+$goldGain G, +$xpGain XP, +3 Skill Pts & Mythic Loot!", 3)
                playCutscene(20)
            } else if (e.isEventBoss) {
                bossKills++
                skillPoints += 1
                standardPotions += 2
                manaPotions += 2
                materials[MaterialType.MANA_CRYSTAL] = (materials[MaterialType.MANA_CRYSTAL] ?: 0) + 1
                soundEngine.playSfx("BOSS_DEFEAT")
                broadcastAchievement("defeated ${e.name}!")
                tryUnlockTitle("t_slayer")
                showRewardBanner("BOSS DEFEATED: ${e.name}", "+$goldGain G, +$xpGain XP, +1 SP & Boss Chest!", 2)
            } else if (playerKills >= 12) {
                tryUnlockTitle("t_hunter")
            }
            val arwMsg = if (arrowDrop > 0) ", +$arrowDrop Arw" else ""
            floatingTexts.add(FloatingText(e.x, e.y - 50f, "+$goldGain G, +$xpGain XP, +1 ${drop.displayName}$arwMsg", Color.GREEN, 1.7f))
            awardPlayerXp(xpGain)
            if (!currentZoneId.isTown && enemies.size < 18) {
                val tx = Random.nextInt(7, mapCols - 7)
                val ty = Random.nextInt(6, mapRows - 6)
                if (!WorldGenerator.isSolidTile(worldMap[ty][tx])) {
                    enemies.add(WorldGenerator.spawnZoneMonster("r_${System.currentTimeMillis()}", tx, ty, currentZoneId))
                }
            }
        }
    }

    private fun findBestAutoAimTarget(maxRange: Float): LeveledEnemy? = synchronized(this) {
        val currentLocked = lockedTargetId?.let { id ->
            enemies.firstOrNull { it.id == id && hypot(it.x - playerX, it.y - playerY) <= maxRange * 1.15f }
        }
        if (currentLocked != null) return currentLocked
        val hostiles = enemies.filter { !it.isHuntable && hypot(it.x - playerX, it.y - playerY) <= maxRange }
        val best = hostiles.minByOrNull { hypot(it.x - playerX, it.y - playerY) }
            ?: enemies.filter { hypot(it.x - playerX, it.y - playerY) <= maxRange }
                .minByOrNull { hypot(it.x - playerX, it.y - playerY) }
        lockedTargetId = best?.id
        best
    }

    private fun performDodge() {
        if (dodgeCooldown > 0f || sleepOverlayTimer > 0f || faintTimer > 0f || jailTimerSec > 0f) return
        val baseCd = if (profile.race == Race.BEAST_HUMAN) 1.2f else if (profile.race == Race.ELF) 1.35f else 1.65f
        dodgeCooldown = baseCd
        dodgeIframesTimer = 0.44f
        dashGlowTimer = 0.36f
        val (dx, dy) = if (abs(joyDx) > 0.1f || abs(joyDy) > 0.1f) {
            val len = hypot(joyDx, joyDy).coerceAtLeast(1f)
            (joyDx / len) to (joyDy / len)
        } else {
            when (playerDir) {
                1 -> 0f to -1f
                2 -> -1f to 0f
                3 -> 1f to 0f
                else -> 0f to 1f
            }
        }
        val dashDist = if (profile.race == Race.BEAST_HUMAN) 136f else 112f
        val steps = 5
        activeVfx.add(VfxAnim(playerX, playerY, row = 2, size = 76f, duration = 0.30f, useRaceAuraVfx = true, fixedCell = 10))
        for (s in 1..steps) {
            val nx = playerX + dx * (dashDist / steps)
            val ny = playerY + dy * (dashDist / steps)
            if (canPlayerMoveTo(nx, ny)) {
                playerX = nx; playerY = ny
            } else break
        }
        if (abs(dx) > 0.1f) facingX = if (dx >= 0f) 1f else -1f
        soundEngine.playSfx("DODGE_DASH")
        activeVfx.add(VfxAnim(playerX, playerY, row = 3, size = 84f, duration = 0.32f, useCombatSlashVfx = true, fixedCell = 15))
        if (profile.race == Race.BEAST_HUMAN || profile.race == Race.ELF) {
            ambushCritReady = true
            floatingTexts.add(FloatingText(playerX, playerY - 48f, "EVADE! CRIT READY", Color.CYAN))
        } else {
            floatingTexts.add(FloatingText(playerX, playerY - 44f, "DODGE!", Color.CYAN))
        }
    }

    private fun performAttack() {
        if (jailTimerSec > 0f) {
            val mins = (jailTimerSec / 60f).toInt()
            val secs = (jailTimerSec % 60f).toInt()
            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Imprisoned: ${mins}m ${secs}s left!", Color.RED))
            return
        }
        if (attackCooldown > 0f || sleepOverlayTimer > 0f || faintTimer > 0f) return

        // Advance 3-Hit MMORPG Combo Chain
        val curCombo = if (comboWindowTimer > 0f) comboStep else 0
        val isFinisher = (curCombo == 2)
        comboStep = (curCombo + 1) % 3
        comboWindowTimer = 1.45f
        val comboMult = when (curCombo) { 1 -> 1.15f; 2 -> 1.45f; else -> 1.0f }

        var isLowManaSpark = false
        val cost = equippedWeapon.resourceCost
        when (equippedWeapon.category) {
            WeaponCategory.CLOSE -> {
                if (energy < cost) {
                    soundEngine.playSfx("LOW_RESOURCE")
                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "LOW ENERGY! ($cost EN needed)", Color.rgb(255, 165, 80)))
                    return
                }
                energy = (energy - cost).coerceAtLeast(0f)
            }
            WeaponCategory.RANGE -> {
                if (arrows <= 0) {
                    soundEngine.playSfx("LOW_RESOURCE")
                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "OUT OF ARROWS! Craft or Buy Arrows", Color.rgb(255, 130, 90)))
                    return
                }
                arrows--
            }
            WeaponCategory.MAGICAL -> {
                if (profile.hasRestriction(Restriction.NO_MAGIC) || hasDebuff(DebuffType.MAGIC_JAM)) {
                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Cannot unleash Magic Weapon!", Color.RED))
                    return
                }
                if (playerMana < cost) {
                    // Modern MMO fallback: Basic Arcane Spark regenerates MP so Mages never get stuck
                    isLowManaSpark = true
                    playerMana = (playerMana + 6f).coerceAtMost(effectiveMaxMana().toFloat())
                } else {
                    playerMana = (playerMana - cost).coerceAtLeast(0f)
                }
            }
        }

        val speedRaceMult = when (profile.race) {
            Race.BEAST_HUMAN -> 0.72f
            Race.ELF -> if (equippedWeapon.category != WeaponCategory.CLOSE) 0.85f else 0.92f
            Race.DWARF -> 1.08f
            else -> 1.0f
        }
        val subSpeedMult = when (equippedWeapon.subType) {
            WeaponSubType.DAGGER -> 0.78f
            WeaponSubType.HAMMER, WeaponSubType.AXE -> 1.12f
            else -> 1.0f
        }
        attackTimer = 0.22f
        attackAnimLunge = if (isFinisher) 1.35f else 1.0f
        attackCooldown = ((0.33f - agiPoints * 0.007f) * speedRaceMult * subSpeedMult).coerceIn(0.16f, 0.42f)

        val critRate = 8 + (agiPoints / 2) +
            (if (isFinisher) 16 else 0) +
            (if (equippedWeapon.subType == WeaponSubType.DAGGER) 10 else 0) +
            (if (profile.race == Race.ELF && equippedWeapon.category == WeaponCategory.RANGE) 15 else 0) +
            (if (ambushCritReady) 100 else 0)
        val isCrit = Random.nextInt(100) < critRate
        ambushCritReady = false
        val critMult = if (isCrit) 1.6f else 1.0f

        val raceMult = GearCatalog.effectivePowerMultiplier(profile.race, equippedWeapon.ownerRace)
        val baseStat = if (equippedWeapon.category == WeaponCategory.MAGICAL) effectiveMagic() else effectiveAttack()
        val relicBoundPenalty = if (profile.hasRestriction(Restriction.RELIC_BOUND) && equippedWeapon == GearCatalog.starterWeaponFor(profile.race, profile.classPath)) 0.5f else 1.0f
        val sparkMult = if (isLowManaSpark) 0.55f else 1.0f
        val rawDmg = ((baseStat + equippedWeapon.baseDamage) * raceMult * activeTownAtkMult() * relicBoundPenalty * comboMult * critMult * sparkMult).toInt()
        val dmg = if (hasDebuff(DebuffType.DIZZY)) (rawDmg * 0.6f).toInt().coerceAtLeast(1) else rawDmg

        if (equippedWeapon.category == WeaponCategory.RANGE || equippedWeapon.category == WeaponCategory.MAGICAL) {
            val isMagic = equippedWeapon.category == WeaponCategory.MAGICAL
            val aimRange = equippedWeapon.rangePx * 1.22f
            val target = findBestAutoAimTarget(aimRange)
            val (dx, dy) = if (target != null) {
                val nd = hypot(target.x - playerX, target.y - playerY).coerceAtLeast(1f)
                val ux = (target.x - playerX) / nd
                val uy = (target.y - playerY) / nd
                facingX = if (ux >= 0f) 1f else -1f
                playerDir = if (abs(ux) >= abs(uy)) (if (ux >= 0f) 3 else 2) else (if (uy >= 0f) 0 else 1)
                ux to uy
            } else {
                when (playerDir) {
                    1 -> 0f to -1f
                    2 -> -1f to 0f
                    3 -> 1f to 0f
                    else -> 0f to 1f
                }
            }

            if (isMagic) {
                val sbIdx = activeSpellBookIdx.coerceIn(0, 3)
                val mSpeed = if (profile.race == Race.ELF) 620f else 560f
                val mCell = when (sbIdx) { 1 -> 9; 2 -> 10; 3 -> 11; else -> 8 }
                val mStatus = when {
                    sbIdx == 1 -> 2 // Burn
                    sbIdx == 2 || profile.race == Race.ELF -> 3 // Chill
                    else -> 0
                }
                val mColor = when (sbIdx) {
                    1 -> Color.rgb(255, 115, 45)
                    2 -> Color.rgb(110, 225, 255)
                    3 -> Color.rgb(255, 225, 95)
                    else -> Color.CYAN
                }
                magicTimer = 0.28f
                soundEngine.playSfx(if (isFinisher) "COMBO_FINISHER" else "MAGIC_CAST")
                activeVfx.add(VfxAnim(playerX, playerY, row = 2, useEnvSheet = false, size = 100f, duration = 0.28f))
                gainMastery(MasteryType.MAGIC, if (isFinisher) 8 else 5)
                val magBoost = 1f + (mLevel(MasteryType.MAGIC) - 1) * 0.04f
                val boltCount = if (isFinisher) 3 else 1
                val angles = if (boltCount == 3) listOf(-0.18f, 0f, 0.18f) else listOf(0f)
                angles.forEach { ang ->
                    val rx = dx * kotlin.math.cos(ang) - dy * kotlin.math.sin(ang)
                    val ry = dx * kotlin.math.sin(ang) + dy * kotlin.math.cos(ang)
                    projectiles.add(
                        Projectile(
                            x = playerX, y = playerY,
                            vx = rx * mSpeed, vy = ry * mSpeed,
                            damage = (dmg * magBoost * (if (boltCount == 3) 0.78f else 1f)).toInt().coerceAtLeast(1),
                            color = mColor, life = 1.65f, style = 1, maxRangePx = aimRange,
                            targetEnemyId = target?.id, homingStrength = 6.8f, speed = mSpeed,
                            isCrit = isCrit, pierceLeft = if (isFinisher) 1 else 0,
                            spriteCell = mCell, statusType = mStatus
                        )
                    )
                }
                if (isFinisher && sbIdx == 3) {
                    val sHeal = (effectiveMaxHp() * 0.04f).toInt().coerceAtLeast(5)
                    playerHp = (playerHp + sHeal).coerceAtMost(effectiveMaxHp())
                }
            } else {
                val isXbow = equippedWeapon.subType == WeaponSubType.CROSSBOW
                val pSpeed = (if (isXbow) 680f else 620f) * (if (profile.race == Race.ELF) 1.20f else 1.0f)
                val arrowCell = when {
                    isXbow -> 5
                    isCrit -> 6
                    profile.race == Race.ELF -> 4
                    else -> 7
                }
                val rBoost = 1f + (mLevel(MasteryType.RANGED) - 1) * 0.04f
                val pierce = (if (profile.race == Race.ELF) 1 else 0) + (if (isXbow) 1 else 0)
                val aPierce = if (isXbow) 0.50f else 0f
                val volley = if (isFinisher && !isXbow) listOf(-0.15f, 0f, 0.15f) else listOf(0f)
                soundEngine.playSfx(if (volley.size > 1) "ARROW_VOLLEY" else if (isXbow) "CROSSBOW_FIRE" else "BOW_SHOOT")
                activeVfx.add(VfxAnim(playerX + dx * 26f, playerY + dy * 26f, row = 0, useEnvSheet = true, size = 56f, duration = 0.18f))
                gainMastery(MasteryType.RANGED, if (isFinisher) 8 else 5)
                volley.forEach { ang ->
                    val rx = dx * kotlin.math.cos(ang) - dy * kotlin.math.sin(ang)
                    val ry = dx * kotlin.math.sin(ang) + dy * kotlin.math.cos(ang)
                    projectiles.add(
                        Projectile(
                            x = playerX, y = playerY,
                            vx = rx * pSpeed, vy = ry * pSpeed,
                            damage = (dmg * rBoost * (if (isXbow) 1.18f else if (volley.size > 1) 0.72f else 1f)).toInt().coerceAtLeast(1),
                            color = equippedWeapon.projectileColor, life = 1.65f, style = 0, maxRangePx = aimRange,
                            targetEnemyId = target?.id, homingStrength = if (ang == 0f) 5.5f else 3.2f, speed = pSpeed,
                            isCrit = isCrit, pierceLeft = pierce, spriteCell = arrowCell,
                            armorPierce = aPierce, statusType = if (isFinisher && profile.race == Race.BEAST_HUMAN) 1 else 0
                        )
                    )
                }
                if (isFinisher) {
                    val finLabel = if (isXbow) "PIERCING BOLT!" else "ARROW VOLLEY!"
                    floatingTexts.add(FloatingText(playerX, playerY - 54f, finLabel, Color.rgb(175, 255, 145)))
                }
            }
            return
        }

        // CLOSE MELEE COMBAT (With Auto-Face Lock, 3-Hit Combo & Racial Weapon Styles!)
        val meleeTarget = findBestAutoAimTarget(equippedWeapon.rangePx + 42f)
        if (meleeTarget != null) {
            val mdx = meleeTarget.x - playerX
            val mdy = meleeTarget.y - playerY
            facingX = if (mdx >= 0f) 1f else -1f
            playerDir = if (abs(mdx) >= abs(mdy)) (if (mdx >= 0f) 3 else 2) else (if (mdy >= 0f) 0 else 1)
        }
        val (sxOff, syOff) = when (playerDir) { 1 -> 0f to -46f; 2 -> -46f to 0f; 3 -> 46f to 0f; else -> 0f to 46f }
        val heavy = equippedWeapon.subType == WeaponSubType.AXE || equippedWeapon.subType == WeaponSubType.HAMMER
        val slashCell = when (profile.race) {
            Race.ORC -> 1
            Race.BEAST_HUMAN -> 2
            Race.DWARF -> 3
            else -> 0
        }
        val meleeSfx = when {
            isFinisher -> "COMBO_FINISHER"
            profile.race == Race.BEAST_HUMAN -> "CLAW_REND"
            heavy -> "HEAVY_HIT"
            else -> "SLASH"
        }
        soundEngine.playSfx(meleeSfx)
        activeVfx.add(VfxAnim(playerX + sxOff, playerY + syOff, row = 0, size = if (isFinisher) 118f else 92f, duration = 0.26f, useCombatSlashVfx = true, fixedCell = slashCell))

        if (isFinisher) {
            val raceFinCell = when (profile.race) {
                Race.HUMAN -> 4
                Race.ELF -> 5
                Race.ORC -> 6
                Race.BEAST_HUMAN -> 7
                Race.DWARF -> 8
            }
            activeVfx.add(VfxAnim(playerX + sxOff * 0.7f, playerY + syOff * 0.7f, row = 1, size = 135f, duration = 0.36f, useRaceAuraVfx = true, fixedCell = raceFinCell))
            screenShakeTimer = 0.12f; screenShakeAmp = 6.5f
        }

        val (hx, hy) = when (playerDir) {
            1 -> playerX to playerY - 42f
            2 -> playerX - 42f to playerY
            3 -> playerX + 42f to playerY
            else -> playerX to playerY + 42f
        }
        val cleaveRadius = equippedWeapon.rangePx * (if (profile.race == Race.ORC) 1.28f else 1.0f) * (if (isFinisher) 1.15f else 1.0f)
        val armorPierce = if (profile.race == Race.DWARF || equippedWeapon.subType == WeaponSubType.HAMMER) 0.40f else 0f
        val meleeStatus = when {
            isFinisher && profile.race == Race.BEAST_HUMAN -> 1 // Bleed
            isFinisher && (profile.race == Race.ORC || profile.race == Race.DWARF) -> 4 // Stun
            else -> 0
        }

        synchronized(this) {
            val targets = enemies.filter { hypot(it.x - hx, it.y - hy) <= cleaveRadius }
            if (targets.isNotEmpty()) {
                gainMastery(MasteryType.MELEE, if (isFinisher && profile.race == Race.HUMAN) 10 else if (isFinisher) 8 else 6)
                if (isFinisher && profile.race == Race.HUMAN) {
                    val ripHeal = (effectiveMaxHp() * 0.04f).toInt().coerceAtLeast(4)
                    playerHp = (playerHp + ripHeal).coerceAtMost(effectiveMaxHp())
                }
            }
            targets.forEach { damageEnemy(it, dmg, it.x - playerX, it.y - playerY, isCrit = isCrit, armorPierce = armorPierce, statusType = meleeStatus) }
        }
    }

    private fun triggerSkillSlot(slotIdx: Int) {
        val sk = skillSlots.getOrNull(slotIdx)
        if (sk == null) {
            soundEngine.playSfx("LOW_RESOURCE")
            floatingTexts.add(FloatingText(playerX, playerY - 48f, "LOCKED! Open SKILLS or find a Village Master", Color.rgb(255, 210, 110)))
            return
        }
        if (sk.isMagical && (profile.hasRestriction(Restriction.NO_MAGIC) || hasDebuff(DebuffType.MAGIC_JAM))) {
            floatingTexts.add(FloatingText(playerX, playerY - 45f, "${sk.name} Blocked (No Magic)!", Color.RED))
            return
        }
        if (playerLevel < sk.minLevel) {
            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Unlocks at Lv.${sk.minLevel}!", Color.YELLOW))
            return
        }
        if (skillCooldowns[slotIdx] > 0f || sleepOverlayTimer > 0f || faintTimer > 0f || jailTimerSec > 0f) return
        val promoBoost = if (playerLevel >= 10) 1.25f else 1.0f
        val cdMult = if (profile.race == Race.ELF) 0.8f else 1.0f
        if (sk.isMagical) {
            if (playerMana < 18f) {
                soundEngine.playSfx("LOW_RESOURCE")
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "LOW MANA! (18 MP)", Color.rgb(110, 195, 255)))
                return
            }
            playerMana = (playerMana - 18f).coerceAtLeast(0f)
        } else {
            if (energy < 12f) {
                soundEngine.playSfx("LOW_RESOURCE")
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "LOW ENERGY! (12 EN)", Color.rgb(255, 165, 80)))
                return
            }
            energy = (energy - 12f).coerceAtLeast(0f)
        }
        skillCooldowns[slotIdx] = sk.cooldownSec * cdMult

        val baseStat = if (sk.isMagical) effectiveMagic().coerceAtLeast(10) else effectiveAttack()
        val dmg = ((baseStat + equippedWeapon.baseDamage) * sk.powerMult * promoBoost * activeTownAtkMult()).toInt()

        when (sk.effectType) {
            SkillEffectType.AOE_MELEE -> {
                magicTimer = 0.35f
                synchronized(this) {
                    enemies.filter { hypot(it.x - playerX, it.y - playerY) <= 190f }.forEach { damageEnemy(it, dmg, it.x - playerX, it.y - playerY) }
                }
                soundEngine.playSfx(sk.sfxName)
                activeVfx.add(VfxAnim(playerX, playerY, row = sk.vfxRow, useEnvSheet = false, size = 210f, duration = 0.48f, useSkillVfx = true))
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "${sk.name}!", Color.CYAN))
            }
            SkillEffectType.MAGIC_BOLT -> {
                val nearestTarget = findBestAutoAimTarget(520f)
                val (dx, dy) = if (nearestTarget != null) {
                    val nd = hypot(nearestTarget.x - playerX, nearestTarget.y - playerY).coerceAtLeast(1f)
                    val ux = (nearestTarget.x - playerX) / nd
                    val uy = (nearestTarget.y - playerY) / nd
                    facingX = if (ux >= 0f) 1f else -1f
                    ux to uy
                } else {
                    when (playerDir) {
                        1 -> 0f to -1f
                        2 -> -1f to 0f
                        3 -> 1f to 0f
                        else -> 0f to 1f
                    }
                }
                magicTimer = 0.30f
                soundEngine.playSfx(sk.sfxName)
                activeVfx.add(VfxAnim(playerX, playerY, row = sk.vfxRow, useEnvSheet = false, size = 130f, duration = 0.36f, useSkillVfx = true))
                val boltCell = if (sk.isMagical) (8 + activeSpellBookIdx.coerceIn(0, 3)) else 7
                projectiles.add(
                    Projectile(
                        playerX, playerY, dx * 590f, dy * 590f, dmg,
                        if (sk.isMagical) Color.MAGENTA else Color.rgb(255, 225, 110),
                        life = 1.6f, style = if (sk.isMagical) 1 else 0, maxRangePx = 560f,
                        targetEnemyId = nearestTarget?.id, homingStrength = 6.5f, speed = 590f,
                        isCrit = true, pierceLeft = 1, spriteCell = boltCell
                    )
                )
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "${sk.name}!", Color.MAGENTA))
            }
            SkillEffectType.HEAL_SHIELD -> {
                val heal = 30 + playerLevel * 4
                playerHp = (playerHp + heal).coerceAtMost(effectiveMaxHp())
                synchronized(this) {
                    enemies.filter { hypot(it.x - playerX, it.y - playerY) <= 140f }.forEach { damageEnemy(it, (dmg * 0.7f).toInt()) }
                }
                soundEngine.playSfx("SKILL_HEAL")
                activeVfx.add(VfxAnim(playerX, playerY, row = 3, useEnvSheet = false, size = 135f, duration = 0.55f))
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "${sk.name} (+$heal HP)!", Color.GREEN))
            }
            SkillEffectType.FURY_BUFF -> {
                furyBuffTimer = 10f
                playerHp = (playerHp + 20).coerceAtMost(effectiveMaxHp())
                soundEngine.playSfx("SKILL_FURY")
                activeVfx.add(VfxAnim(playerX, playerY, row = 2, useEnvSheet = true, size = 140f, duration = 0.50f))
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "${sk.name}: +35% ATK (10s)!", Color.rgb(255, 195, 60)))
            }
            SkillEffectType.DASH_STRIKE -> {
                val (dx, dy) = when (playerDir) {
                    1 -> 0f to -1f
                    2 -> -1f to 0f
                    3 -> 1f to 0f
                    else -> 0f to 1f
                }
                for (step in 1..4) {
                    val sx = playerX + dx * 27.5f
                    val sy = playerY + dy * 27.5f
                    if (canPlayerMoveTo(sx, sy)) { playerX = sx; playerY = sy } else break
                }
                dashGlowTimer = 0.35f
                soundEngine.playSfx(sk.sfxName)
                activeVfx.add(VfxAnim(playerX, playerY, row = sk.vfxRow, useEnvSheet = false, size = 165f, duration = 0.40f, useSkillVfx = true))
                synchronized(this) {
                    enemies.filter { hypot(it.x - playerX, it.y - playerY) <= 145f }.forEach { damageEnemy(it, dmg, it.x - playerX, it.y - playerY) }
                }
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "${sk.name}!", Color.YELLOW))
            }
        }
    }

    private fun performMagicOrAbility() {
        if (profile.hasRestriction(Restriction.NO_MAGIC) || hasDebuff(DebuffType.MAGIC_JAM)) {
            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Magic Blocked!", Color.rgb(255, 110, 110)))
            return
        }
        if (magicCooldown > 0f || sleepOverlayTimer > 0f) return
        magicTimer = 0.35f
        magicCooldown = 1.6f
        energy = (energy - 6f).coerceAtLeast(0f)

        val sbIdx = activeSpellBookIdx.coerceIn(0, 3)
        val sbName = spellBookNames[sbIdx]
        soundEngine.playSfx("SPELL_BOOK")
        activeVfx.add(VfxAnim(playerX, playerY, row = sbIdx, useEnvSheet = false, size = 210f, duration = 0.52f, useMagicVfx = true))
        if (sbIdx == 3) {
            val heal = 24 + playerLevel * 3
            playerHp = (playerHp + heal).coerceAtMost(effectiveMaxHp())
            floatingTexts.add(FloatingText(playerX, playerY - 62f, "$sbName (+$heal HP)!", Color.rgb(255, 225, 95)))
        } else {
            floatingTexts.add(FloatingText(playerX, playerY - 58f, "$sbName!", Color.rgb(165, 220, 255)))
        }
        synchronized(this) {
            val radius = if (sbIdx == 2) 245f else 195f
            val targets = enemies.filter { hypot(it.x - playerX, it.y - playerY) <= radius }.take(if (sbIdx == 2) 5 else 8)
            targets.forEach { e ->
                val dmg = ((effectiveMagic() * (1.15f + sbIdx * 0.12f) + Random.nextInt(10, 22)) * activeTownAtkMult()).toInt()
                activeVfx.add(VfxAnim(e.x, e.y, row = sbIdx, useEnvSheet = false, size = 125f, duration = 0.42f, useMagicVfx = true))
                damageEnemy(e, dmg, e.x - playerX, e.y - playerY)
            }
        }
    }

    private fun performEatNextFood() {
        if (foodBag.isEmpty()) {
            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Bag empty! Farm & Cook food", Color.LTGRAY))
            return
        }
        eatFoodItem(foodBag.first())
    }

    private fun eatFoodItem(food: FoodItem) {
        foodBag.remove(food)
        val foodBringerMult = if (profile.blessing.name == "Food Bringer") 2f else 1f
        val maxHp = effectiveMaxHp()

        if (profile.race in food.safeRaces) {
            val hGain = (food.hungerRestore * foodBringerMult).toInt()
            val hpGain = (food.hpRestore * foodBringerMult).toInt()
            hunger = (hunger + hGain).coerceAtMost(100f)
            playerHp = (playerHp + hpGain).coerceAtMost(maxHp)
            soundEngine.playSfx("HEAL")
            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Ate ${food.name} (+$hGain Hunger)", Color.GREEN))
        } else {
            hunger = (hunger + (food.hungerRestore / 2)).coerceAtMost(100f)
            val debuff = FoodCatalog.rollRandomDebuff()
            activeDebuffs.add(debuff)
            floatingTexts.add(
                FloatingText(playerX, playerY - 55f, "Wrong Race Food! -> ${debuff.type.label} (${debuff.remainingSec.toInt()}s)", Color.rgb(255, 95, 95), 2.2f)
            )
        }
    }

    private fun performInteract() {
        val nearby = nearbyStation()
        if (nearby == null) {
            val nearNpc = livingNpcs.filter { hypot(it.x - playerX, it.y - playerY) < 115f }
                .minByOrNull { hypot(it.x - playerX, it.y - playerY) }
            if (nearNpc != null) {
                val trial = ClassMasterCatalog.trials.firstOrNull { it.id == nearNpc.id }
                if (trial != null) {
                    val targetClass = ClassCatalog.allPaths.firstOrNull { it.id == trial.unlockClassId }
                    if (targetClass != null && profile.classPath.id == targetClass.id) {
                        nearNpc.chatText = "You have mastered ${targetClass.tier1Name}!"
                        nearNpc.chatTimer = 4f
                        floatingTexts.add(FloatingText(nearNpc.x, nearNpc.y - 55f, "${targetClass.tier1Name} Mastered!", Color.CYAN))
                        return
                    }
                    val mastLv = mLevel(trial.requiredMastery)
                    if (activeMasterTrialId != trial.id) {
                        activeMasterTrialId = trial.id
                        masterTrialKills = 0
                        nearNpc.chatText = trial.questPrompt
                        nearNpc.chatTimer = 6f
                        soundEngine.playSfx("UI_CLICK")
                        floatingTexts.add(FloatingText(playerX, playerY - 52f, "Quest Accepted: ${trial.questTitle}!", Color.YELLOW, 2.0f))
                    } else if (mastLv >= trial.requiredMasteryLv && masterTrialKills >= trial.requiredKills && targetClass != null) {
                        profile = profile.copy(classPath = targetClass)
                        val cSkills = SkillCatalog.classSkillsFor(targetClass)
                        cSkills.forEach { sk ->
                            unlockedSkills.add(sk.id)
                            val emptySlot = skillSlots.indexOfFirst { it == null }
                            if (emptySlot >= 0 && skillSlots.none { it?.id == sk.id }) {
                                skillSlots[emptySlot] = sk
                            }
                        }
                        activeMasterTrialId = null
                        masterTrialKills = 0
                        skillPoints += 2
                        soundEngine.playSfx("CLASS_UNLOCK")
                        activeVfx.add(VfxAnim(playerX, playerY, row = 2, useEnvSheet = false, size = 200f, duration = 0.65f, useSkillVfx = true))
                        nearNpc.chatText = "Rise, ${targetClass.tier1Name}! 5 Skills Unlocked!"
                        nearNpc.chatTimer = 6f
                        floatingTexts.add(FloatingText(playerX, playerY - 62f, "CLASS UNLOCKED: ${targetClass.tier1Name} (+5 Skills, +2 SP)!", Color.rgb(255, 220, 80), 2.5f))
                    } else {
                        nearNpc.chatText = "${trial.requiredMastery.displayName} Lv.$mastLv/${trial.requiredMasteryLv} | Kills $masterTrialKills/${trial.requiredKills}"
                        nearNpc.chatTimer = 5f
                        floatingTexts.add(FloatingText(playerX, playerY - 48f, "${trial.questTitle}: ${trial.requiredMastery.displayName} Lv.$mastLv/${trial.requiredMasteryLv}, Kills $masterTrialKills/${trial.requiredKills}", Color.rgb(255, 210, 120), 2.0f))
                    }
                    return
                } else {
                    if (randomVillageQuestTarget <= 0) {
                        randomVillageQuestTarget = 3
                        randomVillageQuestKills = 0
                        nearNpc.chatText = "Help! Slay 3 wild monsters for +50G & +2 SP!"
                        nearNpc.chatTimer = 5.5f
                        soundEngine.playSfx("UI_CLICK")
                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Village Quest: Slay 3 Monsters!", Color.YELLOW, 1.9f))
                    } else if (randomVillageQuestKills >= randomVillageQuestTarget) {
                        randomVillageQuestTarget = 0
                        randomVillageQuestKills = 0
                        val vGold = 65 + playerLevel * 8
                        val vXp = 55 + playerLevel * 12
                        gold += vGold
                        skillPoints += 2
                        standardPotions += 1
                        soundEngine.playSfx("QUEST_COMPLETE")
                        nearNpc.chatText = "Thank you, hero! Take ${vGold}G, $vXp XP & 2 SP!"
                        nearNpc.chatTimer = 5f
                        floatingTexts.add(FloatingText(playerX, playerY - 52f, "Village Quest Complete! +${vGold}G +${vXp} XP +2 SP", Color.GREEN, 2.1f))
                        showRewardBanner("VILLAGE QUEST COMPLETE!", "+${vGold}G, +$vXp XP, +2 SP & +1 Potion!", 4)
                        awardPlayerXp(vXp)
                    } else {
                        nearNpc.chatText = "Monsters slain: $randomVillageQuestKills/$randomVillageQuestTarget"
                        nearNpc.chatTimer = 4f
                        floatingTexts.add(FloatingText(playerX, playerY - 48f, "Village Quest: $randomVillageQuestKills/$randomVillageQuestTarget Kills", Color.CYAN))
                    }
                    return
                }
            }
            if (activeWorldEventType >= 0 && hypot(activeWorldEventX - playerX, activeWorldEventY - playerY) < 76f) {
                val evType = activeWorldEventType
                activeWorldEventType = -1
                when (evType) {
                    0 -> {
                        materials[MaterialType.MANA_CRYSTAL] = (materials[MaterialType.MANA_CRYSTAL] ?: 0) + 2
                        val unownedBook = (0..3).firstOrNull { it !in ownedSpellBooks }
                        if (unownedBook != null) {
                            ownedSpellBooks.add(unownedBook)
                            activeSpellBookIdx = unownedBook
                            showRewardBanner("STARFALL SECRET!", "Unlocked ${spellBookNames[unownedBook]} + 2 Mana Crystals!", unownedBook)
                        } else {
                            showRewardBanner("SHOOTING STARFALL!", "+2 Mana Crystals & +110 XP!", 8)
                        }
                        soundEngine.playSfx("SECRET_EVENT")
                        awardPlayerXp(110)
                    }
                    1 -> {
                        gold += 95
                        val rareMat = listOf(MaterialType.HERB_SUNBERRY, MaterialType.MITHRIL_ORE, MaterialType.SILK_FABRIC).random()
                        materials[rareMat] = (materials[rareMat] ?: 0) + 2
                        gainMastery(MasteryType.TRADING, 22)
                        soundEngine.playSfx("CARAVAN_BELL")
                        showRewardBanner("MERCHANT CARAVAN!", "+95G & +2 ${rareMat.displayName}!", 9)
                    }
                    2 -> {
                        gold += 130
                        standardPotions += 2
                        manaPotions += 2
                        skillPoints += 1
                        soundEngine.playSfx("QUEST_COMPLETE")
                        showRewardBanner("GOLDEN TREASURE CHEST!", "+130G, +2 Potions & +1 Skill Point!", 10)
                    }
                    else -> {
                        playerMana = effectiveMaxMana().toFloat()
                        gainMastery(MasteryType.ALCHEMY, 25)
                        soundEngine.playSfx("SPELL_BOOK")
                        activeVfx.add(VfxAnim(playerX, playerY, row = 2, useEnvSheet = false, size = 180f, duration = 0.55f, useMagicVfx = true))
                        showRewardBanner("MYSTIC PORTAL RIFT!", "Full Mana, +120 XP & +25 Alchemy!", 11)
                        awardPlayerXp(120)
                    }
                }
                return
            }
            val nearPlot = currentFarmPlots.minByOrNull { hypot(it.tx * tileSize - playerX, it.ty * tileSize - playerY) }
                ?.takeIf { hypot(it.tx * tileSize - playerX, it.ty * tileSize - playerY) < 68f }
            if (nearPlot != null) {
                if (profile.hasRestriction(Restriction.NO_FARMING) || profile.hasRestriction(Restriction.NO_GROW)) {
                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Blocked: Cannot Farm!", Color.RED))
                    return
                }
                val px = nearPlot.tx * tileSize
                val py = nearPlot.ty * tileSize
                when {
                    nearPlot.state == 0 -> {
                        val seedIdx = selectedSeedType.coerceIn(0, cropNames.lastIndex)
                        val reqLv = requiredFarmingLevelForCrop(seedIdx)
                        if (mLevel(MasteryType.FARMING) < reqLv) {
                            floatingTexts.add(FloatingText(px, py - 42f, "Need Farming Mastery Lv.$reqLv for ${cropNames[seedIdx]}!", Color.RED, 1.8f))
                            return
                        }
                        startTimedAction(1, "Planting ${cropNames[seedIdx]}...", 1.6f, MasteryType.FARMING, px, py, toolSpeedPctFor(ToolKind.HOE)) {
                            nearPlot.state = 1
                            nearPlot.cropType = seedIdx
                            nearPlot.stage = 0
                            nearPlot.watered = (weatherMode != WeatherMode.CLEAR)
                            nearPlot.growthTimer = 0f
                            energy = (energy - 3f).coerceAtLeast(0f)
                            gainMastery(MasteryType.FARMING, 8)
                            soundEngine.playSfx("FARM_HOE")
                            activeVfx.add(VfxAnim(px, py, row = 0, useEnvSheet = true, size = 56f, duration = 0.22f))
                            floatingTexts.add(FloatingText(px, py - 38f, "Planted ${cropNames[nearPlot.cropType]}!", Color.rgb(175, 235, 130)))
                        }
                    }
                    nearPlot.stage >= 3 -> {
                        startTimedAction(1, "Harvesting...", 1.8f, MasteryType.FARMING, px, py, toolSpeedPctFor(ToolKind.HOE)) {
                            val fLv = mLevel(MasteryType.FARMING)
                            val isGoldStar = Random.nextInt(100) < (15 + fLv * 5)
                            val yieldAmt = (if (profile.race == Race.HUMAN) 2 else 1) + (if (fLv >= 5) 1 else 0) + toolYieldBonusFor(ToolKind.HOE) + (if (miniGamePerfect) 1 else 0)
                            val quality = if (isGoldStar) "Gold ★ " else ""
                            val valMult = if (isGoldStar) 1.5f else 1.0f
                            val herbMat = when (nearPlot.cropType) {
                                4 -> MaterialType.HERB_MOONLEAF
                                5 -> MaterialType.HERB_BLOODROOT
                                6 -> MaterialType.HERB_MANA_BLOSSOM
                                7 -> MaterialType.HERB_SUNBERRY
                                else -> null
                            }
                            if (herbMat != null) {
                                materials[herbMat] = (materials[herbMat] ?: 0) + yieldAmt
                            } else {
                                rawCrops += yieldAmt
                                shippedCropsValue += (cropSellGold[nearPlot.cropType.coerceIn(0, 3)] * yieldAmt * valMult).toInt()
                            }
                            nearPlot.state = 0
                            nearPlot.stage = 0
                            nearPlot.watered = false
                            nearPlot.growthTimer = 0f
                            gainMastery(MasteryType.FARMING, 16)
                            soundEngine.playSfx("HARVEST_POP")
                            activeVfx.add(VfxAnim(px, py, row = 1, useEnvSheet = true, size = 64f, duration = 0.28f))
                            floatingTexts.add(FloatingText(px, py - 42f, "Harvested $quality${cropNames[nearPlot.cropType]} x$yieldAmt!", Color.rgb(255, 225, 90), 1.9f))
                        }
                    }
                    !nearPlot.watered -> {
                        startTimedAction(1, "Watering Crop...", 1.4f, MasteryType.FARMING, px, py, toolSpeedPctFor(ToolKind.HOE)) {
                            nearPlot.watered = true
                            energy = (energy - 2f).coerceAtLeast(0f)
                            gainMastery(MasteryType.FARMING, 5)
                            soundEngine.playSfx("WATER_CAN")
                            activeVfx.add(VfxAnim(px, py, row = 0, useEnvSheet = true, size = 52f, duration = 0.22f))
                            floatingTexts.add(FloatingText(px, py - 38f, "Watered ${cropNames[nearPlot.cropType]}!", Color.CYAN))
                        }
                    }
                    else -> {
                        floatingTexts.add(FloatingText(px, py - 38f, "${cropNames[nearPlot.cropType]} Growing (${nearPlot.stage + 1}/4)", Color.rgb(160, 235, 160)))
                    }
                }
                return
            }
            floatingTexts.add(FloatingText(playerX, playerY - 40f, "Walk to Master/NPC/Farm Plot/Shop/Bed", Color.LTGRAY))
            return
        }
        when (nearby.kind) {
            "ZONE_GATE", "BUILDING_DOOR" -> nearby.targetZone?.let { enterZone(it, showLoading = true) }
            "EXIT_DOOR" -> enterZone(returnZoneId, showLoading = true, customSpawnX = returnPlayerX, customSpawnY = returnPlayerY)
            "WEAPON_SHOP", "ARMOR_SHOP" -> activeOverlay = 1
            "MARKET" -> {
                activeMarketTown = towns.firstOrNull { it.name == nearby.townName } ?: currentTown()
                marketTab = 0
                activeOverlay = 2
            }
            "PROFESSION_HUB" -> {
                activeOverlay = 11
            }
            "HOUSE_PLOT" -> {
                activeHousePlot = housePlots.firstOrNull { it.id == nearby.id }
                activeOverlay = 10
            }
            "PRISON" -> {
                if (jailTimerSec > 0f) {
                    val mins = (jailTimerSec / 60f).toInt()
                    val secs = (jailTimerSec % 60f).toInt()
                    if (gold >= 250) {
                        gold -= 250
                        jailTimerSec = 0f
                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Paid 250G Bail — Released!", Color.GREEN, 2.2f))
                    } else {
                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Prison Sentence: ${mins}m ${secs}s (Bail: 250G)", Color.RED, 2.2f))
                    }
                } else {
                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Village Prison: Outlaws locked here for 1h!", Color.LTGRAY, 2.0f))
                }
            }
            "FISH" -> {
                val fLv = mLevel(MasteryType.FISHING)
                val roll = Random.nextInt(100)
                pendingCatchFish = when {
                    (soundEngine.isNight || fLv >= 5 || rodTier >= 3) && roll < (12 + (rodTier - 1) * 6) -> MaterialType.FISH_LUNAR_KOI
                    roll < 28 -> MaterialType.FISH_CATFISH
                    roll < 52 -> MaterialType.FISH_SALMON
                    roll < 76 -> MaterialType.FISH_TROUT
                    else -> MaterialType.FISH_CARP
                }
                fishBarPos = 0.45f
                fishBarVel = 0f
                fishTargetPos = 0.55f
                fishProgress = 0.35f
                isReelingHeld = false
                fishCastTimer = 0.65f
                soundEngine.playSfx("FISH_CAST")
                activeVfx.add(VfxAnim(playerX + 52f, playerY, row = 0, useEnvSheet = true, size = 76f, duration = 0.55f))
                floatingTexts.add(FloatingText(playerX, playerY - 52f, "Casting Fishing Rod...", Color.CYAN, 1.0f))
            }
            "NPC_ELDER" -> {
                when (hiddenQuestStep) {
                    0 -> {
                        hiddenQuestStep = 1
                        floatingTexts.add(FloatingText(playerX, playerY - 60f, "Elder: Seek the Forest Scholar (28,22) by DAY!", Color.CYAN, 3.0f))
                    }
                    1 -> floatingTexts.add(FloatingText(playerX, playerY - 55f, "Elder Clue: Pine Forest (28,22) during DAYTIME!", Color.CYAN, 2.5f))
                    4 -> floatingTexts.add(FloatingText(playerX, playerY - 55f, "Elder: Hail, ${unlockedHiddenClass?.name}!", Color.YELLOW, 2.2f))
                    else -> floatingTexts.add(FloatingText(playerX, playerY - 55f, "Elder: Follow the Scholar's Crystal Cave riddle!", Color.CYAN, 2.2f))
                }
            }
            "NPC_SCHOLAR" -> {
                if (hiddenQuestStep < 1) {
                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Scholar: Speak to a Town Elder first!", Color.YELLOW, 2.2f))
                } else if (soundEngine.isNight) {
                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Scholar: I only decode tablets in DAYLIGHT!", Color.rgb(255, 175, 90), 2.4f))
                } else if (hiddenQuestStep == 1) {
                    val ew = materials[MaterialType.ELDER_WOOD] ?: 0
                    val st = materials[MaterialType.STONE] ?: 0
                    if (ew >= 5 && st >= 3) {
                        materials[MaterialType.ELDER_WOOD] = ew - 5
                        materials[MaterialType.STONE] = st - 3
                        hiddenQuestStep = 2
                        soundEngine.playSfx("LEVELUP")
                        floatingTexts.add(FloatingText(playerX, playerY - 65f, "Scholar: Seek Crystal Hermit (106,42) at NIGHT!", Color.CYAN, 3.0f))
                    } else {
                        floatingTexts.add(FloatingText(playerX, playerY - 58f, "Scholar: Bring 5 Elderwood & 3 Rough Stone ($ew/5, $st/3)", Color.YELLOW, 2.6f))
                    }
                } else {
                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Scholar: Seek Crystal Hermit (106,42) at NIGHT!", Color.CYAN, 2.3f))
                }
            }
            "NPC_HERMIT" -> {
                if (hiddenQuestStep < 2) {
                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Hermit: Only the Forest Scholar's chosen may enter.", Color.LTGRAY, 2.3f))
                } else if (!soundEngine.isNight) {
                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Hermit: Return under MOONLIGHT (Nighttime)!", Color.rgb(180, 190, 255), 2.5f))
                } else if (hiddenQuestStep == 2) {
                    val mi = materials[MaterialType.MITHRIL_ORE] ?: 0
                    val mc = materials[MaterialType.MANA_CRYSTAL] ?: 0
                    if (playerLevel >= 8 && mi >= 3 && mc >= 2) {
                        materials[MaterialType.MITHRIL_ORE] = mi - 3
                        materials[MaterialType.MANA_CRYSTAL] = mc - 2
                        hiddenQuestStep = 3
                        soundEngine.playSfx("LEVELUP")
                        floatingTexts.add(FloatingText(playerX, playerY - 65f, "Hermit: Slay 1 Area Boss & return at NIGHT!", Color.MAGENTA, 3.0f))
                    } else {
                        floatingTexts.add(FloatingText(playerX, playerY - 58f, "Hermit: Need Lv.8, 3 Mithril & 2 Mana Crystal!", Color.YELLOW, 2.6f))
                    }
                } else if (hiddenQuestStep == 3) {
                    if (bossKills >= 1) {
                        hiddenQuestStep = 4
                        val hc = HiddenCatalog.hiddenClasses[profile.race]!!
                        unlockedHiddenClass = hc
                        broadcastAchievement("awakened Hidden Class: ${hc.name}!")
                        skillSlots[3] = hc.secretSkill
                        playerHp = effectiveMaxHp()
                        tryUnlockTitle("t_legend")
                        activeVfx.add(VfxAnim(playerX, playerY, row = 3, useEnvSheet = false, size = 160f, duration = 0.7f))
                        floatingTexts.add(FloatingText(playerX, playerY - 70f, "AWAKENED HIDDEN CLASS: ${hc.name}!", Color.rgb(255, 215, 80), 3.2f))
                    } else {
                        floatingTexts.add(FloatingText(playerX, playerY - 55f, "Hermit: Defeat any Area Boss (Lv.10/20/30) first!", Color.RED, 2.5f))
                    }
                } else {
                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Hermit: Master of ${unlockedHiddenClass?.name}!", Color.CYAN))
                }
            }
            "NPC_TOWN" -> {
                if (townNpcCooldown > 0f) {
                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Herald: New Town Task in ${townNpcCooldown.toInt()}s!", Color.LTGRAY))
                } else {
                    townNpcCooldown = 25f
                    when (Random.nextInt(4)) {
                        0 -> {
                            val ow = materials[MaterialType.OAK_WOOD] ?: 0
                            if (ow >= 2) {
                                materials[MaterialType.OAK_WOOD] = ow - 2
                                gold += 45; awardPlayerXp(70)
                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "Herald Delivery: -2 Oak Wood -> +45G & +70 XP!", Color.GREEN, 2.4f))
                            } else {
                                gold += 15
                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "Herald Task: Bring 2 Oak Wood next time (+15G tip)!", Color.YELLOW, 2.2f))
                            }
                        }
                        1 -> {
                            playerHp = effectiveMaxHp(); energy = 100f
                            floatingTexts.add(FloatingText(playerX, playerY - 55f, "Town Festival Event: Full HP & Energy Restored!", Color.CYAN, 2.4f))
                        }
                        2 -> {
                            val bonusG = Random.nextInt(25, 60)
                            gold += bonusG; awardPlayerXp(55)
                            floatingTexts.add(FloatingText(playerX, playerY - 55f, "Herald Bounty: +${bonusG}G & +55 XP!", Color.GREEN, 2.2f))
                        }
                        else -> {
                            val giftMat = listOf(MaterialType.IRON_ORE, MaterialType.SILK_FABRIC, MaterialType.ELDER_WOOD).random()
                            materials[giftMat] = (materials[giftMat] ?: 0) + 1
                            floatingTexts.add(FloatingText(playerX, playerY - 55f, "Caravan Reward: +1 ${giftMat.displayName}!", Color.YELLOW, 2.2f))
                        }
                    }
                }
            }
            "WOOD" -> if (profile.hasRestriction(Restriction.NO_GROW)) {
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Blocked: Cannot Cut Timber!", Color.RED))
            } else if (currentZoneId != WorldZoneId.ZONE_MEADOWS && mLevel(MasteryType.FARMING) < 3) {
                floatingTexts.add(FloatingText(playerX, playerY - 48f, "Need Farming Mastery Lv.3 for High-Tier Trees!", Color.RED, 1.9f))
            } else {
                val gs = gatherStates.getOrPut(nearby.id) { GatherNodeState(3, 3) }
                if (gs.respawnTimer > 0f) {
                    floatingTexts.add(FloatingText(nearby.tx * tileSize, nearby.ty * tileSize - 35f, "Stump regrowing (${gs.respawnTimer.toInt()}s)", Color.LTGRAY))
                    return
                }
                val nx = nearby.tx * tileSize
                val ny = nearby.ty * tileSize
                val chopSec = if (currentZoneId == WorldZoneId.ZONE_MEADOWS) 1.35f else 1.75f
                startTimedAction(2, "Chopping Tree...", chopSec, MasteryType.FARMING, nx, ny, toolSpeedPctFor(ToolKind.AXE)) {
                    gs.hp--
                    gs.shakeTimer = 0.30f
                    energy = (energy - 4f).coerceAtLeast(0f)
                    attackTimer = 0.20f
                    attackAnimLunge = 0.8f
                    soundEngine.playSfx("AXE_CHOP")
                    activeVfx.add(VfxAnim(nx, ny - 18f, row = 0, size = 76f, duration = 0.26f, useGatheringVfx = true, fixedCell = 3))
                    activeVfx.add(VfxAnim(nx, ny, row = 3, size = 74f, duration = 0.32f, useGatheringVfx = true, fixedCell = 12))
                    if (gs.hp <= 0) {
                        gs.fallTimer = 0.65f
                        gs.respawnTimer = 40f
                        soundEngine.playSfx("TREE_FALL")
                        val wood = if (currentZoneId != WorldZoneId.ZONE_MEADOWS && Random.nextInt(100) < 42) MaterialType.ELDER_WOOD else MaterialType.OAK_WOOD
                        gatherCount++
                        if (gatherCount >= 15) tryUnlockTitle("t_harvester")
                        val amt = ((2 + Random.nextInt(2)) * profile.blessing.farmMult).toInt().coerceAtLeast(2) + (unlockedTitle?.harvestBonus ?: 0) + toolYieldBonusFor(ToolKind.AXE) + (if (miniGamePerfect) 1 else 0)
                        materials[wood] = (materials[wood] ?: 0) + amt
                        materials[MaterialType.ROPE] = (materials[MaterialType.ROPE] ?: 0) + 1
                        gainMastery(MasteryType.FARMING, 12)
                        floatingTexts.add(FloatingText(nx, ny - 54f, "TIMBER! +$amt ${wood.displayName}, +1 Rope", Color.rgb(160, 235, 125), 1.9f))
                    } else {
                        floatingTexts.add(FloatingText(nx, ny - 42f, "Chop! (${gs.hp}/${gs.maxHp})", Color.rgb(235, 215, 145), 0.9f))
                    }
                }
            }
            "MINE" -> if (profile.hasRestriction(Restriction.NO_MINING)) {
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Blocked: Cannot Mine!", Color.RED))
            } else {
                val reqMineLv = when (currentZoneId) {
                    WorldZoneId.ZONE_CRYSTAL, WorldZoneId.ZONE_FROST, WorldZoneId.ZONE_CITADEL -> 4
                    WorldZoneId.ZONE_GOBLINS, WorldZoneId.ZONE_FOREST -> 2
                    else -> 1
                }
                if (mLevel(MasteryType.MINING) < reqMineLv) {
                    floatingTexts.add(FloatingText(playerX, playerY - 48f, "Need Mining Mastery Lv.$reqMineLv for this Vein!", Color.RED, 1.9f))
                    return
                }
                val gs = gatherStates.getOrPut(nearby.id) { GatherNodeState(3, 3) }
                if (gs.respawnTimer > 0f) {
                    floatingTexts.add(FloatingText(nearby.tx * tileSize, nearby.ty * tileSize - 35f, "Vein reforming (${gs.respawnTimer.toInt()}s)", Color.LTGRAY))
                    return
                }
                val nx = nearby.tx * tileSize
                val ny = nearby.ty * tileSize
                val mineSec = if (reqMineLv >= 4) 1.95f else if (reqMineLv == 2) 1.65f else 1.40f
                startTimedAction(3, "Mining Vein...", mineSec, MasteryType.MINING, nx, ny, toolSpeedPctFor(ToolKind.PICKAXE)) {
                    gs.hp--
                    gs.shakeTimer = 0.26f
                    energy = (energy - 5f).coerceAtLeast(0f)
                    attackTimer = 0.20f
                    attackAnimLunge = 0.8f
                    soundEngine.playSfx("PICKAXE_HIT")
                    activeVfx.add(VfxAnim(nx, ny - 16f, row = 1, size = 76f, duration = 0.26f, useGatheringVfx = true, fixedCell = 7))
                    activeVfx.add(VfxAnim(nx, ny, row = 3, size = 70f, duration = 0.28f, useGatheringVfx = true, fixedCell = 14))
                    if (gs.hp <= 0) {
                        gs.respawnTimer = 35f
                        soundEngine.playSfx("ROCK_SHATTER")
                        activeVfx.add(VfxAnim(nx, ny, row = 3, size = 94f, duration = 0.36f, useGatheringVfx = true, fixedCell = 13))
                        val orePool = when (currentZoneId) {
                            WorldZoneId.ZONE_CRYSTAL, WorldZoneId.ZONE_FROST, WorldZoneId.ZONE_CITADEL -> listOf(MaterialType.STEEL_INGOT, MaterialType.MITHRIL_ORE, MaterialType.MANA_CRYSTAL)
                            WorldZoneId.ZONE_GOBLINS, WorldZoneId.ZONE_FOREST -> listOf(MaterialType.IRON_ORE, MaterialType.STEEL_INGOT, MaterialType.STONE)
                            else -> listOf(MaterialType.STONE, MaterialType.STONE, MaterialType.FLINT, MaterialType.IRON_ORE)
                        }
                        val ore = orePool.random()
                        gatherCount++
                        if (gatherCount >= 15) tryUnlockTitle("t_harvester")
                        val mLv = mLevel(MasteryType.MINING)
                        val bonusOre = if (mLv >= 10 && Random.nextInt(100) < 35) MaterialType.MITHRIL_ORE else if (mLv >= 5 && Random.nextInt(100) < 40) MaterialType.STEEL_INGOT else ore
                        val amt = (((if (profile.race == Race.DWARF) 3 else 2) + mLv / 5) * profile.blessing.mineMult).toInt().coerceAtLeast(2) + (unlockedTitle?.harvestBonus ?: 0) + toolYieldBonusFor(ToolKind.PICKAXE) + (if (miniGamePerfect) 1 else 0)
                        gainMastery(MasteryType.MINING, 15)
                        materials[bonusOre] = (materials[bonusOre] ?: 0) + amt
                        gold += 8
                        if (profile.race == Race.ORC) {
                            materials[MaterialType.BLOODSTONE_ORE] = (materials[MaterialType.BLOODSTONE_ORE] ?: 0) + 1
                            floatingTexts.add(FloatingText(nx, ny - 54f, "SHATTER! +$amt ${bonusOre.displayName}, +1 Bloodstone, +8G", Color.rgb(255, 130, 120), 1.9f))
                        } else {
                            floatingTexts.add(FloatingText(nx, ny - 54f, "SHATTER! +$amt ${bonusOre.displayName}, +8G", Color.rgb(160, 225, 255), 1.9f))
                        }
                    } else {
                        floatingTexts.add(FloatingText(nx, ny - 42f, "Clink! (${gs.hp}/${gs.maxHp})", Color.rgb(200, 220, 255), 0.9f))
                    }
                }
            }
            "FARM" -> if (profile.hasRestriction(Restriction.NO_FARMING) || profile.hasRestriction(Restriction.NO_GROW)) {
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Blocked: Cannot Farm!", Color.RED))
            } else {
                val fabric = listOf(MaterialType.LINEN_FABRIC, MaterialType.SILK_FABRIC, MaterialType.MANAWEAVE_FABRIC, MaterialType.OAK_WOOD, MaterialType.ROPE).random()
                val fLv = mLevel(MasteryType.FARMING)
                val cropAmt = (((if (profile.race == Race.HUMAN) 6 else 2) + fLv / 4) * profile.blessing.farmMult).toInt()
                val fabAmt = (((if (profile.race == Race.HUMAN) 2 else 1) + fLv / 5) * profile.blessing.farmMult).toInt()
                gainMastery(MasteryType.FARMING, 12)
                materials[fabric] = (materials[fabric] ?: 0) + fabAmt
                rawCrops += cropAmt
                energy = (energy - 6f).coerceAtLeast(0f)
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "+$cropAmt Crops & +$fabAmt ${fabric.displayName}", Color.GREEN))
            }
            "COOK" -> if (profile.hasRestriction(Restriction.NO_COOKING)) {
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Blocked: Cannot Cook!", Color.RED))
            } else if (listOf(MaterialType.FISH_CARP, MaterialType.FISH_TROUT, MaterialType.FISH_SALMON, MaterialType.FISH_CATFISH).any { (materials[it] ?: 0) >= 1 }) {
                val fMat = listOf(MaterialType.FISH_CARP, MaterialType.FISH_TROUT, MaterialType.FISH_SALMON, MaterialType.FISH_CATFISH).first { (materials[it] ?: 0) >= 1 }
                materials[fMat] = (materials[fMat] ?: 1) - 1
                val dish = FoodCatalog.allFoods.first { it.id == "grilled_fish" }
                foodBag.add(dish)
                gainMastery(MasteryType.COOKING, 13)
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Grilled ${fMat.displayName}!", Color.rgb(160, 230, 255)))
            } else if ((materials[MaterialType.RAW_MEAT] ?: 0) >= 1) {
                materials[MaterialType.RAW_MEAT] = (materials[MaterialType.RAW_MEAT] ?: 1) - 1
                val steak = FoodCatalog.allFoods.first { it.id == "prime_steak" }
                foodBag.add(steak)
                if (mLevel(MasteryType.COOKING) >= 5 && Random.nextInt(100) < 35) foodBag.add(steak)
                gainMastery(MasteryType.COOKING, 14)
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Cooked Roasted Prime Steak!", Color.rgb(255, 195, 90)))
            } else if (rawCrops < 1) {
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Need 1 Crop or Prime Meat!", Color.YELLOW))
            } else {
                rawCrops -= 1
                val cooked = FoodCatalog.randomCookedFoodFor(profile.race)
                foodBag.add(cooked)
                if (mLevel(MasteryType.COOKING) >= 5 && Random.nextInt(100) < 30) foodBag.add(cooked)
                gainMastery(MasteryType.COOKING, 12)
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Cooked ${cooked.name}!", Color.rgb(255, 195, 90)))
            }
            "SLEEP" -> {
                sleepOverlayTimer = 1.4f
                playerHp = effectiveMaxHp()
                energy = 100f
                hunger = (hunger - 10f).coerceAtLeast(5f)
                var grownCount = 0
                for (fp in currentFarmPlots) {
                    if (fp.state == 1 && fp.watered && fp.stage < 3) {
                        fp.stage = (fp.stage + 1).coerceAtMost(3)
                        fp.watered = (weatherMode != WeatherMode.CLEAR)
                        fp.growthTimer = 0f
                        grownCount++
                    }
                }
                zoneFarmCache.values.forEach { list ->
                    list.forEach { fp ->
                        if (fp !in currentFarmPlots && fp.state == 1 && fp.watered && fp.stage < 3) {
                            fp.stage = (fp.stage + 1).coerceAtMost(3)
                            fp.watered = (weatherMode != WeatherMode.CLEAR)
                            fp.growthTimer = 0f
                            grownCount++
                        }
                    }
                }
                val ownedTiers = housePlots.filter { it.owned }.sumOf { it.tier.coerceAtLeast(1) }
                val houseRent = ownedTiers * 20
                if (houseRent > 0) gold += houseRent
                val cropNote = if (grownCount > 0) " ($grownCount crops grew!)" else ""
                val rentNote = if (houseRent > 0) " (+${houseRent}G Estate)" else ""
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "Rested! HP & Energy Full$cropNote$rentNote", Color.CYAN))
            }
            "SHIPPING_BIN" -> {
                if (rawCrops <= 0) {
                    floatingTexts.add(FloatingText(playerX, playerY - 48f, "Shipping Bin: Harvest crops to sell for Gold!", Color.YELLOW))
                } else {
                    val payout = (rawCrops * 16 + shippedCropsValue).coerceAtLeast(rawCrops * 18)
                    val soldCount = rawCrops
                    rawCrops = 0
                    shippedCropsValue = 0
                    gold += payout
                    gainMastery(MasteryType.FARMING, 10)
                    soundEngine.playSfx("QUEST_COMPLETE")
                    floatingTexts.add(FloatingText(playerX, playerY - 52f, "Shipped $soldCount Crops -> +${payout}G!", Color.rgb(255, 220, 85), 2.1f))
                }
            }
            "TV_FORECAST" -> {
                soundEngine.playSfx("UI_CLICK")
                val forecast = when (weatherMode) {
                    WeatherMode.CLEAR -> "TV Forecast: Clear skies! Remember to water your crops!"
                    WeatherMode.RAIN -> "TV Forecast: Rainy day — crops are auto-watered!"
                    WeatherMode.THUNDERSTORM -> "TV Forecast: Stormy! Spirits are restless (+Crit Luck)!"
                }
                floatingTexts.add(FloatingText(playerX, playerY - 52f, forecast, Color.rgb(140, 225, 255), 2.3f))
            }
            "WARDROBE" -> {
                soundEngine.playSfx("UI_CLICK")
                activeVfx.add(VfxAnim(playerX, playerY, row = 1, useEnvSheet = true, size = 76f, duration = 0.35f))
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "Wardrobe: Styled Heroic Outfit (+Fresh Look!)", Color.rgb(255, 195, 235), 2.0f))
            }
            "BOOKSHELF" -> {
                soundEngine.playSfx("UI_CLICK")
                val tips = listOf(
                    "Lore: Watered crops advance 1 stage when you Sleep!",
                    "Lore: Find Village Class Masters to unlock 5-Skill Classes!",
                    "Lore: Demon Lord Phase 2 awakens with wings at 50% HP!"
                )
                floatingTexts.add(FloatingText(playerX, playerY - 52f, tips.random(), Color.rgb(245, 220, 165), 2.3f))
            }
            "INTERIOR_PROP" -> {
                soundEngine.playSfx("UI_CLICK")
                energy = (energy + 6f).coerceAtMost(100f)
                floatingTexts.add(FloatingText(playerX, playerY - 46f, "Cozy Home Comfort (+6 Energy)", Color.rgb(220, 235, 180)))
            }
            "RELIC_10", "RELIC_20", "RELIC_30" -> {
                val lvl = nearby.kind.removePrefix("RELIC_").toInt()
                val relic = GearCatalog.relicWeapons[lvl]!!
                tryUnlockTitle("t_relic")
                if (relic !in ownedWeapons) {
                    ownedWeapons.add(relic)
                    equippedWeapon = relic
                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Found ${relic.name} (Boss Lv.$lvl Weapon)!", Color.CYAN, 2.2f))
                } else {
                    equippedWeapon = relic
                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Equipped ${relic.name}!", Color.CYAN))
                }
            }
            "SPIRIT" -> if (profile.hasRestriction(Restriction.NO_SPIRIT_SUMMON)) {
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Blocked: Cannot Summon Spirits!", Color.RED))
            } else {
                materials[MaterialType.MANA_CRYSTAL] = (materials[MaterialType.MANA_CRYSTAL] ?: 0) + 1
                awardPlayerXp(24)
                if (nearby.id == "cave_shrine" && soundEngine.isNight) tryUnlockTitle("t_sage")
                gainMastery(MasteryType.ALCHEMY, 14)
                if (profile.race == Race.ELF) {
                    elvenElixirs += if (mLevel(MasteryType.ALCHEMY) >= 5) 2 else 1
                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Brewed Elven Moon-Elixir (+85 HP & Cure)!", Color.CYAN, 1.8f))
                } else {
                    standardPotions++
                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "+1 Mana Crystal & +1 Herbal Potion", Color.MAGENTA))
                }
            }
        }
    }

    private fun canAfford(recipe: Map<MaterialType, Int>): Boolean {
        return recipe.all { (mat, qty) -> (materials[mat] ?: 0) >= qty }
    }

    private fun payRecipe(recipe: Map<MaterialType, Int>) {
        recipe.forEach { (mat, qty) ->
            materials[mat] = ((materials[mat] ?: 0) - qty).coerceAtLeast(0)
        }
    }

    private fun masteryDuration(baseSec: Float, mLv: Int, speedBonusPct: Int = 0): Float {
        val mMult = (1f - (mLv - 1) * 0.08f).coerceAtLeast(0.40f)
        val tMult = (1f - speedBonusPct / 100f).coerceAtLeast(0.45f)
        return (baseSec * mMult * tMult).coerceAtLeast(0.45f)
    }

    private fun craftFailChance(mLv: Int): Int {
        val base = (30 - (mLv - 1) * 3).coerceIn(0, 30)
        return (base - (if (miniGamePerfect) 12 else 0)).coerceAtLeast(0)
    }

    private fun toolTierFor(kind: ToolKind): Int = when (kind) {
        ToolKind.HOE -> hoeTier
        ToolKind.AXE -> axeTier
        ToolKind.PICKAXE -> pickaxeTier
        ToolKind.FISHING_ROD -> rodTier
    }

    private fun toolSpeedPctFor(kind: ToolKind): Int = when (toolTierFor(kind)) {
        2 -> 20
        3 -> 35
        4 -> 50
        else -> 0
    }

    private fun toolYieldBonusFor(kind: ToolKind): Int = when (toolTierFor(kind)) {
        2, 3 -> 1
        4 -> 2
        else -> 0
    }

    private fun requiredFarmingLevelForCrop(cropIdx: Int): Int = when (cropIdx) {
        0, 4 -> 1
        1, 5 -> 2
        2, 6 -> 3
        else -> 4
    }

    private fun consumePartialRecipe(recipe: Map<MaterialType, Int>): String {
        val lostParts = mutableListOf<String>()
        recipe.forEach { (mat, qty) ->
            val lost = ((qty + 1) / 2).coerceAtLeast(1).coerceAtMost(materials[mat] ?: 0)
            if (lost > 0) {
                materials[mat] = ((materials[mat] ?: 0) - lost).coerceAtLeast(0)
                lostParts.add("$lost ${mat.displayName}")
            }
        }
        return if (lostParts.isEmpty()) "some materials" else lostParts.joinToString(", ")
    }

    private fun startTimedAction(
        kind: Int,
        label: String,
        baseSec: Float,
        masteryType: MasteryType,
        ax: Float = playerX,
        ay: Float = playerY,
        toolBonusPct: Int = 0,
        onComplete: () -> Unit
    ) {
        if (timedActionTimer > 0f) {
            floatingTexts.add(FloatingText(playerX, playerY - 48f, "Already busy: $timedActionLabel", Color.YELLOW, 1.0f))
            return
        }
        val dur = masteryDuration(baseSec, mLevel(masteryType), toolBonusPct)
        timedActionKind = kind
        timedActionLabel = label
        timedActionDuration = dur
        timedActionTimer = dur
        timedActionTickTimer = 0.05f
        timedActionAnchorX = ax
        timedActionAnchorY = ay
        miniCursor = 0.08f
        miniDir = 1f
        miniSweetCenter = 0.35f + Random.nextFloat() * 0.35f
        miniSweetHalf = (0.14f + mLevel(masteryType) * 0.008f).coerceAtMost(0.22f)
        miniGameTapped = false
        miniGamePerfect = false
        pendingTimedAction = onComplete
        if (kind == 4 || kind == 5) activeOverlay = 0
    }

    private fun craftCampHere() {
        if (!canAfford(GearCatalog.campRecipe)) {
            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Need 2 Oak Wood, 1 Linen, 1 Rope, 1 Flint", Color.RED))
            return
        }
        payRecipe(GearCatalog.campRecipe)
        val tx = (playerX / tileSize).toInt()
        val ty = (playerY / tileSize).toInt()
        stations.add(WorldStation("camp_${System.currentTimeMillis()}", "Player Campfire", tx, ty, "COOK"))
        stations.add(WorldStation("bed_${System.currentTimeMillis()}", "Player Camp Bed", tx + 1, ty, "SLEEP"))
        activeOverlay = 0
        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Built Camp here!", Color.GREEN))
    }

    private fun craftInTownShop(isWeapon: Boolean) {
        if (profile.hasRestriction(Restriction.NO_FORGE)) {
            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Cursed: Cannot Forge Weapons/Armor!", Color.RED, 2.0f))
            return
        }
        val neededKind = if (isWeapon) "WEAPON_SHOP" else "ARMOR_SHOP"
        if (nearbyStation(neededKind) == null) {
            val shopName = if (isWeapon) "Weapon Shop" else "Armor Shop"
            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Albion Rule: Walk to a Town $shopName!", Color.RED, 1.8f))
            return
        }
        val fee = shopFeeGold(15)
        if (gold < fee) {
            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Need $fee Gold shop fee!", Color.RED))
            return
        }
        if (isWeapon) {
            val candidates = GearCatalog.allWeapons.filter { it !in ownedWeapons }
            val pick = candidates.firstOrNull { it.ownerRace == profile.race && canAfford(it.recipe) }
                ?: candidates.firstOrNull { canAfford(it.recipe) }
            if (pick == null) {
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Need more Iron/Wood/Fabric/Crystals!", Color.YELLOW))
                return
            }
            startTimedAction(5, "Forging ${pick.name}...", 2.5f, MasteryType.CRAFTING) {
                val cLv = mLevel(MasteryType.CRAFTING)
                gold -= fee
                if (Random.nextInt(100) < craftFailChance(cLv)) {
                    val lost = consumePartialRecipe(pick.recipe)
                    gainMastery(MasteryType.CRAFTING, 6)
                    soundEngine.playSfx("CRAFT_FAIL")
                    activeVfx.add(VfxAnim(playerX, playerY - 12f, row = 2, useEnvSheet = true, size = 64f, duration = 0.3f))
                    floatingTexts.add(FloatingText(playerX, playerY - 54f, "FORGE FAILED! Lost $lost", Color.rgb(255, 105, 95), 2.1f))
                } else {
                    payRecipe(pick.recipe)
                    val finalPick = if (profile.race == Race.DWARF) {
                        pick.copy(name = "Masterwork ${pick.name}", baseDamage = (pick.baseDamage * 1.35f).toInt())
                    } else pick
                    gainMastery(MasteryType.CRAFTING, 18)
                    ownedWeapons.add(finalPick)
                    equippedWeapon = finalPick
                    soundEngine.playSfx("FORGE_HAMMER")
                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Forged ${finalPick.name} (Fee -${fee}G)!", Color.CYAN))
                }
            }
        } else {
            val candidates = GearCatalog.allArmors.filter { it !in ownedArmors }
            val pick = candidates.firstOrNull { canAfford(it.recipe) }
            if (pick == null) {
                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Need more Fabric/Leather/Iron!", Color.YELLOW))
                return
            }
            if (pick.isHeavy && profile.hasRestriction(Restriction.NO_HEAVY_ARMOR)) {
                floatingTexts.add(FloatingText(playerX, playerY - 50f, "${profile.race.displayName} cannot wear Heavy Armor!", Color.RED))
                return
            }
            startTimedAction(5, "Smithing ${pick.name}...", 2.5f, MasteryType.CRAFTING) {
                val cLv = mLevel(MasteryType.CRAFTING)
                gold -= fee
                if (Random.nextInt(100) < craftFailChance(cLv)) {
                    val lost = consumePartialRecipe(pick.recipe)
                    gainMastery(MasteryType.CRAFTING, 6)
                    soundEngine.playSfx("CRAFT_FAIL")
                    activeVfx.add(VfxAnim(playerX, playerY - 12f, row = 2, useEnvSheet = true, size = 64f, duration = 0.3f))
                    floatingTexts.add(FloatingText(playerX, playerY - 54f, "SMITH FAILED! Lost $lost", Color.rgb(255, 105, 95), 2.1f))
                } else {
                    payRecipe(pick.recipe)
                    val finalArmor = if (profile.race == Race.DWARF) {
                        pick.copy(name = "Masterwork ${pick.name}", defBonus = (pick.defBonus * 1.35f).toInt(), hpBonus = (pick.hpBonus * 1.35f).toInt())
                    } else pick
                    gainMastery(MasteryType.CRAFTING, 18)
                    ownedArmors.add(finalArmor)
                    equippedArmor = finalArmor
                    soundEngine.playSfx("FORGE_HAMMER")
                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Smithed ${finalArmor.name} (Fee -${fee}G)!", Color.CYAN))
                }
            }
        }
    }



    private fun drawAtlasIcon(canvas: Canvas, atlas: Bitmap, iconIdx: Int, cx: Float, cy: Float, size: Float = 44f) {
        val col = iconIdx % 4
        val row = iconIdx / 4
        tmpSrc.set(col * 64, row * 64, (col + 1) * 64, (row + 1) * 64)
        val half = size / 2f
        tmpDst.set(cx - half, cy - half, cx + half, cy + half)
        canvas.drawBitmap(atlas, tmpSrc, tmpDst, pixelPaint)
    }

    private fun raceEmblemIdx(race: Race): Int = when (race) {
        Race.HUMAN -> 0
        Race.ELF -> 1
        Race.ORC -> 2
        Race.BEAST_HUMAN -> 3
        Race.DWARF -> 4
    }

    private fun drawItemIcon(canvas: Canvas, iconIdx: Int, cx: Float, cy: Float, size: Float = 44f) {
        val col = iconIdx % 4
        val row = iconIdx / 4
        tmpSrc.set(col * 64, row * 64, (col + 1) * 64, (row + 1) * 64)
        val half = size / 2f
        tmpDst.set(cx - half, cy - half, cx + half, cy + half)
        canvas.drawBitmap(itemsAtlas, tmpSrc, tmpDst, pixelPaint)
    }

    private fun iconForWeapon(w: WeaponDef): Int = when (w.category) {
        WeaponCategory.CLOSE -> 0
        WeaponCategory.RANGE -> 1
        WeaponCategory.MAGICAL -> 2
    }

    private fun drawHousingIcon(canvas: Canvas, col: Int, row: Int, cx: Float, cy: Float, size: Float, useCraftSheet: Boolean = false) {
        srcRect.set(col * 128, row * 128, (col + 1) * 128, (row + 1) * 128)
        dstRect.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
        canvas.drawBitmap(if (useCraftSheet) craftingGearSheet else housingSheet, srcRect, dstRect, pixelPaint)
    }

    private fun drawTavernIcon(canvas: Canvas, col: Int, row: Int, cx: Float, cy: Float, size: Float) {
        srcRect.set(col * 128, row * 128, (col + 1) * 128, (row + 1) * 128)
        dstRect.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
        canvas.drawBitmap(tavernShopsSheet, srcRect, dstRect, pixelPaint)
    }

    private fun drawToolbarButton(canvas: Canvas, rect: RectF, label: String, fillColor: Int, active: Boolean) {
        paint.color = Color.argb(120, 6, 8, 14)
        canvas.drawRoundRect(rect.left + 2f, rect.top + 3f, rect.right + 2f, rect.bottom + 3f, 12f, 12f, paint)
        paint.color = fillColor
        canvas.drawRoundRect(rect, 12f, 12f, paint)
        strokePaint.color = if (active) Color.rgb(255, 220, 90) else Color.argb(165, 200, 215, 240)
        canvas.drawRoundRect(rect, 12f, 12f, strokePaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 16f
        textPaint.color = Color.WHITE
        canvas.drawText(label, rect.centerX(), rect.centerY() + 6f, textPaint)
    }

    private fun drawActionCircle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        label: String,
        sub: String,
        fillColor: Int,
        cooldownRatio: Float = 0f
    ) {
        // Drop shadow + beveled MMORPG button body
        paint.color = Color.argb(115, 0, 0, 0)
        canvas.drawCircle(cx, cy + 4f, r + 2f, paint)
        paint.color = fillColor
        canvas.drawCircle(cx, cy, r, paint)
        // Subtle top gloss highlight
        paint.color = Color.argb(38, 255, 255, 255)
        canvas.drawCircle(cx, cy - r * 0.22f, r * 0.68f, paint)
        // Radial cooldown sweep overlay when recharging
        if (cooldownRatio > 0.01f) {
            paint.color = Color.argb(135, 10, 14, 22)
            tmpArc.set(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(tmpArc, -90f, 360f * cooldownRatio.coerceIn(0f, 1f), true, paint)
        }
        strokePaint.color = if (cooldownRatio > 0.01f) Color.argb(120, 160, 175, 200) else Color.argb(215, 245, 215, 130)
        strokePaint.strokeWidth = 2.6f
        canvas.drawCircle(cx, cy, r, strokePaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = Color.WHITE
        textPaint.textSize = 18f
        canvas.drawText(label, cx, cy + (if (sub.isEmpty()) 6f else 0f), textPaint)
        if (sub.isNotEmpty()) {
            textPaint.textSize = 12.5f
            textPaint.color = Color.rgb(235, 240, 250)
            canvas.drawText(sub, cx, cy + 19f, textPaint)
        }
    }

    private fun render() {
        val canvas = holder.lockCanvas() ?: return
        try {
            canvas.drawColor(Color.rgb(22, 28, 34))

            val maxCamX = (mapCols * tileSize - width).coerceAtLeast(0f)
            val maxCamY = (mapRows * tileSize - height).coerceAtLeast(0f)
            val camX = (playerX - width / 2f).coerceIn(0f, maxCamX)
            val camY = (playerY - height / 2f).coerceIn(0f, maxCamY)

            val shakeX = if (screenShakeTimer > 0f) (Random.nextFloat() * 2f - 1f) * screenShakeAmp else 0f
            val shakeY = if (screenShakeTimer > 0f) (Random.nextFloat() * 2f - 1f) * screenShakeAmp else 0f
            canvas.save()
            canvas.translate(-camX + shakeX, -camY + shakeY)

            val startC = ((camX / tileSize).toInt() - 1).coerceIn(0, mapCols - 1)
            val endC = (((camX + width) / tileSize).toInt() + 1).coerceIn(0, mapCols - 1)
            val startR = ((camY / tileSize).toInt() - 1).coerceIn(0, mapRows - 1)
            val endR = (((camY + height) / tileSize).toInt() + 1).coerceIn(0, mapRows - 1)



            val srcRect = Rect()
            val dstRect = RectF()
            for (r in startR..endR) {
                val wy = r * tileSize
                for (c in startC..endC) {
                    val wx = c * tileSize
                    val tid = worldMap[r][c]
                    dstRect.set(wx - 0.5f, wy - 0.5f, wx + tileSize + 0.5f, wy + tileSize + 0.5f)
                    if (tid == 18 || tid == 19 || (currentZoneId.isInterior && (tid == 10 || tid == 7))) {
                        paint.color = Color.rgb(112, 76, 48)
                        canvas.drawRect(dstRect, paint)
                        when {
                            tid == 18 -> {
                                srcRect.set(768 + 38, 46, 768 + 218, 222)
                                canvas.drawBitmap(drakantosHdTilesSheet, srcRect, dstRect, pixelPaint)
                            }
                            tid == 19 -> {
                                srcRect.set(768 + 38, 46, 768 + 218, 222)
                                canvas.drawBitmap(drakantosHdTilesSheet, srcRect, dstRect, pixelPaint)
                                srcRect.set(0, 256, 256, 512)
                                canvas.drawBitmap(darkInteriorSheet, srcRect, dstRect, pixelPaint)
                            }
                            else -> {
                                srcRect.set(256, 0, 512, 256)
                                canvas.drawBitmap(darkInteriorSheet, srcRect, dstRect, pixelPaint)
                            }
                        }
                    } else if (tid == 3 || tid == 0 || tid == 9 || tid == 15) {
                        when (tid) {
                            3 -> {
                                paint.color = Color.rgb(108, 110, 94)
                                canvas.drawRect(dstRect, paint)
                                srcRect.set(38, 39, 220, 222) // Mossy Cobblestone Plaza
                            }
                            0 -> {
                                paint.color = Color.rgb(94, 130, 56)
                                canvas.drawRect(dstRect, paint)
                                srcRect.set(256 + 32, 34, 256 + 224, 222) // Lush Wildflower Turf
                            }
                            else -> {
                                paint.color = Color.rgb(106, 110, 94)
                                canvas.drawRect(dstRect, paint)
                                srcRect.set(512 + 38, 50, 512 + 220, 250) // Carved Temple Stone Pavers
                            }
                        }
                        canvas.drawBitmap(drakantosHdTilesSheet, srcRect, dstRect, pixelPaint)
                    } else {
                        val sx = (tid % 8) * 32
                        val sy = (tid / 8) * 32
                        srcRect.set(sx, sy, sx + 32, sy + 32)
                        canvas.drawBitmap(tileset, srcRect, dstRect, pixelPaint)
                    }
                    if (!lowSpecMode && tid == 4 && (r + c) % 3 == 0) {
                        val wf = ((worldAnimTime * 4f).toInt() + r + c) % 4
                        val wSrc = Rect(wf * 64, 0, (wf + 1) * 64, 64)
                        canvas.drawBitmap(envAnimSheet, wSrc, dstRect, paint)
                    }
                }
            }

            // Stardew Valley-style interactive Farm Plots
            val cropCellW = (stardewCropsSheet.width / 4).coerceAtLeast(1)
            val cropCellH = (stardewCropsSheet.height / 4).coerceAtLeast(1)
            for (fp in currentFarmPlots) {
                val fx = fp.tx * tileSize
                val fy = fp.ty * tileSize
                if (hypot(fx - playerX, fy - playerY) > viewRadiusPx) continue
                if (fp.state == 0) {
                    paint.color = Color.argb(120, 110, 78, 48)
                    canvas.drawRoundRect(fx - 26f, fy - 26f, fx + 26f, fy + 26f, 6f, 6f, paint)
                } else {
                    paint.color = if (fp.watered) Color.rgb(58, 35, 20) else Color.rgb(108, 72, 42)
                    canvas.drawRoundRect(fx - 26f, fy - 26f, fx + 26f, fy + 26f, 6f, 6f, paint)
                    if (fp.cropType >= 4) {
                        val hCol = (fp.cropType - 4).coerceIn(0, 3)
                        val scale = 0.45f + fp.stage * 0.18f
                        drawAtlasIcon(canvas, magicBooksHerbsSheet, 4 + hCol, fx, fy - 4f, 54f * scale)
                    } else {
                        val cCol = fp.stage.coerceIn(0, 3)
                        val cRow = fp.cropType.coerceIn(0, 3)
                        srcRect.set(cCol * cropCellW, cRow * cropCellH, (cCol + 1) * cropCellW, (cRow + 1) * cropCellH)
                        dstRect.set(fx - 28f, fy - 32f, fx + 28f, fy + 24f)
                        canvas.drawBitmap(stardewCropsSheet, srcRect, dstRect, pixelPaint)
                    }
                    if (fp.stage >= 3) {
                        textPaint.textSize = 12f
                        textPaint.color = Color.rgb(255, 225, 80)
                        canvas.drawText("HARVEST!", fx, fy - 30f, textPaint)
                    } else if (!fp.watered) {
                        textPaint.textSize = 11f
                        textPaint.color = Color.CYAN
                        canvas.drawText("WATER", fx, fy - 30f, textPaint)
                    }
                }
            }

            if (activeWorldEventType >= 0 && !currentZoneId.isInterior) {
                val ePulse = 42f + kotlin.math.sin(worldAnimTime * 6f) * 6f
                paint.color = Color.argb(110, 255, 215, 80)
                canvas.drawCircle(activeWorldEventX, activeWorldEventY, ePulse, paint)
                drawAtlasIcon(canvas, magicBooksHerbsSheet, 8 + activeWorldEventType, activeWorldEventX, activeWorldEventY, 64f)
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 14f
                textPaint.color = Color.rgb(255, 230, 110)
                canvas.drawText("SECRET EVENT [ACT]", activeWorldEventX, activeWorldEventY - 40f, textPaint)
            }
            for (s in stations) {
                // Zone-isolated rendering
                val sx = s.tx * tileSize
                val sy = s.ty * tileSize
                if (hypot(sx - playerX, sy - playerY) > viewRadiusPx) continue
                when {
                    s.kind == "ZONE_GATE" -> {
                        val pulse = 36f + kotlin.math.sin(worldAnimTime * 5f) * 5f
                        paint.color = Color.argb(120, 70, 200, 255)
                        canvas.drawCircle(sx, sy, pulse, paint)
                        drawAtlasIcon(canvas, envAnimSheet, 4 + ((worldAnimTime * 6f).toInt() % 4), sx, sy, 62f)
                    }
                    s.kind == "BUILDING_DOOR" -> {
                        val pulse = 22f + kotlin.math.sin(worldAnimTime * 4f) * 4f
                        paint.color = Color.argb(115, 255, 195, 85)
                        canvas.drawCircle(sx, sy, pulse, paint)
                    }
                    s.kind == "EXIT_DOOR" -> {
                        srcRect.set(0, 768, 256, 1024)
                        dstRect.set(sx - 36f, sy - 32f, sx + 36f, sy + 32f)
                        canvas.drawBitmap(darkInteriorSheet, srcRect, dstRect, pixelPaint)
                    }
                    s.kind == "SHIPPING_BIN" -> {
                        drawAtlasIcon(canvas, extraAtlas, 13, sx, sy, 48f)
                    }
                    s.kind in listOf("INTERIOR_PROP", "TV_FORECAST", "WARDROBE", "BOOKSHELF") -> {
                        val cellIdx = s.townName?.toIntOrNull() ?: 6
                        val pCol = cellIdx % 4
                        val pRow = cellIdx / 4
                        srcRect.set(pCol * 256, pRow * 256, (pCol + 1) * 256, (pRow + 1) * 256)
                        dstRect.set(sx - 44f, sy - 44f, sx + 44f, sy + 44f)
                        canvas.drawBitmap(darkInteriorSheet, srcRect, dstRect, pixelPaint)
                    }
                    s.kind == "WEAPON_SHOP" -> drawAtlasIcon(canvas, extraAtlas, 10, sx, sy, 48f)
                    s.kind == "ARMOR_SHOP" -> drawAtlasIcon(canvas, extraAtlas, 11, sx, sy, 48f)
                    s.kind == "MARKET" -> drawAtlasIcon(canvas, extraAtlas, 12, sx, sy, 48f)
                    s.kind == "MINE" -> {
                        val gs = gatherStates[s.id]
                        if (gs != null && gs.respawnTimer > 0f) {
                            paint.color = Color.argb(115, 110, 115, 125)
                            canvas.drawOval(sx - 18f, sy - 6f, sx + 18f, sy + 12f, paint)
                        } else {
                            val jx = if (gs != null && gs.shakeTimer > 0f) kotlin.math.sin(gs.shakeTimer * 65f) * 5.5f else 0f
                            val rockCell = when (currentZoneId) {
                                WorldZoneId.ZONE_CRYSTAL, WorldZoneId.ZONE_CITADEL -> 6
                                WorldZoneId.ZONE_FOREST, WorldZoneId.ZONE_GOBLINS, WorldZoneId.ZONE_FROST -> 5
                                else -> 4
                            }
                            drawAtlasIcon(canvas, stardewGatheringSheet, rockCell, sx + jx, sy - 4f, 68f)
                            if (gs != null && gs.hp < gs.maxHp) {
                                paint.color = Color.DKGRAY
                                canvas.drawRect(sx - 20f, sy - 42f, sx + 20f, sy - 36f, paint)
                                paint.color = Color.rgb(120, 215, 255)
                                canvas.drawRect(sx - 20f, sy - 42f, sx - 20f + 40f * (gs.hp.toFloat() / gs.maxHp), sy - 36f, paint)
                            }
                        }
                    }
                    s.kind == "WOOD" -> {
                        val gs = gatherStates[s.id]
                        val treeCell = if (currentZoneId == WorldZoneId.ZONE_FOREST || currentZoneId == WorldZoneId.ZONE_FROST) 1 else 0
                        if (gs != null && gs.fallTimer > 0f) {
                            drawAtlasIcon(canvas, stardewGatheringSheet, 2, sx, sy + 8f, 54f)
                            val prog = 1f - (gs.fallTimer / 0.65f)
                            canvas.save()
                            canvas.translate(sx, sy + 12f)
                            canvas.rotate(90f * prog * prog)
                            drawAtlasIcon(canvas, stardewGatheringSheet, treeCell, 0f, -46f, 110f)
                            canvas.restore()
                        } else if (gs != null && gs.respawnTimer > 0f) {
                            drawAtlasIcon(canvas, stardewGatheringSheet, 2, sx, sy + 8f, 54f)
                        } else {
                            val jx = if (gs != null && gs.shakeTimer > 0f) kotlin.math.sin(gs.shakeTimer * 58f) * 6.5f else 0f
                            drawAtlasIcon(canvas, stardewGatheringSheet, treeCell, sx + jx, sy - 22f, 110f)
                            if (gs != null && gs.hp < gs.maxHp) {
                                paint.color = Color.DKGRAY
                                canvas.drawRect(sx - 22f, sy - 76f, sx + 22f, sy - 70f, paint)
                                paint.color = Color.rgb(135, 230, 115)
                                canvas.drawRect(sx - 22f, sy - 76f, sx - 22f + 44f * (gs.hp.toFloat() / gs.maxHp), sy - 70f, paint)
                            }
                        }
                    }
                    s.kind == "FISH" -> drawAtlasIcon(canvas, envAnimSheet, ((worldAnimTime * 4f).toInt() % 4), sx, sy, 46f)
                    s.kind.startsWith("NPC_") -> {
                        val cell = when (s.kind) {
                            "NPC_TOWN" -> 1
                            "NPC_HERMIT" -> 12
                            else -> 11
                        }
                        val nc = cell % 4
                        val nr = cell / 4
                        srcRect.set(nc * 256, nr * 256, (nc + 1) * 256, (nr + 1) * 256)
                        dstRect.set(sx - 46f, sy - 46f, sx + 46f, sy + 46f)
                        canvas.drawBitmap(darkNpcsVarietySheet, srcRect, dstRect, pixelPaint)
                    }
                    s.kind == "HOUSE_PLOT" -> {
                        val hp = housePlots.firstOrNull { it.id == s.id }
                        if (hp != null && hp.owned) {
                            srcRect.set(512, 0, 1024, 512)
                            dstRect.set(sx - 78f, sy - 118f, sx + 78f, sy + 24f)
                            canvas.drawBitmap(drakantosBuildingsSheet, srcRect, dstRect, pixelPaint)
                            paint.color = Color.argb(75, 255, 195, 85)
                            canvas.drawCircle(sx, sy + 6f, 34f, paint)
                            drawHousingIcon(canvas, 2, 0, sx - 74f, sy + 18f, 40f)
                            drawHousingIcon(canvas, 3, 0, sx + 74f, sy + 18f, 44f)
                            if (hp.clothesDrying) {
                                textPaint.textSize = 13f
                                textPaint.color = Color.CYAN
                                canvas.drawText("Drying ${hp.dryingTimerSec.toInt()}s", sx + 54f, sy - 8f, textPaint)
                            } else if (hp.driedClothesReady > 0) {
                                textPaint.textSize = 13f
                                textPaint.color = Color.GREEN
                                canvas.drawText("DRY READY!", sx + 54f, sy - 8f, textPaint)
                            }
                        } else {
                            strokePaint.color = Color.argb(175, 165, 120, 70)
                            strokePaint.strokeWidth = 3f
                            canvas.drawRoundRect(sx - 56f, sy - 42f, sx + 56f, sy + 42f, 8f, 8f, strokePaint)
                            drawAtlasIcon(canvas, extraAtlas, 13, sx, sy, 44f)
                        }
                    }
                    s.kind == "DECOR_RUNESTONE" -> drawAtlasIcon(canvas, drakantosHdTilesSheet, 4, sx, sy - 14f, 82f)
                    s.kind == "DECOR_RUNE_CIRCLE" -> {
                        val pulse = 1.0f + kotlin.math.sin(worldAnimTime * 3.5f) * 0.06f
                        paint.color = Color.argb(65, 80, 255, 175)
                        canvas.drawCircle(sx, sy, 56f * pulse, paint)
                        drawAtlasIcon(canvas, drakantosHdTilesSheet, 5, sx, sy, 108f)
                    }
                    s.kind == "DECOR_BRAZIER" -> {
                        val flicker = 42f + kotlin.math.sin(worldAnimTime * 11f + sx) * 6f
                        paint.color = Color.argb(72, 255, 155, 45)
                        canvas.drawCircle(sx, sy - 10f, flicker, paint)
                        drawAtlasIcon(canvas, drakantosHdTilesSheet, 6, sx, sy - 10f, 76f)
                    }
                    s.kind == "DECOR_STATUE" -> drawAtlasIcon(canvas, drakantosHdTilesSheet, 7, sx, sy - 14f, 84f)
                    s.kind == "DECOR_RAIL" -> drawAtlasIcon(canvas, drakantosHdTilesSheet, 8, sx, sy, 68f)
                    s.kind == "DECOR_LANTERN" -> {
                        val glow = 48f + kotlin.math.sin(worldAnimTime * 6f + sy) * 5f
                        paint.color = Color.argb(75, 255, 205, 85)
                        canvas.drawCircle(sx, sy - 16f, glow, paint)
                        drawAtlasIcon(canvas, drakantosHdTilesSheet, 9, sx, sy - 12f, 78f)
                    }
                    s.kind == "DECOR_TAVERN_PATIO" -> drawAtlasIcon(canvas, drakantosHdTilesSheet, 10, sx, sy, 76f)
                    s.kind == "DECOR_FLOWERS" -> drawAtlasIcon(canvas, drakantosHdTilesSheet, 11, sx, sy, 62f)
                    s.kind == "DECOR_WORLD_TREE" -> {
                        paint.color = Color.argb(70, 75, 255, 165)
                        canvas.drawCircle(sx, sy - 18f, 78f, paint)
                        drawAtlasIcon(canvas, drakantosHdTilesSheet, 12, sx, sy - 22f, 132f)
                    }
                    s.kind == "DECOR_FERN" -> drawAtlasIcon(canvas, drakantosHdTilesSheet, 13, sx, sy, 66f)
                    s.kind == "PROFESSION_HUB" -> {
                        drawTavernIcon(canvas, 0, 0, sx, sy - 4f, 76f)
                        if (tavernOpen) drawTavernIcon(canvas, 0, 3, sx + 40f, sy - 24f, 34f)
                    }
                    s.kind == "PRISON" -> {
                        tmpSrc.set(0, 0, prisonSprite.width, prisonSprite.height)
                        tmpDst.set(sx - 44f, sy - 44f, sx + 44f, sy + 44f)
                        canvas.drawBitmap(prisonSprite, tmpSrc, tmpDst, pixelPaint)
                    }
                    s.kind == "COOK" -> {
                        if (currentZoneId.isInterior) {
                            srcRect.set(512, 0, 768, 256)
                            dstRect.set(sx - 50f, sy - 50f, sx + 50f, sy + 50f)
                            canvas.drawBitmap(darkInteriorSheet, srcRect, dstRect, pixelPaint)
                        } else {
                            drawAtlasIcon(canvas, vfxSheet, 8 + ((worldAnimTime * 8f).toInt() % 4), sx, sy, 52f)
                        }
                    }
                    s.kind == "FARM" -> drawAtlasIcon(canvas, extraAtlas, 2, sx, sy, 48f)
                    s.kind == "SLEEP" -> {
                        if (currentZoneId.isInterior) {
                            srcRect.set(768, 0, 1024, 256)
                            dstRect.set(sx - 46f, sy - 46f, sx + 46f, sy + 46f)
                            canvas.drawBitmap(darkInteriorSheet, srcRect, dstRect, pixelPaint)
                        } else {
                            drawAtlasIcon(canvas, emblemsAtlas, 15, sx, sy, 48f)
                        }
                    }
                    s.kind.startsWith("RELIC") -> drawAtlasIcon(canvas, extraAtlas, 15, sx, sy, 48f)
                    else -> drawAtlasIcon(canvas, envAnimSheet, 4 + ((worldAnimTime * 5f).toInt() % 4), sx, sy, 52f)
                }
                if (!s.kind.startsWith("DECOR_")) {
                    textPaint.textSize = 14f
                    textPaint.textAlign = Paint.Align.CENTER
                    val tw = textPaint.measureText(s.label)
                    paint.color = Color.argb(165, 14, 18, 26)
                    canvas.drawRoundRect(sx - tw / 2f - 8f, sy - 42f, sx + tw / 2f + 8f, sy - 20f, 6f, 6f, paint)
                    textPaint.color = Color.rgb(245, 240, 220)
                    canvas.drawText(s.label, sx, sy - 26f, textPaint)
                }
            }

            // Big Dark-Kanto / Stardew-style multi-tile buildings
            for (b in zoneBuildings) {
                val bx = b.tileX * tileSize
                val by = b.tileY * tileSize
                if (hypot(bx - playerX, by - playerY) > viewRadiusPx + 220f) continue
                val bw = (b.widthTiles + 0.4f) * tileSize
                val bh = (b.heightTiles + 1.1f) * tileSize
                val dCell = b.spriteIndex.coerceIn(0, 3)
                val bCol = dCell % 2
                val bRow = dCell / 2
                srcRect.set(bCol * 512, bRow * 512, (bCol + 1) * 512, (bRow + 1) * 512)
                paint.color = Color.argb(95, 0, 0, 0)
                canvas.drawOval(bx - bw * 0.46f, by - 26f, bx + bw * 0.46f, by + 18f, paint)
                dstRect.set(bx - bw * 0.5f, by - bh + 22f, bx + bw * 0.5f, by + 22f)
                canvas.drawBitmap(drakantosBuildingsSheet, srcRect, dstRect, pixelPaint)

                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 15f
                val nearDoor = hypot(b.doorTx * tileSize - playerX, b.doorTy * tileSize - playerY) < 95f
                val bLabel = if (nearDoor) "[ENTER] ${b.name}" else b.name
                val btw = textPaint.measureText(bLabel)
                paint.color = if (nearDoor) Color.argb(210, 75, 45, 15) else Color.argb(175, 14, 18, 28)
                canvas.drawRoundRect(bx - btw / 2f - 10f, by - bh - 10f, bx + btw / 2f + 10f, by - bh + 16f, 8f, 8f, paint)
                textPaint.color = if (nearDoor) Color.rgb(255, 225, 110) else Color.rgb(245, 240, 220)
                canvas.drawText(bLabel, bx, by - bh + 8f, textPaint)
            }

            // Living Town & Interior NPCs with articulated leg-stride walking animation
            for (npc in livingNpcs) {
                if (hypot(npc.x - playerX, npc.y - playerY) > viewRadiusPx) continue
                val npcMoving = (npc.vx != 0f || npc.vy != 0f)
                val isMaster = npc.spriteType >= 100
                val cellIdx = (if (isMaster) (npc.spriteType - 100) else npc.spriteType).mod(16)
                val nc = cellIdx % 4
                val nr = cellIdx / 4
                val nSheet = if (isMaster) classMastersSheet else darkNpcsVarietySheet
                val nHalf = if (isMaster) 54f else 46f
                drawArticulatedSprite(
                    canvas, nSheet, nc * 256, nr * 256,
                    npc.x, npc.y, nHalf,
                    npc.facingX, npc.walkPhase, if (npcMoving) 0.72f else 0f, 0f, 1f
                )

                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 13f
                textPaint.color = Color.rgb(215, 240, 255)
                canvas.drawText(npc.name, npc.x, npc.y - 46f, textPaint)
                // MMORPG Quest Markers (! available / ? turn-in ready)
                val qMarkerCol = when {
                    isMaster -> {
                        val trial = ClassMasterCatalog.trials.firstOrNull { it.id == npc.id }
                        if (trial != null && profile.classPath.id.startsWith("novice_")) {
                            if (activeMasterTrialId == trial.id && mLevel(trial.requiredMastery) >= trial.requiredMasteryLv && masterTrialKills >= trial.requiredKills) 1 else 0
                        } else -1
                    }
                    npc.role.contains("Villager") -> if (randomVillageQuestTarget > 0 && randomVillageQuestKills >= randomVillageQuestTarget) 1 else if (randomVillageQuestTarget == 0) 0 else -1
                    else -> -1
                }
                if (qMarkerCol >= 0) {
                    val qBob = kotlin.math.sin(worldAnimTime * 5.5f) * 4f
                    drawAtlasIcon(canvas, mmorpgUiSheet, 4 + qMarkerCol, npc.x, npc.y - 72f + qBob, 34f)
                }
                npc.chatText?.let { msg ->
                    val mw = textPaint.measureText(msg) + 18f
                    paint.color = Color.argb(220, 18, 24, 40)
                    canvas.drawRoundRect(npc.x - mw / 2f, npc.y - 88f, npc.x + mw / 2f, npc.y - 64f, 8f, 8f, paint)
                    strokePaint.color = Color.argb(140, 255, 215, 110)
                    canvas.drawRoundRect(npc.x - mw / 2f, npc.y - 88f, npc.x + mw / 2f, npc.y - 64f, 8f, 8f, strokePaint)
                    textPaint.color = Color.rgb(255, 235, 160)
                    canvas.drawText(msg, npc.x, npc.y - 71f, textPaint)
                }
            }

            if (demonCastleTx >= 0 && demonCastleTy >= 0) {
                val cSrc = Rect(0, 0, demonLordCastle.width, demonLordCastle.height)
                dstRect.set(demonCastleTx * tileSize - 190f, demonCastleTy * tileSize - 145f, demonCastleTx * tileSize + 190f, demonCastleTy * tileSize + 65f)
                canvas.drawBitmap(demonLordCastle, cSrc, dstRect, pixelPaint)
            }

            synchronized(this) {
                for (e in enemies.toList()) {
                    if (hypot(e.x - playerX, e.y - playerY) > viewRadiusPx) continue
                    val isAnimal = e.type in 20..23
                    val useBossSheet = e.type in 3..19
                    val sheet = when {
                        isAnimal -> animalsSheet
                        useBossSheet -> bossMonsterSheet
                        else -> enemySheet
                    }
                    val sx = (if (isAnimal || useBossSheet) (e.frame % 4) else (e.frame % 6)) * 64
                    val rowIdx = when {
                        isAnimal -> (e.type - 20).coerceIn(0, 3)
                        e.type >= 10 -> (e.type - 10).coerceIn(0, 2)
                        e.type == 3 -> 3
                        else -> e.type.coerceIn(0, 2)
                    }
                    val sy = rowIdx * 64
                    srcRect.set(sx, sy, sx + 64, sy + 64)
                    // Draw Glowing MMORPG Target Lock Reticle under locked/auto-aimed enemy
                    if (e.id == lockedTargetId) {
                        val retCell = when {
                            e.isEventBoss -> 3
                            equippedWeapon.category == WeaponCategory.RANGE -> 1
                            equippedWeapon.category == WeaponCategory.MAGICAL -> 2
                            else -> 0
                        }
                        val pulse = 1.0f + kotlin.math.sin(worldAnimTime * 7f) * 0.08f
                        drawAtlasIcon(canvas, combatRaceAurasSheet, retCell, e.x, e.y + 10f, (if (e.isEventBoss) 142f else 94f) * pulse)
                    }
                    // Draw multi-shape MMORPG telegraphs (Circle AoE, Cone Cleave, Line Beam/Dash)
                    if (e.telegraphTimer > 0f) {
                        val prog = (1f - e.telegraphTimer / e.telegraphDuration.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                        paint.color = Color.argb(85, 255, 45, 45)
                        strokePaint.color = Color.rgb(255, 95, 75)
                        strokePaint.strokeWidth = 3.5f
                        when (e.telegraphShape) {
                            1 -> { // Cone Cleave wedge
                                val deg = Math.toDegrees(e.telegraphAngle.toDouble()).toFloat()
                                val oval = android.graphics.RectF(
                                    e.telegraphX - e.telegraphRadius,
                                    e.telegraphY - e.telegraphRadius,
                                    e.telegraphX + e.telegraphRadius,
                                    e.telegraphY + e.telegraphRadius
                                )
                                canvas.drawArc(oval, deg - 42f, 84f, true, paint)
                                val innerR = e.telegraphRadius * prog
                                val innerOval = android.graphics.RectF(
                                    e.telegraphX - innerR,
                                    e.telegraphY - innerR,
                                    e.telegraphX + innerR,
                                    e.telegraphY + innerR
                                )
                                canvas.drawArc(innerOval, deg - 42f, 84f, true, strokePaint)
                            }
                            2 -> { // Line Dash / Beam lane
                                val endX = e.telegraphX + kotlin.math.cos(e.telegraphAngle) * e.telegraphRadius
                                val endY = e.telegraphY + kotlin.math.sin(e.telegraphAngle) * e.telegraphRadius
                                paint.strokeWidth = 64f
                                paint.color = Color.argb(75, 255, 55, 55)
                                canvas.drawLine(e.telegraphX, e.telegraphY, endX, endY, paint)
                                paint.strokeWidth = 64f * prog
                                paint.color = Color.argb(120, 255, 120, 60)
                                canvas.drawLine(e.telegraphX, e.telegraphY, endX, endY, paint)
                                paint.strokeWidth = 1f
                            }
                            else -> { // Circle AoE
                                canvas.drawCircle(e.telegraphX, e.telegraphY, e.telegraphRadius, paint)
                                canvas.drawCircle(e.telegraphX, e.telegraphY, e.telegraphRadius * prog, strokePaint)
                            }
                        }
                    }

                    // Animated Boss Phase Auras using bossAurasVfxSheet
                    if (e.isEventBoss && e.enraged && !lowSpecMode) {
                        val auraRow = when {
                            e.id == "boss_demon_lord" -> 0 // Inferno
                            e.id == "boss_frost" -> 1 // Frost Nova
                            e.id == "boss_30" -> 2 // Shadow Lightning
                            else -> 3 // Radiant Power
                        }
                        val af = ((worldAnimTime * 8f).toInt() % 4)
                        drawAtlasIcon(canvas, bossAurasVfxSheet, auraRow * 4 + af, e.x, e.y + 6f, if (e.summonedMinions) 195f else 160f)
                    }

                    val eBob = if (e.animState == 1) kotlin.math.sin(e.walkPhase) * 4.5f else kotlin.math.sin(worldAnimTime * 3.8f) * 1.8f
                    paint.color = Color.argb(85, 0, 0, 0)
                    canvas.drawOval(e.x - 28f, e.y + 22f, e.x + 28f, e.y + 38f, paint)
                    val eTilt = if (e.animState == 1) kotlin.math.sin(e.walkPhase) * 3.2f else 0f
                    val eSquashY = if (e.animState == 3) 1.09f else 1.0f + kotlin.math.sin(worldAnimTime * 4f) * 0.03f
                    val eSquashX = if (e.animState == 3) 0.94f else 1.0f / eSquashY
                    canvas.save()
                    canvas.translate(e.x, e.y + eBob)
                    canvas.rotate(eTilt)
                    canvas.scale(eSquashX * (if (e.facingX < 0f) -1f else 1f), eSquashY)

                    val animCol = when (e.animState) {
                        3 -> 3 // Strike / Attack
                        2 -> 2 // Windup / Charge
                        1 -> if ((e.walkPhase.toInt() % 2) == 0) 1 else 0 // Stride
                        else -> if (((worldAnimTime * 2.2f).toInt() % 2) == 0) 0 else 1 // Subtle Idle
                    }
                    val (sheetToDraw, rowOnSheet, half) = when {
                        e.isHuntable -> Triple(darkMonstersSheet, -1, 48f)
                        e.id == "boss_meadows" -> Triple(bossesAnimSheet1, 0, 82f)
                        e.id == "boss_10" -> Triple(bossesAnimSheet1, 1, 88f)
                        e.id == "boss_goblins" -> Triple(bossesAnimSheet1, 2, 86f)
                        e.id == "boss_20" -> Triple(bossesAnimSheet1, 3, 88f)
                        e.id == "boss_frost" -> Triple(bossesAnimSheet2, 0, 92f)
                        e.id == "boss_30" -> Triple(bossesAnimSheet2, 1, 92f)
                        e.id == "boss_demon_lord" -> Triple(bossesAnimSheet2, if (e.enraged) 3 else 2, if (e.enraged) 110f else 98f)
                        e.isEventBoss -> Triple(bossesAnimSheet1, 2, 84f)
                        else -> Triple(monstersAnimSheet, e.type.coerceIn(0, 3), 54f)
                    }
                    if (rowOnSheet >= 0) {
                        srcRect.set(animCol * 256, rowOnSheet * 256, (animCol + 1) * 256, (rowOnSheet + 1) * 256)
                    } else {
                        val dmCell = when (e.type) {
                            20 -> 0; 22 -> 1; 21 -> 4; else -> 5
                        }
                        val dmc = dmCell % 4; val dmr = dmCell / 4
                        srcRect.set(dmc * 256, dmr * 256, (dmc + 1) * 256, (dmr + 1) * 256)
                    }
                    dstRect.set(-half, -half, half, half)
                    canvas.drawBitmap(sheetToDraw, srcRect, dstRect, pixelPaint)
                    canvas.restore()
                    if (e.hitFlashTimer > 0f) {
                        paint.color = Color.argb(130, 255, 255, 255)
                        canvas.drawCircle(e.x, e.y, half * 0.75f, paint)
                    }

                    paint.color = Color.DKGRAY
                    canvas.drawRect(e.x - 26f, e.y - half - 10f, e.x + 26f, e.y - half - 4f, paint)
                    paint.color = if (e.isEventBoss) Color.MAGENTA else Color.RED
                    val ratio = (e.hp.toFloat() / e.maxHp).coerceIn(0f, 1f)
                    canvas.drawRect(e.x - 26f, e.y - half - 10f, e.x - 26f + 52f * ratio, e.y - half - 4f, paint)

                    textPaint.textSize = 16f
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.color = if (e.isEventBoss) Color.YELLOW else Color.WHITE
                    canvas.drawText("${e.name} Lv.${e.level}", e.x, e.y - half - 14f, textPaint)
                    val stText = buildString {
                        if (e.stunTimer > 0f) append("[STUN] ")
                        if (e.bleedTimer > 0f) append("[BLEED] ")
                        if (e.burnTimer > 0f) append("[BURN] ")
                        if (e.chillTimer > 0f) append("[CHILL] ")
                    }.trim()
                    if (stText.isNotEmpty()) {
                        textPaint.textSize = 13f
                        textPaint.color = if (e.stunTimer > 0f) Color.YELLOW else if (e.chillTimer > 0f) Color.CYAN else Color.rgb(255, 130, 95)
                        canvas.drawText(stText, e.x, e.y - half - 30f, textPaint)
                    }
                }

                val pf = (worldAnimTime * 12f).toInt() % 4
                for (p in projectiles.toList()) {
                    if (hypot(p.x - playerX, p.y - playerY) > viewRadiusPx) continue
                    // Smooth zero-alloc glowing trail
                    val trailLimit = if (lowSpecMode) 2 else p.trailCount
                    for (idx in 0 until trailLimit.coerceAtMost(p.trailCount)) {
                        val alpha = ((p.trailCount - idx) * 28).coerceAtMost(175)
                        paint.color = Color.argb(alpha, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
                        canvas.drawCircle(p.trailX[idx], p.trailY[idx], 8f - idx * 1.1f, paint)
                    }
                    if (p.spriteCell >= 0) {
                        val deg = Math.toDegrees(kotlin.math.atan2(p.vy.toDouble(), p.vx.toDouble())).toFloat()
                        canvas.save()
                        canvas.translate(p.x, p.y)
                        canvas.rotate(deg)
                        drawAtlasIcon(canvas, combatProjectilesSheet, p.spriteCell, 0f, 0f, if (p.isCrit) 58f else 48f)
                        canvas.restore()
                    } else {
                        when (p.style) {
                            0 -> { // Sleek Arrow / Bolt
                                paint.color = Color.rgb(245, 225, 150)
                                paint.strokeWidth = 5f
                                val plen = hypot(p.vx, p.vy).coerceAtLeast(1f)
                                val ux = p.vx / plen; val uy = p.vy / plen
                                canvas.drawLine(p.x - ux * 16f, p.y - uy * 16f, p.x + ux * 12f, p.y + uy * 12f, paint)
                                paint.color = Color.WHITE
                                canvas.drawCircle(p.x + ux * 12f, p.y + uy * 12f, 4f, paint)
                            }
                            2 -> { // Acid / Briar Orb
                                paint.color = p.color
                                canvas.drawCircle(p.x, p.y, 11f, paint)
                                paint.color = Color.WHITE
                                canvas.drawCircle(p.x - 3f, p.y - 3f, 4f, paint)
                            }
                            3 -> { // Bone Spear
                                paint.color = Color.rgb(240, 235, 220)
                                paint.strokeWidth = 6f
                                val plen = hypot(p.vx, p.vy).coerceAtLeast(1f)
                                val ux = p.vx / plen; val uy = p.vy / plen
                                canvas.drawLine(p.x - ux * 14f, p.y - uy * 14f, p.x + ux * 14f, p.y + uy * 14f, paint)
                            }
                            else -> drawAtlasIcon(canvas, envAnimSheet, 8 + pf, p.x, p.y, 44f)
                        }
                    }
                }

            }

            if (isSitting) drawTavernIcon(canvas, 3, 3, playerX, playerY + 8f, 52f)
            val heroVelSpd = hypot(moveVelX, moveVelY)
            val isMovingNow = heroVelSpd > 14f
            val strideIntensity = if (isSitting) 0f else if (isMovingNow) (heroVelSpd / 260f).coerceIn(0.3f, 1.2f) else 0f
            val lungeX = if (attackAnimLunge > 0f) facingX * attackAnimLunge * 12f else 0f
            val leanDeg = if (isMovingNow) (moveVelX / 360f).coerceIn(-1f, 1f) * 3.8f * facingX else 0f
            val pSquashY = if (attackAnimLunge > 0f) 1.06f else if (isMovingNow) 1.0f else 1.0f + kotlin.math.sin(worldAnimTime * 2.8f) * 0.018f
            val shScale = 1f - kotlin.math.abs(kotlin.math.sin(walkPhase)) * 0.12f * strideIntensity
            paint.color = Color.argb(95, 0, 0, 0)
            canvas.drawOval(playerX - 24f * shScale, playerY + 28f, playerX + 24f * shScale, playerY + 42f, paint)
            if (dodgeIframesTimer > 0f && !lowSpecMode) {
                paint.color = Color.argb(95, 95, 235, 255)
                canvas.drawCircle(playerX - facingX * 16f, playerY, 32f, paint)
            }
            if (isMovingNow && !lowSpecMode && kotlin.math.abs(kotlin.math.sin(walkPhase)) < 0.28f) {
                paint.color = Color.argb(72, 215, 205, 180)
                canvas.drawCircle(playerX - facingX * 12f, playerY + 35f, 4.5f, paint)
            }
            val heroSheetGender = if (profile.gender == Gender.FEMALE) heroesFemaleSheet else heroesMaleSheet
            val pCell = ClassCatalog.heroSpriteCell(profile.race, profile.classPath)
            val pc = pCell % 4
            val pr = pCell / 4
            drawArticulatedSprite(
                canvas, heroSheetGender, pc * 256, pr * 256,
                playerX + lungeX, playerY + (if (isSitting) 6f else 0f), 56f,
                facingX, walkPhase, strideIntensity, leanDeg, pSquashY
            )

            if (attackTimer > 0f && equippedWeapon.category == WeaponCategory.CLOSE) {
                paint.color = Color.argb(215, 255, 245, 140)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 11f
                val startAng = when (playerDir) { 1 -> 215f; 2 -> 125f; 3 -> -55f; else -> 35f }
                tmpArc.set(playerX - 58f, playerY - 58f, playerX + 58f, playerY + 58f)
                canvas.drawArc(tmpArc, startAng, 110f, false, paint)
                paint.style = Paint.Style.FILL
            }
            if (magicTimer > 0f) {
                paint.color = Color.argb(175, 120, 210, 255)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 5f
                canvas.drawCircle(playerX, playerY, 44f + (0.35f - magicTimer) * 40f, paint)
                paint.style = Paint.Style.FILL
            }
            if (furyBuffTimer > 0f) {
                paint.color = Color.argb(120, 255, 110, 50)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 4f
                canvas.drawCircle(playerX, playerY, 46f, paint)
                paint.style = Paint.Style.FILL
            }
            unlockedTitle?.let { ht ->
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 17f
                textPaint.color = Color.rgb(255, 225, 90)
                canvas.drawText("[${ht.title}] ${profile.name}", playerX, playerY - 54f, textPaint)
            }
            if (carriedCarcass != null) {
                drawHousingIcon(canvas, 3, 2, playerX - 18f, playerY - 22f, 46f)
            }
            if (timedActionTimer > 0f && timedActionDuration > 0f) {
                val frac = ((timedActionDuration - timedActionTimer) / timedActionDuration).coerceIn(0f, 1f)
                val barW = 152f
                val bx = playerX - barW / 2f
                val by = playerY - 96f
                paint.color = Color.argb(220, 18, 22, 34)
                canvas.drawRoundRect(bx - 4f, by - 4f, bx + barW + 4f, by + 34f, 8f, 8f, paint)
                paint.color = when (timedActionKind) {
                    1 -> Color.rgb(95, 205, 95)
                    2 -> Color.rgb(215, 155, 65)
                    3 -> Color.rgb(90, 205, 240)
                    4 -> Color.rgb(195, 95, 235)
                    else -> Color.rgb(245, 175, 60)
                }
                canvas.drawRoundRect(bx, by, bx + barW * frac, by + 13f, 4f, 4f, paint)
                // Mini-game Sweet-Spot Track
                val mY = by + 17f
                paint.color = Color.rgb(42, 46, 62)
                canvas.drawRoundRect(bx, mY, bx + barW, mY + 13f, 4f, 4f, paint)
                val swL = bx + (miniSweetCenter - miniSweetHalf).coerceIn(0f, 1f) * barW
                val swR = bx + (miniSweetCenter + miniSweetHalf).coerceIn(0f, 1f) * barW
                paint.color = if (miniGamePerfect) Color.rgb(95, 245, 130) else Color.rgb(245, 205, 55)
                canvas.drawRoundRect(swL, mY, swR, mY + 13f, 3f, 3f, paint)
                val curX = bx + miniCursor * barW
                paint.color = Color.WHITE
                canvas.drawRect(curX - 2.5f, mY - 2f, curX + 2.5f, mY + 15f, paint)

                paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = Color.rgb(230, 210, 155)
                canvas.drawRoundRect(bx - 4f, by - 4f, bx + barW + 4f, by + 34f, 8f, 8f, paint)
                paint.style = Paint.Style.FILL
                textPaint.textAlign = Paint.Align.CENTER; textPaint.textSize = 14f
                textPaint.color = if (miniGamePerfect) Color.rgb(120, 255, 150) else Color.WHITE
                val hint = if (miniGamePerfect) "PERFECT! +BONUS" else if (miniGameTapped) "$timedActionLabel ${String.format("%.1f", timedActionTimer)}s" else "TAP RIGHT IN GOLD ZONE!"
                canvas.drawText(hint, playerX, by - 9f, textPaint)

                // Animated swinging tool beside player
                val swingAng = kotlin.math.sin(worldAnimTime * 18f) * 38f
                canvas.save()
                canvas.translate(playerX + facingX * 26f, playerY - 6f)
                canvas.rotate(swingAng * facingX)
                when (timedActionKind) {
                    1 -> drawAtlasIcon(canvas, stardewGatheringSheet, 0, 0f, 0f, 38f)
                    2 -> drawAtlasIcon(canvas, stardewGatheringSheet, 3, 0f, 0f, 40f)
                    3 -> drawAtlasIcon(canvas, stardewGatheringSheet, 7, 0f, 0f, 40f)
                    4 -> drawItemIcon(canvas, 3, 0f, 0f, 34f)
                    else -> drawHousingIcon(canvas, 0, 1, 0f, 0f, 36f, true)
                }
                canvas.restore()
            }
            if (torchLit) {
                paint.color = Color.argb(65, 255, 190, 75)
                canvas.drawCircle(playerX, playerY, 155f, paint)
                drawHousingIcon(canvas, 3, 3, playerX + 26f, playerY - 12f, 34f, true)
            }
            if (eatAnimTimer > 0f) {
                drawTavernIcon(canvas, 1, 2, playerX + 22f, playerY + 6f, 34f)
            }
            if (drinkAnimTimer > 0f) {
                drawTavernIcon(canvas, 0, 2, playerX - 22f, playerY + 2f, 34f)
            }


            if (sleepOverlayTimer > 0f) {
                val zBob = kotlin.math.sin(worldAnimTime * 5f) * 6f
                drawTavernIcon(canvas, 2, 2, playerX + 18f, playerY - 46f + zBob, 38f)
            }
            if (isDirty) {
                paint.color = Color.argb(195, 175, 22, 22)
                canvas.drawCircle(playerX - 14f, playerY + 10f, 4.5f, paint)
                canvas.drawCircle(playerX + 12f, playerY + 4f, 4f, paint)
                canvas.drawCircle(playerX + 4f, playerY + 16f, 3.5f, paint)
            }
            if (fishCastTimer > 0f || activeOverlay == 9) {
                val bobX = playerX + 56f
                val bobY = playerY + kotlin.math.sin(worldAnimTime * 7f) * 4f
                paint.color = Color.rgb(150, 95, 45)
                paint.strokeWidth = 5f
                canvas.drawLine(playerX + 8f, playerY - 10f, playerX + 36f, playerY - 28f, paint)
                paint.color = Color.argb(200, 220, 240, 255)
                paint.strokeWidth = 2f
                canvas.drawLine(playerX + 36f, playerY - 28f, bobX, bobY, paint)
                paint.color = Color.RED
                canvas.drawCircle(bobX, bobY, 6f, paint)
                paint.color = Color.WHITE
                canvas.drawCircle(bobX, bobY + 3f, 4f, paint)
            }
            if (faintTimer > 0f) {
                paint.color = Color.argb(210, 255, 225, 80)
                for (k in 0..2) {
                    val ang = worldAnimTime * 5f + k * 2.09f
                    canvas.drawCircle(playerX + kotlin.math.cos(ang) * 26f, playerY - 46f + kotlin.math.sin(ang) * 10f, 5f, paint)
                }
            }

            for (v in activeVfx.toList()) {
                if (hypot(v.x - playerX, v.y - playerY) > viewRadiusPx) continue
                val f = ((v.timer / v.duration) * 4f).toInt().coerceIn(0, 3)
                val sheet = when {
                    v.useCombatSlashVfx -> combatProjectilesSheet
                    v.useRaceAuraVfx -> combatRaceAurasSheet
                    v.useGatheringVfx -> stardewGatheringSheet
                    v.useMagicVfx -> magicSpellsVfxSheet
                    v.useSkillVfx -> skillVfxSheet
                    v.useEnvSheet -> envAnimSheet
                    else -> vfxSheet
                }
                val cell = if (v.fixedCell >= 0) v.fixedCell else (v.row * 4 + f)
                drawAtlasIcon(canvas, sheet, cell, v.x, v.y, v.size)
            }
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 21f
            for (ft in floatingTexts.toList()) {
                if (hypot(ft.x - playerX, ft.y - playerY) > viewRadiusPx) continue
                textPaint.color = ft.color
                canvas.drawText(ft.text, ft.x, ft.y, textPaint)
            }

            canvas.restore()

            // Day/Night Atmosphere & Lantern Glow
            val nightAlpha = when {
                timeOfDay >= 20f || timeOfDay < 5f -> 118
                timeOfDay in 18f..20f -> ((timeOfDay - 18f) / 2f * 118f).toInt()
                timeOfDay in 5f..7f -> ((7f - timeOfDay) / 2f * 118f).toInt()
                else -> 0
            }
            if (nightAlpha > 0 && !lowSpecMode) {
                canvas.drawColor(Color.argb(nightAlpha, 8, 12, 32))
                paint.color = Color.argb((nightAlpha * 0.45f).toInt(), 255, 210, 120)
                canvas.drawCircle(width / 2f, height / 2f, 210f, paint)
            }

            // Rain & Thunderstorm Streaks + Lightning Flash
            if (weatherMode != WeatherMode.CLEAR) {
                paint.color = Color.argb(145, 175, 215, 255)
                paint.strokeWidth = 2.5f
                for (drop in raindrops) {
                    canvas.drawLine(drop[0], drop[1], drop[0] - 8f, drop[1] + 22f, paint)
                }
            }
            if (lightningFlash > 0f) {
                canvas.drawColor(Color.argb((lightningFlash * 170).toInt().coerceIn(0, 180), 235, 245, 255))
            }

            if (zoneLoadingTimer > 0f) {
                val loadProg = (1f - zoneLoadingTimer / 0.75f).coerceIn(0.05f, 1f)
                val cx = width / 2f
                val cy = height / 2f
                canvas.drawColor(Color.argb(246, 10, 14, 24))
                strokePaint.color = Color.rgb(215, 175, 90)
                strokePaint.strokeWidth = 3.5f
                canvas.drawRoundRect(48f, 36f, width - 48f, height - 36f, 22f, 22f, strokePaint)

                // Animated Spinning Arcane Rune Emblem
                canvas.save()
                canvas.translate(cx, cy - 88f)
                canvas.rotate(worldAnimTime * 95f)
                drawAtlasIcon(canvas, drakantosHdTilesSheet, 5, 0f, 0f, 118f)
                canvas.restore()

                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 17f
                textPaint.color = Color.rgb(165, 195, 230)
                canvas.drawText("ENTERING REALM", cx, cy - 8f, textPaint)
                textPaint.textSize = 36f
                textPaint.color = Color.rgb(255, 215, 105)
                canvas.drawText(zoneLoadingTitle.uppercase(), cx, cy + 34f, textPaint)
                textPaint.textSize = 19f
                textPaint.color = Color.rgb(140, 235, 180)
                canvas.drawText(zoneLoadingSub, cx, cy + 68f, textPaint)

                // Golden Progress Bar
                val barW = 360f
                paint.color = Color.rgb(28, 36, 54)
                canvas.drawRoundRect(cx - barW / 2f, cy + 92f, cx + barW / 2f, cy + 110f, 9f, 9f, paint)
                paint.color = Color.rgb(240, 190, 75)
                canvas.drawRoundRect(cx - barW / 2f, cy + 92f, cx - barW / 2f + barW * loadProg, cy + 110f, 9f, 9f, paint)
                strokePaint.color = Color.rgb(255, 225, 140)
                strokePaint.strokeWidth = 2f
                canvas.drawRoundRect(cx - barW / 2f, cy + 92f, cx + barW / 2f, cy + 110f, 9f, 9f, strokePaint)

                val tips = listOf(
                    "Tip: Use DODGE to evade boss telegraphs with invulnerability frames!",
                    "Tip: Tap any enemy on screen to lock your Auto-Aim Reticle!",
                    "Tip: Chain 3 basic attacks for a powerful Racial Combo Finisher!",
                    "Tip: Walk inside town buildings or your House Plot to explore interiors!"
                )
                textPaint.textSize = 15f
                textPaint.color = Color.rgb(195, 205, 225)
                canvas.drawText(tips[(zoneLoadingTitle.length) % tips.size], cx, height - 66f, textPaint)
            }

            if (sleepOverlayTimer > 0f) {
                val alpha = ((sleepOverlayTimer / 1.4f) * 200).toInt().coerceIn(0, 220)
                canvas.drawColor(Color.argb(alpha, 10, 12, 26))
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 34f
                textPaint.color = Color.WHITE
                canvas.drawText("Sleeping... Zzz", width / 2f, height / 2f, textPaint)
            }

            // OVERLAY 10: House Plot, Upgrades, Furniture, Forge, Loom, Butchering, Shower & Clothesline
            if (activeOverlay == 10 && activeHousePlot != null) {
                val hp = activeHousePlot!!
                if (!hp.owned) {
                    drawModalFrame(canvas, "${hp.plotName} — FOR SALE (${hp.townName})")
                    val cx = width / 2f
                    drawHousingIcon(canvas, 0, 0, cx, 210f, 120f)
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.textSize = 20f
                    textPaint.color = Color.WHITE
                    canvas.drawText("Build your Wooden Cabin (1 Room, 3 Furniture Slots)", cx, 290f, textPaint)
                    textPaint.textSize = 17f
                    textPaint.color = Color.rgb(160, 230, 255)
                    canvas.drawText("Includes Outdoor Shower Tub & Clothesline on your plot!", cx, 320f, textPaint)
                    drawModalBtn(canvas, cx - 210f, 345f, cx + 210f, 415f, "BUY HOUSE PLOT (${hp.buyPrice}G)", "Your Gold: ${gold}G", Color.rgb(55, 135, 80))
                } else {
                    drawModalFrame(canvas, "${hp.plotName} — ${hp.tierTitle()} | Slots: ${hp.furniture.size}/${hp.maxFurnitureSlots()}")
                    val lx = 105f
                    val lw = (width - 250f) / 2f
                    val rx = lx + lw + 30f

                    val upgLabel = when (hp.tier) {
                        1 -> "UPGRADE TO COTTAGE (2 Rooms) — 150G, 4 Oak, 3 Stone"
                        2 -> "UPGRADE TO MANOR (3 Rooms) — 300G, 4 Elder, 4 Iron"
                        else -> "MAX TIER: STONE MANOR (3 Rooms)"
                    }
                    drawModalBtn(canvas, lx, 128f, lx + lw, 192f, upgLabel, "More rooms = more furniture slots", if (hp.tier < 3) Color.rgb(75, 110, 145) else Color.rgb(65, 75, 85))

                    val showerSub = if (isDirty) "Wash off Blood! (Clean:$cleanClothesCount)" else "You are clean!"
                    drawModalBtn(canvas, lx, 202f, lx + lw, 266f, "TAKE SHOWER (OUTDOOR TUB)", showerSub, if (isDirty) Color.rgb(50, 135, 165) else Color.rgb(52, 68, 82))
                    drawHousingIcon(canvas, 2, 0, lx + 32f, 234f, 44f)

                    val dryLabel = when {
                        hp.driedClothesReady > 0 -> "COLLECT DRIED CLOTHES (+${hp.driedClothesReady})"
                        hp.clothesDrying -> "DRYING OUTSIDE (${hp.dryingTimerSec.toInt()}s)..."
                        else -> "WASH & DRY CLOTHES ($dirtyClothesCount Dirty)"
                    }
                    drawModalBtn(canvas, lx, 276f, lx + lw, 340f, dryLabel, "Hangs outside on plot clothesline", if (hp.driedClothesReady > 0) Color.rgb(55, 145, 75) else Color.rgb(125, 95, 55))
                    drawHousingIcon(canvas, 3, 0, lx + 32f, 308f, 44f)

                    val nextFurn = unplacedFurniture.firstOrNull()
                    val placeTitle = if (nextFurn != null) "PLACE: ${nextFurn.displayName}" else "NO UNPLACED FURNITURE"
                    drawModalBtn(canvas, lx, 350f, lx + lw, 412f, placeTitle, "Bag: ${unplacedFurniture.size} | Buy in Market or Craft!", Color.rgb(95, 75, 125))
                    drawModalBtn(canvas, rx, 128f, rx + lw, 192f, "ENTER HOUSE INTERIOR", "Walk inside your ${hp.tierTitle()}!", Color.rgb(55, 140, 85))

                    if (hp.furniture.isEmpty()) {
                        textPaint.textAlign = Paint.Align.CENTER
                        textPaint.textSize = 18f
                        textPaint.color = Color.LTGRAY
                        canvas.drawText("No furniture placed yet.", rx + lw / 2f, 220f, textPaint)
                        canvas.drawText("Buy Bed, Stove, Potion, Forge & Butcher Table", rx + lw / 2f, 250f, textPaint)
                        canvas.drawText("from Market -> FURNITURE & HOME!", rx + lw / 2f, 280f, textPaint)
                    } else {
                        val fw = (lw - 12f) / 2f
                        hp.furniture.take(8).forEachIndexed { idx, f ->
                            val col = idx % 2
                            val row = idx / 2
                            val fx = rx + col * (fw + 12f)
                            val fy = 124f + row * 72f
                            val sub = when (f) {
                                FurnitureType.BED -> "Sleep (Full HP/EN)"
                                FurnitureType.COOKING_STOVE -> "Cook Meat/Stew/Pie"
                                FurnitureType.POTION_TABLE -> "Brew Potion"
                                FurnitureType.BUTCHERING_TABLE -> carriedCarcass?.let { "Cut $it" } ?: "Bag Rabbit: $smallCarcasses"
                                FurnitureType.SEWING_LOOM -> "Tailor & Sew Clothes"
                                FurnitureType.FORGE_ANVIL -> "Forge Weapons/Armor"
                                FurnitureType.CARPENTER_BENCH -> "Craft Furniture/Torch"
                                FurnitureType.WALL_TORCH -> if (torchLit) "Torch Lit!" else "Light Torch"
                                FurnitureType.OAK_TABLE -> "Dining Bonus (+5 HP)"
                                FurnitureType.BOOKCASE -> "Study (+10 Craft XP)"
                                FurnitureType.STORAGE_CHEST -> "Safe Stash"
                            }
                            drawModalBtn(canvas, fx, fy, fx + fw, fy + 64f, f.displayName, sub, Color.rgb(62, 74, 96))
                            drawHousingIcon(canvas, f.spriteCol, f.spriteRow, fx + 24f, fy + 32f, 32f, f.useCraftSheet)
                        }
                    }
                }
            }

            // OVERLAY 11: Tavern & Inn, Lv.20 Mastery Shops, Shop Furniture & Sit/Eat/Drink/Sleep
            if (activeOverlay == 11) {
                val cookLv = mLevel(MasteryType.COOKING)
                drawModalFrame(canvas, "TAVERN & PROFESSION SHOPS | Cook Lv.$cookLv | Tavern: ${if (tavernOpen) "OPEN" else "CLOSED"}")
                val tbW = (width - 250f) / 3f
                val tNames = listOf("MY TAVERN & ROOMS", "LV.20 SHOPS", "SIT / EAT / DRINK / SLEEP")
                tNames.forEachIndexed { idx, nm ->
                    val bx = 100f + idx * (tbW + 25f)
                    drawModalBtn(canvas, bx, 112f, bx + tbW, 152f, nm, "", if (tavernTab == idx) Color.rgb(175, 105, 45) else Color.rgb(48, 55, 74))
                }
                val lx = 105f
                val lw = (width - 250f) / 2f
                val rx = lx + lw + 30f

                when (tavernTab) {
                    0 -> {
                        val openColor = if (tavernOpen) Color.rgb(55, 145, 75) else Color.rgb(145, 75, 55)
                        val canOpen = cookLv >= 5 || mLevel(MasteryType.TRADING) >= 5
                        drawModalBtn(canvas, lx, 164f, lx + lw, 224f, if (tavernOpen) "TAVERN OPEN (Tap to Close)" else "OPEN TAVERN & INN", if (canOpen) "Meals:$tavernMealsStock Ale:$tavernAleStock | Auto-income ON" else "Need Cooking or Trading Lv.5!", openColor)
                        drawModalBtn(canvas, lx, 234f, lx + lw, 294f, "COOK TAVERN MEAL + ALE", "1 Raw Meat -> +1 Meal & +1 Ale (+18 Cook XP)", Color.rgb(155, 95, 45))
                        drawTavernIcon(canvas, 1, 2, lx + 30f, 264f, 38f)

                        // Shop Furniture Purchase & Place
                        val nextSF = ShopFurnitureType.values().firstOrNull { it !in shopFurniture }
                        val sfTitle = nextSF?.let { "BUY SHOP FURNITURE: ${it.displayName} (${it.priceGold}G)" } ?: "ALL SHOP FURNITURE OWNED!"
                        val sfSub = nextSF?.bonusDesc ?: "Equipped: ${shopFurniture.size}/5 Tavern Upgrades"
                        drawModalBtn(canvas, lx, 304f, lx + lw, 372f, sfTitle, sfSub, Color.rgb(75, 95, 130))
                        if (nextSF != null) drawTavernIcon(canvas, nextSF.spriteCol, nextSF.spriteRow, lx + 30f, 338f, 38f)

                        // 4 Progressive Sleep Rooms (less expensive -> more expensive!)
                        tavernRooms.forEachIndexed { idx, rm ->
                            val ry = 164f + idx * 62f
                            val rTitle = if (rm.unlocked) "${rm.title} (Charges ${rm.sleepPriceGold}G)" else "CRAFT ${rm.title} (${rm.sleepPriceGold}G/night)"
                            val rSub = if (rm.unlocked) "READY — Patrons & Players pay ${rm.sleepPriceGold}G" else "Cost: ${rm.craftGoldCost}G, ${rm.oakCost} Wood, ${rm.fabricCost} Cloth"
                            drawModalBtn(canvas, rx, ry, rx + lw, ry + 54f, rTitle, rSub, if (rm.unlocked) Color.rgb(52, 120, 82) else Color.rgb(72, 62, 54))
                            drawTavernIcon(canvas, 1, 1, rx + 24f, ry + 27f, 32f)
                        }
                    }
                    1 -> {
                        ProfessionShopType.values().drop(1).forEachIndexed { idx, ps ->
                            val col = if (idx % 2 == 0) lx else rx
                            val rowY = 168f + (idx / 2) * 114f
                            val curLv = mLevel(ps.reqMastery)
                            val unlocked = curLv >= ps.reqLevel || ps in unlockedProfShops
                            val sTitle = if (unlocked) "${ps.title} [OPEN]" else "${ps.title} (LOCKED)"
                            val sSub = if (unlocked) "Tap to Earn +85G Masterwork Commission!" else "Need ${ps.reqMastery.displayName} Lv.${ps.reqLevel} (Now Lv.$curLv)"
                            drawModalBtn(canvas, col, rowY, col + lw, rowY + 98f, sTitle, sSub, if (unlocked) Color.rgb(95, 72, 145) else Color.rgb(50, 52, 62))
                            drawTavernIcon(canvas, ps.spriteCol, ps.spriteRow, col + 34f, rowY + 49f, 48f)
                            if (unlocked) drawTavernIcon(canvas, 1, 3, col + lw - 30f, rowY + 28f, 30f)
                        }
                    }
                    else -> {
                        drawModalBtn(canvas, lx, 168f, lx + lw, 268f, if (isSitting) "STAND UP" else "SIT IN TAVERN CHAIR", "Restores +5 HP/s & +6 Energy/s", if (isSitting) Color.rgb(55, 135, 95) else Color.rgb(75, 95, 135))
                        drawTavernIcon(canvas, 3, 3, lx + 34f, 218f, 48f)

                        drawModalBtn(canvas, rx, 168f, rx + lw, 268f, "EAT HOT TAVERN MEAL (15G)", "Restores +45 Hunger & +30 HP (Animated)", Color.rgb(165, 105, 45))
                        drawTavernIcon(canvas, 1, 2, rx + 34f, 218f, 48f)

                        drawModalBtn(canvas, lx, 286f, lx + lw, 386f, "DRINK TAVERN ALE (12G)", "Restores +25 Energy & +15 HP (Animated)", Color.rgb(145, 85, 55))
                        drawTavernIcon(canvas, 0, 2, lx + 34f, 336f, 48f)

                        val bestRoom = tavernRooms.lastOrNull { it.unlocked }
                        val sleepCost = if (bestRoom != null) 0 else 25
                        val sleepTitle = if (bestRoom != null) "SLEEP IN ${bestRoom.title} (FREE)" else "RENT INN ROOM TO SLEEP (25G)"
                        drawModalBtn(canvas, rx, 286f, rx + lw, 386f, sleepTitle, "100% HP & Energy + Lullaby Zzz", Color.rgb(65, 85, 145))
                        drawTavernIcon(canvas, 2, 2, rx + 34f, 336f, 48f)
                    }
                }
            }

            // Modern MMORPG Top-Left Hero Portrait & Status Frame
            val maxHp = effectiveMaxHp()
            val townHere = currentTown()
            paint.color = Color.argb(210, 14, 17, 28)
            canvas.drawRoundRect(16f, 14f, 535f, 152f, 16f, 16f, paint)
            strokePaint.color = Color.argb(150, 215, 175, 85)
            strokePaint.strokeWidth = 2f
            canvas.drawRoundRect(16f, 14f, 535f, 152f, 16f, 16f, strokePaint)
            // Live Hero Portrait in Gold Ornate Frame
            val hSheet = if (profile.gender == Gender.FEMALE) heroesFemaleSheet else heroesMaleSheet
            val hCell = ClassCatalog.heroSpriteCell(profile.race, profile.classPath)
            srcRect.set((hCell % 4) * 256, (hCell / 4) * 256, ((hCell % 4) + 1) * 256, ((hCell / 4) + 1) * 256)
            dstRect.set(22f, 22f, 76f, 76f)
            canvas.drawBitmap(hSheet, srcRect, dstRect, pixelPaint)
            drawAtlasIcon(canvas, mmorpgUiSheet, 0, 49f, 49f, 66f)

            textPaint.textAlign = Paint.Align.LEFT
            textPaint.textSize = 18f
            textPaint.color = Color.WHITE
            val clsTitle = unlockedHiddenClass?.name ?: profile.classPath.titleForLevel(playerLevel)
            val tx = (playerX / tileSize).toInt()
            val ty = (playerY / tileSize).toInt()
            val biomeName = when {
                tx in 94..116 && ty in 38..56 -> "Crystal Cave"
                tx > 64 && ty > 64 -> "Obsidian Wastes"
                tx > 64 && ty in 34..64 -> "Arcane Grove"
                tx > 64 && ty < 34 -> "Rocky Highlands"
                tx < 54 && ty < 34 -> "Pine Forest"
                else -> "Meadows"
            }
            val locLabel = "${currentZoneId.title} (${currentZoneId.levelRange})"
            canvas.drawText("${profile.name} | $clsTitle Lv.$playerLevel | $locLabel", 86f, 38f, textPaint)

            // HP & Hunger Bars
            paint.color = Color.DKGRAY
            canvas.drawRoundRect(86f, 48f, 285f, 64f, 6f, 6f, paint)
            paint.color = Color.rgb(210, 52, 52)
            canvas.drawRoundRect(86f, 48f, 86f + 199f * (playerHp / maxHp.toFloat()).coerceIn(0f, 1f), 64f, 6f, 6f, paint)

            paint.color = Color.DKGRAY
            canvas.drawRoundRect(298f, 48f, 518f, 64f, 6f, 6f, paint)
            paint.color = if (hunger < 15f) Color.RED else Color.rgb(230, 155, 42)
            canvas.drawRoundRect(298f, 48f, 298f + 220f * (hunger / 100f), 64f, 6f, 6f, paint)

            textPaint.textSize = 15f
            textPaint.color = Color.WHITE
            canvas.drawText("HP $playerHp/$maxHp  DEF:${effectiveDefense()}", 86f, 82f, textPaint)
            val enTag = if (jailTimerSec > 0f) "JAILED ${(jailTimerSec / 60f).toInt()}m" else if (faintTimer > 0f) "FAINTED" else if (energy < 25f) "EXHAUSTED" else "${energy.toInt()}%"
            canvas.drawText("Hunger ${hunger.toInt()}% | Energy $enTag", 298f, 82f, textPaint)

            val maxMp = effectiveMaxMana()
            paint.color = Color.DKGRAY
            canvas.drawRoundRect(86f, 88f, 285f, 100f, 5f, 5f, paint)
            paint.color = Color.rgb(55, 135, 245)
            canvas.drawRoundRect(86f, 88f, 86f + 199f * (playerMana / maxMp.toFloat()).coerceIn(0f, 1f), 100f, 5f, 5f, paint)
            textPaint.textSize = 14f
            textPaint.color = Color.rgb(160, 215, 255)
            canvas.drawText("MP ${playerMana.toInt()}/$maxMp | Arrows: $arrows", 298f, 99f, textPaint)

            textPaint.color = Color.rgb(255, 215, 110)
            val hr = timeOfDay.toInt()
            val phase = if (soundEngine.isNight) "Night" else "Day"
            val wIcon = when (weatherMode) { WeatherMode.CLEAR -> "Clear"; WeatherMode.RAIN -> "Rain"; WeatherMode.THUNDERSTORM -> "Storm" }
            canvas.drawText("Gold: $gold | ATK:${effectiveAttack()} MAG:${effectiveMagic()} | $phase ${hr}:00 ($wIcon)", 28f, 118f, textPaint)

            val debuffText = if (activeDebuffs.isEmpty()) townHere?.let { "Town Buff: ${it.market.activeBuff.title}" } ?: activeEventBanner
            else "Debuff: " + activeDebuffs.joinToString(", ") { "${it.type.label} (${it.remainingSec.toInt()}s)" }
            textPaint.color = if (activeDebuffs.isEmpty()) Color.rgb(175, 225, 255) else Color.rgb(255, 120, 120)
            canvas.drawText(debuffText, 28f, 132f, textPaint)
            if (carriedCarcass != null || isDirty || smallCarcasses > 0 || dirtyClothesCount > 0) {
                val cleanTag = if (isDirty) "DIRTY (BLOOD) — Shower at Plot!" else "Clean:$cleanClothesCount Dry/Dirty:$dirtyClothesCount"
                val carryTag = carriedCarcass?.let { "Carrying: $it | " } ?: if (smallCarcasses > 0) "Bag Carcass:$smallCarcasses | " else ""
                textPaint.color = if (isDirty) Color.rgb(255, 105, 105) else Color.rgb(255, 220, 140)
                canvas.drawText("$carryTag$cleanTag", 28f, 155f, textPaint)
            }

            if (rewardBannerTimer > 0f) {
                val rbW = 540f
                val rbL = (width - rbW) / 2f
                val rbT = 98f
                paint.color = Color.argb(232, 22, 26, 46)
                canvas.drawRoundRect(rbL, rbT, rbL + rbW, rbT + 66f, 14f, 14f, paint)
                strokePaint.color = Color.rgb(255, 215, 85)
                strokePaint.strokeWidth = 2.5f
                canvas.drawRoundRect(rbL, rbT, rbL + rbW, rbT + 66f, 14f, 14f, strokePaint)
                drawAtlasIcon(canvas, rewardChestsSheet, rewardBannerCell, rbL + 38f, rbT + 33f, 48f)
                textPaint.textAlign = Paint.Align.LEFT
                textPaint.textSize = 16f
                textPaint.color = Color.rgb(255, 225, 95)
                canvas.drawText(rewardBannerTitle, rbL + 72f, rbT + 28f, textPaint)
                textPaint.textSize = 14f
                textPaint.color = Color.rgb(175, 240, 195)
                canvas.drawText(rewardBannerSub, rbL + 72f, rbT + 50f, textPaint)
            }
            if (globalNotifTimer > 0f && globalNotifBanner != null) {
                val bw = 540f
                val bx = (width - bw) / 2f
                paint.color = Color.argb(215, 28, 22, 42)
                tmpDst.set(bx, 68f, bx + bw, 108f)
                canvas.drawRoundRect(tmpDst, 14f, 14f, paint)
                strokePaint.color = Color.rgb(255, 210, 80)
                canvas.drawRoundRect(tmpDst, 14f, 14f, strokePaint)
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 17f
                textPaint.color = Color.rgb(255, 230, 115)
                canvas.drawText("WORLD: ${globalNotifBanner}", width / 2f, 94f, textPaint)
            }

            // Top-Right Dedicated Menu Buttons (STATS, BAG, CRAFT, TOWNS)
            val statsLabel = if (statPoints > 0) "STATS (+$statPoints)" else "LEVEL/STATS"
            drawToolbarButton(canvas, statsBtnRect, statsLabel, if (statPoints > 0) Color.rgb(45, 145, 95) else Color.rgb(45, 55, 78), activeOverlay == 4)
            drawToolbarButton(canvas, bagBtnRect, "INVENTORY", Color.rgb(65, 85, 135), activeOverlay == 3)
            drawToolbarButton(canvas, craftBtnRect, "CRAFT", Color.rgb(135, 80, 55), activeOverlay == 1)
            drawToolbarButton(canvas, muteBtnRect, if (soundEngine.isMuted) "MUTED" else "AUDIO", if (soundEngine.isMuted) Color.rgb(90, 50, 50) else Color.rgb(50, 110, 95), !soundEngine.isMuted)
            drawToolbarButton(canvas, townsBtnRect, "TOWNS", Color.rgb(95, 65, 135), activeOverlay == 5)
            val zoneLabel = if (isSafeZone()) Strings.t("safe_town") else Strings.t("wild_zone")
            val zoneColor = if (isSafeZone()) Color.rgb(45, 125, 75) else Color.rgb(150, 70, 50)
            drawToolbarButton(canvas, pvpBtnRect, zoneLabel, zoneColor, isSafeZone())
            drawToolbarButton(canvas, saveBtnRect, "SAVE", Color.rgb(45, 135, 85), false)
            val skBtnLabel = if (skillPoints > 0) "SKILLS (+$skillPoints)" else "SKILLS"
            drawToolbarButton(canvas, skillsBtnRect, skBtnLabel, if (skillPoints > 0) Color.rgb(55, 130, 185) else Color.rgb(65, 85, 125), activeOverlay == 13)
            drawToolbarButton(canvas, storyBtnRect, "STORY", Color.rgb(145, 90, 165), activeOverlay == 12)

            // Top-Center MMORPG Boss Target & Cast Bar
            val hudBoss = synchronized(this) {
                enemies.filter { it.isEventBoss && hypot(playerX - it.x, playerY - it.y) < 560f }
                    .minByOrNull { hypot(playerX - it.x, playerY - it.y) }
            }
            if (hudBoss != null) {
                val bW = 460f
                val bL = (width - bW) / 2f
                val bT = 14f
                paint.color = Color.argb(215, 24, 12, 22)
                canvas.drawRoundRect(bL, bT, bL + bW, bT + 66f, 12f, 12f, paint)
                strokePaint.color = if (hudBoss.enraged) Color.rgb(255, 85, 55) else Color.rgb(220, 170, 75)
                strokePaint.strokeWidth = 2.5f
                canvas.drawRoundRect(bL, bT, bL + bW, bT + 66f, 12f, 12f, strokePaint)
                drawAtlasIcon(canvas, mmorpgUiSheet, if (hudBoss.summonedMinions) 7 else 6, bL + 26f, bT + 24f, 34f)
                val pTag = when {
                    hudBoss.summonedMinions -> "PHASE III"
                    hudBoss.enraged -> "PHASE II"
                    else -> "BOSS"
                }
                textPaint.textAlign = Paint.Align.LEFT
                textPaint.textSize = 16f
                textPaint.color = Color.rgb(255, 225, 110)
                canvas.drawText("${hudBoss.name} Lv.${hudBoss.level} [$pTag]", bL + 48f, bT + 26f, textPaint)
                val bRatio = (hudBoss.hp.toFloat() / hudBoss.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                paint.color = Color.rgb(48, 22, 28)
                canvas.drawRoundRect(bL + 48f, bT + 34f, bL + bW - 14f, bT + 52f, 6f, 6f, paint)
                paint.color = if (hudBoss.enraged) Color.rgb(255, 70, 45) else Color.rgb(205, 45, 95)
                canvas.drawRoundRect(bL + 48f, bT + 34f, bL + 48f + (bW - 62f) * bRatio, bT + 52f, 6f, 6f, paint)
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 13f
                textPaint.color = Color.WHITE
                canvas.drawText("${hudBoss.hp}/${hudBoss.maxHp} (${(bRatio * 100).toInt()}%)", bL + 48f + (bW - 62f) / 2f, bT + 48f, textPaint)
                if (hudBoss.telegraphTimer > 0f) {
                    val cProg = (1f - hudBoss.telegraphTimer / hudBoss.telegraphDuration.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                    paint.color = Color.argb(220, 35, 18, 12)
                    canvas.drawRoundRect(bL + 60f, bT + 72f, bL + bW - 60f, bT + 92f, 6f, 6f, paint)
                    paint.color = Color.rgb(255, 145, 45)
                    canvas.drawRoundRect(bL + 60f, bT + 72f, bL + 60f + (bW - 120f) * cProg, bT + 92f, 6f, 6f, paint)
                    textPaint.textSize = 12f
                    textPaint.color = Color.WHITE
                    canvas.drawText("CASTING: ${hudBoss.skillName.uppercase()}", width / 2f, bT + 86f, textPaint)
                }
            }

            // Live Corner Minimap (Top-Right below Toolbar)
            val mmSize = 112f
            val mmL = width - mmSize - 18f
            val mmT = 128f
            paint.color = Color.argb(195, 14, 20, 30)
            canvas.drawRoundRect(mmL, mmT, mmL + mmSize, mmT + mmSize, 14f, 14f, paint)
            strokePaint.color = Color.argb(145, 215, 175, 85)
            strokePaint.strokeWidth = 2f
            canvas.drawRoundRect(mmL, mmT, mmL + mmSize, mmT + mmSize, 14f, 14f, strokePaint)
            val mmCx = mmL + mmSize / 2f
            val mmCy = mmT + mmSize / 2f
            val mmScale = 0.042f
            for (st in stations) {
                if (st.kind == "ZONE_GATE" || st.kind == "BUILDING_DOOR") {
                    val dx = (st.tx * tileSize - playerX) * mmScale
                    val dy = (st.ty * tileSize - playerY) * mmScale
                    if (abs(dx) < mmSize * 0.44f && abs(dy) < mmSize * 0.44f) {
                        paint.color = Color.CYAN
                        canvas.drawCircle(mmCx + dx, mmCy + dy, 3.2f, paint)
                    }
                }
            }
            for (npc in livingNpcs) {
                if (npc.spriteType >= 100) {
                    val dx = (npc.x - playerX) * mmScale
                    val dy = (npc.y - playerY) * mmScale
                    if (abs(dx) < mmSize * 0.44f && abs(dy) < mmSize * 0.44f) {
                        paint.color = Color.YELLOW
                        canvas.drawCircle(mmCx + dx, mmCy + dy, 3.2f, paint)
                    }
                }
            }
            synchronized(this) {
                for (e in enemies) {
                    val dx = (e.x - playerX) * mmScale
                    val dy = (e.y - playerY) * mmScale
                    if (abs(dx) < mmSize * 0.44f && abs(dy) < mmSize * 0.44f) {
                        paint.color = if (e.isEventBoss) Color.MAGENTA else if (e.isHuntable) Color.rgb(160, 220, 120) else Color.RED
                        canvas.drawCircle(mmCx + dx, mmCy + dy, if (e.isEventBoss) 4.5f else 2.5f, paint)
                    }
                }
            }
            if (activeWorldEventType >= 0 && !currentZoneId.isInterior) {
                val ex = (activeWorldEventX - playerX) * mmScale
                val ey = (activeWorldEventY - playerY) * mmScale
                if (abs(ex) < mmSize * 0.44f && abs(ey) < mmSize * 0.44f) {
                    paint.color = Color.rgb(255, 225, 65)
                    canvas.drawCircle(mmCx + ex, mmCy + ey, 4.4f, paint)
                }
            }
            paint.color = Color.WHITE
            canvas.drawCircle(mmCx, mmCy, 3.8f, paint)

            // Bottom-Left Beveled MMORPG MOVE Joystick
            paint.color = Color.argb(115, 12, 16, 26)
            canvas.drawCircle(joyCenterX, joyCenterY, 88f, paint)
            strokePaint.color = if (joyPointerId != -1) Color.argb(210, 100, 225, 255) else Color.argb(165, 225, 190, 110)
            strokePaint.strokeWidth = 2.6f
            canvas.drawCircle(joyCenterX, joyCenterY, 88f, strokePaint)
            paint.color = Color.argb(75, 255, 255, 255)
            canvas.drawCircle(joyCenterX, joyCenterY - 70f, 3.5f, paint)
            canvas.drawCircle(joyCenterX, joyCenterY + 70f, 3.5f, paint)
            canvas.drawCircle(joyCenterX - 70f, joyCenterY, 3.5f, paint)
            canvas.drawCircle(joyCenterX + 70f, joyCenterY, 3.5f, paint)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 13f
            textPaint.color = Color.argb(190, 235, 220, 175)
            canvas.drawText("MOVE", joyCenterX, joyCenterY - 52f, textPaint)
            paint.color = Color.argb(110, 0, 0, 0)
            canvas.drawCircle(joyKnobX, joyKnobY + 3f, 35f, paint)
            paint.color = if (joyPointerId != -1) Color.rgb(120, 220, 255) else Color.argb(215, 225, 232, 245)
            canvas.drawCircle(joyKnobX, joyKnobY, 33f, paint)
            paint.color = Color.argb(80, 255, 255, 255)
            canvas.drawCircle(joyKnobX - 6f, joyKnobY - 6f, 14f, paint)

            // Bottom-Right Separate Action Buttons (ATTACK, CAST, ACT, EAT)
            val atkSub = when (equippedWeapon.category) {
                WeaponCategory.CLOSE -> "${equippedWeapon.resourceCost} EN"
                WeaponCategory.RANGE -> "ARW:$arrows"
                WeaponCategory.MAGICAL -> "${equippedWeapon.resourceCost} MP"
            }
            val atkCol = if (comboWindowTimer > 0f && comboStep == 2) Color.argb(225, 225, 130, 35) else Color.argb(200, 195, 55, 50)
            val atkLbl = if (comboWindowTimer > 0f && comboStep == 2) "FINISH!" else "ATTACK"
            drawActionCircle(canvas, atkBtnX, atkBtnY, btnRadius, atkLbl, atkSub, atkCol)
            if (comboWindowTimer > 0f) {
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 14f
                textPaint.color = if (comboStep == 2) Color.rgb(255, 215, 75) else Color.CYAN
                val cText = if (comboStep == 2) "COMBO 3/3 READY" else "COMBO ${comboStep}/3"
                canvas.drawText(cText, atkBtnX, atkBtnY - btnRadius - 10f, textPaint)
            }
            val dSub = if (dodgeCooldown > 0f) "${"%.1f".format(dodgeCooldown)}s" else "Evade"
            val dCol = if (dodgeCooldown > 0f) Color.argb(145, 55, 65, 85) else Color.argb(215, 45, 155, 185)
            val dRatio = (dodgeCooldown / 1.65f).coerceIn(0f, 1f)
            drawActionCircle(canvas, dodgeBtnX, dodgeBtnY, btnRadius - 6f, "DODGE", dSub, dCol, dRatio)
            val spLbl = if (isSprintingNow) "RUN+" else "SPRINT"
            val spSub = if (sprintToggled) "ON" else "Auto"
            val spCol = if (sprintToggled || isSprintingNow) Color.argb(220, 60, 175, 115) else Color.argb(175, 55, 75, 105)
            drawActionCircle(canvas, sprintBtnX, sprintBtnY, btnRadius - 10f, spLbl, spSub, spCol)
            // Contextual [ACT] Prompt Pill
            val nearActLabel = stations.minByOrNull { hypot(it.tx * tileSize - playerX, it.ty * tileSize - playerY) }
                ?.takeIf { !it.kind.startsWith("DECOR_") && hypot(it.tx * tileSize - playerX, it.ty * tileSize - playerY) < 76f }
                ?.label
            if (nearActLabel != null) {
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 13f
                textPaint.color = Color.rgb(160, 255, 180)
                canvas.drawText(nearActLabel.take(22), actBtnX, actBtnY - btnRadius - 6f, textPaint)
            }
            for (i in 0..3) {
                val sk = skillSlots[i]
                val cd = skillCooldowns[i]
                val locked = sk == null || (sk.isMagical && profile.hasRestriction(Restriction.NO_MAGIC)) || (playerLevel < sk.minLevel)
                val col = when {
                    sk == null -> Color.argb(145, 45, 50, 65)
                    locked -> Color.argb(135, 80, 65, 75)
                    cd > 0f -> Color.argb(150, 55, 65, 85)
                    sk.isRacial -> Color.argb(215, 135, 75, 185)
                    else -> Color.argb(215, 50, 120, 210)
                }
                val lbl = sk?.shortLabel ?: "LOCKED"
                val sub = when {
                    sk == null -> "🔒"
                    playerLevel < sk.minLevel -> "LV.${sk.minLevel}"
                    locked -> "🔒"
                    cd > 0f -> "${cd.toInt() + 1}s"
                    sk.isRacial -> "RACE"
                    else -> "CLASS"
                }
                val skRatio = if (sk != null && sk.cooldownSec > 0f) (cd / sk.cooldownSec).coerceIn(0f, 1f) else 0f
                drawActionCircle(canvas, skBtnX[i], skBtnY[i], skRadius, lbl, sub, col, skRatio)
                val iconCell = if (sk == null || locked) 14 else sk.iconCell.coerceIn(0, 15)
                val ic = iconCell % 4; val ir = iconCell / 4
                srcRect.set(ic * 256, ir * 256, (ic + 1) * 256, (ir + 1) * 256)
                dstRect.set(skBtnX[i] - 18f, skBtnY[i] - skRadius - 2f, skBtnX[i] + 18f, skBtnY[i] - skRadius + 34f)
                canvas.drawBitmap(skillIconsSheet, srcRect, dstRect, pixelPaint)
            }
            drawActionCircle(canvas, actBtnX, actBtnY, btnRadius - 4f, "ACT", "Use", Color.argb(200, 55, 155, 80))
            drawActionCircle(canvas, eatBtnX, eatBtnY, btnRadius - 4f, "EAT", "${foodBag.size}", Color.argb(200, 205, 135, 40))

            // OVERLAY 1: Craft & Town Shops
            if (activeOverlay == 1) {
                val cSt = masteries[MasteryType.CRAFTING]!!
                drawModalFrame(canvas, "CRAFTING | Lv.${cSt.level} (${cSt.xp}/${cSt.xpNeeded()}) | Fail: ${craftFailChance(cSt.level)}% | Clothes: $equippedClothesName")
                val tbW = (width - 266f) / 5f
                val branches = listOf(
                    "WEAPONS",
                    "ARMOR",
                    "TAILOR",
                    if (craftBranch == 3) "TOOLS (${craftToolPage + 1}/3)" else "TOOLS",
                    if (craftBranch == 4) "FURN (${craftFurnPage + 1}/3)" else "FURNITURE"
                )
                branches.forEachIndexed { bIdx, bName ->
                    val bx = 100f + bIdx * (tbW + 16f)
                    drawModalBtn(canvas, bx, 112f, bx + tbW, 152f, bName, "", if (craftBranch == bIdx) Color.rgb(185, 110, 50) else Color.rgb(48, 55, 74))
                }
                val lx = 105f
                val lw = (width - 250f) / 2f
                val rx = lx + lw + 30f
                when (craftBranch) {
                    0 -> {
                        drawModalBtn(canvas, lx, 166f, lx + lw * 0.56f, 224f, "FORGE RACE WEAPON", "Fee: ${shopFeeGold(15)}G | +20 XP", Color.rgb(165, 65, 65))
                        drawModalBtn(canvas, lx + lw * 0.58f, 166f, lx + lw, 224f, "CRAFT 30 ARROWS", "1 Wood + 1 Flint (Have $arrows)", Color.rgb(125, 105, 50))
                        CraftBranchCatalog.masterworkWeapons.forEachIndexed { idx, (reqLv, w, tag) ->
                            val col = if (idx < 2) lx else rx
                            val rowY = if (idx < 2) 236f + idx * 82f else 166f + (idx - 2) * 82f
                            val unlocked = cSt.level >= reqLv
                            val rec = w.recipe.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
                            drawModalBtn(canvas, col, rowY, col + lw, rowY + 72f, "${w.name} (ATK+${w.baseDamage})", if (unlocked) "$tag | $rec" else "LOCKED: Need Craft Lv.$reqLv", if (unlocked) Color.rgb(75, 62, 92) else Color.rgb(45, 48, 56))
                        }
                    }
                    1 -> {
                        drawModalBtn(canvas, lx, 166f, lx + lw, 224f, "SMITH RACE ARMOR", "Shop Fee: ${shopFeeGold(15)}G | +20 Craft XP", Color.rgb(65, 105, 175))
                        CraftBranchCatalog.masterworkArmors.forEachIndexed { idx, (reqLv, a, tag) ->
                            val col = if (idx < 2) lx else rx
                            val rowY = if (idx < 2) 236f + idx * 82f else 166f + (idx - 2) * 82f
                            val unlocked = cSt.level >= reqLv
                            val rec = a.recipe.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
                            drawModalBtn(canvas, col, rowY, col + lw, rowY + 72f, "${a.name} (DEF+${a.defBonus})", if (unlocked) "$tag | $rec" else "LOCKED: Need Craft Lv.$reqLv", if (unlocked) Color.rgb(62, 82, 105) else Color.rgb(45, 48, 56))
                        }
                    }
                    2 -> {
                        drawModalBtn(canvas, lx, 166f, lx + lw, 224f, "SEW CLEAN CLOTHES", "2 Leather or 1 Leather + 1 Linen", Color.rgb(65, 130, 95))
                        CraftBranchCatalog.normalClothes.forEachIndexed { idx, cl ->
                            val col = if (idx < 2) lx else rx
                            val rowY = if (idx < 2) 236f + idx * 82f else 166f + (idx - 2) * 82f
                            val unlocked = cSt.level >= cl.minCraftLv
                            val rec = cl.recipe.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
                            drawModalBtn(canvas, col, rowY, col + lw, rowY + 72f, "${cl.name} (+${cl.hpBonus}HP)", if (unlocked) rec else "LOCKED: Craft Lv.${cl.minCraftLv}", if (unlocked) Color.rgb(88, 72, 110) else Color.rgb(45, 48, 56))
                            drawHousingIcon(canvas, cl.spriteCol, cl.spriteRow, col + 30f, rowY + 36f, 40f, true)
                        }
                    }
                    3 -> {
                        drawModalBtn(canvas, lx, 166f, rx + lw, 224f, "EQUIPPED TOOLS: Hoe T$hoeTier | Axe T$axeTier | Pick T$pickaxeTier | Rod T$rodTier", "Higher Tier Tools speed up gathering & boost yields! Tap TOOLS tab to cycle Tier.", Color.rgb(55, 95, 130))
                        CraftBranchCatalog.gatheringTools.drop(craftToolPage * 4).take(4).forEachIndexed { idx, td ->
                            val col = if (idx % 2 == 0) lx else rx
                            val rowY = 236f + (idx / 2) * 82f
                            val owned = toolTierFor(td.kind) >= td.tier
                            val unlocked = cSt.level >= td.minCraftLv
                            val rec = td.recipe.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
                            val sub = when {
                                owned -> "OWNED (+${td.speedBonusPct}% Spd, +${td.yieldBonus} Yield)"
                                unlocked -> "+${td.speedBonusPct}% Spd | $rec"
                                else -> "LOCKED: Need Craft Lv.${td.minCraftLv}"
                            }
                            val bgCol = if (owned) Color.rgb(52, 115, 72) else if (unlocked) Color.rgb(75, 90, 115) else Color.rgb(45, 48, 56)
                            drawModalBtn(canvas, col, rowY, col + lw, rowY + 72f, td.name, sub, bgCol)
                            drawAtlasIcon(canvas, stardewGatheringSheet, td.spriteCell, col + 30f, rowY + 36f, 38f)
                        }
                    }
                    else -> {
                        drawModalBtn(canvas, lx, 166f, lx + lw, 224f, "CRAFT TORCH (Lit: ${if (torchLit) "ON" else "OFF"})", "1 Oak Wood + 1 Flint (Have: $torches)", Color.rgb(185, 110, 40))
                        drawHousingIcon(canvas, 3, 3, lx + 30f, 195f, 38f, true)
                        drawModalBtn(canvas, rx, 166f, rx + lw, 224f, "BUILD CAMPFIRE & BED HERE", "2 Wood, 1 Linen, 1 Rope, 1 Flint", Color.rgb(60, 140, 78))
                        CraftBranchCatalog.furnitureRecipes.drop(craftFurnPage * 4).take(4).forEachIndexed { idx, fr ->
                            val col = if (idx % 2 == 0) lx else rx
                            val rowY = 236f + (idx / 2) * 82f
                            val unlocked = cSt.level >= fr.minCraftLv
                            val rec = fr.recipe.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
                            drawModalBtn(canvas, col, rowY, col + lw, rowY + 72f, "CRAFT ${fr.furniture.displayName}", if (unlocked) rec else "LOCKED: Craft Lv.${fr.minCraftLv}", if (unlocked) Color.rgb(75, 65, 52) else Color.rgb(45, 48, 56))
                            drawHousingIcon(canvas, fr.furniture.spriteCol, fr.furniture.spriteRow, col + 30f, rowY + 36f, 38f, fr.furniture.useCraftSheet)
                        }
                    }
                }
            }

            // OVERLAY 2: Local Town Market (Hourly Dynamic Prices + House Furniture)
            if (activeOverlay == 2 && activeMarketTown != null) {
                val t = activeMarketTown!!
                val m = t.market
                val selMat = marketListMats[marketMatIdx % marketListMats.size]
                val estPrice = m.estimatedPrice(selMat)
                val trend = m.priceTrendPct(selMat)
                val trendStr = if (trend >= 0) "+${trend}%" else "${trend}%"
                drawModalFrame(canvas, "${t.name} ADVENTURER'S MARKET | Gold: $gold | Active Quests: ${AdventureHouse.guildTasks.size}")
                val lx = 110f
                val totalW = width - 220f
                val tabW = (totalW - 24f) / 3f
                val t1x = lx
                val t2x = lx + tabW + 12f
                val t3x = lx + (tabW + 12f) * 2f
                drawModalBtn(canvas, t1x, 112f, t1x + tabW, 152f, "MARKET & NPC STALL", "NPCs buy your listed goods!", if (marketTab == 0) Color.rgb(65, 115, 85) else Color.rgb(45, 50, 68))
                val fTabLabel = if (marketTab == 1) "FURNITURE (${marketFurnPage + 1}/2)" else "FURNITURE & HOME"
                drawModalBtn(canvas, t2x, 112f, t2x + tabW, 152f, fTabLabel, "Home & Crafting Stations", if (marketTab == 1) Color.rgb(135, 95, 55) else Color.rgb(45, 50, 68))
                drawModalBtn(canvas, t3x, 112f, t3x + tabW, 152f, "NPC QUEST BOARD", "Random NPC Quests & Bounties", if (marketTab == 2) Color.rgb(80, 95, 160) else Color.rgb(45, 50, 68))

                val lw = (width - 260f) / 2f
                val rx = lx + lw + 30f
                if (marketTab == 0) {
                    m.listings.take(3).forEachIndexed { idx, item ->
                        val iy = 165f + idx * 78f
                        val sub = if (item.sellerName == profile.name) "Listed by You — Waiting for NPC Buyer (${item.priceGold}G)" else "${item.priceGold}G | ${item.categoryLabel}"
                        drawModalBtn(canvas, lx, iy, lx + lw, iy + 68f, "BUY: ${item.itemName}", sub, if (item.sellerName == profile.name) Color.rgb(42, 76, 60) else Color.rgb(48, 56, 74))
                    }
                    val ownedQty = materials[selMat] ?: 0
                    drawModalBtn(canvas, rx, 165f, rx + lw, 232f, "LIST FOR NPC BUYERS: ${selMat.displayName} (${customListPrice}G)", "Have: $ownedQty | Est. Fair Price: ${estPrice}G ($trendStr)", Color.rgb(60, 125, 80))
                    drawModalBtn(canvas, rx, 242f, rx + lw / 3f - 6f, 296f, "-5G", "", Color.rgb(85, 85, 115))
                    drawModalBtn(canvas, rx + lw / 3f + 4f, 242f, rx + 2f * lw / 3f - 4f, 296f, "ITEM", selMat.displayName, Color.rgb(75, 100, 130))
                    drawModalBtn(canvas, rx + 2f * lw / 3f + 6f, 242f, rx + lw, 296f, "+5G", "", Color.rgb(85, 85, 115))
                    val quickPay = (estPrice * profile.blessing.tradeGoldMult).toInt()
                    drawModalBtn(canvas, rx, 308f, rx + lw / 2f - 4f, 386f, "SELL 1 (+${quickPay}G)", "Instant Market Sale", Color.rgb(160, 105, 48))
                    val nextBook = (0..3).firstOrNull { it !in ownedSpellBooks }
                    val sbTitle = if (nextBook != null) "BUY ${spellBookNames[nextBook]} (${spellBookCosts[nextBook]}G)" else "SPELL: ${spellBookNames[activeSpellBookIdx]}"
                    val sbSub = if (nextBook != null) "Unlock new animated Magic Spell!" else "Tap to cycle active Spell Book"
                    drawModalBtn(canvas, rx + lw / 2f + 4f, 308f, rx + lw, 386f, sbTitle, sbSub, Color.rgb(105, 65, 165))
                    val reqSeedLv = requiredFarmingLevelForCrop(selectedSeedType)
                    drawModalBtn(canvas, lx, 396f, rx + lw, 434f, "FARM SEED: ${cropNames[selectedSeedType]} (Req Farm Lv.$reqSeedLv) - Tap to Switch", "Grow Moonleaf, Bloodroot, Mana Blossom & Sunberry for Potions!", Color.rgb(50, 115, 78))
                } else if (marketTab == 1) {
                    val pageItems = FurnitureType.values().drop(marketFurnPage * 6).take(6)
                    pageItems.forEachIndexed { idx, f ->
                        val col = idx % 2
                        val row = idx / 2
                        val bx = if (col == 0) lx else rx
                        val by = 165f + row * 78f
                        drawModalBtn(canvas, bx, by, bx + lw, by + 68f, "BUY ${f.displayName} (${f.priceGold}G)", f.desc, Color.rgb(72, 60, 48))
                        drawHousingIcon(canvas, f.spriteCol, f.spriteRow, bx + 32f, by + 34f, 44f, f.useCraftSheet)
                    }
                } else {
                    AdventureHouse.guildTasks.take(3).forEachIndexed { idx, task ->
                        val iy = 165f + idx * 78f
                        val prog = if (task.requiredMat != null) "Have ${materials[task.requiredMat] ?: 0}/${task.requiredQty}" else "Kills $playerKills/${task.killTarget}"
                        drawModalBtn(canvas, lx, iy, lx + lw, iy + 68f, "${task.title} (+${task.rewardGold}G, +${task.rewardXp}XP)", "From ${task.posterName} | $prog (Tap to Claim)", Color.rgb(55, 88, 125))
                    }
                    drawModalBtn(canvas, rx, 165f, rx + lw, 242f, "REFRESH NPC QUESTS", "Ask town NPCs for new random quests", Color.rgb(115, 80, 145))
                    paint.color = Color.rgb(32, 38, 54)
                    canvas.drawRoundRect(rx, 256f, rx + lw, 396f, 12f, 12f, paint)
                    strokePaint.color = Color.rgb(110, 135, 185)
                    canvas.drawRoundRect(rx, 256f, rx + lw, 396f, 12f, 12f, strokePaint)
                    textPaint.textAlign = Paint.Align.LEFT
                    textPaint.textSize = 15f
                    textPaint.color = Color.rgb(220, 230, 250)
                    canvas.drawText("NPC Stall Sales Log:", rx + 16f, 286f, textPaint)
                    if (npcSalesLog.isEmpty()) {
                        textPaint.color = Color.LTGRAY
                        canvas.drawText("List crafted or gathered items on Tab 1", rx + 16f, 318f, textPaint)
                        canvas.drawText("and town NPCs will buy them automatically!", rx + 16f, 342f, textPaint)
                    } else {
                        npcSalesLog.take(3).forEachIndexed { sIdx, sMsg ->
                            textPaint.color = Color.rgb(145, 240, 170)
                            canvas.drawText("• $sMsg", rx + 16f, 316f + sIdx * 26f, textPaint)
                        }
                    }
                }
            }

            // OVERLAY 3: Inventory & Gear
            if (activeOverlay == 3) {
                drawModalFrame(canvas, "INVENTORY & EQUIPMENT (${profile.race.displayName})")
                val lx = 105f
                val lw = (width - 250f) / 2f
                val wMatch = if (equippedWeapon.ownerRace == profile.race) "100% Race Match" else "55% Foreign Gear"
                drawModalBtn(canvas, lx, 140f, lx + lw, 225f, "EQUIPPED WEAPON: ${equippedWeapon.name}", "${equippedWeapon.category.label} ($wMatch) — Tap to Cycle (${ownedWeapons.size})", Color.rgb(65, 85, 130))
                drawItemIcon(canvas, iconForWeapon(equippedWeapon), lx + 34f, 182f, 44f)
                val aMatch = if (equippedArmor.ownerRace == profile.race) "100% Race Match" else "55% Foreign Gear"
                drawModalBtn(canvas, lx, 240f, lx + lw, 325f, "EQUIPPED ARMOR: ${equippedArmor.name}", "DEF+${equippedArmor.defBonus} ($aMatch) — Tap to Cycle (${ownedArmors.size})", Color.rgb(70, 100, 115))
                drawItemIcon(canvas, 3, lx + 34f, 282f, 44f)

                val rx = lx + lw + 30f
                val nextFood = foodBag.firstOrNull()?.name ?: "None"
                drawModalBtn(canvas, rx, 140f, rx + lw, 225f, "EAT FOOD: $nextFood", "Bag: ${foodBag.size} dishes | Crops: $rawCrops", Color.rgb(165, 110, 45))
                drawItemIcon(canvas, 6, rx + 34f, 182f, 44f)
                val matsLine1 = "Iron:${materials[MaterialType.IRON_ORE]}  Steel:${materials[MaterialType.STEEL_INGOT]}  Mithril:${materials[MaterialType.MITHRIL_ORE]}  Flint:${materials[MaterialType.FLINT]}"
                val matsLine2 = "Wood:${materials[MaterialType.OAK_WOOD]}  Linen:${materials[MaterialType.LINEN_FABRIC]}  Silk:${materials[MaterialType.SILK_FABRIC]}  Crystal:${materials[MaterialType.MANA_CRYSTAL]}"
                val potLabel = if (elvenElixirs > 0) "DRINK ELVEN ELIXIR ($elvenElixirs)" else "DRINK POTION ($standardPotions)"
                val potSub = if (elvenElixirs > 0) "+85 HP & Cures All Debuffs!" else "+35 HP | Orc Bloodstone: ${materials[MaterialType.BLOODSTONE_ORE]} (Tap bottom to Infuse)"
                drawModalBtn(canvas, rx, 240f, rx + lw, 325f, potLabel, potSub, Color.rgb(45, 135, 150))
                drawItemIcon(canvas, if (elvenElixirs > 0) 5 else 4, rx + 34f, 282f, 44f)
                drawModalBtn(canvas, lx, 340f, rx + lw, 405f, matsLine1, "$matsLine2 | Bloodstone:${materials[MaterialType.BLOODSTONE_ORE]} (Tap to Infuse +5 ATK)", Color.rgb(50, 56, 70))
                listOf(8, 9, 10, 11, 12, 13, 14, 15).forEachIndexed { i, ic -> drawItemIcon(canvas, ic, lx + 28f + i * 34f, 372f, 28f) }
            }

            // OVERLAY 4: Level & Stat Upgrades (STR, INT, AGI, VIT)
            if (activeOverlay == 4) {
                drawModalFrame(canvas, "LEVEL & ATTRIBUTES | ${profile.classPath.titleForLevel(playerLevel)} Lv.$playerLevel | Points: $statPoints")
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 18f
                textPaint.color = Color.rgb(200, 230, 255)
                canvas.drawText("XP: $playerXp/${xpNeededFor(playerLevel)} | Passive: ${racePassive.name} (${racePassive.description})", width / 2f, 132f, textPaint)

                val bw = (width - 260f) / 2f
                val lx = 105f
                val rx = lx + bw + 30f
                drawModalBtn(canvas, lx, 155f, lx + bw, 245f, "+1 STR (Current: $strPoints)", "Boosts Melee & Range Damage (+2 ATK)", Color.rgb(175, 65, 65))
                drawModalBtn(canvas, rx, 155f, rx + bw, 245f, "+1 INT (Current: $intPoints)", "Boosts Magic Power (+3 MAG)", if (profile.hasRestriction(Restriction.NO_MAGIC)) Color.rgb(80, 80, 95) else Color.rgb(60, 115, 195))
                drawModalBtn(canvas, lx, 265f, lx + bw, 355f, "+1 AGI (Current: $agiPoints)", "Boosts Move Speed & Attack Speed", Color.rgb(65, 150, 85))
                drawModalBtn(canvas, rx, 265f, rx + bw, 355f, "+1 VIT (Current: $vitPoints)", "Boosts Max HP (+12) & Defense", Color.rgb(165, 120, 45))
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 15f
                textPaint.color = Color.rgb(220, 225, 240)
                canvas.drawText("Mastery: ${SkillCatalog.masteryFor(profile.race)}", width / 2f, 382f, textPaint)
                canvas.drawText("Blessing: [${profile.blessing.rarity}] ${profile.blessing.name} | Curse: ${profile.curse.name} (Tap here for MASTERIES)", width / 2f, 408f, textPaint)
            }


            // OVERLAY 8: All 11 Masteries & Every-5-Level Random Passives
            if (activeOverlay == 8) {
                drawModalFrame(canvas, "SKILL MASTERIES (Random Passive Every 5 Levels)")
                textPaint.textAlign = Paint.Align.LEFT
                textPaint.textSize = 15f
                MasteryType.values().forEachIndexed { idx, mt ->
                    val st = masteries[mt]!!
                    val colX = if (idx < 6) 105f else width / 2f + 15f
                    val rowY = 148f + (idx % 6) * 44f
                    textPaint.color = Color.rgb(255, 225, 130)
                    val pText = if (st.passives.isEmpty()) "Next Passive: Lv.${((st.level / 5) + 1) * 5}" else st.passives.joinToString(", ")
                    canvas.drawText("${mt.displayName} Lv.${st.level} (${st.xp}/${st.xpNeeded()}) — $pText", colX, rowY, textPaint)
                }
            }


            // OVERLAY 9: Stardew Valley-Style Fishing Mini-Game
            if (activeOverlay == 9) {
                drawModalFrame(canvas, "FISHING MINI-GAME (Rod Tier $rodTier) — Hold REEL to keep Fish inside Green Bar!")
                val colX = width / 2f - 45f
                val colTop = 135f
                val colBot = height - 85f
                val colH = colBot - colTop

                // Water column
                paint.color = Color.rgb(24, 65, 115)
                tmpDst.set(colX, colTop, colX + 54f, colBot)
                canvas.drawRoundRect(tmpDst, 10f, 10f, paint)
                strokePaint.color = Color.rgb(120, 195, 255)
                canvas.drawRoundRect(tmpDst, 10f, 10f, strokePaint)

                // Green Catch Bar
                val barHalfPx = (0.14f + (mLevel(MasteryType.FISHING) * 0.008f).coerceAtMost(0.08f)) * colH
                val barCenterY = colBot - fishBarPos * colH
                paint.color = Color.argb(210, 75, 205, 95)
                tmpDst.set(colX + 4f, (barCenterY - barHalfPx).coerceAtLeast(colTop), colX + 50f, (barCenterY + barHalfPx).coerceAtMost(colBot))
                canvas.drawRoundRect(tmpDst, 6f, 6f, paint)

                // Bobbing Fish Icon
                val fishY = colBot - fishTargetPos * colH
                paint.color = Color.rgb(255, 185, 65)
                canvas.drawCircle(colX + 27f, fishY, 13f, paint)
                paint.color = Color.WHITE
                canvas.drawCircle(colX + 31f, fishY - 3f, 3f, paint)

                // Progress Meter beside column
                val progX = colX + 74f
                paint.color = Color.DKGRAY
                tmpDst.set(progX, colTop, progX + 24f, colBot)
                canvas.drawRoundRect(tmpDst, 6f, 6f, paint)
                paint.color = Color.rgb(90, 235, 130)
                tmpDst.set(progX + 2f, colBot - fishProgress * (colH - 4f), progX + 22f, colBot - 2f)
                canvas.drawRoundRect(tmpDst, 4f, 4f, paint)

                drawModalBtn(canvas, width / 2f + 95f, height / 2f - 45f, width / 2f + 305f, height / 2f + 55f, "HOLD TO REEL", "Keep green bar on fish!", Color.rgb(45, 135, 175))
            }

            // OVERLAY 5: Towns & Bosses Guide
            if (activeOverlay == 5) {
                drawModalFrame(canvas, "ELDORIA WORLD MAP — Tap any Zone to Travel | Current: ${currentZoneId.title}")
                val lx = 105f
                val lw = (width - 250f) / 2f
                val rx = lx + lw + 30f
                val townZones = WorldZoneId.values().filter { it.isTown }
                val wildZones = WorldZoneId.values().filter { !it.isTown }
                townZones.forEachIndexed { idx, tz ->
                    val tyBtn = 122f + idx * 62f
                    drawModalBtn(canvas, lx, tyBtn, lx + lw, tyBtn + 54f, tz.title, "Safe Town (No Monsters) | Market & Quests", if (currentZoneId == tz) Color.rgb(55, 130, 85) else Color.rgb(52, 68, 92))
                }
                wildZones.forEachIndexed { idx, wz ->
                    val wyBtn = 122f + idx * 52f
                    drawModalBtn(canvas, rx, wyBtn, rx + lw, wyBtn + 45f, wz.title, "${wz.levelRange} | Dedicated Monsters & Boss", if (currentZoneId == wz) Color.rgb(160, 75, 65) else Color.rgb(85, 58, 72))
                }
            }

            // OVERLAY 12: Main Story (12 Chapters), 200 Sub-Quests & 300 Cutscenes
            if (activeOverlay == 13) {
                val racialTree = SkillCatalog.racialSkillTree(profile.race)
                val classSkills = SkillCatalog.classSkillsFor(profile.classPath)
                val isNovice = profile.classPath.id.startsWith("novice_")
                val classTitle = if (isNovice) "Adventurer (No Class)" else profile.classPath.titleForLevel(playerLevel)
                drawModalFrame(canvas, "SKILL TREE & CLASS MASTERY | ${profile.race.displayName} $classTitle | SP: $skillPoints")

                val tabW = (width - 260f) / 2f
                val tabs = listOf("${profile.race.displayName} Skill Tree (10)", "Class Skills (5) & Village Masters")
                tabs.forEachIndexed { idx, tName ->
                    val r = RectF(130f + idx * (tabW + 10f), 96f, 130f + idx * (tabW + 10f) + tabW, 136f)
                    paint.color = if (skillTreeTab == idx) Color.rgb(65, 135, 195) else Color.rgb(42, 50, 70)
                    canvas.drawRoundRect(r, 8f, 8f, paint)
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.textSize = 15f
                    textPaint.color = Color.WHITE
                    canvas.drawText(tName, r.centerX(), r.centerY() + 5f, textPaint)
                }

                if (skillTreeTab == 0) {
                    val colW = (width - 280f) / 2f
                    val rowH = (height - 235f) / 5f
                    racialTree.forEachIndexed { idx, sk ->
                        val col = idx % 2
                        val row = idx / 2
                        val bx = 130f + col * (colW + 20f)
                        val by = 148f + row * rowH
                        val card = RectF(bx, by, bx + colW, by + rowH - 8f)
                        val unlocked = sk.id in unlockedSkills
                        val equippedIdx = skillSlots.indexOfFirst { it?.id == sk.id }
                        paint.color = when {
                            equippedIdx >= 0 -> Color.rgb(40, 95, 70)
                            unlocked -> Color.rgb(38, 60, 95)
                            else -> Color.rgb(34, 38, 52)
                        }
                        canvas.drawRoundRect(card, 10f, 10f, paint)
                        strokePaint.color = if (equippedIdx >= 0) Color.rgb(110, 235, 140) else if (unlocked) Color.rgb(100, 175, 255) else Color.rgb(80, 85, 105)
                        strokePaint.strokeWidth = 2f
                        canvas.drawRoundRect(card, 10f, 10f, strokePaint)

                        val iconIdx = if (unlocked) sk.iconCell else 14
                        val ic = iconIdx % 4; val ir = iconIdx / 4
                        srcRect.set(ic * 256, ir * 256, (ic + 1) * 256, (ir + 1) * 256)
                        val icoSize = (rowH - 20f).coerceAtMost(46f)
                        dstRect.set(bx + 10f, card.centerY() - icoSize / 2f, bx + 10f + icoSize, card.centerY() + icoSize / 2f)
                        canvas.drawBitmap(skillIconsSheet, srcRect, dstRect, pixelPaint)

                        textPaint.textAlign = Paint.Align.LEFT
                        textPaint.textSize = 14f
                        textPaint.color = if (unlocked) Color.WHITE else Color.rgb(195, 200, 215)
                        val tag = when {
                            equippedIdx >= 0 -> "[SLOT ${equippedIdx + 1}]"
                            unlocked -> "[TAP TO EQUIP]"
                            else -> "[UNLOCK ${sk.treeCost} SP | Lv.${sk.minLevel}]"
                        }
                        canvas.drawText("${sk.name} $tag", bx + icoSize + 18f, by + 22f, textPaint)
                        textPaint.textSize = 12f
                        textPaint.color = Color.rgb(175, 205, 235)
                        canvas.drawText(sk.description, bx + icoSize + 18f, by + 40f, textPaint)
                    }
                } else {
                    if (isNovice) {
                        textPaint.textAlign = Paint.Align.LEFT
                        textPaint.textSize = 17f
                        textPaint.color = Color.rgb(255, 220, 110)
                        canvas.drawText("NO CLASS UNLOCKED YET — Find a Master in your Race Village!", 130f, 175f, textPaint)
                        val masters = ClassMasterCatalog.mastersForRace(profile.race)
                        masters.forEachIndexed { idx, m ->
                            val my = 195f + idx * 78f
                            val card = RectF(130f, my, width - 130f, my + 66f)
                            paint.color = Color.rgb(36, 44, 66)
                            canvas.drawRoundRect(card, 10f, 10f, paint)
                            val ic = m.masterSpriteCell % 4; val ir = m.masterSpriteCell / 4
                            srcRect.set(ic * 256, ir * 256, (ic + 1) * 256, (ir + 1) * 256)
                            dstRect.set(140f, my + 8f, 190f, my + 58f)
                            canvas.drawBitmap(classMastersSheet, srcRect, dstRect, pixelPaint)
                            textPaint.textSize = 15f
                            textPaint.color = Color.WHITE
                            canvas.drawText("${m.masterName} (${m.masterTitle})", 205f, my + 27f, textPaint)
                            textPaint.textSize = 13f
                            textPaint.color = Color.rgb(170, 220, 255)
                            canvas.drawText("${m.questPrompt} (Current ${m.requiredMastery.displayName}: Lv.${mLevel(m.requiredMastery)})", 205f, my + 49f, textPaint)
                        }
                    } else {
                        val rowH = (height - 235f) / 5f
                        classSkills.forEachIndexed { idx, sk ->
                            val by = 148f + idx * rowH
                            val card = RectF(130f, by, width - 130f, by + rowH - 8f)
                            val equippedIdx = skillSlots.indexOfFirst { it?.id == sk.id }
                            paint.color = if (equippedIdx >= 0) Color.rgb(40, 95, 70) else Color.rgb(38, 56, 88)
                            canvas.drawRoundRect(card, 10f, 10f, paint)
                            val ic = sk.iconCell % 4; val ir = sk.iconCell / 4
                            srcRect.set(ic * 256, ir * 256, (ic + 1) * 256, (ir + 1) * 256)
                            dstRect.set(142f, card.centerY() - 22f, 186f, card.centerY() + 22f)
                            canvas.drawBitmap(skillIconsSheet, srcRect, dstRect, pixelPaint)
                            textPaint.textAlign = Paint.Align.LEFT
                            textPaint.textSize = 15f
                            textPaint.color = Color.WHITE
                            val tag = if (equippedIdx >= 0) "[EQUIPPED SLOT ${equippedIdx + 1}]" else "[TAP TO EQUIP]"
                            canvas.drawText("${sk.name} (Lv.${sk.minLevel}) $tag", 200f, by + 24f, textPaint)
                            textPaint.textSize = 13f
                            textPaint.color = Color.rgb(185, 215, 245)
                            canvas.drawText(sk.description, 200f, by + 44f, textPaint)
                        }
                    }
                }
            }
            if (activeOverlay == 12) {
                val ch = StoryCatalog.mainChapters[(currentChapter - 1).coerceIn(0, StoryCatalog.mainChapters.lastIndex)]
                drawModalFrame(canvas, "STORY & QUESTS | Ch.$currentChapter/12 | Sub-Quests: ${completedSubQuests.size}/200 | Cutscenes: 300")
                val lx = 105f
                val totalW = width - 210f
                val tabW = (totalW - 24f) / 3f
                val t1x = lx
                val t2x = lx + tabW + 12f
                val t3x = lx + (tabW + 12f) * 2f
                drawModalBtn(canvas, t1x, 112f, t1x + tabW, 152f, "MAIN STORY (Ch.$currentChapter)", "Friendship, Betrayal & Love", if (storyTab == 0) Color.rgb(130, 80, 160) else Color.rgb(45, 50, 68))
                drawModalBtn(canvas, t2x, 112f, t2x + tabW, 152f, "200 SUB-QUESTS (${completedSubQuests.size}/200)", "Good, Sad, Fighting & Funny", if (storyTab == 1) Color.rgb(65, 115, 85) else Color.rgb(45, 50, 68))
                drawModalBtn(canvas, t3x, 112f, t3x + tabW, 152f, "300 CUTSCENES GALLERY", "Replay any story cutscene", if (storyTab == 2) Color.rgb(155, 105, 45) else Color.rgb(45, 50, 68))

                val lw = (width - 250f) / 2f
                val rx = lx + lw + 30f
                if (storyTab == 0) {
                    paint.color = Color.rgb(32, 36, 54)
                    canvas.drawRoundRect(lx, 165f, lx + lw, 395f, 12f, 12f, paint)
                    strokePaint.color = Color.rgb(170, 130, 210)
                    canvas.drawRoundRect(lx, 165f, lx + lw, 395f, 12f, 12f, strokePaint)
                    textPaint.textAlign = Paint.Align.LEFT
                    textPaint.textSize = 19f
                    textPaint.color = Color.rgb(255, 215, 105)
                    canvas.drawText(ch.title, lx + 16f, 198f, textPaint)
                    textPaint.textSize = 15f
                    textPaint.color = Color.rgb(220, 230, 245)
                    canvas.drawText(ch.summary, lx + 16f, 232f, textPaint)
                    val objDone = (!ch.reqBoss || demonLordDefeated) && (storyKills >= ch.reqKills) && (playerLevel >= ch.reqLevel)
                    textPaint.color = if (objDone) Color.rgb(120, 255, 150) else Color.rgb(255, 200, 120)
                    canvas.drawText("Objective: ${ch.objectiveLabel}", lx + 16f, 276f, textPaint)
                    canvas.drawText("Progress: Kills $storyKills/${ch.reqKills} | Lv.$playerLevel/${ch.reqLevel} | Demon Lord: ${if (demonLordDefeated) "DEFEATED" else "Alive"}", lx + 16f, 306f, textPaint)
                    canvas.drawText("Reward: +${ch.rewardGold}G, +${ch.rewardXp} XP", lx + 16f, 340f, textPaint)

                    drawModalBtn(canvas, rx, 165f, rx + lw, 245f, "WATCH CHAPTER CUTSCENE", "Play ${ch.title} intro scene", Color.rgb(65, 95, 155))
                    val compColor = if (objDone) Color.rgb(55, 145, 85) else Color.rgb(75, 75, 90)
                    val compLabel = if (currentChapter >= 12) "STORY COMPLETE! (VIEW ENDING)" else if (objDone) "COMPLETE CHAPTER & ADVANCE" else "OBJECTIVE INCOMPLETE"
                    drawModalBtn(canvas, rx, 265f, rx + lw, 345f, compLabel, "Unlocks next chapter & outro cutscene", compColor)
                } else if (storyTab == 1) {
                    val filtered = StoryCatalog.subQuests.filter { moodFilter == null || it.mood == moodFilter }
                    val maxPage = ((filtered.size - 1) / 4).coerceAtLeast(0)
                    val curP = subQuestPage.coerceIn(0, maxPage)
                    val items = filtered.drop(curP * 4).take(4)
                    items.forEachIndexed { idx, sq ->
                        val col = idx % 2
                        val row = idx / 2
                        val bx = if (col == 0) lx else rx
                        val by = 165f + row * 84f
                        val done = sq.id in completedSubQuests
                        val objText = when (sq.objective) {
                            SubQuestObjective.KILL_MONSTERS -> "Kills $playerKills/${sq.targetCount}"
                            SubQuestObjective.GATHER_WOOD -> "Wood ${materials[MaterialType.OAK_WOOD] ?: 0}/${sq.targetCount}"
                            SubQuestObjective.GATHER_ORE -> "Iron ${materials[MaterialType.IRON_ORE] ?: 0}/${sq.targetCount}"
                            SubQuestObjective.GATHER_MEAT -> "Meat ${materials[MaterialType.RAW_MEAT] ?: 0}/${sq.targetCount}"
                            SubQuestObjective.GATHER_FISH -> "Fish ${materials[MaterialType.FISH_CARP] ?: 0}/${sq.targetCount}"
                            SubQuestObjective.REACH_LEVEL -> "Lv.$playerLevel/${sq.targetCount}"
                        }
                        val colBtn = if (done) Color.rgb(42, 72, 52) else Color.rgb(52, 62, 86)
                        drawModalBtn(canvas, bx, by, bx + lw, by + 74f, "#${sq.id} ${sq.title} [${sq.mood.label}]", "${sq.giver} | $objText | +${sq.rewardGold}G", colBtn)
                    }
                    drawModalBtn(canvas, lx, 345f, lx + lw * 0.48f, 400f, "< PREV PAGE", "Page ${curP + 1}/${maxPage + 1}", Color.rgb(60, 70, 95))
                    drawModalBtn(canvas, lx + lw * 0.52f, 345f, lx + lw, 400f, "NEXT PAGE >", "200 Sub-Quests Total", Color.rgb(60, 70, 95))
                    val fLabel = moodFilter?.label ?: "ALL MOODS"
                    drawModalBtn(canvas, rx, 345f, rx + lw, 400f, "FILTER: $fLabel", "Tap to cycle Good / Sad / Fighting / Funny", Color.rgb(105, 80, 145))
                } else {
                    val allCs = (1..300).map { StoryCatalog.getCutscene(it, profile.name, profile.race.displayName) }
                        .filter { moodFilter == null || it.mood == moodFilter }
                    val maxPage = ((allCs.size - 1) / 6).coerceAtLeast(0)
                    val curP = cutscenePage.coerceIn(0, maxPage)
                    allCs.drop(curP * 6).take(6).forEachIndexed { idx, cs ->
                        val col = idx % 2
                        val row = idx / 2
                        val bx = if (col == 0) lx else rx
                        val by = 165f + row * 58f
                        drawModalBtn(canvas, bx, by, bx + lw, by + 50f, "#${cs.id} ${cs.title}", "${cs.mood.label} — Tap to Watch", Color.rgb(60, 52, 84))
                    }
                    drawModalBtn(canvas, lx, 348f, lx + lw * 0.48f, 400f, "< PREV", "Page ${curP + 1}/${maxPage + 1}", Color.rgb(60, 70, 95))
                    drawModalBtn(canvas, lx + lw * 0.52f, 348f, lx + lw, 400f, "NEXT >", "300 Cutscenes Total", Color.rgb(60, 70, 95))
                    val fLabel = moodFilter?.label ?: "ALL MOODS"
                    drawModalBtn(canvas, rx, 348f, rx + lw, 400f, "FILTER: $fLabel", "Tap to filter mood", Color.rgb(105, 80, 145))
                }
            }

            activeCutscene?.let { cs ->
                drawCutsceneOverlay(canvas, cs)
            }

        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun drawModalFrame(canvas: Canvas, title: String) {
        paint.color = Color.argb(150, 4, 6, 12)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.color = Color.argb(242, 16, 20, 34)
        canvas.drawRoundRect(70f, 75f, width - 70f, height - 45f, 18f, 18f, paint)
        strokePaint.color = Color.rgb(225, 185, 85)
        canvas.drawRoundRect(70f, 75f, width - 70f, height - 45f, 18f, 18f, strokePaint)
        strokePaint.color = Color.argb(75, 140, 175, 235)
        canvas.drawRoundRect(76f, 81f, width - 76f, height - 51f, 14f, 14f, strokePaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 21f
        textPaint.color = Color.rgb(255, 218, 105)
        canvas.drawText(title, width / 2f, 107f, textPaint)
        paint.color = Color.rgb(185, 50, 50)
        canvas.drawRoundRect(closeModalRect, 8f, 8f, paint)
        textPaint.textSize = 18f
        textPaint.color = Color.WHITE
        canvas.drawText("X", closeModalRect.centerX(), closeModalRect.centerY() + 6f, textPaint)
    }

    private fun drawModalBtn(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, title: String, sub: String, color: Int) {
        paint.color = Color.argb(110, 6, 8, 14)
        canvas.drawRoundRect(l + 2f, t + 3f, r + 2f, b + 3f, 12f, 12f, paint)
        paint.color = color
        canvas.drawRoundRect(l, t, r, b, 12f, 12f, paint)
        strokePaint.color = Color.argb(150, 215, 225, 245)
        canvas.drawRoundRect(l, t, r, b, 12f, 12f, strokePaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 18f
        textPaint.color = Color.WHITE
        canvas.drawText(title, (l + r) / 2f, (t + b) / 2f - (if (sub.isEmpty()) -6f else 6f), textPaint)
        if (sub.isNotEmpty()) {
            textPaint.textSize = 14f
            textPaint.color = Color.rgb(225, 230, 240)
            canvas.drawText(sub, (l + r) / 2f, (t + b) / 2f + 18f, textPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val actionIndex = event.actionIndex
        val pointerId = event.getPointerId(actionIndex)

        if (activeCutscene != null) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                val tx = event.getX(actionIndex)
                val ty = event.getY(actionIndex)
                val cs = activeCutscene!!
                if (tx in (width - 150f)..width.toFloat() && ty in 10f..74f) {
                    activeCutscene = null
                    soundEngine.inCutscene = false
                    soundEngine.playSfx("UI_CLICK")
                    return true
                }
                val curLine = cs.lines[activeCutsceneLine.coerceIn(0, cs.lines.lastIndex)]
                if ((cutsceneLineTimer * 48f).toInt() < curLine.text.length) {
                    cutsceneLineTimer = curLine.text.length / 48f + 0.5f
                } else if (activeCutsceneLine < cs.lines.lastIndex) {
                    activeCutsceneLine++
                    cutsceneLineTimer = 0f
                    soundEngine.playSfx("CUTSCENE_NEXT")
                } else {
                    activeCutscene = null
                    soundEngine.inCutscene = false
                    soundEngine.playSfx("UI_CLICK")
                }
            }
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val tx = event.getX(actionIndex)
                val ty = event.getY(actionIndex)

                // Top-Right Toolbar Toggles
                when {
                    muteBtnRect.contains(tx, ty) -> { soundEngine.isMuted = !soundEngine.isMuted; return true }
                    statsBtnRect.contains(tx, ty) -> { activeOverlay = if (activeOverlay == 4) 0 else 4; joyPointerId = -1; joyDx = 0f; joyDy = 0f; return true }
                    bagBtnRect.contains(tx, ty) -> { activeOverlay = if (activeOverlay == 3) 0 else 3; joyPointerId = -1; joyDx = 0f; joyDy = 0f; return true }
                    craftBtnRect.contains(tx, ty) -> { activeOverlay = if (activeOverlay == 1) 0 else 1; joyPointerId = -1; joyDx = 0f; joyDy = 0f; return true }
                    townsBtnRect.contains(tx, ty) -> { activeOverlay = if (activeOverlay == 5) 0 else 5; joyPointerId = -1; joyDx = 0f; joyDy = 0f; return true }
                    saveBtnRect.contains(tx, ty) -> { saveCurrentGame(isAuto = false); soundEngine.playSfx("UI_CLICK"); return true }
                    skillsBtnRect.contains(tx, ty) -> { activeOverlay = if (activeOverlay == 13) 0 else 13; joyPointerId = -1; joyDx = 0f; joyDy = 0f; return true }
                    storyBtnRect.contains(tx, ty) -> { activeOverlay = if (activeOverlay == 12) 0 else 12; joyPointerId = -1; joyDx = 0f; joyDy = 0f; return true }
                }

                // Close any open modal via [X] button or tapping outside the modal frame
                if (activeOverlay != 0 && (closeModalRect.contains(tx, ty) || tx < 70f || tx > width - 70f || ty < 75f || ty > height - 45f)) {
                    activeOverlay = 0
                    return true
                }

                if (activeOverlay == 5) {
                    val lx = 105f
                    val lw = (width - 250f) / 2f
                    val rx = lx + lw + 30f
                    val townZones = WorldZoneId.values().filter { it.isTown }
                    val wildZones = WorldZoneId.values().filter { !it.isTown }
                    townZones.forEachIndexed { idx, tz ->
                        val tyBtn = 122f + idx * 62f
                        if (tx in lx..(lx + lw) && ty in tyBtn..(tyBtn + 54f)) {
                            activeOverlay = 0
                            enterZone(tz, showLoading = true)
                            return true
                        }
                    }
                    wildZones.forEachIndexed { idx, wz ->
                        val wyBtn = 122f + idx * 52f
                        if (tx in rx..(rx + lw) && ty in wyBtn..(wyBtn + 45f)) {
                            activeOverlay = 0
                            enterZone(wz, showLoading = true)
                            return true
                        }
                    }
                }

                if (activeOverlay == 1) {
                    val tbW = (width - 266f) / 5f
                    if (ty in 112f..152f) {
                        for (bIdx in 0..4) {
                            val bx = 100f + bIdx * (tbW + 16f)
                            if (tx in bx..(bx + tbW)) {
                                if (bIdx == 3 && craftBranch == 3) craftToolPage = (craftToolPage + 1) % 3
                                if (bIdx == 4 && craftBranch == 4) craftFurnPage = (craftFurnPage + 1) % 3
                                craftBranch = bIdx
                                return true
                            }
                        }
                    }
                    val lx = 105f
                    val lw = (width - 250f) / 2f
                    val rx = lx + lw + 30f
                    val cLv = mLevel(MasteryType.CRAFTING)
                    when (craftBranch) {
                        0 -> {
                            if (tx in lx..(lx + lw * 0.56f) && ty in 166f..224f) {
                                craftInTownShop(true)
                                return true
                            }
                            if (tx in (lx + lw * 0.58f)..(lx + lw) && ty in 166f..224f) {
                                if ((materials[MaterialType.OAK_WOOD] ?: 0) >= 1 && (materials[MaterialType.FLINT] ?: 0) >= 1) {
                                    materials[MaterialType.OAK_WOOD] = (materials[MaterialType.OAK_WOOD] ?: 0) - 1
                                    materials[MaterialType.FLINT] = (materials[MaterialType.FLINT] ?: 0) - 1
                                    arrows += 30
                                    soundEngine.playSfx("CRAFT")
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Crafted +30 Arrows!", Color.YELLOW))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need 1 Oak Wood + 1 Flint!", Color.RED))
                                }
                                return true
                            }
                            CraftBranchCatalog.masterworkWeapons.forEachIndexed { idx, (reqLv, w, _) ->
                                val col = if (idx < 2) lx else rx
                                val rowY = if (idx < 2) 236f + idx * 82f else 166f + (idx - 2) * 82f
                                if (tx in col..(col + lw) && ty in rowY..(rowY + 72f)) {
                                    if (cLv < reqLv) {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need Crafting Mastery Lv.$reqLv!", Color.RED))
                                    } else if (w.recipe.all { (materials[it.key] ?: 0) >= it.value }) {
                                        startTimedAction(5, "Forging ${w.name}...", 2.8f, MasteryType.CRAFTING) {
                                            if (Random.nextInt(100) < craftFailChance(mLevel(MasteryType.CRAFTING))) {
                                                val lost = consumePartialRecipe(w.recipe)
                                                gainMastery(MasteryType.CRAFTING, 8)
                                                soundEngine.playSfx("CRAFT_FAIL")
                                                activeVfx.add(VfxAnim(playerX, playerY - 12f, row = 2, useEnvSheet = true, size = 64f, duration = 0.3f))
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "FORGE FAILED! Lost $lost", Color.rgb(255, 105, 95), 2.1f))
                                            } else {
                                                w.recipe.forEach { (mat, q) -> materials[mat] = (materials[mat] ?: 0) - q }
                                                ownedWeapons.add(w); equippedWeapon = w
                                                gainMastery(MasteryType.CRAFTING, 24)
                                                soundEngine.playSfx("FORGE_HAMMER")
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "Forged ${w.name}!", Color.GREEN, 2.1f))
                                            }
                                        }
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Missing materials!", Color.RED))
                                    }
                                    return true
                                }
                            }
                        }
                        1 -> {
                            if (tx in lx..(lx + lw) && ty in 166f..224f) {
                                craftInTownShop(false)
                                return true
                            }
                            CraftBranchCatalog.masterworkArmors.forEachIndexed { idx, (reqLv, a, _) ->
                                val col = if (idx < 2) lx else rx
                                val rowY = if (idx < 2) 236f + idx * 82f else 166f + (idx - 2) * 82f
                                if (tx in col..(col + lw) && ty in rowY..(rowY + 72f)) {
                                    if (cLv < reqLv) {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need Crafting Mastery Lv.$reqLv!", Color.RED))
                                    } else if (a.recipe.all { (materials[it.key] ?: 0) >= it.value }) {
                                        startTimedAction(5, "Smithing ${a.name}...", 2.8f, MasteryType.CRAFTING) {
                                            if (Random.nextInt(100) < craftFailChance(mLevel(MasteryType.CRAFTING))) {
                                                val lost = consumePartialRecipe(a.recipe)
                                                gainMastery(MasteryType.CRAFTING, 8)
                                                soundEngine.playSfx("CRAFT_FAIL")
                                                activeVfx.add(VfxAnim(playerX, playerY - 12f, row = 2, useEnvSheet = true, size = 64f, duration = 0.3f))
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "SMITH FAILED! Lost $lost", Color.rgb(255, 105, 95), 2.1f))
                                            } else {
                                                a.recipe.forEach { (mat, q) -> materials[mat] = (materials[mat] ?: 0) - q }
                                                ownedArmors.add(a); equippedArmor = a
                                                gainMastery(MasteryType.CRAFTING, 24)
                                                soundEngine.playSfx("FORGE_HAMMER")
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "Smithed ${a.name}!", Color.GREEN, 2.1f))
                                            }
                                        }
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Missing materials!", Color.RED))
                                    }
                                    return true
                                }
                            }
                        }
                        2 -> {
                            if (tx in lx..(lx + lw) && ty in 166f..224f) {
                                val lth = materials[MaterialType.LEATHER] ?: 0
                                val lin = materials[MaterialType.LINEN_FABRIC] ?: 0
                                if (lth >= 2) {
                                    materials[MaterialType.LEATHER] = lth - 2
                                    cleanClothesCount++
                                    gainMastery(MasteryType.CRAFTING, 16)
                                    soundEngine.playSfx("SEW_CLOTH")
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Tailored +1 Clean Clothes!", Color.GREEN))
                                } else if (lth >= 1 && lin >= 1) {
                                    materials[MaterialType.LEATHER] = lth - 1; materials[MaterialType.LINEN_FABRIC] = lin - 1
                                    cleanClothesCount++
                                    gainMastery(MasteryType.CRAFTING, 16)
                                    soundEngine.playSfx("SEW_CLOTH")
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Tailored +1 Clean Clothes!", Color.GREEN))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need 2 Leather or 1 Leather+1 Linen!", Color.RED))
                                }
                                return true
                            }
                            CraftBranchCatalog.normalClothes.forEachIndexed { idx, cl ->
                                val col = if (idx < 2) lx else rx
                                val rowY = if (idx < 2) 236f + idx * 82f else 166f + (idx - 2) * 82f
                                if (tx in col..(col + lw) && ty in rowY..(rowY + 72f)) {
                                    if (cLv < cl.minCraftLv) {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need Crafting Lv.${cl.minCraftLv}!", Color.RED))
                                    } else if (cl.recipe.all { (materials[it.key] ?: 0) >= it.value }) {
                                        startTimedAction(5, "Tailoring ${cl.name}...", 2.2f, MasteryType.CRAFTING) {
                                            if (Random.nextInt(100) < craftFailChance(mLevel(MasteryType.CRAFTING))) {
                                                val lost = consumePartialRecipe(cl.recipe)
                                                gainMastery(MasteryType.CRAFTING, 6)
                                                soundEngine.playSfx("CRAFT_FAIL")
                                                activeVfx.add(VfxAnim(playerX, playerY - 12f, row = 2, useEnvSheet = true, size = 64f, duration = 0.3f))
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "TAILOR FAILED! Lost $lost", Color.rgb(255, 105, 95), 2.0f))
                                            } else {
                                                cl.recipe.forEach { (mat, q) -> materials[mat] = (materials[mat] ?: 0) - q }
                                                equippedClothesName = cl.name
                                                clothesHpBonus = cl.hpBonus
                                                clothesSpeedPct = cl.speedBonusPct
                                                cleanClothesCount++
                                                gainMastery(MasteryType.CRAFTING, 20)
                                                soundEngine.playSfx("SEW_CLOTH")
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "Tailored & Wore ${cl.name}!", Color.GREEN, 2.0f))
                                            }
                                        }
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Missing fabric/hide!", Color.RED))
                                    }
                                    return true
                                }
                            }
                        }
                        3 -> {
                            CraftBranchCatalog.gatheringTools.drop(craftToolPage * 4).take(4).forEachIndexed { idx, td ->
                                val col = if (idx % 2 == 0) lx else rx
                                val rowY = 236f + (idx / 2) * 82f
                                if (tx in col..(col + lw) && ty in rowY..(rowY + 72f)) {
                                    if (toolTierFor(td.kind) >= td.tier) {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "${td.name} already owned!", Color.CYAN))
                                    } else if (cLv < td.minCraftLv) {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need Crafting Lv.${td.minCraftLv}!", Color.RED))
                                    } else if (td.recipe.all { (materials[it.key] ?: 0) >= it.value }) {
                                        startTimedAction(5, "Forging ${td.name}...", 2.5f, MasteryType.CRAFTING) {
                                            if (Random.nextInt(100) < craftFailChance(mLevel(MasteryType.CRAFTING))) {
                                                val lost = consumePartialRecipe(td.recipe)
                                                gainMastery(MasteryType.CRAFTING, 7)
                                                soundEngine.playSfx("CRAFT_FAIL")
                                                activeVfx.add(VfxAnim(playerX, playerY - 12f, row = 2, useEnvSheet = true, size = 64f, duration = 0.3f))
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "FORGE FAILED! Lost $lost", Color.rgb(255, 105, 95), 2.1f))
                                            } else {
                                                td.recipe.forEach { (mat, q) -> materials[mat] = (materials[mat] ?: 0) - q }
                                                when (td.kind) {
                                                    ToolKind.HOE -> hoeTier = td.tier
                                                    ToolKind.AXE -> axeTier = td.tier
                                                    ToolKind.PICKAXE -> pickaxeTier = td.tier
                                                    ToolKind.FISHING_ROD -> rodTier = td.tier
                                                }
                                                gainMastery(MasteryType.CRAFTING, 22)
                                                soundEngine.playSfx("FORGE_HAMMER")
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "Crafted & Equipped ${td.name}!", Color.GREEN, 2.1f))
                                            }
                                        }
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Missing materials!", Color.RED))
                                    }
                                    return true
                                }
                            }
                        }
                        else -> {
                            if (tx in lx..(lx + lw) && ty in 166f..224f) {
                                val oak = materials[MaterialType.OAK_WOOD] ?: 0
                                val flt = materials[MaterialType.FLINT] ?: 0
                                if (oak >= 1 && flt >= 1) {
                                    materials[MaterialType.OAK_WOOD] = oak - 1; materials[MaterialType.FLINT] = flt - 1
                                    torches++
                                    torchLit = true
                                    gainMastery(MasteryType.CRAFTING, 12)
                                    soundEngine.playSfx("TORCH_LIGHT")
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Crafted & Lit Torch! ($torches)", Color.YELLOW))
                                } else if (torches > 0) {
                                    torchLit = !torchLit
                                    soundEngine.playSfx("TORCH_LIGHT")
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, if (torchLit) "Torch Lit!" else "Torch Extinguished", Color.YELLOW))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need 1 Oak Wood + 1 Flint!", Color.RED))
                                }
                                return true
                            }
                            if (tx in rx..(rx + lw) && ty in 166f..224f) {
                                craftCampHere()
                                return true
                            }
                            CraftBranchCatalog.furnitureRecipes.drop(craftFurnPage * 4).take(4).forEachIndexed { idx, fr ->
                                val col = if (idx % 2 == 0) lx else rx
                                val rowY = 236f + (idx / 2) * 82f
                                if (tx in col..(col + lw) && ty in rowY..(rowY + 72f)) {
                                    if (cLv < fr.minCraftLv) {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need Crafting Lv.${fr.minCraftLv}!", Color.RED))
                                    } else if (fr.recipe.all { (materials[it.key] ?: 0) >= it.value }) {
                                        startTimedAction(5, "Building ${fr.furniture.displayName}...", 2.4f, MasteryType.CRAFTING) {
                                            if (Random.nextInt(100) < craftFailChance(mLevel(MasteryType.CRAFTING))) {
                                                val lost = consumePartialRecipe(fr.recipe)
                                                gainMastery(MasteryType.CRAFTING, 6)
                                                soundEngine.playSfx("CRAFT_FAIL")
                                                activeVfx.add(VfxAnim(playerX, playerY - 12f, row = 2, useEnvSheet = true, size = 64f, duration = 0.3f))
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "CRAFT FAILED! Lost $lost", Color.rgb(255, 105, 95), 2.0f))
                                            } else {
                                                fr.recipe.forEach { (mat, q) -> materials[mat] = (materials[mat] ?: 0) - q }
                                                unplacedFurniture.add(fr.furniture)
                                                gainMastery(MasteryType.CRAFTING, 22)
                                                soundEngine.playSfx("WOOD_SAW")
                                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "Crafted ${fr.furniture.displayName}! Place in House", Color.GREEN, 2.0f))
                                            }
                                        }
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Missing materials!", Color.RED))
                                    }
                                    return true
                                }
                            }
                        }
                    }
                    return true
                }

                if (activeOverlay == 2 && activeMarketTown != null) {
                    val m = activeMarketTown!!.market
                    val lx = 110f
                    val totalW = width - 220f
                    val tabW = (totalW - 24f) / 3f
                    val t1x = lx
                    val t2x = lx + tabW + 12f
                    val t3x = lx + (tabW + 12f) * 2f
                    val lw = (width - 260f) / 2f
                    val rx = lx + lw + 30f
                    if (ty in 112f..152f) {
                        if (tx in t1x..(t1x + tabW)) { marketTab = 0; return true }
                        if (tx in t2x..(t2x + tabW)) {
                            if (marketTab == 1) marketFurnPage = (marketFurnPage + 1) % 2 else marketTab = 1
                            return true
                        }
                        if (tx in t3x..(t3x + tabW)) { marketTab = 2; return true }
                    }
                    if (marketTab == 0) {
                        m.listings.take(3).forEachIndexed { idx, item ->
                            val iy = 165f + idx * 78f
                            if (tx in lx..(lx + lw) && ty in iy..(iy + 68f)) {
                                if (gold >= item.priceGold) {
                                    gold -= item.priceGold
                                    item.weapon?.let { ownedWeapons.add(it); equippedWeapon = it }
                                    item.armor?.let { ownedArmors.add(it); equippedArmor = it }
                                    item.materialType?.let { materials[it] = (materials[it] ?: 0) + 1 }
                                    m.listings.remove(item)
                                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Bought ${item.itemName}!", Color.GREEN))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Not enough Gold!", Color.RED))
                                }
                                return true
                            }
                        }
                        val selMat = marketListMats[marketMatIdx % marketListMats.size]
                        if (tx in rx..(rx + lw) && ty in 165f..232f) {
                            val qty = materials[selMat] ?: 0
                            if (qty > 0) {
                                materials[selMat] = qty - 1
                                m.listings.add(0, MarketListing("u_${System.currentTimeMillis()}", selMat.displayName, "Material", customListPrice, profile.name, selMat))
                                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Listed ${selMat.displayName} for ${customListPrice}G!", Color.YELLOW))
                            } else {
                                floatingTexts.add(FloatingText(playerX, playerY - 45f, "No ${selMat.displayName} in bag!", Color.RED))
                            }
                            return true
                        }
                        if (ty in 242f..296f && tx in rx..(rx + lw / 3f - 6f)) { customListPrice = (customListPrice - 5).coerceAtLeast(4); return true }
                        if (ty in 242f..296f && tx in (rx + lw / 3f + 4f)..(rx + 2f * lw / 3f - 4f)) {
                            marketMatIdx = (marketMatIdx + 1) % marketListMats.size
                            customListPrice = m.estimatedPrice(marketListMats[marketMatIdx])
                            return true
                        }
                        if (ty in 242f..296f && tx in (rx + 2f * lw / 3f + 6f)..(rx + lw)) { customListPrice = (customListPrice + 5).coerceAtMost(500); return true }
                        if (tx in rx..(rx + lw / 2f - 4f) && ty in 308f..386f) {
                            val qty = materials[selMat] ?: 0
                            if (qty > 0) {
                                materials[selMat] = qty - 1
                                val tBonus = 1f + (mLevel(MasteryType.TRADING) - 1) * 0.05f
                                val pay = (m.estimatedPrice(selMat) * profile.blessing.tradeGoldMult * tBonus).toInt()
                                gold += pay
                                gainMastery(MasteryType.TRADING, 12)
                                soundEngine.playSfx("COIN_REGISTER")
                                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Sold ${selMat.displayName} (+${pay}G)!", Color.GREEN))
                            } else {
                                floatingTexts.add(FloatingText(playerX, playerY - 45f, "No ${selMat.displayName} in bag!", Color.RED))
                            }
                            return true
                        }
                        if (tx in (rx + lw / 2f + 4f)..(rx + lw) && ty in 308f..386f) {
                            val nextBook = (0..3).firstOrNull { it !in ownedSpellBooks }
                            if (nextBook != null) {
                                val cost = spellBookCosts[nextBook]
                                if (gold >= cost) {
                                    gold -= cost
                                    ownedSpellBooks.add(nextBook)
                                    activeSpellBookIdx = nextBook
                                    soundEngine.playSfx("SPELL_BOOK")
                                    showRewardBanner("LEARNED SPELL BOOK!", "${spellBookNames[nextBook]} equipped!", nextBook)
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Need ${cost}G for ${spellBookNames[nextBook]}!", Color.RED))
                                }
                            } else {
                                activeSpellBookIdx = (activeSpellBookIdx + 1) % 4
                                soundEngine.playSfx("UI_CLICK")
                                floatingTexts.add(FloatingText(playerX, playerY - 45f, "Active Spell: ${spellBookNames[activeSpellBookIdx]}", Color.CYAN))
                            }
                            return true
                        }
                        if (tx in lx..(rx + lw) && ty in 396f..434f) {
                            selectedSeedType = (selectedSeedType + 1) % cropNames.size
                            soundEngine.playSfx("UI_CLICK")
                            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Selected Seed: ${cropNames[selectedSeedType]}", Color.GREEN))
                            return true
                        }
                    } else if (marketTab == 1) {
                        val pageItems = FurnitureType.values().drop(marketFurnPage * 6).take(6)
                        pageItems.forEachIndexed { idx, f ->
                            val col = idx % 2
                            val row = idx / 2
                            val bx = if (col == 0) lx else rx
                            val by = 165f + row * 78f
                            if (tx in bx..(bx + lw) && ty in by..(by + 68f)) {
                                if (gold >= f.priceGold) {
                                    gold -= f.priceGold
                                    unplacedFurniture.add(f)
                                    soundEngine.playSfx("CRAFT")
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Bought ${f.displayName}! Place in House", Color.GREEN, 2.0f))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need ${f.priceGold}G!", Color.RED))
                                }
                                return true
                            }
                        }
                    } else if (marketTab == 2) {
                        AdventureHouse.guildTasks.take(3).forEachIndexed { idx, task ->
                            val iy = 165f + idx * 78f
                            if (tx in lx..(lx + lw) && ty in iy..(iy + 68f)) {
                                val canClaim = if (task.requiredMat != null) {
                                    (materials[task.requiredMat] ?: 0) >= task.requiredQty
                                } else {
                                    playerKills >= task.killTarget
                                }
                                if (canClaim) {
                                    if (task.requiredMat != null) {
                                        materials[task.requiredMat] = (materials[task.requiredMat] ?: 0) - task.requiredQty
                                    } else {
                                        playerKills = (playerKills - task.killTarget).coerceAtLeast(0)
                                    }
                                    gold += task.rewardGold
                                    standardPotions += 1
                                    AdventureHouse.guildTasks.remove(task)
                                    AdventureHouse.guildTasks.add(AdventureHouse.generateRandomQuest())
                                    soundEngine.playSfx("QUEST_COMPLETE")
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Quest Complete! +${task.rewardGold}G, +${task.rewardXp} XP", Color.GREEN, 2.2f))
                                    showRewardBanner("GUILD QUEST COMPLETE!", "+${task.rewardGold}G, +${task.rewardXp} XP & +1 Potion!", 4)
                                    awardPlayerXp(task.rewardXp)
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Requirements not met yet!", Color.YELLOW))
                                }
                                return true
                            }
                        }
                        if (tx in rx..(rx + lw) && ty in 165f..242f) {
                            AdventureHouse.refreshRandomQuests()
                            soundEngine.playSfx("CRAFT")
                            floatingTexts.add(FloatingText(playerX, playerY - 45f, "New Random NPC Quests Posted!", Color.CYAN))
                            return true
                        }
                    }
                    return true
                }

                if (activeOverlay == 10 && activeHousePlot != null) {
                    val hp = activeHousePlot!!
                    if (!hp.owned) {
                        val cx = width / 2f
                        if (tx in (cx - 210f)..(cx + 210f) && ty in 345f..415f) {
                            if (gold >= hp.buyPrice) {
                                gold -= hp.buyPrice
                                hp.owned = true
                                hp.tier = 1
                                soundEngine.playSfx("BUILD_HOUSE")
                                floatingTexts.add(FloatingText(playerX, playerY - 55f, "Purchased ${hp.plotName}! (Wooden Cabin)", Color.GREEN, 2.3f))
                            } else {
                                floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need ${hp.buyPrice}G to buy plot!", Color.RED))
                            }
                        }
                        return true
                    } else {
                        val lx = 105f
                        val lw = (width - 250f) / 2f
                        val rx = lx + lw + 30f
                        if (tx in rx..(rx + lw) && ty in 128f..192f) {
                            activeOverlay = 0
                            val targetInt = if (hp.tier >= 2) WorldZoneId.INTERIOR_MANOR else WorldZoneId.INTERIOR_COTTAGE
                            enterZone(targetInt, showLoading = true)
                            return true
                        }
                        if (tx in lx..(lx + lw) && ty in 128f..192f) {
                            when (hp.tier) {
                                1 -> {
                                    val oak = materials[MaterialType.OAK_WOOD] ?: 0
                                    val stn = materials[MaterialType.STONE] ?: 0
                                    if (gold >= 150 && oak >= 4 && stn >= 3) {
                                        gold -= 150
                                        materials[MaterialType.OAK_WOOD] = oak - 4
                                        materials[MaterialType.STONE] = stn - 3
                                        hp.tier = 2
                                        soundEngine.playSfx("BUILD_HOUSE")
                                        floatingTexts.add(FloatingText(playerX, playerY - 55f, "Upgraded to Cottage (2 Rooms, 5 Slots)!", Color.CYAN, 2.3f))
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need 150G, 4 Oak Wood, 3 Stone!", Color.RED))
                                    }
                                }
                                2 -> {
                                    val eld = materials[MaterialType.ELDER_WOOD] ?: 0
                                    val irn = materials[MaterialType.IRON_ORE] ?: 0
                                    if (gold >= 300 && eld >= 4 && irn >= 4) {
                                        gold -= 300
                                        materials[MaterialType.ELDER_WOOD] = eld - 4
                                        materials[MaterialType.IRON_ORE] = irn - 4
                                        hp.tier = 3
                                        soundEngine.playSfx("BUILD_HOUSE")
                                        broadcastAchievement("built a Tier 3 Stone Manor in ${hp.townName}!")
                                        floatingTexts.add(FloatingText(playerX, playerY - 55f, "Upgraded to Stone Manor (3 Rooms, 8 Slots)!", Color.YELLOW, 2.4f))
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need 300G, 4 Elderwood, 4 Iron Ore!", Color.RED))
                                    }
                                }
                                else -> floatingTexts.add(FloatingText(playerX, playerY - 50f, "Already Max Tier Stone Manor!", Color.LTGRAY))
                            }
                            return true
                        }
                        if (tx in lx..(lx + lw) && ty in 202f..266f) {
                            if (isDirty) {
                                isDirty = false
                                dirtyClothesCount++
                                if (cleanClothesCount > 0) {
                                    cleanClothesCount--
                                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Showered & Changed into Clean Clothes!", Color.CYAN, 2.2f))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Showered! Wash & Dry dirty clothes outside!", Color.CYAN, 2.2f))
                                }
                                soundEngine.playSfx("SHOWER")
                            } else {
                                soundEngine.playSfx("SHOWER")
                                floatingTexts.add(FloatingText(playerX, playerY - 50f, "Refreshing shower! You're spotless.", Color.CYAN))
                            }
                            return true
                        }
                        if (tx in lx..(lx + lw) && ty in 276f..340f) {
                            when {
                                hp.driedClothesReady > 0 -> {
                                    cleanClothesCount += hp.driedClothesReady
                                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Collected +${hp.driedClothesReady} Clean Clothes!", Color.GREEN, 2.0f))
                                    hp.driedClothesReady = 0
                                    soundEngine.playSfx("HEAL")
                                }
                                hp.clothesDrying -> {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Drying outside... ${hp.dryingTimerSec.toInt()}s left", Color.CYAN))
                                }
                                dirtyClothesCount > 0 -> {
                                    dirtyClothesCount--
                                    hp.clothesDrying = true
                                    hp.dryingTimerSec = 10f
                                    soundEngine.playSfx("WASH_CLOTHES")
                                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Washed & Hung Clothes Outside (10s)!", Color.CYAN, 2.1f))
                                }
                                else -> floatingTexts.add(FloatingText(playerX, playerY - 50f, "No dirty clothes! Hunt large game first.", Color.LTGRAY))
                            }
                            return true
                        }
                        if (tx in lx..(lx + lw) && ty in 350f..412f) {
                            val nextF = unplacedFurniture.firstOrNull()
                            if (nextF == null) {
                                floatingTexts.add(FloatingText(playerX, playerY - 50f, "Buy furniture in Market or Craft it!", Color.YELLOW))
                            } else if (hp.furniture.size >= hp.maxFurnitureSlots()) {
                                floatingTexts.add(FloatingText(playerX, playerY - 50f, "Rooms full! Upgrade House for more slots.", Color.RED))
                            } else {
                                unplacedFurniture.removeAt(0)
                                hp.furniture.add(nextF)
                                soundEngine.playSfx("BUILD_HOUSE")
                                floatingTexts.add(FloatingText(playerX, playerY - 50f, "Placed ${nextF.displayName} in room!", Color.GREEN))
                            }
                            return true
                        }
                        val fw = (lw - 12f) / 2f
                        hp.furniture.take(8).forEachIndexed { idx, f ->
                            val col = idx % 2
                            val row = idx / 2
                            val fx = rx + col * (fw + 12f)
                            val fy = 124f + row * 72f
                            if (tx in fx..(fx + fw) && ty in fy..(fy + 64f)) {
                                when (f) {
                                    FurnitureType.BED -> {
                                        energy = 100f
                                        playerHp = effectiveMaxHp()
                                        sleepOverlayTimer = 1.4f
                                        soundEngine.playSfx("HEAL")
                                        activeOverlay = 0
                                        floatingTexts.add(FloatingText(playerX, playerY - 55f, "Rested in Home Bed! 100% HP & Energy", Color.CYAN, 2.1f))
                                    }
                                    FurnitureType.COOKING_STOVE -> {
                                        val raw = materials[MaterialType.RAW_MEAT] ?: 0
                                        if (raw > 0 && rawCrops > 0) {
                                            materials[MaterialType.RAW_MEAT] = raw - 1; rawCrops--
                                            val stew = FoodCatalog.allFoods.firstOrNull { it.id == "spiced_stew" } ?: FoodCatalog.allFoods[0]
                                            foodBag.add(stew)
                                            gainMastery(MasteryType.COOKING, 18)
                                            soundEngine.playSfx("CRAFT")
                                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Cooked Spiced Meat Stew at Hearth!", Color.YELLOW))
                                        } else if (raw > 0) {
                                            materials[MaterialType.RAW_MEAT] = raw - 1
                                            val steak = FoodCatalog.allFoods.firstOrNull { it.id == "prime_steak" } ?: FoodCatalog.allFoods[0]
                                            foodBag.add(steak)
                                            if (mLevel(MasteryType.COOKING) >= 5 && Random.nextInt(100) < 35) foodBag.add(steak)
                                            gainMastery(MasteryType.COOKING, 15)
                                            soundEngine.playSfx("CRAFT")
                                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Cooked Prime Steak at Hearth!", Color.YELLOW))
                                        } else if (rawCrops > 0) {
                                            rawCrops--
                                            val pie = FoodCatalog.allFoods.firstOrNull { it.id == "berry_pie" } ?: FoodCatalog.allFoods[0]
                                            foodBag.add(pie)
                                            gainMastery(MasteryType.COOKING, 12)
                                            soundEngine.playSfx("CRAFT")
                                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Baked Golden Berry Pie at Hearth!", Color.YELLOW))
                                        } else {
                                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need Raw Meat or Crops!", Color.RED))
                                        }
                                    }
                                    FurnitureType.POTION_TABLE -> {
                                        val mana = materials[MaterialType.MANA_CRYSTAL] ?: 0
                                        val moon = materials[MaterialType.HERB_MOONLEAF] ?: 0
                                        val blood = materials[MaterialType.HERB_BLOODROOT] ?: 0
                                        val blossom = materials[MaterialType.HERB_MANA_BLOSSOM] ?: 0
                                        val sun = materials[MaterialType.HERB_SUNBERRY] ?: 0
                                        if (sun <= 0 && blossom <= 0 && blood <= 0 && moon <= 0 && mana <= 0 && rawCrops < 2 && gold < 15) {
                                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need Herbs, 1 Mana Crystal, 2 Crops, or 15G!", Color.RED))
                                        } else {
                                            startTimedAction(4, "Brewing Potion...", 2.3f, MasteryType.ALCHEMY) {
                                                val aLv = mLevel(MasteryType.ALCHEMY)
                                                if (Random.nextInt(100) < craftFailChance(aLv)) {
                                                    val lostNote = when {
                                                        sun > 0 -> { materials[MaterialType.HERB_SUNBERRY] = sun - 1; "1 Sunberry" }
                                                        blossom > 0 -> { materials[MaterialType.HERB_MANA_BLOSSOM] = blossom - 1; "1 Mana Blossom" }
                                                        blood > 0 -> { materials[MaterialType.HERB_BLOODROOT] = blood - 1; "1 Bloodroot" }
                                                        moon > 0 -> { materials[MaterialType.HERB_MOONLEAF] = moon - 1; "1 Moonleaf" }
                                                        mana > 0 -> { materials[MaterialType.MANA_CRYSTAL] = mana - 1; "1 Mana Crystal" }
                                                        rawCrops >= 2 -> { rawCrops -= 1; "1 Raw Crop" }
                                                        else -> { gold = (gold - 8).coerceAtLeast(0); "8G herbs" }
                                                    }
                                                    gainMastery(MasteryType.ALCHEMY, 5)
                                                    soundEngine.playSfx("CRAFT_FAIL")
                                                    activeVfx.add(VfxAnim(playerX, playerY - 12f, row = 2, useEnvSheet = true, size = 64f, duration = 0.3f))
                                                    floatingTexts.add(FloatingText(playerX, playerY - 54f, "BREW FAILED! Lost $lostNote", Color.rgb(255, 105, 95), 2.1f))
                                                } else when {
                                                    sun > 0 -> {
                                                        materials[MaterialType.HERB_SUNBERRY] = sun - 1
                                                        standardPotions += 2; manaPotions += 2
                                                        gainMastery(MasteryType.ALCHEMY, 24)
                                                        soundEngine.playSfx("HERB_BREW")
                                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Sunberry Elixir: +2 HP & +2 MP Potions!", Color.rgb(255, 225, 95)))
                                                    }
                                                    blossom > 0 -> {
                                                        materials[MaterialType.HERB_MANA_BLOSSOM] = blossom - 1
                                                        manaPotions += 2
                                                        gainMastery(MasteryType.ALCHEMY, 20)
                                                        soundEngine.playSfx("HERB_BREW")
                                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Mana Blossom: +2 Mana Potions!", Color.CYAN))
                                                    }
                                                    blood > 0 -> {
                                                        materials[MaterialType.HERB_BLOODROOT] = blood - 1
                                                        standardPotions += 2
                                                        gainMastery(MasteryType.ALCHEMY, 20)
                                                        soundEngine.playSfx("HERB_BREW")
                                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Bloodroot Tonic: +2 Healing Potions!", Color.MAGENTA))
                                                    }
                                                    moon > 0 -> {
                                                        materials[MaterialType.HERB_MOONLEAF] = moon - 1
                                                        standardPotions += 1; manaPotions += 1
                                                        gainMastery(MasteryType.ALCHEMY, 18)
                                                        soundEngine.playSfx("HERB_BREW")
                                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Moonleaf Brew: +1 HP & +1 MP Potion!", Color.GREEN))
                                                    }
                                                    mana > 0 -> {
                                                        materials[MaterialType.MANA_CRYSTAL] = mana - 1
                                                        standardPotions += 2
                                                        gainMastery(MasteryType.ALCHEMY, 18)
                                                        soundEngine.playSfx("POTION_BREW")
                                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Brewed +2 Healing Potions!", Color.MAGENTA))
                                                    }
                                                    rawCrops >= 2 -> {
                                                        rawCrops -= 2
                                                        standardPotions++
                                                        gainMastery(MasteryType.ALCHEMY, 14)
                                                        soundEngine.playSfx("POTION_BREW")
                                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Brewed +1 Healing Potion!", Color.MAGENTA))
                                                    }
                                                    else -> {
                                                        gold -= 15
                                                        standardPotions++
                                                        gainMastery(MasteryType.ALCHEMY, 12)
                                                        soundEngine.playSfx("POTION_BREW")
                                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Brewed +1 Potion (15G herbs)!", Color.MAGENTA))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    FurnitureType.BUTCHERING_TABLE -> {
                                        if (carriedCarcass != null) {
                                            val cName = carriedCarcass!!
                                            val (meatGain, hideGain, peltGain) = when {
                                                cName.contains("Cow") -> Triple(6, 4, 0)
                                                cName.contains("Boar") -> Triple(5, 3, 1)
                                                else -> Triple(4, 3, 0)
                                            }
                                            materials[MaterialType.RAW_MEAT] = (materials[MaterialType.RAW_MEAT] ?: 0) + meatGain
                                            materials[MaterialType.LEATHER] = (materials[MaterialType.LEATHER] ?: 0) + hideGain
                                            if (peltGain > 0) materials[MaterialType.RARE_PELT] = (materials[MaterialType.RARE_PELT] ?: 0) + peltGain
                                            carriedCarcass = null
                                            isDirty = true
                                            gainMastery(MasteryType.HUNTING, 24)
                                            soundEngine.playSfx("BUTCHER")
                                            floatingTexts.add(FloatingText(playerX, playerY - 55f, "Butchered $cName: +$meatGain Meat, +$hideGain Hide!", Color.GREEN, 2.3f))
                                        } else if (smallCarcasses > 0) {
                                            smallCarcasses--
                                            materials[MaterialType.RAW_MEAT] = (materials[MaterialType.RAW_MEAT] ?: 0) + 2
                                            materials[MaterialType.LEATHER] = (materials[MaterialType.LEATHER] ?: 0) + 1
                                            gainMastery(MasteryType.HUNTING, 14)
                                            soundEngine.playSfx("BUTCHER")
                                            floatingTexts.add(FloatingText(playerX, playerY - 55f, "Butchered Rabbit: +2 Meat, +1 Hide!", Color.GREEN, 2.0f))
                                        } else {
                                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "No Carcass! Hunt Rabbits or Deer/Cow/Boar.", Color.YELLOW))
                                        }
                                    }
                                    FurnitureType.SEWING_LOOM -> {
                                        craftBranch = 2
                                        activeOverlay = 1
                                        soundEngine.playSfx("SEW_CLOTH")
                                    }
                                    FurnitureType.FORGE_ANVIL -> {
                                        craftBranch = 0
                                        activeOverlay = 1
                                        soundEngine.playSfx("FORGE_HAMMER")
                                    }
                                    FurnitureType.CARPENTER_BENCH -> {
                                        craftBranch = 3
                                        activeOverlay = 1
                                        soundEngine.playSfx("WOOD_SAW")
                                    }
                                    FurnitureType.WALL_TORCH -> {
                                        torchLit = !torchLit
                                        soundEngine.playSfx("TORCH_LIGHT")
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, if (torchLit) "Torch Lit!" else "Torch Extinguished", Color.YELLOW))
                                    }
                                    FurnitureType.OAK_TABLE -> {
                                        playerHp = (playerHp + 10).coerceAtMost(effectiveMaxHp())
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Relaxed at Oak Table (+10 HP)!", Color.GREEN))
                                    }
                                    FurnitureType.BOOKCASE -> {
                                        gainMastery(MasteryType.CRAFTING, 10)
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Studied Craft Tomes (+10 Crafting XP)!", Color.CYAN))
                                    }
                                    FurnitureType.STORAGE_CHEST -> {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Chest Safe: Meat=${materials[MaterialType.RAW_MEAT] ?: 0}, Hide=${materials[MaterialType.LEATHER] ?: 0}", Color.CYAN))
                                    }
                                }
                                return true
                            }
                        }
                    }
                    return true
                }

                if (activeOverlay == 11) {
                    val tbW = (width - 250f) / 3f
                    if (ty in 112f..152f) {
                        for (idx in 0..2) {
                            val bx = 100f + idx * (tbW + 25f)
                            if (tx in bx..(bx + tbW)) { tavernTab = idx; return true }
                        }
                    }
                    val lx = 105f
                    val lw = (width - 250f) / 2f
                    val rx = lx + lw + 30f
                    when (tavernTab) {
                        0 -> {
                            if (tx in lx..(lx + lw) && ty in 164f..224f) {
                                val canOpen = mLevel(MasteryType.COOKING) >= 5 || mLevel(MasteryType.TRADING) >= 5
                                if (!canOpen) {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need Cooking or Trading Mastery Lv.5!", Color.RED))
                                } else {
                                    tavernOpen = !tavernOpen
                                    soundEngine.playSfx(if (tavernOpen) "COIN_REGISTER" else "SIT_CHAIR")
                                    floatingTexts.add(FloatingText(playerX, playerY - 55f, if (tavernOpen) "Tavern & Inn is NOW OPEN!" else "Tavern Closed", Color.YELLOW, 2.0f))
                                }
                                return true
                            }
                            if (tx in lx..(lx + lw) && ty in 234f..294f) {
                                val meat = materials[MaterialType.RAW_MEAT] ?: 0
                                if (meat > 0) {
                                    materials[MaterialType.RAW_MEAT] = meat - 1
                                    tavernMealsStock++
                                    tavernAleStock++
                                    gainMastery(MasteryType.COOKING, 18)
                                    soundEngine.playSfx("CRAFT")
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Stocked +1 Tavern Meal & +1 Ale!", Color.GREEN))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need 1 Raw Meat!", Color.RED))
                                }
                                return true
                            }
                            if (tx in lx..(lx + lw) && ty in 304f..372f) {
                                val nextSF = ShopFurnitureType.values().firstOrNull { it !in shopFurniture }
                                if (nextSF != null) {
                                    if (gold >= nextSF.priceGold) {
                                        gold -= nextSF.priceGold
                                        shopFurniture.add(nextSF)
                                        soundEngine.playSfx("BUILD_HOUSE")
                                        floatingTexts.add(FloatingText(playerX, playerY - 55f, "Placed ${nextSF.displayName} in Tavern!", Color.GREEN, 2.1f))
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need ${nextSF.priceGold}G!", Color.RED))
                                    }
                                }
                                return true
                            }
                            tavernRooms.forEachIndexed { idx, rm ->
                                val ry = 164f + idx * 62f
                                if (tx in rx..(rx + lw) && ty in ry..(ry + 54f)) {
                                    if (rm.unlocked) {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "${rm.title} earns ${rm.sleepPriceGold}G/night!", Color.CYAN))
                                    } else {
                                        val woodMat = if (rm.isLuxury) MaterialType.ELDER_WOOD else MaterialType.OAK_WOOD
                                        val clothMat = if (rm.roomNumber >= 2) MaterialType.SILK_FABRIC else MaterialType.LINEN_FABRIC
                                        val wQty = materials[woodMat] ?: 0
                                        val cQty = materials[clothMat] ?: 0
                                        if (gold >= rm.craftGoldCost && wQty >= rm.oakCost && cQty >= rm.fabricCost) {
                                            gold -= rm.craftGoldCost
                                            materials[woodMat] = wQty - rm.oakCost
                                            materials[clothMat] = cQty - rm.fabricCost
                                            rm.unlocked = true
                                            gainMastery(MasteryType.CRAFTING, 25)
                                            soundEngine.playSfx("BUILD_HOUSE")
                                            floatingTexts.add(FloatingText(playerX, playerY - 55f, "Built ${rm.title}! Charges ${rm.sleepPriceGold}G/night", Color.YELLOW, 2.4f))
                                        } else {
                                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need ${rm.craftGoldCost}G, ${rm.oakCost} ${woodMat.displayName}, ${rm.fabricCost} ${clothMat.displayName}!", Color.RED, 2.2f))
                                        }
                                    }
                                    return true
                                }
                            }
                        }
                        1 -> {
                            ProfessionShopType.values().drop(1).forEachIndexed { idx, ps ->
                                val col = if (idx % 2 == 0) lx else rx
                                val rowY = 168f + (idx / 2) * 114f
                                if (tx in col..(col + lw) && ty in rowY..(rowY + 98f)) {
                                    val curLv = mLevel(ps.reqMastery)
                                    if (curLv >= ps.reqLevel || ps in unlockedProfShops) {
                                        unlockedProfShops.add(ps)
                                        gold += 85
                                        soundEngine.playSfx("COIN_REGISTER")
                                        floatingTexts.add(FloatingText(playerX, playerY - 55f, "${ps.title}: Sold Masterwork (+85G)!", Color.YELLOW, 2.2f))
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 50f, "Reach ${ps.reqMastery.displayName} Lv.${ps.reqLevel} to unlock!", Color.RED))
                                    }
                                    return true
                                }
                            }
                        }
                        else -> {
                            if (tx in lx..(lx + lw) && ty in 168f..268f) {
                                isSitting = !isSitting
                                activeOverlay = 0
                                soundEngine.playSfx("SIT_CHAIR")
                                floatingTexts.add(FloatingText(playerX, playerY - 50f, if (isSitting) "Sitting & Relaxing (+HP/+EN)" else "Stood up", Color.CYAN))
                                return true
                            }
                            if (tx in rx..(rx + lw) && ty in 168f..268f) {
                                if (gold >= 15) {
                                    gold -= 15
                                    hunger = (hunger + 45f).coerceAtMost(100f)
                                    playerHp = (playerHp + 30).coerceAtMost(effectiveMaxHp())
                                    eatAnimTimer = 1.4f
                                    activeOverlay = 0
                                    soundEngine.playSfx("EAT_FOOD")
                                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Ate Hot Tavern Meal (+45 Hunger, +30 HP)!", Color.YELLOW, 2.0f))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need 15G!", Color.RED))
                                }
                                return true
                            }
                            if (tx in lx..(lx + lw) && ty in 286f..386f) {
                                if (gold >= 12) {
                                    gold -= 12
                                    energy = (energy + 25f).coerceAtMost(100f)
                                    playerHp = (playerHp + 15).coerceAtMost(effectiveMaxHp())
                                    drinkAnimTimer = 1.4f
                                    activeOverlay = 0
                                    soundEngine.playSfx("DRINK_ALE")
                                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Drank Tavern Ale (+25 Energy, +15 HP)!", Color.CYAN, 2.0f))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need 12G!", Color.RED))
                                }
                                return true
                            }
                            if (tx in rx..(rx + lw) && ty in 286f..386f) {
                                val bestRoom = tavernRooms.lastOrNull { it.unlocked }
                                val cost = if (bestRoom != null) 0 else 25
                                if (gold >= cost) {
                                    gold -= cost
                                    energy = 100f
                                    playerHp = effectiveMaxHp()
                                    sleepOverlayTimer = 1.6f
                                    activeOverlay = 0
                                    soundEngine.playSfx("SNORE_ZZZ")
                                    floatingTexts.add(FloatingText(playerX, playerY - 55f, "Slept Soundly! 100% HP & Energy", Color.CYAN, 2.2f))
                                } else {
                                    floatingTexts.add(FloatingText(playerX, playerY - 50f, "Need 25G for Inn Room!", Color.RED))
                                }
                                return true
                            }
                        }
                    }
                    return true
                }

                if (activeOverlay == 3) {
                    val lx = 105f
                    val lw = (width - 250f) / 2f
                    val rx = lx + lw + 30f
                    if (tx in lx..(lx + lw) && ty in 140f..225f && ownedWeapons.isNotEmpty()) {
                        equippedWeapon = ownedWeapons[(ownedWeapons.indexOf(equippedWeapon) + 1) % ownedWeapons.size]
                    } else if (tx in lx..(lx + lw) && ty in 240f..325f && ownedArmors.isNotEmpty()) {
                        val nextArmor = ownedArmors[(ownedArmors.indexOf(equippedArmor) + 1) % ownedArmors.size]
                        if (nextArmor.isHeavy && profile.hasRestriction(Restriction.NO_HEAVY_ARMOR)) {
                            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Cannot wear Heavy Armor!", Color.RED))
                        } else {
                            equippedArmor = nextArmor
                        }
                    } else if (tx in rx..(rx + lw) && ty in 140f..225f) {
                        performEatNextFood()
                    } else if (tx in rx..(rx + lw) && ty in 240f..325f) {
                        if (elvenElixirs > 0) {
                            elvenElixirs--
                            playerHp = (playerHp + 85).coerceAtMost(effectiveMaxHp())
                            activeDebuffs.clear()
                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Elven Elixir: +85 HP & Cured!", Color.CYAN))
                        } else if (standardPotions > 0) {
                            standardPotions--
                            playerHp = (playerHp + 35).coerceAtMost(effectiveMaxHp())
                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Herbal Potion: +35 HP", Color.GREEN))
                        } else {
                            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Visit a Shrine to brew Potions!", Color.YELLOW))
                        }
                    } else if (ty in 340f..405f) {
                        val bs = materials[MaterialType.BLOODSTONE_ORE] ?: 0
                        if (profile.race == Race.ORC && bs > 0) {
                            materials[MaterialType.BLOODSTONE_ORE] = bs - 1
                            bloodstoneBonusAtk += 5
                            floatingTexts.add(FloatingText(playerX, playerY - 50f, "Bloodstone Infused: +5 Permanent ATK!", Color.rgb(255, 110, 90)))
                        } else if (profile.race != Race.ORC) {
                            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Only Orcs can infuse Bloodstone Ore!", Color.RED))
                        }
                    }
                    return true
                }

                if (activeOverlay == 9) {
                    isReelingHeld = true
                    soundEngine.playSfx("FISH_REEL")
                    fishBarVel = (fishBarVel + 0.45f).coerceAtMost(1.2f)
                    return true
                }

                if (activeOverlay == 8) {
                    activeOverlay = 4
                    return true
                }

                if (activeOverlay == 4) {
                    if (ty > 375f) {
                        activeOverlay = 8
                        return true
                    }
                    if (statPoints <= 0) {
                        floatingTexts.add(FloatingText(playerX, playerY - 45f, "Level up to earn more Stat Points!", Color.YELLOW))
                        return true
                    }
                    val bw = (width - 260f) / 2f
                    val lx = 105f
                    val rx = lx + bw + 30f
                    when {
                        tx in lx..(lx + bw) && ty in 155f..245f -> { strPoints++; statPoints-- }
                        tx in rx..(rx + bw) && ty in 155f..245f -> {
                            if (profile.hasRestriction(Restriction.NO_MAGIC)) {
                                floatingTexts.add(FloatingText(playerX, playerY - 45f, "${profile.race.displayName} cannot use Magic!", Color.RED))
                            } else {
                                intPoints++; statPoints--
                            }
                        }
                        tx in lx..(lx + bw) && ty in 265f..355f -> { agiPoints++; statPoints-- }
                        tx in rx..(rx + bw) && ty in 265f..355f -> { vitPoints++; statPoints--; playerHp = (playerHp + 12).coerceAtMost(effectiveMaxHp()) }
                    }
                    return true
                }

                if (activeOverlay == 13) {
                    val tabW = (width - 260f) / 2f
                    for (idx in 0..1) {
                        val r = RectF(130f + idx * (tabW + 10f), 96f, 130f + idx * (tabW + 10f) + tabW, 136f)
                        if (r.contains(tx, ty)) {
                            skillTreeTab = idx
                            soundEngine.playSfx("UI_CLICK")
                            return true
                        }
                    }
                    fun equipOrToggleSkill(sk: SkillDef) {
                        val existing = skillSlots.indexOfFirst { it?.id == sk.id }
                        if (existing >= 0) {
                            skillSlots[existing] = null
                            soundEngine.playSfx("UI_CLICK")
                        } else {
                            val empty = skillSlots.indexOfFirst { it == null }
                            val targetSlot = if (empty >= 0) empty else 3
                            skillSlots[targetSlot] = sk
                            soundEngine.playSfx("UI_CLICK")
                            floatingTexts.add(FloatingText(playerX, playerY - 45f, "Equipped ${sk.name} -> Slot ${targetSlot + 1}", Color.CYAN))
                        }
                    }
                    if (skillTreeTab == 0) {
                        val racialTree = SkillCatalog.racialSkillTree(profile.race)
                        val colW = (width - 280f) / 2f
                        val rowH = (height - 235f) / 5f
                        racialTree.forEachIndexed { idx, sk ->
                            val col = idx % 2
                            val row = idx / 2
                            val bx = 130f + col * (colW + 20f)
                            val by = 148f + row * rowH
                            val card = RectF(bx, by, bx + colW, by + rowH - 8f)
                            if (card.contains(tx, ty)) {
                                if (sk.id in unlockedSkills) {
                                    equipOrToggleSkill(sk)
                                } else if (playerLevel < sk.minLevel) {
                                    soundEngine.playSfx("LOW_RESOURCE")
                                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Requires Lv.${sk.minLevel}!", Color.YELLOW))
                                } else if (skillPoints < sk.treeCost) {
                                    soundEngine.playSfx("LOW_RESOURCE")
                                    floatingTexts.add(FloatingText(playerX, playerY - 45f, "Need ${sk.treeCost} Skill Point(s)!", Color.RED))
                                } else {
                                    skillPoints -= sk.treeCost
                                    unlockedSkills.add(sk.id)
                                    val empty = skillSlots.indexOfFirst { it == null }
                                    if (empty >= 0) skillSlots[empty] = sk
                                    soundEngine.playSfx("SKILL_UNLOCK")
                                    floatingTexts.add(FloatingText(playerX, playerY - 52f, "Unlocked ${sk.name}!", Color.GREEN))
                                }
                                return true
                            }
                        }
                    } else if (!profile.classPath.id.startsWith("novice_")) {
                        val classSkills = SkillCatalog.classSkillsFor(profile.classPath)
                        val rowH = (height - 235f) / 5f
                        classSkills.forEachIndexed { idx, sk ->
                            val by = 148f + idx * rowH
                            val card = RectF(130f, by, width - 130f, by + rowH - 8f)
                            if (card.contains(tx, ty)) {
                                equipOrToggleSkill(sk)
                                return true
                            }
                        }
                    }
                    return true
                }
                if (activeOverlay == 12) {
                    val lx = 105f
                    val totalW = width - 210f
                    val tabW = (totalW - 24f) / 3f
                    val t1x = lx
                    val t2x = lx + tabW + 12f
                    val t3x = lx + (tabW + 12f) * 2f
                    val lw = (width - 250f) / 2f
                    val rx = lx + lw + 30f
                    if (ty in 112f..152f) {
                        if (tx in t1x..(t1x + tabW)) { storyTab = 0; return true }
                        if (tx in t2x..(t2x + tabW)) { storyTab = 1; return true }
                        if (tx in t3x..(t3x + tabW)) { storyTab = 2; return true }
                    }
                    if (storyTab == 0) {
                        val ch = StoryCatalog.mainChapters[(currentChapter - 1).coerceIn(0, StoryCatalog.mainChapters.lastIndex)]
                        if (tx in rx..(rx + lw) && ty in 165f..245f) {
                            activeOverlay = 0
                            playCutscene(ch.introCutsceneId)
                            return true
                        }
                        if (tx in rx..(rx + lw) && ty in 265f..345f) {
                            val objDone = (!ch.reqBoss || demonLordDefeated) && (storyKills >= ch.reqKills) && (playerLevel >= ch.reqLevel)
                            if (currentChapter >= 12) {
                                activeOverlay = 0
                                playCutscene(21)
                            } else if (objDone) {
                                gold += ch.rewardGold
                                skillPoints += 2
                                standardPotions += 2
                                manaPotions += 2
                                currentChapter = (currentChapter + 1).coerceAtMost(12)
                                soundEngine.playSfx("QUEST_COMPLETE")
                                showRewardBanner("CHAPTER ${ch.chapter} COMPLETE!", "+${ch.rewardGold}G, +${ch.rewardXp} XP, +2 SP!", 14)
                                awardPlayerXp(ch.rewardXp)
                                activeOverlay = 0
                                playCutscene(ch.outroCutsceneId)
                            } else {
                                floatingTexts.add(FloatingText(playerX, playerY - 48f, "Complete chapter objective first!", Color.YELLOW))
                            }
                            return true
                        }
                    } else if (storyTab == 1) {
                        val filtered = StoryCatalog.subQuests.filter { moodFilter == null || it.mood == moodFilter }
                        val maxPage = ((filtered.size - 1) / 4).coerceAtLeast(0)
                        val curP = subQuestPage.coerceIn(0, maxPage)
                        filtered.drop(curP * 4).take(4).forEachIndexed { idx, sq ->
                            val col = idx % 2
                            val row = idx / 2
                            val bx = if (col == 0) lx else rx
                            val by = 165f + row * 84f
                            if (tx in bx..(bx + lw) && ty in by..(by + 74f)) {
                                if (sq.id in completedSubQuests) {
                                    activeOverlay = 0
                                    playCutscene(sq.cutsceneId)
                                } else {
                                    val canClaim = when (sq.objective) {
                                        SubQuestObjective.KILL_MONSTERS -> playerKills >= sq.targetCount
                                        SubQuestObjective.GATHER_WOOD -> (materials[MaterialType.OAK_WOOD] ?: 0) >= sq.targetCount
                                        SubQuestObjective.GATHER_ORE -> (materials[MaterialType.IRON_ORE] ?: 0) >= sq.targetCount
                                        SubQuestObjective.GATHER_MEAT -> (materials[MaterialType.RAW_MEAT] ?: 0) >= sq.targetCount
                                        SubQuestObjective.GATHER_FISH -> (materials[MaterialType.FISH_CARP] ?: 0) >= sq.targetCount
                                        SubQuestObjective.REACH_LEVEL -> playerLevel >= sq.targetCount
                                    }
                                    if (canClaim) {
                                        when (sq.objective) {
                                            SubQuestObjective.GATHER_WOOD -> materials[MaterialType.OAK_WOOD] = (materials[MaterialType.OAK_WOOD] ?: 0) - sq.targetCount
                                            SubQuestObjective.GATHER_ORE -> materials[MaterialType.IRON_ORE] = (materials[MaterialType.IRON_ORE] ?: 0) - sq.targetCount
                                            SubQuestObjective.GATHER_MEAT -> materials[MaterialType.RAW_MEAT] = (materials[MaterialType.RAW_MEAT] ?: 0) - sq.targetCount
                                            SubQuestObjective.GATHER_FISH -> materials[MaterialType.FISH_CARP] = (materials[MaterialType.FISH_CARP] ?: 0) - sq.targetCount
                                            else -> {}
                                        }
                                        completedSubQuests.add(sq.id)
                                        gold += sq.rewardGold
                                        if (sq.id % 5 == 0) skillPoints += 1
                                        soundEngine.playSfx("QUEST_COMPLETE")
                                        showRewardBanner("SUB-QUEST COMPLETE: ${sq.title}", "+${sq.rewardGold}G & +${sq.rewardXp} XP!", 4)
                                        awardPlayerXp(sq.rewardXp)
                                        activeOverlay = 0
                                        playCutscene(sq.cutsceneId)
                                    } else {
                                        floatingTexts.add(FloatingText(playerX, playerY - 45f, "Need ${sq.targetCount} for ${sq.title}!", Color.YELLOW))
                                    }
                                }
                                return true
                            }
                        }
                        if (ty in 345f..400f && tx in lx..(lx + lw * 0.48f)) { subQuestPage = (curP - 1).coerceAtLeast(0); return true }
                        if (ty in 345f..400f && tx in (lx + lw * 0.52f)..(lx + lw)) { subQuestPage = (curP + 1).coerceAtMost(maxPage); return true }
                        if (ty in 345f..400f && tx in rx..(rx + lw)) {
                            moodFilter = when (moodFilter) {
                                null -> CutsceneMood.GOOD
                                CutsceneMood.GOOD -> CutsceneMood.SAD
                                CutsceneMood.SAD -> CutsceneMood.FIGHTING
                                CutsceneMood.FIGHTING -> CutsceneMood.FUNNY
                                CutsceneMood.FUNNY -> null
                            }
                            subQuestPage = 0
                            return true
                        }
                    } else {
                        val allCs = (1..300).map { StoryCatalog.getCutscene(it, profile.name, profile.race.displayName) }
                            .filter { moodFilter == null || it.mood == moodFilter }
                        val maxPage = ((allCs.size - 1) / 6).coerceAtLeast(0)
                        val curP = cutscenePage.coerceIn(0, maxPage)
                        allCs.drop(curP * 6).take(6).forEachIndexed { idx, cs ->
                            val col = idx % 2
                            val row = idx / 2
                            val bx = if (col == 0) lx else rx
                            val by = 165f + row * 58f
                            if (tx in bx..(bx + lw) && ty in by..(by + 50f)) {
                                activeOverlay = 0
                                playCutscene(cs.id)
                                return true
                            }
                        }
                        if (ty in 348f..400f && tx in lx..(lx + lw * 0.48f)) { cutscenePage = (curP - 1).coerceAtLeast(0); return true }
                        if (ty in 348f..400f && tx in (lx + lw * 0.52f)..(lx + lw)) { cutscenePage = (curP + 1).coerceAtMost(maxPage); return true }
                        if (ty in 348f..400f && tx in rx..(rx + lw)) {
                            moodFilter = when (moodFilter) {
                                null -> CutsceneMood.GOOD
                                CutsceneMood.GOOD -> CutsceneMood.SAD
                                CutsceneMood.SAD -> CutsceneMood.FIGHTING
                                CutsceneMood.FIGHTING -> CutsceneMood.FUNNY
                                CutsceneMood.FUNNY -> null
                            }
                            cutscenePage = 0
                            return true
                        }
                    }
                    return true
                }

                if (activeOverlay == 5) {
                    activeOverlay = 0
                    return true
                }

                if (timedActionTimer > 0f && !miniGameTapped && tx >= width * 0.45f) {
                    miniGameTapped = true
                    if (kotlin.math.abs(miniCursor - miniSweetCenter) <= miniSweetHalf) {
                        miniGamePerfect = true
                        timedActionTimer = (timedActionTimer - timedActionDuration * 0.42f).coerceAtLeast(0.05f)
                        soundEngine.playSfx("PERFECT_HIT")
                        activeVfx.add(VfxAnim(playerX, playerY - 22f, row = 1, useEnvSheet = true, size = 76f, duration = 0.28f))
                        floatingTexts.add(FloatingText(playerX, playerY - 56f, "PERFECT! +SPEED & BONUS!", Color.rgb(255, 225, 75), 1.5f))
                    } else {
                        soundEngine.playSfx("TOOL_SWING")
                        floatingTexts.add(FloatingText(playerX, playerY - 48f, "Swing!", Color.LTGRAY, 0.8f))
                    }
                    return true
                }
                when {
                    hypot(tx - atkBtnX, ty - atkBtnY) <= btnRadius + 22f -> performAttack()
                    hypot(tx - skBtnX[0], ty - skBtnY[0]) <= skRadius + 16f -> triggerSkillSlot(0)
                    hypot(tx - skBtnX[1], ty - skBtnY[1]) <= skRadius + 16f -> triggerSkillSlot(1)
                    hypot(tx - skBtnX[2], ty - skBtnY[2]) <= skRadius + 16f -> triggerSkillSlot(2)
                    hypot(tx - skBtnX[3], ty - skBtnY[3]) <= skRadius + 16f -> triggerSkillSlot(3)
                    hypot(tx - actBtnX, ty - actBtnY) <= btnRadius + 22f -> performInteract()
                    hypot(tx - eatBtnX, ty - eatBtnY) <= btnRadius + 22f -> performEatNextFood()
                    hypot(tx - dodgeBtnX, ty - dodgeBtnY) <= btnRadius + 18f -> performDodge()
                    hypot(tx - sprintBtnX, ty - sprintBtnY) <= btnRadius + 14f -> {
                        sprintToggled = !sprintToggled
                        soundEngine.playSfx("UI_CLICK")
                        floatingTexts.add(FloatingText(playerX, playerY - 46f, if (sprintToggled) "Sprint Lock: ON" else "Sprint: Auto", Color.rgb(140, 245, 180), 0.9f))
                    }
                    tx >= width * 0.48f -> {
                        // Tap-to-Lock enemy on screen
                        val maxCamX = (mapCols * tileSize - width).coerceAtLeast(0f)
                        val maxCamY = (mapRows * tileSize - height).coerceAtLeast(0f)
                        val camX = (playerX - width / 2f).coerceIn(0f, maxCamX)
                        val camY = (playerY - height / 2f).coerceIn(0f, maxCamY)
                        val wx = tx + camX
                        val wy = ty + camY
                        val tappedEnemy = synchronized(this) {
                            enemies.filter { hypot(it.x - wx, it.y - wy) <= 70f }
                                .minByOrNull { hypot(it.x - wx, it.y - wy) }
                        }
                        if (tappedEnemy != null) {
                            lockedTargetId = tappedEnemy.id
                            soundEngine.playSfx("UI_CLICK")
                            floatingTexts.add(FloatingText(tappedEnemy.x, tappedEnemy.y - 52f, "TARGET LOCKED", Color.rgb(255, 215, 75), 0.9f))
                        }
                    }
                    tx < width * 0.48f && joyPointerId == -1 -> {
                        joyPointerId = pointerId
                        joyCenterX = tx.coerceIn(95f, width * 0.42f)
                        joyCenterY = ty.coerceIn(height * 0.42f, height - 95f)
                        joyKnobX = joyCenterX
                        joyKnobY = joyCenterY
                        joyDx = 0f
                        joyDy = 0f
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (joyPointerId != -1 && activeOverlay == 0) {
                    val idx = event.findPointerIndex(joyPointerId)
                    if (idx != -1) {
                        updateJoystick(event.getX(idx), event.getY(idx))
                    } else {
                        joyPointerId = -1
                        joyCenterX = 165f
                        joyCenterY = height - 155f
                        joyKnobX = joyCenterX
                        joyKnobY = joyCenterY
                        joyDx = 0f
                        joyDy = 0f
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (activeOverlay == 9) isReelingHeld = false
                if (pointerId == joyPointerId || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    joyPointerId = -1
                    joyCenterX = 165f
                    joyCenterY = height - 155f
                    joyKnobX = joyCenterX
                    joyKnobY = joyCenterY
                    joyDx = 0f
                    joyDy = 0f
                }
            }
        }
        return true
    }

    private fun drawArticulatedSprite(
        canvas: Canvas,
        sheet: Bitmap,
        cellX: Int,
        cellY: Int,
        cx: Float,
        cy: Float,
        half: Float,
        facingX: Float,
        walkPhase: Float,
        strideIntensity: Float,
        leanDeg: Float,
        squashY: Float
    ) {
        val sinW = kotlin.math.sin(walkPhase)
        val cosW = kotlin.math.cos(walkPhase)
        val splitSrcY = 174
        val splitFrac = splitSrcY / 256f
        val splitLocalY = -half + (half * 2f) * splitFrac
        val torsoBob = if (strideIntensity > 0f) -kotlin.math.abs(sinW) * 3.4f * strideIntensity else 0f

        canvas.save()
        canvas.translate(cx, cy)
        if (facingX < 0f) canvas.scale(-1f, 1f)

        // Left Leg (back/left half of lower body)
        val liftL = maxOf(0f, sinW) * 7.2f * strideIntensity
        val swingL = cosW * 5.2f * strideIntensity
        val angL = sinW * 11f * strideIntensity
        canvas.save()
        canvas.translate(swingL, -liftL)
        canvas.rotate(angL, -half * 0.28f, splitLocalY)
        val srcLegL = Rect(cellX, cellY + splitSrcY, cellX + 128, cellY + 256)
        val dstLegL = RectF(-half, splitLocalY - 1.5f, 0f, half)
        canvas.drawBitmap(sheet, srcLegL, dstLegL, pixelPaint)
        canvas.restore()

        // Right Leg (front/right half of lower body)
        val liftR = maxOf(0f, -sinW) * 7.2f * strideIntensity
        val swingR = -cosW * 5.2f * strideIntensity
        val angR = -sinW * 11f * strideIntensity
        canvas.save()
        canvas.translate(swingR, -liftR)
        canvas.rotate(angR, half * 0.28f, splitLocalY)
        val srcLegR = Rect(cellX + 128, cellY + splitSrcY, cellX + 256, cellY + 256)
        val dstLegR = RectF(0f, splitLocalY - 1.5f, half, half)
        canvas.drawBitmap(sheet, srcLegR, dstLegR, pixelPaint)
        canvas.restore()

        // Upper Body (upright, natural stride bob & subtle velocity lean — never wobbles like a flat cutout)
        canvas.save()
        canvas.translate(0f, torsoBob)
        canvas.rotate(leanDeg, 0f, splitLocalY)
        canvas.scale(1f / squashY, squashY)
        val srcUpper = Rect(cellX, cellY, cellX + 256, cellY + splitSrcY + 4)
        val dstUpper = RectF(-half, -half, half, splitLocalY + 2f)
        canvas.drawBitmap(sheet, srcUpper, dstUpper, pixelPaint)
        canvas.restore()

        canvas.restore()
    }

    private fun updateJoystick(tx: Float, ty: Float) {
        val maxDist = 62f
        val deadZone = 4f
        val dx = tx - joyCenterX
        val dy = ty - joyCenterY
        val dist = hypot(dx, dy)
        if (dist < deadZone) {
            joyKnobX = tx
            joyKnobY = ty
            joyDx = 0f
            joyDy = 0f
        } else {
            val clamped = dist.coerceAtMost(maxDist)
            val ux = dx / dist
            val uy = dy / dist
            joyKnobX = joyCenterX + ux * clamped
            joyKnobY = joyCenterY + uy * clamped
            val rawMag = ((clamped - deadZone) / (maxDist - deadZone)).coerceIn(0f, 1f)
            val mag = kotlin.math.sqrt(rawMag) * 0.35f + rawMag * 0.65f
            joyDx = ux * mag
            joyDy = uy * mag
        }
    }
}
