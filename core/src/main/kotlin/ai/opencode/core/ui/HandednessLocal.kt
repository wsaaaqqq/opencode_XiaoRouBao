package ai.opencode.core.ui

import ai.opencode.core.sharing.Handedness
import androidx.compose.runtime.staticCompositionLocalOf

/** The active one-handed layout preference, provided at the app root. */
val LocalHandedness = staticCompositionLocalOf { Handedness.Right }
