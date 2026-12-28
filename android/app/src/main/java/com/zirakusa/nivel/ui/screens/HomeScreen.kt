package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Build
import com.zirakusa.nivel.data.Favourites
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Tool
import com.zirakusa.nivel.ui.theme.LevelColors

/** One card of Inicio: a tool, a group of calculators or (in search and favourites) one calculator. [words] is what search looks in. */
private class HomeCard(val id: String, val title: String, val example: String, val words: List<String>, val open: () -> Unit, val glyph: @Composable (Modifier) -> Unit)

/**
 * «Herramientas»: search and favourites first, then every tool as a card with its own drawing, its name and a short
 * example, in groups. The star keeps a card at the top; search also finds each calculator by name. (Metro AR's nine only
 * show when the phone can run ARCore.)
 */
@Composable fun HomeScreen(state: LevelState, actions: AppActions) {
    val b = state.build
    val system = Build.System.of(state.lengthUnit)
    val tools = Tool.entries.filter { when { it.group == Tool.Group.AR -> actions.arOffered; it == Tool.AIR -> actions.labOffered && actions.airOffered; it.group == Tool.Group.LAB -> actions.labOffered; else -> true } }.associateWith { t ->
        val title = stringResource(titleOf(t)); val example = stringResource(exampleOf(t))
        HomeCard(t.name, title, example, listOf(title, example, stringResource(groupName(t.group))), { if (t.group == Tool.Group.AR && !state.cameraAllowed) actions.askCamera(); state.open(t) }) { ToolGlyph(t, it) }
    }
    val calcs = Build.all.map { d ->
        val title = stringResource(buildTitles.getValue(d.id)); val group = stringResource(buildGroups.getValue(d.group.key))
        HomeCard("calc:" + d.id, title, group, listOf(title, group) + d.inputs.map { stringResource(buildLabels.getValue(it.key)) }, { state.openCalc(d) }) { CalcGlyph(d, system, it) }
    }
    val groups = Build.Group.entries.map { g ->
        val title = stringResource(buildGroups.getValue(g.key)); val own = Build.all.filter { it.group == g }
        HomeCard("group:" + g.key, title, own.map { stringResource(buildTitles.getValue(it.id)) }.joinToString(), listOf(title), { state.openGroup(g) }) { CalcGlyph(own.first(), system, it) }
    }
    val all = tools.values + groups + calcs
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize().topo().statusBarsPadding().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.app_name), Modifier.padding(start = 4.dp, top = 12.dp), fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                TextInput(b.query, stringResource(R.string.home_search), Modifier.fillMaxWidth(), max = 40) { b.query = it }
            }
        }
        if (b.query.isNotBlank()) {
            val found = all.filter { Favourites.matches(b.query, it.words) }
            if (found.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Hint(stringResource(R.string.home_search_none), Modifier.padding(4.dp)) }
            items(found, key = { it.id }) { ToolCard(it, it.id in b.favourites) { b.star(it.id) } }
        } else {
            val starred = b.favourites.mapNotNull { id -> all.firstOrNull { it.id == id } }
            if (starred.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { GroupTitle(R.string.home_favourites) }
                items(starred, key = { "star:" + it.id }) { ToolCard(it, true) { b.star(it.id) } }
            }
            Tool.Group.entries.forEach { group ->
                val cards = tools.filterKeys { it.group == group }.values + if (group == Tool.Group.BUILD) groups else emptyList()
                if (cards.isEmpty()) return@forEach
                item(span = { GridItemSpan(maxLineSpan) }) { GroupTitle(groupName(group)) }
                items(cards, key = { it.id }) { ToolCard(it, it.id in b.favourites) { b.star(it.id) } }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Text("", Modifier.padding(bottom = 12.dp)) }
    }
}

@Composable private fun GroupTitle(text: Int) = Text(stringResource(text), Modifier.padding(start = 4.dp, top = 8.dp), color = LevelColors.Muted, fontSize = 15.sp)

@Composable private fun ToolCard(c: HomeCard, starred: Boolean, onStar: () -> Unit) =
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LevelColors.Card).clickable(onClickLabel = c.title, onClick = c.open)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            c.glyph(Modifier.size(44.dp).aspectRatio(1f))
            Text(c.title, color = LevelColors.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(c.example, color = LevelColors.Muted, fontSize = 12.sp, maxLines = 2, minLines = 2, lineHeight = 15.sp, overflow = TextOverflow.Ellipsis)
        }
        val label = stringResource(if (starred) R.string.home_unstar else R.string.home_star, c.title)
        Box(Modifier.align(Alignment.TopEnd).size(48.dp).clickable(onClickLabel = label, onClick = onStar), contentAlignment = Alignment.Center) {
            Icon(if (starred) Icons.Filled.Star else Icons.Outlined.StarBorder, label, Modifier.size(22.dp), tint = if (starred) LevelColors.AccentText else LevelColors.Muted)
        }
    }

