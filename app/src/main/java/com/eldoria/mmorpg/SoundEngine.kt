package com.eldoria.mmorpg

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class WeatherMode {
    CLEAR, RAIN, THUNDERSTORM
}

enum class BiomeType {
    MEADOWS, FOREST, HIGHLANDS, CRYSTAL_CAVE, OBSIDIAN
}

class SoundEngine {
    @Volatile var isMuted = false
    @Volatile var isMenu = false
    @Volatile var isCharCreator = false
    @Volatile var inCutscene = false
    @Volatile var cutsceneMood = 0 // 0=Good, 1=Sad, 2=Fight, 3=Funny, 4=DemonLord
    @Volatile var musicEnabled = true
    @Volatile var sfxEnabled = true
    @Volatile var musicVolume = 0.8f
    @Volatile var sfxVolume = 0.85f
    @Volatile var currentWeather = WeatherMode.CLEAR
    @Volatile var currentBiome = BiomeType.MEADOWS
    @Volatile var isNight = false
    @Volatile var inCombat = false
    @Volatile var inBossFight = false
    @Volatile var activeBossId: String? = null
    @Volatile var bossPhase2 = false
    @Volatile var activeMonsterType = 0
    @Volatile var isFishing = false
    @Volatile var isTavern = false
    @Volatile var inTown = false
    @Volatile var inInterior = false
    @Volatile var isSleeping = false
    @Volatile private var running = false

    private var musicThread: Thread? = null
    private val sampleRate = 16000

    private val sfxLock = Any()
    private val sfxQueue = mutableListOf<String>()

