package org.mamasignal.app.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mamasignal.core.BloodPressureParser
import java.util.UUID

sealed interface CuffState {
    data object Idle : CuffState
    data object Scanning : CuffState
    data class Connecting(val name: String) : CuffState
    /** Connected and listening. The health worker starts the measurement on the cuff itself. */
    data class Ready(val name: String) : CuffState
    data class Error(val message: String) : CuffState
}

/**
 * Connects to any blood pressure monitor that uses the standard Bluetooth Blood Pressure service (0x1810)
 * and listens for measurements (0x2A35, indications).
 * Callers must hold BLUETOOTH_SCAN and BLUETOOTH_CONNECT (Android 12+) or ACCESS_FINE_LOCATION (Android 8 to 11).
 */
@SuppressLint("MissingPermission")
class BleCuffClient(private val context: Context) {

    private val service = UUID.fromString(BloodPressureParser.SERVICE_UUID)
    private val measurement = UUID.fromString(BloodPressureParser.MEASUREMENT_UUID)
    private val cccd = UUID.fromString(BloodPressureParser.CCCD_UUID)
    private val main = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow<CuffState>(CuffState.Idle)
    val state: StateFlow<CuffState> = _state.asStateFlow()

    private val _measurements = MutableStateFlow<BloodPressureParser.Measurement?>(null)
    val measurements: StateFlow<BloodPressureParser.Measurement?> = _measurements.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var scanning = false

    fun clearMeasurement() { _measurements.value = null }

    fun connect() {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter == null) { _state.value = CuffState.Error("This phone has no Bluetooth."); return }
        if (!adapter.isEnabled) { _state.value = CuffState.Error("Turn on Bluetooth, then try again."); return }
        val scanner = adapter.bluetoothLeScanner ?: run { _state.value = CuffState.Error("Bluetooth scanner unavailable."); return }
        disconnect()
        _state.value = CuffState.Scanning
        scanning = true
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(service)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(listOf(filter), settings, scanCallback)
        main.postDelayed({
            if (scanning) {
                stopScan()
                _state.value = CuffState.Error("No cuff found. Switch the cuff on, keep it close, and try again.")
            }
        }, 20_000)
    }

    fun disconnect() {
        stopScan()
        gatt?.close()
        gatt = null
        _state.value = CuffState.Idle
    }

    private fun stopScan() {
        if (!scanning) return
        scanning = false
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        try { adapter?.bluetoothLeScanner?.stopScan(scanCallback) } catch (_: Exception) {}
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!scanning) return
            stopScan()
            val device: BluetoothDevice = result.device
            val name = device.name ?: "Blood pressure cuff"
            _state.value = CuffState.Connecting(name)
            gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            _state.value = CuffState.Error("Bluetooth scan failed (code $errorCode).")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> g.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> {
                    g.close()
                    if (gatt == g) gatt = null
                    // Many cuffs disconnect after sending a reading; that is normal.
                    if (_state.value !is CuffState.Error) _state.value = CuffState.Idle
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val ch = g.getService(service)?.getCharacteristic(measurement)
            if (ch == null) { _state.value = CuffState.Error("This device is not a supported blood pressure cuff."); return }
            g.setCharacteristicNotification(ch, true)
            val d = ch.getDescriptor(cccd) ?: run { _state.value = CuffState.Error("Cuff did not accept the connection."); return }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_INDICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                d.value = BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                @Suppress("DEPRECATION")
                g.writeDescriptor(d)
            }
            _state.value = CuffState.Ready(g.device.name ?: "Blood pressure cuff")
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) {
            handle(ch, value)
        }

        @Deprecated("Used on Android 12 and below")
        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                handle(ch, ch.value ?: return)
            }
        }
    }

    private fun handle(ch: BluetoothGattCharacteristic, value: ByteArray) {
        if (ch.uuid != measurement) return
        BloodPressureParser.parse(value)?.let { _measurements.value = it }
    }

    /** Debug builds only: feeds an encoded packet through the same parser as a real cuff. */
    fun simulate(systolic: Int, diastolic: Int) {
        val map = diastolic + (systolic - diastolic) / 3
        BloodPressureParser.parse(BloodPressureParser.encode(systolic, diastolic, map, pulse = 84))?.let { _measurements.value = it }
    }
}
