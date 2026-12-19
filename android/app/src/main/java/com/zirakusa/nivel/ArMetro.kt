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
@Composable fun ArMetroView(state: ArState, modifier: Modifier = Modifier) {
    val activity = LocalContext.current.findActivity() ?: return
    val metro = remember { ArMetro(activity, state) }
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

private class ArMetro(private val activity: Activity, private val state: ArState) : GLSurfaceView.Renderer {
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
            val frame = s.update()
            background.draw(frame)
            val tracking = frame.camera.trackingState == TrackingState.TRACKING
            var point: Tape.Point3? = null
            var metres: Double? = null
            if (tracking) {
                frame.hitTest(width / 2f, height / 2f).firstOrNull { hit ->
                    when (val t = hit.trackable) {
                        is DepthPoint -> true
                        is Plane -> t.trackingState == TrackingState.TRACKING && t.isPoseInPolygon(hit.hitPose)
                        is Point -> t.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL
                        else -> false
                    }
                }?.let { hit ->
                    val p = hit.hitPose
                    point = Tape.Point3(p.tx().toDouble(), p.ty().toDouble(), p.tz().toDouble())
                    metres = hit.distance.toDouble()
                }
            }
            val found = point; val far = metres
            main.post { state.onFrame(tracking, found, far) }
        } catch (_: Exception) {
            main.post { state.status = ArState.Status.FAILED }
        }
    }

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
