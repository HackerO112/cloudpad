package com.cloudpad.controller.hid

import com.cloudpad.controller.model.ControllerSettings
import com.cloudpad.controller.model.DpadDirection
import com.cloudpad.controller.model.GamepadButton
import com.cloudpad.controller.model.GamepadInputState
import com.cloudpad.controller.model.MappingPreset
import com.cloudpad.controller.model.StickPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadReportEncoderTest {

    @Test
    fun descriptorHasValidHeaderAndFooter() {
        val desc = GamepadHidDescriptor.DESCRIPTOR
        assertTrue(desc.size > 20)
        assertEquals(0x05.toByte(), desc[0])
        assertEquals(0x01.toByte(), desc[1])
        assertEquals(0x09.toByte(), desc[2])
        assertEquals(0x05.toByte(), desc[3])
        assertEquals(0xC0.toByte(), desc.last())
    }

    @Test
    fun neutralInputProducesAllZero14ByteReport() {
        val report = GamepadReportEncoder.encode(
            input = GamepadInputState(),
            settings = ControllerSettings()
        )
        assertEquals(GamepadHidDescriptor.REPORT_BYTE_SIZE, report.size)
        assertEquals(14, report.size)
        assertTrue(report.all { it == 0.toByte() })
    }

    @Test
    fun deadzoneFiltersDriftAndFullDeflectionReachesExtremes() {
        val insideDrift = GamepadReportEncoder.processStick(
            stick = StickPosition(0.05f, -0.04f),
            deadzone = 0.08f,
            sensitivity = 1.0f
        )
        assertEquals(0 to 0, insideDrift)

        val fullRightDown = GamepadReportEncoder.processStick(
            stick = StickPosition(1.0f, 0.0f),
            deadzone = 0.08f,
            sensitivity = 1.0f
        )
        assertEquals(32767 to 0, fullRightDown)

        val fullLeft = GamepadReportEncoder.processStick(
            stick = StickPosition(-1.0f, 0.0f),
            deadzone = 0.08f,
            sensitivity = 1.0f
        )
        assertEquals(-32767 to 0, fullLeft)
    }

    @Test
    fun stickAxesEncodeLittleEndianInt16() {
        val cardinalReport = GamepadReportEncoder.encode(
            input = GamepadInputState(
                leftStick = StickPosition(1.0f, 0.0f),
                rightStick = StickPosition(0.0f, -1.0f)
            ),
            settings = ControllerSettings(deadzonePercent = 0, sensitivityPercent = 100)
        )
        // Left Stick: +32767 (0xFF, 0x7F), 0
        assertEquals(0xFF.toByte(), cardinalReport[0])
        assertEquals(0x7F.toByte(), cardinalReport[1])
        assertEquals(0x00.toByte(), cardinalReport[2])
        assertEquals(0x00.toByte(), cardinalReport[3])
        // Right Stick: 0, -32767 (0x01, 0x80)
        assertEquals(0x00.toByte(), cardinalReport[4])
        assertEquals(0x00.toByte(), cardinalReport[5])
        assertEquals(0x01.toByte(), cardinalReport[6])
        assertEquals(0x80.toByte(), cardinalReport[7])

        // Diagonal (1f, -1f) normalizes onto the unit circle (cos 45 deg * 32767 = 23170 = 0x5A82)
        val diagReport = GamepadReportEncoder.encode(
            input = GamepadInputState(leftStick = StickPosition(1.0f, -1.0f)),
            settings = ControllerSettings(deadzonePercent = 0, sensitivityPercent = 100)
        )
        val lx = (diagReport[0].toInt() and 0xFF) or (diagReport[1].toInt() shl 8)
        val ly = (diagReport[2].toInt() and 0xFF) or (diagReport[3].toInt() shl 8)
        assertEquals(23170, lx)
        assertEquals(-23170, ly)
    }

    @Test
    fun triggersAndDpadHatEncodeCorrectly() {
        val analogReport = GamepadReportEncoder.encode(
            input = GamepadInputState(
                leftTrigger = 0.5f,
                rightTrigger = 1.0f,
                dpad = DpadDirection.NE
            ),
            settings = ControllerSettings(analogTriggersEnabled = true)
        )
        assertEquals(128, analogReport[8].toInt() and 0xFF)
        assertEquals(255, analogReport[9].toInt() and 0xFF)
        assertEquals(2, analogReport[10].toInt() and 0xFF)

        val digitalReport = GamepadReportEncoder.encode(
            input = GamepadInputState(
                leftTrigger = 0.2f,
                rightTrigger = 0.4f,
                dpad = DpadDirection.SW
            ),
            settings = ControllerSettings(analogTriggersEnabled = false)
        )
        assertEquals(0, digitalReport[8].toInt() and 0xFF)
        assertEquals(255, digitalReport[9].toInt() and 0xFF)
        assertEquals(6, digitalReport[10].toInt() and 0xFF)
    }

    @Test
    fun universalAndStandardCloudButtonMasksMatchExpectedBits() {
        val testButtons = setOf(
            GamepadButton.A,
            GamepadButton.X,
            GamepadButton.LB,
            GamepadButton.VIEW,
            GamepadButton.MENU,
            GamepadButton.GUIDE,
            GamepadButton.SHARE
        )
        val universalMask = GamepadReportEncoder.encodeButtonMask(
            buttons = testButtons,
            preset = MappingPreset.UNIVERSAL
        )
        // Universal (Generic.kl / Linux evdev):
        // A=0, X=3, LB=6, VIEW=10, MENU=11, GUIDE=12, SHARE=15
        assertEquals(
            (1 shl 0) or (1 shl 3) or (1 shl 6) or (1 shl 10) or (1 shl 11) or (1 shl 12) or (1 shl 15),
            universalMask
        )

        val standardCloudMask = GamepadReportEncoder.encodeButtonMask(
            buttons = testButtons,
            preset = MappingPreset.STANDARD_CLOUD_PC,
            ltDigitalActive = true,
            dpad = DpadDirection.NE
        )
        // W3C Standard 0..17:
        // A=0, X=2, LB=4, LT=6, VIEW=8, MENU=9, D-Up=12, D-Right=15, GUIDE=16, SHARE=17
        assertEquals(
            (1 shl 0) or (1 shl 2) or (1 shl 4) or (1 shl 6) or
                (1 shl 8) or (1 shl 9) or (1 shl 12) or (1 shl 15) or
                (1 shl 16) or (1 shl 17),
            standardCloudMask
        )
    }

    @Test
    fun switchMatchLabelsSwapsFaceButtonsOnlyWhenEnabledOnSwitchSkin() {
        val input = GamepadInputState(pressedButtons = setOf(GamepadButton.A, GamepadButton.Y))

        val positionalReport = GamepadReportEncoder.encode(
            input = input,
            settings = ControllerSettings(
                skin = com.cloudpad.controller.model.ControllerSkin.SWITCH_PRO,
                mappingPreset = MappingPreset.STANDARD_CLOUD_PC,
                nintendoMatchLabels = false
            )
        )
        // Positional: bottom=A (bit 0), top=Y (bit 3)
        assertEquals((1 shl 0) or (1 shl 3), positionalReport[11].toInt() and 0xFF)

        val labelMatchedReport = GamepadReportEncoder.encode(
            input = input,
            settings = ControllerSettings(
                skin = com.cloudpad.controller.model.ControllerSkin.SWITCH_PRO,
                mappingPreset = MappingPreset.STANDARD_CLOUD_PC,
                nintendoMatchLabels = true
            )
        )
        // Printed labels on Switch: bottom="B" (bit 1), top="X" (bit 2)
        assertEquals((1 shl 1) or (1 shl 2), labelMatchedReport[11].toInt() and 0xFF)
    }

    @Test
    fun formatHexOutputs14SpacedBytes() {
        val neutral = GamepadReportEncoder.neutralReport()
        val hex = GamepadReportEncoder.formatHex(neutral)
        assertEquals("00 00 00 00 00 00 00 00 00 00 00 00 00 00", hex)
    }
}
