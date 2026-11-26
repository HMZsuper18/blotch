package com.hamzah.blotch.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import android.net.wifi.WifiManager

data class DiscoveredRoom(
    val name: String,
    val host: String,
    val port: Int,
    val roomCode: String
)

data class RoomAddress(
    val host: String,
    val port: Int,
    val roomCode: String
)

class NsdRegistrar(private val context: Context) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var listener: NsdManager.RegistrationListener? = null

    fun register(roomCode: String, port: Int, onError: (String) -> Unit) {
        unregister()
        val info = NsdServiceInfo().apply {
            serviceName = "Blotch-$roomCode"
            serviceType = SERVICE_TYPE
            setPort(port)
            setAttribute("room", roomCode)
            setAttribute("version", "1")
        }
        val registration = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                onError("Room discovery could not start. Use the QR code instead.")
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        listener = registration
        runCatching {
            nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, registration)
        }.onFailure {
            onError("Room discovery is unavailable. Use the QR code instead.")
        }
    }

    fun unregister() {
        listener?.let {
            runCatching { nsdManager.unregisterService(it) }
        }
        listener = null
    }

    companion object {
        const val SERVICE_TYPE = "_blotch._tcp."
    }
}

class NsdBrowser(
    context: Context,
    private val onRoom: (DiscoveredRoom) -> Unit,
    private val onFailure: (String) -> Unit
) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val handler = Handler(Looper.getMainLooper())
    private val resolved = mutableSetOf<String>()
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var running = false

    fun start() {
        if (running) return
        running = true
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.trimEnd('.').equals(
                        NsdRegistrar.SERVICE_TYPE.trimEnd('.'),
                        ignoreCase = true
                    )
                ) return
                if (!resolved.add(serviceInfo.serviceName)) return
                resolve(serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                resolved.remove(serviceInfo.serviceName)
            }

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                stop()
                handler.post { onFailure("Local room search is unavailable. Use QR or enter the IP.") }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        discoveryListener = listener
        runCatching {
            nsdManager.discoverServices(NsdRegistrar.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            stop()
            handler.post { onFailure("Local room search is unavailable. Use QR or enter the IP.") }
        }
    }

    private fun resolve(serviceInfo: NsdServiceInfo) {
        runCatching {
            nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    resolved.remove(serviceInfo.serviceName)
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    val roomCode = serviceInfo.attributes["room"]?.toString(Charsets.UTF_8)
                        ?.trim()
                        ?.uppercase()
                        ?: return
                    val host = serviceInfo.host?.hostAddress ?: return
                    val port = serviceInfo.port
                    handler.post {
                        onRoom(
                            DiscoveredRoom(
                                name = serviceInfo.serviceName,
                                host = host,
                                port = port,
                                roomCode = roomCode
                            )
                        )
                    }
                }
            })
        }
    }

    fun stop() {
        running = false
        discoveryListener?.let {
            runCatching { nsdManager.stopServiceDiscovery(it) }
        }
        discoveryListener = null
    }
}

class MulticastLock(context: Context) {
    private val wifiManager = context.applicationContext
        .getSystemService(Context.WIFI_SERVICE) as WifiManager
    private var lock: WifiManager.MulticastLock? = null

    fun acquire() {
        if (lock?.isHeld == true) return
        lock = wifiManager.createMulticastLock("blotch-discovery").apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }
    }

    fun release() {
        lock?.let { runCatching { if (it.isHeld) it.release() } }
        lock = null
    }
}
