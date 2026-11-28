package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark Liquid Glass Design Language — Deep Navy Base & Polished Dark Glass Slabs
val LiquidNavyDeep = Color(0xFF050B1F)
val LiquidNavyMid = Color(0xFF08102A)
val LiquidNavyElevated = Color(0xFF0B1636)

// Semi-transparent Dark Blue Glass Slabs (calm inside, no bright fills)
val LiquidGlassFill = Color(0x800F1946)          // rgba(15, 25, 70, 0.50)
val LiquidGlassFillDense = Color(0xB8121F54)     // Denser glass for Primary Buttons & Modals
val LiquidGlassFillClear = Color(0x420F1946)     // Lighter glass for Secondary Buttons & Chips
val LiquidGlassFillHeavy = Color(0xE00A1332)     // Thick heavy glass for Bottom Sheets & Nav Pill
val LiquidGlassRecessed = Color(0xCC050A1C)      // Recessed darker interior for Text Inputs
val LiquidGlassTopBarTint = Color(0x52070F29)    // Nearly transparent top bar glass

// Consistent Top-Left -> Bottom-Right Rim Gradient Stops
val LiquidRimCyan = Color(0xFF5CCBFF)
val LiquidRimBlue = Color(0xFF4D7CFF)
val LiquidRimViolet = Color(0xFF8B6CF5)

// Soft Specular Reflection & Inner Highlight Tokens (Top-Left Light Source Only)
val LiquidTopHighlight = Color(0x38EAF2FF)
val LiquidSheenTopLeft = Color(0x1EEAF2FF)
val LiquidBottomRightTint = Color(0x248B6CF5)
val LiquidShadowDeep = Color(0x99020512)
val LiquidInnerShadowTop = Color(0xB3020512)

// Semantic Aliases preserving compatibility across the IDE while adopting Dark Liquid Glass
val IdeBackground = LiquidNavyDeep
val IdeSurface = Color(0xFF0B1430)
val IdeSurfaceElevated = Color(0xFF101D45)
val IdeSurfaceBright = Color(0xFF17285C)
val IdeOutline = Color(0x4D5CCBFF)
val IdeOutlineSubtle = Color(0x289FB2D9)

// Primary Engineering Accents harmonized with Liquid Glass Gradient
val PhpIndigo = LiquidRimBlue
val PhpIndigoDark = Color(0xFF355CE0)
val PhpIndigoContainer = Color(0xFF132257)
val PhpOnIndigoContainer = Color(0xFFEAF2FF)

val ServerCyan = LiquidRimCyan
val ServerCyanContainer = Color(0xFF0D2A45)
val ServerEmerald = Color(0xFF2EE6A6)
val ServerEmeraldContainer = Color(0xFF093229)

// WCAG AA High-Contrast Typography on Deep Navy Glass
val IdeTextPrimary = Color(0xFFEAF2FF)
val IdeTextSecondary = Color(0xFF9FB2D9)
val IdeTextMuted = Color(0xFF6E84B3)

val LogError = Color(0xFFFF6B7A)
val LogErrorContainer = Color(0xFF3A1323)
val LogWarning = Color(0xFFFBBF24)
val LogWarningContainer = Color(0xFF382710)
val LogSuccess = ServerEmerald

// Syntax Highlighting Base Tokens
val SyntaxKeyword = Color(0xFF66B2FF)
val SyntaxVariable = Color(0xFF9CDCFE)
val SyntaxSuperglobal = Color(0xFF5CCBFF)
val SyntaxString = Color(0xFFF0A68B)
val SyntaxNumber = Color(0xFFB5E8B0)
val SyntaxComment = Color(0xFF6F8B78)
val SyntaxTag = Color(0xFF5CCBFF)
val SyntaxAttribute = Color(0xFFB0C8FF)
val SyntaxFunction = Color(0xFFE5DF9E)
val SyntaxClass = Color(0xFF5EEAD4)
val SyntaxConstant = Color(0xFF8B6CF5)
val SyntaxOperator = Color(0xFFEAF2FF)

// Bracket Pair Colorization Depths
val BracketDepth0 = Color(0xFFFFD866)
val BracketDepth1 = Color(0xFFD580FF)
val BracketDepth2 = Color(0xFF5CCBFF)
val BracketMatchHighlight = Color(0x554D7CFF)

// CodeEditorView Surface Highlights
val EditorActiveLine = Color(0x381B2C66)
val EditorErrorLine = Color(0x33FF6B7A)
val EditorWarningLine = Color(0x28FBBF24)
val EditorSearchMatch = Color(0x44FBBF24)
val EditorActiveSearchMatch = Color(0x884D7CFF)
