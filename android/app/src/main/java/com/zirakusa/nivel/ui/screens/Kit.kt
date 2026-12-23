package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.ui.theme.LevelColors

/** The length unit chosen in Ajustes (mm, cm, m, in, ft, yd), for every screen that shows a length. */
val LocalLengthUnit = androidx.compose.runtime.compositionLocalOf { com.zirakusa.nivel.data.LengthUnit.M }

/** A length, an area and a volume in the unit chosen. */
@Composable fun len(metres: Double) = com.zirakusa.nivel.data.Units.length(metres, LocalLengthUnit.current)
@Composable fun sq(m2: Double) = com.zirakusa.nivel.data.Units.area(m2, LocalLengthUnit.current)

/** The workshop pages' frame: topographic background, back button, title and a scrolling list. */
@Composable fun ToolPage(title: String, onBack: () -> Unit, right: @Composable RowScope.() -> Unit = {}, content: LazyListScope.() -> Unit) =
    Column(Modifier.fillMaxSize().topo().systemBarsPadding()) {
        TopRow(title, left = { RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = onBack) }, right = right)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }

/** A rounded card in the theme's colour. */
@Composable fun Box16(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LevelColors.Card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)

/** A row of pills that scrolls sideways (units, categories, sides); [selected] in the accent. */
@Composable fun Chips(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) =
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, label ->
            Text(label, Modifier.clip(CircleShape).background(if (i == selected) LevelColors.Accent else LevelColors.Chip)
                .clickable(onClickLabel = label) { onSelect(i) }.padding(horizontal = 14.dp, vertical = 8.dp),
                color = if (i == selected) LevelColors.OnAccent else LevelColors.Text, fontSize = 14.sp, maxLines = 1,
                fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal)
        }
    }

/** The big answer of a page and a line under it. */
@Composable fun Answer(big: String, small: String = "") = Box16 {
    Text(big, Modifier.fillMaxWidth(), color = LevelColors.AccentText, fontFamily = FontFamily.Monospace, fontSize = 30.sp,
        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    if (small.isNotEmpty()) Text(small, Modifier.fillMaxWidth(), color = LevelColors.Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
}

/** Any text (a name, an expression, a formula), up to [max] characters. */
@Composable fun TextInput(value: String, label: String, modifier: Modifier = Modifier, max: Int = 60, onChange: (String) -> Unit) =
    OutlinedTextField(value, { onChange(it.take(max)) }, modifier, label = { Text(label) }, singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = LevelColors.Text, unfocusedTextColor = LevelColors.Text,
            focusedBorderColor = LevelColors.Accent, focusedLabelColor = LevelColors.AccentText, cursorColor = LevelColors.Accent))

/** The accent button. */
@Composable fun AccentButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Button(onClick, modifier, colors = ButtonDefaults.buttonColors(LevelColors.Accent, LevelColors.OnAccent)) { Text(text) }

/** A short grey explanation. */
@Composable fun Hint(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = LevelColors.Muted, fontSize = 13.sp)

/** A number or a length («12 3/8», «3,5»), with the phone's numeric keyboard. */
@Composable fun LengthInput(value: String, label: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) =
    OutlinedTextField(value, { onChange(it.take(24)) }, modifier, label = { Text(label, maxLines = 1) }, singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = LevelColors.Text, unfocusedTextColor = LevelColors.Text,
            focusedBorderColor = LevelColors.Accent, focusedLabelColor = LevelColors.AccentText, cursorColor = LevelColors.Accent))

/** Something kept with a name: tap to open it, bin to delete it. */
@Composable fun NamedRow(name: String, onOpen: () -> Unit, onDelete: () -> Unit) =
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 12.dp), color = LevelColors.AccentText, fontSize = 16.sp)
        RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete), onClick = onDelete)
    }

/** A list at its limit says so: the new one is refused and what is kept is never dropped. */
@Composable internal fun FullNote(max: Int) = Text(stringResource(R.string.list_full, max), color = LevelColors.Danger, fontSize = 14.sp)