private fun groupName(g: Tool.Group) = when (g) {
    Tool.Group.BUILD -> R.string.group_build
    Tool.Group.LEVEL -> R.string.group_level; Tool.Group.MEASURE -> R.string.group_measure; Tool.Group.AR -> R.string.group_ar
    Tool.Group.WORKSHOP -> R.string.group_workshop; Tool.Group.LAB -> R.string.group_lab; Tool.Group.KEEP -> R.string.group_keep
}

/** The tool's name on its card (and in Metro AR's mode row for the nine AR tools). */
fun titleOf(t: Tool): Int = when (t) {
    Tool.LEVEL -> R.string.tab_level; Tool.PLUMB -> R.string.plumb_title; Tool.INCLINE -> R.string.incline_title
    Tool.HORIZON -> R.string.camera_horizon; Tool.RULER -> R.string.tab_ruler; Tool.METRO -> R.string.camera_metro
    Tool.AREA -> R.string.area_title; Tool.PLAN -> R.string.plan_title
    Tool.AR_LINE -> R.string.ar_line; Tool.AR_HEIGHT -> R.string.ar_height; Tool.AR_ANGLE -> R.string.ar_angle
    Tool.AR_DISTANCE -> R.string.ar_distance; Tool.AR_POLYLINE -> R.string.ar_polyline; Tool.AR_RECTANGLE -> R.string.ar_rectangle
    Tool.AR_CIRCLE -> R.string.ar_circle; Tool.AR_AREA -> R.string.ar_area; Tool.AR_VOLUME -> R.string.ar_volume
    Tool.EMT -> R.string.emt_title; Tool.ROOM -> R.string.room_title; Tool.MATERIALS -> R.string.materials_title; Tool.PROJECTS -> R.string.projects_title
    Tool.CALC -> R.string.calc_title; Tool.CONVERT -> R.string.convert_title; Tool.BOARDS -> R.string.boards_title
    Tool.SHEETS -> R.string.sheets_title; Tool.MITER -> R.string.miter_title; Tool.PHOTO -> R.string.photo_title
    Tool.SONAR -> R.string.lab_sonar; Tool.QUAKE -> R.string.lab_quake; Tool.MOTOR -> R.string.lab_motor
    Tool.AIR -> R.string.lab_air; Tool.SCOPE -> R.string.lab_scope; Tool.MOTION -> R.string.lab_motion
    Tool.FORMS -> R.string.forms_title; Tool.CAPTURES -> R.string.captures_title; Tool.MEASUREMENTS -> R.string.measurements
}

private fun exampleOf(t: Tool): Int = when (t) {
    Tool.LEVEL -> R.string.ex_level; Tool.PLUMB -> R.string.ex_plumb; Tool.INCLINE -> R.string.ex_incline; Tool.HORIZON -> R.string.ex_horizon
    Tool.RULER -> R.string.ex_ruler; Tool.METRO -> R.string.ex_metro; Tool.AREA -> R.string.ex_area; Tool.PLAN -> R.string.ex_plan
    Tool.AR_LINE -> R.string.ex_ar_line; Tool.AR_HEIGHT -> R.string.ex_ar_height; Tool.AR_ANGLE -> R.string.ex_ar_angle
    Tool.AR_DISTANCE -> R.string.ex_ar_distance; Tool.AR_POLYLINE -> R.string.ex_ar_polyline; Tool.AR_RECTANGLE -> R.string.ex_ar_rectangle
    Tool.AR_CIRCLE -> R.string.ex_ar_circle; Tool.AR_AREA -> R.string.ex_ar_area; Tool.AR_VOLUME -> R.string.ex_ar_volume
    Tool.EMT -> R.string.ex_emt; Tool.ROOM -> R.string.ex_room; Tool.MATERIALS -> R.string.ex_materials; Tool.PROJECTS -> R.string.ex_projects
    Tool.CALC -> R.string.ex_calc; Tool.CONVERT -> R.string.ex_convert; Tool.BOARDS -> R.string.ex_boards; Tool.SHEETS -> R.string.ex_sheets
    Tool.MITER -> R.string.ex_miter; Tool.PHOTO -> R.string.ex_photo; Tool.FORMS -> R.string.ex_forms; Tool.CAPTURES -> R.string.ex_captures
    Tool.MEASUREMENTS -> R.string.ex_measurements
    Tool.SONAR -> R.string.ex_sonar; Tool.QUAKE -> R.string.ex_quake; Tool.MOTOR -> R.string.ex_motor
    Tool.AIR -> R.string.ex_air; Tool.SCOPE -> R.string.ex_scope; Tool.MOTION -> R.string.ex_motion
}
