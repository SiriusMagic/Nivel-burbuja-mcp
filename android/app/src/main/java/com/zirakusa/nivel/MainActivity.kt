package com.zirakusa.nivel

import com.zirakusa.familia.hub.HubAsk
import com.zirakusa.familia.hub.HubIpc
import android.Manifest
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.SideEffect
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import com.zirakusa.nivel.data.SharedValues
import com.zirakusa.nivel.mcp.McpMode
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.NivelApp
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.Tab
import com.zirakusa.nivel.ui.theme.LevelColors
import com.zirakusa.nivel.ui.theme.LevelTheme
import androidx.compose.ui.graphics.toArgb
import android.content.Context
import com.zirakusa.familia.Languages

/** Creates the state, feeds it the sensor while on screen, and does what the screens ask (torch, camera, beep, copy). */
class MainActivity : ComponentActivity() {
    /** Ajustes › Idioma (family module, as in Stone). */
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(Languages.wrap(newBase))

    private lateinit var state: LevelState
    private lateinit var sensor: TiltSensor
    private lateinit var heading: HeadingSensor
    private lateinit var torch: Torch
    private val beeper by lazy { Beeper() }
    private var refusals = 0
    private val camera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        state.cameraAllowed = granted
        if (!granted) refusals++
    }

    /** «Guardar como» (plan, CSV, PDF, photos): what to write waits here while Android's picker is open. One launcher per type. */
    private var toSave: ((java.io.OutputStream) -> Unit)? = null
    private val savers = listOf("image/png", "application/pdf", "image/svg+xml", "application/dxf", "text/csv").associateWith { mime ->
        registerForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
            val write = toSave ?: return@registerForActivityResult
            toSave = null
            if (uri == null) return@registerForActivityResult
            val ok = runCatching { contentResolver.openOutputStream(uri)?.use { write(it) } != null }.getOrDefault(false)
            toast(if (ok) R.string.file_saved else R.string.file_not_saved)
        }
    }

    /** Asks where to put [name] and writes it there. Herramientas has no internet: the person chooses the place. */
    private fun saveFile(name: String, mime: String, write: (java.io.OutputStream) -> Unit) {
        val launcher = savers[mime] ?: return
        toSave = write
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.ROOT).format(java.util.Date())
        launcher.launch(name.replace("{date}", stamp))
    }

    /** «Anotar foto»: a picture from the phone's photo picker (no permission) or a PDF from the files; kept in memory only. */
    private val pickPicture = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        closePdf()
        val bitmap = runCatching { Pictures.decode(this, uri) }.getOrNull()
        if (bitmap == null) toast(R.string.photo_not_opened) else state.photo.open(bitmap)
    }
    private var pdf: android.graphics.pdf.PdfRenderer? = null
    private var pdfFile: android.os.ParcelFileDescriptor? = null
    private val askNotices = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    /** So Arka can say it wants to connect again (Android 13+): asked once, when the person turns the connection on. */
    private fun askNotifications() {
        val values = SharedValues(this)
        if (android.os.Build.VERSION.SDK_INT < 33 || values.get("asked_notifications") != null) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        values.put("asked_notifications", "1")
        askNotices.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private val pickPdf = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        closePdf()
        runCatching {
            pdfFile = contentResolver.openFileDescriptor(uri, "r")
            pdf = android.graphics.pdf.PdfRenderer(pdfFile!!)
            showPdfPage(0)
        }.onFailure { closePdf(); toast(R.string.photo_not_opened) }
    }
    private fun showPdfPage(i: Int) {
        val r = pdf ?: return
        if (i !in 0 until r.pageCount) return
        state.photo.open(Pictures.page(r, i), r.pageCount, i)
    }
    private fun closePdf() { runCatching { pdf?.close(); pdfFile?.close() }; pdf = null; pdfFile = null }

    /** Metro AR › «Captura»: the camera's picture with the measures drawn on it, kept in «Capturas». */
    private fun onArPhoto(photo: android.graphics.Bitmap) {
        val ar = state.ar
        val picture = ArPaint.compose(photo, ar.drawing(state.lengthUnit, dots = false), resources.displayMetrics.density,
            LevelColors.Accent.toArgb())
        val name = CaptureFiles.save(this, picture)
        picture.recycle()
        if (name == null) { toast(R.string.file_not_saved); return }
        state.captures.addPhoto(name, ar.summaries(state.lengthUnit), System.currentTimeMillis(), state.captureFolder.takeIf { !state.captureBin })
        state.capturesChanged()
        toast(R.string.capture_saved)
    }

    /** «Capturas» › «Guardar PNG»: a copy of the picture where the person chooses. */
    private fun saveCapture(name: String) {
        val file = CaptureFiles.file(this, name) ?: return
        saveFile(name, "image/png") { out -> file.inputStream().use { it.copyTo(out) } }
    }

    /** Capturas › «Galería»: a copy in Pictures/Herramientas through MediaStore (Android 10+, no storage permission). */
    private fun saveToGallery(names: List<String>) {
        if (names.isEmpty()) return
        val saved = names.count(::toGallery)
        if (saved == names.size) toast(R.string.gallery_saved) else toast(R.string.file_not_saved)
    }

    private fun toGallery(name: String): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return false
        val file = CaptureFiles.file(this, name) ?: return false
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name)
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/Herramientas")
            put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
        }
        return runCatching {
            val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            contentResolver.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            true
        }.getOrDefault(false)
    }

    private fun copyText(text: String) {
        getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Herramientas", text))
        toast(R.string.copied)
    }

    private fun shareCapture(name: String) {
        val file = CaptureFiles.file(this, name) ?: return
        val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", file)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
    }

    /** Writes [name] in the app's cache (only the last one is kept) and opens Android's «Compartir» with it. */
    private fun shareFile(name: String, mime: String, write: (java.io.OutputStream) -> Unit) {
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.ROOT).format(java.util.Date())
        val uri = runCatching {
            val dir = java.io.File(cacheDir, "shared").apply { deleteRecursively(); mkdirs() }
            val file = java.io.File(dir, name.replace("{date}", stamp))
            file.outputStream().use(write)
            androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", file)
        }.getOrNull()
        if (uri == null) { toast(R.string.file_not_saved); return }
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppIcon.load(this)
        enableEdgeToEdge()
        state = LevelState(SharedValues(this), onLevel = { beeper.beep() })
        torch = Torch(this)
        @Suppress("DEPRECATION") // display is API 30+; the window manager's default display works on every version.
        heading = HeadingSensor(this) { h -> runOnUiThread { state.heading = h } }
        sensor = TiltSensor(this, { windowManager.defaultDisplay.rotation }) { x, y, z, r -> runOnUiThread { state.onGravity(x, y, z, r) } }
        McpMode.load(this)
        HubIpc.load(this)
        lifecycleScope.launch { snapshotFlow { HubIpc.enabled }.collect { if (it) askNotifications() } }
        if (savedInstanceState == null) handle(intent)
        // The bin empties itself: what has been there 30 days goes for good, pictures included.
        CaptureFiles.delete(this, state.captures.purge(System.currentTimeMillis())); state.capturesChanged()
        val actions = AppActions(hasFlash = torch.available, torch = ::setTorch, askCamera = ::askCamera, toast = ::toast,
            arOffered = arOffered(), labOffered = com.zirakusa.nivel.lab.LabEngine.offered, airOffered = com.zirakusa.nivel.lab.LabEngine.airOffered, saveFile = ::saveFile, shareFile = ::shareFile, thumbnail = { n, size -> CaptureFiles.thumbnail(this, n, size) },
            shareCapture = ::shareCapture, saveCapture = ::saveCapture, galleryOffered = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q, saveToGallery = ::saveToGallery, copy = ::copyText, deleteFiles = { CaptureFiles.delete(this, it) },
            pickPicture = { pickPicture.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            pickPdf = { pickPdf.launch(arrayOf("application/pdf")) }, pdfPage = ::showPdfPage)
        setContent {
            LevelTheme(state.themeMode, state.accent) {
                val light = LevelColors.isLight && state.tab != Tab.CAMERA
                val keepOn = state.keepScreenOn
                // The camera's preview needs the camera, so the flashlight goes off there.
                if (state.tab == Tab.CAMERA && state.torch) SideEffect { setTorch(false) }
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light }
                    if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                BackHandler(state.page != Page.MAIN || state.tab != Tab.HOME || state.build.query.isNotEmpty()) { state.back() }
                NivelApp(state, actions, arCamera = { ArMetroView(state.ar, it, ::onArPhoto) }) { CameraPreview(it) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        state.cameraAllowed = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        sensor.start()
        heading.start()
    }

    override fun onStop() {
        super.onStop()
        sensor.stop()
        heading.stop()
        if (state.torch) setTorch(false)
    }

    override fun onDestroy() { super.onDestroy(); beeper.release(); closePdf() }

    private fun setTorch(on: Boolean) { if (torch.set(on)) state.torch = on }

    /** Asks for the camera; after two refusals Android stops asking, so the app's page in the phone's settings opens. */
    private fun askCamera() {
        if (refusals >= 2) startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
        else camera.launch(Manifest.permission.CAMERA)
    }

    /** ARCore can run on this phone (or Google Play can install it); «unsupported» hides Metro AR. */
    private fun arOffered(): Boolean = runCatching {
        val a = com.google.ar.core.ArCoreApk.getInstance().checkAvailability(this)
        a != com.google.ar.core.ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE
    }.getOrDefault(false)

    private fun toast(text: Int) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }

    override fun onResume() { super.onResume(); HubIpc.refresh() }

    /**
     * Any app can open this screen with whatever it likes in its [intent]. Only one thing is read, and it just shows the
     * page of the connection with Arka. Nothing here takes a photo, deletes or shares. An order opened again from the
     * recent apps is an old one.
     */
    private fun handle(intent: Intent?) {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0 || !HubAsk.opens(intent)) return
        intent.removeExtra(HubAsk.OPEN)
        // Never away from Metro AR, a photo or a form being worked on.
        if (state.page == Page.MAIN && state.tab != Tab.CAMERA) { state.openHub = true; state.tab = Tab.SETTINGS }
    }
}
