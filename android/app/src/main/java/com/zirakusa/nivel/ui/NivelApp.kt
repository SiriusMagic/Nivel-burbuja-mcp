package com.zirakusa.nivel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.ui.screens.AreaScreen
import com.zirakusa.nivel.ui.screens.AirScreen
import com.zirakusa.nivel.ui.screens.MotionScreen
import com.zirakusa.nivel.ui.screens.MotorScreen
import com.zirakusa.nivel.ui.screens.QuakeScreen
import com.zirakusa.nivel.ui.screens.ScopeScreen
import com.zirakusa.nivel.ui.screens.SonarScreen
import com.zirakusa.nivel.ui.screens.PlanScreen
import com.zirakusa.nivel.ui.screens.ArScreen
import com.zirakusa.nivel.ui.screens.BoardsScreen
import com.zirakusa.nivel.ui.screens.CalcScreen
import com.zirakusa.nivel.ui.screens.CameraScreen
import com.zirakusa.nivel.ui.screens.CapturesScreen
import com.zirakusa.nivel.ui.screens.ConvertScreen
import com.zirakusa.nivel.ui.screens.BuildScreen
import com.zirakusa.nivel.ui.screens.EmtScreen
import com.zirakusa.nivel.ui.screens.MaterialsScreen
import com.zirakusa.nivel.ui.screens.ProjectsScreen
import com.zirakusa.nivel.ui.screens.RoomScreen
import com.zirakusa.nivel.ui.screens.FormsScreen
import com.zirakusa.nivel.ui.screens.HomeScreen
import com.zirakusa.nivel.ui.screens.MiterScreen
import com.zirakusa.nivel.ui.screens.PhotoScreen
import com.zirakusa.nivel.ui.screens.SheetsScreen
import com.zirakusa.nivel.ui.screens.InclineScreen
import com.zirakusa.nivel.ui.screens.LevelScreen
import com.zirakusa.nivel.ui.screens.MeasurementsScreen
import com.zirakusa.nivel.ui.screens.PlumbScreen
import com.zirakusa.nivel.ui.screens.RulerScreen
import com.zirakusa.nivel.ui.screens.SettingsScreen
import com.zirakusa.nivel.ui.screens.LocalLengthUnit
import com.zirakusa.nivel.ui.screens.isLandscape
import com.zirakusa.nivel.ui.theme.LevelColors

/** What the screens ask of the phone (the activity gives the real ones; tests leave the defaults). */
class AppActions(
    val hasFlash: Boolean = true,
    val torch: (Boolean) -> Unit = {},
    val askCamera: () -> Unit = {},
    val toast: (Int) -> Unit = {},
    val copy: (String) -> Unit = {},
    /** Whether «Metro AR» is offered (ARCore can run here: not on phones Google lists as unsupported). */
    val arOffered: Boolean = false,
    /** «Laboratorio»: its engine runs on this phone's processor; and «Ver el aire» also needs Android 9. */
    val labOffered: Boolean = true,
    val airOffered: Boolean = true,
    /** Android's «Guardar como» for a file named [name] ({date} becomes the date) of a MIME type, then [write] fills it. */
    val saveFile: (name: String, mime: String, write: (java.io.OutputStream) -> Unit) -> Unit = { _, _, _ -> },
    /** Android's «Compartir» for a file made now (the bending sheet, a list); the person picks the app. */
    val shareFile: (name: String, mime: String, write: (java.io.OutputStream) -> Unit) -> Unit = { _, _, _ -> },
    /** «Capturas»: a picture's small copy (null in tests), share one, delete files gone for good. */
    val thumbnail: (String, Int) -> android.graphics.Bitmap? = { _, _ -> null },
    val shareCapture: (String) -> Unit = {},
    val saveCapture: (String) -> Unit = {},
    /** «Guardar en la galería» (Android 10 and up: MediaStore, no permission). */
    val galleryOffered: Boolean = false,
    val saveToGallery: (List<String>) -> Unit = {},
    val deleteFiles: (List<String>) -> Unit = {},
    /** «Anotar foto o PDF»: the photo picker, the file picker for PDFs and another page of the open PDF. */
    val pickPicture: () -> Unit = {},
    val pickPdf: () -> Unit = {},
    val pdfPage: (Int) -> Unit = {},
)

/** The whole app: «Herramientas» (the grid) or another tab with the bottom bar, or a page over it (each workshop tool). */
@Composable fun NivelApp(state: LevelState, actions: AppActions = AppActions(), arCamera: @Composable (Modifier) -> Unit = {}, preview: @Composable (Modifier) -> Unit = {}) =
    androidx.compose.runtime.CompositionLocalProvider(LocalLengthUnit provides state.lengthUnit) { Screens(state, actions, arCamera, preview) }

