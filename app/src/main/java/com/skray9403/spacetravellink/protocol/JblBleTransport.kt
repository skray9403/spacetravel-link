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
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Lightweight BLE GATT transport for JBL Tune 520BT / 720BT (Harman Protocol 3).
 * Zero idle overhead: no background scans, balanced short discovery on demand, strict GATT close on disconnect.
 */
class JblBleTransport(
    private val context: Context,
    private val onFrame: (JblProtocol3.ParsedFrame) -> Unit,
    private val isLoggingEnabled: () -> Boolean,
    private val onLog: (GaiaLogEntry) -> Unit,
) {
    private val bluetoothManager: BluetoothManager?
        get() = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val writeMutex = Mutex()
    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null
    @Volatile private var lastMacAddress: String? = null
    @Volatile var isConnected: Boolean = false
        private set

    @SuppressLint("MissingPermission")
    private suspend fun resolveJblLeDevice(btAdapter: BluetoothAdapter, fallbackMac: String): BluetoothDevice {
        val connectedGatt = try {
            bluetoothManager?.getConnectedDevices(BluetoothProfile.GATT) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        val activeLe = connectedGatt.firstOrNull { dev -> DeviceProfile.isJblName(dev.name ?: "") }
        if (activeLe != null) {
            logIfEnabled("INFO") { "Found active BLE GATT: ${activeLe.name} (${activeLe.address})" to "" }
            return activeLe
        }

        val scanner = btAdapter.bluetoothLeScanner
        if (scanner != null) {
            logIfEnabled("INFO") { "Scanning BLE for JBL Tune 520BT-LE…" to "" }
            val found = CompletableDeferred<BluetoothDevice?>()
            val scanCb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val dev = result.device ?: return
                    val name = result.scanRecord?.deviceName ?: dev.name ?: ""
                    val hasService = result.scanRecord?.serviceUuids?.any { it.uuid == JblProtocol3.UUID_SERVICE } == true
                    if (hasService || DeviceProfile.isJblName(name)) {
                        if (!found.isCompleted) {
                            logIfEnabled("INFO") { "BLE scan matched: $name (${dev.address})" to "" }
                            found.complete(dev)
                        }
                    }
                }
            }
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_BALANCED)
                .build()
            try {
                scanner.startScan(null, settings, scanCb)
                val scanned = withTimeoutOrNull(3_000L) { found.await() }
                if (scanned != null) return scanned
            } catch (e: Exception) {
                logIfEnabled("INFO") { "BLE scan skipped: ${e.message}" to "" }
            } finally {
                try { scanner.stopScan(scanCb) } catch (_: Exception) {}
            }
        }

        return btAdapter.getRemoteDevice(fallbackMac)
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(macAddress: String): Result<Unit> = withContext(Dispatchers.IO) {
        disconnect()
        lastMacAddress = macAddress
        val btAdapter = adapter ?: return@withContext Result.failure(IllegalStateException("Bluetooth adapter unavailable"))
        val device = try {
            resolveJblLeDevice(btAdapter, macAddress)
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        val ready = CompletableDeferred<Result<Unit>>()

        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    logIfEnabled("INFO") { "JBL BLE GATT connected (${device.address})" to "" }
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    isConnected = false
                    if (gatt === g) {
                        try { g.close() } catch (_: Exception) {}
                        gatt = null
                        writeChar = null
                        notifyChar = null
                    }
                    logIfEnabled("INFO") { "JBL BLE GATT disconnected (status=$status)" to device.address }
                    if (!ready.isCompleted) {
                        ready.complete(Result.failure(IllegalStateException("BLE disconnected (status=$status)")))
                    }
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    if (!ready.isCompleted) {
                        ready.complete(Result.failure(IllegalStateException("GATT service discovery failed ($status)")))
                    }
                    return
                }
                val service = g.getService(JblProtocol3.UUID_SERVICE)
                if (service == null) {
                    if (!ready.isCompleted) {
                        ready.complete(Result.failure(IllegalStateException("JBL Protocol 3 service not found")))
                    }
                    return
                }
                val chars = listOfNotNull(
                    service.getCharacteristic(JblProtocol3.UUID_CHAR_01),
                    service.getCharacteristic(JblProtocol3.UUID_CHAR_02),
                    service.getCharacteristic(JblProtocol3.UUID_CHAR_03),
                )
                writeChar = chars.firstOrNull {
                    (it.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                } ?: service.getCharacteristic(JblProtocol3.UUID_CHAR_02)
                notifyChar = chars.firstOrNull {
                    (it.properties and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0
                } ?: service.getCharacteristic(JblProtocol3.UUID_CHAR_01)

                if (writeChar == null) {
                    if (!ready.isCompleted) {
                        ready.complete(Result.failure(IllegalStateException("JBL write characteristic missing")))
                    }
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

        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)

        val res = withTimeoutOrNull(10_000L) { ready.await() }
            ?: run {
                disconnect()
                Result.failure(IllegalStateException("JBL BLE GATT connect timed out"))
            }
        if (res.isSuccess) delay(300L)
        res
    }

    private fun handleIncoming(bytes: ByteArray) {
        val parsed = JblProtocol3.parse(bytes)
        if (parsed != null) {
            logIfEnabled("RX") { "JBL P3 0x%02X (%d B)".format(parsed.cmd, parsed.payload.size) to bytes.toHex() }
            onFrame(parsed)
        } else {
            logIfEnabled("RX") { "JBL raw (%d B)".format(bytes.size) to bytes.toHex() }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun sendFrame(bytes: ByteArray, label: String = "JBL P3"): Boolean = writeMutex.withLock {
        if (!isConnected || gatt == null || writeChar == null) {
            val mac = lastMacAddress ?: return false
            if (connect(mac).isFailure) return false
        }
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
                logIfEnabled("TX") { "$label (${bytes.size} B)" to bytes.toHex() }
                ok
            } catch (e: Exception) {
                logIfEnabled("INFO") { "JBL BLE write error: ${e.message}" to bytes.toHex() }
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
        } catch (_: Exception) {}
        gatt = null
        writeChar = null
        notifyChar = null
    }

    private inline fun logIfEnabled(direction: String, build: () -> Pair<String, String>) {
        if (!isLoggingEnabled()) return
        val (summary, hex) = build()
        onLog(GaiaLogEntry(System.currentTimeMillis(), direction, summary, hex))
    }
}
