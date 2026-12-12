package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors

/**
 * What lies behind the plumb line and the angle: the camera's picture (with a dark veil so the numbers read) once the
 * person allowed the camera; until then the usual hills and a button that asks for it. Images are never saved.
 */
@Composable fun CameraBackdrop(state: LevelState, actions: AppActions, preview: @Composable (Modifier) -> Unit,
    button: Alignment = Alignment.BottomCenter) {
    if (state.cameraAllowed) {
        preview(Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
    } else {
        Box(Modifier.fillMaxSize().topo()) {
            Button(actions.askCamera, Modifier.align(button).systemBarsPadding().padding(12.dp),
                colors = ButtonDefaults.buttonColors(LevelColors.Accent, LevelColors.OnAccent)) {
                Text(stringResource(R.string.camera_see_here))
            }
        }
    }
}
