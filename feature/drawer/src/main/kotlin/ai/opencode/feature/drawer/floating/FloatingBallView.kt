package ai.opencode.feature.drawer.floating

import ai.opencode.core.ui.OpenCodeIcon
import ai.opencode.core.ui.OpenCodeIconButton
import ai.opencode.core.ui.OpenCodeIconButtonStyle
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.core.ui.OpenCodeSurfaces
import ai.opencode.core.ui.OpenCodeTextStyles
import ai.opencode.core.ui.OpenCodeTextField
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.feature.drawer.HomeFeature
import ai.opencode.feature.drawer.R
import ai.opencode.feature.session.BindingAction
import ai.opencode.feature.session.SessionFeature
import ai.opencode.feature.session.isRunning
import ai.opencode.server.model.OpenCodeTranscriptItem
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Sizes shared by the Compose content and the overlay window it lives in. */
internal object FloatingBallMetrics {
    val ballSize = 56.dp
    val panelWidth = 320.dp
    val panelMargin = 8.dp
}

/** What the floating panel shows of the app's open session. */
internal data class FloatingPanelModel(
    val title: String,
    val hasSession: Boolean,
    val latestReply: String,
    val isRunning: Boolean,
    val draft: String,
)

internal fun floatingPanelModel(home: HomeFeature.State?): FloatingPanelModel {
    val detail = home?.sessionDetail
    val session = detail?.session
    val items = detail?.items?.takeIf { it.isNotEmpty() }
        ?: session?.let { home?.transcriptCache?.get(it.id) }.orEmpty()
    val reply = items.lastOrNull { it is OpenCodeTranscriptItem.AssistantMarkdown && it.text.isNotBlank() }
        ?.let { (it as OpenCodeTranscriptItem.AssistantMarkdown).text.trim() }
        .orEmpty()
    val running = detail?.isRunning == true || (session != null && session.id in (home?.activeSessionIDs ?: emptySet()))
    return FloatingPanelModel(
        title = session?.title ?: "小肉包",
        hasSession = detail != null,
        latestReply = if (reply.length > 600) "…" + reply.takeLast(600) else reply,
        isRunning = running,
        draft = detail?.draft.orEmpty(),
    )
}

/** The collapsed ball: a round button; the service moves it and opens the panel on tap. */
@Composable
internal fun FloatingBallContent() {
    val colors = OpenCodeTheme.colors
    val description = stringResource(R.string.floating_ball_title)
    Surface(
        shape = CircleShape,
        color = colors.sendButtonBackground,
        contentColor = colors.sendButtonForeground,
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(FloatingBallMetrics.ballSize)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                testTag = "floating-ball"
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            OpenCodeIcon(SFSymbol.BubbleLeftFill, contentDescription = null, size = 26.dp)
        }
    }
}

/** The expanded quick panel: the latest reply and a box to send the next message from. */
@Composable
internal fun FloatingPanelContent(
    model: FloatingPanelModel,
    onSend: (String) -> Unit,
    onOpenApp: () -> Unit,
    onCollapse: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    var text by remember { mutableStateOf(model.draft) }
    val canSend = model.hasSession && text.isNotBlank()
    Surface(
        shape = RoundedCornerShape(OpenCodeRadius.sheet),
        color = OpenCodeSurfaces.color,
        contentColor = colors.text,
        border = OpenCodeSurfaces.border,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("floating-panel"),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    model.title,
                    style = OpenCodeTextStyles.headline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("floating-panel-title"),
                )
                if (model.isRunning) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = colors.secondaryText)
                OpenCodeIconButton(
                    symbol = SFSymbol.KeyboardChevronCompactDown,
                    contentDescription = stringResource(R.string.floating_ball_collapse_description),
                    onClick = onCollapse,
                    style = OpenCodeIconButtonStyle.Standard,
                    size = 40.dp,
                    iconSize = 22.dp,
                    modifier = Modifier.testTag("floating-panel-collapse"),
                )
                OpenCodeIconButton(
                    symbol = SFSymbol.Xmark,
                    contentDescription = stringResource(R.string.floating_ball_close_description),
                    onClick = onClose,
                    style = OpenCodeIconButtonStyle.Standard,
                    size = 40.dp,
                    iconSize = 18.dp,
                    modifier = Modifier.testTag("floating-panel-close"),
                )
            }
            val replyText = when {
                !model.hasSession -> stringResource(R.string.floating_ball_no_session)
                model.latestReply.isNotEmpty() -> model.latestReply
                model.isRunning -> stringResource(R.string.floating_ball_working)
                else -> stringResource(R.string.floating_ball_no_reply)
            }
            Box(
                Modifier
                    .padding(end = 6.dp)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp, max = 140.dp)
                    .background(colors.groupedCard, RoundedCornerShape(OpenCodeRadius.card))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    replyText,
                    style = OpenCodeTextStyles.subheadline,
                    color = if (model.latestReply.isNotEmpty() && model.hasSession) colors.text else colors.secondaryText,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("floating-panel-reply"),
                )
            }
            Row(
                Modifier.padding(end = 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                OpenCodeTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("floating-panel-input"),
                    placeholder = stringResource(R.string.floating_ball_placeholder),
                    enabled = model.hasSession,
                    maxLines = 3,
                    textStyle = OpenCodeTextStyles.callout,
                )
                Spacer(Modifier.size(4.dp))
                OpenCodeIconButton(
                    symbol = SFSymbol.ArrowUpCircleFill,
                    contentDescription = stringResource(R.string.floating_ball_send_description),
                    onClick = {
                        val message = text.trim()
                        if (message.isNotEmpty() && model.hasSession) {
                            onSend(message)
                            text = ""
                        }
                    },
                    style = OpenCodeIconButtonStyle.Circle,
                    size = 44.dp,
                    iconSize = 26.dp,
                    tint = if (canSend) colors.sendButtonBackground else null,
                    enabled = canSend,
                    modifier = Modifier.testTag("floating-panel-send"),
                )
            }
            Row(
                Modifier.padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onOpenApp,
                    modifier = Modifier.testTag("floating-panel-open"),
                ) {
                    Text(stringResource(R.string.floating_ball_open_app), style = OpenCodeTextStyles.subheadline)
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Sends [message] through the open session's composer: the draft, then Send. */
internal fun floatingSend(host: FloatingBallHost, message: String) {
    val detail = { action: SessionFeature.Action -> HomeFeature.Action.detail(action) }
    host.send(detail(SessionFeature.Action.Binding(BindingAction.Draft(message))))
    host.send(detail(SessionFeature.Action.SendTapped))
}
