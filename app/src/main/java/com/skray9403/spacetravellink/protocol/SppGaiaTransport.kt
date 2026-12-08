package com.skray9403.spacetravellink.protocol

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Bluetooth Classic SPP (RFCOMM) transport for Qualcomm GAIA v3 frames.
 */
class SppGaiaTransport(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val pendingResponses = ConcurrentHashMap<Int, CompletableDeferred<GaiaFrame>>()

    private var socket: BluetoothSocket? = null
    private var readerJob: Job? = null

    private val _incomingFrames = MutableSharedFlow<GaiaFrame>(extraBufferCapacity = 64)
    val incomingFrames: SharedFlow<GaiaFrame> = _incomingFrames.asSharedFlow()

    private val _logs = MutableSharedFlow<GaiaLogEntry>(extraBufferCapacity = 128)
    val logs: SharedFlow<GaiaLogEntry> = _logs.asSharedFlow()

    private fun adapter(): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    @SuppressLint("MissingPermission")
    @SuppressLint("MissingPermission")
    fun listConnectedSupportedDevices(): List<PairedBluetoothDevice> {
        val bonded = try { adapter()?.bondedDevices ?: emptySet() } catch (_: Exception) { emptySet() }
        val connected = mutableListOf<PairedBluetoothDevice>()
        for (dev in bonded) {
            val name = dev.name ?: continue
            val supported = name.contains("space travel", ignoreCase = true) ||
                name.contains("moondrop", ignoreCase = true) ||
                name.contains("jbl", ignoreCase = true) ||
                name.contains("520bt", ignoreCase = true) ||
                name.contains("720bt", ignoreCase = true)
            if (!supported) continue
            val isAclConnected = try {
                val method = dev.javaClass.getMethod("isConnected")
                (method.invoke(dev) as? Boolean) == true
            } catch (_: Exception) {
                false
            }
            if (isAclConnected) {
                connected.add(PairedBluetoothDevice(name = name, address = dev.address))
            }
        }
        return connected.distinctBy { it.address }
    }

    fun listPairedDevices(): List<PairedBluetoothDevice> {
        val bonded = adapter()?.bondedDevices ?: return emptyList()
        return bonded
            .map { PairedBluetoothDevice(name = it.name ?: it.address, address = it.address) }
            .sortedByDescending { it.name.contains("MOONDROP", ignoreCase = true) || it.name.contains("Space Travel", ignoreCase = true) }
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(address: String): Result<Unit> = withContext(Dispatchers.IO) {
        disconnect()
        val btAdapter = adapter() ?: return@withContext Result.failure(IllegalStateException("Bluetooth adapter unavailable"))
        try {
            val device = btAdapter.getRemoteDevice(address)
            val rfcomm = device.createRfcommSocketToServiceRecord(GaiaConstants.SPP_UUID)
            btAdapter.cancelDiscovery()
            rfcomm.connect()
            socket = rfcomm
            startReaderLoop(rfcomm)
            emitLog("INFO", "Connected SPP RFCOMM to $address", "")
            Result.success(Unit)
        } catch (t: Throwable) {
            emitLog("INFO", "Connect failed: ${t.message}", "")
            disconnect()
            Result.failure(t)
        }
    }

    fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        pendingResponses.values.forEach { it.cancel() }
        pendingResponses.clear()
        try {
            socket?.close()
        } catch (_: IOException) {
        }
        socket = null
    }

    val isConnected: Boolean
        get() = socket?.isConnected == true

    private fun startReaderLoop(rfcomm: BluetoothSocket) {
        val parser = GaiaStreamParser()
        readerJob = scope.launch {
            val input = rfcomm.inputStream
            val buf = ByteArray(1024)
            try {
                while (isActive) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    val frames = parser.feed(buf, read)
                    for (frame in frames) {
                        val key = (frame.featureId shl 8) or frame.commandId
                        emitLog(
                            "RX",
                            "F=0x%02X T=%d C=0x%02X (%d B)".format(
                                frame.featureId, frame.packetType, frame.commandId, frame.payload.size
                            ),
                            frame.toHexString(),
                        )
                        if (frame.packetType == GaiaConstants.TYPE_RESPONSE || frame.packetType == GaiaConstants.TYPE_ERROR) {
                            pendingResponses.remove(key)?.complete(frame)
                        }
                        _incomingFrames.tryEmit(frame)
                    }
                }
            } catch (t: Throwable) {
                if (isActive) {
                    emitLog("INFO", "RFCOMM stream closed: ${t.message}", "")
                }
            }
        }
    }

    /**
     * Sends a GAIA v3 command and awaits its matching response (or null on timeout / no-ACK commands).
     */
    suspend fun sendCommand(
        featureId: Int,
        commandId: Int,
        payload: ByteArray = ByteArray(0),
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
                emitLog(
                    "TX",
                    "F=0x%02X C=0x%02X (%d B)".format(featureId, commandId, payload.size),
                    bytes.toHex(),
                )
                true
            } catch (e: IOException) {
                emitLog("INFO", "SPP write dropped: ${e.message}", "")
                disconnect()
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

    private fun emitLog(direction: String, summary: String, hex: String) {
        _logs.tryEmit(GaiaLogEntry(System.currentTimeMillis(), direction, summary, hex))
    }
}
