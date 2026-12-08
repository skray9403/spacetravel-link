package com.skray9403.spacetravellink.protocol

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Zero-overhead Bluetooth Classic SPP (RFCOMM) transport for Qualcomm GAIA v3 frames.
 * Reports unexpected RFCOMM drops via [onDisconnected] so the repository can auto-recover.
 */
class SppGaiaTransport(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onNotification: (GaiaFrame) -> Unit,
    private val onDisconnected: (String) -> Unit = {},
    private val isLoggingEnabled: () -> Boolean,
    private val onLog: (GaiaLogEntry) -> Unit,
) {
    companion object {
        private const val TAG = "SpaceTravelLink"
    }

    private val writeMutex = Mutex()
    private val pendingResponses = ConcurrentHashMap<Int, CompletableDeferred<GaiaFrame>>()

    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var intentionalClose: Boolean = false
    private var readerJob: Job? = null

    val isConnected: Boolean
        get() = socket?.isConnected == true

    private fun adapter(): BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    @SuppressLint("MissingPermission")
    fun listConnectedSupportedDevices(): List<PairedBluetoothDevice> {
        val bonded = try { adapter()?.bondedDevices ?: emptySet() } catch (_: Exception) { emptySet() }
        val connected = ArrayList<PairedBluetoothDevice>(2)
        for (dev in bonded) {
            val name = dev.name ?: continue
            if (!DeviceProfile.isSupportedName(name)) continue
            val isAclConnected = try {
                (dev.javaClass.getMethod("isConnected").invoke(dev) as? Boolean) == true
            } catch (_: Exception) {
                false
            }
            if (isAclConnected) connected.add(PairedBluetoothDevice(name = name, address = dev.address))
        }
        return connected.distinctBy { it.address }
    }

    @SuppressLint("MissingPermission")
    fun listPairedDevices(): List<PairedBluetoothDevice> {
        val bonded = try { adapter()?.bondedDevices ?: emptySet() } catch (_: Exception) { emptySet() }
        return bonded
            .map { PairedBluetoothDevice(name = it.name ?: it.address, address = it.address) }
            .sortedByDescending { DeviceProfile.isSupportedName(it.name) }
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(address: String): Result<Unit> = withContext(Dispatchers.IO) {
        disconnect()
        val btAdapter = adapter() ?: return@withContext Result.failure(IllegalStateException("Bluetooth adapter unavailable"))
        try {
            intentionalClose = false
            val rfcomm = btAdapter.getRemoteDevice(address).createRfcommSocketToServiceRecord(GaiaConstants.SPP_UUID)
            btAdapter.cancelDiscovery()
            rfcomm.connect()
            socket = rfcomm
            startReaderLoop(rfcomm)
            Log.d(TAG, "SPP connected to $address")
            logIfEnabled("INFO") { "Connected SPP RFCOMM to $address" to "" }
            Result.success(Unit)
        } catch (t: Throwable) {
            Log.w(TAG, "SPP connect failed ($address): ${t.message}")
            logIfEnabled("INFO") { "Connect failed: ${t.message}" to "" }
            disconnect()
            Result.failure(t)
        }
    }

    fun disconnect() {
        intentionalClose = true
        closeSocketOnly()
    }

    private fun closeSocketOnly() {
        readerJob?.cancel()
        readerJob = null
        pendingResponses.values.forEach { it.cancel() }
        pendingResponses.clear()
        try { socket?.close() } catch (_: IOException) {}
        socket = null
    }

    private fun handleUnexpectedDrop(reason: String) {
        if (intentionalClose) return
        Log.w(TAG, "SPP dropped unexpectedly: $reason")
        logIfEnabled("INFO") { "RFCOMM dropped: $reason" to "" }
        closeSocketOnly()
        onDisconnected(reason)
    }

    private fun startReaderLoop(rfcomm: BluetoothSocket) {
        val parser = GaiaStreamParser()
        readerJob = scope.launch {
            val input = rfcomm.inputStream
            val buf = ByteArray(512)
            try {
                while (isActive) {
                    val read = input.read(buf)
                    if (read <= 0) {
                        if (isActive && !intentionalClose) handleUnexpectedDrop("EOF")
                        break
                    }
                    parser.feed(buf, read) { frame ->
                        if (frame.featureId == GaiaConstants.Feature.AUDIO_CURATION ||
                            frame.featureId == GaiaConstants.Feature.ONEBRINGTWO ||
                            frame.packetType == GaiaConstants.TYPE_ERROR
                        ) {
                            Log.d(
                                TAG,
                                "GAIA RX F=0x%02X T=%d C=0x%02X [%s]".format(
                                    frame.featureId, frame.packetType, frame.commandId, frame.payload.toHex()
                                )
                            )
                        }
                        logIfEnabled("RX") {
                            "F=0x%02X T=%d C=0x%02X (%d B)".format(
                                frame.featureId, frame.packetType, frame.commandId, frame.payload.size
                            ) to frame.toHexString()
                        }
                        when (frame.packetType) {
                            GaiaConstants.TYPE_RESPONSE, GaiaConstants.TYPE_ERROR -> {
                                pendingResponses.remove((frame.featureId shl 8) or frame.commandId)?.complete(frame)
                            }
                            GaiaConstants.TYPE_NOTIFICATION -> onNotification(frame)
                        }
                    }
                }
            } catch (t: Throwable) {
                if (isActive && !intentionalClose) {
                    handleUnexpectedDrop(t.message ?: "stream closed")
                }
            }
        }
    }

    suspend fun sendCommand(
        featureId: Int,
        commandId: Int,
        payload: ByteArray = GaiaFrame.EMPTY_BYTES,
        expectResponse: Boolean = true,
        timeoutMs: Long = 2_000L,
    ): GaiaFrame? = writeMutex.withLock {
        val rfcomm = socket ?: return null
        val frame = GaiaFrame.command(featureId, commandId, payload)
        val key = (featureId shl 8) or commandId
        val deferred = if (expectResponse) {
            CompletableDeferred<GaiaFrame>().also { pendingResponses[key] = it }
        } else {
            null
        }

        val writeOk = withContext(Dispatchers.IO) {
            try {
                val bytes = frame.toRfcommBytes()
                rfcomm.outputStream.write(bytes)
                rfcomm.outputStream.flush()
                if (featureId == GaiaConstants.Feature.AUDIO_CURATION ||
                    featureId == GaiaConstants.Feature.ONEBRINGTWO
                ) {
                    Log.d(TAG, "GAIA TX F=0x%02X C=0x%02X [%s]".format(featureId, commandId, payload.toHex()))
                }
                logIfEnabled("TX") {
                    "F=0x%02X C=0x%02X (%d B)".format(featureId, commandId, payload.size) to bytes.toHex()
                }
                true
            } catch (e: IOException) {
                handleUnexpectedDrop("write failed: ${e.message}")
                false
            }
        }
        if (!writeOk) {
            pendingResponses.remove(key)
            return null
        }

        if (deferred == null) return null
        return withTimeoutOrNull(timeoutMs) { deferred.await() }.also {
            pendingResponses.remove(key)
        }
    }

    private inline fun logIfEnabled(direction: String, build: () -> Pair<String, String>) {
        if (!isLoggingEnabled()) return
        val (summary, hex) = build()
        onLog(GaiaLogEntry(System.currentTimeMillis(), direction, summary, hex))
    }
}
