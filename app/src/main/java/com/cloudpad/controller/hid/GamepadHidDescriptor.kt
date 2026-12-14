package com.cloudpad.controller.hid

import com.cloudpad.controller.model.ControllerSettings
import com.cloudpad.controller.model.ControllerSkin
import com.cloudpad.controller.model.DpadDirection
import com.cloudpad.controller.model.GamepadButton
import com.cloudpad.controller.model.GamepadInputState
import com.cloudpad.controller.model.MappingPreset
import com.cloudpad.controller.model.StickPosition
import kotlin.math.hypot
import kotlin.math.roundToInt

object GamepadHidDescriptor {
    const val REPORT_ID: Int = 1
    const val REPORT_BYTE_SIZE: Int = 14

    /**
     * Standard Bluetooth HID Gamepad descriptor (14 bytes):
     * - 4x 16-bit signed axes: X, Y (Left Stick) + Z, Rz (Right Stick)
     * - 2x 8-bit unsigned Simulation triggers: Brake (LT) + Accelerator (RT)
     * - 4-bit Hat Switch (1..8 with null state 0) + 4-bit constant pad
     * - 18x 1-bit digital buttons + 6-bit constant pad (covers all W3C Standard 0..17 bits cleanly)
     */
    val DESCRIPTOR: ByteArray = byteArrayOf(
        0x05.toByte(), 0x01.toByte(), // USAGE_PAGE (Generic Desktop)
        0x09.toByte(), 0x05.toByte(), // USAGE (Game Pad)
        0xA1.toByte(), 0x01.toByte(), // COLLECTION (Application)
        0x85.toByte(), 0x01.toByte(), //   REPORT_ID (1)

        // Analog sticks (8 bytes)
        0x05.toByte(), 0x01.toByte(), //   USAGE_PAGE (Generic Desktop)
        0x09.toByte(), 0x30.toByte(), //   USAGE (X)
        0x09.toByte(), 0x31.toByte(), //   USAGE (Y)
        0x09.toByte(), 0x32.toByte(), //   USAGE (Z)
        0x09.toByte(), 0x35.toByte(), //   USAGE (Rz)
        0x16.toByte(), 0x01.toByte(), 0x80.toByte(), // LOGICAL_MINIMUM (-32767)
        0x26.toByte(), 0xFF.toByte(), 0x7F.toByte(), // LOGICAL_MAXIMUM (32767)
        0x75.toByte(), 0x10.toByte(), //   REPORT_SIZE (16)
        0x95.toByte(), 0x04.toByte(), //   REPORT_COUNT (4)
        0x81.toByte(), 0x02.toByte(), //   INPUT (Data,Var,Abs)

        // Analog triggers (2 bytes)
        0x05.toByte(), 0x02.toByte(), //   USAGE_PAGE (Simulation Controls)
        0x09.toByte(), 0xC5.toByte(), //   USAGE (Brake)
        0x09.toByte(), 0xC4.toByte(), //   USAGE (Accelerator)
        0x15.toByte(), 0x00.toByte(), //   LOGICAL_MINIMUM (0)
        0x26.toByte(), 0xFF.toByte(), 0x00.toByte(), // LOGICAL_MAXIMUM (255)
        0x75.toByte(), 0x08.toByte(), //   REPORT_SIZE (8)
        0x95.toByte(), 0x02.toByte(), //   REPORT_COUNT (2)
        0x81.toByte(), 0x02.toByte(), //   INPUT (Data,Var,Abs)

        // D-Pad Hat Switch + 4-bit padding (1 byte)
        0x05.toByte(), 0x01.toByte(), //   USAGE_PAGE (Generic Desktop)
        0x09.toByte(), 0x39.toByte(), //   USAGE (Hat switch)
        0x15.toByte(), 0x01.toByte(), //   LOGICAL_MINIMUM (1)
        0x25.toByte(), 0x08.toByte(), //   LOGICAL_MAXIMUM (8)
        0x35.toByte(), 0x00.toByte(), //   PHYSICAL_MINIMUM (0)
        0x46.toByte(), 0x3B.toByte(), 0x01.toByte(), // PHYSICAL_MAXIMUM (315)
        0x65.toByte(), 0x14.toByte(), //   UNIT (Eng Rot:Angular Pos)
        0x75.toByte(), 0x04.toByte(), //   REPORT_SIZE (4)
        0x95.toByte(), 0x01.toByte(), //   REPORT_COUNT (1)
        0x81.toByte(), 0x42.toByte(), //   INPUT (Data,Var,Abs,Null)
        0x65.toByte(), 0x00.toByte(), //   UNIT (None)
        0x45.toByte(), 0x00.toByte(), //   PHYSICAL_MAXIMUM (0)
        0x75.toByte(), 0x04.toByte(), //   REPORT_SIZE (4)
        0x95.toByte(), 0x01.toByte(), //   REPORT_COUNT (1)
        0x81.toByte(), 0x03.toByte(), //   INPUT (Cnst,Var,Abs)

        // 18 Digital buttons + 6-bit padding (3 bytes)
        0x05.toByte(), 0x09.toByte(), //   USAGE_PAGE (Button)
        0x19.toByte(), 0x01.toByte(), //   USAGE_MINIMUM (Button 1)
        0x29.toByte(), 0x12.toByte(), //   USAGE_MAXIMUM (Button 18)
        0x15.toByte(), 0x00.toByte(), //   LOGICAL_MINIMUM (0)
        0x25.toByte(), 0x01.toByte(), //   LOGICAL_MAXIMUM (1)
        0x75.toByte(), 0x01.toByte(), //   REPORT_SIZE (1)
        0x95.toByte(), 0x12.toByte(), //   REPORT_COUNT (18)
        0x81.toByte(), 0x02.toByte(), //   INPUT (Data,Var,Abs)
        0x75.toByte(), 0x06.toByte(), //   REPORT_SIZE (6)
        0x95.toByte(), 0x01.toByte(), //   REPORT_COUNT (1)
        0x81.toByte(), 0x03.toByte(), //   INPUT (Cnst,Var,Abs)

        0xC0.toByte()                 // END_COLLECTION
    )
}

