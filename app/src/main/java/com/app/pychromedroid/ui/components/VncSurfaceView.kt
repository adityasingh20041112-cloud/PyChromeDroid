package com.app.pychromedroid.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.annotation.Keep
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue

@Keep
class VncSurfaceView(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback {

    private var frameBitmap: Bitmap? = null
    private var fbWidth = 720
    private var fbHeight = 1280
    @Volatile
    private var running = false
    private var clientThread: Thread? = null
    private val pointerQueue = LinkedBlockingQueue<Triple<Int, Int, Int>>()

    private val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.LTGRAY
        textSize = 36f
        textAlign = Paint.Align.CENTER
    }

    init {
        holder.addCallback(this)
        setOnTouchListener { _, event ->
            val mappedX = (event.x / width.coerceAtLeast(1) * fbWidth).toInt().coerceIn(0, fbWidth - 1)
            val mappedY = (event.y / height.coerceAtLeast(1) * fbHeight).toInt().coerceIn(0, fbHeight - 1)
            when (event.action) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> pointerQueue.offer(Triple(1, mappedX, mappedY))
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pointerQueue.offer(Triple(0, mappedX, mappedY))
            }
            true
        }
    }

    private fun drawStatus(text: String) {
        val canvas: Canvas = holder.lockCanvas() ?: return
        try {
            canvas.drawColor(Color.parseColor("#0D1117"))
            canvas.drawText(text, width / 2f, height / 2f, statusPaint)
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun renderBitmap(bitmap: Bitmap) {
        val canvas: Canvas = holder.lockCanvas() ?: return
        try {
            canvas.drawColor(Color.BLACK)
            val src = Rect(0, 0, bitmap.width, bitmap.height)
            val dst = RectF(0f, 0f, width.toFloat(), height.toFloat())
            canvas.drawBitmap(bitmap, src, dst, null)
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true
        drawStatus("Display ready — tap Start Browser")
        clientThread = Thread { runVncLoop() }.apply { start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        clientThread?.interrupt()
        clientThread = null
        frameBitmap?.recycle()
        frameBitmap = null
    }

    private fun runVncLoop() {
        while (running) {
            try {
                Socket("127.0.0.1", 5900).use { socket ->
                    socket.soTimeout = 5000
                    val inp = DataInputStream(socket.getInputStream())
                    val out = DataOutputStream(socket.getOutputStream())

                    val ver = ByteArray(12)
                    inp.readFully(ver)
                    out.write("RFB 003.008\n".toByteArray(Charsets.US_ASCII))
                    out.flush()

                    val numSec = inp.readUnsignedByte()
                    if (numSec == 0) return@use
                    val secTypes = ByteArray(numSec)
                    inp.readFully(secTypes)
                    out.writeByte(1) // None
                    out.flush()

                    if (inp.readInt() != 0) return@use

                    out.writeByte(1) // shared
                    out.flush()

                    fbWidth = inp.readUnsignedShort()
                    fbHeight = inp.readUnsignedShort()
                    inp.readFully(ByteArray(16))
                    val nameLen = inp.readInt()
                    if (nameLen > 0) inp.readFully(ByteArray(nameLen))

                    // SetPixelFormat: 32bpp little-endian BGRA
                    out.writeByte(0)
                    out.write(byteArrayOf(0, 0, 0))
                    out.writeByte(32)
                    out.writeByte(24)
                    out.writeByte(0)
                    out.writeByte(1)
                    out.writeShort(255)
                    out.writeShort(255)
                    out.writeShort(255)
                    out.writeByte(16)
                    out.writeByte(8)
                    out.writeByte(0)
                    out.write(byteArrayOf(0, 0, 0))

                    // SetEncodings: Raw (0)
                    out.writeByte(2)
                    out.writeByte(0)
                    out.writeShort(1)
                    out.writeInt(0)
                    out.flush()

                    val bmp = Bitmap.createBitmap(fbWidth, fbHeight, Bitmap.Config.ARGB_8888)
                    frameBitmap = bmp
                    val pixels = IntArray(fbWidth * fbHeight)
                    var firstFrame = true

                    while (running) {
                        while (true) {
                            val ptr = pointerQueue.poll() ?: break
                            out.writeByte(5)
                            out.writeByte(ptr.first)
                            out.writeShort(ptr.second)
                            out.writeShort(ptr.third)
                        }

                        out.writeByte(3)
                        out.writeByte(if (firstFrame) 0 else 1)
                        firstFrame = false
                        out.writeShort(0)
                        out.writeShort(0)
                        out.writeShort(fbWidth)
                        out.writeShort(fbHeight)
                        out.flush()

                        when (inp.readUnsignedByte()) {
                            0 -> { // FramebufferUpdate
                                inp.readUnsignedByte()
                                val numRects = inp.readUnsignedShort()
                                for (r in 0 until numRects) {
                                    val rx = inp.readUnsignedShort()
                                    val ry = inp.readUnsignedShort()
                                    val rw = inp.readUnsignedShort()
                                    val rh = inp.readUnsignedShort()
                                    val enc = inp.readInt()
                                    if (enc == 0) {
                                        val buf = ByteArray(rw * rh * 4)
                                        inp.readFully(buf)
                                        var i = 0
                                        for (row in 0 until rh) {
                                            val dstRow = (ry + row) * fbWidth + rx
                                            for (col in 0 until rw) {
                                                val b = buf[i].toInt() and 0xFF
                                                val g = buf[i + 1].toInt() and 0xFF
                                                val red = buf[i + 2].toInt() and 0xFF
                                                pixels[dstRow + col] = (0xFF shl 24) or (red shl 16) or (g shl 8) or b
                                                i += 4
                                            }
                                        }
                                    }
                                }
                                bmp.setPixels(pixels, 0, fbWidth, 0, 0, fbWidth, fbHeight)
                                renderBitmap(bmp)
                            }
                            1 -> { // SetColourMapEntries
                                inp.readUnsignedByte()
                                inp.readUnsignedShort()
                                val numColors = inp.readUnsignedShort()
                                inp.readFully(ByteArray(numColors * 6))
                            }
                            2 -> { /* Bell */ }
                            3 -> { // ServerCutText
                                inp.readFully(ByteArray(3))
                                val len = inp.readInt()
                                if (len > 0) inp.readFully(ByteArray(len))
                            }
                        }
                        Thread.sleep(80)
                    }
                }
            } catch (_: Exception) {
                if (running) drawStatus("Display offline — tap Start Browser")
                try {
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
    }
}
