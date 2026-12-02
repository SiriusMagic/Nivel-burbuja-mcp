package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.ui.theme.Accent
import com.zirakusa.nivel.ui.theme.LevelColors
import com.zirakusa.nivel.ui.theme.ThemeMode
import com.zirakusa.familia.ui.AccentChoices
import com.zirakusa.familia.ui.LookPage
import com.zirakusa.familia.ui.ThemeChoices
import com.zirakusa.nivel.IconCard

/** A rounded card of settings. */
@Composable fun Group(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(LevelColors.Card), content = content)

/** One line of a card: title, optional subtitle and an arrow when it opens something. */
@Composable fun Item(title: String, subtitle: String?, onClick: (() -> Unit)?) =
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp)
            if (subtitle != null) Text(subtitle, color = LevelColors.Muted, fontSize = 14.sp)
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = LevelColors.Muted)
    }

/** A line with a switch. */
@Composable fun SwitchItem(title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp)
            Text(subtitle, color = LevelColors.Muted, fontSize = 14.sp)
        }
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = LevelColors.Accent, checkedThumbColor = LevelColors.OnAccent))
    }

/**
 * Ajustes › Temas y personalización: the family's page (module `familia`, copied from Stone) with this app's themes,
 * accents (plus Stone's «Mío») and icon. «Restablecer personalización» brings back the app's own (DARK, LIMA).
 */
@Composable fun ColumnScope.AppLook(mode: ThemeMode, accent: Accent, onMode: (ThemeMode) -> Unit, onAccent: (Accent) -> Unit) = LookPage(
    theme = { ThemeChoices(listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark, R.string.theme_black).map { stringResource(it) }, mode.ordinal) { onMode(ThemeMode.entries[it]) } },
    accent = { AccentChoices(Accent.entries.map { it.color }, Accent.entries.map { stringResource(accentNames.getValue(it)) }, accent.ordinal) {
        onAccent(Accent.entries[it])
    } },
    icon = { IconCard(LevelColors.Card, LevelColors.Text, LevelColors.Muted, LevelColors.Accent) },
    onReset = { onMode(ThemeMode.DARK); onAccent(Accent.LIMA) })

private val accentNames = mapOf(
    Accent.LIMA to R.string.accent_lime, Accent.AMARILLO to R.string.accent_yellow, Accent.NARANJA to R.string.accent_orange,
    Accent.ROSA to R.string.accent_pink, Accent.AZUL to R.string.accent_blue, Accent.VERDE to R.string.accent_green,
)
