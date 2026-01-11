package ru.rut.democamera

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class CameraGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint().apply {
        color = 0x80FFFFFF.toInt()
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }

    override fun onDraw(canvas: Canvas) { // ml7
        super.onDraw(canvas)

        val width = width.toFloat()
        val height = height.toFloat()

        val thirdWidth = width / 3
        val thirdHeight = height / 3

        canvas.drawLine(thirdWidth, 0f, thirdWidth, height, paint)
        canvas.drawLine(thirdWidth * 2, 0f, thirdWidth * 2, height, paint)

        canvas.drawLine(0f, thirdHeight, width, thirdHeight, paint)
        canvas.drawLine(0f, thirdHeight * 2, width, thirdHeight * 2, paint)
    }
}
