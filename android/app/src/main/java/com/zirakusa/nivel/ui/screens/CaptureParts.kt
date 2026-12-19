package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

/** «Rejilla»: three to a row, the picture (or a folder) with its title; a chosen one has an accent border. */
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun CaptureGridRow(row: List<CaptureStore.Entry>, selected: Set<Long>, actions: AppActions,
    onTap: (CaptureStore.Entry) -> Unit, onHold: (CaptureStore.Entry) -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        row.forEach { e ->
            val on = e.id in selected
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(LevelColors.Card)
                .then(if (on) Modifier.border(3.dp, LevelColors.Accent, RoundedCornerShape(14.dp)) else Modifier)
                .combinedClickable(onLongClick = { onHold(e) }, onClick = { onTap(e) })) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).background(LevelColors.Chip), contentAlignment = Alignment.Center) {
                    val thumb = e.file?.let { remember(it) { actions.thumbnail(it, 240) } }
                    if (thumb != null) Image(thumb.asImageBitmap(), e.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(Icons.Outlined.Folder, null, tint = LevelColors.Muted)
                }
                Text(e.title, Modifier.padding(6.dp), color = LevelColors.Text, fontSize = 12.sp, maxLines = 1)
            }
        }
        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
    }

/** Selection mode: how many are chosen, «Marcar todo», «Galería» for all chosen pictures, «Mover» to a folder (or the top), «Eliminar» to the bin, and «×» to stop. */
@Composable internal fun SelectionBar(state: LevelState, actions: AppActions) = Box16 {
    val store = state.captures
    val chosen = state.captureSelected
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.captures_selected, chosen.size), Modifier.weight(1f), color = LevelColors.Text, fontWeight = FontWeight.SemiBold)
        RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { store.trashAll(chosen, state.nowMs()); state.captureSelected = emptySet(); state.capturesChanged() }
        RoundButton(Icons.Outlined.Close, stringResource(R.string.close)) { state.captureSelected = emptySet() }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ state.captureSelected = store.allShown(state.captureFolder, state.captureQuery) }) {
            Text(stringResource(R.string.captures_select_all), color = LevelColors.Text) }
        if (actions.galleryOffered) OutlinedButton({ actions.saveToGallery(store.photosIn(chosen)); state.captureSelected = emptySet() }) {
            Text(stringResource(R.string.captures_gallery), color = LevelColors.Text) }
    }
    Hint(stringResource(R.string.captures_move_to))
    val folders = state.captureList.filter { it.isFolder && it.deleted == null && it.id !in chosen }
    Chips(listOf(stringResource(R.string.captures_root)) + folders.map { it.title }, -1) { i ->
        store.moveAll(chosen, if (i == 0) null else folders[i - 1].id, state.nowMs()); state.captureSelected = emptySet(); state.capturesChanged()
    }
}
