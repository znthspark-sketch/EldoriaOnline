package com.eldoria.mmorpg

import kotlin.random.Random

enum class CutsceneMood(val label: String) {
    GOOD("Heartwarming"),
    SAD("Tragic / Sad"),
    FIGHTING("Action / Battle"),
    FUNNY("Comedy / Funny")
}

enum class CutsceneBackdrop {
    TOWN, FOREST, TAVERN, CAMPFIRE, OBSIDIAN, THRONE
}

enum class StoryActor {
    PLAYER, KAELEN, LYRA, SOLDIER, DEMON_LORD, INNKEEPER
}

data class CutsceneLine(
    val speaker: String,
    val text: String,
    val actor: StoryActor
)

data class StoryCutscene(
    val id: Int,
    val title: String,
    val mood: CutsceneMood,
    val backdrop: CutsceneBackdrop,
    val companion: StoryActor,
    val lines: List<CutsceneLine>
)

enum class SubQuestObjective {
    KILL_MONSTERS, GATHER_WOOD, GATHER_ORE, GATHER_MEAT, GATHER_FISH, REACH_LEVEL
}

data class SubQuestDef(
    val id: Int,
    val title: String,
    val mood: CutsceneMood,
    val giver: String,
    val objective: SubQuestObjective,
    val targetCount: Int,
    val rewardGold: Int,
    val rewardXp: Int,
    val cutsceneId: Int
)

data class MainChapterDef(
    val chapter: Int,
    val title: String,
    val summary: String,
    val objectiveLabel: String,
    val reqKills: Int,
    val reqLevel: Int,
    val reqBoss: Boolean,
    val rewardGold: Int,
    val rewardXp: Int,
    val introCutsceneId: Int,
    val outroCutsceneId: Int
)

object StoryCatalog {

    val mainChapters: List<MainChapterDef> = listOf(
        MainChapterDef(1, "Ch.1: A Stranger in Eldoria", "Meet Kaelen at the Tavern and take your first steps.", "Slay 2 Wild Monsters", 2, 1, false, 80, 120, 1, 2),
        MainChapterDef(2, "Ch.2: Bonds Forged in Steel", "Fight beside Kaelen and rescue the scholar Lyra.", "Slay 5 Wild Monsters (Lv.2+)", 5, 2, false, 140, 220, 3, 4),
        MainChapterDef(3, "Ch.3: Lanterns of Silverleaf", "A quiet evening with Lyra under the forest stars.", "Reach Level 3 & Slay 6 Monsters", 6, 3, false, 190, 320, 5, 6),
        MainChapterDef(4, "Ch.4: Cracks in the Shield", "Kaelen grows obsessed with forbidden strength.", "Slay 8 Wild Monsters (Lv.4+)", 8, 4, false, 240, 440, 7, 8),
        MainChapterDef(5, "Ch.5: The Shattered Oath", "Betrayal! Kaelen steals the Sunfire Relic for Malakor.", "Reach Level 5 & Slay 10 Monsters", 10, 5, false, 320, 600, 9, 10),
        MainChapterDef(6, "Ch.6: Ashes of Friendship", "Lyra comforts you in the rain after Kaelen's betrayal.", "Reach Level 6 & Slay 12 Monsters", 12, 6, false, 400, 820, 11, 12),
        MainChapterDef(7, "Ch.7: March to the Wastes", "Cross the highlands and push into the Obsidian frontier.", "Reach Level 8 & Slay 15 Monsters", 15, 8, false, 520, 1100, 13, 14),
        MainChapterDef(8, "Ch.8: Duel of Brothers", "Face corrupted Kaelen and shatter the Demon Lord's seal.", "Reach Level 10 & Slay 18 Monsters", 18, 10, false, 700, 1500, 15, 16),
        MainChapterDef(9, "Ch.9: Before the Dawn", "A heartfelt promise with Lyra before the final battle.", "Reach Level 12 & Slay 20 Monsters", 20, 12, false, 900, 2000, 17, 18),
        MainChapterDef(10, "Ch.10: Throne of Ash", "Enter the SE Obsidian Wastes and defeat Demon Lord Malakor!", "Defeat Demon Lord Malakor", 0, 12, true, 2500, 5000, 19, 20),
        MainChapterDef(11, "Ch.11: Dawn Over Eldoria", "Peace returns to Eldoria—celebrate with Lyra and your allies.", "Claim Final Victory", 0, 12, false, 1500, 3000, 21, 22),
        MainChapterDef(12, "Epilogue: Legend of Eldoria", "Your story is complete. Continue exploring all 200 sub-quests!", "Free Roam Legend", 0, 12, false, 500, 1000, 23, 24)
    )

