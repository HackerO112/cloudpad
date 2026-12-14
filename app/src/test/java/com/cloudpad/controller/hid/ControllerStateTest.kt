package com.cloudpad.controller.hid

import com.cloudpad.controller.model.BondedHost
import com.cloudpad.controller.model.ControllerSettings
import com.cloudpad.controller.model.ControllerSkin
import com.cloudpad.controller.model.DpadDirection
import com.cloudpad.controller.model.ErrorRecoveryAction
import com.cloudpad.controller.model.GamepadButton
import com.cloudpad.controller.model.GamepadInputState
import com.cloudpad.controller.model.HidStatus
import com.cloudpad.controller.model.HostDeviceKind
import com.cloudpad.controller.model.MappingPreset
import com.cloudpad.controller.model.TargetPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerStateTest {

    @Test
    fun dpadDiagonalDirectionsExposeCorrectCardinalFlags() {
        assertFalse(DpadDirection.NONE.hasUp)
        assertFalse(DpadDirection.NONE.hasDown)
        assertFalse(DpadDirection.NONE.hasLeft)
        assertFalse(DpadDirection.NONE.hasRight)

        assertTrue(DpadDirection.NE.hasUp)
        assertTrue(DpadDirection.NE.hasRight)
        assertFalse(DpadDirection.NE.hasDown)
        assertFalse(DpadDirection.NE.hasLeft)

        assertTrue(DpadDirection.SW.hasDown)
        assertTrue(DpadDirection.SW.hasLeft)
        assertFalse(DpadDirection.SW.hasUp)
        assertFalse(DpadDirection.SW.hasRight)
    }

    @Test
    fun digitalTriggerFallbackSetsButtonBitsWhenEnabled() {
        val universalReport = GamepadReportEncoder.encode(
            input = GamepadInputState(
                leftTrigger = 0.8f,
                rightTrigger = 0.2f
            ),
            settings = ControllerSettings(
                mappingPreset = MappingPreset.UNIVERSAL,
                digitalTriggerFallback = true
            )
        )
        val universalMask = (universalReport[11].toInt() and 0xFF) or
            ((universalReport[12].toInt() and 0xFF) shl 8) or
            ((universalReport[13].toInt() and 0xFF) shl 16)
        assertEquals(1 shl 8, universalMask)

        val standardCloudReport = GamepadReportEncoder.encode(
            input = GamepadInputState(
                leftTrigger = 0.6f,
                rightTrigger = 0.9f,
                pressedButtons = setOf(GamepadButton.GUIDE, GamepadButton.SHARE)
            ),
            settings = ControllerSettings(
                mappingPreset = MappingPreset.STANDARD_CLOUD_PC,
                digitalTriggerFallback = false
            )
        )
        val standardCloudMask = (standardCloudReport[11].toInt() and 0xFF) or
            ((standardCloudReport[12].toInt() and 0xFF) shl 8) or
            ((standardCloudReport[13].toInt() and 0xFF) shl 16)
        // In STANDARD_CLOUD_PC: LT=bit 6, RT=bit 7, GUIDE=bit 16, SHARE=bit 17
        assertEquals((1 shl 6) or (1 shl 7) or (1 shl 16) or (1 shl 17), standardCloudMask)
    }

    @Test
    fun allSkinsAndTargetPlatformsMapExpectedPresets() {
        assertEquals(4, ControllerSkin.entries.size)
        assertEquals(5, TargetPlatform.entries.size)
        assertEquals(MappingPreset.STANDARD_CLOUD_PC, TargetPlatform.WINDOWS_PC.recommendedPreset)
        assertEquals(MappingPreset.STANDARD_CLOUD_PC, TargetPlatform.LINUX_CLOUD.recommendedPreset)
        assertEquals(MappingPreset.UNIVERSAL, TargetPlatform.LINUX_STEAM.recommendedPreset)
        assertEquals(MappingPreset.UNIVERSAL, TargetPlatform.ANDROID_TV.recommendedPreset)
        assertEquals(MappingPreset.STANDARD_CLOUD_PC, TargetPlatform.APPLE_MAC.recommendedPreset)
    }

    @Test
    fun errorRecoverySupportsSecondaryActionAndHostBondFlag() {
        val unbonded = BondedHost(
            address = "AA:BB:CC:DD:EE:FF",
            name = "Gaming PC",
            kind = HostDeviceKind.COMPUTER,
            isConnected = false,
            isBonded = false
        )
        assertFalse(unbonded.isBonded)
        val err = HidStatus.Error(
            title = "Connection Rejected",
            message = "Forget on both devices",
            recoveryAction = ErrorRecoveryAction.MAKE_DISCOVERABLE,
            secondaryAction = ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS
        )
        assertEquals(ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS, err.secondaryAction)
    }
}
