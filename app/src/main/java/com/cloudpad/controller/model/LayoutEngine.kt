package com.cloudpad.controller.model

/**
 * Computes responsive normalized layout placements inside the playable safe deck [0..1]
 * and serializes/deserializes user overrides without reflection for R8 safety.
 */
object LayoutEngine {

    fun defaultPlacements(
        preset: LayoutPreset,
        skin: ControllerSkin,
        compactWidth: Boolean = false,
        compactHeight: Boolean = false
    ): Map<EditableControl, ControlPlacement> {
        val leftStickTop = skin == ControllerSkin.XBOX || skin == ControllerSkin.SWITCH_PRO
        val baseScale = when (preset) {
            LayoutPreset.AUTO_HARDWARE -> if (compactHeight) 0.94f else 1.0f
            LayoutPreset.CLAW_GRIP -> if (compactHeight) 0.92f else 0.96f
            LayoutPreset.COMPACT_REACH -> 0.88f
            LayoutPreset.COMFORT_LARGE -> if (compactHeight) 1.06f else 1.14f
        }

        val bumperLeftX = when {
            preset == LayoutPreset.COMPACT_REACH -> if (compactWidth) 0.145f else 0.19f
            preset == LayoutPreset.CLAW_GRIP -> if (compactWidth) 0.14f else 0.18f
            compactWidth -> 0.132f
            else -> 0.145f
        }
        val bumperRightX = 1f - bumperLeftX

        val edgeInset = when (preset) {
            LayoutPreset.COMPACT_REACH -> 0.09f
            LayoutPreset.COMFORT_LARGE -> 0.02f
            else -> 0.03f
        }
        val innerX = when (preset) {
            LayoutPreset.COMPACT_REACH -> 0.30f
            LayoutPreset.CLAW_GRIP -> 0.25f
            else -> 0.26f
        }
        val upperWingY = when (preset) {
            LayoutPreset.CLAW_GRIP -> 0.18f
            LayoutPreset.COMPACT_REACH -> 0.28f
            else -> 0.23f
        }
        val lowerWingY = when (preset) {
            LayoutPreset.CLAW_GRIP -> 0.94f
            LayoutPreset.COMPACT_REACH -> 0.88f
            else -> 0.94f
        }
        val faceY = when (preset) {
            LayoutPreset.CLAW_GRIP -> 0.15f
            LayoutPreset.COMPACT_REACH -> 0.28f
            else -> 0.23f
        }

        val leftTopControl = if (leftStickTop) EditableControl.LEFT_STICK else EditableControl.DPAD
        val leftBottomControl = if (leftStickTop) EditableControl.DPAD else EditableControl.LEFT_STICK
        val utilityY = if (skin == ControllerSkin.DUALSENSE) 0.44f else 0.48f

        return mapOf(
            EditableControl.LT to ControlPlacement(0.0f, 0.0f, baseScale).clamped(),
            EditableControl.LB to ControlPlacement(bumperLeftX, 0.0f, baseScale).clamped(),
            EditableControl.RB to ControlPlacement(bumperRightX, 0.0f, baseScale).clamped(),
            EditableControl.RT to ControlPlacement(1.0f, 0.0f, baseScale).clamped(),
            leftTopControl to ControlPlacement(edgeInset, upperWingY, baseScale).clamped(),
            leftBottomControl to ControlPlacement(innerX, lowerWingY, baseScale).clamped(),
            EditableControl.L3 to ControlPlacement(0.01f, 0.98f, baseScale.coerceAtMost(1.05f)).clamped(),
            EditableControl.CENTER_UTILITY to ControlPlacement(0.50f, utilityY, baseScale.coerceAtMost(1.05f)).clamped(),
            EditableControl.FACE_CLUSTER to ControlPlacement(1f - edgeInset, faceY, baseScale).clamped(),
            EditableControl.RIGHT_STICK to ControlPlacement(1f - innerX, lowerWingY, baseScale).clamped(),
            EditableControl.R3 to ControlPlacement(0.99f, 0.98f, baseScale.coerceAtMost(1.05f)).clamped()
        )
    }

    fun encodePlacements(placements: Map<EditableControl, ControlPlacement>): String {
        if (placements.isEmpty()) return ""
        return placements.entries
            .sortedBy { it.key.ordinal }
            .joinToString(";") { (ctrl, p) ->
                val c = p.clamped()
                "${ctrl.name}:${"%.4f".format(java.util.Locale.US, c.xFrac)},${"%.4f".format(java.util.Locale.US, c.yFrac)},${"%.3f".format(java.util.Locale.US, c.scale)}"
            }
    }

    fun decodePlacements(raw: String?): Map<EditableControl, ControlPlacement> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<EditableControl, ControlPlacement>()
        for (entry in raw.split(";")) {
            val parts = entry.split(":")
            if (parts.size != 2) continue
            val control = runCatching { EditableControl.valueOf(parts[0]) }.getOrNull() ?: continue
            val coords = parts[1].split(",")
            if (coords.size != 3) continue
            val x = coords[0].toFloatOrNull() ?: continue
            val y = coords[1].toFloatOrNull() ?: continue
            val s = coords[2].toFloatOrNull() ?: continue
            result[control] = ControlPlacement(x, y, s).clamped()
        }
        return result
    }
}
