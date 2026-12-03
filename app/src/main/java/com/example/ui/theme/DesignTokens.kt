package com.example.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Centralized Design Tokens for the Ultra-Lightweight Pure Black OLED Minimalist UI.
 * All containers and cards use flat #000000 backgrounds with 1.dp #1F1F1F borders
 * and zero heavy shadows or blur effects for maximum GPU/battery efficiency on Android.
 */
object DesignTokens {

    object Spacing {
        val xxs = 4.dp
        val xs = 6.dp
        val sm = 8.dp
        val md = 12.dp
        val lg = 16.dp
        val xl = 20.dp
        val xxl = 24.dp
    }

    object Radius {
        val sm = 8.dp
        val md = 12.dp     // Inner / nested cards, inputs, and stat grid tiles (rounded-xl = 12px)
        val lg = 16.dp     // Main outer container / section cards (rounded-2xl = 16px)
        val xl = 20.dp
        val pill = 999.dp  // Full capsule buttons, badges, and segmented pills (rounded-full)
    }

    object Border {
        val hairline = 1.dp
        val active = 1.dp
    }

    object Size {
        val iconXs = 14.dp
        val iconSm = 18.dp
        val iconMd = 20.dp
        val iconLg = 22.dp
        val infoIcon = 18.dp
        val buttonHeight = 44.dp        // Minimum 44dp touch-friendly primary capsule button
        val compactButtonHeight = 38.dp
        val touchTarget = 48.dp
        val maxContentWidth = 600.dp
    }

    object Alpha {
        val pillFill = 0.14f
        val subtleFill = 0.12f
        val subtleBorder = 0.45f
        val hudBackdrop = 0.78f
        val hudBorder = 0.25f
    }
}
