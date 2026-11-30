package com.example.toastytraveltools.view.theme

import androidx.compose.ui.graphics.Color

// Palette from the Toasty mockups in Figma (see design-tokens.md).

// Light
val Forest = Color(0xFF254D3D)
val DeepForest = Color(0xFF17392D)
val Sage = Color(0xFFE8EEE3)
val Clay = Color(0xFFA66334)
val Sand = Color(0xFFF6E9D9)
val Cream = Color(0xFFF7F5ED)
val Paper = Color(0xFFFFFEF9)
val Ink = Color(0xFF25372E)
val Moss = Color(0xFF69756C)
val Hairline = Color(0xFFDCE1D7)
val Brick = Color(0xFFA14036)
val BrickContainer = Color(0xFFF6E0DC)

// Dark (derived; Figma has no dark mode)
val ForestLight = Color(0xFFA9CDB8)
val ForestOn = Color(0xFF0F2A20)
val DeepForestLight = Color(0xFFC4DCCB)
val SageDark = Color(0xFF2C3832)
val ClayLight = Color(0xFFE3A57A)
val ClayOn = Color(0xFF3E1F08)
val SandDark = Color(0xFF5A3418)
val NightBackground = Color(0xFF121A16)
val NightContainerLowest = Color(0xFF0D1410)
val NightContainerLow = Color(0xFF18211C)
val NightContainer = Color(0xFF1C2620)
val NightContainerHigh = Color(0xFF232E28)
val NightContainerHighest = Color(0xFF2A3630)
val NightInk = Color(0xFFE6E9E1)
val NightMoss = Color(0xFFA8B2AA)
val NightHairline = Color(0xFF3A4740)
val BrickLight = Color(0xFFF2B4A9)
val BrickOn = Color(0xFF5A1810)
val BrickContainerDark = Color(0xFF7A2E26)
val BrickOnContainerDark = Color(0xFFFADAD4)

// Colour-blind palettes (accessibility mode). Based on Okabe-Ito hues.
// WCAG contrast ratios are noted next to each pair; all meet AA (4.5:1).

// Red-green safe (protanopia / deuteranopia): blue primary, orange error.
val CbBlue = Color(0xFF1F4E8C)            // white on it 8.3:1, on Cream 7.6:1
val CbBlueContainer = Color(0xFFDCE7F5)   // CbBlue on it 6.7:1
val CbNavy = Color(0xFF163A66)            // white on it 11.5:1
val CbOrange = Color(0xFFA84300)          // white on it 6.1:1, on Cream 5.6:1
val CbOrangeContainer = Color(0xFFFBE3D2) // CbOrangeDeep on it 6.5:1
val CbOrangeDeep = Color(0xFF8A3600)
val CbBlueLight = Color(0xFFA9C7EE)       // CbBlueOn on it 8.9:1, on NightBackground 10.2:1
val CbBlueOn = Color(0xFF0B2545)
val CbNavyLight = Color(0xFFC6D9F2)       // CbBlueOn on it 10.7:1
val CbNavyContainerDark = Color(0xFF22364F) // CbNavyLight on it 8.6:1
val CbOrangeLight = Color(0xFFFFB27A)     // CbOrangeOn on it 8.0:1, on NightBackground 10.0:1
val CbOrangeOn = Color(0xFF4A1F00)
val CbOrangeOnContainerDark = Color(0xFFFFE3CF) // on CbOrangeDeep 6.6:1

// Slate secondary, used by both modes: clay reads like the error colour under either deficiency.
val CbSlate = Color(0xFF46525E)           // white on it 8.0:1, on Cream 7.3:1
val CbSlateContainer = Color(0xFFE4E8ED)  // CbSlate on it 6.5:1
val CbSlateLight = Color(0xFFB9C3CE)      // CbSlateOn on it 8.6:1, on NightBackground 9.9:1
val CbSlateOn = Color(0xFF1E262E)
val CbSlateContainerDark = Color(0xFF3A444E) // CbSlateOnContainerDark on it 7.9:1
val CbSlateOnContainerDark = Color(0xFFE0E6EC)
