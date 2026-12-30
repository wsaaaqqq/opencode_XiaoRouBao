package ai.opencode.feature.drawer.floating

import ai.opencode.core.ui.OpenCodeIconButton
import ai.opencode.core.ui.OpenCodeIconButtonStyle
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.core.ui.OpenCodeSurfaces
import ai.opencode.core.ui.OpenCodeTextStyles
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.core.ui.openCodeTapTarget
import ai.opencode.feature.drawer.R
import ai.opencode.feature.drawer.style.DrawerTunables
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The drawer's floating ball toggle in the phone's bottom row: the compact pill that replaced All
 * Sessions. Off asks for “Display over other apps” the first time, then shows the ball; on takes it
 * away.
 */
@Composable
internal fun FloatingBallQuickButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val running = FloatingBall.isRunning
    val label = stringResource(R.string.drawer_floating_ball)
    val status = stringResource(if (running) R.string.floating_ball_on else R.string.floating_ball_off)
    val denied = stringResource(R.string.floating_ball_permission_needed)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (FloatingBall.hasPermission(context)) {
            FloatingBall.start(context)
        } else {
            Toast.makeText(context, denied, Toast.LENGTH_SHORT).show()
        }
    }
    val onClick: () -> Unit = {
        when {
            FloatingBall.isRunning -> FloatingBall.stop(context)
            FloatingBall.hasPermission(context) -> FloatingBall.start(context)
            else -> runCatching { launcher.launch(FloatingBall.permissionIntent(context)) }
                .onFailure { Toast.makeText(context, denied, Toast.LENGTH_SHORT).show() }
        }
    }
    DrawerQuickPill(
        label = label,
        status = status,
        active = running,
        onClick = onClick,
        tag = "drawer-floating-ball",
        modifier = modifier,
    )
}

/**
 * The drawer's debug toggle beside Floating Ball: shows the LOG bubble (and starts diagnostics
 * recording) while on.
 */
@Composable
internal fun DebugBubbleQuickButton(on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.drawer_debug_bubble)
    val status = stringResource(if (on) R.string.floating_ball_on else R.string.floating_ball_off)
    DrawerQuickPill(
        label = label,
        status = status,
        active = on,
        onClick = onToggle,
        tag = "drawer-debug-bubble",
        modifier = modifier,
    )
}

/** A compact footer pill with no leading glyph, lit while its tool is on. */
@Composable
private fun DrawerQuickPill(
    label: String,
    status: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val colors = OpenCodeTheme.colors
    Surface(
        shape = RoundedCornerShape(OpenCodeRadius.panel),
        color = if (active) MaterialTheme.colorScheme.secondaryContainer else OpenCodeSurfaces.color,
        border = OpenCodeSurfaces.border,
        shadowElevation = OpenCodeSurfaces.raisedShadow,
        contentColor = colors.text,
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .openCodeTapTarget()
            .testTag(tag)
            .clearAndSetSemantics {
                contentDescription = "$label, $status"
                role = Role.Button
                onClick { onClick(); true }
            },
    ) {
        Row(
            Modifier
                .heightIn(min = DrawerTunables.footerHeight)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                label,
                style = OpenCodeTextStyles.subheadline.copy(fontWeight = FontWeight.Medium),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The toggle without its own surface, for the wide drawer's trailing capsule. */
@Composable
internal fun FloatingBallIconButton(size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val label = stringResource(R.string.drawer_floating_ball)
    val denied = stringResource(R.string.floating_ball_permission_needed)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (FloatingBall.hasPermission(context)) {
            FloatingBall.start(context)
        } else {
            Toast.makeText(context, denied, Toast.LENGTH_SHORT).show()
        }
    }
    OpenCodeIconButton(
        symbol = SFSymbol.PipEnter,
        contentDescription = label,
        onClick = {
            when {
                FloatingBall.isRunning -> FloatingBall.stop(context)
                FloatingBall.hasPermission(context) -> FloatingBall.start(context)
                else -> runCatching { launcher.launch(FloatingBall.permissionIntent(context)) }
                    .onFailure { Toast.makeText(context, denied, Toast.LENGTH_SHORT).show() }
            }
        },
        style = OpenCodeIconButtonStyle.Standard,
        size = size,
        modifier = modifier.testTag("drawer-floating-ball"),
    )
}