    val subQuests: List<SubQuestDef> by lazy { build200SubQuests() }

    private fun build200SubQuests(): List<SubQuestDef> {
        val list = ArrayList<SubQuestDef>(200)
        val funnyTitles = listOf(
            "The Runaway Slime Soup", "Dwarf's Missing Beard Comb", "Barkeep's Spicy Ale Dare",
            "Goblin Stole My Left Boot", "Cow That Refused to Moo", "Haunted Bread Loaf",
            "Kaelen's Terrible Cooking", "The Polka-Dot Potion", "Singing Skeleton Encore",
            "Rabbit With a Tiny Crown"
        )
        val sadTitles = listOf(
            "Lost Locket of Oakhaven", "The Fallen Knight's Letter", "Ashes of the Old Mill",
            "Withered Moonflower", "Echoes of a Quiet Harp", "Broken Shield at the Gate",
            "The Orphan's Lantern", "Tears in the Silver Rain", "Empty Chair at the Inn",
            "Kaelen's Forgotten Promise"
        )
        val goodTitles = listOf(
            "Starlight Picnic with Lyra", "Lanterns Over the River", "Warm Bread for the Guard",
            "Healing Herbs for Village Kids", "Campfire Songs of Home", "A Ribbon for Lyra",
            "Mending the Town Banner", "Sunrise Walk by the Shrine", "Shared Meal After Rain",
            "Song of the Five Races"
        )
        val fightTitles = listOf(
            "Ambush at the Pine Road", "Purge the Crystal Raiders", "Hold the Northern Gate",
            "Shadow Wraith Hunt", "Skirmish in the Crags", "Clearing the Goblin Camp",
            "Ironjaw Scout Patrol", "Obsidian Vanguard Clash", "Defend the Wheat Fields",
            "Trial of the Blademaster"
        )
        val givers = listOf("Lyra", "Kaelen", "Captain Rowan", "Innkeeper Bram", "Blacksmith Torin", "Scholar Mira")

        for (i in 1..200) {
            val mood = when ((i - 1) % 4) {
                0 -> CutsceneMood.GOOD
                1 -> CutsceneMood.SAD
                2 -> CutsceneMood.FIGHTING
                else -> CutsceneMood.FUNNY
            }
            val bank = when (mood) {
                CutsceneMood.GOOD -> goodTitles
                CutsceneMood.SAD -> sadTitles
                CutsceneMood.FIGHTING -> fightTitles
                CutsceneMood.FUNNY -> funnyTitles
            }
            val baseTitle = bank[((i - 1) / 4) % bank.size]
            val tier = ((i - 1) / 40) + 1
            val title = if (i <= 40) baseTitle else "$baseTitle #${((i - 1) / 40) + 1}"
            val obj = when {
                mood == CutsceneMood.FIGHTING -> SubQuestObjective.KILL_MONSTERS
                i % 5 == 0 -> SubQuestObjective.GATHER_FISH
                i % 4 == 0 -> SubQuestObjective.GATHER_MEAT
                i % 3 == 0 -> SubQuestObjective.GATHER_ORE
                else -> SubQuestObjective.GATHER_WOOD
            }
            val count = (2 + (i % 5) + tier).coerceAtMost(12)
            val gold = 35 + i * 3
            val xp = 45 + i * 5
            list.add(
                SubQuestDef(
                    id = i,
                    title = title,
                    mood = mood,
                    giver = givers[i % givers.size],
                    objective = obj,
                    targetCount = count,
                    rewardGold = gold,
                    rewardXp = xp,
                    cutsceneId = 24 + i // Cutscenes 25..224
                )
            )
        }
        return list
    }

