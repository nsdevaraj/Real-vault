package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val ObsidianVoid = Color(0xFF0B0C0F)
val StudioSlate = Color(0xFF14161B)
val ElevatedGraphite = Color(0xFF1C1F26)
val SurfaceHighlight = Color(0xFF242832)
val HairlineBorder = Color(0xFF2A2E38)
val SubtleOutline = Color(0xFF3A404E)

val StudioCrimson = Color(0xFFE53935)
val CrimsonBright = Color(0xFFFF5252)
val SignalRedContainer = Color(0xFF3B1518)
val SignalRedOnContainer = Color(0xFFFFB4AB)

val StudioWhite = Color(0xFFF5F7FA)
val CoolAsh = Color(0xFF9AA1B2)
val MutedSlateText = Color(0xFF6E7687)

val EmeraldVerified = Color(0xFF2ECC71)
val EmeraldContainer = Color(0xFF102C1E)
val AmberStandby = Color(0xFFF5A623)
val AmberContainer = Color(0xFF31240E)
val CoralAlert = Color(0xFFFF5C5C)
val CoralContainer = Color(0xFF3A1619)
val CrimsonAmbientGlow = Color(0x38E53935)

@Immutable
data class VaultExtendedColors(
    val verified: Color = EmeraldVerified,
    val verifiedContainer: Color = EmeraldContainer,
    val standby: Color = AmberStandby,
    val standbyContainer: Color = AmberContainer,
    val alert: Color = CoralAlert,
    val alertContainer: Color = CoralContainer,
    val crimsonGlow: Color = CrimsonAmbientGlow,
    val hairline: Color = HairlineBorder,
    val mutedText: Color = MutedSlateText
)

val LocalVaultColors = staticCompositionLocalOf { VaultExtendedColors() }
