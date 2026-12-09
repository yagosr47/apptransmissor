package com.apptransmissor.app.cast

import android.content.Context
import com.apptransmissor.app.transmit.CastConstants
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.CastOptionsProvider
import com.google.android.gms.cast.framework.SessionProvider

/**
 * Provedor de opções do Google Cast. Registrado no AndroidManifest via meta-data
 * "com.google.android.gms.cast.framework.CastOptionsProvider".
 */
class CastOptionsProviderImpl : CastOptionsProvider {

    override fun getCastOptions(context: Context): CastOptions =
        CastOptions.Builder()
            .setReceiverApplicationId(CastConstants.RECEIVER_APP_ID)
            .build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}
