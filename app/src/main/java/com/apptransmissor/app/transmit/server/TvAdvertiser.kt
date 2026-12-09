package com.apptransmissor.app.transmit.server

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.apptransmissor.app.transmit.CastConstants

/** Anuncia o receptor da TV via NSD/mDNS para que o celular o encontre na rede. */
class TvAdvertiser(
    private val context: Context,
    private val port: Int,
    private val serviceName: String
) {
    private val nsdManager: NsdManager? =
        context.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private val listener = object : NsdManager.RegistrationListener {
        override fun onServiceRegistered(info: NsdServiceInfo) {
            android.util.Log.i("TvAdvertiser", "Serviço anunciado: ${info.serviceName}")
        }

        override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
            android.util.Log.w("TvAdvertiser", "Falha ao anunciar serviço: $errorCode")
        }

        override fun onServiceUnregistered(info: NsdServiceInfo) {}
        override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
    }

    fun start() {
        val info = NsdServiceInfo().apply {
            setServiceName(this@TvAdvertiser.serviceName)
            serviceType = CastConstants.LOCAL_SERVICE_TYPE
            setPort(this@TvAdvertiser.port)
        }
        runCatching {
            nsdManager?.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stop() {
        runCatching { nsdManager?.unregisterService(listener) }
    }
}
