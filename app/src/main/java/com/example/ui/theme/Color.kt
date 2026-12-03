package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Ultra-Lightweight Pure Black OLED Minimalist Palette
val ObsidianVoid = Color(0xFF000000)          // Canvas & Primary Background (#000000)
val ObsidianBg = Color(0xFF000000)            // Flat Card & Surface Background (#000000)
val ObsidianInputBg = Color(0xFF0A0A0A)       // Input field subtle surface (#0A0A0A)
val ObsidianSurface = Color(0xFF000000)       // All card surfaces stay pure black (#000000)
val ObsidianSurfaceElevated = Color(0xFF262626) // Active neutral toggle/pill background (#262626)
val ObsidianSecondaryButton = Color(0xFF1C1C1E) // Secondary button background (#1C1C1E)
val ObsidianOutline = Color(0xFF1F1F1F)       // Primary & nested card 1dp border (#1F1F1F)
val ObsidianOutlineStrong = Color(0xFF262626) // Input/hover/emphasis border (#262626)
val ObsidianOutlineSubtle = Color(0xFF1A1A1A) // Hairline divider (#1A1A1A)

// Emerald Green Primary Accent (#34D399 / #22C55E)
val EmeraldHighlight = Color(0xFF34D399)      // Active text, icon, badge text, ratio text (#34D399)
val SignalEmerald = Color(0xFF22C55E)         // Focus border & primary emerald (#22C55E)
val SignalEmeraldContainer = Color(0xFF0B2616) // Soft emerald badge fill rgba(34, 197, 94, 0.14)
val EmeraldBorder = Color(0xFF1E5631)         // Primary action pill border (#1E5631)
val EmeraldPressedFill = Color(0x1F22C55E)    // Pressed/subtle emerald tint rgba(34, 197, 94, 0.12)

// Semantic Aliases mapped to the unified Emerald / Neutral / Coral OLED system
val SafetyAmber = Color(0xFF34D399)
val SafetyAmberContainer = Color(0xFF0B2616)
val SafetyAmberLight = Color(0xFF34D399)

val ElectricSky = Color(0xFF34D399)
val ElectricSkyContainer = Color(0xFF0B2616)

// Warning / Delete Accent (Flat OLED Danger Style)
val AlertCoral = Color(0xFFF87171)            // Danger text/icon (#F87171)
val AlertCoralContainer = Color(0x24EF4444)   // Danger soft background rgba(239, 68, 68, 0.14)
val AlertCoralBorder = Color(0xFF451A1A)      // Danger hairline border (#451A1A)

// Typography Neutrals
val PureWhite = Color(0xFFFFFFFF)             // Primary text, titles, active labels (#FFFFFF)
val SoftSlate = Color(0xFF8E8E93)             // Secondary text, email, inactive option, info icon (#8E8E93)
val MutedGray = Color(0xFF9CA3AF)             // Secondary body copy (#9CA3AF)
val DimSlate = Color(0xFF6B7280)              // Input placeholder & disabled text (#6B7280)

// Category Accent Colors (Unified high-contrast OLED tones)
val CategoryBeforeColor = Color(0xFF34D399)
val CategoryWorkColor = Color(0xFF34D399)
val CategoryAfterColor = Color(0xFF22C55E)
val CategoryBaColor = Color(0xFF34D399)
val CategoryGeneralColor = Color(0xFF8E8E93)