    fun getCutscene(id: Int, playerName: String, raceName: String): StoryCutscene {
        val cid = id.coerceIn(1, 300)
        if (cid <= 24) return getMainStoryCutscene(cid, playerName, raceName)
        if (cid <= 224) {
            val sq = subQuests[cid - 25]
            return buildSubQuestCutscene(cid, sq, playerName, raceName)
        }
        return buildWorldCutscene(cid, playerName, raceName)
    }

    private fun getMainStoryCutscene(id: Int, p: String, r: String): StoryCutscene {
        return when (id) {
            1 -> StoryCutscene(1, "A Stranger's Welcome", CutsceneMood.GOOD, CutsceneBackdrop.TAVERN, StoryActor.KAELEN, listOf(
                CutsceneLine("Kaelen", "Hey $p! A $r who survived the forest ambush—drinks are on me!", StoryActor.KAELEN),
                CutsceneLine(p, "Thanks, Kaelen. Everything still feels like a dream, but I'm ready to fight.", StoryActor.PLAYER),
                CutsceneLine("Kaelen", "Stick with me, partner. Together we'll make a name in Eldoria!", StoryActor.KAELEN)
            ))
            2 -> StoryCutscene(2, "First Victory Together", CutsceneMood.FIGHTING, CutsceneBackdrop.FOREST, StoryActor.KAELEN, listOf(
                CutsceneLine("Kaelen", "Nice swing, $p! Watch my flank—two more beasts ahead!", StoryActor.KAELEN),
                CutsceneLine(p, "Got your back! Let's clear this road together!", StoryActor.PLAYER)
            ))
            3 -> StoryCutscene(3, "Meeting Lyra", CutsceneMood.GOOD, CutsceneBackdrop.FOREST, StoryActor.LYRA, listOf(
                CutsceneLine("Lyra", "Thank you both for driving those monsters away from the shrine.", StoryActor.LYRA),
                CutsceneLine(p, "Are you hurt, Lyra? That looked close.", StoryActor.PLAYER),
                CutsceneLine("Lyra", "I'm fine now that you're here, $p. Your kindness shines bright.", StoryActor.LYRA)
            ))
            4 -> StoryCutscene(4, "The Campfire Laugh", CutsceneMood.FUNNY, CutsceneBackdrop.CAMPFIRE, StoryActor.KAELEN, listOf(
                CutsceneLine("Kaelen", "I tried roasting slime jelly... why is it staring back at me?!", StoryActor.KAELEN),
                CutsceneLine("Lyra", "Kaelen, please stick to swords and leave the cooking to $p!", StoryActor.LYRA),
                CutsceneLine(p, "Haha, at least we're never bored around this campfire.", StoryActor.PLAYER)
            ))
            5 -> StoryCutscene(5, "Lanterns Under the Stars", CutsceneMood.GOOD, CutsceneBackdrop.TOWN, StoryActor.LYRA, listOf(
                CutsceneLine("Lyra", "$p, look at the lanterns floating over the city walls...", StoryActor.LYRA),
                CutsceneLine(p, "It's peaceful. Whenever I'm with you, Eldoria feels like home.", StoryActor.PLAYER),
                CutsceneLine("Lyra", "Promise me we'll protect this light—no matter what comes.", StoryActor.LYRA)
            ))
            6 -> StoryCutscene(6, "A Quiet Promise", CutsceneMood.GOOD, CutsceneBackdrop.CAMPFIRE, StoryActor.LYRA, listOf(
                CutsceneLine("Lyra", "Keep this starlight charm close, $p. It will guide you back to me.", StoryActor.LYRA),
                CutsceneLine(p, "I won't lose it. And I won't lose you.", StoryActor.PLAYER)
            ))
            7 -> StoryCutscene(7, "Shadows in Kaelen's Eyes", CutsceneMood.SAD, CutsceneBackdrop.FOREST, StoryActor.KAELEN, listOf(
                CutsceneLine("Kaelen", "We're still too weak, $p! Demon Lord Malakor's army is growing!", StoryActor.KAELEN),
                CutsceneLine(p, "We'll grow stronger together, Kaelen. Don't rush into darkness.", StoryActor.PLAYER),
                CutsceneLine("Kaelen", "Together? You don't understand what it feels like to be powerless!", StoryActor.KAELEN)
            ))
            8 -> StoryCutscene(8, "The Argument", CutsceneMood.SAD, CutsceneBackdrop.TOWN, StoryActor.KAELEN, listOf(
                CutsceneLine("Kaelen", "Stay out of my way tonight, $p.", StoryActor.KAELEN),
                CutsceneLine(p, "Kaelen, wait—talk to me! We're friends!", StoryActor.PLAYER)
            ))
            9 -> StoryCutscene(9, "The Shattered Oath", CutsceneMood.SAD, CutsceneBackdrop.TOWN, StoryActor.KAELEN, listOf(
                CutsceneLine("Lyra", "$p! Kaelen broke into the Shrine and took the Sunfire Relic!", StoryActor.LYRA),
                CutsceneLine("Kaelen", "Forgive me, $p... Malakor promised the power to end this war—my way!", StoryActor.KAELEN),
                CutsceneLine(p, "Kaelen, NO! Don't throw away everything we fought for!", StoryActor.PLAYER)
            ))
            10 -> StoryCutscene(10, "Betrayal in the Rain", CutsceneMood.FIGHTING, CutsceneBackdrop.FOREST, StoryActor.KAELEN, listOf(
                CutsceneLine("Kaelen", "Don't follow me to the Obsidian Wastes, old friend...", StoryActor.KAELEN),
                CutsceneLine(p, "I'm coming after you, Kaelen. I'll bring you back—even by force!", StoryActor.PLAYER)
            ))
            11 -> StoryCutscene(11, "Ashes of Friendship", CutsceneMood.SAD, CutsceneBackdrop.CAMPFIRE, StoryActor.LYRA, listOf(
                CutsceneLine(p, "Why did Kaelen betray us, Lyra? Was our friendship nothing?", StoryActor.PLAYER),
                CutsceneLine("Lyra", "He was blinded by fear, $p. You still have me—and I believe in you.", StoryActor.LYRA)
            ))
            12 -> StoryCutscene(12, "Resolve Rekindled", CutsceneMood.GOOD, CutsceneBackdrop.TOWN, StoryActor.SOLDIER, listOf(
                CutsceneLine("Town Guard", "Stand tall, $p! Every $r in the city stands behind you!", StoryActor.SOLDIER),
                CutsceneLine(p, "Thank you. We march for the Obsidian Wastes!", StoryActor.PLAYER)
            ))
            13 -> StoryCutscene(13, "Crossing the Wastes", CutsceneMood.FIGHTING, CutsceneBackdrop.OBSIDIAN, StoryActor.LYRA, listOf(
                CutsceneLine("Lyra", "The Demon Lord's curse is thick here. Stay close to me, $p!", StoryActor.LYRA),
                CutsceneLine(p, "My blade is ready. Hold onto my hand if the shadows close in.", StoryActor.PLAYER)
            ))
            14 -> StoryCutscene(14, "Gates of Ash", CutsceneMood.FIGHTING, CutsceneBackdrop.OBSIDIAN, StoryActor.SOLDIER, listOf(
                CutsceneLine("Town Guard", "The outer garrison fell! Break through the obsidian line!", StoryActor.SOLDIER),
                CutsceneLine(p, "Charge! Nothing stops us now!", StoryActor.PLAYER)
            ))
            15 -> StoryCutscene(15, "Duel of Brothers", CutsceneMood.FIGHTING, CutsceneBackdrop.OBSIDIAN, StoryActor.KAELEN, listOf(
                CutsceneLine("Kaelen", "You actually came, $p! Draw your weapon—show me your resolve!", StoryActor.KAELEN),
                CutsceneLine(p, "I'm not here to kill you, Kaelen—I'm here to wake you up!", StoryActor.PLAYER)
            ))
            16 -> StoryCutscene(16, "Forgiveness in the Ashes", CutsceneMood.SAD, CutsceneBackdrop.OBSIDIAN, StoryActor.KAELEN, listOf(
                CutsceneLine("Kaelen", "Ugh... the dark seal shattered... $p, you really never gave up on me...", StoryActor.KAELEN),
                CutsceneLine(p, "Friends don't abandon friends. Now rest—I'll finish Malakor for both of us.", StoryActor.PLAYER),
                CutsceneLine("Kaelen", "Take back the Sunfire Relic... defeat the Demon Lord, $p!", StoryActor.KAELEN)
            ))
            17 -> StoryCutscene(17, "Before the Dawn", CutsceneMood.GOOD, CutsceneBackdrop.CAMPFIRE, StoryActor.LYRA, listOf(
                CutsceneLine("Lyra", "Tomorrow we face Demon Lord Malakor. Are you afraid, $p?", StoryActor.LYRA),
                CutsceneLine(p, "Not anymore. Fighting for you and Kaelen gives me all the strength I need.", StoryActor.PLAYER),
                CutsceneLine("Lyra", "When this is over... let's build a quiet home in Eldoria together.", StoryActor.LYRA)
            ))
            18 -> StoryCutscene(18, "Heart of Courage", CutsceneMood.GOOD, CutsceneBackdrop.CAMPFIRE, StoryActor.LYRA, listOf(
                CutsceneLine("Lyra", "I love you, $p. Come back to me alive!", StoryActor.LYRA),
                CutsceneLine(p, "I promise, Lyra. Wait for me at sunrise.", StoryActor.PLAYER)
            ))
            19 -> StoryCutscene(19, "Throne of the Demon Lord", CutsceneMood.FIGHTING, CutsceneBackdrop.THRONE, StoryActor.DEMON_LORD, listOf(
                CutsceneLine("Demon Lord Malakor", "So, the mortal $r dares step into my Obsidian Sanctum!", StoryActor.DEMON_LORD),
                CutsceneLine(p, "Your reign of fear ends today, Malakor—for Kaelen, for Lyra, and for Eldoria!", StoryActor.PLAYER)
            ))
            20 -> StoryCutscene(20, "Fall of the Demon Lord", CutsceneMood.FIGHTING, CutsceneBackdrop.THRONE, StoryActor.DEMON_LORD, listOf(
                CutsceneLine("Demon Lord Malakor", "Impossible! A mere $r shattered my Crown of Ash...!", StoryActor.DEMON_LORD),
                CutsceneLine(p, "It's over, Malakor! Light returns to Eldoria!", StoryActor.PLAYER)
            ))
            21 -> StoryCutscene(21, "Sunrise Over Eldoria", CutsceneMood.GOOD, CutsceneBackdrop.TOWN, StoryActor.LYRA, listOf(
                CutsceneLine("Lyra", "$p!! You did it! The sky is clear again!", StoryActor.LYRA),
                CutsceneLine("Kaelen", "Haha... knew you'd pull it off, best friend. Welcome home, Hero.", StoryActor.KAELEN),
                CutsceneLine(p, "We made it—together. This is our home now.", StoryActor.PLAYER)
            ))
            else -> StoryCutscene(id, "Legend of Eldoria", CutsceneMood.GOOD, CutsceneBackdrop.TOWN, StoryActor.LYRA, listOf(
                CutsceneLine("Lyra", "Every tavern in Eldoria sings of $p, the $r Champion!", StoryActor.LYRA),
                CutsceneLine(p, "And there are still plenty of adventures waiting for us!", StoryActor.PLAYER)
            ))
        }
    }

