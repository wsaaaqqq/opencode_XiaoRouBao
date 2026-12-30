package ai.opencode.feature.drawer.list

import ai.opencode.core.R as CoreR
import ai.opencode.core.motion.MotionRole
import ai.opencode.core.motion.MotionPhase
import ai.opencode.core.ui.AccessibilityFocusRequest
import ai.opencode.core.ui.OpenCodeIcon
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.core.ui.OpenCodeSurfaces
import ai.opencode.core.ui.OpenCodeTextStyles
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.core.ui.accessibilityFocusRequest
import ai.opencode.feature.drawer.HomeFeature.State.Indicator
import ai.opencode.feature.drawer.R
import ai.opencode.feature.drawer.style.DrawerMetrics
import ai.opencode.feature.drawer.style.DrawerRowEmphasis
import ai.opencode.feature.drawer.style.DrawerSelectionStyle
import ai.opencode.feature.drawer.style.DrawerTone
import ai.opencode.feature.drawer.style.DrawerTunables
import ai.opencode.server.model.ProjectMark
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/*
 * A drawer session card: the date and project name on the first line, the session name on the
 * second. Cards sit apart with rounded corners and a hairline ring. A left swipe toggles the card
 * between its normal content and a compact action row (pin/rename/delete); only one row is swiped at
 * a time. The touch surface ([drawerRowInteraction]: tap, hold to select, lift to pin or reorder,
 * swipe to toggle actions) stays put over the card.
 *
 * Per-frame values (the pin drag's translation) are read in layer blocks only, so a drag never
 * recomposes a row. A row recomposes only when its [DrawerListRow] or swipe state changes.
 */

/** What a session row does, as closures: the row never holds a store. */
class DrawerListRowActions(
    val select: () -> Unit,
    val pressed: () -> Unit,
    /** The hold: the row joins or leaves the selection ([DrawerSelection]). */
    val held: () -> Unit,
    /** The list is scrolling or flinging: a finger on it isn't a press. */
    val isListMoving: () -> Boolean,
    /** A left swipe toggles the action row. */
    val swiped: () -> Unit,
    /** The held finger moved: start the pin drag at this list `y` (dp). */
    val beginDrag: (fingerY: Float) -> Unit,
    val moveDrag: (fingerY: Float, uptimeMillis: Long) -> Unit,
    /** The finger lifted at this list point (dp); [cancelled] when its stream was taken away. */
    val endDrag: (fingerX: Float, fingerY: Float, cancelled: Boolean) -> Unit,
    /** The row left the list mid-drag. */
    val dismantled: () -> Unit,
    val lifted: (String?) -> Unit,
    val togglePin: () -> Unit,
    val toggleRead: () -> Unit,
    /** The row's swipe action: opens the rename prompt. */
    val rename: () -> Unit,
    val toggleMute: () -> Unit,
    val toggleHidden: () -> Unit,
    val delete: () -> Unit,
    val movePinUp: () -> Unit,
    val movePinDown: () -> Unit,
    /** Session List Options: the row leaves Open. */
    val close: () -> Unit,
)

object DrawerListSessionCell {
    /** The status slot (ring or dot). */
    val indicatorSize: Dp = 18.dp

    /** Gap between cards, split above and below each card. */
    val cardGap: Dp = 6.dp

    /** Session List Options: where a project's rail starts, from the list's edge, and its width. */
    val railStart: Dp = 27.dp
    val railWidth: Dp = 2.dp

    /** Session List Options: from the list's edge to a row under a project. */
    val groupedRowEdge: Dp = 35.dp
}

