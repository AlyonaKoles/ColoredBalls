package ru.alyona.circles

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import kotlin.math.min
import kotlin.random.Random

class GameView(context: Context, private var restored: Bundle? = null) : View(context) {
    private data class Circle(val id: Int, var x: Float, var y: Float)

    private val colors = intArrayOf(0xfffd8875.toInt(), 0xffffc45e.toInt(),
        0xff75d7ac.toInt(), 0xff6dc9e7.toInt(), 0xffa89af4.toInt(), 0xffef9bd2.toInt())
    private val ink = 0xff202439.toInt()
    private val white = 0xfff8f6ef.toInt()
    private val muted = 0xffb6bbd1.toInt()
    private val circles = mutableListOf<Circle>()
    private val pocket = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bold = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private var target = -1
    private var unit = 1f
    private var radius = 1f
    private var fieldTop = 0f
    private var selected: Circle? = null
    private var pointer = -1
    private var offsetX = 0f
    private var offsetY = 0f
    private var startX = 0f
    private var startY = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w == 0 || h == 0) return
        unit = min(w / 360f, h / 420f)
        fieldTop = 80 * unit
        radius = 23 * unit
        pocket.set(w * .5f - 85 * unit, h - 89 * unit, w * .5f + 85 * unit, h - 17 * unit)
        val state = restored
        when {
            state != null -> {
                val ids = state.getIntArray("ids") ?: intArrayOf()
                val xs = state.getFloatArray("xs") ?: floatArrayOf()
                val ys = state.getFloatArray("ys") ?: floatArrayOf()
                ids.forEachIndexed { index, id -> circles.add(Circle(id, xs[index] * w, ys[index] * h)) }
                target = state.getInt("target")
                restored = null
            }
            oldw > 0 && oldh > 0 -> circles.forEach {
                it.x *= w.toFloat() / oldw
                it.y *= h.toFloat() / oldh
            }
            else -> newRound()
        }
        circles.forEach {
            it.x = it.x.coerceIn(radius, w - radius)
            it.y = it.y.coerceIn(fieldTop + radius, pocket.top - radius)
        }
        selected = null
        pointer = -1
    }

    fun saveRound() = restored ?: Bundle().apply {
        putIntArray("ids", circles.map { it.id }.toIntArray())
        putFloatArray("xs", circles.map { it.x / width }.toFloatArray())
        putFloatArray("ys", circles.map { it.y / height }.toFloatArray())
        putInt("target", target)
    }

    private fun newRound() {
        circles.clear()
        // В каждой ячейке своя случайная позиция. Между ячейками остаётся зазор.
        val cellWidth = width / 2f
        val cellHeight = (pocket.top - 10 * unit - fieldTop) / 3
        val margin = radius + 4 * unit
        colors.indices.shuffled().forEachIndexed { cell, id ->
            val x = cell % 2 * cellWidth + margin + Random.nextFloat() * (cellWidth - 2 * margin)
            val y = fieldTop + cell / 2 * cellHeight + margin + Random.nextFloat() * (cellHeight - 2 * margin)
            circles.add(Circle(id, x, y))
        }
        target = circles.random().id
        invalidate()
    }

    private fun label(canvas: Canvas, value: String, x: Float, y: Float, size: Float,
                      color: Int, align: Paint.Align = Paint.Align.LEFT, strong: Boolean = false) {
        paint.color = color
        paint.textAlign = align
        paint.textSize = size * unit
        paint.typeface = if (strong) bold else Typeface.DEFAULT
        canvas.drawText(value, x, y, paint)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(ink)
        label(canvas, "Цветные кружки", 18 * unit, 43 * unit, 27f, white, strong = true)
        label(canvas, "${colors.size - circles.size} / ${colors.size}", width - 18 * unit, 42 * unit,
            17f, muted, Paint.Align.RIGHT)
        paint.color = 0xff41465b.toInt()
        canvas.drawRect(18 * unit, 61 * unit, width - 18 * unit, 62 * unit, paint)
        if (circles.isEmpty()) {
            label(canvas, "Игра закончена", width / 2f, height * .48f, 29f, white, Paint.Align.CENTER, true)
            label(canvas, "Все шесть кружков собраны", width / 2f, height * .48f + 32 * unit,
                16f, muted, Paint.Align.CENTER)
        }
        paint.color = if (target >= 0) colors[target] else white
        canvas.drawRoundRect(pocket, 8 * unit, 8 * unit, paint)
        if (target < 0) label(canvas, "Играть ещё", pocket.centerX(), pocket.centerY() + 6 * unit, 18f, ink, Paint.Align.CENTER, true)
        for (ball in circles) {
            paint.color = colors[ball.id]
            canvas.drawCircle(ball.x, ball.y, radius, paint)
        }
    }

    private fun drag(x: Float, y: Float) {
        val ball = selected ?: return
        ball.x = (x + offsetX).coerceIn(radius, width - radius)
        ball.y = (y + offsetY).coerceIn(fieldTop + radius, height - radius)
        if (ball.id == target && pocket.contains(ball.x - radius, ball.y - radius,
                ball.x + radius, ball.y + radius)) {
            circles.remove(ball)
            selected = null
            target = circles.randomOrNull()?.id ?: -1
            if (target == -1) announceForAccessibility("Игра закончена")
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointer = event.getPointerId(0)
                startX = event.x
                startY = event.y
                selected = circles.lastOrNull {
                    val dx = it.x - startX
                    val dy = it.y - startY
                    dx * dx + dy * dy <= radius * radius
                }
                selected?.let {
                    // Сохраняем расстояние от пальца до центра на всё время жеста.
                    offsetX = it.x - startX
                    offsetY = it.y - startY
                    circles.remove(it)
                    circles.add(it)
                    invalidate()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointer)
                if (index >= 0) drag(event.getX(index), event.getY(index))
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                val i = event.actionIndex
                if (event.getPointerId(i) != pointer) return true
                val x = event.getX(i)
                val y = event.getY(i)
                val restart = circles.isEmpty() && pocket.contains(startX, startY) && pocket.contains(x, y)
                drag(x, y)
                selected?.let {
                    if (it.y + radius > pocket.top) {
                        it.x = startX + offsetX
                        it.y = startY + offsetY
                    }
                }
                selected = null
                pointer = -1
                if (restart) performClick()
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                selected = null
                pointer = -1
                invalidate()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (circles.isEmpty()) newRound()
        return true
    }
}
