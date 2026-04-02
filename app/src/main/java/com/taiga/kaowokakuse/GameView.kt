package com.taiga.kaowokakuse

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.random.Random

class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val bgPaint = Paint().apply { color = Color.parseColor("#FFF6E9") }
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFCC80") }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5D4037")
        style = Paint.Style.STROKE
        strokeWidth = 8f
    }
    private val fingerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#90CAF9") }
    private val fingerAuraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5590CAF9") }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#333333")
        textSize = 48f
    }
    private val dangerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D32F2F")
        textSize = 42f
    }

    private var faceX = 300f
    private var faceY = 300f
    private var faceRadius = 90f
    private var faceVx = 8f
    private var faceVy = 7f

    private var fingerX = 500f
    private var fingerY = 1000f
    private var fingerRadius = 110f
    private var touching = false

    private var score = 0f
    private var level = 1
    private var misses = 0
    private val maxMisses = 100

    private var lastFrameTime = SystemClock.elapsedRealtime()
    private var levelTimer = 0f
    private var stopSkillTimer = 0f
    private var rangeSkillTimer = 0f
    private var burstTimer = 0f
    private var decoyTimer = 0f
    private var decoyActive = false
    private var decoyX = 0f
    private var decoyY = 0f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        update()

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        if (decoyActive) {
            drawFace(canvas, decoyX, decoyY, faceRadius * 0.8f, 0.65f)
        }
        drawFace(canvas, faceX, faceY, faceRadius, 1f)

        canvas.drawCircle(fingerX, fingerY, fingerRadius * currentFingerScale(), fingerAuraPaint)
        canvas.drawCircle(fingerX, fingerY, fingerRadius * 0.55f, fingerPaint)

        canvas.drawText("Score: ${score.toInt()}", 32f, 64f, textPaint)
        canvas.drawText("Level: $level", 32f, 124f, textPaint)
        canvas.drawText("Miss: $misses / $maxMisses", 32f, 184f, dangerPaint)
        canvas.drawText("Tap left: 範囲拡大 / Tap right: 顔停止", 32f, height - 48f, textPaint)

        invalidate()
    }

    private fun drawFace(canvas: Canvas, x: Float, y: Float, radius: Float, alphaScale: Float) {
        facePaint.alpha = (255 * alphaScale).toInt()
        eyePaint.alpha = (255 * alphaScale).toInt()
        mouthPaint.alpha = (255 * alphaScale).toInt()

        canvas.drawCircle(x, y, radius, facePaint)
        canvas.drawCircle(x - radius * 0.35f, y - radius * 0.2f, radius * 0.12f, eyePaint)
        canvas.drawCircle(x + radius * 0.35f, y - radius * 0.2f, radius * 0.12f, eyePaint)
        val mouthRect = RectF(x - radius * 0.4f, y - radius * 0.05f, x + radius * 0.4f, y + radius * 0.45f)
        canvas.drawArc(mouthRect, 20f, 140f, false, mouthPaint)
    }

    private fun update() {
        val now = SystemClock.elapsedRealtime()
        val dt = ((now - lastFrameTime).coerceAtMost(33)).toFloat() / 16.6667f
        lastFrameTime = now

        if (width == 0 || height == 0) return

        levelTimer += dt
        if (levelTimer > 360f) {
            levelTimer = 0f
            level++
            faceVx *= 1.08f
            faceVy *= 1.08f
        }

        if (rangeSkillTimer > 0f) rangeSkillTimer -= dt
        if (stopSkillTimer > 0f) stopSkillTimer -= dt
        if (burstTimer > 0f) burstTimer -= dt
        if (decoyTimer > 0f) {
            decoyTimer -= dt
        } else {
            decoyActive = false
        }

        if (level >= 2 && Random.nextFloat() < 0.01f * dt) {
            burstTimer = 25f
        }
        if (level >= 3 && !decoyActive && Random.nextFloat() < 0.004f * dt) {
            decoyActive = true
            decoyTimer = 120f
            decoyX = Random.nextInt(faceRadius.toInt(), (width - faceRadius).toInt()).toFloat()
            decoyY = Random.nextInt((faceRadius * 2).toInt(), (height - faceRadius * 2).toInt()).toFloat()
        }

        if (stopSkillTimer <= 0f) {
            val speedMultiplier = if (burstTimer > 0f) 2.4f else 1f
            faceX += faceVx * speedMultiplier * dt
            faceY += faceVy * speedMultiplier * dt
        }

        if (faceX < faceRadius || faceX > width - faceRadius) {
            faceVx *= -1
            faceX = faceX.coerceIn(faceRadius, width - faceRadius)
        }
        if (faceY < faceRadius + 120f || faceY > height - faceRadius - 120f) {
            faceVy *= -1
            faceY = faceY.coerceIn(faceRadius + 120f, height - faceRadius - 120f)
        }

        if (Random.nextFloat() < 0.01f * dt * level.coerceAtMost(6)) {
            faceVx = randomVelocity(faceVx)
            faceVy = randomVelocity(faceVy)
        }

        val covered = isCovered(faceX, faceY, faceRadius * 0.45f)
        if (covered) {
            score += 1.4f * dt * level
        } else {
            misses += (1f * dt).toInt().coerceAtLeast(if (dt > 0.9f) 1 else 0)
        }

        if (misses >= maxMisses) {
            resetGame()
        }
    }

    private fun currentFingerScale(): Float = if (rangeSkillTimer > 0f) 1.6f else 1f

    private fun isCovered(x: Float, y: Float, radius: Float): Boolean {
        val distance = hypot((fingerX - x).toDouble(), (fingerY - y).toDouble()).toFloat()
        return distance <= fingerRadius * currentFingerScale() - radius * 0.3f
    }

    private fun randomVelocity(base: Float): Float {
        val sign = if (Random.nextBoolean()) 1 else -1
        val magnitude = Random.nextInt(6, 14 + level).toFloat()
        return sign * magnitude * if (base < 0) -1 else 1
    }

    private fun resetGame() {
        score = 0f
        level = 1
        misses = 0
        faceX = width * 0.5f
        faceY = height * 0.35f
        faceVx = 8f
        faceVy = 7f
        rangeSkillTimer = 0f
        stopSkillTimer = 0f
        burstTimer = 0f
        decoyTimer = 0f
        decoyActive = false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (event.y > height * 0.82f) {
                    if (event.x < width / 2f) {
                        rangeSkillTimer = 180f
                    } else {
                        stopSkillTimer = 90f
                    }
                } else {
                    touching = true
                    fingerX = event.x
                    fingerY = event.y
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touching = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
