package com.zirakusa.nivel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.Build
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.Favourites
import com.zirakusa.nivel.data.KeyValues
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.MaterialStore
import com.zirakusa.nivel.data.ProjectStore
import com.zirakusa.nivel.data.Room

/** The building pages: which calculator is open and what is typed in each (while the app is open), the room by hand, the materials, the projects and Inicio's search and favourites. */
class BuildState(values: KeyValues, private val now: () -> Long) {
    // ---- Calculators ----
    var group by mutableStateOf(Build.Group.AREAS)
    /** Null = the group's list. */
    var open by mutableStateOf<String?>(null)
    /** Opened from Inicio (search or a favourite): back goes straight there. */
    var direct by mutableStateOf(false)
    private val typed = mutableStateMapOf<String, String>()
    fun texts(d: Build.Def): Map<String, String> = d.inputs.mapNotNull { i -> typed["${d.id}.${i.key}"]?.let { i.key to it } }.toMap()
    fun type(d: Build.Def, key: String, text: String) { typed["${d.id}.$key"] = text.take(40) }
    fun reset(d: Build.Def) = d.inputs.forEach { typed.remove("${d.id}.${it.key}") }

    // ---- Habitación a mano ----
    val walls = mutableStateListOf<Room.Wall>()
    var wallDir by mutableStateOf(Emt.Dir.RIGHT)
    var wallLength by mutableStateOf("")
    var roomHeight by mutableStateOf("")
    val room: Room.Result get() = Room.solve(walls)
    /** Metres from what is typed (a plain number is in [unit]). */
    fun metres(text: String, unit: LengthUnit): Double? = Emt.parse(text, unit)?.let { it * Emt.INCH }
    fun addWall(unit: LengthUnit): Boolean {
        val l = metres(wallLength, unit) ?: return false
        if (walls.size >= Room.MAX_WALLS) return false
        walls += Room.Wall(wallDir, l); wallLength = ""; return true
    }

    // ---- Materials and projects ----
    private val materialStore = MaterialStore(values)
    var materials by mutableStateOf(materialStore.list()); private set
    private fun materials(change: MaterialStore.() -> Unit) { materialStore.change(); materials = materialStore.list() }
    fun addMaterial(name: String, quantity: String, from: String = "") = materials { add(name, quantity, from, now()) }
    fun toggleMaterial(id: Long) = materials { toggle(id) }
    fun deleteMaterial(id: Long) = materials { delete(id) }
    fun clearMaterials() = materials { clearDone() }

    private val projectStore = ProjectStore(values)
    var projects by mutableStateOf(projectStore.list()); private set
    var projectOpen by mutableStateOf<Long?>(null)
    var projectEditing by mutableStateOf(false)
    fun addProject(name: String) { projectStore.add(name, now())?.let { projectOpen = it; projectEditing = true }; projects = projectStore.list() }
    fun renameProject(id: Long, name: String) { projectStore.rename(id, name, now()); projects = projectStore.list() }
    fun toggleRef(id: Long, ref: ProjectStore.Ref) { projectStore.toggle(id, ref, now()); projects = projectStore.list() }
    fun deleteProject(id: Long) { projectStore.delete(id); projects = projectStore.list(); if (projectOpen == id) projectOpen = null }

    // ---- Inicio ----
    var query by mutableStateOf("")
    private val stars = Favourites(values)
    var favourites by mutableStateOf(stars.list()); private set
    fun star(id: String) { stars.toggle(id); favourites = stars.list() }
}
