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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Android BLE GATT transport for JBL Tune 520BT / 720BT (Harman Protocol 3).
 *
 * JBL Tune 520BT advertises its Protocol 3 GATT control service on a separate rotating
 * random LE address ("JBL Tune 520BT-LE"), distinct from the Classic BR/EDR audio MAC.
 * This transport resolves the LE device automatically via:
 *   1. Already-connected GATT devices matching "JBL" / "520BT" / "720BT"
 *   2. A short BLE scan matching name "JBL" or service UUID 65786365-6c70-6f69-6e74-2e636f6d0000
 *   3. Fallback to the provided MAC address
 */
class JblBleTransport(private val context: Context) {
    private val bluetoothManager: BluetoothManager?
        get() = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val writeMutex = Mutex()
    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null
    @Volatile private var lastMacAddress: String? = null

    private val _frames = MutableSharedFlow<JblProtocol3.ParsedFrame>(extraBufferCapacity = 64)
    val frames: SharedFlow<JblProtocol3.ParsedFrame> = _frames.asSharedFlow()

    private val _logs = MutableSharedFlow<GaiaLogEntry>(extraBufferCapacity = 128)
    val logs: SharedFlow<GaiaLogEntry> = _logs.asSharedFlow()

    @Volatile
    var isConnected: Boolean = false
        private set

    @SuppressLint("MissingPermission")
    private suspend fun resolveJblLeDevice(btAdapter: BluetoothAdapter, fallbackMac: String): BluetoothDevice {
        // 1. Check already-connected BLE GATT devices (instant when JBL Tune 520BT-LE is active)
        val connectedGatt = try {
            bluetoothManager?.getConnectedDevices(BluetoothProfile.GATT) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        val activeLe = connectedGatt.firstOrNull { dev ->
            val n = dev.name ?: ""
            n.contains("jbl", ignoreCase = true) || n.contains("520bt", ignoreCase = true) || n.contains("720bt", ignoreCase = true)
        }
        if (activeLe != null) {
            emitLog("INFO", "Found active BLE GATT device: ${activeLe.name} (${activeLe.address})", "")
            return activeLe
        }

        // 2. Short BLE scan for "<name>-LE" or Harman GATT service UUID
        val scanner = btAdapter.bluetoothLeScanner
        if (scanner != null) {
            emitLog("INFO", "Scanning BLE for JBL Tune 520BT-LE…", "")
            val found = CompletableDeferred<BluetoothDevice?>()
            val scanCb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val dev = result.device ?: return
                    val name = result.scanRecord?.deviceName ?: dev.name ?: ""
                    val hasService = result.scanRecord?.serviceUuids?.any { it.uuid == JblProtocol3.UUID_SERVICE } == true
                    if (hasService || name.contains("jbl", ignoreCase = true) || name.contains("520bt", ignoreCase = true)) {
                        if (!found.isCompleted) {
                            emitLog("INFO", "BLE scan matched: $name (${dev.address})", "")
                            found.complete(dev)
                        }
                    }
                }
            }
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            try {
                scanner.startScan(null, settings, scanCb)
                val scanned = withTimeoutOrNull(4_500L) { found.await() }
                scanner.stopScan(scanCb)
                if (scanned != null) return scanned
            } catch (e: Exception) {
                emitLog("INFO", "BLE scan skipped: ${e.message}", "")
                try { scanner.stopScan(scanCb) } catch (_: Exception) {}
            }
        }

        // 3. Fallback to provided MAC
        emitLog("INFO", "Falling back to MAC $fallbackMac for BLE GATT", "")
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
                    emitLog("INFO", "JBL BLE GATT connected (${device.address}), discovering services…", "")
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    isConnected = false
                    emitLog("INFO", "JBL BLE GATT disconnected (status=$status)", device.address)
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
                    val svcs = g.services.joinToString { it.uuid.toString().take(8) }
                    emitLog("INFO", "Harman GATT service missing; found: $svcs", "")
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
                emitLog("INFO", "JBL Protocol 3 GATT ready (W=${writeChar?.uuid?.toString()?.takeLast(4)}, N=${notifyChar?.uuid?.toString()?.takeLast(4)})", "")
                if (!ready.isCompleted) ready.complete(Result.success(Unit))
            }

            override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                emitLog("INFO", "JBL CCCD notify enabled (status=$status)", "")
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

        val res = withTimeoutOrNull(10_000L) { ready.await() }
            ?: run {
                disconnect()
                Result.failure(IllegalStateException("JBL BLE GATT connect timed out"))
            }
        if (res.isSuccess) {
            // Brief settle for CCCD descriptor write to finish before first TX
            delay(350L)
        }
        res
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
        if (!isConnected || gatt == null || writeChar == null) {
            val mac = lastMacAddress ?: return false
            emitLog("INFO", "JBL BLE link dropped — auto-reconnecting…", mac)
            val reconnected = connect(mac)
            if (reconnected.isFailure) return false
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
