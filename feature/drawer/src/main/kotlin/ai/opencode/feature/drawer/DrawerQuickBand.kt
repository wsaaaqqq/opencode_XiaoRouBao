package ai.opencode.feature.drawer

import ai.opencode.core.store.StoreOf
import ai.opencode.core.store.observe
import ai.opencode.core.ui.OpenCodeIcon
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.core.ui.OpenCodeSurfaces
import ai.opencode.core.ui.OpenCodeTextStyles
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.feature.drawer.motion.DrawerKeyboardHold
import ai.opencode.feature.voice.FloatingCallCenter
import ai.opencode.server.model.OpenCodeProject
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Which phone drawer group the scrolling area shows. */
enum class DrawerPhoneFilter { All, Pinned, Project, NewMessages }

private data class DrawerQuickCounts(
    val pinned: Int = 0,
    val project: Int = 0,
    val newMessages: Int = 0,
)

private val QuickButtonShape = RoundedCornerShape(OpenCodeRadius.panel)

/**
 * The phone drawer's fixed rows above the New Session / Floating Ball / Settings row:
 * Pinned | Project Sessions | New Messages, and the all-sessions filter field.
 */
@Composable
internal fun DrawerQuickBand(
    store: StoreOf<HomeFeature.State, HomeFeature.Action>,
    viewState: HomeViewState,
    filter: DrawerPhoneFilter,
    onFilterChange: (DrawerPhoneFilter) -> Unit,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** The open session's project (the draft's while composing one); null disables Project Sessions. */
    project: OpenCodeProject? = null,
) {
    val counts by store.observe { state ->
        // The quick filters' counts stay their own totals while the all-sessions filter is typed.
        val unfiltered = if (state.search.isBlank()) state else state.copy(search = "")
        val currentProject = unfiltered.drawerSessionProject()
        val status = unfiltered.statusSnapshot()
        DrawerQuickCounts(
            pinned = unfiltered.drawerSessions.pinned.size,
            project = if (currentProject == null) 0 else unfiltered.visibleSessions.count { it.projectID == currentProject.id },
            newMessages = unfiltered.visibleSessions.count { status.needsCatchUp(it) },
        )
    }
    // Keep the floating call aware of the drawer even though its call button lives in the composer now.
    val center = remember { FloatingCallCenter.shared }
    val isDrawerOpen by store.observe { it.isDrawerOpen }
    SideEffect { center.isDrawerOpen = isDrawerOpen }
    DisposableEffect(center) {
        onDispose {
            center.isDrawerOpen = false
            center.drawerCallButton = null
        }
    }

    Column(
        modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DrawerQuickButton(
                label = stringResource(R.string.drawer_section_pinned),
                count = counts.pinned,
                selected = filter == DrawerPhoneFilter.Pinned && searchText.isBlank(),
                onClick = { onFilterChange(DrawerPhoneFilter.Pinned) },
                modifier = Modifier.weight(1f).testTag("drawer-filter-pinned"),
            )
            DrawerQuickButton(
                label = stringResource(R.string.drawer_project_sessions),
                count = counts.project,
                selected = filter == DrawerPhoneFilter.Project && searchText.isBlank(),
                enabled = project != null,
                onClick = { onFilterChange(DrawerPhoneFilter.Project) },
                modifier = Modifier.weight(1f).testTag("drawer-filter-project"),
            )
            DrawerQuickButton(
                label = stringResource(R.string.drawer_new_messages),
                count = counts.newMessages,
                selected = filter == DrawerPhoneFilter.NewMessages && searchText.isBlank(),
                onClick = { onFilterChange(DrawerPhoneFilter.NewMessages) },
                modifier = Modifier.weight(1f).testTag("drawer-filter-new-messages"),
            )
        }
        DrawerAllSessionsField(
            text = searchText,
            onTextChange = onSearchTextChange,
            viewState = viewState,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The all-sessions filter field: blank by default, filtering every session as the person types.
 * While focused, the drawer owns the keyboard (its card ignores the IME).
 */
@Composable
private fun DrawerAllSessionsField(
    text: String,
    onTextChange: (String) -> Unit,
    viewState: HomeViewState,
    modifier: Modifier = Modifier,
) {
    val colors = OpenCodeTheme.colors
    val focusManager = LocalFocusManager.current
    val keyboardHold: DrawerKeyboardHold? = viewState.keyboardHold
    val fieldKey = remember { Any() }
    val focusedState = remember { mutableStateOf(false) }
    val focused = focusedState.value
    val placeholder = stringResource(R.string.drawer_all_sessions)
    val searchDescription = stringResource(R.string.drawer_search_description)
    val clearDescription = stringResource(R.string.drawer_search_cancel_description)

    LaunchedEffect(focused, text) {
        viewState.search.isFocused = focused
        viewState.search.isSearching = focused || text.isNotBlank()
    }
    DisposableEffect(fieldKey) {
        onDispose {
            if (focusedState.value) {
                keyboardHold?.drawerFieldFocusChanged(fieldKey, false) {}
                keyboardHold?.setDrawerSearching(false)
                viewState.search.isFocused = false
                viewState.search.isSearching = text.isNotBlank()
            }
        }
    }

    Surface(
        shape = QuickButtonShape,
        color = OpenCodeSurfaces.color,
        border = OpenCodeSurfaces.border,
        contentColor = colors.text,
        modifier = modifier.testTag("drawer-all-sessions-field"),
    ) {
        Row(
            Modifier
                .heightIn(min = 42.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OpenCodeIcon(SFSymbol.Magnifyingglass, contentDescription = null, size = 16.dp, tint = colors.secondaryText)
            Box(Modifier.weight(1f)) {
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    singleLine = true,
                    textStyle = OpenCodeTextStyles.footnote.copy(color = colors.text),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focus ->
                            focusedState.value = focus.isFocused
                            keyboardHold?.drawerFieldFocusChanged(fieldKey, focus.isFocused) { focusManager.clearFocus(force = true) }
                            keyboardHold?.setDrawerSearching(focus.isFocused)
                        }
                        .semantics { contentDescription = searchDescription }
                        .testTag("drawer-search-field"),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (text.isEmpty()) {
                                Text(
                                    placeholder,
                                    style = OpenCodeTextStyles.footnote,
                                    color = colors.tertiaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
            if (text.isNotEmpty()) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onTextChange("") }
                        .semantics { contentDescription = clearDescription }
                        .testTag("drawer-search-clear"),
                    contentAlignment = Alignment.Center,
                ) {
                    OpenCodeIcon(SFSymbol.Xmark, contentDescription = null, size = 14.dp, tint = colors.secondaryText)
                }
            }
        }
    }
}

@Composable
private fun DrawerQuickButton(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = OpenCodeTheme.colors
    val contentColor = if (enabled) colors.text else colors.tertiaryText
    Surface(
        shape = QuickButtonShape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else OpenCodeSurfaces.color,
        border = OpenCodeSurfaces.border,
        contentColor = contentColor,
        modifier = modifier
            .heightIn(min = 42.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                label,
                style = OpenCodeTextStyles.footnote.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                "$count",
                style = OpenCodeTextStyles.footnote,
                color = if (enabled) colors.secondaryText else colors.tertiaryText,
                maxLines = 1,
            )
        }
    }
}