    private fun buildSubQuestCutscene(id: Int, sq: SubQuestDef, p: String, r: String): StoryCutscene {
        val actor = when {
            sq.giver.contains("Lyra") -> StoryActor.LYRA
            sq.giver.contains("Kaelen") -> StoryActor.KAELEN
            sq.giver.contains("Bram") -> StoryActor.INNKEEPER
            else -> StoryActor.SOLDIER
        }
        val backdrop = when (sq.mood) {
            CutsceneMood.GOOD -> if (id % 2 == 0) CutsceneBackdrop.TOWN else CutsceneBackdrop.CAMPFIRE
            CutsceneMood.SAD -> CutsceneBackdrop.FOREST
            CutsceneMood.FIGHTING -> CutsceneBackdrop.OBSIDIAN
            CutsceneMood.FUNNY -> CutsceneBackdrop.TAVERN
        }
        val lines = when (sq.mood) {
            CutsceneMood.GOOD -> listOf(
                CutsceneLine(sq.giver, "Thank you, $p! '${sq.title}' brought smiles to everyone in town.", actor),
                CutsceneLine(p, "Glad I could help—even a $r warrior loves peaceful days like this.", StoryActor.PLAYER)
            )
            CutsceneMood.SAD -> listOf(
                CutsceneLine(sq.giver, "I never thought I'd see this again... '${sq.title}' meant everything to my family.", actor),
                CutsceneLine(p, "I'm sorry for what was lost. May this bring a little peace.", StoryActor.PLAYER)
            )
            CutsceneMood.FIGHTING -> listOf(
                CutsceneLine(sq.giver, "Incredible strike, $p! '${sq.title}' saved our frontier patrol!", actor),
                CutsceneLine(p, "No monster gets past my guard. Onward!", StoryActor.PLAYER)
            )
            CutsceneMood.FUNNY -> listOf(
                CutsceneLine(sq.giver, "Wait—did you really finish '${sq.title}' like THAT?! The whole tavern is laughing!", actor),
                CutsceneLine(p, "Hey, whatever works! Now hand over my reward!", StoryActor.PLAYER)
            )
        }
        return StoryCutscene(id, sq.title, sq.mood, backdrop, actor, lines)
    }