@Composable private fun Screens(state: LevelState, actions: AppActions, arCamera: @Composable (Modifier) -> Unit, preview: @Composable (Modifier) -> Unit) {
    when (state.page) {
        Page.MEASUREMENTS -> return MeasurementsScreen(state.measurements, state::delete,
            onStart = { state.page = Page.MAIN; state.tab = Tab.LEVEL }) { state.page = Page.MAIN }
        Page.AREA -> return AreaScreen(state, actions) { state.page = Page.MAIN }
        Page.PLAN -> return PlanScreen(state, actions) { state.page = Page.AREA }
        Page.AR -> return ArScreen(state, actions, arCamera) { state.page = Page.MAIN }
        Page.CAPTURES -> return CapturesScreen(state, actions) { state.page = Page.MAIN }
        Page.CALC -> return CalcScreen(state, actions) { state.page = Page.MAIN }
        Page.CONVERT -> return ConvertScreen(state, actions) { state.page = Page.MAIN }
        Page.BOARDS -> return BoardsScreen(state, actions) { state.page = Page.MAIN }
        Page.SHEETS -> return SheetsScreen(state, actions) { state.page = Page.MAIN }
        Page.MITER -> return MiterScreen(state) { state.page = Page.MAIN }
        Page.PHOTO -> return PhotoScreen(state, actions) { state.page = Page.MAIN }
        Page.FORMS -> return FormsScreen(state, actions) { state.page = Page.MAIN }
        Page.EMT -> return EmtScreen(state, actions) { state.page = Page.MAIN }
        Page.BUILD -> return BuildScreen(state, actions) { state.back() }
        Page.ROOM -> return RoomScreen(state) { state.page = Page.MAIN }
        Page.MATERIALS -> return MaterialsScreen(state, actions) { state.page = Page.MAIN }
        Page.PROJECTS -> return ProjectsScreen(state) { state.back() }
        Page.SONAR -> return SonarScreen(state, actions.toast) { state.page = Page.MAIN }
        Page.QUAKE -> return QuakeScreen(actions) { state.page = Page.MAIN }
        Page.MOTOR -> return MotorScreen(state, actions.toast) { state.page = Page.MAIN }
        Page.AIR -> return AirScreen(state, actions) { state.page = Page.MAIN }
        Page.SCOPE -> return ScopeScreen { state.page = Page.MAIN }
        Page.MOTION -> return MotionScreen(state, actions) { state.page = Page.MAIN }
        Page.MAIN -> Unit
    }
    if (state.tab == Tab.CAMERA) return CameraScreen(state, actions, preview)
    val tab: @Composable () -> Unit = {
        when (state.tab) {
            Tab.HOME -> HomeScreen(state, actions)
            Tab.LEVEL -> LevelScreen(state, actions)
            Tab.PLUMB -> PlumbScreen(state, actions, preview)
            Tab.INCLINE -> InclineScreen(state, actions, preview)
            Tab.RULER -> RulerScreen(state) { state.page = Page.AREA }
            Tab.SETTINGS, Tab.CAMERA -> SettingsScreen(state, actions)
        }
    }
    // Sideways the tabs go to a column at the start, so the screens keep their height; the notch and the navigation bar
    // (which then sit on the sides) never cover anything.
    if (isLandscape()) Row(Modifier.fillMaxSize().background(LevelColors.Background)) {
        SideBar(state.tab) { state.tab = it }
        Box(Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))) { tab() }
    } else Column(Modifier.fillMaxSize().background(LevelColors.Background)) {
        Box(Modifier.weight(1f).fillMaxWidth()) { tab() }
        BottomBar(state.tab) { state.tab = it }
    }
}

// Six at most fit; the plumb and the camera open from the grid of «Herramientas».
private val tabs = listOf(
    Triple(Tab.HOME, Icons.Outlined.Apps, R.string.tab_home),
    Triple(Tab.LEVEL, Icons.Outlined.Adjust, R.string.tab_level),
    Triple(Tab.INCLINE, Icons.Outlined.Architecture, R.string.tab_incline),
    Triple(Tab.RULER, Icons.Outlined.Straighten, R.string.tab_ruler),
    Triple(Tab.SETTINGS, Icons.Outlined.Settings, R.string.settings),
)

@Composable private fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) =
    Row(Modifier.fillMaxWidth().background(LevelColors.Card).navigationBarsPadding().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
        tabs.forEach { (tab, icon, label) -> TabButton(icon, stringResource(label), tab == selected, Modifier.weight(1f)) { onSelect(tab) } }
    }

@Composable private fun SideBar(selected: Tab, onSelect: (Tab) -> Unit) =
    Column(Modifier.fillMaxHeight().background(LevelColors.Card)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)).width(84.dp),
        verticalArrangement = Arrangement.Center) {
        tabs.forEach { (tab, icon, label) -> TabButton(icon, stringResource(label), tab == selected, Modifier.fillMaxWidth().weight(1f)) { onSelect(tab) } }
    }

@Composable private fun TabButton(icon: ImageVector, label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) =
    Column(modifier.clickable(onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Box(Modifier.width(52.dp).height(30.dp).clip(CircleShape).background(if (on) LevelColors.Accent else LevelColors.Card),
            contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = if (on) LevelColors.OnAccent else LevelColors.Muted) }
        Text(label, Modifier.padding(top = 3.dp), fontSize = 11.sp, maxLines = 1, color = if (on) LevelColors.Text else LevelColors.Muted,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
    }