object GamepadReportEncoder {
    private const val AXIS_MAX = 32767f

    fun encode(
        input: GamepadInputState,
        settings: ControllerSettings,
        outBuffer: ByteArray = ByteArray(GamepadHidDescriptor.REPORT_BYTE_SIZE)
    ): ByteArray {
        require(outBuffer.size == GamepadHidDescriptor.REPORT_BYTE_SIZE) {
            "Report buffer must be ${GamepadHidDescriptor.REPORT_BYTE_SIZE} bytes"
        }

        val deadzone = (settings.deadzonePercent.coerceIn(0, 35)) / 100f
        val sensitivity = (settings.sensitivityPercent.coerceIn(50, 150)) / 100f

        val (lx, ly) = processStick(input.leftStick, deadzone, sensitivity)
        val (rx, ry) = processStick(input.rightStick, deadzone, sensitivity)

        writeInt16LE(outBuffer, 0, lx)
        writeInt16LE(outBuffer, 2, ly)
        writeInt16LE(outBuffer, 4, rx)
        writeInt16LE(outBuffer, 6, ry)

        val ltVal = quantizeTrigger(input.leftTrigger, settings.analogTriggersEnabled)
        val rtVal = quantizeTrigger(input.rightTrigger, settings.analogTriggersEnabled)
        outBuffer[8] = ltVal.toByte()
        outBuffer[9] = rtVal.toByte()

        outBuffer[10] = (input.dpad.hatValue and 0x0F).toByte()

        val normalizedButtons = if (settings.skin == ControllerSkin.SWITCH_PRO && settings.nintendoMatchLabels) {
            remapNintendoLabels(input.pressedButtons)
        } else {
            input.pressedButtons
        }
        val digitalThreshold = if (settings.mappingPreset == MappingPreset.STANDARD_CLOUD_PC) 38 else 64
        val sendTriggerBits = settings.mappingPreset == MappingPreset.STANDARD_CLOUD_PC ||
            settings.digitalTriggerFallback

        val mask = encodeButtonMask(
            buttons = normalizedButtons,
            preset = settings.mappingPreset,
            ltDigitalActive = sendTriggerBits && ltVal >= digitalThreshold,
            rtDigitalActive = sendTriggerBits && rtVal >= digitalThreshold,
            dpad = input.dpad
        )
        outBuffer[11] = (mask and 0xFF).toByte()
        outBuffer[12] = ((mask ushr 8) and 0xFF).toByte()
        outBuffer[13] = ((mask ushr 16) and 0xFF).toByte()

        return outBuffer
    }

    fun neutralReport(): ByteArray = ByteArray(GamepadHidDescriptor.REPORT_BYTE_SIZE)

    private fun remapNintendoLabels(buttons: Set<GamepadButton>): Set<GamepadButton> {
        if (buttons.isEmpty()) return buttons
        return buttons.mapTo(HashSet(buttons.size)) { btn ->
            when (btn) {
                GamepadButton.A -> GamepadButton.B
                GamepadButton.B -> GamepadButton.A
                GamepadButton.X -> GamepadButton.Y
                GamepadButton.Y -> GamepadButton.X
                else -> btn
            }
        }
    }

