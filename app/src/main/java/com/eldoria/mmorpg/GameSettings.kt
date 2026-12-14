package com.eldoria.mmorpg

import android.content.Context

data class GameSettingsData(
    var graphicsQuality: Int = 2, // 0 = Low, 1 = Medium, 2 = High
    var targetFps: Int = 60,      // 30, 60, 120
    var musicEnabled: Boolean = true,
    var sfxEnabled: Boolean = true,
    var musicVolume: Float = 0.8f,
    var sfxVolume: Float = 0.85f,
    var language: String = "en",
    var autoSaveEvery5Min: Boolean = true
)

object GameSettings {
    private const val PREFS_NAME = "eldoria_settings"
    val current = GameSettingsData()

    val supportedLanguages = listOf(
        "en" to "English",
        "es" to "Español",
        "pt" to "Português",
        "fr" to "Français",
        "de" to "Deutsch",
        "ru" to "Русский",
        "hi" to "हिन्दी",
        "ja" to "日本語",
        "ko" to "한국어",
        "zh" to "中文"
    )

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        current.graphicsQuality = prefs.getInt("graphicsQuality", 2).coerceIn(0, 2)
        current.targetFps = prefs.getInt("targetFps", 60).let { if (it in listOf(30, 60, 120)) it else 60 }
        current.musicEnabled = prefs.getBoolean("musicEnabled", true)
        current.sfxEnabled = prefs.getBoolean("sfxEnabled", true)
        current.musicVolume = prefs.getFloat("musicVolume", 0.8f).coerceIn(0f, 1f)
        current.sfxVolume = prefs.getFloat("sfxVolume", 0.85f).coerceIn(0f, 1f)
        current.language = prefs.getString("language", "en") ?: "en"
        applyToAudio()
    }

    fun save(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("graphicsQuality", current.graphicsQuality)
            .putInt("targetFps", current.targetFps)
            .putBoolean("musicEnabled", current.musicEnabled)
            .putBoolean("sfxEnabled", current.sfxEnabled)
            .putFloat("musicVolume", current.musicVolume)
            .putFloat("sfxVolume", current.sfxVolume)
            .putString("language", current.language)
            .putBoolean("auto_save_5min", current.autoSaveEvery5Min)
            .apply()
        applyToAudio()
    }

    fun applyToAudio() {
        val eng = EldoriaAudio.engine
        eng.musicEnabled = current.musicEnabled
        eng.sfxEnabled = current.sfxEnabled
        eng.musicVolume = current.musicVolume
        eng.sfxVolume = current.sfxVolume
    }
}

object EldoriaAudio {
    val engine = SoundEngine()
}

