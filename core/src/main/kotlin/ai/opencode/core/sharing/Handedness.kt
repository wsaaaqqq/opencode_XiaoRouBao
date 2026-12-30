package ai.opencode.core.sharing

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Settings › Appearance › One-handed mode. Defaults to the existing right-handed layout. */
@Serializable
enum class Handedness {
    @SerialName("right") Right,
    @SerialName("left") Left,
}
