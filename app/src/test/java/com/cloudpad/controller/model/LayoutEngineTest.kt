package com.cloudpad.controller.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutEngineTest {

    @Test
    fun allPresetsAndSkinsProvideValidClampedPlacementsForEveryControl() {
        for (preset in LayoutPreset.entries) {
            for (skin in ControllerSkin.entries) {
                for (compactW in listOf(false, true)) {
                    for (compactH in listOf(false, true)) {
                        val map = LayoutEngine.defaultPlacements(
                            preset = preset,
                            skin = skin,
                            compactWidth = compactW,
                            compactHeight = compactH
                        )
                        assertEquals(
                            "Missing controls for $preset / $skin",
                            EditableControl.entries.toSet(),
                            map.keys
                        )
                        map.values.forEach { p ->
                            assertTrue(p.xFrac in 0f..1f)
                            assertTrue(p.yFrac in 0f..1f)
                            assertTrue(p.scale in 0.75f..1.35f)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun xboxAndSwitchPlaceLeftStickUpperWhileDualSenseAndArcadePlaceDpadUpper() {
        val xbox = LayoutEngine.defaultPlacements(LayoutPreset.AUTO_HARDWARE, ControllerSkin.XBOX)
        assertTrue(xbox.getValue(EditableControl.LEFT_STICK).yFrac < xbox.getValue(EditableControl.DPAD).yFrac)

        val switchPro = LayoutEngine.defaultPlacements(LayoutPreset.AUTO_HARDWARE, ControllerSkin.SWITCH_PRO)
        assertTrue(switchPro.getValue(EditableControl.LEFT_STICK).yFrac < switchPro.getValue(EditableControl.DPAD).yFrac)

        val dualSense = LayoutEngine.defaultPlacements(LayoutPreset.AUTO_HARDWARE, ControllerSkin.DUALSENSE)
        assertTrue(dualSense.getValue(EditableControl.DPAD).yFrac < dualSense.getValue(EditableControl.LEFT_STICK).yFrac)

        val arcade = LayoutEngine.defaultPlacements(LayoutPreset.AUTO_HARDWARE, ControllerSkin.ARCADE)
        assertTrue(arcade.getValue(EditableControl.DPAD).yFrac < arcade.getValue(EditableControl.LEFT_STICK).yFrac)
    }

    @Test
    fun encodeAndDecodeRoundTripsCustomLayoutAndClampsBounds() {
        val original = mapOf(
            EditableControl.FACE_CLUSTER to ControlPlacement(0.8421f, 0.3150f, 1.25f),
            EditableControl.LEFT_STICK to ControlPlacement(-0.4f, 1.8f, 2.5f)
        )
        val encoded = LayoutEngine.encodePlacements(original)
        val decoded = LayoutEngine.decodePlacements(encoded)

        assertEquals(2, decoded.size)
        val face = decoded.getValue(EditableControl.FACE_CLUSTER)
        assertEquals(0.8421f, face.xFrac, 0.001f)
        assertEquals(0.3150f, face.yFrac, 0.001f)
        assertEquals(1.25f, face.scale, 0.001f)

        val stick = decoded.getValue(EditableControl.LEFT_STICK)
        assertEquals(0f, stick.xFrac, 0.0001f)
        assertEquals(1f, stick.yFrac, 0.0001f)
        assertEquals(1.35f, stick.scale, 0.0001f)

        val noisy = LayoutEngine.decodePlacements("UNKNOWN:0.5,0.5,1.0;BAD;FACE_CLUSTER:0.9,0.2,1.1")
        assertEquals(1, noisy.size)
        assertEquals(0.9f, noisy.getValue(EditableControl.FACE_CLUSTER).xFrac, 0.001f)
    }

    @Test
    fun resolvePlacementPrefersCustomOverrideBeforePresetDefault() {
        val override = ControlPlacement(0.42f, 0.67f, 1.15f)
        val settings = ControllerSettings(
            skin = ControllerSkin.XBOX,
            layoutPreset = LayoutPreset.CLAW_GRIP,
            customLayout = mapOf(EditableControl.FACE_CLUSTER to override)
        )
        val resolvedFace = settings.resolvePlacement(EditableControl.FACE_CLUSTER, compactWidth = true, compactHeight = true)
        assertEquals(override, resolvedFace)

        val resolvedDpad = settings.resolvePlacement(EditableControl.DPAD, compactWidth = false, compactHeight = false)
        val presetDpad = LayoutEngine.defaultPlacements(LayoutPreset.CLAW_GRIP, ControllerSkin.XBOX).getValue(EditableControl.DPAD)
        assertEquals(presetDpad, resolvedDpad)
    }
}
