package com.eldoria.mmorpg

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.random.Random

class IntroCutsceneView(
    context: Context,
    private val profile: CharacterProfile,
    private val onComplete: () -> Unit
) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private var thread: Thread? = null
    @Volatile private var running = false

    private val roomBitmap: Bitmap
    private val animeGamerBitmap: Bitmap
    private val heroesMaleSheet: Bitmap
    private val heroesFemaleSheet: Bitmap
    private val darkNpcsVarietySheet: Bitmap
    private val captainRescuerBitmap: Bitmap
    private val heroSheet: Bitmap
    private val racesHeroSheet: Bitmap
    private val enemySheet: Bitmap
    private val tileset: Bitmap
    private val vfxSheet: Bitmap

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixelPaint = Paint().apply { isFilterBitmap = false }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }

    // Cutscene phases:
    // 0: Sitting at desk playing -> exhausted, head drops on desk
    // 1: Camera zooms onto PC screen -> ELDORIA Loading 99% -> 100%
    // 2: Sudden white flash
    // 3: Waking up lying in forest -> "Where am I?" (tap to continue)
    // 4: Monster ambushes -> Race Soldier rushes in & kills monster
    // 5: Conversation with Race Soldier (tap through lines)
    // 6: Black screen loading Race Town -> launches GameView
    private var phase = 0
    private var phaseTime = 0f
    private var dialogueIdx = 0
    private var waitingForTap = false
    private var monsterX = 0f
    private var soldierX = 0f
    private var monsterAlive = true
    private var slashTimer = 0f
    private var finished = false

    private val raceTownName: String = when (profile.race) {
        Race.HUMAN -> "Oakhaven"
        Race.ELF -> "Silverleaf"
        Race.ORC -> "Grimfort"
        Race.BEAST_HUMAN -> "Wildfang"
        Race.DWARF -> "Ironhold"
    }

    private val soldierName: String = when (profile.race) {
        Race.HUMAN -> "Captain Rowan (Human Knight)"
        Race.ELF -> "Warden Aelar (Elven Ranger)"
        Race.ORC -> "Vanguard Krag (Orc Guard)"
        Race.BEAST_HUMAN -> "Sentinel Fen (Beast-Human)"
        Race.DWARF -> "Ironbreaker Brom (Dwarf)"
    }

    private val soldierLines = listOf(
        soldierName to "Whoa, easy there! A monster nearly had you while you were unconscious!",
        profile.name to "Wait... you're a ${profile.race.displayName}?! What is this place... Eldoria?!",
        soldierName to "Aye, welcome to Eldoria! The wilds are dangerous. Come—I'll bring you to $raceTownName."
    )

    init {
        holder.addCallback(this)
        val opts = BitmapFactory.Options().apply { inScaled = false }
        roomBitmap = BitmapFactory.decodeResource(resources, R.drawable.intro_room_pc, opts)
        animeGamerBitmap = BitmapFactory.decodeResource(resources, R.drawable.intro_anime_gamer, opts)
        heroesMaleSheet = BitmapFactory.decodeResource(resources, R.drawable.heroes_male_sheet, opts)
        heroesFemaleSheet = BitmapFactory.decodeResource(resources, R.drawable.heroes_female_sheet, opts)
        darkNpcsVarietySheet = BitmapFactory.decodeResource(resources, R.drawable.dark_npcs_variety_sheet, opts)
        captainRescuerBitmap = BitmapFactory.decodeResource(resources, R.drawable.captain_rescuer, opts)
        heroSheet = BitmapFactory.decodeResource(resources, R.drawable.hero_sheet, opts)
        racesHeroSheet = BitmapFactory.decodeResource(resources, R.drawable.races_heroes_sheet, opts)
        enemySheet = BitmapFactory.decodeResource(resources, R.drawable.enemies_sheet, opts)
        tileset = BitmapFactory.decodeResource(resources, R.drawable.tileset, opts)
        vfxSheet = BitmapFactory.decodeResource(resources, R.drawable.vfx_sheet, opts)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true
        EldoriaAudio.engine.isMenu = true
        EldoriaAudio.engine.start()
        thread = Thread(this).also { it.start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        try { thread?.join(400) } catch (_: InterruptedException) {}
    }

    override fun run() {
        var last = System.nanoTime()
        while (running) {
            val now = System.nanoTime()
            val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = now
            update(dt)
            render()
            val frameMs = (System.nanoTime() - now) / 1_000_000L
            try { Thread.sleep((16L - frameMs).coerceIn(2L, 16L)) } catch (_: InterruptedException) {}
        }
    }

    private fun update(dt: Float) {
        if (finished) return
        phaseTime += dt
        if (slashTimer > 0f) slashTimer = (slashTimer - dt).coerceAtLeast(0f)

        when (phase) {
            0 -> {
                // Sitting & playing -> gets exhausted -> head drops on desk
                if (phaseTime >= 3.2f) {
                    phase = 1
                    phaseTime = 0f
                }
            }
            1 -> {
                // Camera zooms onto PC monitor (99% -> 100%)
                if (phaseTime >= 3.0f) {
                    phase = 2
                    phaseTime = 0f
                    EldoriaAudio.engine.playSfx("MAGIC")
                }
            }
            2 -> {
                // Sudden white flash
                if (phaseTime >= 1.1f) {
                    phase = 3
                    phaseTime = 0f
                    waitingForTap = true
                    EldoriaAudio.engine.isMenu = false
                }
            }
            4 -> {
                // Monster rushes in, then Race Soldier intercepts and kills it
                val w = width.toFloat().coerceAtLeast(1280f)
                if (phaseTime < 1.1f) {
                    monsterX = w * 0.85f - (phaseTime / 1.1f) * (w * 0.30f)
                    soldierX = -120f
                } else if (phaseTime < 1.85f) {
                    val rawT = ((phaseTime - 1.1f) / 0.75f).coerceIn(0f, 1f)
                    val t = 1f - (1f - rawT) * (1f - rawT) * (1f - rawT)
                    soldierX = w * 0.12f + t * (w * 0.36f)
                    if (t > 0.88f && monsterAlive) {
                        monsterAlive = false
                        slashTimer = 0.45f
                        EldoriaAudio.engine.playSfx("SLASH")
                        EldoriaAudio.engine.playSfx("HIT")
                    }
                } else {
                    phase = 5
                    phaseTime = 0f
                    dialogueIdx = 0
                    waitingForTap = true
                }
            }
            6 -> {
                // Black screen loading Race Town
                if (phaseTime >= 1.7f && !finished) {
                    finished = true
                    post { onComplete() }
                }
            }
        }
    }

    private fun render() {
        val canvas = holder.lockCanvas() ?: return
        try {
            val w = width.toFloat()
            val h = height.toFloat()
            canvas.drawColor(Color.BLACK)

            when (phase) {
                0, 1, 2 -> drawRoomScene(canvas, w, h)
                3, 4, 5 -> drawForestScene(canvas, w, h)
                6 -> drawTownLoadingScene(canvas, w, h)
            }

            // White flash overlay in Phase 2
            if (phase == 2) {
                val alpha = if (phaseTime < 0.35f) {
                    ((phaseTime / 0.35f) * 255).toInt().coerceIn(0, 255)
                } else {
                    (255 - ((phaseTime - 0.35f) / 0.75f) * 255).toInt().coerceIn(0, 255)
                }
                canvas.drawColor(Color.argb(alpha, 255, 255, 255))
            }

            // Skip button (top-right)
            if (phase < 6) {
                paint.color = Color.argb(150, 20, 26, 38)
                canvas.drawRoundRect(w - 150f, 22f, w - 24f, 68f, 10f, 10f, paint)
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 15f
                textPaint.color = Color.rgb(220, 230, 245)
                canvas.drawText("SKIP >>", w - 87f, 51f, textPaint)
            }
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun drawRoomScene(canvas: Canvas, w: Float, h: Float) {
        canvas.save()
        // Zoom toward CRT monitor on the right side of intro_room_pc.png during Phase 1/2
        val rawZoom = when (phase) {
            0 -> 0f
            1 -> (phaseTime / 1.6f).coerceIn(0f, 1f)
            else -> 1f
        }
        val zoomProgress = rawZoom * rawZoom * (3f - 2f * rawZoom)
        val scale = 1f + zoomProgress * 2.4f
        val pivotX = w * 0.785f
        val pivotY = h * 0.445f
        canvas.scale(scale, scale, pivotX, pivotY)

        val src = Rect(0, 0, roomBitmap.width, roomBitmap.height)
        val dst = RectF(0f, 0f, w, h)
        canvas.drawBitmap(roomBitmap, src, dst, pixelPaint)

        // Pixel character sitting in chair & slumping onto desk in Phase 0
        val headBob = if (phaseTime < 1.6f) kotlin.math.sin(phaseTime * 7f).toFloat() * 3f else 0f
        val slump = if (phaseTime >= 1.6f) ((phaseTime - 1.6f) / 0.8f).coerceIn(0f, 1f) else 0f
        val charCx = w * (0.695f + slump * 0.03f)
        val charCy = h * (0.56f + slump * 0.05f) + headBob

        canvas.save()
        canvas.rotate(slump * 28f, charCx, charCy)
        val gSrc = Rect(0, 0, animeGamerBitmap.width, animeGamerBitmap.height)
        val gDst = RectF(charCx - 64f, charCy - 68f, charCx + 64f, charCy + 60f)
        canvas.drawBitmap(animeGamerBitmap, gSrc, gDst, pixelPaint)
        canvas.restore()

        // Monitor screen overlay showing "ELDORIA" + 99% -> 100%
        val monLeft = w * 0.742f
        val monTop = h * 0.398f
        val monRight = w * 0.818f
        val monBottom = h * 0.478f
        paint.color = Color.rgb(12, 18, 34)
        canvas.drawRect(monLeft, monTop, monRight, monBottom, paint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 11f
        textPaint.color = Color.rgb(255, 215, 100)
        canvas.drawText("ELDORIA", (monLeft + monRight) / 2f, monTop + (monBottom - monTop) * 0.38f, textPaint)

        val pct = if (phase == 1 && phaseTime > 1.8f) 100 else 99
        val barL = monLeft + (monRight - monLeft) * 0.14f
        val barR = monRight - (monRight - monLeft) * 0.14f
        val barT = monTop + (monBottom - monTop) * 0.56f
        val barB = monTop + (monBottom - monTop) * 0.72f
        paint.color = Color.rgb(40, 50, 75)
        canvas.drawRect(barL, barT, barR, barB, paint)
        paint.color = if (pct == 100) Color.rgb(110, 255, 140) else Color.rgb(235, 190, 70)
        canvas.drawRect(barL, barT, barL + (barR - barL) * (pct / 100f), barB, paint)

        textPaint.textSize = 8f
        textPaint.color = Color.WHITE
        canvas.drawText("LOADING $pct%", (monLeft + monRight) / 2f, barB + 11f, textPaint)

        canvas.restore()

        // Subtitle caption in Phase 0
        if (phase == 0) {
            val caption = when {
                phaseTime < 1.6f -> "${profile.name}: Just one more quest before I sleep..."
                else -> "${profile.name}: *Yawn*... my eyes are so heavy... *thud*"
            }
            drawDialogueBox(canvas, w, h, profile.name, caption, showTapHint = false)
        } else if (phase == 1) {
            val pct = if (phaseTime > 1.8f) 100 else 99
            drawDialogueBox(canvas, w, h, "SYSTEM", "ELDORIA — Loading $pct%...", showTapHint = false)
        }
    }

    private fun drawForestScene(canvas: Canvas, w: Float, h: Float) {
        // Draw pixel forest clearing using tileset
        val tile = 64f
        val cols = (w / tile).toInt() + 2
        val rows = (h / tile).toInt() + 2
        val src = Rect()
        val dst = RectF()
        for (r in 0..rows) {
            for (c in 0..cols) {
                val isBorderTree = (r <= 1 || r >= rows - 2 || c <= 0 || c >= cols - 1) && !((c in cols / 2 - 1..cols / 2 + 1) && r >= rows - 2)
                val tid = when {
                    isBorderTree -> 11 // Forest tree
                    r == rows / 2 -> 2 // Dirt path
                    (r + c) % 5 == 0 -> 1 // Wildflowers
                    else -> 0 // Grass
                }
                src.set((tid % 8) * 32, (tid / 8) * 32, (tid % 8) * 32 + 32, (tid / 8) * 32 + 32)
                dst.set(c * tile, r * tile, (c + 1) * tile, (r + 1) * tile)
                canvas.drawBitmap(tileset, src, dst, pixelPaint)
            }
        }

        val heroX = w * 0.36f
        val heroY = h * 0.50f

        // Draw hero (lying down in Phase 3, standing up in Phase 4/5)
        canvas.save()
        if (phase == 3) {
            canvas.rotate(-90f, heroX, heroY)
        }
        drawRaceSprite(canvas, profile.race, heroX, heroY, 84f)
        canvas.restore()

        // Draw Monster in Phase 4 (or faint slash VFX)
        if (phase == 4 && monsterAlive) {
            val frame = ((phaseTime * 8f).toInt() % 4)
            src.set(frame * 64, 64, (frame + 1) * 64, 128) // Goblin sprite
            dst.set(monsterX - 42f, heroY - 42f, monsterX + 42f, heroY + 42f)
            canvas.drawBitmap(enemySheet, src, dst, pixelPaint)
        }
        if (slashTimer > 0f) {
            val vf = ((1f - slashTimer / 0.45f) * 4).toInt().coerceIn(0, 3)
            src.set(vf * 64, 0, (vf + 1) * 64, 64)
            dst.set(monsterX - 60f, heroY - 60f, monsterX + 60f, heroY + 60f)
            canvas.drawBitmap(vfxSheet, src, dst, pixelPaint)
        }

        // Floating forest fireflies for smooth atmospheric depth
        for (fIdx in 0..11) {
            val fx = ((fIdx * 137f + phaseTime * (14f + fIdx % 5 * 4f)) % w)
            val fy = h * 0.22f + (fIdx * 43f % (h * 0.52f)) + kotlin.math.sin(phaseTime * 2.5f + fIdx) * 10f
            paint.color = Color.argb(145, 220, 255, 140)
            canvas.drawCircle(fx, fy, 3.5f, paint)
        }

        // Draw Distinct Captain Rescuer in Phase 4 & 5
        if (phase >= 4 && soldierX > -60f) {
            val sx = if (phase == 5) w * 0.52f else soldierX
            val sBob = if (phase == 4 && monsterAlive) kotlin.math.sin(phaseTime * 18f) * 5f else kotlin.math.sin(phaseTime * 3f) * 2f
            drawSoldierSprite(canvas, profile.race, sx, heroY + sBob, 112f)
        }

        // Dialogue boxes
        when (phase) {
            3 -> drawDialogueBox(
                canvas, w, h,
                profile.name,
                "Ugh... my head hurts... Where am I?! This forest isn't my room!",
                showTapHint = true
            )
            4 -> drawDialogueBox(
                canvas, w, h,
                "AMBUSH!",
                if (monsterAlive) "A wild monster leaps from the trees!" else "$soldierName strikes the beast down!",
                showTapHint = false
            )
            5 -> {
                val (speaker, line) = soldierLines[dialogueIdx.coerceIn(0, soldierLines.lastIndex)]
                drawDialogueBox(canvas, w, h, speaker, line, showTapHint = true)
            }
        }
    }

    private fun drawRaceSprite(canvas: Canvas, race: Race, cx: Float, cy: Float, size: Float) {
        val sheet = if (profile.gender == Gender.FEMALE) heroesFemaleSheet else heroesMaleSheet
        val cell = ClassCatalog.heroSpriteCell(race, profile.classPath)
        val c = cell % 4
        val r = cell / 4
        val src = Rect(c * 256, r * 256, (c + 1) * 256, (r + 1) * 256)
        val dst = RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
        canvas.drawBitmap(sheet, src, dst, pixelPaint)
    }

    private fun drawSoldierSprite(canvas: Canvas, race: Race, cx: Float, cy: Float, size: Float) {
        val src = Rect(0, 0, captainRescuerBitmap.width, captainRescuerBitmap.height)
        val dst = RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
        canvas.drawBitmap(captainRescuerBitmap, src, dst, pixelPaint)
    }

    private fun drawTownLoadingScene(canvas: Canvas, w: Float, h: Float) {
        canvas.drawColor(Color.BLACK)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 28f
        textPaint.color = Color.rgb(255, 215, 105)
        canvas.drawText("Entering $raceTownName...", w / 2f, h / 2f - 16f, textPaint)

        textPaint.textSize = 15f
        textPaint.color = Color.rgb(185, 200, 225)
        canvas.drawText("$soldierName is escorting you inside the city walls", w / 2f, h / 2f + 22f, textPaint)

        val p = (phaseTime / 1.6f).coerceIn(0f, 1f)
        paint.color = Color.rgb(40, 48, 65)
        canvas.drawRoundRect(w / 2f - 180f, h / 2f + 48f, w / 2f + 180f, h / 2f + 62f, 6f, 6f, paint)
        paint.color = Color.rgb(235, 190, 75)
        canvas.drawRoundRect(w / 2f - 180f, h / 2f + 48f, w / 2f - 180f + 360f * p, h / 2f + 62f, 6f, 6f, paint)
    }

    private fun drawDialogueBox(canvas: Canvas, w: Float, h: Float, speaker: String, text: String, showTapHint: Boolean) {
        val left = 64f
        val right = w - 64f
        val bottom = h - 24f
        val top = h - 148f
        paint.color = Color.argb(225, 16, 22, 36)
        canvas.drawRoundRect(left, top, right, bottom, 16f, 16f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.rgb(215, 175, 85)
        canvas.drawRoundRect(left, top, right, bottom, 16f, 16f, paint)
        paint.style = Paint.Style.FILL

        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 18f
        textPaint.color = Color.rgb(255, 215, 100)
        canvas.drawText(speaker, left + 26f, top + 34f, textPaint)

        textPaint.textSize = 17f
        textPaint.color = Color.WHITE
        canvas.drawText(text, left + 26f, top + 72f, textPaint)

        if (showTapHint) {
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.textSize = 13f
            textPaint.color = Color.rgb(170, 200, 240)
            canvas.drawText("Tap anywhere to continue ▶", right - 24f, bottom - 16f, textPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val tx = event.x
            val ty = event.y
            // Skip button
            if (phase < 6 && tx >= width - 160f && ty <= 80f) {
                phase = 6
                phaseTime = 0f
                waitingForTap = false
                return true
            }
            if (phase == 3 && waitingForTap) {
                waitingForTap = false
                phase = 4
                phaseTime = 0f
                EldoriaAudio.engine.playSfx("MONSTER_GOBLIN")
                return true
            }
            if (phase == 5 && waitingForTap) {
                if (dialogueIdx < soldierLines.lastIndex) {
                    dialogueIdx++
                } else {
                    waitingForTap = false
                    phase = 6
                    phaseTime = 0f
                }
                return true
            }
        }
        return true
    }
}
