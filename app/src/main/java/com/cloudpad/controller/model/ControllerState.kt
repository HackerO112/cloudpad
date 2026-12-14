package com.cloudpad.controller.model

enum class ControllerSkin(val label: String) {
    XBOX("Xbox"),
    DUALSENSE("PS5"),
    SWITCH_PRO("Switch"),
    ARCADE("Arcade")
}

enum class LayoutPreset(val label: String, val summary: String) {
    AUTO_HARDWARE("Auto", "Adapts naturally to active controller & screen size"),
    CLAW_GRIP("Claw", "Raises face buttons & D-Pad for 4-finger claw grip"),
    COMPACT_REACH("Compact", "Pulls controls inward (0.90x) for quick thumb reach"),
    COMFORT_LARGE("Large", "Enlarged (1.14x) thumbsticks, triggers & buttons")
}

enum class EditableControl(val label: String) {
    LT("Left Trigger"),
    LB("Left Bumper"),
    RB("Right Bumper"),
    RT("Right Trigger"),
    LEFT_STICK("Left Stick"),
    RIGHT_STICK("Right Stick"),
    DPAD("D-Pad"),
    FACE_CLUSTER("Face Buttons"),
    L3("L3 Click"),
    R3("R3 Click"),
    CENTER_UTILITY("Center Deck")
}

data class ControlPlacement(
    val xFrac: Float,
    val yFrac: Float,
    val scale: Float = 1.0f
) {
    fun clamped(): ControlPlacement = ControlPlacement(
        xFrac = xFrac.coerceIn(0f, 1f),
        yFrac = yFrac.coerceIn(0f, 1f),
        scale = scale.coerceIn(0.75f, 1.35f)
    )
}

enum class MappingPreset(val label: String, val summary: String) {
    STANDARD_CLOUD_PC(
        "PC & Cloud Web (W3C)",
        "1:1 buttons 1–18, triggers & D-Pad for Xbox Cloud, GeForce NOW, Windows & Mac"
    ),
    UNIVERSAL(
        "Android, TV & Steam (evdev)",
        "Generic.kl & Linux evdev BTN_A..BTN_THUMBR with Brake/Accelerator axes"
    )
}

enum class TargetPlatform(
    val label: String,
    val recommendedPreset: MappingPreset,
    val connectionTip: String
) {
    WINDOWS_PC(
        label = "Windows PC",
        recommendedPreset = MappingPreset.STANDARD_CLOUD_PC,
        connectionTip = "Pair in Windows Bluetooth > Add Device for Xbox Cloud Gaming, Edge/Chrome & PC games."
    ),
    LINUX_CLOUD(
        label = "Linux / Cloud Web",
        recommendedPreset = MappingPreset.STANDARD_CLOUD_PC,
        connectionTip = "Exact W3C button, trigger & D-Pad mapping for Brave/Chrome/Firefox Xbox Cloud & GeForce NOW."
    ),
    LINUX_STEAM(
        label = "Steam (evdev)",
        recommendedPreset = MappingPreset.UNIVERSAL,
        connectionTip = "Native Linux evdev BTN_GAMEPAD layout for Steam Input, Proton & native Linux titles."
    ),
    ANDROID_TV(
        label = "Android / TV",
        recommendedPreset = MappingPreset.UNIVERSAL,
        connectionTip = "Pair in Android TV or second phone Bluetooth settings as a Wireless Gamepad."
    ),
    APPLE_MAC(
        label = "macOS / iPad",
        recommendedPreset = MappingPreset.STANDARD_CLOUD_PC,
        connectionTip = "Sequential HID layout for macOS/iPadOS browsers, GeForce NOW, Xbox Cloud & IOKit."
    )
}

enum class GamepadButton {
    A,
    B,
    X,
    Y,
    LB,
    RB,
    VIEW,
    MENU,
    GUIDE,
    L3,
    R3,
    SHARE
}

enum class DpadDirection(val hatValue: Int) {
    NONE(0),
    N(1),
    NE(2),
    E(3),
    SE(4),
    S(5),
    SW(6),
    W(7),
    NW(8);

    val hasUp: Boolean get() = this == N || this == NE || this == NW
    val hasRight: Boolean get() = this == E || this == NE || this == SE
    val hasDown: Boolean get() = this == S || this == SE || this == SW
    val hasLeft: Boolean get() = this == W || this == NW || this == SW
}

data class StickPosition(
    val x: Float = 0f,
    val y: Float = 0f
) {
    companion object {
        val ZERO = StickPosition(0f, 0f)
    }
}

data class GamepadInputState(
    val leftStick: StickPosition = StickPosition.ZERO,
    val rightStick: StickPosition = StickPosition.ZERO,
    val leftTrigger: Float = 0f,
    val rightTrigger: Float = 0f,
    val dpad: DpadDirection = DpadDirection.NONE,
    val pressedButtons: Set<GamepadButton> = emptySet()
)

data class ControllerSettings(
    val skin: ControllerSkin = ControllerSkin.XBOX,
    val targetPlatform: TargetPlatform = TargetPlatform.ANDROID_TV,
    val mappingPreset: MappingPreset = MappingPreset.UNIVERSAL,
    val deadzonePercent: Int = 8,
    val sensitivityPercent: Int = 100,
    val hapticsEnabled: Boolean = true,
    val analogTriggersEnabled: Boolean = true,
    val digitalTriggerFallback: Boolean = false,
    val nintendoMatchLabels: Boolean = false,
    val gyroAimEnabled: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val practiceModeEnabled: Boolean = false,
    val showPacketInspector: Boolean = false,
    val layoutPreset: LayoutPreset = LayoutPreset.AUTO_HARDWARE,
    val customLayout: Map<EditableControl, ControlPlacement> = emptyMap()
) {
    fun resolvePlacement(
        control: EditableControl,
        compactWidth: Boolean,
        compactHeight: Boolean
    ): ControlPlacement = customLayout[control]
        ?: LayoutEngine.defaultPlacements(layoutPreset, skin, compactWidth, compactHeight)[control]
        ?: ControlPlacement(0.5f, 0.5f, 1.0f)
}
