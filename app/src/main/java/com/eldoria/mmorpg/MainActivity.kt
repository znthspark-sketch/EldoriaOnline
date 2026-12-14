package com.eldoria.mmorpg

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var selectedRace = Race.HUMAN
    private var selectedGender = Gender.MALE
    private var selectedClassPath = ClassCatalog.noviceFor(Race.HUMAN)
    private val handler = Handler(Looper.getMainLooper())
    private var inGame = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GameSettings.load(this)
        EldoriaAudio.engine.isMenu = true
        EldoriaAudio.engine.isCharCreator = false
        EldoriaAudio.engine.start()
        showSplashScreen()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        if (!inGame) {
            EldoriaAudio.engine.stop()
        }
    }

    private fun makePanelBg(fill: Int, stroke: Int, radiusDp: Float = 14f, strokePx: Int = 2): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusDp * resources.displayMetrics.density
            setStroke(strokePx, stroke)
        }
    }

    private fun makeGradientBg(topColor: Int, bottomColor: Int): GradientDrawable {
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(topColor, bottomColor))
    }

    private fun showSplashScreen() {
        val root = FrameLayout(this).apply {
            background = makeGradientBg(Color.rgb(10, 14, 24), Color.rgb(22, 30, 48))
        }

        val centerBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 32, 64, 32)
        }

        val titleView = TextView(this).apply {
            text = "ELDORIA OFFLINE MMORPG"
            textSize = 28f
            setTypeface(Typeface.SERIF, Typeface.BOLD)
            setTextColor(Color.rgb(255, 215, 110))
            letterSpacing = 0.16f
            gravity = Gravity.CENTER
            alpha = 0f
            scaleX = 0.85f
            scaleY = 0.85f
        }

        val divider = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.TRANSPARENT, Color.rgb(255, 200, 80), Color.TRANSPARENT)
            )
            alpha = 0f
        }
        val divLp = LinearLayout.LayoutParams(420, 4).apply {
            topMargin = 14
            bottomMargin = 14
        }

        val subView = TextView(this).apply {
            text = "SINGLE-PLAYER FANTASY REALM"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(185, 205, 230))
            letterSpacing = 0.28f
            gravity = Gravity.CENTER
            alpha = 0f
        }

        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            alpha = 0f
        }
        val progLp = LinearLayout.LayoutParams(360, 12).apply {
            topMargin = 28
        }

        val loadingLabel = TextView(this).apply {
            text = "Loading World..."
            textSize = 12f
            setTextColor(Color.rgb(140, 160, 190))
            gravity = Gravity.CENTER
            alpha = 0f
            setPadding(0, 8, 0, 0)
        }

        centerBox.addView(titleView)
        centerBox.addView(divider, divLp)
        centerBox.addView(subView)
        centerBox.addView(progressBar, progLp)
        centerBox.addView(loadingLabel)

        root.addView(centerBox, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)

        // Phase 1: Eldoria Online title animation
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(titleView, "alpha", 0f, 1f).setDuration(900),
                ObjectAnimator.ofFloat(titleView, "scaleX", 0.85f, 1f).setDuration(900),
                ObjectAnimator.ofFloat(titleView, "scaleY", 0.85f, 1f).setDuration(900),
                ObjectAnimator.ofFloat(divider, "alpha", 0f, 1f).setDuration(900),
                ObjectAnimator.ofFloat(subView, "alpha", 0f, 1f).setDuration(900)
            )
            interpolator = DecelerateInterpolator()
            start()
        }

        // Phase 2: Studio name + animated loading bar
        handler.postDelayed({
            ObjectAnimator.ofFloat(centerBox, "alpha", 1f, 0f).apply {
                duration = 350
                start()
            }
            handler.postDelayed({
                titleView.text = "ZNTHSPARK INTERACTIVE"
                titleView.textSize = 26f
                titleView.setTextColor(Color.rgb(220, 235, 255))
                subView.text = "CRAFTING LIVING WORLDS"
                progressBar.alpha = 1f
                loadingLabel.alpha = 1f

                ObjectAnimator.ofFloat(centerBox, "alpha", 0f, 1f).apply {
                    duration = 400
                    start()
                }
                ValueAnimator.ofInt(0, 100).apply {
                    duration = 1400
                    addUpdateListener { anim ->
                        val p = anim.animatedValue as Int
                        progressBar.progress = p
                        loadingLabel.text = "Loading Eldoria Offline MMORPG... $p%"
                    }
                    start()
                }
            }, 360)
        }, 1650)

        // Phase 3: Main Menu
        handler.postDelayed({
            showMainMenu()
        }, 3600)
    }

    private fun showMainMenu() {
        EldoriaAudio.engine.isMenu = true
        GameSettings.applyToAudio()

        val root = FrameLayout(this).apply {
            background = makeGradientBg(Color.rgb(14, 20, 34), Color.rgb(26, 36, 56))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(56, 36, 56, 36)
            background = makePanelBg(Color.argb(215, 18, 24, 38), Color.rgb(180, 145, 70), 20f, 3)
        }

        val studioBadge = TextView(this).apply {
            text = "ZNTHSPARK INTERACTIVE"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(165, 185, 215))
            letterSpacing = 0.25f
            gravity = Gravity.CENTER
        }
        card.addView(studioBadge)

        val title = TextView(this).apply {
            text = "ELDORIA OFFLINE MMORPG"
            textSize = 26f
            setTypeface(Typeface.SERIF, Typeface.BOLD)
            setTextColor(Color.rgb(255, 215, 105))
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 6)
        }
        card.addView(title)

        val subtitle = TextView(this).apply {
            text = Strings.t("subtitle")
            textSize = 13f
            setTextColor(Color.rgb(200, 215, 235))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        card.addView(subtitle)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val playBtn = Button(this).apply {
            text = Strings.t("play")
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(20, 24, 18))
            background = makePanelBg(Color.rgb(235, 190, 75), Color.rgb(255, 230, 140), 12f, 2)
            setPadding(48, 16, 48, 16)
            setOnClickListener { showCharacterCreator() }
        }
        val playLp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            rightMargin = 16
        }
        btnRow.addView(playBtn, playLp)

        val loadBtn = Button(this).apply {
            text = Strings.t("load")
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(255, 235, 170))
            background = makePanelBg(Color.rgb(55, 85, 65), Color.rgb(120, 195, 145), 12f, 2)
            setPadding(40, 16, 40, 16)
            setOnClickListener { showLoadScreen() }
        }
        val loadLp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            rightMargin = 16
        }
        btnRow.addView(loadBtn, loadLp)

        val settingsBtn = Button(this).apply {
            text = Strings.t("settings")
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(225, 235, 250))
            background = makePanelBg(Color.rgb(42, 54, 78), Color.rgb(110, 135, 180), 12f, 2)
            setPadding(40, 16, 40, 16)
            setOnClickListener { showSettingsScreen() }
        }
        btnRow.addView(settingsBtn)
        card.addView(btnRow)

        val gfxName = when (GameSettings.current.graphicsQuality) {
            0 -> Strings.t("low")
            1 -> Strings.t("medium")
            else -> Strings.t("high")
        }
        val langLabel = GameSettings.supportedLanguages.firstOrNull { it.first == GameSettings.current.language }?.second ?: "English"
        val statusBar = TextView(this).apply {
            text = "$gfxName | ${GameSettings.current.targetFps} FPS | $langLabel"
            textSize = 11f
            setTextColor(Color.rgb(145, 165, 195))
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 0)
        }
        card.addView(statusBar)

        val cardLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER }
        root.addView(card, cardLp)

        setContentView(root)
    }

    private fun showLoadScreen(initialRace: Race = Race.HUMAN) {
        var selectedRaceTab = initialRace
        val scroll = ScrollView(this).apply {
            background = makeGradientBg(Color.rgb(14, 20, 34), Color.rgb(24, 32, 50))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 28, 36, 28)
        }
        scroll.addView(root)

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "LOAD CHARACTER (5 SLOTS PER RACE)"
            textSize = 20f
            setTypeface(Typeface.SERIF, Typeface.BOLD)
            setTextColor(Color.rgb(255, 215, 105))
        }
        headerRow.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val backBtn = Button(this).apply {
            text = Strings.t("back")
            textSize = 13f
            setTextColor(Color.WHITE)
            background = makePanelBg(Color.rgb(50, 62, 86), Color.rgb(110, 130, 170), 10f, 1)
            setPadding(24, 10, 24, 10)
            setOnClickListener { showMainMenu() }
        }
        headerRow.addView(backBtn)
        root.addView(headerRow)

        val raceTabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 14)
        }
        val slotsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        fun rebuildLoadSlots() {
            raceTabs.removeAllViews()
            Race.values().forEach { r ->
                raceTabs.addView(makeChoiceBtn(r.displayName, selectedRaceTab == r) {
                    selectedRaceTab = r
                    rebuildLoadSlots()
                })
            }
            slotsBox.removeAllViews()
            val slots = SaveSystem.listSavesForRace(this@MainActivity, selectedRaceTab)
            slots.forEachIndexed { idx, summary ->
                val card = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = makePanelBg(
                        if (summary != null) Color.rgb(24, 34, 54) else Color.rgb(18, 24, 38),
                        if (summary != null) Color.rgb(95, 140, 200) else Color.rgb(55, 65, 90),
                        10f, 2
                    )
                    setPadding(20, 14, 20, 14)
                }
                val infoCol = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                val titleTxt = TextView(this@MainActivity).apply {
                    text = if (summary != null) {
                        "Slot ${idx + 1}: ${summary.heroName} (${summary.classPath.tier1Name} Lv.${summary.level})"
                    } else {
                        "Slot ${idx + 1}: Empty Slot"
                    }
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (summary != null) Color.rgb(255, 225, 130) else Color.rgb(130, 145, 170))
                }
                infoCol.addView(titleTxt)
                if (summary != null) {
                    val subTxt = TextView(this@MainActivity).apply {
                        val sdf = java.text.SimpleDateFormat("dd MMM HH:mm", java.util.Locale.getDefault())
                        text = "${summary.zoneTitle}  |  ${summary.gold}G  |  Saved ${sdf.format(java.util.Date(summary.savedAtMillis))}"
                        textSize = 12f
                        setTextColor(Color.rgb(185, 205, 230))
                    }
                    infoCol.addView(subTxt)
                }
                card.addView(infoCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

                if (summary != null) {
                    val loadSlotBtn = Button(this@MainActivity).apply {
                        text = "LOAD"
                        textSize = 13f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.rgb(20, 24, 18))
                        background = makePanelBg(Color.rgb(120, 220, 150), Color.rgb(180, 255, 200), 8f, 1)
                        setPadding(24, 8, 24, 8)
                        setOnClickListener {
                            val data = SaveSystem.loadGame(this@MainActivity, selectedRaceTab, idx)
                            if (data != null) {
                                inGame = true
                                EldoriaAudio.engine.isCharCreator = false
                                setContentView(GameView(this@MainActivity, data.profile, introReward = false, saveSlotIndex = idx, loadedSave = data))
                            }
                        }
                    }
                    card.addView(loadSlotBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = 10 })

                    val delBtn = Button(this@MainActivity).apply {
                        text = "DEL"
                        textSize = 12f
                        setTextColor(Color.rgb(255, 180, 180))
                        background = makePanelBg(Color.rgb(85, 32, 36), Color.rgb(170, 70, 75), 8f, 1)
                        setPadding(16, 8, 16, 8)
                        setOnClickListener {
                            SaveSystem.deleteSave(this@MainActivity, selectedRaceTab, idx)
                            rebuildLoadSlots()
                        }
                    }
                    card.addView(delBtn)
                }
                slotsBox.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 10 })
            }
        }

        root.addView(raceTabs)
        root.addView(slotsBox)
        rebuildLoadSlots()
        setContentView(scroll)
    }

    private fun showSettingsScreen() {
        val scroll = ScrollView(this).apply {
            background = makeGradientBg(Color.rgb(14, 20, 34), Color.rgb(24, 32, 50))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 24)
        }
        scroll.addView(root)

        val header = TextView(this).apply {
            text = Strings.t("settings")
            textSize = 22f
            setTypeface(Typeface.SERIF, Typeface.BOLD)
            setTextColor(Color.rgb(255, 215, 105))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 16)
        }
        root.addView(header)

        // Graphics Quality
        root.addView(makeSectionLabel(Strings.t("graphics")))
        val gfxRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun rebuildGfx() {
            gfxRow.removeAllViews()
            listOf(0 to Strings.t("low"), 1 to Strings.t("medium"), 2 to Strings.t("high")).forEach { (q, lbl) ->
                val active = GameSettings.current.graphicsQuality == q
                gfxRow.addView(makeChoiceBtn(lbl, active) {
                    GameSettings.current.graphicsQuality = q
                    rebuildGfx()
                })
            }
        }
        rebuildGfx()
        root.addView(gfxRow)

        // Target FPS
        root.addView(makeSectionLabel(Strings.t("fps")))
        val fpsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun rebuildFps() {
            fpsRow.removeAllViews()
            listOf(30, 60, 120).forEach { fps ->
                val active = GameSettings.current.targetFps == fps
                fpsRow.addView(makeChoiceBtn("$fps FPS", active) {
                    GameSettings.current.targetFps = fps
                    rebuildFps()
                })
            }
        }
        rebuildFps()
        root.addView(fpsRow)

        // Music Toggle & Volume
        root.addView(makeSectionLabel(Strings.t("music")))
        val musicRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        lateinit var musicToggleBtn: Button
        musicToggleBtn = makeChoiceBtn(if (GameSettings.current.musicEnabled) Strings.t("on") else Strings.t("off"), GameSettings.current.musicEnabled) {
            GameSettings.current.musicEnabled = !GameSettings.current.musicEnabled
            GameSettings.applyToAudio()
            musicToggleBtn.text = if (GameSettings.current.musicEnabled) Strings.t("on") else Strings.t("off")
            musicToggleBtn.background = makePanelBg(
                if (GameSettings.current.musicEnabled) Color.rgb(46, 130, 88) else Color.rgb(65, 50, 55),
                Color.rgb(160, 180, 210), 8f, 2
            )
        }
        val musicSeek = SeekBar(this).apply {
            max = 100
            progress = (GameSettings.current.musicVolume * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    GameSettings.current.musicVolume = p / 100f
                    GameSettings.applyToAudio()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        musicRow.addView(musicToggleBtn)
        musicRow.addView(musicSeek, LinearLayout.LayoutParams(420, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = 16 })
        root.addView(musicRow)

        // SFX Toggle & Volume
        root.addView(makeSectionLabel(Strings.t("sfx")))
        val sfxRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        lateinit var sfxToggleBtn: Button
        sfxToggleBtn = makeChoiceBtn(if (GameSettings.current.sfxEnabled) Strings.t("on") else Strings.t("off"), GameSettings.current.sfxEnabled) {
            GameSettings.current.sfxEnabled = !GameSettings.current.sfxEnabled
            GameSettings.applyToAudio()
            sfxToggleBtn.text = if (GameSettings.current.sfxEnabled) Strings.t("on") else Strings.t("off")
            sfxToggleBtn.background = makePanelBg(
                if (GameSettings.current.sfxEnabled) Color.rgb(46, 130, 88) else Color.rgb(65, 50, 55),
                Color.rgb(160, 180, 210), 8f, 2
            )
        }
        val sfxSeek = SeekBar(this).apply {
            max = 100
            progress = (GameSettings.current.sfxVolume * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    GameSettings.current.sfxVolume = p / 100f
                    GameSettings.applyToAudio()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        sfxRow.addView(sfxToggleBtn)
        sfxRow.addView(sfxSeek, LinearLayout.LayoutParams(420, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = 16 })
        root.addView(sfxRow)

        // Auto-Save (Every 5 Minutes)
        root.addView(makeSectionLabel(Strings.t("auto_save")))
        val autoRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun rebuildAutoSave() {
            autoRow.removeAllViews()
            autoRow.addView(makeChoiceBtn(Strings.t("on"), GameSettings.current.autoSaveEvery5Min) {
                GameSettings.current.autoSaveEvery5Min = true
                GameSettings.save(this)
                rebuildAutoSave()
            })
            autoRow.addView(makeChoiceBtn(Strings.t("off"), !GameSettings.current.autoSaveEvery5Min) {
                GameSettings.current.autoSaveEvery5Min = false
                GameSettings.save(this)
                rebuildAutoSave()
            })
        }
        rebuildAutoSave()
        root.addView(autoRow)

        // Language Selector (2 rows of 5)
        root.addView(makeSectionLabel(Strings.t("language")))
        val langBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        GameSettings.supportedLanguages.forEachIndexed { idx, (code, name) ->
            val btn = makeChoiceBtn(name, GameSettings.current.language == code) {
                GameSettings.current.language = code
                GameSettings.save(this)
                showSettingsScreen()
            }
            if (idx < 5) row1.addView(btn) else row2.addView(btn)
        }
        langBox.addView(row1)
        langBox.addView(row2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 8 })
        root.addView(langBox)

        // Save & Back
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 8)
        }
        val saveBtn = Button(this).apply {
            text = Strings.t("save")
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(20, 24, 18))
            background = makePanelBg(Color.rgb(235, 190, 75), Color.rgb(255, 230, 140), 10f, 2)
            setPadding(36, 12, 36, 12)
            setOnClickListener {
                GameSettings.save(this@MainActivity)
                showMainMenu()
            }
        }
        val backBtn = Button(this).apply {
            text = Strings.t("back")
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = makePanelBg(Color.rgb(50, 60, 80), Color.rgb(120, 140, 170), 10f, 2)
            setPadding(30, 12, 30, 12)
            setOnClickListener { showMainMenu() }
        }
        bottomRow.addView(saveBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = 16 })
        bottomRow.addView(backBtn)
        root.addView(bottomRow)

        setContentView(scroll)
    }

    private fun makeSectionLabel(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(205, 220, 245))
            setPadding(0, 14, 0, 6)
        }
    }

    private fun makeChoiceBtn(label: String, active: Boolean, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (active) Color.WHITE else Color.rgb(190, 205, 225))
            background = makePanelBg(
                if (active) Color.rgb(56, 118, 175) else Color.rgb(34, 42, 60),
                if (active) Color.rgb(140, 205, 255) else Color.rgb(70, 85, 115),
                8f, 2
            )
            setPadding(20, 8, 20, 8)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = 8
            }
            setOnClickListener { EldoriaAudio.engine.playSfx("UI_CLICK"); onClick() }
        }
    }

    private fun getHeroPreviewBitmap(race: Race, gender: Gender, classPath: ClassPath): Bitmap {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        val resId = if (gender == Gender.FEMALE) R.drawable.heroes_female_sheet else R.drawable.heroes_male_sheet
        val sheet = BitmapFactory.decodeResource(resources, resId, opts)
        val cell = ClassCatalog.heroSpriteCell(race, classPath)
        val c = cell % 4
        val r = cell / 4
        return Bitmap.createBitmap(sheet, c * 256, r * 256, 256, 256)
    }

    private fun showCharacterCreator() {
        EldoriaAudio.engine.isMenu = false
        EldoriaAudio.engine.isCharCreator = true
        val outer = ScrollView(this).apply {
            background = makeGradientBg(Color.rgb(14, 20, 34), Color.rgb(22, 28, 44))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 18, 32, 18)
        }
        outer.addView(root)

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val backBtn = Button(this).apply {
            text = "← ${Strings.t("back")}"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = makePanelBg(Color.rgb(42, 52, 72), Color.rgb(110, 130, 165), 8f, 1)
            setPadding(18, 6, 18, 6)
            setOnClickListener { showMainMenu() }
        }
        val title = TextView(this).apply {
            text = "ELDORIA OFFLINE MMORPG — ${Strings.t("char_title")}"
            textSize = 18f
            setTypeface(Typeface.SERIF, Typeface.BOLD)
            setTextColor(Color.rgb(255, 215, 100))
            gravity = Gravity.CENTER
        }
        topBar.addView(backBtn)
        topBar.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(topBar)

        // Two-column landscape layout
        val columns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 0)
        }
        val leftCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 14, 16, 14)
            background = makePanelBg(Color.argb(200, 22, 28, 44), Color.rgb(70, 88, 120), 14f, 2)
        }
        val rightCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 14, 16, 14)
            background = makePanelBg(Color.argb(200, 26, 32, 48), Color.rgb(165, 135, 70), 14f, 2)
        }
        columns.addView(leftCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f).apply { rightMargin = 14 })
        columns.addView(rightCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.85f))
        root.addView(columns)

        val nameInput = EditText(this).apply {
            hint = Strings.t("hero_name")
            setText("Alden")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            background = makePanelBg(Color.rgb(34, 42, 62), Color.rgb(90, 110, 145), 8f, 1)
            setPadding(16, 10, 16, 10)
        }
        leftCol.addView(nameInput)

        leftCol.addView(makeSectionLabel(Strings.t("choose_race")))
        val raceRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        leftCol.addView(raceRow)

        leftCol.addView(makeSectionLabel(Strings.t("choose_gender")))
        val genderRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        leftCol.addView(genderRow)

        val classUnlockHint = TextView(this).apply {
            text = "Classes & Skills start LOCKED! Train Mastery & find Village Masters in Eldoria to unlock Swordsmanship, Archery, Magic & Racial Skill Trees."
            textSize = 12f
            setTextColor(Color.rgb(190, 215, 250))
            setPadding(12, 10, 12, 10)
            background = makePanelBg(Color.rgb(28, 36, 56), Color.rgb(85, 115, 165), 10f, 1)
        }
        leftCol.addView(classUnlockHint, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 14 })


        val previewHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 4, 8, 10)
        }
        val heroPreviewImg = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(128, 128).apply { rightMargin = 16 }
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = makePanelBg(Color.rgb(20, 26, 40), Color.rgb(215, 175, 80), 12f, 2)
            setPadding(8, 8, 8, 8)
        }
        val heroPreviewTitle = TextView(this).apply {
            textSize = 15f
            setTypeface(Typeface.SERIF, Typeface.BOLD)
            setTextColor(Color.rgb(255, 220, 120))
        }
        previewHeader.addView(heroPreviewImg)
        previewHeader.addView(heroPreviewTitle)
        rightCol.addView(previewHeader)

        val raceInfo = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(210, 225, 240))
            setPadding(14, 10, 14, 10)
            background = makePanelBg(Color.rgb(34, 40, 56), Color.rgb(65, 80, 110), 10f, 1)
        }

        val blessingInfo = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.rgb(230, 220, 255))
            setPadding(14, 10, 14, 10)
            background = makePanelBg(Color.rgb(44, 34, 60), Color.rgb(105, 80, 140), 10f, 1)
        }

        val summaryInfo = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(255, 225, 160))
            setPadding(14, 10, 14, 10)
            background = makePanelBg(Color.rgb(42, 38, 30), Color.rgb(130, 110, 65), 10f, 1)
        }

        fun refreshPreview() {
            selectedClassPath = ClassCatalog.noviceFor(selectedRace)
            heroPreviewImg.setImageBitmap(getHeroPreviewBitmap(selectedRace, selectedGender, selectedClassPath))
            heroPreviewTitle.text = "${selectedRace.displayName} Adventurer\n${selectedGender.displayName} (Novice)"
            raceInfo.text = buildString {
                append("Race: ${selectedRace.displayName} (${selectedGender.displayName}) | Unlockable Classes: ${ClassCatalog.pathsFor(selectedRace).joinToString(" / ") { it.tier1Name }}\n")
                append("Affinity: ${selectedRace.affinityText}\n")
                append("Race Restriction: ${selectedRace.restrictionText}")
            }
            blessingInfo.text = "Destiny Roll: You will receive 1 Random Blessing & 1 Random Debuff when you click Create!\nAll combat skills start LOCKED until you earn Mastery & learn from Village Masters!"
            val rRest = if (selectedRace.restrictions.isEmpty()) "None"
            else selectedRace.restrictions.joinToString(" | ") { it.label }
            summaryInfo.text = "Base Stats -> HP: ${selectedRace.baseHp} | ATK: ${selectedRace.baseAtk} | MAG: ${selectedRace.baseMagic} | SPD: ${selectedRace.baseSpeed.toInt()}\nRacial Skill Tree: 10 Unique Skills | Class Skills: 5 per Class"
        }

        fun rebuildRaceButtons() {
            raceRow.removeAllViews()
            Race.values().forEach { race ->
                val active = (race == selectedRace)
                raceRow.addView(makeChoiceBtn(race.displayName, active) {
                    selectedRace = race
                    rebuildRaceButtons()
                    refreshPreview()
                })
            }
        }

        fun rebuildGenderButtons() {
            genderRow.removeAllViews()
            Gender.values().forEach { g ->
                val active = (g == selectedGender)
                genderRow.addView(makeChoiceBtn(g.displayName, active) {
                    selectedGender = g
                    rebuildGenderButtons()
                    refreshPreview()
                })
            }
        }

        rebuildRaceButtons()
        rebuildGenderButtons()
        refreshPreview()

        rightCol.addView(raceInfo)
        rightCol.addView(blessingInfo, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })
        rightCol.addView(summaryInfo, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })

        val startBtn = Button(this).apply {
            text = Strings.t("enter_eldoria")
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(20, 24, 18))
            background = makePanelBg(Color.rgb(235, 190, 75), Color.rgb(255, 230, 140), 12f, 2)
            setPadding(24, 14, 24, 14)
            setOnClickListener {
                val heroName = nameInput.text.toString().trim().ifBlank { "Alden" }
                val (rolledBlessing, rolledCurse) = BlessingPool.rollOneBlessingAndCurse()
                val profile = CharacterProfile(
                    name = heroName,
                    race = selectedRace,
                    classPath = selectedClassPath,
                    blessing = rolledBlessing,
                    curse = rolledCurse,
                    gender = selectedGender
                )
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Destiny Sealed!")
                    .setMessage(
                        "Blessing [${rolledBlessing.rarity}]: ${rolledBlessing.name}\n" +
                        "-> ${rolledBlessing.potentialText}\n\n" +
                        "Debuff [${rolledCurse.severity}]: ${rolledCurse.name}\n" +
                        "-> ${rolledCurse.description}"
                    )
                    .setCancelable(false)
                    .setPositiveButton(Strings.t("enter_eldoria")) { _, _ ->
                        inGame = true
                        EldoriaAudio.engine.isCharCreator = false
                        setContentView(IntroCutsceneView(this@MainActivity, profile) {
                            val slotIdx = SaveSystem.findNextSlotForRace(this@MainActivity, profile.race)
                            setContentView(GameView(this@MainActivity, profile, introReward = true, saveSlotIndex = slotIdx))
                        })
                    }
                    .show()
            }
        }
        rightCol.addView(startBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 16 })

        setContentView(outer)
    }
}