    fun start() {
        if (running) return
        running = true
        musicThread = Thread {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            track.play()

            val chunk = ShortArray(2048)
            var sampleIdx = 0L

            // Calming exploration melodies per biome
            val meadowsDay = doubleArrayOf(261.63, 329.63, 392.00, 523.25, 493.88, 392.00, 329.63, 293.66)
            val townMelody = doubleArrayOf(261.63, 293.66, 329.63, 392.00, 440.00, 392.00, 329.63, 293.66)
            val menuMelody = doubleArrayOf(261.63, 329.63, 392.00, 493.88, 440.00, 392.00, 329.63, 293.66)
            val charCreatorMelody = doubleArrayOf(293.66, 369.99, 440.00, 587.33, 554.37, 440.00, 392.00, 329.63)
            val forestMelody = doubleArrayOf(293.66, 349.23, 440.00, 523.25, 440.00, 392.00, 349.23, 329.63)
            val highlandMelody = doubleArrayOf(196.00, 293.66, 392.00, 440.00, 392.00, 329.63, 293.66, 246.94)
            val crystalMelody = doubleArrayOf(523.25, 659.25, 739.99, 987.77, 783.99, 659.25, 587.33, 493.88)
            val obsidianMelody = doubleArrayOf(146.83, 174.61, 220.00, 207.65, 174.61, 164.81, 146.83, 130.81)
            val nightMelody = doubleArrayOf(220.00, 261.63, 329.63, 293.66, 220.00, 196.00, 246.94, 220.00)
            val rainMelody = doubleArrayOf(174.61, 220.00, 261.63, 349.23, 329.63, 261.63, 220.00, 196.00)
            val fishingMelody = doubleArrayOf(261.63, 293.66, 392.00, 440.00, 392.00, 329.63, 293.66, 261.63)
            val tavernMelody = doubleArrayOf(293.66, 349.23, 440.00, 523.25, 587.33, 523.25, 440.00, 392.00)
            val sleepMelody = doubleArrayOf(220.00, 261.63, 329.63, 261.63, 196.00, 220.00, 261.63, 196.00)
            val interiorMelody = doubleArrayOf(329.63, 392.00, 440.00, 392.00, 349.23, 329.63, 293.66, 329.63)
            val ruinsMelody = doubleArrayOf(220.00, 261.63, 311.13, 329.63, 293.66, 261.63, 246.94, 220.00)

            // Intense combat & unique per-boss melodies
            val combatMelody = doubleArrayOf(220.00, 261.63, 329.63, 440.00, 415.30, 329.63, 293.66, 261.63)
            val undeadCombatMelody = doubleArrayOf(196.00, 233.08, 293.66, 311.13, 293.66, 261.63, 233.08, 185.00)
            val bossMelody = doubleArrayOf(146.83, 220.00, 293.66, 349.23, 440.00, 349.23, 311.13, 220.00)
            val kingSlimeMelody = doubleArrayOf(261.63, 329.63, 392.00, 329.63, 440.00, 392.00, 349.23, 293.66)
            val mossclawMelody = doubleArrayOf(174.61, 207.65, 261.63, 293.66, 261.63, 233.08, 207.65, 174.61)
            val warchiefMelody = doubleArrayOf(164.81, 174.61, 220.00, 246.94, 261.63, 246.94, 220.00, 174.61)
            val crystalBossMelody = doubleArrayOf(392.00, 493.88, 587.33, 739.99, 659.25, 587.33, 493.88, 440.00)
            val ironjawMelody = doubleArrayOf(130.81, 196.00, 233.08, 261.63, 293.66, 261.63, 233.08, 196.00)
            val dreadLichMelody = doubleArrayOf(146.83, 174.61, 220.00, 277.18, 293.66, 277.18, 220.00, 164.81)
            val demonLordMelody = doubleArrayOf(110.00, 164.81, 220.00, 233.08, 220.00, 196.00, 164.81, 130.81)
            val demonLordPhase2Melody = doubleArrayOf(110.00, 220.00, 233.08, 329.63, 311.13, 293.66, 233.08, 164.81)
            val sadMelody = doubleArrayOf(220.00, 261.63, 246.94, 196.00, 174.61, 196.00, 220.00, 164.81)
            val goodMelody = doubleArrayOf(261.63, 329.63, 392.00, 523.25, 440.00, 392.00, 329.63, 261.63)
            val funnyMelody = doubleArrayOf(392.00, 440.00, 523.25, 440.00, 587.33, 523.25, 440.00, 392.00)

            var thunderEnv = 0.0
            var slashEnv = 0.0
            var hitEnv = 0.0
            var chimeEnv = 0.0
            var chimeFreq = 587.33
            var lpNoise = 0.0

            // Monster, Boss & Terrain Footstep envelopes
            var slimeEnv = 0.0
            var goblinEnv = 0.0
            var skeletonEnv = 0.0
            var wraithEnv = 0.0
            var bossRoarEnv = 0.0
            var stepEnv = 0.0
            var stepFreq = 180.0
            var stepNoiseAmt = 0.15
            var hurtEnv = 0.0
            var hurtBaseFreq = 260.0
            var hurtEndFreq = 160.0
            var hurtGrit = 0.08
            var projEnv = 0.0
            var projFreq = 520.0
            var mSkillEnv = 0.0
            var skAoeEnv = 0.0
            var skFuryEnv = 0.0
            var skDashEnv = 0.0
            var faintEnv = 0.0
            var animalEnv = 0.0
            var animalFreq = 220.0
            var animalGrit = 0.05
            var fishCastEnv = 0.0
            var fishReelEnv = 0.0
            var buildEnv = 0.0
            var butcherEnv = 0.0
            var showerEnv = 0.0
            var washEnv = 0.0
            var brewEnv = 0.0
        var failEnv = 0.0
        var perfectEnv = 0.0
        var swingEnv = 0.0
        var splashEnv = 0.0
            var sewEnv = 0.0
            var carryEnv = 0.0
            var torchEnv = 0.0
            var forgeEnv = 0.0
            var sawEnv = 0.0
            var eatEnv = 0.0
            var drinkEnv = 0.0
            var sitEnv = 0.0
            var coinEnv = 0.0
            var snoreEnv = 0.0

            while (running) {
                synchronized(sfxLock) {
                    while (sfxQueue.isNotEmpty()) {
                        when (sfxQueue.removeAt(0)) {
                            "SLASH" -> slashEnv = 1.0
                            "HIT" -> hitEnv = 1.0
                            "MAGIC" -> { chimeEnv = 1.0; chimeFreq = 659.25 }
                            "HEAL" -> { chimeEnv = 1.0; chimeFreq = 783.99 }
                            "LEVELUP" -> { chimeEnv = 1.3; chimeFreq = 1046.50 }
                            "UI_CLICK" -> { chimeEnv = 0.55; chimeFreq = 783.99 }
                            "CRAFT" -> { hitEnv = 0.8; chimeFreq = 880.0; chimeEnv = 0.6 }
                            "THUNDER" -> thunderEnv = 1.0
                            "MONSTER_SLIME" -> slimeEnv = 1.0
                            "MONSTER_GOBLIN" -> goblinEnv = 1.0
                            "MONSTER_SKELETON" -> skeletonEnv = 1.0
                            "MONSTER_WRAITH" -> wraithEnv = 1.0
                            "BOSS_ROAR" -> bossRoarEnv = 1.0
                            "BOSS_PHASE2" -> { bossRoarEnv = 1.35; thunderEnv = 0.9; chimeEnv = 1.1; chimeFreq = 880.0 }
                            "MONSTER_CHARGE" -> { mSkillEnv = 0.85; chimeEnv = 0.45; chimeFreq = 320.0 }
                            "ICE_SHATTER" -> { hitEnv = 1.1; chimeEnv = 0.85; chimeFreq = 1174.66 }
                            "VOID_BEAM" -> { wraithEnv = 1.15; projEnv = 1.0; projFreq = 960.0 }
                            "HELLFIRE_METEOR" -> { thunderEnv = 0.95; bossRoarEnv = 0.85; skAoeEnv = 1.0 }
                            "SLIME_BOUNCE" -> { slimeEnv = 1.25; stepEnv = 0.5; stepFreq = 140.0 }
                            "STEP_GRASS" -> { stepEnv = 0.6; stepFreq = 120.0; stepNoiseAmt = 0.22 }
                            "STEP_STONE" -> { stepEnv = 0.7; stepFreq = 320.0; stepNoiseAmt = 0.08 }
                            "STEP_CAVE" -> { stepEnv = 0.75; stepFreq = 460.0; stepNoiseAmt = 0.06 }
                            "STEP_WOOD" -> { stepEnv = 0.7; stepFreq = 190.0; stepNoiseAmt = 0.12 }
                            "PROJ_ARROW" -> { projEnv = 0.85; projFreq = 620.0 }
                            "PROJ_MAGIC" -> { projEnv = 0.95; projFreq = 860.0 }
                            "BOW_SHOOT" -> { projEnv = 0.95; projFreq = 540.0 }
                            "ARROW_HIT" -> { hitEnv = 0.85; stepEnv = 0.4; stepFreq = 260.0 }
                            "MAGIC_CAST" -> { projEnv = 1.05; projFreq = 920.0; chimeEnv = 0.7; chimeFreq = 740.0 }
                            "MAGIC_HIT" -> { chimeEnv = 0.95; chimeFreq = 880.0; hitEnv = 0.7 }
                            "HEAVY_HIT" -> { hitEnv = 1.25; slashEnv = 0.9 }
                            "ZONE_ENTER" -> { chimeEnv = 1.1; chimeFreq = 659.25; skFuryEnv = 0.6 }
                            "LOW_RESOURCE" -> { hurtEnv = 0.55; hurtBaseFreq = 180.0; hurtEndFreq = 130.0; hurtGrit = 0.04 }
                            "QUEST_COMPLETE" -> { chimeEnv = 1.3; chimeFreq = 987.77; coinEnv = 1.0 }
                            "MASTERY_UP" -> { chimeEnv = 1.4; chimeFreq = 1174.66; skFuryEnv = 0.7 }
                            "BOSS_DEFEAT" -> { chimeEnv = 1.6; chimeFreq = 1046.50; coinEnv = 1.3; skAoeEnv = 0.8 }
                            "CUTSCENE_NEXT" -> { chimeEnv = 0.45; chimeFreq = 720.0 }
                            "SECRET_EVENT" -> { chimeEnv = 1.5; chimeFreq = 1318.51; skFuryEnv = 0.85 }
                            "SPELL_BOOK" -> { projEnv = 1.25; projFreq = 1046.50; chimeEnv = 1.1; chimeFreq = 880.0; skAoeEnv = 0.8 }
                            "HERB_BREW" -> { brewEnv = 1.25; chimeEnv = 0.7; chimeFreq = 783.99 }
                            "CARAVAN_BELL" -> { coinEnv = 1.2; chimeEnv = 1.0; chimeFreq = 1174.66 }
                            "COMBO_FINISHER" -> { slashEnv = 1.35; hitEnv = 1.2; skAoeEnv = 0.85; chimeEnv = 0.55; chimeFreq = 587.33 }
                            "CRIT_HIT" -> { hitEnv = 1.25; chimeEnv = 1.3; chimeFreq = 1318.51; slashEnv = 0.7 }
                            "DODGE_DASH" -> { skDashEnv = 1.15; stepEnv = 0.6; stepFreq = 260.0; stepNoiseAmt = 0.16 }
                            "SHIELD_BLOCK" -> { forgeEnv = 1.15; hitEnv = 0.9; chimeEnv = 0.65; chimeFreq = 440.0 }
                            "ARROW_VOLLEY" -> { projEnv = 1.2; projFreq = 720.0; skDashEnv = 0.75; slashEnv = 0.5 }
                            "CROSSBOW_FIRE" -> { projEnv = 1.15; projFreq = 480.0; hitEnv = 0.75 }
                            "CLAW_REND" -> { slashEnv = 1.3; animalEnv = 0.9; animalFreq = 360.0; animalGrit = 0.22 }
                            "MONSTER_BASIC_HIT" -> { hitEnv = 0.95; mSkillEnv = 0.55 }
                            "BLEED_TICK" -> { hitEnv = 0.45; stepEnv = 0.35; stepFreq = 190.0; stepNoiseAmt = 0.14 }
                            "STUN_HIT" -> { hitEnv = 1.1; chimeEnv = 0.9; chimeFreq = 987.77; thunderEnv = 0.45 }
                            "DOOR_OPEN" -> { stepEnv = 0.9; stepFreq = 165.0; stepNoiseAmt = 0.14; chimeEnv = 0.4; chimeFreq = 523.25 }
                            "AXE_CHOP" -> { sawEnv = 0.85; hitEnv = 0.95; stepEnv = 0.5; stepFreq = 135.0; stepNoiseAmt = 0.12 }
                            "TREE_FALL" -> { sawEnv = 0.6; thunderEnv = 0.65; stepEnv = 1.1; stepFreq = 92.0; stepNoiseAmt = 0.28 }
                            "PICKAXE_HIT" -> { forgeEnv = 1.05; hitEnv = 0.85; chimeEnv = 0.45; chimeFreq = 1120.0 }
                            "ROCK_SHATTER" -> { hitEnv = 1.2; thunderEnv = 0.55; stepEnv = 0.8; stepFreq = 115.0; stepNoiseAmt = 0.30 }
                            "MONSTER_SKILL" -> { mSkillEnv = 1.0 }
                            "SKILL_AOE" -> { skAoeEnv = 1.0; slashEnv = 0.8 }
                            "SKILL_BOLT" -> { projEnv = 1.1; projFreq = 980.0; chimeEnv = 0.6; chimeFreq = 880.0 }
                            "SKILL_HEAL" -> { chimeEnv = 1.2; chimeFreq = 783.99 }
                            "SKILL_FURY" -> { skFuryEnv = 1.1 }
                            "SKILL_DASH" -> { skDashEnv = 1.0; slashEnv = 0.7 }
                            "SKILL_SWORD" -> { slashEnv = 1.25; skAoeEnv = 0.7 }
                            "SKILL_ARROW" -> { projEnv = 1.1; projFreq = 760.0; skDashEnv = 0.6 }
                            "SKILL_METEOR" -> { thunderEnv = 0.85; skAoeEnv = 1.2; chimeEnv = 0.8; chimeFreq = 660.0 }
                            "SKILL_BEAST" -> { animalEnv = 1.1; animalFreq = 310.0; animalGrit = 0.20; slashEnv = 0.9 }
                            "SKILL_RUNE" -> { forgeEnv = 1.1; skAoeEnv = 0.9; chimeEnv = 0.85; chimeFreq = 523.25 }
                            "SKILL_UNLOCK" -> { chimeEnv = 1.2; chimeFreq = 880.0; coinEnv = 0.7 }
                            "CLASS_UNLOCK" -> { chimeEnv = 1.5; chimeFreq = 1046.50; coinEnv = 1.1; skFuryEnv = 0.9 }
                            "FARM_HOE" -> { hitEnv = 0.65; stepEnv = 0.7; stepFreq = 150.0; stepNoiseAmt = 0.2 }
                            "WATER_CAN" -> { showerEnv = 0.55; chimeEnv = 0.35; chimeFreq = 620.0 }
                            "HARVEST_POP" -> { chimeEnv = 0.9; chimeFreq = 880.0; coinEnv = 0.5 }
                            "TV_TUNE" -> { chimeEnv = 0.65; chimeFreq = 540.0 }
                            "SHIP_GOLD" -> { coinEnv = 1.3; chimeEnv = 0.85; chimeFreq = 987.77 }
                            "FAINT" -> { faintEnv = 1.0 }
                            "STARVE_DEATH" -> { thunderEnv = 0.8; faintEnv = 1.1 }
                            "ANIMAL_RABBIT" -> { animalEnv = 0.9; animalFreq = 860.0; animalGrit = 0.02 }
                            "ANIMAL_DEER" -> { animalEnv = 1.0; animalFreq = 420.0; animalGrit = 0.04 }
                            "ANIMAL_COW" -> { animalEnv = 1.2; animalFreq = 118.0; animalGrit = 0.08 }
                            "ANIMAL_BOAR" -> { animalEnv = 1.1; animalFreq = 165.0; animalGrit = 0.18 }
                            "FISH_CAST" -> { fishCastEnv = 1.0 }
                            "FISH_REEL" -> { fishReelEnv = 0.7 }
                            "BUILD_HOUSE" -> { buildEnv = 1.0; chimeEnv = 0.9; chimeFreq = 523.25 }
                            "BUTCHER" -> { butcherEnv = 1.0 }
                            "SHOWER" -> { showerEnv = 1.2 }
                            "WASH_CLOTHES" -> { washEnv = 1.0 }
                            "POTION_BREW" -> { brewEnv = 1.0 }
                            "CRAFT_FAIL" -> { failEnv = 1.0 }
                            "PERFECT_HIT" -> { perfectEnv = 1.0; chimeEnv = 1.0; chimeFreq = 1174.66 }
                            "TOOL_SWING" -> { swingEnv = 1.0 }
                            "FISH_SPLASH" -> { splashEnv = 1.0; showerEnv = 0.7 }
                            "SEW_CLOTH" -> { sewEnv = 1.0 }
                            "CARRY_HEAVY" -> { carryEnv = 1.0 }
                            "TORCH_LIGHT" -> { torchEnv = 1.0 }
                            "FORGE_HAMMER" -> { forgeEnv = 1.0 }
                            "WOOD_SAW" -> { sawEnv = 1.0 }
                            "EAT_FOOD" -> { eatEnv = 1.0 }
                            "DRINK_ALE" -> { drinkEnv = 1.0 }
                            "SIT_CHAIR" -> { sitEnv = 1.0 }
                            "COIN_REGISTER" -> { coinEnv = 1.0 }
                            "SNORE_ZZZ" -> { snoreEnv = 1.0 }

                    // Terraria-style Race & Gender Hurt Voices
                            "HURT_HUMAN_M" -> { hurtEnv = 1.0; hurtBaseFreq = 240.0; hurtEndFreq = 150.0; hurtGrit = 0.10 }
                            "HURT_HUMAN_F" -> { hurtEnv = 1.0; hurtBaseFreq = 440.0; hurtEndFreq = 310.0; hurtGrit = 0.04 }
                            "HURT_ELF_M" -> { hurtEnv = 1.0; hurtBaseFreq = 320.0; hurtEndFreq = 220.0; hurtGrit = 0.04 }
                            "HURT_ELF_F" -> { hurtEnv = 1.0; hurtBaseFreq = 520.0; hurtEndFreq = 380.0; hurtGrit = 0.02 }
                            "HURT_ORC_M" -> { hurtEnv = 1.2; hurtBaseFreq = 125.0; hurtEndFreq = 72.0; hurtGrit = 0.24 }
                            "HURT_ORC_F" -> { hurtEnv = 1.1; hurtBaseFreq = 195.0; hurtEndFreq = 120.0; hurtGrit = 0.18 }
                            "HURT_BEAST_M" -> { hurtEnv = 1.0; hurtBaseFreq = 280.0; hurtEndFreq = 420.0; hurtGrit = 0.16 }
                            "HURT_BEAST_F" -> { hurtEnv = 1.0; hurtBaseFreq = 410.0; hurtEndFreq = 560.0; hurtGrit = 0.12 }
                            "HURT_DWARF_M" -> { hurtEnv = 1.1; hurtBaseFreq = 155.0; hurtEndFreq = 98.0; hurtGrit = 0.15 }
                            "HURT_DWARF_F" -> { hurtEnv = 1.0; hurtBaseFreq = 290.0; hurtEndFreq = 200.0; hurtGrit = 0.10 }
                        }
                    }
                }

                for (i in chunk.indices) {
                    if (isMuted) {
                        chunk[i] = 0
                        sampleIdx++
                        continue
                    }

                    val t = sampleIdx.toDouble() / sampleRate
                    val tempo = when {
                        isMenu -> 1.15
                        isCharCreator -> 1.55
                        inCutscene && cutsceneMood == 1 -> 1.25
                        inCutscene && cutsceneMood == 3 -> 3.6
                        inCutscene && cutsceneMood == 4 -> 4.2
                        inCutscene -> 1.8
                        inBossFight && activeBossId == "boss_demon_lord" && bossPhase2 -> 5.8
                        inBossFight && activeBossId == "boss_demon_lord" -> 5.2
                        inBossFight && activeBossId == "boss_goblins" -> 4.9
                        inBossFight && activeBossId == "boss_30" -> 4.5
                        inBossFight && activeBossId == "boss_frost" -> 4.4
                        inBossFight && activeBossId == "boss_20" -> 4.3
                        inBossFight && activeBossId == "boss_meadows" -> 4.1
                        inBossFight && activeBossId == "boss_10" -> 3.8
                        inBossFight -> 4.6
                        inCombat && activeMonsterType in 2..3 -> 3.9
                        inCombat -> 3.7
                        currentWeather != WeatherMode.CLEAR -> 1.7
                        isNight -> 1.8
                        else -> 2.1
                    }
                    val step = ((t * tempo).toInt()) % 8
                    val notePos = (t * tempo) - (t * tempo).toInt()
                    val decayRate = when {
                        isMenu -> 1.6
                        inBossFight -> 4.8
                        inCombat -> 4.2
                        currentWeather != WeatherMode.CLEAR -> 2.3
                        else -> 3.4
                    }
                    val attackEnv = if (isMenu && notePos < 0.08) (notePos / 0.08) else 1.0
                    val noteEnv = exp(-notePos * decayRate) * attackEnv

                    val melody = when {
                        isMenu -> menuMelody
                        isCharCreator -> charCreatorMelody
                        inCutscene && cutsceneMood == 4 -> demonLordMelody
                        inCutscene && cutsceneMood == 1 -> sadMelody
                        inCutscene && cutsceneMood == 2 -> combatMelody
                        inCutscene && cutsceneMood == 3 -> funnyMelody
                        inCutscene -> goodMelody
                        inBossFight && activeBossId == "boss_demon_lord" && bossPhase2 -> demonLordPhase2Melody
                        inBossFight && activeBossId == "boss_demon_lord" -> demonLordMelody
                        inBossFight && activeBossId == "boss_30" -> dreadLichMelody
                        inBossFight && activeBossId == "boss_frost" -> ironjawMelody
                        inBossFight && activeBossId == "boss_20" -> crystalBossMelody
                        inBossFight && activeBossId == "boss_goblins" -> warchiefMelody
                        inBossFight && activeBossId == "boss_10" -> mossclawMelody
                        inBossFight && activeBossId == "boss_meadows" -> kingSlimeMelody
                        inBossFight -> bossMelody
                        inCombat && activeMonsterType in 2..3 -> undeadCombatMelody
                        inCombat -> combatMelody
                        isSleeping -> sleepMelody
                        isTavern -> tavernMelody
                        inInterior -> interiorMelody
                        isFishing -> fishingMelody
                        inTown -> townMelody
                        currentWeather != WeatherMode.CLEAR -> rainMelody
                        isNight -> nightMelody
                        currentBiome == BiomeType.FOREST -> forestMelody
                        currentBiome == BiomeType.HIGHLANDS -> highlandMelody
                        currentBiome == BiomeType.CRYSTAL_CAVE -> crystalMelody
                        currentBiome == BiomeType.OBSIDIAN -> obsidianMelody
                        else -> meadowsDay
                    }
                    val freq = melody[step]

                    val mVol = if (musicEnabled) musicVolume.toDouble() else 0.0
                    var sig = if (mVol <= 0.001) {
                        0.0
                    } else if (isMenu) {
                        // Relaxing ambient main menu harp + warm pad
                        val pad = sin(2.0 * PI * 130.81 * t) * 0.06 + sin(2.0 * PI * 196.00 * t) * 0.04
                        val harp = (sin(2.0 * PI * freq * t) * 0.12 + sin(2.0 * PI * (freq * 2.0) * t) * 0.03) * noteEnv
                        (pad + harp) * mVol
                    } else if (isCharCreator) {
                        // Heroic mystical Character Creation destiny theme
                        val bass = sin(2.0 * PI * (freq * 0.5) * t) * 0.09
                        val lead = (sin(2.0 * PI * freq * t) * 0.12 + sin(2.0 * PI * (freq * 1.5) * t) * 0.04) * noteEnv
                        (bass + lead) * mVol
                    } else if (inBossFight) {
                        // Unique per-boss multi-voice synth texture
                        val subFreq = if (activeBossId == "boss_demon_lord") freq * 0.25 else freq * 0.5
                        val bass = sin(2.0 * PI * subFreq * t) * (if (activeBossId == "boss_demon_lord") 0.20 else 0.16)
                        val harmonic = when (activeBossId) {
                            "boss_30" -> sin(6.0 * PI * freq * t) * 0.25 + sin(4.0 * PI * freq * t) * 0.35 // Gothic organ
                            "boss_20" -> sin(3.0 * PI * freq * t) * 0.45 // Shimmering crystal bell
                            "boss_meadows" -> sin(2.0 * PI * (freq * 1.5) * t) * 0.25 // Royal bounce
                            "boss_demon_lord" -> sin(4.0 * PI * freq * t) * 0.45 + sin(6.0 * PI * freq * t) * 0.20 // Inferno brass
                            else -> sin(4.0 * PI * freq * t) * 0.35
                        }
                        val lead = (sin(2.0 * PI * freq * t) + harmonic) * 0.12
                        val drumFreq = if (activeBossId == "boss_goblins") 95.0 else if (activeBossId == "boss_demon_lord") 58.0 else 72.0
                        val beat = if (notePos < 0.13) sin(2.0 * PI * drumFreq * t) * 0.16 * (1.0 - notePos / 0.13) else 0.0
                        val doubleKick = if (activeBossId == "boss_demon_lord" && bossPhase2 && notePos in 0.48..0.60) sin(2.0 * PI * 62.0 * t) * 0.14 else 0.0
                        ((bass + lead) * noteEnv + beat + doubleKick) * mVol
                    } else if (inCombat) {
                        // Intense driving MMORPG combat pulse with octave bass, syncopated kick & crisp snare
                        val bass = sin(2.0 * PI * (freq * 0.5) * t) * 0.16
                        val lead = (sin(2.0 * PI * freq * t) + 0.38 * sin(4.0 * PI * freq * t)) * 0.12
                        val beat = if (notePos < 0.12) sin(2.0 * PI * 72.0 * t) * 0.15 * (1.0 - notePos / 0.12) else 0.0
                        val offBeat = if (notePos in 0.48..0.56) (Random.nextDouble() * 2.0 - 1.0) * 0.06 else 0.0
                        ((bass + lead) * noteEnv + beat + offBeat) * mVol
                    } else if (currentBiome == BiomeType.CRYSTAL_CAVE) {
                        // Ethereal shimmering crystal chimes
                        ((sin(2.0 * PI * freq * t) * 0.11 + sin(2.0 * PI * (freq * 1.5) * t) * 0.06) * noteEnv) * mVol
                    } else {
                        // Calming warm exploration tone
                        ((sin(2.0 * PI * freq * t) * 0.13 + sin(2.0 * PI * (freq * 0.5) * t) * 0.07) * noteEnv) * mVol
                    }

                    // Smooth filtered rain patter when raining or storming
                    if (currentWeather == WeatherMode.RAIN || currentWeather == WeatherMode.THUNDERSTORM) {
                        val white = (Random.nextDouble() * 2.0 - 1.0)
                        lpNoise = lpNoise * 0.88 + white * 0.12
                        val rainVol = if (currentWeather == WeatherMode.THUNDERSTORM) 0.15 else 0.09
                        sig += lpNoise * rainVol
                    }

                    if (thunderEnv > 0.001) {
                        val rumble = sin(2.0 * PI * 52.0 * t) * 0.35 + (Random.nextDouble() * 2.0 - 1.0) * 0.25
                        sig += rumble * thunderEnv
                        thunderEnv *= 0.99965
                    }

                    if (slashEnv > 0.001) {
                        val swoosh = (Random.nextDouble() * 2.0 - 1.0) * 0.24 + sin(2.0 * PI * (300.0 + slashEnv * 400.0) * t) * 0.14
                        sig += swoosh * slashEnv
                        slashEnv *= 0.9982
                    }

                    if (hitEnv > 0.001) {
                        sig += sin(2.0 * PI * 110.0 * t) * 0.30 * hitEnv
                        hitEnv *= 0.9975
                    }

                    if (chimeEnv > 0.001) {
                        sig += sin(2.0 * PI * chimeFreq * t) * 0.21 * chimeEnv
                        chimeEnv *= 0.9988
                    }

                    // Monster & Boss unique sounds
                    if (slimeEnv > 0.001) {
                        val sqFreq = 180.0 + (1.0 - slimeEnv) * 320.0
                        sig += sin(2.0 * PI * sqFreq * t) * 0.26 * slimeEnv
                        slimeEnv *= 0.9978
                    }
                    if (goblinEnv > 0.001) {
                        val gFreq = 520.0 + sin(2.0 * PI * 28.0 * t) * 180.0
                        sig += (sin(2.0 * PI * gFreq * t) * 0.20 + (Random.nextDouble() * 2.0 - 1.0) * 0.08) * goblinEnv
                        goblinEnv *= 0.9980
                    }
                    if (skeletonEnv > 0.001) {
                        val clack = sin(2.0 * PI * 940.0 * t) * 0.16 + (Random.nextDouble() * 2.0 - 1.0) * 0.18
                        sig += clack * skeletonEnv
                        skeletonEnv *= 0.9968
                    }
                    if (wraithEnv > 0.001) {
                        val wFreq = 660.0 - (1.0 - wraithEnv) * 220.0 + sin(2.0 * PI * 12.0 * t) * 45.0
                        sig += (sin(2.0 * PI * wFreq * t) + sin(2.0 * PI * wFreq * 1.5 * t) * 0.4) * 0.16 * wraithEnv
                        wraithEnv *= 0.9988
                    }
                    if (bossRoarEnv > 0.001) {
                        val bFreq = 68.0 - (1.0 - bossRoarEnv) * 24.0
                        val roar = sin(2.0 * PI * bFreq * t) * 0.38 + sin(2.0 * PI * (bFreq * 2.1) * t) * 0.18 + (Random.nextDouble() * 2.0 - 1.0) * 0.16
                        sig += roar * bossRoarEnv
                        bossRoarEnv *= 0.9992
                    }

                    // Terrain footstep SFX
                    if (stepEnv > 0.001) {
                        val stepWave = sin(2.0 * PI * stepFreq * t) * 0.12 + (Random.nextDouble() * 2.0 - 1.0) * stepNoiseAmt
                        sig += stepWave * stepEnv
                        stepEnv *= 0.9945
                    }

                    if (skAoeEnv > 0.001) {
                        val aFreq = 160.0 + skAoeEnv * 220.0
                        sig += (sin(2.0 * PI * aFreq * t) * 0.24 + (Random.nextDouble() * 2.0 - 1.0) * 0.14) * skAoeEnv
                        skAoeEnv *= 0.9984
                    }
                    if (skFuryEnv > 0.001) {
                        val fFreq = 110.0 + (1.0 - skFuryEnv) * 85.0
                        sig += (sin(2.0 * PI * fFreq * t) * 0.26 + sin(2.0 * PI * (fFreq * 1.5) * t) * 0.14) * skFuryEnv
                        skFuryEnv *= 0.9988
                    }
                    if (skDashEnv > 0.001) {
                        val dFreq = 420.0 + skDashEnv * 480.0
                        sig += ((Random.nextDouble() * 2.0 - 1.0) * 0.20 + sin(2.0 * PI * dFreq * t) * 0.15) * skDashEnv
                        skDashEnv *= 0.9978
                    }
                    if (faintEnv > 0.001) {
                        val fnFreq = 180.0 + faintEnv * 280.0
                        sig += sin(2.0 * PI * fnFreq * t) * 0.24 * faintEnv
                        faintEnv *= 0.9990
                    }

                    if (animalEnv > 0.001) {
                        val aF = animalFreq * (0.85 + 0.25 * animalEnv)
                        sig += (sin(2.0 * PI * aF * t) * 0.24 + sin(2.0 * PI * (aF * 1.5) * t) * 0.10 + (Random.nextDouble() * 2.0 - 1.0) * animalGrit) * animalEnv
                        animalEnv *= 0.9985
                    }
                    if (fishCastEnv > 0.001) {
                        val splash = (Random.nextDouble() * 2.0 - 1.0) * 0.22 + sin(2.0 * PI * (240.0 + fishCastEnv * 360.0) * t) * 0.15
                        sig += splash * fishCastEnv
                        fishCastEnv *= 0.9978
                    }
                    if (fishReelEnv > 0.001) {
                        sig += sin(2.0 * PI * 760.0 * t) * 0.12 * fishReelEnv
                        fishReelEnv *= 0.9935
                    }
                    if (buildEnv > 0.001) {
                        val hammer = sin(2.0 * PI * (135.0 + buildEnv * 60.0) * t) * 0.28 + (Random.nextDouble() * 2.0 - 1.0) * 0.14
                        sig += hammer * buildEnv
                        buildEnv *= 0.9982
                    }
                    if (butcherEnv > 0.001) {
                        val chop = (Random.nextDouble() * 2.0 - 1.0) * 0.25 + sin(2.0 * PI * (180.0 + butcherEnv * 220.0) * t) * 0.22
                        sig += chop * butcherEnv
                        butcherEnv *= 0.9972
                    }
                    if (showerEnv > 0.001) {
                        val spray = (Random.nextDouble() * 2.0 - 1.0) * 0.22
                        lpNoise = lpNoise * 0.72 + spray * 0.28
                        sig += (lpNoise + sin(2.0 * PI * 520.0 * t) * 0.05) * showerEnv
                        showerEnv *= 0.9991
                    }
                    if (washEnv > 0.001) {
                        val bubble = sin(2.0 * PI * (340.0 + sin(2.0 * PI * 14.0 * t) * 140.0) * t) * 0.18 + (Random.nextDouble() * 2.0 - 1.0) * 0.14
                        sig += bubble * washEnv
                        washEnv *= 0.9984
                    }
                    if (perfectEnv > 0.001) {
                        sig += (sin(2.0 * PI * 1046.5 * t) * 0.5 + sin(2.0 * PI * 1567.98 * t) * 0.5) * 0.24 * perfectEnv
                        perfectEnv *= 0.9978
                    }
                    if (swingEnv > 0.001) {
                        val swFreq = 140.0 + 260.0 * swingEnv
                        sig += (sin(2.0 * PI * swFreq * t) * 0.4 + (Math.random() * 2.0 - 1.0) * 0.6) * 0.16 * swingEnv
                        swingEnv *= 0.9955
                    }
                    if (splashEnv > 0.001) {
                        sig += ((Math.random() * 2.0 - 1.0) * 0.75 + sin(2.0 * PI * 420.0 * t) * 0.25) * 0.22 * splashEnv
                        splashEnv *= 0.9965
                    }
                    if (failEnv > 0.001) {
                        val fFreq = 190.0 * (0.45 + 0.55 * failEnv)
                        sig += (sin(2.0 * PI * fFreq * t) + (Math.random() * 2.0 - 1.0) * 0.35) * 0.24 * failEnv
                        failEnv *= 0.9972
                    }
                    if (brewEnv > 0.001) {
                        val clink = sin(2.0 * PI * (880.0 + sin(2.0 * PI * 18.0 * t) * 180.0) * t) * 0.20
                        sig += clink * brewEnv
                        brewEnv *= 0.9985
                    }
                    if (sewEnv > 0.001) {
                        val click = sin(2.0 * PI * 640.0 * t) * 0.14 + (Random.nextDouble() * 2.0 - 1.0) * 0.08
                        sig += click * sewEnv
                        sewEnv *= 0.9955
                    }
                    if (carryEnv > 0.001) {
                        val thud = sin(2.0 * PI * (95.0 + carryEnv * 45.0) * t) * 0.26
                        sig += thud * carryEnv
                        carryEnv *= 0.9975
                    }
                    if (torchEnv > 0.001) {
                        val crackle = (Random.nextDouble() * 2.0 - 1.0) * 0.20 + sin(2.0 * PI * 480.0 * t) * 0.10
                        sig += crackle * torchEnv
                        torchEnv *= 0.9980
                    }
                    if (forgeEnv > 0.001) {
                        val clang = (sin(2.0 * PI * 1120.0 * t) * 0.22 + sin(2.0 * PI * 1680.0 * t) * 0.14)
                        sig += clang * forgeEnv
                        forgeEnv *= 0.9986
                    }
                    if (sawEnv > 0.001) {
                        val rasp = sin(2.0 * PI * (240.0 + sin(2.0 * PI * 16.0 * t) * 60.0) * t) * 0.15 + (Random.nextDouble() * 2.0 - 1.0) * 0.12
                        sig += rasp * sawEnv
                        sawEnv *= 0.9982
                    }
                    if (eatEnv > 0.001) {
                        val crunch = (Random.nextDouble() * 2.0 - 1.0) * 0.24 * (if ((t * 12).toInt() % 2 == 0) 1.0 else 0.3)
                        sig += crunch * eatEnv
                        eatEnv *= 0.9978
                    }
                    if (drinkEnv > 0.001) {
                        val gulp = sin(2.0 * PI * (280.0 + (1.0 - drinkEnv) * 260.0) * t) * 0.20 + (Random.nextDouble() * 2.0 - 1.0) * 0.08
                        sig += gulp * drinkEnv
                        drinkEnv *= 0.9982
                    }
                    if (sitEnv > 0.001) {
                        val creak = sin(2.0 * PI * 145.0 * t) * 0.20
                        sig += creak * sitEnv
                        sitEnv *= 0.9955
                    }
                    if (coinEnv > 0.001) {
                        val clink = sin(2.0 * PI * 1320.0 * t) * 0.22 + sin(2.0 * PI * 1980.0 * t) * 0.14
                        sig += clink * coinEnv
                        coinEnv *= 0.9986
                    }
                    if (snoreEnv > 0.001) {
                        val zzz = sin(2.0 * PI * 330.0 * t) * 0.14
                        sig += zzz * snoreEnv
                        snoreEnv *= 0.9990
                    }

                    // Terraria-style Race & Gender Hurt Voice
                    if (hurtEnv > 0.001) {
                        val hFreq = hurtEndFreq + (hurtBaseFreq - hurtEndFreq) * hurtEnv
                        val voice = sin(2.0 * PI * hFreq * t) * 0.28 + sin(2.0 * PI * (hFreq * 1.5) * t) * 0.12 + (Random.nextDouble() * 2.0 - 1.0) * hurtGrit
                        sig += voice * hurtEnv
                        hurtEnv *= 0.9974
                    }
                    if (projEnv > 0.001) {
                        val pFreq = projFreq * (0.6 + 0.5 * projEnv)
                        sig += sin(2.0 * PI * pFreq * t) * 0.18 * projEnv
                        projEnv *= 0.9965
                    }
                    if (mSkillEnv > 0.001) {
                        val msFreq = 340.0 + sin(2.0 * PI * 18.0 * t) * 140.0
                        sig += sin(2.0 * PI * msFreq * t) * 0.22 * mSkillEnv
                        mSkillEnv *= 0.9980
                    }

                    val clamped = (sig * 32767.0).toInt().coerceIn(-32767, 32767)
                    chunk[i] = clamped.toShort()
                    sampleIdx++
                }

                track.write(chunk, 0, chunk.size)
            }

            try {
                track.stop()
                track.release()
            } catch (_: Exception) {}
        }.also { it.start() }
    }

    fun playSfx(name: String) {
        if (isMuted || !sfxEnabled || sfxVolume <= 0.01f) return
        synchronized(sfxLock) {
            if (sfxQueue.size < 10) sfxQueue.add(name)
        }
    }

    fun stop() {
        running = false
        try {
            musicThread?.join(300)
        } catch (_: InterruptedException) {}
    }
}