object Strings {
    private val map: Map<String, Map<String, String>> = mapOf(
        "en" to mapOf(
            "subtitle" to "A Living Fantasy RPG — Towns, Quests & Ancient Relics",
            "play" to "PLAY",
            "load" to "LOAD",
            "auto_save" to "Auto-Save (5 Min)",
            "on" to "ON",
            "off" to "OFF",
            "save_game" to "SAVE GAME",
            "settings" to "SETTINGS",
            "back" to "BACK",
            "save" to "SAVE & APPLY",
            "graphics" to "Graphics Quality",
            "low" to "Low",
            "medium" to "Medium",
            "high" to "High",
            "fps" to "Target FPS",
            "music" to "Music",
            "sfx" to "Sound Effects",
            "language" to "Language",
            "on" to "ON",
            "off" to "OFF",
            "char_title" to "CHARACTER CREATION",
            "hero_name" to "Hero Name",
            "choose_race" to "Choose Race",
            "choose_gender" to "Gender",
            "choose_class" to "Choose Class Path",
            "server_hint" to "Multiplayer Server URL (leave blank for Solo / Offline)",
            "enter_eldoria" to "ENTER ELDORIA",
            "safe_town" to "SAFE TOWN",
            "wild_zone" to "WILD ZONE"
        ),
        "es" to mapOf(
            "subtitle" to "Un RPG de Fantasía Vivo — Ciudades, Gremios y Reliquias",
            "play" to "JUGAR",
            "settings" to "AJUSTES",
            "back" to "VOLVER",
            "save" to "GUARDAR",
            "graphics" to "Calidad Gráfica",
            "low" to "Baja",
            "medium" to "Media",
            "high" to "Alta",
            "fps" to "FPS Objetivo",
            "music" to "Música",
            "sfx" to "Efectos de Sonido",
            "language" to "Idioma",
            "on" to "SÍ",
            "off" to "NO",
            "char_title" to "CREACIÓN DE PERSONAJE",
            "hero_name" to "Nombre del Héroe",
            "choose_race" to "Elige Raza",
            "choose_gender" to "Género",
            "choose_class" to "Elige Clase",
            "server_hint" to "URL del Servidor (vacío para modo Solo)",
            "enter_eldoria" to "ENTRAR A ELDORIA",
            "safe_town" to "CIUDAD SEGURA",
            "wild_zone" to "ZONA SALVAJE"
        ),
        "pt" to mapOf(
            "subtitle" to "Um RPG de Fantasia Vivo — Cidades, Guildas e Relíquias",
            "play" to "JOGAR",
            "settings" to "CONFIGURAÇÕES",
            "back" to "VOLTAR",
            "save" to "SALVAR",
            "graphics" to "Qualidade Gráfica",
            "low" to "Baixa",
            "medium" to "Média",
            "high" to "Alta",
            "fps" to "FPS Alvo",
            "music" to "Música",
            "sfx" to "Efeitos Sonoros",
            "language" to "Idioma",
            "on" to "LIG",
            "off" to "DESL",
            "char_title" to "CRIAÇÃO DE PERSONAGEM",
            "hero_name" to "Nome do Herói",
            "choose_race" to "Escolha a Raça",
            "choose_gender" to "Gênero",
            "choose_class" to "Escolha a Classe",
            "server_hint" to "URL do Servidor (vazio para Solo)",
            "enter_eldoria" to "ENTRAR EM ELDORIA",
            "safe_town" to "CIDADE SEGURA",
            "wild_zone" to "ZONA SELVAGEM"
        ),
        "fr" to mapOf(
            "subtitle" to "Un RPG Fantastique Vivant — Cités, Guildes et Reliques",
            "play" to "JOUER",
            "settings" to "PARAMÈTRES",
            "back" to "RETOUR",
            "save" to "ENREGISTRER",
            "graphics" to "Qualité Graphique",
            "low" to "Basse",
            "medium" to "Moyenne",
            "high" to "Haute",
            "fps" to "FPS Cible",
            "music" to "Musique",
            "sfx" to "Effets Sonores",
            "language" to "Langue",
            "on" to "OUI",
            "off" to "NON",
            "char_title" to "CRÉATION DE PERSONNAGE",
            "hero_name" to "Nom du Héros",
            "choose_race" to "Choisir la Race",
            "choose_gender" to "Genre",
            "choose_class" to "Choisir la Classe",
            "server_hint" to "URL du Serveur (vide pour Solo)",
            "enter_eldoria" to "ENTRER DANS ELDORIA",
            "safe_town" to "VILLE SÛRE",
            "wild_zone" to "ZONE SAUVAGE"
        ),
        "de" to mapOf(
            "subtitle" to "Ein Lebendiges Fantasy-RPG — Städte, Gilden & Relikte",
            "play" to "SPIELEN",
            "settings" to "EINSTELLUNGEN",
            "back" to "ZURÜCK",
            "save" to "SPEICHERN",
            "graphics" to "Grafikqualität",
            "low" to "Niedrig",
            "medium" to "Mittel",
            "high" to "Hoch",
            "fps" to "Ziel-FPS",
            "music" to "Musik",
            "sfx" to "Soundeffekte",
            "language" to "Sprache",
            "on" to "AN",
            "off" to "AUS",
            "char_title" to "CHARAKTERERSTELLUNG",
            "hero_name" to "Heldenname",
            "choose_race" to "Volk wählen",
            "choose_gender" to "Geschlecht",
            "choose_class" to "Klasse wählen",
            "server_hint" to "Server-URL (leer für Solo)",
            "enter_eldoria" to "ELDORIA BETRETEN",
            "safe_town" to "SICHERE STADT",
            "wild_zone" to "WILDNIS"
        ),
        "ru" to mapOf(
            "subtitle" to "Живая фэнтези-RPG — Города, Гильдии и Реликвии",
            "play" to "ИГРАТЬ",
            "settings" to "НАСТРОЙКИ",
            "back" to "НАЗАД",
            "save" to "СОХРАНИТЬ",
            "graphics" to "Графика",
            "low" to "Низк.",
            "medium" to "Средн.",
            "high" to "Высок.",
            "fps" to "Целевой FPS",
            "music" to "Музыка",
            "sfx" to "Звуковые эффекты",
            "language" to "Язык",
            "on" to "ВКЛ",
            "off" to "ВЫКЛ",
            "char_title" to "СОЗДАНИЕ ПЕРСОНАЖА",
            "hero_name" to "Имя героя",
            "choose_race" to "Выберите расу",
            "choose_gender" to "Пол",
            "choose_class" to "Выберите класс",
            "server_hint" to "URL сервера (пусто для одиночной игры)",
            "enter_eldoria" to "ВОЙТИ В ЭЛДОРИЮ",
            "safe_town" to "БЕЗОПАСНЫЙ ГОРОД",
            "wild_zone" to "ДИКАЯ ЗОНА"
        ),
        "hi" to mapOf(
            "subtitle" to "एक जीवंत फ़ैंटेसी RPG — नगर, गिल्ड और प्राचीन अवशेष",
            "play" to "खेलें",
            "settings" to "सेटिंग्स",
            "back" to "वापस",
            "save" to "सहेजें",
            "graphics" to "ग्राफ़िक्स गुणवत्ता",
            "low" to "कम",
            "medium" to "मध्यम",
            "high" to "उच्च",
            "fps" to "लक्ष्य FPS",
            "music" to "संगीत",
            "sfx" to "ध्वनि प्रभाव",
            "language" to "भाषा",
            "on" to "चालू",
            "off" to "बंद",
            "char_title" to "चरित्र निर्माण",
            "hero_name" to "नायक का नाम",
            "choose_race" to "जाति चुनें",
            "choose_gender" to "लिंग",
            "choose_class" to "वर्ग चुनें",
            "server_hint" to "सर्वर URL (एकल खेलने के लिए खाली छोड़ें)",
            "enter_eldoria" to "एल्डोरिया में प्रवेश करें",
            "safe_town" to "सुरक्षित नगर",
            "wild_zone" to "जंगली क्षेत्र"
        ),
        "ja" to mapOf(
            "subtitle" to "生きたファンタジーRPG — 都市・ギルド・古代遺物",
            "play" to "プレイ",
            "settings" to "設定",
            "back" to "戻る",
            "save" to "保存",
            "graphics" to "グラフィック品質",
            "low" to "低",
            "medium" to "中",
            "high" to "高",
            "fps" to "目標FPS",
            "music" to "音楽",
            "sfx" to "効果音",
            "language" to "言語",
            "on" to "ON",
            "off" to "OFF",
            "char_title" to "キャラクター作成",
            "hero_name" to "ヒーロー名",
            "choose_race" to "種族を選択",
            "choose_gender" to "性別",
            "choose_class" to "クラスを選択",
            "server_hint" to "サーバーURL（ソロプレイは空欄）",
            "enter_eldoria" to "エルドリアへ",
            "safe_town" to "安全都市",
            "wild_zone" to "危険地帯"
        ),
        "ko" to mapOf(
            "subtitle" to "살아 숨쉬는 판타지 RPG — 도시, 길드, 고대 유물",
            "play" to "플레이",
            "settings" to "설정",
            "back" to "뒤로",
            "save" to "저장",
            "graphics" to "그래픽 품질",
            "low" to "낮음",
            "medium" to "보통",
            "high" to "높음",
            "fps" to "목표 FPS",
            "music" to "배경 음악",
            "sfx" to "효과음",
            "language" to "언어",
            "on" to "켜짐",
            "off" to "꺼짐",
            "char_title" to "캐릭터 생성",
            "hero_name" to "영웅 이름",
            "choose_race" to "종족 선택",
            "choose_gender" to "성별",
            "choose_class" to "클래스 선택",
            "server_hint" to "서버 URL (솔로 플레이는 비워두세요)",
            "enter_eldoria" to "엘도리아 입장",
            "safe_town" to "안전 도시",
            "wild_zone" to "야생 지대"
        ),
        "zh" to mapOf(
            "subtitle" to "奇幻RPG世界 — 城镇、公会与远古遗物",
            "play" to "开始游戏",
            "settings" to "设置",
            "back" to "返回",
            "save" to "保存设置",
            "graphics" to "画质",
            "low" to "低",
            "medium" to "中",
            "high" to "高",
            "fps" to "目标帧率",
            "music" to "背景音乐",
            "sfx" to "音效",
            "language" to "语言",
            "on" to "开启",
            "off" to "关闭",
            "char_title" to "创建角色",
            "hero_name" to "角色名称",
            "choose_race" to "选择种族",
            "choose_gender" to "性别",
            "choose_class" to "选择职业",
            "server_hint" to "服务器地址（单人游玩请留空）",
            "enter_eldoria" to "进入艾尔多利亚",
            "safe_town" to "安全城镇",
            "wild_zone" to "野外区域"
        )
    )

    fun t(key: String): String {
        val lang = GameSettings.current.language
        return map[lang]?.get(key) ?: map["en"]?.get(key) ?: key
    }
}
