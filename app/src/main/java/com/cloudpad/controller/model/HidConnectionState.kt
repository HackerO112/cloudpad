package com.cloudpad.controller.model

enum class HostDeviceKind {
    COMPUTER,
    PHONE,
    TV_OR_MEDIA,
    OTHER
}

data class BondedHost(
    val address: String,
    val name: String,
    val kind: HostDeviceKind,
    val isConnected: Boolean = false,
    val isBonded: Boolean = true
)

sealed interface HidStatus {
    data object Loading : HidStatus
    data object BluetoothUnsupported : HidStatus
    data object PermissionRequired : HidStatus
    data object BluetoothOff : HidStatus
    data class Ready(val isDiscoverable: Boolean = false) : HidStatus
    data class Connecting(val host: BondedHost) : HidStatus
    data class Connected(val host: BondedHost) : HidStatus
    data class Error(
        val title: String,
        val message: String,
        val recoveryAction: ErrorRecoveryAction,
        val secondaryAction: ErrorRecoveryAction? = null
    ) : HidStatus
}

enum class ErrorRecoveryAction {
    GRANT_PERMISSIONS,
    ENABLE_BLUETOOTH,
    RETRY_HID_REGISTRATION,
    MAKE_DISCOVERABLE,
    OPEN_BLUETOOTH_SETTINGS
}
