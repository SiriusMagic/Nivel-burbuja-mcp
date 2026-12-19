package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.CaptureStore
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors
import java.text.DateFormat
import java.util.Date

/**
 * «Capturas»: the Metro AR pictures with their measures, in folders, searchable and in the order chosen. «Eliminar»
 * sends one to the bin, where it waits 30 days before going for good. Everything stays on the phone.
 */
@Composable fun CapturesScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val changed = state.captureList
    val store = state.captures
    val open = state.captureOpen?.let { id -> state.captureList.firstOrNull { it.id == id } }
    if (open != null && !open.isFolder) return CaptureViewer(state, actions, open) { state.captureOpen = null }
    if (state.captureBin) return BinScreen(state, actions) { state.captureBin = false }
    val folder = state.captureList.firstOrNull { it.id == state.captureFolder }
    val list = store.list(state.captureFolder, state.captureQuery, state.captureOrder)
    var naming by remember { mutableStateOf<String?>(null) }
    val orders = CaptureStore.Order.entries
    val selecting = state.captureSelected.isNotEmpty()
    ToolPage(folder?.title ?: stringResource(R.string.captures_title), onBack = { if (state.captureFolder != null) state.captureFolder = folder?.folder else onBack() }, right = {
        RoundButton(Icons.Outlined.CreateNewFolder, stringResource(R.string.captures_new_folder)) { naming = "" }
        RoundButton(Icons.Outlined.Delete, stringResource(R.string.captures_bin)) { state.captureBin = true }
    }) {
        if (selecting) item { SelectionBar(state, actions) } else item { Hint(stringResource(R.string.captures_select_hint)) }
        item { TextInput(state.captureQuery, stringResource(R.string.captures_search), Modifier.fillMaxWidth()) { state.captureQuery = it } }
        item { Row(verticalAlignment = Alignment.CenterVertically) {
            Chips(listOf(R.string.order_newest, R.string.order_oldest, R.string.order_az, R.string.order_za).map { stringResource(it) },
                orders.indexOf(state.captureOrder), Modifier.weight(1f)) { state.changeCaptureOrder(orders[it]) }
            RoundButton(if (state.captureGrid) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                stringResource(if (state.captureGrid) R.string.captures_list else R.string.captures_grid)) { state.changeCaptureGrid(!state.captureGrid) }
        } }
        naming?.let { name -> item { Box16 {
            TextInput(name, stringResource(R.string.captures_folder_name), Modifier.fillMaxWidth()) { naming = it }
            AccentButton(stringResource(R.string.captures_new_folder)) { store.addFolder(name, state.nowMs(), state.captureFolder); naming = null; state.capturesChanged() }
        } } }
        if (list.isEmpty()) item { Hint(stringResource(R.string.captures_empty)) }
        val tap: (CaptureStore.Entry) -> Unit = { e ->
            when {
                selecting -> state.captureSelected = state.captureSelected.let { if (e.id in it) it - e.id else it + e.id }
                e.isFolder -> { state.captureFolder = e.id; state.captureQuery = "" }
                else -> state.captureOpen = e.id
            }
        }
        val hold: (CaptureStore.Entry) -> Unit = { e -> state.captureSelected = state.captureSelected + e.id }
        if (state.captureGrid) items(list.chunked(3)) { row -> CaptureGridRow(row, state.captureSelected, actions, tap, hold) }
        else items(list, key = { it.id }) { e -> CaptureRow(e, actions, selected = e.id in state.captureSelected, onHold = { hold(e) }) { tap(e) } }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable private fun CaptureRow(e: CaptureStore.Entry, actions: AppActions, trailing: @Composable () -> Unit = {}, selected: Boolean = false,
    onHold: (() -> Unit)? = null, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (selected) LevelColors.Chip else LevelColors.Card)
        .combinedClickable(onLongClick = onHold, onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(LevelColors.Chip), contentAlignment = Alignment.Center) {
            val thumb = e.file?.let { remember(it) { actions.thumbnail(it, 160) } }
            if (thumb != null) Image(thumb.asImageBitmap(), null, Modifier.size(64.dp), contentScale = ContentScale.Crop)
            else Icon(Icons.Outlined.Folder, null, tint = LevelColors.Muted)
        }
        Column(Modifier.weight(1f)) {
            Text(e.title, color = LevelColors.Text, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(e.updated)), color = LevelColors.Muted, fontSize = 12.sp)
            e.measures.firstOrNull()?.let { Text(it, color = LevelColors.AccentText, fontSize = 13.sp, maxLines = 1) }
        }
        trailing()
    }

