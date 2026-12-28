package com.zirakusa.nivel.mcp

import android.content.Context
import androidx.core.content.edit
import com.zirakusa.nivel.BuildConfig
import com.zirakusa.nivel.data.MeasurementStore
import com.zirakusa.nivel.data.Reading
import com.zirakusa.nivel.data.Settings
import com.zirakusa.nivel.data.SharedValues

/**
 * This app's tools for Arka (Gateway Hub), answered on the phone over Android IPC only (FAMILIA.md §3): no server, port,
 * relay or stored token. [HubLinkProvider] (module `familia` › hub) checks it is Arka, the switch and the signature.
 */
object McpMode {

    private var prefs: android.content.SharedPreferences? = null
    /** The handler's key, made fresh in memory each start: it never leaves the app (Arka is checked by `familia` › hub). */
    private val token = Token(Token.secret())

    fun load(context: Context) {
        if (prefs != null) return
        val app = context.applicationContext
        val p = app.getSharedPreferences("mcp", Context.MODE_PRIVATE)
        prefs = p
        // The old Modo MCP kept a hub token, the relay key and the device id here: gone with it.
        p.edit { listOf("arka", "relay", "device", "redirect", "tokens", "enabled").forEach(::remove) }
        data = LiveData(SharedValues(app), com.zirakusa.nivel.data.ShakeEvents(com.zirakusa.nivel.lab.ShakeService.dir(app)))
    }

    private var data: LevelData? = null

    /** One JSON-RPC request from Arka (through [HubLinkProvider]). Null before [load]. */
    fun local(body: String): String? {
        val d = data ?: return null
        return kotlinx.coroutines.runBlocking {
            McpHandler({ listOf(token) }, d, BuildConfig.VERSION_NAME).handle("POST", "/mcp", mapOf("Authorization" to "Bearer ${token.secret}"), emptyMap(), body).body
        }
    }

}

/** The latest sensor reading, written by the level screen while it measures and read by the tools from the relay's threads. */
object LiveReading {
    @Volatile var latest: Reading? = null
    /** Metro AR, while its page is open; null otherwise. */
    @Volatile var ar: com.zirakusa.nivel.data.Tape.Live? = null
    /** Metro AR's shapes, while its page is open; null otherwise. */
    @Volatile var shapes: com.zirakusa.nivel.data.ArLive? = null
    /** «Anotar foto o PDF»: the open picture's notes (never its pixels); null when none is open. */
    @Volatile var photo: com.zirakusa.nivel.data.PhotoScale.Sheet? = null
}

/** The real data for the tools: the live sensor and the settings and measurements the screens keep in the same preferences. */
class LiveData(values: com.zirakusa.nivel.data.KeyValues, private val events: com.zirakusa.nivel.data.ShakeEvents) : LevelData {
    private val settings = Settings(values)
    private val store = MeasurementStore(values)
    private val plans = com.zirakusa.nivel.data.SavedPlanStore(values)
    override fun reading() = LiveReading.latest
    override fun arTape() = LiveReading.ar
    override fun annotations() = LiveReading.photo
    override fun plans() = plans.list()
    override fun calibration() = settings.calibration
    override fun unit() = settings.unit
    override fun phoneHeight() = settings.phoneHeight
    override fun ceilingHeight() = settings.ceilingHeight
    override fun measurements() = store.list()
    override fun lengthUnit() = settings.lengthUnit
    override fun arShapes() = LiveReading.shapes
    private val captureStore = com.zirakusa.nivel.data.CaptureStore(values)
    private val formStore = com.zirakusa.nivel.data.FormStore(values)
    override fun captures() = captureStore.all()
    override fun forms() = formStore.list()
    private val emt = com.zirakusa.nivel.data.EmtStore(values)
    private val materialStore = com.zirakusa.nivel.data.MaterialStore(values)
    private val projectStore = com.zirakusa.nivel.data.ProjectStore(values)
    override fun bender(size: com.zirakusa.nivel.data.Emt.Size) = emt.bender(size)
    override fun emtRoutes() = emt.list()
    override fun materials() = materialStore.list()
    override fun projects() = projectStore.list()
    override fun shakes() = events
    override fun shakeWatch() = com.zirakusa.nivel.lab.ShakeService.run { if (current.value != null) saved.value else null }
}
