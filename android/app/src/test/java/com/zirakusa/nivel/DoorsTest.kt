package com.zirakusa.nivel

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zirakusa.familia.hub.HubAsk
import com.zirakusa.familia.hub.HubIpc
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.SharedValues
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.NivelApp
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.Tab
import com.zirakusa.nivel.ui.theme.LevelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** Attacks on every door of Herramientas 1.1.1: other apps' orders and the update. What leaves is in McpTest. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-xhdpi")
class DoorsTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()
    private fun state(a: MainActivity) = MainActivity::class.java.getDeclaredField("state").apply { isAccessible = true }.get(a) as LevelState

    /** Whatever another app sends, nothing is photographed, deleted, shared or allowed. */
    @Test fun ordersFromOutsideOnlyShow() {
        shadowOf(app).declareActionUnbindable("com.google.android.play.core.install.BIND_INSTALL_SERVICE")   // no Google Play here: ARCore asks it
        val store = com.zirakusa.nivel.data.MeasurementStore(SharedValues(app)); store.add(Mode.LEVEL, com.zirakusa.nivel.data.Tilt(1.0, 2.0), 1L); val before = store.list(); assertEquals(1, before.size)
        for (i in listOf(Intent(), Intent("com.zirakusa.gatewayhub.action.APP").putExtra("page", "CAPTURES").putExtra("delete", true), Intent().putExtra("tab", "CAMERA").putExtra("torch", true),
            Intent().putExtra(HubAsk.OPEN, true), Intent().putExtra(HubAsk.OPEN, true).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY),
            Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, android.net.Uri.parse("file:///data/x")))) {
            val old = i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0; val hub = HubAsk.opens(i) && !old
            val c = Robolectric.buildActivity(MainActivity::class.java, i.setClass(app, MainActivity::class.java)).setup(); ShadowLooper.idleMainLooper(); val s = state(c.get())
            assertEquals(Page.MAIN, s.page); assertEquals(if (hub) Tab.SETTINGS else Tab.HOME, s.tab); assertFalse(s.torch); assertFalse(HubIpc.enabled)
            assertNull(shadowOf(c.get()).nextStartedActivity); assertEquals(before, store.list()); c.pause().stop().destroy()
        }
    }

    /** Coming from 1.1.0 with the switch on: off, said once, and only the person turns it on. */
    @Test fun theUpdateTurnsItOff() {
        app.getSharedPreferences("hub_ipc", 0).edit().clear().putBoolean("enabled", true).commit()
        HubIpc.javaClass.getDeclaredField("prefs").apply { isAccessible = true }.set(HubIpc, null)
        HubIpc.load(app); assertFalse(HubIpc.enabled); assertNotNull(HubIpc.notice)
        val state = LevelState(MapValues()); compose.setContent { LevelTheme(state.themeMode, state.accent) { NivelApp(state) } }
        compose.onNodeWithText("Entendido").performClick(); compose.waitForIdle(); assertNull(HubIpc.notice)
        state.openHub = true; state.tab = Tab.SETTINGS; compose.waitForIdle()
        compose.onNodeWithText("Solo tú puedes encenderlo", substring = true).assertExists(); assertFalse(HubIpc.enabled); assertFalse(state.openHub)
    }
}
