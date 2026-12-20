package com.pixelisland.app.service

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.pixelisland.app.data.BluetoothIconCache
import com.pixelisland.app.data.IslandStateRepository
import com.pixelisland.app.model.BluetoothDeviceKind
import com.pixelisland.app.model.SystemEventState

/**
 * Purely event-driven listener for charger and Bluetooth broadcasts.
 * Transient dismissal is handled centrally by the unified reactive TTL in PixelIslandAccessibilityService
 * so no event can ever stay stuck on screen.
 */
class SystemEventTracker(
    private val context: Context
) {
    private var isRegistered = false
    private val batteryByAddress = mutableMapOf<String, Int>()
    private val lastConnectByAddress = mutableMapOf<String, Long>()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> handlePowerConnected()
                Intent.ACTION_POWER_DISCONNECTED -> {
                    IslandStateRepository.clearSystemEvent(chargingOnly = true)
                }
                ACTION_BATTERY_LEVEL_CHANGED -> handleBluetoothBatteryChanged(intent)
                BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetoothConnected(intent)
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    IslandStateRepository.clearSystemEvent(bluetoothOnly = true)
                }
            }
        }
    }

    fun start() {
        if (isRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        try {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            isRegistered = true
        } catch (_: Exception) {
            isRegistered = false
        }
    }

    fun stop() {
        if (!isRegistered) return
        try {
            context.unregisterReceiver(receiver)
        } catch (_: Exception) {
        }
        isRegistered = false
        batteryByAddress.clear()
        lastConnectByAddress.clear()
    }

    private fun handlePowerConnected() {
        if (!IslandStateRepository.settings.value.chargingEnabled) return
        val batteryIntent = try {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0

        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isWireless = plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
        val isAc = plugged == BatteryManager.BATTERY_PLUGGED_AC

        val maxCurrentUa = batteryIntent?.getIntExtra("max_charging_current", -1) ?: -1
        val maxVoltageUv = batteryIntent?.getIntExtra("max_charging_voltage", -1) ?: -1
        val estimatedWatts = if (maxCurrentUa > 0 && maxVoltageUv > 0) {
            (maxCurrentUa.toLong() * maxVoltageUv.toLong()) / 1_000_000_000_000.0
        } else {
            0.0
        }
        val isFastCharging = estimatedWatts >= 15.0 || isAc

        val label = when {
            isWireless -> "Carga inalámbrica"
            isFastCharging -> "Carga rápida · USB-C"
            else -> "Cargando"
        }

        IslandStateRepository.postSystemEvent(
            SystemEventState.Charging(
                levelPercent = percent,
                chargingLabel = label,
                isWireless = isWireless,
                isFastCharging = isFastCharging,
                isSimulated = false
            )
        )
    }

    private fun handleBluetoothBatteryChanged(intent: Intent) {
        val device = extractBluetoothDevice(intent) ?: return
        val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
        if (level !in 0..100) return
        val address = try {
            device.address
        } catch (_: SecurityException) {
            return
        } ?: return

        batteryByAddress[address] = level
        IslandStateRepository.updateBluetoothBattery(address, level)
    }

    private fun handleBluetoothConnected(intent: Intent) {
        if (!IslandStateRepository.settings.value.bluetoothEnabled) return

        val device = extractBluetoothDevice(intent)
        val hasBtPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED

        val deviceAddress: String? = if (hasBtPermission && device != null) {
            try {
                device.address
            } catch (_: SecurityException) {
                null
            }
        } else {
            null
        }

        // Deduplicate dual-mode Classic + BLE ACL connect events for the same physical device.
        if (deviceAddress != null) {
            val now = SystemClock.elapsedRealtime()
            val last = lastConnectByAddress[deviceAddress]
            if (last != null && (now - last) < CONNECT_DEDUPE_WINDOW_MS) {
                return
            }
            lastConnectByAddress[deviceAddress] = now
        }

        val deviceName: String
        val deviceKind: BluetoothDeviceKind
        val batteryPercent: Int?

        if (hasBtPermission && device != null) {
            deviceName = try {
                device.name?.takeIf { it.isNotBlank() } ?: "Dispositivo Bluetooth"
            } catch (_: SecurityException) {
                "Dispositivo Bluetooth"
            }
            deviceKind = try {
                val btClass = device.bluetoothClass
                BluetoothDeviceClassifier.classifyBluetoothDevice(
                    deviceName = deviceName,
                    majorClass = btClass?.majorDeviceClass,
                    fullDeviceClass = btClass?.deviceClass
                )
            } catch (_: SecurityException) {
                BluetoothDeviceClassifier.classifyBluetoothDevice(deviceName, null, null)
            }
            batteryPercent = deviceAddress?.let { batteryByAddress[it] }
        } else {
            deviceName = "Dispositivo Bluetooth"
            deviceKind = BluetoothDeviceKind.EARBUDS
            batteryPercent = null
        }

        val cachedPhoto = BluetoothIconCache.getDevicePhoto(context, deviceName)

        IslandStateRepository.postSystemEvent(
            SystemEventState.BluetoothConnected(
                deviceName = deviceName,
                batteryPercent = batteryPercent,
                deviceKind = deviceKind,
                deviceAddress = deviceAddress,
                devicePhoto = cachedPhoto,
                isSimulated = false
            )
        )
    }

    private fun extractBluetoothDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    companion object {
        private const val ACTION_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY_LEVEL =
            "android.bluetooth.device.extra.BATTERY_LEVEL"
        private const val CONNECT_DEDUPE_WINDOW_MS = 3_000L
    }
}
