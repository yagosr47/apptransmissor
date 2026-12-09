package com.apptransmissor.app.ui

import androidx.compose.runtime.Composable
import com.apptransmissor.app.core.device.DevicePosture
import com.apptransmissor.app.core.ui.theme.PhoneTheme
import com.apptransmissor.app.core.ui.theme.TvTheme
import com.apptransmissor.app.ui.phone.PhoneApp
import com.apptransmissor.app.ui.tv.TvApp

/** Aplica o tema correto para a postura detectada. */
@Composable
fun AppTransmissorTheme(posture: DevicePosture, content: @Composable () -> Unit) {
    if (posture == DevicePosture.TV) {
        TvTheme(content = content)
    } else {
        PhoneTheme(content = content)
    }
}

/** Escolhe a interface: TV (D-Pad) ou celular (toque). */
@Composable
fun AppRoot(posture: DevicePosture) {
    when (posture) {
        DevicePosture.TV -> TvApp()
        DevicePosture.PHONE -> PhoneApp()
    }
}
