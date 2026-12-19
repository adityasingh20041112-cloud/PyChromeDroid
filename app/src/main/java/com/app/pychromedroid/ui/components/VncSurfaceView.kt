package com.app.pychromedroid.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.annotation.Keep

@Keep
class VncSurfaceView(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback {

    private var frameBitmap: Bitmap? = null
    private var touchListener: ((Int, Int, Int) -> Unit)? = null
    private var widthRatio = 1f
    private var heightRatio = 1f

    init {
        holder.addCallback(this)
        setOnTouchListener { _, event ->
            val mappedX = (event.x / width.coerceAtLeast(1) * 1080).toInt()
            val mappedY = (event.y / height.coerceAtLeast(1) * 1920).toInt()
            if (event.action == MotionEvent.ACTION_DOWN ||
                event.action == MotionEvent.ACTION_MOVE ||
                event.action == MotionEvent.ACTION_UP) {
                touchListener?.invoke(mappedX, mappedY, event.action)
            }
            true
        }
    }

    fun setTouchListener(listener: (Int, Int, Int) -> Unit) {
        touchListener = listener
    }

    fun renderFrame(bitmap: Bitmap) {
        frameBitmap = bitmap
        val canvas: Canvas = holder.lockCanvas() ?: return
        try {
            canvas.drawColor(0xFF1E1E1E)
            if (bitmap != null) {
                val src = android.graphics.Rect(0, 0, bitmap.width, bitmap.height)
                val dst = android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat())
                canvas.drawBitmap(bitmap, src, dst, null)
            }
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        // VNC client connection would be established here
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (width > 0 && height > 0) {
            widthRatio = 1080f / width
            heightRatio = 1920f / height
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        frameBitmap?.recycle()
        frameBitmap = null
    }
}
