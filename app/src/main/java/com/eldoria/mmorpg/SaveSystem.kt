package com.eldoria.mmorpg

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SaveSlotSummary(
    val race: Race,
    val slotIndex: Int,
    val heroName: String,
    val classPath: ClassPath,
    val gender: Gender,
    val blessingName: String,
    val curseName: String,
    val level: Int,
    val gold: Int,
    val zoneTitle: String,
    val savedAtMillis: Long
)

data class FullSaveData(
    val profile: CharacterProfile,
    val slotIndex: Int,
    val level: Int,
    val xp: Int,
    val gold: Int,
    val hp: Int,
    val mana: Int,
    val energy: Int,
    val arrows: Int,
    val zoneIdName: String,
    val playerX: Float,
    val playerY: Float,
    val weaponId: String,
    val armorId: String,
    val storyChapter: Int,
    val storyKills: Int,
    val unlockedSkillIds: List<String>,
    val completedQuests: List<String>,
    val savedAtMillis: Long = System.currentTimeMillis()
)

object SaveSystem {
    private const val PREFS_NAME = "eldoria_saves_v1"
    const val SLOTS_PER_RACE = 5

    private fun slotKey(race: Race, slotIndex: Int): String = "save_${race.name}_$slotIndex"

    fun listSavesForRace(context: Context, race: Race): List<SaveSlotSummary?> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return (0 until SLOTS_PER_RACE).map { idx ->
            val raw = prefs.getString(slotKey(race, idx), null) ?: return@map null
            runCatching {
                val obj = JSONObject(raw)
                val zoneName = obj.optString("zoneIdName", WorldZoneId.townForRace(race).name)
                val zoneTitle = runCatching { WorldZoneId.valueOf(zoneName).title }.getOrDefault("Eldoria")
                SaveSlotSummary(
                    race = race,
                    slotIndex = idx,
                    heroName = obj.optString("heroName", "Alden"),
                    classPath = ClassCatalog.allPaths.firstOrNull { it.id == obj.optString("classPath", "") } ?: ClassCatalog.pathsFor(race).first(),
                    gender = Gender.valueOf(obj.optString("gender", Gender.MALE.name)),
                    blessingName = obj.optString("blessingName", "Hero's Grit"),
                    curseName = obj.optString("curseName", "Minor Fatigue"),
                    level = obj.optInt("level", 1),
                    gold = obj.optInt("gold", 50),
                    zoneTitle = zoneTitle,
                    savedAtMillis = obj.optLong("savedAtMillis", 0L)
                )
            }.getOrNull()
        }
    }

    fun findNextSlotForRace(context: Context, race: Race): Int {
        val existing = listSavesForRace(context, race)
        val emptyIdx = existing.indexOfFirst { it == null }
        if (emptyIdx >= 0) return emptyIdx
        return existing.filterNotNull().minByOrNull { it.savedAtMillis }?.slotIndex ?: 0
    }

    fun saveGame(context: Context, data: FullSaveData) {
        val obj = JSONObject().apply {
            put("heroName", data.profile.name)
            put("race", data.profile.race.name)
            put("classPath", data.profile.classPath.id)
            put("gender", data.profile.gender.name)
            put("blessingName", data.profile.blessing.name)
            put("curseName", data.profile.curse.name)
            put("slotIndex", data.slotIndex)
            put("level", data.level)
            put("xp", data.xp)
            put("gold", data.gold)
            put("hp", data.hp)
            put("mana", data.mana)
            put("energy", data.energy)
            put("arrows", data.arrows)
            put("zoneIdName", data.zoneIdName)
            put("playerX", data.playerX.toDouble())
            put("playerY", data.playerY.toDouble())
            put("weaponId", data.weaponId)
            put("armorId", data.armorId)
            put("storyChapter", data.storyChapter)
            put("storyKills", data.storyKills)
            put("unlockedSkillIds", JSONArray(data.unlockedSkillIds))
            put("completedQuests", JSONArray(data.completedQuests))
            put("savedAtMillis", System.currentTimeMillis())
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(slotKey(data.profile.race, data.slotIndex), obj.toString())
            .apply()
    }

    fun loadGame(context: Context, race: Race, slotIndex: Int): FullSaveData? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(slotKey(race, slotIndex), null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val classPath = ClassCatalog.allPaths.firstOrNull { it.id == obj.optString("classPath", "") } ?: ClassCatalog.pathsFor(race).first()
            val gender = Gender.valueOf(obj.optString("gender", Gender.MALE.name))
            val blessingName = obj.optString("blessingName", "")
            val curseName = obj.optString("curseName", "")
            val (fallbackBlessing, fallbackCurse) = BlessingPool.rollOneBlessingAndCurse()
            val blessing = BlessingPool.findBlessing(blessingName) ?: fallbackBlessing
            val curse = BlessingPool.findCurse(curseName) ?: fallbackCurse
            val profile = CharacterProfile(
                name = obj.optString("heroName", "Alden"),
                race = race,
                classPath = classPath,
                blessing = blessing,
                curse = curse,
                gender = gender
            )
            val skills = mutableListOf<String>()
            obj.optJSONArray("unlockedSkillIds")?.let { arr ->
                for (i in 0 until arr.length()) skills.add(arr.optString(i))
            }
            val quests = mutableListOf<String>()
            obj.optJSONArray("completedQuests")?.let { arr ->
                for (i in 0 until arr.length()) quests.add(arr.optString(i))
            }
            FullSaveData(
                profile = profile,
                slotIndex = slotIndex,
                level = obj.optInt("level", 1),
                xp = obj.optInt("xp", 0),
                gold = obj.optInt("gold", 50),
                hp = obj.optInt("hp", 120),
                mana = obj.optInt("mana", 60),
                energy = obj.optInt("energy", 100),
                arrows = obj.optInt("arrows", 35),
                zoneIdName = obj.optString("zoneIdName", WorldZoneId.townForRace(race).name),
                playerX = obj.optDouble("playerX", 0.0).toFloat(),
                playerY = obj.optDouble("playerY", 0.0).toFloat(),
                weaponId = obj.optString("weaponId", ""),
                armorId = obj.optString("armorId", ""),
                storyChapter = obj.optInt("storyChapter", 1),
                storyKills = obj.optInt("storyKills", 0),
                unlockedSkillIds = skills,
                completedQuests = quests,
                savedAtMillis = obj.optLong("savedAtMillis", 0L)
            )
        }.getOrNull()
    }

    fun deleteSave(context: Context, race: Race, slotIndex: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(slotKey(race, slotIndex))
            .apply()
    }
}