    fun processStick(
        stick: StickPosition,
        deadzone: Float,
        sensitivity: Float
    ): Pair<Int, Int> {
        val rawMag = hypot(stick.x, stick.y)
        if (rawMag <= deadzone || rawMag == 0f) {
            return 0 to 0
        }
        val clampedMag = rawMag.coerceAtMost(1f)
        val rescaledMag = if (deadzone >= 0.99f) 0f else (clampedMag - deadzone) / (1f - deadzone)
        val scaledMag = (rescaledMag * sensitivity).coerceIn(0f, 1f)
        val nx = (stick.x / rawMag) * scaledMag
        val ny = (stick.y / rawMag) * scaledMag
        return (nx * AXIS_MAX).roundToInt().coerceIn(-32767, 32767) to
            (ny * AXIS_MAX).roundToInt().coerceIn(-32767, 32767)
    }

    fun quantizeTrigger(value: Float, analogEnabled: Boolean): Int {
        val clamped = value.coerceIn(0f, 1f)
        return if (analogEnabled) {
            (clamped * 255f).roundToInt().coerceIn(0, 255)
        } else {
            if (clamped >= 0.25f) 255 else 0
        }
    }

    fun encodeButtonMask(
        buttons: Set<GamepadButton>,
        preset: MappingPreset,
        ltDigitalActive: Boolean = false,
        rtDigitalActive: Boolean = false,
        dpad: DpadDirection = DpadDirection.NONE
    ): Int {
        var mask = 0
        for (button in buttons) {
            val bitIndex = when (preset) {
                MappingPreset.UNIVERSAL -> universalBit(button)
                MappingPreset.STANDARD_CLOUD_PC -> standardWebBit(button)
            }
            mask = mask or (1 shl bitIndex)
        }
        if (ltDigitalActive) {
            val bit = if (preset == MappingPreset.UNIVERSAL) 8 else 6
            mask = mask or (1 shl bit)
        }
        if (rtDigitalActive) {
            val bit = if (preset == MappingPreset.UNIVERSAL) 9 else 7
            mask = mask or (1 shl bit)
        }
        if (preset == MappingPreset.STANDARD_CLOUD_PC && dpad != DpadDirection.NONE) {
            if (dpad.hasUp) mask = mask or (1 shl 12)
            if (dpad.hasDown) mask = mask or (1 shl 13)
            if (dpad.hasLeft) mask = mask or (1 shl 14)
            if (dpad.hasRight) mask = mask or (1 shl 15)
        }
        return mask
    }

    private fun universalBit(button: GamepadButton): Int = when (button) {
        GamepadButton.A -> 0      // BTN_A (0x130)
        GamepadButton.B -> 1      // BTN_B (0x131)
        GamepadButton.X -> 3      // BTN_X (0x133)
        GamepadButton.Y -> 4      // BTN_Y (0x134)
        GamepadButton.LB -> 6     // BTN_TL (0x136)
        GamepadButton.RB -> 7     // BTN_TR (0x137)
        GamepadButton.VIEW -> 10  // BTN_SELECT (0x13a)
        GamepadButton.MENU -> 11  // BTN_START (0x13b)
        GamepadButton.GUIDE -> 12 // BTN_MODE (0x13c)
        GamepadButton.L3 -> 13    // BTN_THUMBL (0x13d)
        GamepadButton.R3 -> 14    // BTN_THUMBR (0x13e)
        GamepadButton.SHARE -> 15 // Button 16
    }

    private fun standardWebBit(button: GamepadButton): Int = when (button) {
        GamepadButton.A -> 0      // W3C buttons[0] (South)
        GamepadButton.B -> 1      // W3C buttons[1] (East)
        GamepadButton.X -> 2      // W3C buttons[2] (West)
        GamepadButton.Y -> 3      // W3C buttons[3] (North)
        GamepadButton.LB -> 4     // W3C buttons[4]
        GamepadButton.RB -> 5     // W3C buttons[5]
        // 6 = LT digital, 7 = RT digital
        GamepadButton.VIEW -> 8   // W3C buttons[8]
        GamepadButton.MENU -> 9   // W3C buttons[9]
        GamepadButton.L3 -> 10    // W3C buttons[10]
        GamepadButton.R3 -> 11    // W3C buttons[11]
        // 12..15 = D-Pad Up/Down/Left/Right
        GamepadButton.GUIDE -> 16 // W3C buttons[16]
        GamepadButton.SHARE -> 17 // W3C buttons[17]
    }

    private fun writeInt16LE(buffer: ByteArray, offset: Int, value: Int) {
        buffer[offset] = (value and 0xFF).toByte()
        buffer[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    fun formatHex(report: ByteArray): String {
        val hexDigits = "0123456789ABCDEF"
        val sb = StringBuilder(report.size * 3)
        for (i in report.indices) {
            if (i > 0) sb.append(' ')
            val b = report[i].toInt() and 0xFF
            sb.append(hexDigits[b ushr 4])
            sb.append(hexDigits[b and 0x0F])
        }
        return sb.toString()
    }
}