    private fun buildWorldCutscene(id: Int, p: String, r: String): StoryCutscene {
        val idx = id - 225
        val mood = CutsceneMood.values()[idx % 4]
        val backdrop = CutsceneBackdrop.values()[idx % CutsceneBackdrop.values().size]
        val actor = listOf(StoryActor.KAELEN, StoryActor.LYRA, StoryActor.SOLDIER, StoryActor.INNKEEPER)[idx % 4]
        val title = when (mood) {
            CutsceneMood.GOOD -> "Town Memory #${idx + 1}"
            CutsceneMood.SAD -> "Quiet Reflection #${idx + 1}"
            CutsceneMood.FIGHTING -> "Battle Flashback #${idx + 1}"
            CutsceneMood.FUNNY -> "Tavern Comedy #${idx + 1}"
        }
        val lines = when (mood) {
            CutsceneMood.GOOD -> listOf(
                CutsceneLine("Lyra", "Moments like this remind me why we fight, $p.", StoryActor.LYRA),
                CutsceneLine(p, "A warm breeze, good friends, and a clear sky. Worth every battle.", StoryActor.PLAYER)
            )
            CutsceneMood.SAD -> listOf(
                CutsceneLine("Kaelen", "Do you ever wonder if we can truly save everyone, $p?", StoryActor.KAELEN),
                CutsceneLine(p, "We carry the memories of those we couldn't—and fight harder for those we can.", StoryActor.PLAYER)
            )
            CutsceneMood.FIGHTING -> listOf(
                CutsceneLine("Town Guard", "Brace yourself, $p! A $r never backs down from a clash!", StoryActor.SOLDIER),
                CutsceneLine(p, "Steel ready! Let's end this in one clean strike!", StoryActor.PLAYER)
            )
            CutsceneMood.FUNNY -> listOf(
                CutsceneLine("Innkeeper Bram", "$p! That slime just drank three mugs of ale and fell asleep on the counter!", StoryActor.INNKEEPER),
                CutsceneLine(p, "Charge it to Kaelen's tab—he'll never notice!", StoryActor.PLAYER)
            )
        }
        return StoryCutscene(id, title, mood, backdrop, actor, lines)
    }
}
