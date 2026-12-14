package com.cloudpad.controller.hid

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.cloudpad.controller.model.BondedHost
import com.cloudpad.controller.model.ErrorRecoveryAction
import com.cloudpad.controller.model.HidStatus
import com.cloudpad.controller.model.HostDeviceKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Manages the Android BluetoothHidDevice profile lifecycle and event-driven HID report transmission.
 * Uses a single dedicated background Executor so Binder calls never block the UI thread and idle CPU stays at 0%.
 */
class BluetoothHidManager(context: Context) {

    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val hidExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "CloudPad-HID").apply { isDaemon = true }
    }

    private val _status = MutableStateFlow<HidStatus>(HidStatus.Loading)
    val status: StateFlow<HidStatus> = _status.asStateFlow()

    private val _bondedHosts = MutableStateFlow<List<BondedHost>>(emptyList())
    val bondedHosts: StateFlow<List<BondedHost>> = _bondedHosts.asStateFlow()

    @Volatile
    private var hidDevice: BluetoothHidDevice? = null

    @Volatile
    private var activeDevice: BluetoothDevice? = null

    @Volatile
    private var isAppRegistered: Boolean = false

    @Volatile
    private var hiddenHostAddresses: Set<String> = emptySet()

    private val latestReportRef = AtomicReference(GamepadReportEncoder.neutralReport())
    private var receiverRegistered = false

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> refreshEnvironment()
                BluetoothAdapter.ACTION_SCAN_MODE_CHANGED -> {
                    val scanMode = intent.getIntExtra(
                        BluetoothAdapter.EXTRA_SCAN_MODE,
                        BluetoothAdapter.SCAN_MODE_NONE
                    )
                    val discoverable = scanMode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE
                    val current = _status.value
                    if (current is HidStatus.Ready) {
                        _status.value = current.copy(isDiscoverable = discoverable)
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> refreshBondedHosts()
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        @SuppressLint("MissingPermission")
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            val deviceProxy = proxy as? BluetoothHidDevice ?: return
            hidDevice = deviceProxy
            registerHidApp(deviceProxy)
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            hidDevice = null
            activeDevice = null
            isAppRegistered = false
            HidForegroundService.stop(appContext)
            refreshEnvironment()
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        @SuppressLint("MissingPermission")
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isAppRegistered = registered
            if (!registered) {
                activeDevice = null
                HidForegroundService.stop(appContext)
                if (bluetoothAdapter?.isEnabled == true && hasRequiredPermissions()) {
                    _status.value = HidStatus.Error(
                        title = "HID Profile Unregistered",
                        message = "System Bluetooth released the gamepad slot. Tap Retry to re-register.",
                        recoveryAction = ErrorRecoveryAction.RETRY_HID_REGISTRATION
                    )
                } else {
                    refreshEnvironment()
                }
                return
            }

            refreshBondedHosts()
            val connectedNow = hidDevice?.connectedDevices?.firstOrNull()
            if (connectedNow != null) {
                handleConnectedDevice(connectedNow)
            } else {
                // Keep the 0x1124 HID SDP service registered across Bluetooth Settings / Discoverable switches.
                HidForegroundService.startOrUpdate(appContext, null)
                _status.value = HidStatus.Ready(isDiscoverable = isCurrentlyDiscoverable())
            }
        }

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTING -> {
                    activeDevice = null
                    _status.value = HidStatus.Connecting(device.toBondedHost(isConnected = false))
                    refreshBondedHosts()
                }
                BluetoothProfile.STATE_CONNECTED -> handleConnectedDevice(device)
                BluetoothProfile.STATE_DISCONNECTED -> {
                    val wasConnecting = _status.value is HidStatus.Connecting
                    if (activeDevice?.address == device.address || activeDevice == null) {
                        activeDevice = null
                        HidForegroundService.stop(appContext)
                        _status.value = if (wasConnecting) {
                            HidStatus.Error(
                                title = "Host Declined Gamepad Link",
                                message = "${device.safeName()} cached an older pairing without the Gamepad profile. Remove this phone on ${device.safeName()}, tap Make Phone Discoverable below, and pair fresh.",
                                recoveryAction = ErrorRecoveryAction.MAKE_DISCOVERABLE
                            )
                        } else {
                            HidStatus.Ready(isDiscoverable = isCurrentlyDiscoverable())
                        }
                    }
                    refreshBondedHosts()
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            val proxy = hidDevice ?: return
            if (type == BluetoothHidDevice.REPORT_TYPE_INPUT) {
                val report = latestReportRef.get()
                proxy.replyReport(
                    device,
                    BluetoothHidDevice.REPORT_TYPE_INPUT,
                    GamepadHidDescriptor.REPORT_ID.toByte(),
                    report
                )
            } else {
                proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
            }
        }

        @SuppressLint("MissingPermission")
        override fun onSetProtocol(device: BluetoothDevice, protocol: Byte) {
            // Host switches between boot/report protocol; standard report mode is always active.
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice) {
            if (activeDevice?.address == device.address) {
                activeDevice = null
                HidForegroundService.stop(appContext)
                _status.value = HidStatus.Ready(isDiscoverable = isCurrentlyDiscoverable())
                refreshBondedHosts()
            }
        }
    }

    fun start() {
        registerReceiverIfNeeded()
        refreshEnvironment()
    }

    fun stop() {
        unregisterReceiverIfNeeded()
        val proxy = hidDevice
        val adapter = bluetoothAdapter
        if (proxy != null && adapter != null) {
            hidExecutor.execute {
                try {
                    if (hasRequiredPermissions() && isAppRegistered) {
                        @SuppressLint("MissingPermission")
                        val ignored = proxy.unregisterApp()
                    }
                } catch (_: SecurityException) {
                } finally {
                    adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
                }
            }
        }
        hidDevice = null
        activeDevice = null
        isAppRegistered = false
        HidForegroundService.stop(appContext)
    }

    fun refreshEnvironment() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _bondedHosts.value = emptyList()
            _status.value = HidStatus.BluetoothUnsupported
            return
        }
        if (!hasRequiredPermissions()) {
            _bondedHosts.value = emptyList()
            _status.value = HidStatus.PermissionRequired
            return
        }
        if (!adapter.isEnabled) {
            activeDevice = null
            isAppRegistered = false
            HidForegroundService.stop(appContext)
            _bondedHosts.value = emptyList()
            _status.value = HidStatus.BluetoothOff
            return
        }

        refreshBondedHosts()

        val existingProxy = hidDevice
        if (existingProxy == null) {
            _status.value = HidStatus.Loading
            val ok = adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
            if (!ok) {
                _status.value = HidStatus.Error(
                    title = "HID Service Unavailable",
                    message = "This device did not expose the Bluetooth HID Device profile.",
                    recoveryAction = ErrorRecoveryAction.RETRY_HID_REGISTRATION
                )
            }
        } else if (!isAppRegistered) {
            _status.value = HidStatus.Loading
            registerHidApp(existingProxy)
        } else {
            val connected = activeDevice
            if (connected != null) {
                _status.value = HidStatus.Connected(connected.toBondedHost(isConnected = true))
            } else {
                _status.value = HidStatus.Ready(isDiscoverable = isCurrentlyDiscoverable())
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun retryRegistration() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled || !hasRequiredPermissions()) {
            refreshEnvironment()
            return
        }
        _status.value = HidStatus.Loading
        val proxy = hidDevice
        if (proxy == null) {
            adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
        } else {
            hidExecutor.execute {
                try {
                    proxy.unregisterApp()
                } catch (_: Exception) {
                }
                registerHidApp(proxy)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToHost(address: String) {
        if (!hasRequiredPermissions()) {
            _status.value = HidStatus.PermissionRequired
            return
        }
        val proxy = hidDevice
        val adapter = bluetoothAdapter
        if (proxy == null || adapter == null || !isAppRegistered) {
            refreshEnvironment()
            return
        }
        val target = adapter.bondedDevices?.firstOrNull { it.address == address }
        if (target == null) {
            _status.value = HidStatus.Error(
                title = "Host Not Found",
                message = "The selected Bluetooth host is no longer paired.",
                recoveryAction = ErrorRecoveryAction.RETRY_HID_REGISTRATION
            )
            refreshBondedHosts()
            return
        }
        _status.value = HidStatus.Connecting(target.toBondedHost(isConnected = false))
        hidExecutor.execute {
            val started = try {
                proxy.connect(target)
            } catch (_: SecurityException) {
                false
            }
            if (!started) {
                _status.value = HidStatus.Error(
                    title = "Connection Rejected",
                    message = "Ensure Bluetooth is open on ${target.safeName()} and accept the pairing/HID request.",
                    recoveryAction = ErrorRecoveryAction.RETRY_HID_REGISTRATION
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectCurrentHost() {
        val proxy = hidDevice ?: return
        val device = activeDevice ?: return
        hidExecutor.execute {
            try {
                // Send clean neutral report before disconnecting so no stuck sticks remain on host.
                val neutral = GamepadReportEncoder.neutralReport()
                latestReportRef.set(neutral)
                proxy.sendReport(device, GamepadHidDescriptor.REPORT_ID, neutral)
                proxy.disconnect(device)
            } catch (_: SecurityException) {
            }
        }
        activeDevice = null
        HidForegroundService.stop(appContext)
        _status.value = HidStatus.Ready(isDiscoverable = isCurrentlyDiscoverable())
        refreshBondedHosts()
    }

    fun hideHostFromList(address: String) {
        hiddenHostAddresses = hiddenHostAddresses + address
        refreshBondedHosts()
    }

    fun restoreHostToList(address: String) {
        hiddenHostAddresses = hiddenHostAddresses - address
        refreshBondedHosts()
    }

    @SuppressLint("MissingPermission")
    fun sendInputReport(reportBytes: ByteArray) {
        val copy = reportBytes.copyOf()
        latestReportRef.set(copy)
        val device = activeDevice ?: return
        val proxy = hidDevice ?: return
        if (!isAppRegistered || !hasRequiredPermissions()) return
        hidExecutor.execute {
            try {
                proxy.sendReport(device, GamepadHidDescriptor.REPORT_ID, copy)
            } catch (_: SecurityException) {
            }
        }
    }

    fun requiredPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_SCAN
        )
    } else {
        emptyArray()
    }

    fun hasRequiredPermissions(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val connectGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
        val advertiseGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.BLUETOOTH_ADVERTISE
        ) == PackageManager.PERMISSION_GRANTED
        return connectGranted && advertiseGranted
    }

    @SuppressLint("MissingPermission")
    private fun registerHidApp(proxy: BluetoothHidDevice) {
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "CloudPad Controller",
            "Wireless Gamepad for Cloud Gaming",
            "CloudPad",
            BluetoothHidDevice.SUBCLASS2_GAMEPAD,
            GamepadHidDescriptor.DESCRIPTOR
        )
        val outQos = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            800,
            9,
            0,
            11250,
            BluetoothHidDeviceAppQosSettings.MAX
        )
        hidExecutor.execute {
            val accepted = try {
                proxy.registerApp(sdp, null, outQos, hidExecutor, hidCallback)
            } catch (_: SecurityException) {
                false
            }
            if (!accepted) {
                isAppRegistered = false
                _status.value = HidStatus.Error(
                    title = "Could Not Start Gamepad",
                    message = "Another controller app may hold the Bluetooth HID slot. Tap Retry to reclaim it.",
                    recoveryAction = ErrorRecoveryAction.RETRY_HID_REGISTRATION
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleConnectedDevice(device: BluetoothDevice) {
        activeDevice = device
        val host = device.toBondedHost(isConnected = true)
        _status.value = HidStatus.Connected(host)
        HidForegroundService.startOrUpdate(appContext, host.name)
        refreshBondedHosts()
        // Send initial neutral report so host registers axes at 0.
        val neutral = GamepadReportEncoder.neutralReport()
        latestReportRef.set(neutral)
        hidExecutor.execute {
            try {
                hidDevice?.sendReport(device, GamepadHidDescriptor.REPORT_ID, neutral)
            } catch (_: SecurityException) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshBondedHosts() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled || !hasRequiredPermissions()) {
            _bondedHosts.value = emptyList()
            return
        }
        val activeAddr = activeDevice?.address
        val hosts = try {
            adapter.bondedDevices.orEmpty()
                .filter { it.address !in hiddenHostAddresses }
                .map { device ->
                    device.toBondedHost(isConnected = device.address == activeAddr)
                }
                .sortedWith(compareByDescending<BondedHost> { it.isConnected }.thenBy { it.name.lowercase() })
        } catch (_: SecurityException) {
            emptyList()
        }
        _bondedHosts.value = hosts
    }

    @SuppressLint("MissingPermission")
    private fun isCurrentlyDiscoverable(): Boolean {
        return try {
            bluetoothAdapter?.scanMode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE
        } catch (_: SecurityException) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toBondedHost(isConnected: Boolean): BondedHost {
        val kind = when (bluetoothClass?.majorDeviceClass) {
            BluetoothClass.Device.Major.COMPUTER -> HostDeviceKind.COMPUTER
            BluetoothClass.Device.Major.PHONE -> HostDeviceKind.PHONE
            BluetoothClass.Device.Major.AUDIO_VIDEO -> HostDeviceKind.TV_OR_MEDIA
            else -> HostDeviceKind.OTHER
        }
        return BondedHost(
            address = address,
            name = safeName(),
            kind = kind,
            isConnected = isConnected
        )
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.safeName(): String {
        val raw = try {
            name
        } catch (_: SecurityException) {
            null
        }
        return raw?.takeIf { it.isNotBlank() } ?: address
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            appContext,
            bluetoothStateReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true
    }

    private fun unregisterReceiverIfNeeded() {
        if (!receiverRegistered) return
        try {
            appContext.unregisterReceiver(bluetoothStateReceiver)
        } catch (_: IllegalArgumentException) {
        }
        receiverRegistered = false
    }
}
