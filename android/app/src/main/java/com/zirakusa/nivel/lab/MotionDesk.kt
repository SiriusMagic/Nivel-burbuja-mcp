package com.zirakusa.nivel.lab

import android.content.Context
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import com.zirakusa.nivel.data.MotionPoint
import com.zirakusa.nivel.data.MotionResult
import com.zirakusa.stone.phys.LectorVideo
import com.zirakusa.stone.phys.Recuadro
import com.zirakusa.stone.phys.rastrear
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What moves in the video, so the right law is fitted to it. */
enum class MotionKind { FALL, CART, PENDULUM }

/** A video ready to mark: its first frame. [sample]: the one the app brings, with its marks already set. */
class MotionVideo(internal val reader: LectorVideo?, val frame: ImageBitmap, val sample: Boolean)

/** «Movimiento en video»: reads a video the person picks (never copied nor kept) and follows one thing in it. */
class MotionDesk(private val context: Context) {
    suspend fun open(uri: Uri): MotionVideo? = load(uri, false)
    suspend fun sample(): MotionVideo? = load("android.resource://${context.packageName}/${com.zirakusa.laboratorio.R.raw.lab_ejemplo}".toUri(), true)

    private suspend fun load(uri: Uri, sample: Boolean): MotionVideo? = withContext(Dispatchers.Default) {
        runCatching { LectorVideo(context.applicationContext, uri).let { MotionVideo(it, it.primero().asImageBitmap(), sample) } }.getOrNull()
    }

    /**
     * Follows what is at [centre] ([width] × [height] pixels of the frame), where a pixel is [scale] metres. Null when it
     * is lost at once or its path does not fit [kind]. [length]: the pendulum's, measured with a tape (null: from its arc).
     */
    suspend fun measure(video: MotionVideo, centre: Offset, width: Float, height: Float, scale: Double, kind: MotionKind, length: Double?): MotionResult? =
        withContext(Dispatchers.Default) {
            runCatching {
                val box = Recuadro((centre.x - width / 2).toDouble(), (centre.y - height / 2).toDouble(), width.toDouble(), height.toDouble())
                val path = rastrear(video.reader!!, box, scale, kind == MotionKind.CART)
                val points = runCatching { path.estados(7) }.getOrDefault(emptyList()).map { MotionPoint(it.t, it.x, it.y, it.vx, it.vy, it.ay, it.borde) }
                if (kind == MotionKind.PENDULUM) path.pendulo(length).let { MotionResult(it.g, 2 * it.error, it.periodo, it.largo, points) }
                else path.caida().let { MotionResult(it.modulo, 2 * it.error, null, null, points) }
            }.getOrNull()?.takeIf { it.gravity.isFinite() && it.error.isFinite() }
        }
}
