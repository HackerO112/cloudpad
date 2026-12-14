package com.cloudpad.controller.hid

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Manages the Android BluetoothHidDevice profile lifecycle, nearby host discovery,
 * bond-to-HID handoff, connection watchdogs, and event-driven HID report transmission.
 * Uses a single dedicated ScheduledExecutorService so Binder calls never block the UI
 * thread and idle CPU stays at 0%.
 */
class BluetoothHidManager(context: Context) {

    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val hidExecutor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "CloudPad-HID").apply { isDaemon = true }
    }

    private val _status = MutableStateFlow<HidStatus>(HidStatus.Loading)
    val status: StateFlow<HidStatus> = _status.asStateFlow()

    private val _bondedHosts = MutableStateFlow<List<BondedHost>>(emptyList())
    val bondedHosts: StateFlow<List<BondedHost>> = _bondedHosts.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<BondedHost>>(emptyList())
    val discoveredHosts: StateFlow<List<BondedHost>> = _discoveredHosts.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    @Volatile
    private var hidDevice: BluetoothHidDevice? = null

    @Volatile
    private var activeDevice: BluetoothDevice? = null

    @Volatile
    private var isAppRegistered: Boolean = false

    @Volatile
    private var hiddenHostAddresses: Set<String> = emptySet()

    @Volatile
    private var pendingAutoConnectAddress: String? = null

    @Volatile
    private var connectWatchdog: ScheduledFuture<*>? = null

    private val connectAttemptGen = AtomicInteger(0)
    private val discoveredMap = ConcurrentHashMap<String, BondedHost>()
    private val latestReportRef = AtomicReference(GamepadReportEncoder.neutralReport())
    private var receiverRegistered = false

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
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
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _isScanning.value = true
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                }
                BluetoothDevice.ACTION_FOUND -> {
                    val device = extractDevice(intent) ?: return
                    if (!hasRequiredPermissions()) return
                    val bondedSet = try {
                        bluetoothAdapter?.bondedDevices.orEmpty().mapTo(HashSet()) { it.address }
                    } catch (_: SecurityException) {
                        emptySet()
                    }
                    if (device.address in bondedSet) return
                    val displayName = device.safeNameOrNull() ?: return
                    val host = device.toBondedHost(isConnected = false, isBonded = false)
                        .copy(name = displayName)
                    discoveredMap[device.address] = host
                    publishDiscoveredHosts()
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = extractDevice(intent)
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                    val prevState = intent.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, BluetoothDevice.ERROR)

                    refreshBondedHosts()

                    if (device != null && bondState == BluetoothDevice.BOND_BONDED) {
                        discoveredMap.remove(device.address)
                        publishDiscoveredHosts()
                        val targetAddr = device.address
                        val autoForTarget = pendingAutoConnectAddress == targetAddr ||
                            (activeDevice == null && isAppRegistered && _status.value !is HidStatus.Connected)
                        if (autoForTarget) {
                            if (pendingAutoConnectAddress == targetAddr) {
                                pendingAutoConnectAddress = null
                            }
                            // Allow Android's BT stack ~350ms to commit link keys before opening HID L2CAP.
                            hidExecutor.schedule({
                                if (activeDevice == null && isAppRegistered && _status.value !is HidStatus.Connected) {
                                    connectToHost(targetAddr)
                                }
                            }, 350L, TimeUnit.MILLISECONDS)
                        }
                    } else if (
                        device != null &&
                        prevState == BluetoothDevice.BOND_BONDING &&
                        bondState == BluetoothDevice.BOND_NONE
                    ) {
                        val wasPending = pendingAutoConnectAddress == device.address ||
                            (_status.value as? HidStatus.Connecting)?.host?.address == device.address
                        if (pendingAutoConnectAddress == device.address) {
                            pendingAutoConnectAddress = null
                        }
                        if (wasPending) {
                            cancelWatchdog()
                            connectAttemptGen.incrementAndGet()
                            _status.value = HidStatus.Error(
                                title = "Pairing Did Not Complete",
                                message = "Could not pair with ${device.safeName()}. If it was forgotten on only one side, tap Forget on BOTH this phone and ${device.safeName()}, then make phone discoverable and pair again.",
                                recoveryAction = ErrorRecoveryAction.MAKE_DISCOVERABLE,
                                secondaryAction = ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS
                            )
                        }
                    }
                }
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
            cancelWatchdog()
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
                cancelWatchdog()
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
            val connectedNow = try {
                hidDevice?.connectedDevices?.firstOrNull()
            } catch (_: SecurityException) {
                null
            }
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
                    val currentStatus = _status.value
                    val wasConnecting = currentStatus is HidStatus.Connecting
                    if (activeDevice?.address == device.address || activeDevice == null) {
                        if (activeDevice == null) {
                            cancelWatchdog()
                            connectAttemptGen.incrementAndGet()
                        }
                        activeDevice = null
                        if (isAppRegistered) {
                            HidForegroundService.startOrUpdate(appContext, null)
                        } else {
                            HidForegroundService.stop(appContext)
                        }
                        _status.value = if (wasConnecting) {
                            HidStatus.Error(
                                title = "Host Declined Gamepad Link",
                                message = "${device.safeName()} rejected the connection (stale or one-sided pairing). Forget ${device.safeName()} in Phone Bluetooth Settings AND remove this phone on ${device.safeName()}, then pair fresh.",
                                recoveryAction = ErrorRecoveryAction.MAKE_DISCOVERABLE,
                                secondaryAction = ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS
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
                cancelWatchdog()
                activeDevice = null
                HidForegroundService.startOrUpdate(appContext, null)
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
        cancelWatchdog()
        stopHostScan()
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

    @SuppressLint("MissingPermission")
    fun refreshEnvironment() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _bondedHosts.value = emptyList()
            _discoveredHosts.value = emptyList()
            _isScanning.value = false
            _status.value = HidStatus.BluetoothUnsupported
            return
        }
        if (!hasRequiredPermissions()) {
            _bondedHosts.value = emptyList()
            _discoveredHosts.value = emptyList()
            _isScanning.value = false
            _status.value = HidStatus.PermissionRequired
            return
        }
        if (!adapter.isEnabled) {
            cancelWatchdog()
            connectAttemptGen.incrementAndGet()
            activeDevice = null
            isAppRegistered = false
            _isScanning.value = false
            discoveredMap.clear()
            _discoveredHosts.value = emptyList()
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
            val connected = try {
                existingProxy.connectedDevices.firstOrNull()
            } catch (_: SecurityException) {
                activeDevice
            }
            if (connected != null) {
                handleConnectedDevice(connected)
            } else if (_status.value !is HidStatus.Connecting) {
                activeDevice = null
                _status.value = HidStatus.Ready(isDiscoverable = isCurrentlyDiscoverable())
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun retryRegistration() {
        cancelWatchdog()
        connectAttemptGen.incrementAndGet()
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
    fun startHostScan(): Boolean {
        val adapter = bluetoothAdapter ?: return false
        if (!adapter.isEnabled) {
            refreshEnvironment()
            return false
        }
        if (!hasRequiredPermissions() || !hasScanPermission()) {
            _status.value = HidStatus.PermissionRequired
            return false
        }
        return try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            discoveredMap.clear()
            publishDiscoveredHosts()
            val started = adapter.startDiscovery()
            _isScanning.value = started
            started
        } catch (_: SecurityException) {
            _isScanning.value = false
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopHostScan() {
        val adapter = bluetoothAdapter ?: return
        try {
            if (hasScanPermission() && adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
        } catch (_: SecurityException) {
        } finally {
            _isScanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun pairAndConnectHost(address: String) {
        if (!hasRequiredPermissions()) {
            _status.value = HidStatus.PermissionRequired
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            refreshEnvironment()
            return
        }
        if (!BluetoothAdapter.checkBluetoothAddress(address)) return

        // Stopping discovery before createBond() / connect() prevents ACL page timeouts on Android.
        stopHostScan()

        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            return
        }
        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            connectToHost(address)
            return
        }

        val hostModel = discoveredMap[address] ?: device.toBondedHost(isConnected = false, isBonded = false)
        pendingAutoConnectAddress = address
        val attemptId = connectAttemptGen.incrementAndGet()
        _status.value = HidStatus.Connecting(hostModel)
        scheduleTimeoutWatchdog(
            attemptId = attemptId,
            timeoutMs = 20_000L,
            hostName = hostModel.name,
            title = "Pairing Timed Out",
            message = "No pairing confirmation received from ${hostModel.name}. Confirm the PIN dialog on both devices, or forget any old pairing on ${hostModel.name} and try again."
        )

        val initiated = try {
            device.createBond()
        } catch (_: SecurityException) {
            false
        }
        if (!initiated) {
            pendingAutoConnectAddress = null
            cancelWatchdog()
            connectAttemptGen.incrementAndGet()
            _status.value = HidStatus.Error(
                title = "Could Not Start Pairing",
                message = "Keep ${hostModel.name} discoverable on its Bluetooth settings screen, or open Phone Bluetooth Settings to pair once.",
                recoveryAction = ErrorRecoveryAction.MAKE_DISCOVERABLE,
                secondaryAction = ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS
            )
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
        stopHostScan()
        val target = adapter.bondedDevices?.firstOrNull { it.address == address }
        if (target == null) {
            if (BluetoothAdapter.checkBluetoothAddress(address) && discoveredMap.containsKey(address)) {
                pairAndConnectHost(address)
                return
            }
            _status.value = HidStatus.Error(
                title = "Host Not Paired",
                message = "The selected host was removed or forgotten. Scan nearby devices or tap Make Phone Discoverable to pair again.",
                recoveryAction = ErrorRecoveryAction.MAKE_DISCOVERABLE,
                secondaryAction = ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS
            )
            refreshBondedHosts()
            return
        }

        val attemptId = connectAttemptGen.incrementAndGet()
        val hostName = target.safeName()
        _status.value = HidStatus.Connecting(target.toBondedHost(isConnected = false))
        scheduleTimeoutWatchdog(
            attemptId = attemptId,
            timeoutMs = 12_000L,
            hostName = hostName,
            title = "Connection Timed Out",
            message = "$hostName did not accept the HID gamepad link. Ensure Bluetooth is open on $hostName; if you forgot it on one device, forget on BOTH phones/PC and re-pair."
        )

        hidExecutor.execute {
            val started = try {
                proxy.connect(target)
            } catch (_: SecurityException) {
                false
            }
            if (!started && connectAttemptGen.get() == attemptId) {
                cancelWatchdog()
                connectAttemptGen.incrementAndGet()
                _status.value = HidStatus.Error(
                    title = "Connection Rejected",
                    message = "Open Bluetooth on $hostName and accept pairing, or forget stale pairing on BOTH this phone and $hostName before re-pairing.",
                    recoveryAction = ErrorRecoveryAction.MAKE_DISCOVERABLE,
                    secondaryAction = ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS
                )
            }
        }
    }

    fun cancelConnecting() {
        cancelWatchdog()
        connectAttemptGen.incrementAndGet()
        pendingAutoConnectAddress = null
        if (_status.value is HidStatus.Connecting) {
            _status.value = if (bluetoothAdapter?.isEnabled == true && hasRequiredPermissions()) {
                HidStatus.Ready(isDiscoverable = isCurrentlyDiscoverable())
            } else {
                HidStatus.Loading
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectCurrentHost() {
        cancelWatchdog()
        connectAttemptGen.incrementAndGet()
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
        if (isAppRegistered) {
            HidForegroundService.startOrUpdate(appContext, null)
        } else {
            HidForegroundService.stop(appContext)
        }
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

    fun hasScanPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.BLUETOOTH_SCAN
        ) == PackageManager.PERMISSION_GRANTED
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
        // Null QoS allows standard Best-Effort L2CAP MTU negotiation across BlueZ, Windows, macOS & Android.
        hidExecutor.execute {
            val accepted = try {
                proxy.registerApp(sdp, null, null, hidExecutor, hidCallback)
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
        cancelWatchdog()
        connectAttemptGen.incrementAndGet()
        pendingAutoConnectAddress = null
        stopHostScan()
        activeDevice = device
        discoveredMap.remove(device.address)
        publishDiscoveredHosts()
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
        val bondedSet = try {
            adapter.bondedDevices.orEmpty()
        } catch (_: SecurityException) {
            emptySet()
        }
        val hosts = bondedSet
            .filter { it.address !in hiddenHostAddresses }
            .map { device ->
                discoveredMap.remove(device.address)
                device.toBondedHost(
                    isConnected = device.address == activeAddr,
                    isBonded = true
                )
            }
            .sortedWith(compareByDescending<BondedHost> { it.isConnected }.thenBy { it.name.lowercase() })
        _bondedHosts.value = hosts
        publishDiscoveredHosts()
    }

    private fun scheduleTimeoutWatchdog(
        attemptId: Int,
        timeoutMs: Long,
        hostName: String,
        title: String,
        message: String
    ) {
        cancelWatchdog()
        connectWatchdog = hidExecutor.schedule({
            if (connectAttemptGen.get() == attemptId && activeDevice == null && _status.value is HidStatus.Connecting) {
                pendingAutoConnectAddress = null
                _status.value = HidStatus.Error(
                    title = title,
                    message = message,
                    recoveryAction = ErrorRecoveryAction.MAKE_DISCOVERABLE,
                    secondaryAction = ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS
                )
            }
        }, timeoutMs, TimeUnit.MILLISECONDS)
    }

    private fun cancelWatchdog() {
        connectWatchdog?.cancel(false)
        connectWatchdog = null
    }

    private fun publishDiscoveredHosts() {
        val list = discoveredMap.values
            .sortedWith(
                compareBy<BondedHost> {
                    when (it.kind) {
                        HostDeviceKind.COMPUTER -> 0
                        HostDeviceKind.TV_OR_MEDIA -> 1
                        HostDeviceKind.PHONE -> 2
                        HostDeviceKind.OTHER -> 3
                    }
                }.thenBy { it.name.lowercase() }
            )
        _discoveredHosts.value = list
    }

    @Suppress("DEPRECATION")
    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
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
    private fun BluetoothDevice.toBondedHost(isConnected: Boolean, isBonded: Boolean = true): BondedHost {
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
            isConnected = isConnected,
            isBonded = isBonded
        )
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.safeNameOrNull(): String? {
        return try {
            name?.takeIf { it.isNotBlank() }
        } catch (_: SecurityException) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.safeName(): String {
        return safeNameOrNull() ?: address
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_FOUND)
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
