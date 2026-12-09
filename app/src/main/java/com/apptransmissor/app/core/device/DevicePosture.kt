package com.apptransmissor.app.core.device

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.app.UiModeManager

/**
 * Postura do dispositivo em tempo de execução.
 *
 * A detecção usa primeiramente o [UiModeManager] (UI_MODE_TYPE_TELEVISION), que é
 * a forma oficial de saber se o app está rodando em uma TV. Caso não esteja em modo
 * TV, usa as features do sistema como fallback (leanback presente + sem touchscreen).
 */
enum class DevicePosture { TV, PHONE }

object DevicePostureDetector {

    fun detect(context: Context): DevicePosture {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) {
            return DevicePosture.TV
        }

        val pm = context.packageManager
        val hasLeanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val hasTouchscreen = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        return if (hasLeanback && !hasTouchscreen) DevicePosture.TV else DevicePosture.PHONE
    }

    fun isTv(context: Context): Boolean = detect(context) == DevicePosture.TV
}
