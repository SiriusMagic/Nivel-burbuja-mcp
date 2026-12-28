package com.zirakusa.nivel.lab

import android.content.Context
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.SurfaceHolder
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.createBitmap
import com.stone.wind.Banda
import com.stone.wind.Bloqueos
import com.stone.wind.CamaraQuieta
import com.stone.wind.Modo
import com.stone.wind.Resumen
import com.stone.wind.StoneWind

/**
 * «Ver el aire»: the back camera with everything automatic held still, and the engine that finds movements of hundredths
 * of a pixel in it. It draws straight on [SurfaceHolder] from the camera's thread; nothing is kept. Android 9 or newer.
 */
@RequiresApi(28)
class AirDesk(private val context: Context) : SurfaceHolder.Callback, AutoCloseable {
    var view by mutableStateOf(Modo.SUPERPUESTO)
    var band by mutableStateOf(Banda.CALOR); private set
    var zoom by mutableIntStateOf(1); private set
    /** Null while the camera measures the light and the focus. */
    var reading by mutableStateOf<Resumen?>(null); private set
    var locks by mutableStateOf<Bloqueos?>(null); private set
    var failed by mutableStateOf(false); private set
    /** The camera is too slow to see vibration (it needs more than 20 frames a second). */
    var tooSlow by mutableStateOf(false); private set

    private val main = Handler(Looper.getMainLooper())
    private var camera: CamaraQuieta? = null
    @Volatile private var engine: StoneWind? = null
    private var holder: SurfaceHolder? = null

    // Only the camera's thread touches these.
    private val picture = createBitmap(WIDTH, HEIGHT)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val turn = Matrix()
    private var told = 0L

    override fun surfaceCreated(h: SurfaceHolder) { holder = h; reopen() }
    override fun surfaceChanged(h: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
    override fun surfaceDestroyed(h: SurfaceHolder) { shut(); holder = null }
    override fun close() { shut(); holder = null }

    fun changeZoom(next: Int) { zoom = next; reopen() }
    fun changeBand(next: Banda) {
        tooSlow = false
        try { engine?.banda(next); band = next } catch (_: IllegalArgumentException) { tooSlow = true }
    }

    private fun shut() { camera?.close(); camera = null; engine?.close(); engine = null }   // closed the camera, no frame comes any more

    fun reopen() {
        shut()
        reading = null; locks = null; failed = false; tooSlow = false
        val target = holder ?: return
        lateinit var mine: CamaraQuieta
        mine = CamaraQuieta(context, WIDTH, HEIGHT, zoom.toFloat(),
            alBloquear = { b -> main.post { if (camera === mine) locks = b }
                // Too slow for vibration: it starts with heat instead of not starting.
                engine = runCatching { StoneWind(WIDTH, HEIGHT, b.fps.toFloat(), band) }.getOrElse {
                    main.post { if (camera === mine) { band = Banda.CALOR; tooSlow = true } }; StoneWind(WIDTH, HEIGHT, b.fps.toFloat(), Banda.CALOR) } },
            alFallar = { main.post { if (camera === mine) failed = true } }) { image ->
            val e = engine ?: return@CamaraQuieta
            val y = image.planes[0]
            val found = e.procesar(y.buffer, y.rowStride, image.timestamp, view) ?: return@CamaraQuieta
            e.rgba.rewind(); picture.copyPixelsFromBuffer(e.rgba)
            draw(target, mine.giroDelSensor)
            val now = SystemClock.elapsedRealtime()
            if (now - told > 250) { told = now; main.post { if (camera === mine) reading = found } }
        }
        camera = mine
        mine.abrir()
    }

    private fun draw(target: SurfaceHolder, degrees: Int) {
        val c = target.lockHardwareCanvas() ?: return
        try {
            val sideways = degrees % 180 != 0
            val scale = minOf(c.width / (if (sideways) HEIGHT else WIDTH).toFloat(), c.height / (if (sideways) WIDTH else HEIGHT).toFloat())
            turn.reset(); turn.postTranslate(-WIDTH / 2f, -HEIGHT / 2f); turn.postRotate(degrees.toFloat()); turn.postScale(scale, scale); turn.postTranslate(c.width / 2f, c.height / 2f)
            c.drawColor(Color.BLACK); c.drawBitmap(picture, turn, paint)
        } finally { target.unlockCanvasAndPost(c) }
    }

    private companion object { const val WIDTH = 640; const val HEIGHT = 480 }
}
