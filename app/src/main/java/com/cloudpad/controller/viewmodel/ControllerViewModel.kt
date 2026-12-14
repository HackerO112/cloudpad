package com.cloudpad.controller.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cloudpad.controller.data.PreferencesRepository
import com.cloudpad.controller.hid.BluetoothHidManager
import com.cloudpad.controller.hid.GamepadHidDescriptor
import com.cloudpad.controller.hid.GamepadReportEncoder
import com.cloudpad.controller.model.BondedHost
import com.cloudpad.controller.model.ControlPlacement
import com.cloudpad.controller.model.ControllerSettings
import com.cloudpad.controller.model.ControllerSkin
import com.cloudpad.controller.model.DpadDirection
import com.cloudpad.controller.model.EditableControl
import com.cloudpad.controller.model.GamepadButton
import com.cloudpad.controller.model.GamepadInputState
import com.cloudpad.controller.model.HidStatus
import com.cloudpad.controller.model.LayoutPreset
import com.cloudpad.controller.model.MappingPreset
import com.cloudpad.controller.model.StickPosition
import com.cloudpad.controller.model.TargetPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ControllerViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = PreferencesRepository(application)
    private val hidManager = BluetoothHidManager(application)

    val hidStatus: StateFlow<HidStatus> = hidManager.status
    val bondedHosts: StateFlow<List<BondedHost>> = hidManager.bondedHosts
    val discoveredHosts: StateFlow<List<BondedHost>> = hidManager.discoveredHosts
    val isScanningHosts: StateFlow<Boolean> = hidManager.isScanning

    val settings: StateFlow<ControllerSettings> = preferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ControllerSettings()
    )

    private val _inputState = MutableStateFlow(GamepadInputState())
    val inputState: StateFlow<GamepadInputState> = _inputState.asStateFlow()

    private val _lastPacketHex = MutableStateFlow(
        GamepadReportEncoder.formatHex(GamepadReportEncoder.neutralReport())
    )
    val lastPacketHex: StateFlow<String> = _lastPacketHex.asStateFlow()

    private val _isFullscreenController = MutableStateFlow(false)
    val isFullscreenController: StateFlow<Boolean> = _isFullscreenController.asStateFlow()

    private val _isEditLayoutMode = MutableStateFlow(false)
    val isEditLayoutMode: StateFlow<Boolean> = _isEditLayoutMode.asStateFlow()

    private val reportTrigger = Channel<Unit>(Channel.CONFLATED)
    private val encodeBuffer = ByteArray(GamepadHidDescriptor.REPORT_BYTE_SIZE)
    private var lastDispatchedBuffer = ByteArray(GamepadHidDescriptor.REPORT_BYTE_SIZE)

    private var previousCalibrationSnapshot: ControllerSettings? = null

    init {
        viewModelScope.launch {
            preferences.migrateLegacyDefaultsIfNeeded()
        }
        hidManager.start()
        // Event-driven HID dispatcher: parks with 0% CPU whenever no input events occur.
        viewModelScope.launch(Dispatchers.Default) {
            for (signal in reportTrigger) {
                val currentInput = _inputState.value
                val currentSettings = settings.value
                GamepadReportEncoder.encode(currentInput, currentSettings, encodeBuffer)
                if (!encodeBuffer.contentEquals(lastDispatchedBuffer)) {
                    lastDispatchedBuffer = encodeBuffer.copyOf()
                    if (currentSettings.showPacketInspector) {
                        _lastPacketHex.value = GamepadReportEncoder.formatHex(lastDispatchedBuffer)
                    }
                    hidManager.sendInputReport(lastDispatchedBuffer)
                    // Light 8ms pacing (~125Hz cap) only while active bursts happen.
                    delay(8L)
                }
            }
        }
    }

    override fun onCleared() {
        releaseAllInputs()
        hidManager.stop()
        super.onCleared()
    }

    fun requiredBluetoothPermissions(): Array<String> = hidManager.requiredPermissions()

    fun hasRequiredBluetoothPermissions(): Boolean = hidManager.hasRequiredPermissions()

    fun hasScanPermission(): Boolean = hidManager.hasScanPermission()

    fun refreshBluetoothState() {
        hidManager.refreshEnvironment()
    }

    fun retryHidRegistration() {
        hidManager.retryRegistration()
    }

    fun startHostScan(): Boolean = hidManager.startHostScan()

    fun stopHostScan() {
        hidManager.stopHostScan()
    }

    fun pairAndConnectHost(host: BondedHost) {
        hidManager.pairAndConnectHost(host.address)
    }

    fun connectToHost(host: BondedHost) {
        hidManager.connectToHost(host.address)
    }

    fun cancelConnecting() {
        hidManager.cancelConnecting()
    }

    fun disconnectHost() {
        releaseAllInputs()
        hidManager.disconnectCurrentHost()
    }

    fun hideHost(address: String) {
        hidManager.hideHostFromList(address)
    }

    fun restoreHost(address: String) {
        hidManager.restoreHostToList(address)
    }

    fun setFullscreenController(enabled: Boolean) {
        if (!enabled) {
            _isEditLayoutMode.value = false
        }
        _isFullscreenController.value = enabled
    }

    fun setEditLayoutMode(enabled: Boolean) {
        if (enabled) {
            releaseAllInputs()
        }
        _isEditLayoutMode.value = enabled
    }

    fun applyLayoutPreset(preset: LayoutPreset) {
        viewModelScope.launch {
            preferences.updateSettings {
                it.copy(
                    layoutPreset = preset,
                    customLayout = emptyMap()
                )
            }
        }
    }

    fun saveCustomLayout(placements: Map<EditableControl, ControlPlacement>) {
        val sanitized = placements.mapValues { (_, p) -> p.clamped() }
        viewModelScope.launch {
            preferences.updateSettings { it.copy(customLayout = sanitized) }
        }
    }

    fun resetCustomLayout() {
        viewModelScope.launch {
            preferences.updateSettings {
                it.copy(
                    layoutPreset = LayoutPreset.AUTO_HARDWARE,
                    customLayout = emptyMap()
                )
            }
        }
    }

    fun setSkin(skin: ControllerSkin) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(skin = skin) }
        }
    }

    fun setTargetPlatform(platform: TargetPlatform) {
        viewModelScope.launch {
            preferences.updateSettings {
                it.copy(
                    targetPlatform = platform,
                    mappingPreset = platform.recommendedPreset
                )
            }
            reportTrigger.trySend(Unit)
        }
    }

    fun setMappingPreset(preset: MappingPreset) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(mappingPreset = preset) }
            reportTrigger.trySend(Unit)
        }
    }

    fun setDeadzonePercent(percent: Int) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(deadzonePercent = percent.coerceIn(0, 35)) }
            reportTrigger.trySend(Unit)
        }
    }

    fun setSensitivityPercent(percent: Int) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(sensitivityPercent = percent.coerceIn(50, 150)) }
            reportTrigger.trySend(Unit)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(hapticsEnabled = enabled) }
        }
    }

    fun setAnalogTriggersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(analogTriggersEnabled = enabled) }
            reportTrigger.trySend(Unit)
        }
    }

    fun setDigitalTriggerFallback(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(digitalTriggerFallback = enabled) }
            reportTrigger.trySend(Unit)
        }
    }

    fun setNintendoMatchLabels(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(nintendoMatchLabels = enabled) }
            reportTrigger.trySend(Unit)
        }
    }

    fun setGyroAimEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(gyroAimEnabled = enabled) }
            if (!enabled) {
                setRightStick(0f, 0f)
            }
        }
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(keepScreenAwake = enabled) }
        }
    }

    fun setPracticeMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(practiceModeEnabled = enabled) }
        }
    }

    fun setShowPacketInspector(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(showPacketInspector = enabled) }
            if (enabled) {
                _lastPacketHex.value = GamepadReportEncoder.formatHex(lastDispatchedBuffer)
            }
        }
    }

    fun resetCalibrationToDefaults() {
        val current = settings.value
        previousCalibrationSnapshot = current
        viewModelScope.launch {
            preferences.saveSettings(
                current.copy(
                    deadzonePercent = 8,
                    sensitivityPercent = 100,
                    analogTriggersEnabled = true,
                    digitalTriggerFallback = false,
                    nintendoMatchLabels = false,
                    layoutPreset = LayoutPreset.AUTO_HARDWARE,
                    customLayout = emptyMap(),
                    mappingPreset = current.targetPlatform.recommendedPreset
                )
            )
            reportTrigger.trySend(Unit)
        }
    }

    fun undoResetCalibration() {
        val snapshot = previousCalibrationSnapshot ?: return
        previousCalibrationSnapshot = null
        viewModelScope.launch {
            preferences.saveSettings(snapshot)
            reportTrigger.trySend(Unit)
        }
    }

    fun setLeftStick(x: Float, y: Float) {
        _inputState.update { it.copy(leftStick = StickPosition(x.coerceIn(-1f, 1f), y.coerceIn(-1f, 1f))) }
        reportTrigger.trySend(Unit)
    }

    fun setRightStick(x: Float, y: Float) {
        _inputState.update { it.copy(rightStick = StickPosition(x.coerceIn(-1f, 1f), y.coerceIn(-1f, 1f))) }
        reportTrigger.trySend(Unit)
    }

    fun setLeftTrigger(value: Float) {
        _inputState.update { it.copy(leftTrigger = value.coerceIn(0f, 1f)) }
        reportTrigger.trySend(Unit)
    }

    fun setRightTrigger(value: Float) {
        _inputState.update { it.copy(rightTrigger = value.coerceIn(0f, 1f)) }
        reportTrigger.trySend(Unit)
    }

    fun setDpad(direction: DpadDirection) {
        if (_inputState.value.dpad == direction) return
        _inputState.update { it.copy(dpad = direction) }
        reportTrigger.trySend(Unit)
    }

    fun setButtonPressed(button: GamepadButton, pressed: Boolean) {
        _inputState.update { current ->
            val updatedButtons = if (pressed) {
                current.pressedButtons + button
            } else {
                current.pressedButtons - button
            }
            if (updatedButtons == current.pressedButtons) current else current.copy(pressedButtons = updatedButtons)
        }
        reportTrigger.trySend(Unit)
    }

    fun releaseAllInputs() {
        _inputState.value = GamepadInputState()
        val neutral = GamepadReportEncoder.neutralReport()
        if (!neutral.contentEquals(lastDispatchedBuffer)) {
            lastDispatchedBuffer = neutral
            if (settings.value.showPacketInspector) {
                _lastPacketHex.value = GamepadReportEncoder.formatHex(neutral)
            }
            hidManager.sendInputReport(neutral)
        }
    }
}