@Composable private fun CaptureViewer(state: LevelState, actions: AppActions, e: CaptureStore.Entry, onBack: () -> Unit) {
    val store = state.captures
    var title by remember(e.id) { mutableStateOf(e.title) }
    var moving by remember { mutableStateOf(false) }
    ToolPage(e.title, onBack, right = {
        e.file?.let { f -> RoundButton(Icons.Outlined.Share, stringResource(R.string.share)) { actions.shareCapture(f) } }
        RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { store.trash(e.id, state.nowMs()); state.capturesChanged(); onBack() }
    }) {
        item {
            val pic = e.file?.let { remember(it) { actions.thumbnail(it, 1600) } }
            if (pic != null) Image(pic.asImageBitmap(), e.title, Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.FillWidth)
        }
        item { Box16 { e.measures.forEach { Text(it, color = LevelColors.Text, fontSize = 15.sp) } } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextInput(title, stringResource(R.string.captures_title_field), Modifier.weight(1f)) { title = it }
            OutlinedButton({ store.rename(e.id, title, state.nowMs()); state.capturesChanged() }) { Text(stringResource(R.string.captures_rename), color = LevelColors.Text) }
        } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            e.file?.let { f -> AccentButton(stringResource(R.string.save_png)) { actions.saveCapture(f) } }
            if (actions.galleryOffered) e.file?.let { f -> OutlinedButton({ actions.saveToGallery(listOf(f)) }) { Text(stringResource(R.string.captures_gallery), color = LevelColors.Text) } }
            OutlinedButton({ moving = !moving }) {
                Icon(Icons.AutoMirrored.Outlined.DriveFileMove, null, tint = LevelColors.Text); Text(" " + stringResource(R.string.captures_move), color = LevelColors.Text)
            }
        } }
        if (moving) {
            val folders = state.captureList.filter { it.isFolder && it.deleted == null }
            item { Chips(listOf(stringResource(R.string.captures_root)) + folders.map { it.title }, (folders.indexOfFirst { it.id == e.folder } + 1)) { i ->
                store.move(e.id, if (i == 0) null else folders[i - 1].id, state.nowMs()); state.capturesChanged(); moving = false
            } }
        }
    }
}

@Composable private fun BinScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val store = state.captures
    val now = state.nowMs()
    @Suppress("UNUSED_VARIABLE") val changed = state.captureList
    val bin = store.bin()
    ToolPage(stringResource(R.string.captures_bin), onBack) {
        item { Hint(stringResource(R.string.captures_bin_hint)) }
        if (bin.isEmpty()) item { Hint(stringResource(R.string.captures_bin_empty)) }
        items(bin, key = { it.id }) { e ->
            CaptureRow(e, actions, trailing = {
                Column(horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.captures_days_left, store.daysLeft(e, now)), color = LevelColors.Muted, fontSize = 12.sp)
                    Row {
                        RoundButton(Icons.Outlined.Restore, stringResource(R.string.captures_restore)) { store.restore(e.id); state.capturesChanged() }
                        RoundButton(Icons.Outlined.Delete, stringResource(R.string.captures_erase)) { actions.deleteFiles(store.erase(e.id)); state.capturesChanged() }
                    }
                }
            }) {}
        }
    }
}
