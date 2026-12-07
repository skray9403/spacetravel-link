package com.skray9403.spacetravellink.protocol

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Android BLE GATT transport for JBL Tune 520BT / 720BT (Harman Protocol 3).
 * Connects to service 65786365-6c70-6f69-6e74-2e636f6d0000 and discovers write/notify
 * characteristics dynamically by GATT properties.
 */
class JblBleTransport(private val context: Context) {
    private val bluetoothManager: BluetoothManager?
        get() = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val writeMutex = Mutex()
    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null

    private val _frames = MutableSharedFlow<JblProtocol3.ParsedFrame>(extraBufferCapacity = 64)
    val frames: SharedFlow<JblProtocol3.ParsedFrame> = _frames.asSharedFlow()

    private val _logs = MutableSharedFlow<GaiaLogEntry>(extraBufferCapacity = 128)
    val logs: SharedFlow<GaiaLogEntry> = _logs.asSharedFlow()

    @Volatile
    var isConnected: Boolean = false
        private set

    @SuppressLint("MissingPermission")
    suspend fun connect(macAddress: String): Result<Unit> = withContext(Dispatchers.IO) {
        disconnect()
        val btAdapter = adapter ?: return@withContext Result.failure(IllegalStateException("Bluetooth adapter unavailable"))
        val device = try {
            btAdapter.getRemoteDevice(macAddress)
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        val ready = CompletableDeferred<Result<Unit>>()

        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    emitLog("INFO", "JBL BLE GATT connected, discovering services…", macAddress)
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    isConnected = false
                    emitLog("INFO", "JBL BLE GATT disconnected (status=$status)", macAddress)
                    if (!ready.isCompleted) {
                        ready.complete(Result.failure(IllegalStateException("BLE disconnected (status=$status)")))
                    }
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    if (!ready.isCompleted) ready.complete(Result.failure(IllegalStateException("Service discovery failed ($status)")))
                    return
                }
                val service = g.getService(JblProtocol3.UUID_SERVICE)
                if (service == null) {
                    emitLog("INFO", "Harman GATT service not found on device", JblProtocol3.UUID_SERVICE.toString())
                    if (!ready.isCompleted) ready.complete(Result.failure(IllegalStateException("Harman Protocol 3 GATT service not found")))
                    return
                }
                val chars = service.characteristics
                writeChar = chars.firstOrNull {
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                        (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                }
                notifyChar = chars.firstOrNull {
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                        (it.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                }
                if (writeChar == null) {
                    if (!ready.isCompleted) ready.complete(Result.failure(IllegalStateException("JBL write characteristic missing")))
                    return
                }
                notifyChar?.let { nc ->
                    g.setCharacteristicNotification(nc, true)
                    nc.getDescriptor(JblProtocol3.UUID_CCCD)?.let { cccd ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                        } else {
                            @Suppress("DEPRECATION")
                            cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            @Suppress("DEPRECATION")
                            g.writeDescriptor(cccd)
                        }
                    }
                }
                isConnected = true
                emitLog("INFO", "JBL Protocol 3 GATT ready", JblProtocol3.UUID_SERVICE.toString())
                if (!ready.isCompleted) ready.complete(Result.success(Unit))
            }

            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION")
                val value = characteristic.value ?: return
                handleIncoming(value)
            }

            override fun onCharacteristicChanged(
                g: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray,
            ) {
                handleIncoming(value)
            }
        }

        gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, false, callback)
        }

        withTimeoutOrNull(10_000L) { ready.await() }
            ?: run {
                disconnect()
                Result.failure(IllegalStateException("JBL BLE GATT connect timed out"))
            }
    }

    private fun handleIncoming(bytes: ByteArray) {
        val parsed = JblProtocol3.parse(bytes)
        if (parsed != null) {
            emitLog("RX", "JBL P3 0x%02X (%d B)".format(parsed.cmd, parsed.payload.size), bytes.toHex())
            _frames.tryEmit(parsed)
        } else {
            emitLog("RX", "JBL raw (%d B)".format(bytes.size), bytes.toHex())
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun sendFrame(bytes: ByteArray, label: String = "JBL P3"): Boolean = writeMutex.withLock {
        val g = gatt ?: return false
        val wc = writeChar ?: return false
        return withContext(Dispatchers.IO) {
            try {
                val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val writeType = if ((wc.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                        BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    } else {
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    }
                    g.writeCharacteristic(wc, bytes, writeType) == BluetoothGatt.GATT_SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    wc.value = bytes
                    @Suppress("DEPRECATION")
                    g.writeCharacteristic(wc)
                }
                emitLog("TX", "$label (${bytes.size} B)", bytes.toHex())
                ok
            } catch (e: Exception) {
                emitLog("INFO", "JBL BLE write error: ${e.message}", bytes.toHex())
                false
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        isConnected = false
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: Exception) {
        }
        gatt = null
        writeChar = null
        notifyChar = null
    }

    private fun emitLog(direction: String, summary: String, hex: String) {
        _logs.tryEmit(GaiaLogEntry(System.currentTimeMillis(), direction, summary, hex))
    }
}
