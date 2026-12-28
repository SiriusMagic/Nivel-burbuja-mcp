package com.zirakusa.nivel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.Angles
import com.zirakusa.nivel.data.Distance
import com.zirakusa.nivel.data.KeyValues
import com.zirakusa.nivel.data.LowPass
import com.zirakusa.nivel.data.Measurement
import com.zirakusa.nivel.data.MeasurementStore
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.Pendulum
import com.zirakusa.nivel.data.Plumb
import com.zirakusa.nivel.data.Reading
import com.zirakusa.nivel.data.Settings
import com.zirakusa.nivel.data.SlopeUnit
import com.zirakusa.nivel.data.Tilt
import com.zirakusa.nivel.mcp.LiveReading
import com.zirakusa.nivel.ui.theme.Accent
import com.zirakusa.nivel.ui.theme.ThemeMode

/** The bottom bar: «Herramientas» (the grid of every tool) first. */
enum class Tab { HOME, LEVEL, PLUMB, INCLINE, RULER, CAMERA, SETTINGS }

/** Pages over the tabs. */
enum class Page { MAIN, MEASUREMENTS, AREA, PLAN, AR, CAPTURES, CALC, CONVERT, BOARDS, SHEETS, MITER, PHOTO, FORMS, EMT, BUILD, ROOM, MATERIALS, PROJECTS, SONAR, QUAKE, MOTOR, AIR, SCOPE, MOTION }

/**
 * The only owner of what the screens show: the smoothed gravity (in screen axes) and everything measured from it, the
 * settings and the saved measurements. [smoothing] is the low-pass factor (1 = none, for tests). The sensor feeds [onGravity]; the screens only read and call.
 */
