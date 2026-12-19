package com.zirakusa.nivel

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Coordinates2d
import com.google.ar.core.DepthPoint
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.Point
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableException
import com.zirakusa.nivel.data.Tape
import com.zirakusa.nivel.ui.ArState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * «Metro AR» (experimental): the camera through Google's ARCore, which follows the phone in space. Every frame the
 * cross in the middle is cast into the scene (ARCore depth when the phone has it, else the flat surfaces it found),
 * and the point and its distance go to [ArState]. Nothing is recorded or sent by Nivel; ARCore («Servicios de Google
 * Play para RA») is Google's and is governed by Google's privacy policy, as the page says.
 */
@Composable fun ArMetroView(state: ArState, modifier: Modifier = Modifier, onPhoto: (android.graphics.Bitmap) -> Unit = {}) {
    val activity = LocalContext.current.findActivity() ?: return
    val metro = remember { ArMetro(activity, state, onPhoto) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = remember {
        GLSurfaceView(activity).apply {
            preserveEGLContextOnPause = true
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            setRenderer(metro)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> metro.resume(view)
                Lifecycle.Event.ON_PAUSE -> metro.pause(view)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)   // a lifecycle already resumed sends ON_RESUME at once
        onDispose { lifecycle.removeObserver(observer); metro.pause(view); metro.close() }
    }
    AndroidView({ view }, modifier)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private class ArMetro(private val activity: Activity, private val state: ArState, private val onPhoto: (android.graphics.Bitmap) -> Unit) : GLSurfaceView.Renderer {
    /** The torch as ARCore was last told (ARCore holds the camera, so it lights the torch itself). */
    private var torchOn = false
    @Volatile private var session: Session? = null
    private var installAsked = false
    private var resumed = false
    private val background = Background()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var width = 0
    @Volatile private var height = 0
    @Volatile private var geometryChanged = true

    fun resume(view: GLSurfaceView) {
        if (resumed) return
        val s = session ?: open() ?: return
        try { s.resume() } catch (_: CameraNotAvailableException) { state.status = ArState.Status.FAILED; return }
        resumed = true
        geometryChanged = true
        view.onResume()
    }

    fun pause(view: GLSurfaceView) {
        if (!resumed) return
        resumed = false
        view.onPause()        // waits for the drawing thread, so the session is never used while it pauses
        session?.pause()
        state.stop()
    }

    fun close() { session?.close(); session = null; state.stop() }

    /** Asks for ARCore once (Google Play installs it) and opens a session with depth when the phone has it. */
    private fun open(): Session? = try {
        when (ArCoreApk.getInstance().requestInstall(activity, !installAsked)) {
            ArCoreApk.InstallStatus.INSTALL_REQUESTED -> { installAsked = true; state.status = ArState.Status.NEEDS_INSTALL; null }
            else -> Session(activity).also { s ->
                val depth = s.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
                s.configure(Config(s).apply {
                    depthMode = if (depth) Config.DepthMode.AUTOMATIC else Config.DepthMode.DISABLED
                    planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
                    focusMode = Config.FocusMode.AUTO
                    updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                })
                state.depth = depth
                state.status = ArState.Status.LOOK_AROUND
                session = s
            }
        }
    } catch (_: UnavailableException) {
        state.status = ArState.Status.UNSUPPORTED; null
    } catch (_: RuntimeException) {
        state.status = ArState.Status.FAILED; null
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        background.create()
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES20.glViewport(0, 0, w, h)
        width = w; height = h; geometryChanged = true
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val s = session ?: return
        if (width == 0 || height == 0) return
        try {
            if (geometryChanged) { s.setDisplayGeometry(rotation(), width, height); geometryChanged = false }
            s.setCameraTextureName(background.texture)
            if (state.torch != torchOn) {
                torchOn = state.torch
                runCatching { s.configure(s.config.apply { flashMode = if (torchOn) Config.FlashMode.TORCH else Config.FlashMode.OFF }) }
            }
            val frame = s.update()
            background.draw(frame)
            val cam = frame.camera
            val tracking = cam.trackingState == TrackingState.TRACKING
            var point: Tape.Point3? = null
            var metres: Double? = null
            var normal: Tape.Point3? = null
            if (tracking) {
                hit(frame, width / 2f, height / 2f)?.let { hit ->
                    val p = hit.hitPose
                    point = Tape.Point3(p.tx().toDouble(), p.ty().toDouble(), p.tz().toDouble())
                    metres = hit.distance.toDouble()
                    normal = p.yAxis.let { Tape.Point3(it[0].toDouble(), it[1].toDouble(), it[2].toDouble()) }
                }
                // Where the world lands on the screen, and the phone's position and direction (for heights and labels).
                val proj = FloatArray(16); val view = FloatArray(16); val vp = FloatArray(16)
                cam.getProjectionMatrix(proj, 0, 0.05f, 100f); cam.getViewMatrix(view, 0)
                android.opengl.Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
                val pose = cam.displayOrientedPose
                val z = pose.zAxis
                val position = Tape.Point3(pose.tx().toDouble(), pose.ty().toDouble(), pose.tz().toDouble())
                val looking = Tape.Point3(-z[0].toDouble(), -z[1].toDouble(), -z[2].toDouble())
                val w = width; val h = height
                main.post { state.onCamera(position, looking, vp, w, h) }
                state.dragAt?.let { (x, y) -> hit(frame, x, y)?.hitPose?.let { p ->
                    val to = Tape.Point3(p.tx().toDouble(), p.ty().toDouble(), p.tz().toDouble()); main.post { state.dragged(to) }
                } }
            }
            val failure = if (tracking) null else when (cam.trackingFailureReason) {
                com.google.ar.core.TrackingFailureReason.INSUFFICIENT_LIGHT -> ArState.Status.DARK
                com.google.ar.core.TrackingFailureReason.EXCESSIVE_MOTION -> ArState.Status.FAST
                com.google.ar.core.TrackingFailureReason.INSUFFICIENT_FEATURES -> ArState.Status.FEATURELESS
                else -> null
            }
            val found = point; val far = metres; val facing = normal
            // ARCore's light estimate (on by default): the picture's mean brightness, 0–1, for the «too dark» advice.
            val light = frame.lightEstimate.takeIf { it.state == com.google.ar.core.LightEstimate.State.VALID }?.pixelIntensity?.toDouble()
            main.post { state.onFrame(tracking, found, far, facing, failure, light) }
            if (state.captureAsked) { state.captureAsked = false; readPixels()?.let { main.post { onPhoto(it) } } }
        } catch (_: Exception) {
            main.post { state.status = ArState.Status.FAILED }
        }
    }

    /** The first believable surface at screen pixel ([x], [y]): ARCore depth, a found plane or a point with a normal. */
    private fun hit(frame: Frame, x: Float, y: Float) = frame.hitTest(x, y).firstOrNull { hit ->
        when (val t = hit.trackable) {
            is DepthPoint -> true
            is Plane -> t.trackingState == TrackingState.TRACKING && t.isPoseInPolygon(hit.hitPose)
            is Point -> t.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL
            else -> false
        }
    }

    /** «Captura»: the camera's picture as drawn this frame (OpenGL reads bottom-up, so it is flipped). */
    private fun readPixels(): android.graphics.Bitmap? = runCatching {
        val buffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        buffer.rewind()
        val upside = androidx.core.graphics.createBitmap(width, height)
        upside.copyPixelsFromBuffer(buffer)
        val flip = android.graphics.Matrix().apply { preScale(1f, -1f) }
        android.graphics.Bitmap.createBitmap(upside, 0, 0, width, height, flip, false).also { upside.recycle() }
    }.getOrNull()

    @Suppress("DEPRECATION") // display is API 30+; the window manager's default display works on every version.
    private fun rotation(): Int = if (Build.VERSION.SDK_INT >= 30) activity.display?.rotation ?: 0 else activity.windowManager.defaultDisplay.rotation
}

/** The camera's picture behind everything: ARCore's texture on a quad that fills the screen. */
private class Background {
    var texture = 0; private set
    private var program = 0
    private var position = 0
    private var coord = 0
    private val quad = floats(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
    private val uv = floats(FloatArray(8))

    fun create() {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        texture = ids[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        program = GLES20.glCreateProgram().also { p ->
            GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, VERTEX))
            GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT))
            GLES20.glLinkProgram(p)
        }
        position = GLES20.glGetAttribLocation(program, "a_Position")
        coord = GLES20.glGetAttribLocation(program, "a_TexCoord")
    }

    fun draw(frame: Frame) {
        if (frame.hasDisplayGeometryChanged()) {
            quad.position(0); uv.position(0)
            frame.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, quad, Coordinates2d.TEXTURE_NORMALIZED, uv)
        }
        if (frame.timestamp == 0L) return   // ARCore has no picture yet
        quad.position(0); uv.position(0)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture)
        GLES20.glUseProgram(program)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glVertexAttribPointer(coord, 2, GLES20.GL_FLOAT, false, 0, uv)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glEnableVertexAttribArray(coord)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(coord)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun shader(type: Int, code: String) = GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, code); GLES20.glCompileShader(it) }

    companion object {
        private fun floats(values: FloatArray): FloatBuffer =
            ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(values); position(0) }

        private const val VERTEX = """
            attribute vec4 a_Position;
            attribute vec2 a_TexCoord;
            varying vec2 v_TexCoord;
            void main() { gl_Position = a_Position; v_TexCoord = a_TexCoord; }
        """
        private const val FRAGMENT = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 v_TexCoord;
            uniform samplerExternalOES sTexture;
            void main() { gl_FragColor = texture2D(sTexture, v_TexCoord); }
        """
    }
}
