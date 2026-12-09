package com.apptransmissor.app

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.apptransmissor.app.core.device.DevicePosture
import com.apptransmissor.app.ui.AppRoot
import com.apptransmissor.app.ui.AppTransmissorTheme

/**
 * Activity única. A postura (TV ou celular) é detectada em runtime e define:
 *  - a interface (TV = Compose for TV; celular = Compose mobile);
 *  - o orientation (TV travada em landscape; celular livre, com rotação no player).
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val posture = ServiceLocator.posture

        if (posture == DevicePosture.TV) {
            // TV: orientação exclusivamente horizontal.
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        enableEdgeToEdge()

        setContent {
            AppTransmissorTheme(posture) {
                AppRoot(posture)
            }
        }
    }

    /**
     * Saiu do app (Home do sistema, tela desligada etc.): a TV **para a reprodução,
     * inclusive o som** (fica pausada no ponto em que estava, para continuar
     * depois). No celular o player local já é liberado ao sair da tela.
     */
    override fun onStop() {
        super.onStop()
        if (ServiceLocator.posture == DevicePosture.TV) {
            ServiceLocator.tvReceiver?.orchestrator?.controller?.pause()
        }
    }
}