class LevelState(values: KeyValues, private val now: () -> Long = System::currentTimeMillis, smoothing: Double = 0.15,
    private val onLevel: () -> Unit = {}) {
    private val settings = Settings(values)
    private val store = MeasurementStore(values)
    private val filter = LowPass(smoothing)
    private val pendulum = Pendulum()
    private var lastAt = 0L

    var tab by mutableStateOf(Tab.HOME)
    /** «Ajustes» opens on «Conexión IPC con Gateway Hub» (from its notification). */
    var openHub by mutableStateOf(false)
    var page by mutableStateOf(Page.MAIN)

    /** Gravity in screen axes (x right, y up, z out of the screen), smoothed; null until the sensor answers. */
    var gravity by mutableStateOf<DoubleArray?>(null); private set
    var plumb by mutableDoubleStateOf(0.0); private set
    var calibration by mutableStateOf(settings.calibration); private set
    var unit by mutableStateOf(settings.unit); private set
    var keepScreenOn by mutableStateOf(settings.keepScreenOn); private set
    var sound by mutableStateOf(settings.sound); private set
    var inches by mutableStateOf(settings.inches); private set
    /** Ajustes › Unidad de longitud: what lengths, areas and volumes are shown in everywhere. */
    var lengthUnit by mutableStateOf(settings.lengthUnit); private set
    fun changeLengthUnit(next: com.zirakusa.nivel.data.LengthUnit) { lengthUnit = next; settings.lengthUnit = next }
    var themeMode by mutableStateOf(settings.theme?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK); private set
    var accent by mutableStateOf(settings.accent?.let { runCatching { Accent.valueOf(it) }.getOrNull() } ?: Accent.LIMA); private set
    /** Inclinómetro › Referencia: true = the screen lies on the surface (cara frontal). */
    var front by mutableStateOf(false)
    var measurements by mutableStateOf(store.list()); private set

    var torch by mutableStateOf(false)
    var cameraAllowed by mutableStateOf(false)

    /** Cámara › Metro (instead of the horizon). */
    var metro by mutableStateOf(false)
    /** Metro: how high the phone is held, in metres. */
    var phoneHeight by mutableDoubleStateOf(settings.phoneHeight); private set
    /** Metro › «Techo»: the cross aims at the ceiling instead of the floor. */
    var ceiling by mutableStateOf(false)
    var ceilingHeight by mutableDoubleStateOf(settings.ceilingHeight); private set
    fun changeCeilingHeight(metres: Double) { ceilingHeight = Distance.clampCeiling(metres); settings.ceilingHeight = ceilingHeight }
    /** After «Fijar base» at the foot of a wall and aiming where it meets the ceiling: that height is the ceiling's. */
    fun objectIsCeiling(): Boolean { val h = objectHeight?.takeIf { it >= Distance.MIN_CEILING } ?: return false; changeCeilingHeight(h); return true }
    /** Metro: the distance fixed with «Fijar base»; then the cross measures heights. */
    var base by mutableStateOf<Double?>(null); private set

    private var wasLevel = false

    val raw: Tilt get() = gravity?.let { Angles.tilt(it[0], it[1], it[2]) } ?: Tilt.ZERO
    /** The bubble's tilt, after «Calibrar». */
    val tilt: Tilt get() = raw - calibration
    val level get() = gravity != null && tilt.isLevel()
    val roll: Double get() = gravity?.let { Angles.roll(it[0], it[1]) } ?: 0.0
    val incline: Tilt get() = gravity?.let { Plumb.incline(it[0], it[1], it[2], front) } ?: Tilt.ZERO

    /** How far below the horizon the back camera looks ([Distance.pitch]). */
    val pitch: Double? get() = gravity?.let { Distance.pitch(it[0], it[1], it[2]) }
    /** Metro: the distance to the floor under the cross; null when it points at or above the horizon. */
    val distance: Double? get() = pitch?.let { if (ceiling) Distance.toCeilingPoint(ceilingHeight, phoneHeight, it) else Distance.toBase(phoneHeight, it) }
    val uncertainty: Double? get() = pitch?.let { if (ceiling) Distance.ceilingUncertainty(ceilingHeight, phoneHeight, it) else Distance.uncertainty(phoneHeight, it) }
    /** Metro, after «Fijar base»: the height of what the cross points at. */
    val objectHeight: Double? get() = base?.let { b -> pitch?.let { Distance.heightAt(phoneHeight, b, it) } }

    /** «Fijar base»: the distance now is the object's; false when there is none (cross above the horizon). */
    fun fixBase(): Boolean { if (ceiling) return false; base = distance ?: return false; return true }
    fun clearBase() { base = null }
    /** − / + next to «Altura del teléfono», in metres. */
    fun changePhoneHeight(metres: Double) { phoneHeight = Distance.clampHeight(metres); settings.phoneHeight = phoneHeight }

    /** One sensor sample in the phone's axes; [rotation] is the display's (0–3). */
    fun onGravity(gx: Double, gy: Double, gz: Double, rotation: Int = 0, at: Long = now()) {
        // Smoothed in the phone's own axes and turned into the screen's afterwards: when the display turns, the bubble
        // moves at once instead of sweeping across the screen while a filter over the old axes catches up.
        val smooth = filter.filter(doubleArrayOf(gx, gy, gz))
        val (sx, sy) = Angles.toScreen(smooth[0], smooth[1], rotation)
        val g = doubleArrayOf(sx, sy, smooth[2])
        gravity = g
        plumb = pendulum.step(Plumb.deviation(g[0], g[1]), if (lastAt == 0L) 0.0 else (at - lastAt) / 1000.0)
        lastAt = at
        LiveReading.latest = Reading(raw, at, Distance.pitch(g[0], g[1], g[2]))
        val isLevel = level
        if (isLevel && !wasLevel && sound) onLevel()
        wasLevel = isLevel
    }

    /** «Calibrar»: what the phone reads now becomes zero. */
    fun calibrate() { calibration = raw; settings.calibration = raw }
    fun resetCalibration() { calibration = Tilt.ZERO; settings.calibration = Tilt.ZERO }

    fun changeUnit(next: SlopeUnit) { unit = next; settings.unit = next }
    fun changeKeepScreenOn(on: Boolean) { keepScreenOn = on; settings.keepScreenOn = on }
    fun changeSound(on: Boolean) { sound = on; settings.sound = on }
    fun changeInches(on: Boolean) { inches = on; settings.inches = on }
    fun changeTheme(mode: ThemeMode) { themeMode = mode; settings.theme = mode.name }
    fun changeAccent(next: Accent) { accent = next; settings.accent = next.name }

    /** «Guardar medición» on the screen that is open. */
    fun save(): Measurement? {
        if (gravity == null) return null
        if (tab == Tab.CAMERA && metro) {
            val far = base ?: distance ?: return null
            return store.add(Mode.DISTANCE, Tilt(far, if (base != null) objectHeight ?: 0.0 else 0.0), now()).also { measurements = store.list() }
        }
        val (mode, value) = when (tab) {
            Tab.PLUMB -> Mode.PLUMB to Tilt(plumb, 0.0)
            Tab.INCLINE -> Mode.INCLINE to incline.let { Tilt(it.y, it.x) }
            else -> Mode.LEVEL to tilt
        }
        return store.add(mode, value, now()).also { measurements = store.list() }
    }

    /** No room for another measurement: [save] and [saveArea] give null and nothing is lost. */
    val measurementsFull get() = measurements.size >= MeasurementStore.MAX
    fun delete(id: Long) { store.delete(id); measurements = store.list() }

    /** Área por puntos: the page's own state ([AreaState]); «Guardar» keeps its m² and perimeter in Mediciones. */
    val area = AreaState()
    /** Metro AR (ARCore), while its page is open. */
    val ar = ArState()
    /** «Capturas»: Metro AR's photos with their measures (the list; the files are the activity's). */
    val captures = com.zirakusa.nivel.data.CaptureStore(values)
    /** «Formularios». */
    val forms = com.zirakusa.nivel.data.FormStore(values)
    /** «Doblado EMT». */
    val emt = EmtState(com.zirakusa.nivel.data.EmtStore(values), now)
    /** «Obra»: calculators, room by hand, materials, projects, favourites. */
    val build = BuildState(values, now)
    /** The workshop pages' own state (calculator, converter, cut lists, mitre, photo). */
    val workshop = WorkshopState()
    /** Cut plans and mitres kept with a name. */
    val plans = com.zirakusa.nivel.data.SavedPlanStore(values)
    var planList by mutableStateOf(plans.list()); private set
    val plansFull get() = planList.size >= com.zirakusa.nivel.data.SavedPlans.MAX
    /** False when there is no room: nothing is saved nor lost. */
    fun savePlan(name: String, kind: com.zirakusa.nivel.data.SavedPlans.Kind): Boolean = (plans.save(name, kind, workshop.inputs(kind), now()) != null).also { planList = plans.list() }
    fun deletePlan(id: Long) { plans.delete(id); planList = plans.list() }
    /** «Anotar foto o PDF» (the picture stays in memory only). */
    val photo = PhotoState()
    /** «Capturas»: the folder open, the search and whether the bin is shown; [captureList] reread after each change. */
    var captureFolder by mutableStateOf<Long?>(null)
    var captureQuery by mutableStateOf("")
    var captureBin by mutableStateOf(false)
    var captureOrder by mutableStateOf(captures.order)
    var captureList by mutableStateOf(captures.all()); private set
    fun capturesChanged() { captureList = captures.all() }
    fun changeCaptureOrder(o: com.zirakusa.nivel.data.CaptureStore.Order) { captureOrder = o; captures.order = o }
    /** The photo shown big in «Capturas». */
    var captureOpen by mutableStateOf<Long?>(null)
    var captureGrid by mutableStateOf(captures.grid)
    fun changeCaptureGrid(on: Boolean) { captureGrid = on; captures.grid = on }
    /** Selection mode in Capturas: the ids chosen (empty = not selecting). */
    var captureSelected by mutableStateOf<Set<Long>>(emptySet())
    /** «Formularios»: the forms and the one open. */
    var formList by mutableStateOf(forms.list()); private set
    var formOpen by mutableStateOf<Long?>(null)
    val formsFull get() = formList.size >= com.zirakusa.nivel.data.FormStore.MAX
    fun saveForm(form: com.zirakusa.nivel.data.Forms.Form): Boolean = forms.save(form.copy(updated = now())).also { formList = forms.list() }
    fun deleteForm(id: Long) { forms.delete(id); formList = forms.list(); if (formOpen == id) formOpen = null }
    /** Null when there is no room for another. */
    fun newForm(name: String): Long? {
        val id = forms.nextId()
        if (!saveForm(com.zirakusa.nivel.data.Forms.Form(id, name.trim().take(60).ifEmpty { "Formulario $id" }, emptyList(), emptyList(), now()))) return null
        formOpen = id; return id
    }
    fun nowMs() = now()
    /** «Copiar» in Formularios: a row's values or a field, until pasted (memory only). */
    var copiedRow by mutableStateOf<Map<String, String>?>(null)
    var copiedField by mutableStateOf<com.zirakusa.nivel.data.Forms.Field?>(null)

    /** Android's back: out of a sub-page first, then to the page's parent, then to «Herramientas». */
    fun back() {
        when {
            page == Page.PLAN -> page = Page.AREA
            page == Page.CAPTURES && captureSelected.isNotEmpty() -> captureSelected = emptySet()
            page == Page.CAPTURES && captureOpen != null -> captureOpen = null
            page == Page.CAPTURES && captureBin -> captureBin = false
            page == Page.CAPTURES && captureQuery.isNotEmpty() -> captureQuery = ""
            page == Page.CAPTURES && captureFolder != null -> captureFolder = captureList.firstOrNull { it.id == captureFolder }?.folder
            page == Page.BUILD && build.open != null && !build.direct -> build.open = null
            page == Page.PROJECTS && build.projectEditing -> build.projectEditing = false
            page == Page.PROJECTS && build.projectOpen != null -> build.projectOpen = null
            page == Page.FORMS && formOpen != null -> formOpen = null
            page != Page.MAIN -> page = Page.MAIN
            tab == Tab.HOME && build.query.isNotEmpty() -> build.query = ""
            else -> tab = Tab.HOME
        }
    }

    /** A card of «Herramientas» opens its tool: a tab, a page, or Metro AR already in one of its nine modes. */
    fun open(tool: Tool) {
        tool.tab?.let { tab = it; page = Page.MAIN }
        tool.page?.let { page = it }
        tool.ar?.let { ar.select(it); page = Page.AR }
        if (tool == Tool.METRO) { tab = Tab.CAMERA; metro = true }
        if (tool == Tool.HORIZON) { tab = Tab.CAMERA; metro = false }
    }
    /** A calculator from Inicio (search or favourite) or one of its groups. */
    fun openCalc(d: com.zirakusa.nivel.data.Build.Def) { build.group = d.group; build.open = d.id; build.direct = true; page = Page.BUILD }
    fun openGroup(g: com.zirakusa.nivel.data.Build.Group) { build.group = g; build.open = null; build.direct = false; page = Page.BUILD }
    fun saveArea(): Measurement? {
        val shape = area.result.shape ?: return null
        return store.add(Mode.AREA, Tilt(shape.area, shape.perimeter), now()).also { measurements = store.list() }
    }
    /** «Laboratorio» › «Guardar medición»: null when there is no room. */
    fun keep(mode: Mode, x: Double, y: Double): Measurement? = store.add(mode, Tilt(x, y), now()).also { measurements = store.list() }
    /** Where the back camera points around you (degrees, [com.zirakusa.nivel.HeadingSensor]); null without the sensor. */
    var heading by mutableStateOf<Double?>(null)

    /** Metro › «＋ Lado»: the distance now becomes the triangle's next side (a, b, c). Which one, or null when not aimed. */
    fun metroSide(): Int? = distance?.let(area::addSide)
    /**
     * Metro › «＋ Punto»: standing still, the corner under the cross becomes the next point, from its distance and how far
     * the phone turned. Its number, or null when not aimed or the phone has no gyroscope.
     */
    fun metroPoint(): Int? { val d = distance ?: return null; val h = heading ?: return null; return area.addPolar(d, h) }

    /** The last distance taken with the metro or the sonar (saved in Mediciones), to fill a side; null when there is none. */
    val lastMetro: Double? get() = measurements.firstOrNull { it.mode == Mode.DISTANCE || it.mode == Mode.SONAR }?.x
}