@Composable
fun DrawerListSessionCell(
    row: DrawerListRow,
    actions: DrawerListRowActions,
    swiped: Boolean,
    pinDrag: DrawerPinDrag,
    listCoordinates: () -> LayoutCoordinates?,
    modifier: Modifier = Modifier,
    returnFocus: AccessibilityFocusRequest? = null,
) {
    val colors = OpenCodeTheme.colors
    val density = LocalDensity.current
    val hold = remember(row.session.id) { DrawerRowHoldState() }
    val currentActions by rememberUpdatedState(actions)
    val key = remember(row.session.id) { DrawerPinDrag.ItemKey.Row(row.session.id) }
    val rowCoordinates = remember(row.session.id) { arrayOfNulls<LayoutCoordinates>(1) }
    val selectedText = stringResource(R.string.drawer_row_selected)
    val notSelectedText = stringResource(R.string.drawer_row_not_selected)
    val selectLabel = stringResource(R.string.drawer_row_select_action)
    val pinLabel = if (row.isPinnedSection) stringResource(R.string.drawer_unpin) else stringResource(R.string.drawer_pin)
    val readLabel = if (row.unread) stringResource(R.string.drawer_mark_as_read) else stringResource(R.string.drawer_mark_as_unread)
    val renameLabel = stringResource(R.string.drawer_rename_session)
    val muteLabel = if (row.muted) stringResource(R.string.drawer_unmute) else stringResource(R.string.drawer_mute)
    val hideLabel = if (row.hidden) stringResource(R.string.drawer_unhide) else stringResource(R.string.drawer_hide)
    val deleteLabel = stringResource(CoreR.string.common_delete)
    val moveUpLabel = stringResource(R.string.drawer_move_up)
    val moveDownLabel = stringResource(R.string.drawer_move_down)
    val closeLabel = stringResource(CoreR.string.common_close)
    val closes = row.closable && row.checked == null && !swiped
    val closeInset = if (closes) 25.dp else 0.dp
    val rail = if (row.grouped) projectGroupTint(row.project, colors.isDark).copy(alpha = 0.8f) else null

    // A row leaving the list mid-drag or mid-landing ends it.
    DisposableEffect(row.session.id) {
        onDispose { currentActions.dismantled() }
    }

    val failed = row.unsent == DrawerListRow.Unsent.Failed
    val hasStatus = row.indicator != Indicator.none || failed
    val emphasis = DrawerRowEmphasis.of(selected = row.selected, muted = row.muted, hasIndicator = hasStatus)
    val weight = emphasis.weight(DrawerTunables.unreadWeight, DrawerTunables.readWeight)
    // While the drawer selects, the chosen rows' tint stands in for the open session's mark.
    val selection = if (row.selected && row.checked == null) DrawerTunables.selection else null
    val checkedTint = checkedRowTint()
    val checkedTintAlpha = rememberCheckedTintAlpha(row.checked == true)
    val onTint = selection == DrawerSelectionStyle.Tint
    val titleColor = when {
        onTint -> Color.White
        row.muted -> colors.secondaryText
        emphasis == DrawerRowEmphasis.Active && DrawerTunables.unreadTone != DrawerTone.Primary -> DrawerTunables.unreadTone.color
        else -> colors.text.copy(alpha = colors.text.alpha * emphasis.opacity(row.increasedContrast, DrawerTunables.readOpacity))
    }
    val titleStyle = DrawerListFonts.font(DrawerTunables.rowFont.font, weight)

    // The dot and the ring arrive on `MotionRole.MicroIn` and leave on its exit, cross-fading under
    // Reduce Motion, for the same session; another row's arrives in place.
    val previousID = remember { arrayOf(row.session.id) }
    val animateStatus = previousID[0] == row.session.id
    previousID[0] = row.session.id
    val statusPhase = if (hasStatus) MotionPhase.Enter else MotionPhase.Exit
    val statusSpec = if (animateStatus) MotionRole.MicroIn.animation<Float>(statusPhase, row.reducedMotion) else snap()
    val ringAlpha by animateFloatAsState(if (row.indicator == Indicator.running) 1f else 0f, statusSpec, label = "ring")
    val dotAlpha by animateFloatAsState(
        if (row.indicator == Indicator.attention || row.indicator == Indicator.unread) 1f else 0f,
        statusSpec,
        label = "dot",
    )
    val failedAlpha by animateFloatAsState(if (failed) 1f else 0f, statusSpec, label = "failed")
    val statusInset by animateDpAsState(
        if (swiped || (!hasStatus && row.serverLabel == null)) 0.dp else DrawerListSessionCell.indicatorSize + DrawerTunables.statusGap,
        if (animateStatus && !row.reducedMotion) MotionRole.MicroIn.animation() else snap(),
        label = "status-inset",
    )

    val held = hold.isDragActive || row.isLifted
    val raisedSurface = if (colors.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else colors.canvas
    val surface = remember { Animatable(0f) }
    val wasLifted = remember { booleanArrayOf(false) }
    var landingSurface by remember { mutableStateOf(false) }
    if (row.isLifted) wasLifted[0] = true
    LaunchedEffect(held) {
        if (held) {
            landingSurface = false
            surface.snapTo(1f)
            return@LaunchedEffect
        }
        val landed = wasLifted[0]
        wasLifted[0] = false
        landingSurface = landed
        surface.animateTo(0f, MotionRole.Swap.animation(MotionPhase.Exit))
        landingSurface = false
    }
    val cornerRadius = OpenCodeRadius.panel
    val cardShape = RoundedCornerShape(cornerRadius)
    val cardFill = OpenCodeSurfaces.color
    val rowEdge = DrawerMetrics.rowEdge
    val rowGap = DrawerTunables.rowGap
    val canSwipe = row.checked == null && row.unsent == null && !row.remote && !hold.isDragActive && !row.isLifted

    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = pinDrag.translation(key) * density.density
                alpha = pinDrag.alpha(key)
                // The dragged row grows as it lifts.
                val grow = if (row.isLifted) DrawerLiftedRowView.apply(pinDrag.liftProgress).scale else 1f
                scaleX = grow
                scaleY = grow
            }
            .drawBehind {
                if (rail == null) return@drawBehind
                drawRect(
                    rail,
                    topLeft = Offset(DrawerListSessionCell.railStart.toPx(), 0f),
                    size = Size(DrawerListSessionCell.railWidth.toPx(), size.height),
                )
            }
            .padding(
                start = if (row.grouped) DrawerListSessionCell.groupedRowEdge else rowEdge,
                end = rowEdge,
                top = rowGap / 2 + DrawerListSessionCell.cardGap / 2,
                bottom = rowGap / 2 + DrawerListSessionCell.cardGap / 2,
            ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = DrawerMetrics.rowHeight)
                .graphicsLayer {
                    shadowElevation = when {
                        row.isLifted || landingSurface -> 0f
                        surface.value > 0f -> 8.dp.toPx() * surface.value
                        else -> 1.5.dp.toPx()
                    }
                    shape = cardShape
                    clip = false
                }
                .onGloballyPositioned { rowCoordinates[0] = it }
                .drawBehind {
                    val radius = CornerRadius(cornerRadius.toPx())
                    if (!row.isLifted) drawRoundRect(cardFill, cornerRadius = radius)
                    val tintAlpha = checkedTintAlpha()
                    if (tintAlpha > 0f) drawRoundRect(checkedTint.copy(alpha = checkedTint.alpha * tintAlpha), cornerRadius = radius)
                    when {
                        row.isLifted -> drawLiftedRowSurface(raisedSurface, cornerRadius.toPx(), DrawerLiftedRowView.apply(pinDrag.liftProgress))
                        surface.value > 0f -> drawRoundRect(
                            raisedSurface.copy(alpha = raisedSurface.alpha * surface.value.coerceIn(0f, 1f)),
                            cornerRadius = radius,
                        )
                    }
                }
                .drawerRowInteraction(
                    interaction = DrawerRowInteraction(
                        sessionID = row.session.id,
                        reorderable = row.unsent == null && row.draggable && !swiped,
                        holdable = row.unsent == null && !row.remote && !swiped,
                        isPinnedSection = row.isPinnedSection,
                        select = { if (swiped) currentActions.swiped() else currentActions.select() },
                        pressed = { if (!swiped) currentActions.pressed() },
                        held = { currentActions.held() },
                        isListMoving = { currentActions.isListMoving() },
                        swiped = if (canSwipe) ({ currentActions.swiped() }) else null,
                        beginDrag = { currentActions.beginDrag(it.y) },
                        moveDrag = { point, time -> currentActions.moveDrag(point.y, time) },
                        endDrag = { point, cancelled -> currentActions.endDrag(point.x, point.y, cancelled) },
                        lifted = { currentActions.lifted(it) },
                    ),
                    hold = hold,
                    list = listCoordinates,
                    row = { rowCoordinates[0] },
                )
                .accessibilityFocusRequest(returnFocus)
                .then(
                    if (swiped) {
                        Modifier.semantics(mergeDescendants = false) {
                            testTag = "drawer-session-row-${row.session.id}"
                            contentDescription = row.session.title
                        }
                    } else {
                        Modifier.clearAndSetSemantics {
                            testTag = "drawer-session-row-${row.session.id}"
                            contentDescription = row.session.title
                            val chosen = when (row.checked) {
                                true -> selectedText
                                false -> notSelectedText
                                null -> if (row.selected) selectedText else null
                            }
                            stateDescription = listOfNotNull(chosen, row.accessibilityValue.ifEmpty { null }).joinToString(", ")
                            role = Role.Button
                            onClick { currentActions.select(); true }
                            if (row.checked == null && row.unsent == null && !row.remote) onLongClick(selectLabel) { currentActions.held(); true }
                            customActions = buildList {
                                if (row.unsent == null && !row.remote) {
                                    add(CustomAccessibilityAction(pinLabel) { currentActions.togglePin(); true })
                                    add(CustomAccessibilityAction(readLabel) { currentActions.toggleRead(); true })
                                    add(CustomAccessibilityAction(muteLabel) { currentActions.toggleMute(); true })
                                    add(CustomAccessibilityAction(hideLabel) { currentActions.toggleHidden(); true })
                                }
                                if (row.closable) add(CustomAccessibilityAction(closeLabel) { currentActions.close(); true })
                                if (!row.remote) add(CustomAccessibilityAction(deleteLabel) { currentActions.delete(); true })
                                if (row.isPinnedSection && !row.remote) {
                                    add(CustomAccessibilityAction(moveUpLabel) { currentActions.movePinUp(); true })
                                    add(CustomAccessibilityAction(moveDownLabel) { currentActions.movePinDown(); true })
                                }
                            }
                        }
                    }
                ),
        ) {
            SelectionMark(selection, cornerRadius)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = DrawerMetrics.rowHeight)
                    .padding(
                        start = 12.dp,
                        end = if (swiped) 4.dp else DrawerMetrics.trailingInset + closeInset,
                        top = 9.dp,
                        bottom = 9.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SelectionLead(
                    checked = row.checked,
                    restWidth = 0.dp,
                    selectWidth = 24.dp,
                    checkSize = 20.dp,
                ) {}
                Crossfade(targetState = swiped, label = "drawer-row-mode", modifier = Modifier.weight(1f)) { showActions ->
                    if (showActions) {
                        DrawerRowActionsRow(
                            pinned = row.isPinnedSection,
                            pinLabel = pinLabel,
                            renameLabel = renameLabel,
                            deleteLabel = deleteLabel,
                            onPin = { currentActions.togglePin(); currentActions.swiped() },
                            onRename = { currentActions.rename(); currentActions.swiped() },
                            onDelete = { currentActions.delete(); currentActions.swiped() },
                        )
                    } else {
                        val projectName = row.project?.let { ProjectMark.displayName(it.name, it.repository, it.directory) }
                        Column(Modifier.fillMaxWidth().padding(end = statusInset.coerceAtLeast(0.dp))) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = row.time,
                                    style = DrawerListFonts.monospacedDigits(OpenCodeTextStyles.caption1),
                                    color = colors.tertiaryText,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                if (!projectName.isNullOrEmpty()) {
                                    Text(
                                        text = projectName,
                                        style = OpenCodeTextStyles.caption1.copy(fontWeight = FontWeight.Medium),
                                        color = if (row.muted) colors.tertiaryText else colors.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                DrawerListTitleView(
                                    text = row.session.title,
                                    style = titleStyle,
                                    color = titleColor,
                                    fade = DrawerTunables.titleFade,
                                    modifier = Modifier.weight(1f).padding(end = if (row.serverLabel == null) 0.dp else 8.dp),
                                )
                                row.serverLabel?.let { DrawerListServerLabel(it) }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.matchParentSize().border(OpenCodeSurfaces.border, cardShape))

            if (!swiped) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = if (swiped) 0.dp else DrawerMetrics.trailingInset + closeInset)
                        .size(DrawerListSessionCell.indicatorSize),
                    contentAlignment = Alignment.Center,
                ) {
                    DrawerListActivityRing(
                        isSpinning = row.indicator == Indicator.running && !row.reducedMotion,
                        opaqueTail = row.increasedContrast,
                        modifier = Modifier.size(14.dp).graphicsLayer { alpha = ringAlpha },
                    )
                    OpenCodeIcon(
                        SFSymbol.CircleFill,
                        contentDescription = null,
                        size = (11 * density.fontScale).dp,
                        tint = if (row.indicator == Indicator.attention) colors.warning else colors.signal,
                        modifier = Modifier.graphicsLayer { alpha = dotAlpha },
                    )
                    OpenCodeIcon(
                        "exclamationmark.circle.fill",
                        contentDescription = null,
                        size = (15 * density.fontScale).dp,
                        tint = colors.danger,
                        modifier = Modifier.graphicsLayer { alpha = failedAlpha },
                    )
                }
                if (closes) {
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .size(DrawerMetrics.rowHeight)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius))
                            .clickable { currentActions.close() }
                            .padding(end = 9.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        OpenCodeIcon(SFSymbol.Xmark, contentDescription = null, size = 16.dp, tint = colors.tertiaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerRowActionsRow(
    pinned: Boolean,
    pinLabel: String,
    renameLabel: String,
    deleteLabel: String,
    onPin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DrawerRowActionButton(
            symbol = if (pinned) SFSymbol.PinSlash else SFSymbol.Pin,
            label = pinLabel,
            tint = colors.text,
            onClick = onPin,
        )
        DrawerRowActionButton(
            symbol = SFSymbol.Pencil,
            label = renameLabel,
            tint = colors.text,
            onClick = onRename,
        )
        DrawerRowActionButton(
            symbol = SFSymbol.Trash,
            label = deleteLabel,
            tint = colors.danger,
            onClick = onDelete,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DrawerRowActionButton(symbol: SFSymbol, label: String, tint: Color, onClick: () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .clickable(onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = label
                    role = Role.Button
                    onClick { onClick(); true }
                },
            contentAlignment = Alignment.Center,
        ) {
            OpenCodeIcon(symbol, contentDescription = null, size = 18.dp, tint = tint)
        }
    }
}

/** The selected row's mark: the shipped fill, the accent behind it, an outline, or a bar at its leading edge. */
@Composable
private fun SelectionMark(selection: DrawerSelectionStyle?, cornerRadius: Dp) {
    if (selection == null) return
    val colors = OpenCodeTheme.colors
    val indicator = MaterialTheme.colorScheme.secondaryContainer
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Spacer(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val radius = CornerRadius(cornerRadius.toPx())
                when (selection) {
                    // The desktop sidebar's active row: a faint pressed overlay
                    // (`--v2-overlay-simple-overlay-pressed`) in the row's small radius.
                    DrawerSelectionStyle.Fill -> drawRoundRect(colors.text.copy(alpha = if (colors.isDark) 0.10f else 0.07f), cornerRadius = radius)
                    DrawerSelectionStyle.Tint -> drawRoundRect(colors.accent, cornerRadius = radius)
                    DrawerSelectionStyle.Outline -> {
                        val inset = 0.5.dp.toPx()
                        drawRoundRect(
                            colors.text.copy(alpha = min(DrawerTunables.selectionOpacity * 2.5f, 1f)),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(max(cornerRadius.toPx() - inset, 0f)),
                            style = Stroke(1.dp.toPx()),
                        )
                    }
                    DrawerSelectionStyle.Bar -> {
                        val width = 3.dp.toPx()
                        val x = if (rtl) size.width - width else 0f
                        drawRoundRect(
                            colors.accent,
                            topLeft = Offset(x, 10.dp.toPx()),
                            size = Size(width, max(0f, size.height - 20.dp.toPx())),
                            cornerRadius = CornerRadius(1.5.dp.toPx()),
                        )
                    }
                }
            },
    )
}
