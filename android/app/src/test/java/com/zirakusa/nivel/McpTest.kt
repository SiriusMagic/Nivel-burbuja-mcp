package com.zirakusa.nivel

import com.zirakusa.nivel.data.Forms
import com.zirakusa.nivel.data.Measurement
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.Reading
import com.zirakusa.nivel.data.SavedPlans
import com.zirakusa.nivel.data.SlopeUnit
import com.zirakusa.nivel.data.Tilt
import com.zirakusa.nivel.mcp.Access
import com.zirakusa.nivel.mcp.LevelData
import com.zirakusa.nivel.mcp.McpHandler
import com.zirakusa.nivel.mcp.Token
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Nivel's MCP: tools list, good calls, bad arguments, unknown tool and no reading, wrong tokens, hub link. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class McpTest {
    private val data = object : LevelData {
        var reading: Reading? = Reading(Tilt(3.3, 1.0), 9_000)
        var calibration = Tilt(0.5, -0.5)
        var saved = listOf(Measurement(2, Mode.PLUMB, -0.9, 0.0, 1_763_600_000_000), Measurement(1, Mode.LEVEL, 2.8, 1.5, 1_763_500_000_000))
        override fun reading() = reading
        override fun calibration() = calibration
        override fun unit() = SlopeUnit.DEGREES
        override fun measurements() = saved
        override fun phoneHeight() = 1.4
        var ar: com.zirakusa.nivel.data.Tape.Live? = null
        override fun arTape() = ar
        override fun now() = 10_000L
        var shapes: com.zirakusa.nivel.data.ArLive? = null
        override fun arShapes() = shapes
        var library = emptyList<com.zirakusa.nivel.data.CaptureStore.Entry>()
        override fun captures() = library
        var sheets = emptyList<com.zirakusa.nivel.data.Forms.Form>()
        override fun forms() = sheets
        var length = com.zirakusa.nivel.data.LengthUnit.M
        override fun lengthUnit() = length
        var photo: com.zirakusa.nivel.data.PhotoScale.Sheet? = null
        override fun annotations() = photo
        var kept = emptyList<com.zirakusa.nivel.data.SavedPlans.Entry>()
        override fun plans() = kept
        var emt = emptyList<com.zirakusa.nivel.data.EmtStore.Saved>()
        override fun emtRoutes() = emt
        var shopping = emptyList<com.zirakusa.nivel.data.MaterialStore.Item>()
        override fun materials() = shopping
        var groups = emptyList<com.zirakusa.nivel.data.ProjectStore.Project>()
        override fun projects() = groups
        var events = com.zirakusa.nivel.data.ShakeEvents(java.io.File(""))
        override fun shakes() = events
        var watching: Int? = null
        override fun shakeWatch() = watching
    }
    private val reader = Token("niv_" + "r".repeat(40), Access.READ)
    private val handler = McpHandler({ listOf(reader) }, data, "0.1.0")

    private fun rpc(token: Token, method: String, params: JSONObject = JSONObject()) = runBlocking {
        JSONObject(handler.handle("POST", "/mcp", mapOf("Authorization" to "Bearer ${token.secret}"), emptyMap(),
            JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method).put("params", params).toString()).body).getJSONObject("result")
    }
    private fun tool(name: String, args: JSONObject) = rpc(reader, "tools/call", JSONObject().put("name", name).put("arguments", args))
    private fun ok(name: String, args: JSONObject = JSONObject()) =
        tool(name, args).also { assertFalse(it.toString(), it.optBoolean("isError")) }.getJSONObject("structuredContent")
    private fun code(name: String, args: JSONObject = JSONObject()) = tool(name, args).also { assertTrue(it.optBoolean("isError")) }
        .getJSONObject("structuredContent").getJSONObject("error").getString("code")

    /** Names, notes and answers people type leave without keys; measures and usual names leave whole. */
    @Test fun whatIsTypedLeavesWithoutKeys() {
        val key = "clave 48392017"; val ref = { k: com.zirakusa.nivel.data.ProjectStore.Kind, id: Long -> com.zirakusa.nivel.data.ProjectStore.Ref(k, id) }
        data.library = listOf(com.zirakusa.nivel.data.CaptureStore.Entry(1, "Portón $key", "a.png", null, 1, 1, measures = listOf("Línea: 12345,67 m")))
        data.sheets = listOf(Forms.Form(1, "Casa $key", listOf(Forms.Field("ancho", "Ancho", Forms.Type.NUMBER, note = "Alarma: $key"), Forms.Field("nota", "Nota", Forms.Type.TEXT)),
            listOf(mapOf("ancho" to "483920", "nota" to "Entrar con $key")), 1, cover = "Obra $key", conclusion = key))
        data.kept = listOf(com.zirakusa.nivel.data.SavedPlans.Entry(1, "Mesa $key", com.zirakusa.nivel.data.SavedPlans.Kind.BOARDS,
            com.zirakusa.nivel.data.SavedPlans.Inputs(stock = "2440", rows = listOf(com.zirakusa.nivel.data.SavedPlans.Row("500", label = "Pata $key"))), 1))
        data.shopping = listOf(com.zirakusa.nivel.data.MaterialStore.Item(1, "Cable $key", "3", false, from = "Tienda $key"))
        data.groups = listOf(com.zirakusa.nivel.data.ProjectStore.Project(1, "Casa $key", setOf(ref(com.zirakusa.nivel.data.ProjectStore.Kind.FORM, 1), ref(com.zirakusa.nivel.data.ProjectStore.Kind.CAPTURE, 1), ref(com.zirakusa.nivel.data.ProjectStore.Kind.MATERIAL, 1)), 1))
        data.photo = com.zirakusa.nivel.data.PhotoScale.Sheet(10, 10, 0, 1, true, listOf(com.zirakusa.nivel.data.PhotoScale.Note("text", "Caja: $key", emptyList())), 1)
        for ((name, args) in listOf("level_captures" to JSONObject(), "level_forms" to JSONObject(), "level_forms" to JSONObject().put("form_id", 1), "level_saved_plans" to JSONObject(),
            "level_saved_plans" to JSONObject().put("plan_id", 1), "level_materials" to JSONObject(), "level_projects" to JSONObject(), "level_projects" to JSONObject().put("project_id", 1), "level_annotation" to JSONObject())) {
            val out = ok(name, args).toString(); assertFalse("$name: $out", "48392017" in out)
        }
        assertEquals(0, ok("level_captures", JSONObject().put("query", "48392017")).getInt("total"))   // nor can it be guessed by searching
        assertTrue("12345,67" in ok("level_captures").toString()); assertTrue("483920" in ok("level_forms", JSONObject().put("form_id", 1)).toString())
        for (n in listOf("Ventanas", "Obra 12", "Casa Pérez, piso 3", "Tubo 1/2\" x 10", "Tabla 2440 x 1220", "Ancho (in)", "P12")) assertEquals(n, com.zirakusa.nivel.data.Secrets.mask(n))
    }

    @Test fun listsTheReadOnlyTools() {
        val tools = rpc(reader, "tools/list").getJSONArray("tools")
        assertEquals(listOf("level_reading", "level_calibration", "level_measurements", "level_distance", "level_area", "level_plan", "level_ar_tape",
            "level_ar_shapes", "level_captures", "level_forms", "level_calc", "level_convert", "level_cut_boards", "level_cut_sheets", "level_miter",
            "level_photo_measure", "level_annotation", "level_saved_plans",
            "level_emt_bend", "level_emt_routes", "level_build_calc", "level_room", "level_materials", "level_projects",
            "level_lab_status", "level_lab_events", "level_machine_check", "level_physics"), (0 until tools.length()).map { tools.getJSONObject(it).getString("name") })
        assertTrue((0 until tools.length()).all { tools.getJSONObject(it).getJSONObject("annotations").getBoolean("readOnlyHint") })
        val init = rpc(reader, "initialize")
        assertEquals("nivel", init.getJSONObject("serverInfo").getString("name"))
        assertEquals("redirect", init.getJSONObject("_meta").getJSONObject(McpHandler.TOKEN_META).getString("kind"))
    }

    @Test fun labStatusAndEvents() {
        ok("level_lab_status").let { assertFalse(it.getBoolean("seismograph_watching")); assertEquals(0, it.getInt("events_kept")); assertTrue(it.isNull("last_sonar")) }
        val dir = java.nio.file.Files.createTempDirectory("lab").toFile(); val good = LabFiles.bytes("sacudida.sts")
        try {
            for (n in listOf("a", "b", "c")) java.io.File(dir, "$n.sts").writeBytes(good)
            data.events = com.zirakusa.nivel.data.ShakeEvents(dir); data.watching = 2
            data.saved = listOf(Measurement(3, Mode.MOTOR, 3.49, 1740.0, 1_763_600_000_000), Measurement(4, Mode.SONAR, 2.41, 0.01, 1_763_600_000_000), Measurement(5, Mode.MOTION, 9.8, 0.02, 1_763_600_000_000))
            ok("level_lab_status").let { assertTrue(it.getBoolean("seismograph_watching")); assertEquals(2, it.getInt("kept_since_start")); assertEquals(3, it.getInt("events_kept"))
                assertEquals(2.41, it.getJSONObject("last_sonar").getDouble("distance_m"), 0.0); assertEquals(1740.0, it.getJSONObject("last_motor").getDouble("rpm"), 0.0) }
            val l = ok("level_lab_events", JSONObject().put("limit", 2)); assertEquals(3, l.getInt("total")); assertEquals(2, l.getJSONArray("events").length()); assertEquals("c", l.getJSONArray("events").getJSONObject(0).getString("event"))
            ok("level_lab_events", JSONObject().put("event", "a")).let { assertEquals(37.88, it.getDouble("peak_mg"), 0.005); assertEquals("2025-11-20T00:53:20.055Z", it.getString("at")) }
            for (n in listOf("z", "../a", "")) assertEquals("NOT_FOUND", code("level_lab_events", JSONObject().put("event", n)))
            assertEquals("BAD_ARGUMENT", code("level_lab_events", JSONObject().put("event", 3))); assertEquals("BAD_ARGUMENT", code("level_lab_events", JSONObject().put("limit", 0)))
            val m = ok("level_measurements").getJSONArray("measurements"); assertEquals(3.49, m.getJSONObject(0).getDouble("velocity_mm_s"), 0.0); assertEquals(9.8, m.getJSONObject(2).getDouble("acceleration_m_s2"), 0.0)
            // Without a number, the last motor saved.
            ok("level_machine_check").let { assertTrue(it.getBoolean("from_phone")); assertEquals("C", it.getString("zone")); assertEquals(29.0, it.getJSONObject("look_at_hz").getDouble("unbalance_1x"), 0.0) }
            assertFalse(ok("level_machine_check", JSONObject().put("velocity_mm_s", 0.5)).has("rpm"))   // another motor: not the saved one's speed
        } finally { dir.deleteRecursively() }
    }

    @Test fun labCalculations() {
        assertEquals("NOTHING_SAVED", code("level_machine_check"))
        ok("level_machine_check", JSONObject().put("velocity_mm_s", 4).put("size", "large").put("rpm", 1800)).let { assertEquals("B", it.getString("zone")); assertEquals(60.0, it.getJSONObject("look_at_hz").getDouble("misalignment_2x"), 0.0) }
        for ((k, v) in listOf("velocity_mm_s" to -1, "velocity_mm_s" to "mucho", "velocity_mm_s" to 1e9, "size" to "enorme", "rpm" to 0)) assertEquals("$k $v", "BAD_ARGUMENT", code("level_machine_check", JSONObject().put("velocity_mm_s", 1).put(k, v)))
        fun p(which: String, vararg a: Pair<String, Any>) = JSONObject().put("calculation", which).apply { a.forEach { (k, v) -> put(k, v) } }
        assertEquals(9.87, ok("level_physics", p("pendulum", "length_m" to 1, "period_s" to 2)).getDouble("gravity_m_s2"), 1e-3)
        assertEquals(2.006, ok("level_physics", p("pendulum", "length_m" to 1)).getDouble("period_s"), 1e-9)
        assertEquals(50.4, ok("level_physics", p("fall", "height_m" to 10)).getDouble("speed_km_h"), 1e-9)
        assertEquals(1029.6, ok("level_physics", p("sound", "seconds" to 3)).getDouble("distance_m"), 0.1)
        assertEquals(1.656, ok("level_physics", p("echo", "seconds" to 0.01, "celsius" to 0)).getDouble("distance_m"), 1e-3)
        for (bad in listOf(JSONObject(), p("magia"), p("pendulum"), p("fall", "height_m" to -1), p("echo"), p("sound", "celsius" to 200), p("fall", "height_m" to "alto"), p("fall", "x" to 1))) assertEquals(bad.toString(), "BAD_ARGUMENT", code("level_physics", bad))
    }

    @Test fun readsTheLevel() {
        val r = ok("level_reading")
        assertEquals(2.8, r.getDouble("x_degrees"), 1e-9); assertEquals(1.5, r.getDouble("y_degrees"), 1e-9)   // after calibration
        assertFalse(r.getBoolean("is_level")); assertTrue(r.getBoolean("calibrated")); assertEquals(1_000, r.getLong("age_ms"))
        assertEquals("X: 02,8°  Y: 01,5°", r.getJSONObject("slope").getString("text"))
        val percent = ok("level_reading", JSONObject().put("unit", "percent")).getJSONObject("slope")
        assertEquals("percent", percent.getString("unit")); assertEquals(4.9, percent.getDouble("x"), 1e-9)
        data.reading = Reading(Tilt(0.7, -0.3), 9_900)
        assertTrue(ok("level_reading").getBoolean("is_level"))
        val c = ok("level_calibration")
        assertTrue(c.getBoolean("calibrated")); assertEquals(-0.5, c.getDouble("offset_y_degrees"), 1e-9)
        val m = ok("level_measurements", JSONObject().put("limit", 1))
        assertEquals(2, m.getInt("total")); assertEquals(1, m.getJSONArray("measurements").length())
        assertEquals("plumb", m.getJSONArray("measurements").getJSONObject(0).getString("mode"))
        assertEquals("2025-11-20T00:53:20Z", m.getJSONArray("measurements").getJSONObject(0).getString("at"))
    }

    @Test fun measuresDistanceWithTheCamera() {
        data.reading = Reading(Tilt(0.0, 0.0), 9_500, pitch = 45.0)
        val d = ok("level_distance")
        assertEquals(1.4, d.getDouble("distance_m"), 1e-9); assertEquals("1,40 m", d.getString("text"))
        assertEquals(1.4, d.getDouble("phone_height_m"), 1e-9); assertTrue(d.getDouble("uncertainty_m") > 0)
        assertEquals(2.0, ok("level_distance", JSONObject().put("height_m", 2.0)).getDouble("distance_m"), 1e-9)
        assertEquals("BAD_ARGUMENT", code("level_distance", JSONObject().put("height_m", 7)))
        assertEquals("BAD_ARGUMENT", code("level_distance", JSONObject().put("height_m", "alto")))
        // Ceiling: 2,4 m high, phone at 1,4 m, aiming 45° up → 1 m along the floor to under that point.
        data.reading = Reading(Tilt(0.0, 0.0), 9_500, pitch = -45.0)
        ok("level_distance", JSONObject().put("surface", "ceiling")).let {
            assertEquals(1.0, it.getDouble("distance_m"), 1e-9); assertEquals("ceiling", it.getString("surface")); assertEquals(2.4, it.getDouble("ceiling_height_m"), 1e-9)
        }
        assertEquals(2.0, ok("level_distance", JSONObject().put("surface", "ceiling").put("ceiling_height_m", 3.4)).getDouble("distance_m"), 1e-9)
        assertEquals("BAD_ARGUMENT", code("level_distance", JSONObject().put("surface", "pared")))
        assertEquals("BAD_ARGUMENT", code("level_distance", JSONObject().put("ceiling_height_m", 3.0)))
        assertEquals("BAD_ARGUMENT", code("level_distance", JSONObject().put("surface", "ceiling").put("ceiling_height_m", 40)))
        data.reading = Reading(Tilt(0.0, 0.0), 9_500, pitch = 30.0)
        assertEquals("NO_TARGET", code("level_distance", JSONObject().put("surface", "ceiling")))   // aiming down
        data.reading = Reading(Tilt(0.0, 0.0), 9_500, pitch = -3.0)
        assertEquals("NO_TARGET", code("level_distance"))
        data.reading = Reading(Tilt(0.0, 0.0), 1_000, pitch = 45.0)
        assertEquals("NO_READING", code("level_distance"))
        data.saved = listOf(com.zirakusa.nivel.data.Measurement(3, Mode.DISTANCE, 3.24, 1.85, 1_763_600_000_000))
        val m = ok("level_measurements").getJSONArray("measurements").getJSONObject(0)
        assertEquals("distance", m.getString("mode")); assertEquals(3.24, m.getDouble("distance_m"), 1e-9); assertEquals(1.85, m.getDouble("height_m"), 1e-9)
    }

    @Test fun areaByPointsSidesOrRectangle() {
        fun p(x: Double, y: Double) = JSONObject().put("x", x).put("y", y)
        val room = ok("level_area", JSONObject().put("points", org.json.JSONArray(listOf(p(0.0, 0.0), p(4.0, 0.0), p(4.0, 3.0), p(0.0, 3.0)))))
        assertEquals(12.0, room.getDouble("area_m2"), 1e-9); assertEquals(14.0, room.getDouble("perimeter_m"), 1e-9)
        assertEquals("12,00 m², perímetro 14,00 m", room.getString("text"))
        assertEquals(6.0, ok("level_area", JSONObject().put("a", 3).put("b", 4).put("c", 5)).getDouble("area_m2"), 1e-9)
        assertEquals(7.5, ok("level_area", JSONObject().put("width", 2.5).put("length", 3)).getDouble("area_m2"), 1e-9)
        // Bad arguments: none, two kinds at once, a missing side, a word, a negative length.
        assertEquals("BAD_ARGUMENT", code("level_area"))
        assertEquals("BAD_ARGUMENT", code("level_area", JSONObject().put("a", 3).put("width", 2)))
        assertEquals("BAD_ARGUMENT", code("level_area", JSONObject().put("a", 3).put("b", 4)))
        assertEquals("BAD_ARGUMENT", code("level_area", JSONObject().put("width", "ancho").put("length", 3)))
        assertEquals("BAD_ARGUMENT", code("level_area", JSONObject().put("width", -2).put("length", 3)))
        // No such shape: sides that don't close a triangle, corners out of order.
        assertEquals("NOT_A_SHAPE", code("level_area", JSONObject().put("a", 1).put("b", 2).put("c", 3)))
        assertEquals("NOT_A_SHAPE", code("level_area", JSONObject().put("points", org.json.JSONArray(listOf(p(0.0, 0.0), p(2.0, 2.0), p(2.0, 0.0), p(0.0, 2.0))))))
        data.saved = listOf(com.zirakusa.nivel.data.Measurement(4, Mode.AREA, 12.0, 14.0, 1_763_600_000_000))
        val m = ok("level_measurements").getJSONArray("measurements").getJSONObject(0)
        assertEquals("area", m.getString("mode")); assertEquals(12.0, m.getDouble("area_m2"), 1e-9); assertEquals(14.0, m.getDouble("perimeter_m"), 1e-9)
    }

    @Test fun drawsTheRoomPlan() {
        fun p(x: Double, y: Double) = JSONObject().put("x", x).put("y", y)
        val plan = ok("level_plan", JSONObject().put("width", 4).put("length", 3).put("ceiling_height_m", 2.5).put("title", "Sala <1>"))
        assertTrue(plan.getString("svg").startsWith("<svg")); assertTrue(plan.getString("svg").contains("Sala &lt;1&gt;"))
        assertFalse(plan.getString("svg").contains("<1>"))
        assertEquals(12.0, plan.getDouble("area_m2"), 1e-9); assertEquals(35.0, plan.getDouble("walls_m2"), 1e-9)
        assertEquals(30.0, plan.getDouble("volume_m3"), 1e-9); assertEquals(4, plan.getJSONArray("corners").length())
        assertEquals("Plano de 12,00 m², perímetro 14,00 m, paredes 35,00 m², volumen 30,00 m³", plan.getString("text"))
        val tri = ok("level_plan", JSONObject().put("a", 3).put("b", 4).put("c", 5))
        assertFalse(tri.has("walls_m2")); assertEquals(6.0, tri.getDouble("area_m2"), 1e-9)
        assertEquals(3, ok("level_plan", JSONObject().put("points", org.json.JSONArray(listOf(p(0.0, 0.0), p(3.0, 0.0), p(0.0, 4.0)))))
            .getJSONArray("corners").length())
        assertEquals("BAD_ARGUMENT", code("level_plan"))
        assertEquals("BAD_ARGUMENT", code("level_plan", JSONObject().put("width", 4).put("length", 3).put("ceiling_height_m", -1)))
        assertEquals("BAD_ARGUMENT", code("level_plan", JSONObject().put("width", 4).put("length", 3).put("title", "")))
        assertEquals("BAD_ARGUMENT", code("level_plan", JSONObject().put("width", 4).put("length", 3).put("colour", "red")))
        assertEquals("NOT_A_SHAPE", code("level_plan", JSONObject().put("a", 1).put("b", 1).put("c", 5)))
    }

    @Test fun theArTape() {
        assertEquals("NO_READING", code("level_ar_tape"))
        data.ar = com.zirakusa.nivel.data.Tape.Live(2.345, null, true, 9_000)
        val r = ok("level_ar_tape")
        assertEquals(2.35, r.getDouble("distance_m"), 1e-9); assertEquals("2,35 m", r.getString("text"))
        assertTrue(r.getBoolean("depth")); assertTrue(r.isNull("tape"))
        val span = com.zirakusa.nivel.data.Tape.span(com.zirakusa.nivel.data.Tape.Point3(0.0, 0.0, 0.0), com.zirakusa.nivel.data.Tape.Point3(3.0, 1.0, -4.0))
        data.ar = com.zirakusa.nivel.data.Tape.Live(2.0, span, false, 9_500)
        val tape = ok("level_ar_tape").getJSONObject("tape")
        assertEquals(5.0, tape.getDouble("level_m"), 1e-9); assertEquals(1.0, tape.getDouble("upright_m"), 1e-9)
        assertEquals(11.3, tape.getDouble("slope_degrees"), 1e-9)
        assertEquals("BAD_ARGUMENT", code("level_ar_tape", JSONObject().put("mark", true)))
        data.ar = com.zirakusa.nivel.data.Tape.Live(2.0, null, false, 1_000)   // 9 s old: the page was closed
        assertEquals("NO_READING", code("level_ar_tape"))
    }

    @Test fun badArgumentsAreRefused() {
        assertEquals("BAD_ARGUMENT", code("level_reading", JSONObject().put("sql", "DROP TABLE")))
        assertEquals("BAD_ARGUMENT", code("level_reading", JSONObject().put("unit", "radians")))
        assertEquals("BAD_ARGUMENT", code("level_reading", JSONObject().put("unit", 3)))
        assertEquals("BAD_ARGUMENT", code("level_calibration", JSONObject().put("x", 1)))
        assertEquals("BAD_ARGUMENT", code("level_measurements", JSONObject().put("limit", 0)))
        assertEquals("BAD_ARGUMENT", code("level_measurements", JSONObject().put("limit", "10")))
    }

    @Test fun unknownToolAndNoReading() {
        assertEquals("UNKNOWN_TOOL", code("level_set", JSONObject()))
        data.reading = Reading(Tilt(1.0, 1.0), 1_000)                 // 9 s old: Nivel was closed
        assertEquals("NO_READING", code("level_reading"))
        data.reading = null
        assertEquals("NO_READING", code("level_reading"))
        data.saved = emptyList(); data.calibration = Tilt.ZERO
        assertEquals(0, ok("level_measurements").getInt("total"))
        assertFalse(ok("level_calibration").getBoolean("calibrated"))
    }

    @Test fun wrongAndPausedTokensAreRefused() = runBlocking {
        val body = """{"jsonrpc":"2.0","id":1,"method":"tools/list"}"""
        assertEquals(401, handler.handle("POST", "/mcp", mapOf("Authorization" to "Bearer wrong_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"), emptyMap(), body).status)
        assertEquals(401, handler.handle("POST", "/mcp", mapOf("Authorization" to "Bearer niv_wrong"), emptyMap(), body).status)
        assertEquals(401, handler.handle("POST", "/mcp", emptyMap(), emptyMap(), body).status)
        assertEquals(200, handler.handle("POST", "/mcp", emptyMap(), mapOf("token" to reader.secret), body).status)
        assertEquals(404, handler.handle("POST", "/other", emptyMap(), emptyMap(), body).status)
        assertTrue(Token.secret().startsWith("niv_"))
    }

    /** Arka runs the tools through the signed IPC door (`familia` › hub): only Arka, only with the switch on, no public link. */
    @Test fun arkaRunsToolsOverIpc() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        com.zirakusa.nivel.mcp.McpMode.load(app)
        val list = JSONObject(com.zirakusa.nivel.mcp.McpMode.local("""{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")!!)
        assertTrue(list.getJSONObject("result").getJSONArray("tools").length() > 0)
        com.zirakusa.familia.hub.HubIpc.load(app)
        fun ask(method: String, arka: Boolean = true) = com.zirakusa.familia.hub.HubIpc.answer(method,
            android.os.Bundle().apply { putString("request", """{"jsonrpc":"2.0","id":2,"method":"tools/list"}""") }, arka, "com.zirakusa.gatewayhub", run = { com.zirakusa.nivel.mcp.McpMode.local(it) })
        com.zirakusa.familia.hub.HubIpc.enable(false)
        assertEquals("NOT_SAME_DEVELOPER", ask("tool", arka = false).getString("error"))
        assertEquals("IPC_OFF", ask("tool").getString("error"))
        com.zirakusa.familia.hub.HubIpc.enable(true)
        // Without a signed session nothing runs, not even with the switch on (1.0.0 let the first ones through).
        assertEquals("NO_SESSION", ask("tool").getString("error"))
        val key = ByteArray(32) { 9 }
        val hub = com.zirakusa.familia.hub.HubIpc
        fun send(method: String, extras: android.os.Bundle) = hub.answer(method, extras, true, "com.zirakusa.gatewayhub", run = { com.zirakusa.nivel.mcp.McpMode.local(it) })
        send("handshake", android.os.Bundle().apply { putString("key", com.zirakusa.familia.hub.HubSession.encode(key)) })
        assertEquals("BAD_NONCE", ask("tool").getString("error"))
        val request = """{"jsonrpc":"2.0","id":2,"method":"tools/list"}"""
        fun signed(n: Int, at: Long, body: String = request, sent: String = body) = android.os.Bundle().apply {
            val nonce = com.zirakusa.familia.hub.HubSession.encode(ByteArray(16) { n.toByte() })
            putString("request", sent); putString("nonce", nonce); putLong("at", at)
            putString("mac", com.zirakusa.familia.hub.HubSession.run { encode(hmac(key, request(nonce, at, body))) })
        }
        val now = System.currentTimeMillis()
        assertEquals(2, JSONObject(send("tool", signed(1, now)).getString("response")!!).getInt("id"))
        assertEquals("REPLAY", send("tool", signed(1, now)).getString("error"))
        assertEquals("STALE", send("tool", signed(2, now - 120_000)).getString("error"))
        assertEquals("BAD_MAC", send("tool", signed(3, now, sent = request.replace("list", "call"))).getString("error"))
        // Off, Arka can only ask: a notification, never the switch.
        hub.enable(false)
        assertEquals("NEEDS_PERSON", send("connect", android.os.Bundle()).getString("error")); assertFalse(hub.enabled)
    }

    private fun pt(x: Double, y: Double, z: Double = 0.0) = JSONObject().put("x", x).put("y", y).put("z", z)
    private fun arr(vararg items: Any) = org.json.JSONArray(items.toList())

    @Test fun arShapesLiveAndCalculated() {
        assertEquals("NO_READING", code("level_ar_shapes"))
        val line = com.zirakusa.nivel.data.Figure(com.zirakusa.nivel.data.Shapes.Kind.LINE)
        line.add(com.zirakusa.nivel.data.Tape.Point3(0.0, 0.0, 0.0))
        data.shapes = com.zirakusa.nivel.data.ArLive(listOf(line), com.zirakusa.nivel.data.Tape.Point3(0.0, 0.0, -2.5), null, null, 9_500)
        val live = ok("level_ar_shapes").getJSONArray("shapes").getJSONObject(0)
        assertEquals("line", live.getString("kind")); assertEquals(2.5, live.getDouble("length_m"), 1e-9); assertFalse(live.getBoolean("done"))
        data.length = com.zirakusa.nivel.data.LengthUnit.CM
        assertEquals("250,0 cm", ok("level_ar_shapes").getJSONArray("shapes").getJSONObject(0).getString("text"))
        assertEquals("2,50 m", ok("level_ar_shapes", JSONObject().put("unit", "m")).getJSONArray("shapes").getJSONObject(0).getString("text"))
        data.length = com.zirakusa.nivel.data.LengthUnit.M
        // Worked out from points: an L-shaped (concave) floor and a box.
        val l = arr(pt(2.0, 0.0, -2.0), pt(2.0, 0.0, -4.0), pt(0.0, 0.0, -4.0), pt(0.0, 0.0, 0.0), pt(4.0, 0.0, 0.0), pt(4.0, 0.0, -2.0))
        assertEquals(12.0, ok("level_ar_shapes", JSONObject().put("kind", "area").put("points", l)).getDouble("area_m2"), 1e-9)
        assertEquals(24.0, ok("level_ar_shapes", JSONObject().put("kind", "volume").put("points", l).put("height_m", 2)).getDouble("volume_m3"), 1e-9)
        assertEquals(90.0, ok("level_ar_shapes", JSONObject().put("kind", "angle").put("points", arr(pt(1.0, 0.0), pt(0.0, 0.0), pt(0.0, 1.0)))).getDouble("angle_degrees"), 1e-9)
        assertEquals("BAD_ARGUMENT", code("level_ar_shapes", JSONObject().put("kind", "line").put("points", arr(pt(0.0, 0.0)))))
        assertEquals("BAD_ARGUMENT", code("level_ar_shapes", JSONObject().put("kind", "volume").put("points", l)))
        assertEquals("BAD_ARGUMENT", code("level_ar_shapes", JSONObject().put("kind", "height").put("points", l)))
        assertEquals("BAD_ARGUMENT", code("level_ar_shapes", JSONObject().put("points", l)))
        assertEquals("NOT_A_SHAPE", code("level_ar_shapes", JSONObject().put("kind", "area").put("points", arr(pt(0.0, 0.0), pt(1.0, 0.0), pt(2.0, 0.0)))))
        data.shapes = data.shapes!!.copy(at = 1_000)
        assertEquals("NO_READING", code("level_ar_shapes"))
    }

    @Test fun capturesAndForms() {
        val store = com.zirakusa.nivel.data.CaptureStore(com.zirakusa.nivel.data.MapValues())
        val folder = store.addFolder("Cocina", 1_000)
        store.addPhoto("a.png", listOf("S = 12,00 m²"), 2_000, folder = folder.id)
        val gone = store.addPhoto("b.png", listOf("2,00 m"), 3_000); store.trash(gone.id, 4_000)
        data.library = store.all()
        val top = ok("level_captures")
        assertEquals(1, top.getInt("total")); assertEquals("folder", top.getJSONArray("items").getJSONObject(0).getString("type")); assertEquals(1, top.getInt("in_bin"))
        assertEquals("Medición 1", ok("level_captures", JSONObject().put("folder_id", folder.id)).getJSONArray("items").getJSONObject(0).getString("title"))
        assertEquals(1, ok("level_captures", JSONObject().put("query", "12,00")).getInt("total"))
        assertEquals("NOT_FOUND", code("level_captures", JSONObject().put("folder_id", 99)))
        assertEquals("BAD_ARGUMENT", code("level_captures", JSONObject().put("limit", 0)))

        data.sheets = listOf(Forms.Form(7, "Ventanas", listOf(Forms.Field("ancho", "Ancho", Forms.Type.MEASURE), Forms.Field("alto", "Alto", Forms.Type.MEASURE),
            Forms.Field("sup", "Superficie", Forms.Type.FORMULA, formula = "ancho * alto")), listOf(mapOf("ancho" to "1,2", "alto" to "1,5")), 5))
        assertEquals(1, ok("level_forms").getInt("total"))
        val row = ok("level_forms", JSONObject().put("form_id", 7)).getJSONArray("rows").getJSONObject(0)
        assertEquals("1,80 m²", row.getJSONObject("sup").getString("text"))
        assertEquals("NOT_FOUND", code("level_forms", JSONObject().put("form_id", 8)))
        assertEquals("BAD_ARGUMENT", code("level_forms", JSONObject().put("form_id", "siete")))
    }

    @Test fun calculatorAndConverter() {
        val c = ok("level_calc", JSONObject().put("expression", "5' 7 1/2\" + 32 cm").put("unit", "cm"))
        assertEquals("length", c.getString("kind")); assertEquals(203.45, c.getDouble("value"), 1e-9); assertEquals("6′ 8 1/8″", c.getString("feet_inches"))
        assertEquals("area", ok("level_calc", JSONObject().put("expression", "3 m * 4,5 m")).getString("kind"))
        assertEquals("3/16", ok("level_calc", JSONObject().put("expression", "3/16")).getString("fraction"))
        assertEquals("BAD_EXPRESSION", code("level_calc", JSONObject().put("expression", "1 m + 2")))
        assertEquals("BAD_EXPRESSION", code("level_calc", JSONObject().put("expression", "Runtime.exec(1)")))
        assertEquals("BAD_ARGUMENT", code("level_calc", JSONObject().put("expression", "1".repeat(600))))
        assertEquals("BAD_ARGUMENT", code("level_calc", JSONObject().put("expression", 3)))
        assertEquals("BAD_ARGUMENT", code("level_calc", JSONObject().put("expression", "1").put("denominator", 10)))
        assertEquals(30.48, ok("level_convert", JSONObject().put("category", "length").put("value", 1).put("from", "ft").put("to", "cm")).getDouble("value"), 1e-9)
        assertEquals("BAD_ARGUMENT", code("level_convert", JSONObject().put("category", "length").put("value", 1).put("from", "ft").put("to", "kg")))
        assertEquals("BAD_ARGUMENT", code("level_convert", JSONObject().put("category", "money").put("value", 1).put("from", "a").put("to", "b")))
        assertEquals("NOT_A_NUMBER", code("level_convert", JSONObject().put("category", "angle").put("value", 90).put("from", "deg").put("to", "percent")))
    }

    @Test fun cutListsAndMitre() {
        val b = ok("level_cut_boards", JSONObject().put("stock_mm", arr(2400)).put("kerf_mm", 3)
            .put("pieces", arr(JSONObject().put("length_mm", 1000).put("quantity", 4).put("label", "Balda"), JSONObject().put("length_mm", 3000))))
        assertEquals(2, b.getInt("board_count")); assertEquals(1, b.getJSONArray("unplaced").length()); assertTrue(b.getString("csv").contains("Balda"))
        assertEquals("BAD_ARGUMENT", code("level_cut_boards", JSONObject().put("stock_mm", arr(2400)).put("pieces", arr(JSONObject().put("length_mm", -1)))))
        assertEquals("BAD_ARGUMENT", code("level_cut_boards", JSONObject().put("stock_mm", arr()).put("pieces", arr(JSONObject().put("length_mm", 10)))))
        assertEquals("BAD_ARGUMENT", code("level_cut_boards", JSONObject().put("stock_mm", arr(2400)).put("pieces", arr(JSONObject().put("length_mm", 10).put("colour", "red")))))
        val s = ok("level_cut_sheets", JSONObject().put("sheet_width_mm", 2440).put("sheet_height_mm", 1220)
            .put("parts", arr(JSONObject().put("width_mm", 1200).put("height_mm", 600).put("quantity", 4))))
        assertEquals(1, s.getInt("sheet_count")); assertEquals(4, s.getJSONArray("sheets").getJSONArray(0).length())
        assertEquals("BAD_ARGUMENT", code("level_cut_sheets", JSONObject().put("sheet_width_mm", 2440).put("sheet_height_mm", 1220).put("direction", "diagonal")
            .put("parts", arr(JSONObject().put("width_mm", 100).put("height_mm", 100)))))
        val m = ok("level_miter", JSONObject().put("sides", 8))
        assertEquals(135.0, m.getDouble("corner_degrees"), 1e-9); assertEquals(22.5, m.getDouble("saw_miter_degrees"), 1e-9)
        val crown = ok("level_miter", JSONObject().put("corner_degrees", 90).put("spring_degrees", 38)).getJSONObject("compound")
        assertEquals(31.62, crown.getDouble("miter_degrees"), 1e-9); assertEquals(33.86, crown.getDouble("bevel_degrees"), 1e-9)
        assertEquals("BAD_ARGUMENT", code("level_miter"))
        assertEquals("BAD_ARGUMENT", code("level_miter", JSONObject().put("corner_degrees", 90).put("sides", 4)))
        assertEquals("BAD_ARGUMENT", code("level_miter", JSONObject().put("corner_degrees", 400)))
    }

    @Test fun measuresOnAPhotoAndPlanOpenings() {
        val scale = JSONObject().put("a", pt(0.0, 0.0)).put("b", pt(200.0, 0.0)).put("metres", 1)
        assertEquals(2.5, ok("level_photo_measure", JSONObject().put("scale", scale).put("points", arr(pt(0.0, 0.0), pt(300.0, 400.0)))).getDouble("length_m"), 1e-9)
        val door = arr(pt(100.0, 100.0), pt(300.0, 140.0), pt(310.0, 520.0), pt(90.0, 600.0))
        val persp = JSONObject().put("corners", door).put("width_m", 0.8).put("height_m", 2)
        assertEquals(1.6, ok("level_photo_measure", JSONObject().put("perspective", persp).put("points", door).put("measure", "area")).getDouble("area_m2"), 1e-9)
        assertEquals(90.0, ok("level_photo_measure", JSONObject().put("perspective", persp).put("points", arr(pt(100.0, 100.0), pt(300.0, 140.0), pt(310.0, 520.0)))
            .put("measure", "angle")).getDouble("angle_degrees"), 1e-6)
        assertEquals("BAD_ARGUMENT", code("level_photo_measure", JSONObject().put("points", door)))
        assertEquals("BAD_ARGUMENT", code("level_photo_measure", JSONObject().put("scale", scale).put("points", door).put("measure", "volume")))
        assertEquals("NOT_A_SHAPE", code("level_photo_measure", JSONObject().put("scale", JSONObject().put("a", pt(1.0, 1.0)).put("b", pt(1.0, 1.0)).put("metres", 1)).put("points", door)))
        // The plan with a door and a window, as SVG and as DXF.
        val openings = arr(JSONObject().put("side", 0).put("kind", "door").put("offset_m", 0.5).put("width_m", 0.9),
            JSONObject().put("side", 2).put("kind", "window").put("offset_m", 1).put("width_m", 1.2))
        val svg = ok("level_plan", JSONObject().put("width", 4).put("length", 3).put("openings", openings).put("wall_thickness_m", 0.2))
        assertEquals(2, svg.getInt("openings")); assertTrue(svg.getString("svg").contains("#8A4B12"))
        assertTrue(ok("level_plan", JSONObject().put("width", 4).put("length", 3).put("format", "dxf")).getString("dxf").contains("ENTITIES"))
        assertEquals("BAD_ARGUMENT", code("level_plan", JSONObject().put("width", 4).put("length", 3).put("openings", arr(JSONObject().put("side", 0).put("kind", "door").put("offset_m", 3.5).put("width_m", 0.9)))))
        assertEquals("BAD_ARGUMENT", code("level_plan", JSONObject().put("width", 4).put("length", 3).put("format", "dwg")))
        assertEquals("BAD_ARGUMENT", code("level_plan", JSONObject().put("width", 4).put("length", 3).put("wall_thickness_m", 5)))
    }

    /** Ronda 2: the open photo's notes, kept cut plans, calculator rounding, form conversions and locks, AR advice. */
    @Test fun annotationAndSavedPlans() {
        assertEquals("NO_READING", code("level_annotation"))
        assertEquals("BAD_ARGUMENT", code("level_annotation", JSONObject().put("unit", "parsec")))
        data.photo = com.zirakusa.nivel.data.PhotoScale.Sheet(800, 600, 0, 3, true, listOf(
            com.zirakusa.nivel.data.PhotoScale.Note("line", "1,20 m", listOf(com.zirakusa.nivel.data.PhotoScale.Px(10.0, 20.0), com.zirakusa.nivel.data.PhotoScale.Px(110.0, 20.0))),
            com.zirakusa.nivel.data.PhotoScale.Note("text", "Ventana", listOf(com.zirakusa.nivel.data.PhotoScale.Px(5.0, 5.0)))), 9_000)
        val a = ok("level_annotation")
        assertEquals(3, a.getInt("pages")); assertEquals(1, a.getInt("page")); assertTrue(a.getBoolean("scaled"))
        assertEquals("Ventana", a.getJSONArray("notes").getJSONObject(1).getString("text"))
        assertEquals(110.0, a.getJSONArray("notes").getJSONObject(0).getJSONArray("points").getJSONObject(1).getDouble("x"), 1e-9)

        data.kept = listOf(
            SavedPlans.Entry(1, "Zócalos", SavedPlans.Kind.BOARDS, SavedPlans.Inputs(stock = "2440", kerf = "3", rows = listOf(SavedPlans.Row("900", quantity = "5"))), 1_000),
            SavedPlans.Entry(2, "Esquina", SavedPlans.Kind.MITER, SavedPlans.Inputs(corner = "135", spring = "38"), 2_000))
        assertEquals(2, ok("level_saved_plans").getInt("total"))
        assertEquals(1, ok("level_saved_plans", JSONObject().put("kind", "miter")).getInt("total"))
        assertEquals(3, ok("level_saved_plans", JSONObject().put("plan_id", 1)).getInt("board_count"))
        assertEquals(22.5, ok("level_saved_plans", JSONObject().put("plan_id", 2)).getDouble("saw_miter_degrees"), 1e-9)
        assertEquals("NOT_FOUND", code("level_saved_plans", JSONObject().put("plan_id", 9)))
        assertEquals("BAD_ARGUMENT", code("level_saved_plans", JSONObject().put("kind", "doors")))
        assertEquals("BAD_ARGUMENT", code("level_saved_plans", JSONObject().put("plan_id", "uno")))
    }

    @Test fun roundingConversionsLocksAndAdvice() {
        val c = ok("level_calc", JSONObject().put("expression", "7.4 in").put("unit", "in").put("denominator", 8))
        assertEquals("7 3/8 in", c.getString("rounded"))
        assertEquals("2,5 m", ok("level_calc", JSONObject().put("expression", "2.46 m").put("unit", "m").put("decimals", 1)).getString("rounded"))
        assertEquals("BAD_ARGUMENT", code("level_calc", JSONObject().put("expression", "1").put("decimals", 9)))

        data.sheets = listOf(Forms.Form(1, "Ventanas", listOf(
            Forms.Field("ancho", "Ancho", Forms.Type.MEASURE, com.zirakusa.nivel.data.LengthUnit.CM, locked = true, note = "Por dentro"),
            Forms.Field("ancho_in", "Ancho (in)", Forms.Type.CONVERSION, com.zirakusa.nivel.data.LengthUnit.IN, formula = "ancho")),
            listOf(mapOf("ancho" to "254")), 1, cover = "Obra 12", conclusion = "Todo bien"))
        val f = ok("level_forms", JSONObject().put("form_id", 1))
        assertEquals("Obra 12", f.getString("cover")); assertEquals("Todo bien", f.getString("conclusion"))
        assertTrue(f.getJSONArray("fields").getJSONObject(0).getBoolean("locked"))
        assertEquals("ancho", f.getJSONArray("fields").getJSONObject(1).getString("converts"))
        assertEquals("100,00 in", f.getJSONArray("rows").getJSONObject(0).getJSONObject("ancho_in").getString("text"))

        data.shapes = com.zirakusa.nivel.data.ArLive(emptyList(), null, null, null, 9_500, com.zirakusa.nivel.data.ArEnvironment.Problem.STEEP, true)
        val live = ok("level_ar_shapes")
        assertEquals("steep", live.getString("advice")); assertTrue(live.getBoolean("height_held"))
    }

    private fun json(text: String) = JSONObject(text)

    @Test fun bendsEmt() {
        // The person's own bender: a 12 in stub is marked at 7, 6 and 4 in.
        listOf("1/2" to 7.0, "3/4" to 6.0, "1" to 4.0).forEach { (size, mark) ->
            val r = ok("level_emt_bend", json("""{"size":"$size","route":[{"direction":"down","length":12},{"direction":"right","length":"40 in"}]}"""))
            assertTrue(r.getBoolean("possible")); assertEquals(mark, r.getJSONArray("marks").getJSONObject(0).getDouble("mark_in"), 1e-9) }
        val o = ok("level_emt_bend", json("""{"preset":{"type":"offset","height":6,"distance":40}}"""))
        assertEquals(2, o.getJSONArray("marks").length()); assertEquals(30.0, o.getJSONArray("marks").getJSONObject(0).getDouble("angle_degrees"), 1e-9)
        assertEquals(180.0, kotlin.math.abs(o.getJSONArray("marks").getJSONObject(1).getDouble("rotate_degrees")), 1e-9)
        assertEquals(8.0, ok("level_emt_bend", json("""{"unit":"cm","bender":{"take_up_in":4},"route":[{"direction":"up","length":30.48},{"direction":"left","length":90}]}"""))
            .getJSONArray("marks").getJSONObject(0).getDouble("mark_in"), 1e-3)
        // Too short for the shoe: said, and no mark given.
        val short = ok("level_emt_bend", json("""{"route":[{"direction":"down","length":4},{"direction":"right","length":40}]}"""))
        assertFalse(short.getBoolean("possible")); assertFalse(short.has("marks")); assertTrue(short.getJSONArray("warnings").length() > 0)
        // Whatever stops it (off the tube, too short at an end or between two bends, straight back), from either end: never a mark, nor a negative one.
        listOf("4.9,40" to "MARK_OFF", "3,40" to "TOO_SHORT", "12,3,12" to "TOO_SHORT").forEach { (legs, why) -> listOf("start", "end").forEach { from ->
            val l = legs.split(',').let { if (from == "end") it.reversed() else it }
            val r = ok("level_emt_bend", json("""{"measure_from":"$from","route":[${l.mapIndexed { i, n -> """{"direction":"${if (i % 2 == 0) "down" else "right"}","length":$n}""" }.joinToString()}]}"""))
            assertFalse(r.getBoolean("possible")); assertTrue(r.toString(), r.getJSONArray("warnings").toString().contains(why))
            listOf("marks", "cut_length_in", "cut_length_text", "couplings_in").forEach { assertFalse("$legs $from $it", r.has(it)) } } }
        assertFalse(ok("level_emt_bend", json("""{"route":[{"direction":"up","length":30},{"direction":"down","length":30}]}""")).has("marks"))
        listOf("""{}""", """{"route":[]}""", """{"route":[{"direction":"norte","length":3}]}""", """{"route":[{"direction":"up","length":-3}]}""", """{"route":[{"direction":"up","length":3,"x":1}]}""",
            """{"size":"9","route":[{"direction":"up","length":3}]}""", """{"unit":"yd","route":[{"direction":"up","length":3}]}""", """{"preset":{"type":"offset","height":6}}""",
            """{"preset":{"type":"offset","height":6,"distance":2}}""", """{"preset":{"type":"saddle_4","height":2,"distance":40}}""", """{"bender":{"radius_in":-1},"route":[{"direction":"up","length":30}]}""")
            .forEach { assertEquals(it, "BAD_ARGUMENT", code("level_emt_bend", json(it))) }

        assertEquals(0, ok("level_emt_routes").getInt("total")); assertEquals("NOT_FOUND", code("level_emt_routes", json("""{"route_id":1}"""))); assertEquals("BAD_ARGUMENT", code("level_emt_routes", json("""{"route_id":"a"}""")))
        data.emt = listOf(com.zirakusa.nivel.data.EmtStore.Saved(1, "Cuadro", com.zirakusa.nivel.data.EmtStore.Job(steps = listOf(
            com.zirakusa.nivel.data.Emt.Step(com.zirakusa.nivel.data.Emt.Dir.DOWN, 12.0), com.zirakusa.nivel.data.Emt.Step(com.zirakusa.nivel.data.Emt.Dir.RIGHT, 40.0))), 5))
        assertEquals("Cuadro", ok("level_emt_routes").getJSONArray("routes").getJSONObject(0).getString("name"))
        val saved = ok("level_emt_routes", json("""{"route_id":1}""")); assertEquals(7.0, saved.getJSONArray("marks").getJSONObject(0).getDouble("mark_in"), 1e-9); assertEquals("down", saved.getJSONArray("route").getJSONObject(0).getString("direction"))
    }

    @Test fun buildsAndMeasuresRooms() {
        val all = ok("level_build_calc").getJSONArray("calculators"); assertEquals(com.zirakusa.nivel.data.Build.all.size, all.length())
        assertEquals(3, ok("level_build_calc", json("""{"group":"concrete"}""")).getJSONArray("calculators").length())
        // Every calculator answers with its starting values.
        com.zirakusa.nivel.data.Build.all.forEach { assertTrue(it.id, ok("level_build_calc", JSONObject().put("calculator", it.id)).getJSONObject("results").length() > 0) }
        val slab = ok("level_build_calc", json("""{"calculator":"slab","inputs":{"length":4,"width":"3 m","thickness":10}}"""))
        assertEquals(110.0, slab.getJSONObject("results").getJSONObject("bags").getDouble("value"), 0.0); assertEquals("m3", slab.getJSONObject("results").getJSONObject("volume").getString("unit")); assertEquals("10", slab.getJSONObject("assumed").getString("waste"))
        assertEquals("""["waste","bag_yield"]""", slab.getJSONArray("typical_assumed").toString())
        val inputs = ok("level_build_calc", json("""{"group":"concrete"}""")).getJSONArray("calculators").getJSONObject(0).getJSONArray("inputs").let { a -> (0 until a.length()).map { a.getJSONObject(it) }.associate { it.getString("key") to it.optString("typical") } }
        assertEquals("product", inputs["bag_yield"]); assertEquals("practice", inputs["waste"]); assertEquals("", inputs["length"])
        assertEquals(12.0, ok("level_build_calc", json("""{"calculator":"ohm","inputs":{"watts":1200,"volts":120}}""")).getJSONObject("results").getJSONObject("ohms").getDouble("value"), 1e-9)
        val fill = ok("level_build_calc", json("""{"calculator":"conduit_fill","inputs":{"wire1":12,"count1":10}}""")); assertFalse(fill.getJSONObject("results").getJSONObject("fill_ok").getBoolean("ok")); assertTrue(fill.has("note"))
        listOf("""{"calculator":"slab","inputs":{"length":"x"}}""", """{"calculator":"slab","inputs":{"color":1}}""", """{"calculator":"slab","inputs":[1]}""", """{"calculator":"area","inputs":{"shape":"star"}}""",
            """{"calculator":"area","inputs":{"shape":"circle","length":2}}""", """{"calculator":"slab","group":"walls"}""", """{"group":"x"}""", """{"calculator":"slab","unit":"x"}""").forEach { assertEquals(it, "BAD_ARGUMENT", code("level_build_calc", json(it))) }
        assertEquals("NOT_FOUND", code("level_build_calc", json("""{"calculator":"nada"}"""))); assertEquals("IMPOSSIBLE", code("level_build_calc", json("""{"calculator":"ohm","inputs":{"volts":3}}""")))

        val r = ok("level_room", json("""{"walls":[{"direction":"right","length":4},{"direction":"up","length":"300 cm"},{"direction":"left","length":4}],"ceiling_height":2.5}"""))
        assertEquals(12.0, r.getDouble("area_m2"), 1e-9); assertEquals(3.0, r.getDouble("closing_wall_m"), 1e-9); assertEquals(35.0, r.getDouble("walls_m2"), 1e-9); assertEquals(30.0, r.getDouble("volume_m3"), 1e-9)
        assertEquals(12.0, ok("level_area", JSONObject().put("points", r.getJSONArray("points"))).getDouble("area_m2"), 1e-9)
        assertEquals("IMPOSSIBLE", code("level_room", json("""{"walls":[{"direction":"right","length":4}]}""")))
        listOf("""{}""", """{"walls":[{"direction":"front","length":4}]}""", """{"walls":[{"direction":"up"}]}""", """{"walls":[3]}""").forEach { assertEquals(it, "BAD_ARGUMENT", code("level_room", json(it))) }
    }

    @Test fun readsMaterialsAndProjects() {
        assertEquals(0, ok("level_materials").getInt("total")); assertEquals("BAD_ARGUMENT", code("level_materials", json("""{"pending_only":"si"}""")))
        data.shopping = listOf(com.zirakusa.nivel.data.MaterialStore.Item(1, "Sacos", "110", false, "Losa"), com.zirakusa.nivel.data.MaterialStore.Item(2, "Tornillos", "200", true))
        assertEquals(1, ok("level_materials", json("""{"pending_only":true}""")).getJSONArray("items").length()); assertEquals(1, ok("level_materials").getInt("pending"))
        fun ref(k: com.zirakusa.nivel.data.ProjectStore.Kind, id: Long) = com.zirakusa.nivel.data.ProjectStore.Ref(k, id)
        data.groups = listOf(com.zirakusa.nivel.data.ProjectStore.Project(3, "Cocina", setOf(ref(com.zirakusa.nivel.data.ProjectStore.Kind.MATERIAL, 1), ref(com.zirakusa.nivel.data.ProjectStore.Kind.EMT, 9), ref(com.zirakusa.nivel.data.ProjectStore.Kind.MEASUREMENT, 2)), 5))
        assertEquals("Cocina", ok("level_projects").getJSONArray("projects").getJSONObject(0).getString("name"))
        // The EMT route 9 is gone: only the two things that are still there.
        assertEquals(listOf("Sacos 110", "plumb"), ok("level_projects", json("""{"project_id":3}""")).getJSONArray("things").let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("name") } })
        assertEquals("NOT_FOUND", code("level_projects", json("""{"project_id":4}"""))); assertEquals("BAD_ARGUMENT", code("level_projects", json("""{"project_id":1.5}""")))
    }
}
