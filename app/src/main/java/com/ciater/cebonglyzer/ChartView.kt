package com.ciater.cebonglyzer

import android.content.Context
import android.graphics.*
import android.view.View

val PASTEL = intArrayOf(0xFF92A8D1.toInt(), 0xFFF7CAC9.toInt(), 0xFFA0DAA9.toInt(),
    0xFFD2C4D6.toInt(), 0xFFFAE199.toInt())

class ChartView(c: Context) : View(c) {
    private var aps = listOf<Ap>()
    private var band = Band.G24
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dp = resources.displayMetrics.density

    fun show(b: Band, list: List<Ap>) { band = b; aps = list; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val base = height - 20 * dp
        fun x(f: Int) = (f - band.axis.first) * width.toFloat() / (band.axis.last - band.axis.first)
        fun y(level: Int) = base - (level.coerceIn(-100, -20) + 100) / 80f * (base - 16 * dp)
        paint.textSize = 10 * dp
        paint.style = Paint.Style.FILL
        paint.color = Color.GRAY
        canvas.drawLine(0f, base, width.toFloat(), base, paint)
        for (i in 0..4) {
            val f = band.axis.first + (band.axis.last - band.axis.first) * (2 * i + 1) / 10
            canvas.drawText("$f", x(f) - 12 * dp, height - 6 * dp, paint)
        }
        aps.forEachIndexed { i, ap ->
            paint.color = PASTEL[i % PASTEL.size]
            val top = y(ap.level)
            val path = Path().apply {
                moveTo(x(ap.center - ap.width / 2), base)
                quadTo(x(ap.center), 2 * top - base, x(ap.center + ap.width / 2), base)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2 * dp
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
            if (i < 6) canvas.drawText(ap.name.take(14), x(ap.center) - 20 * dp, top - 3 * dp, paint)
        }
    }
}
