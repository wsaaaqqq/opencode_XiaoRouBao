package ai.opencode.feature.drawer

import ai.opencode.core.R as CoreR
import ai.opencode.core.motion.MotionRole
import ai.opencode.core.motion.MotionPhase
import ai.opencode.core.sharing.ExperimentalFeature
import ai.opencode.core.sharing.Handedness
import ai.opencode.core.sharing.SharedKeys
import ai.opencode.core.sharing.shared
import ai.opencode.core.ui.OpenCodeSurfaces
import ai.opencode.core.ui.OpenCodeRadius
import ai.opencode.feature.drawer.list.DrawerOtherServer
import ai.opencode.feature.drawer.list.DrawerSessionListOptions
import ai.opencode.server.ServerSharedKeys
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import ai.opencode.feature.drawer.style.drawerCanvas
import ai.opencode.core.dependencies.dependency
import ai.opencode.core.haptics.Haptic
import ai.opencode.core.haptics.HapticsClient
import ai.opencode.core.experiments.key
import ai.opencode.core.motion.rememberReduceMotion
import ai.opencode.core.store.StoreOf
import ai.opencode.core.store.observe
import ai.opencode.core.ui.OpenCodeIcon
import ai.opencode.core.ui.OpenCodeIconButton
import ai.opencode.core.ui.OpenCodeIconButtonStyle
import ai.opencode.core.ui.OpenCodeNotice
import ai.opencode.core.ui.OpenCodeNoticePresence
import ai.opencode.core.ui.LocalHandedness
import ai.opencode.core.ui.OpenCodeTextStyles
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.core.ui.openCodeTapTarget
import ai.opencode.core.ui.rememberHighContrast
import ai.opencode.feature.drawer.floating.FloatingBallIconButton
import ai.opencode.feature.drawer.floating.FloatingBallQuickButton
import ai.opencode.feature.drawer.floating.DebugBubbleQuickButton
import ai.opencode.devtools.DevToolsKeys
import ai.opencode.feature.drawer.list.DrawerListActions
import ai.opencode.feature.drawer.list.DrawerListInputs
import ai.opencode.feature.drawer.list.DrawerListView
import ai.opencode.feature.drawer.list.ArchivedPage
import ai.opencode.feature.drawer.list.archivedBeneath
import ai.opencode.feature.drawer.list.archivedPage
import ai.opencode.feature.drawer.list.rememberArchivedTransition
import ai.opencode.feature.drawer.list.DeleteSelectionConfirmation
import ai.opencode.feature.drawer.list.archivedSelectionActions
import ai.opencode.feature.drawer.list.DrawerPinDrag
import ai.opencode.feature.drawer.list.DrawerSelectionBar
import ai.opencode.feature.drawer.list.InboxSidebarList
import ai.opencode.feature.drawer.list.SelectionHeaderSwap
import ai.opencode.feature.drawer.list.rememberInboxSidebarOn
import ai.opencode.feature.drawer.list.selectionActions
import ai.opencode.feature.drawer.motion.drawerPanList
import ai.opencode.feature.drawer.motion.rememberDrawerShortcutMotion
import ai.opencode.feature.drawer.style.DrawerEdgeStyle
import ai.opencode.feature.drawer.style.DrawerFooterBackdrop
import ai.opencode.feature.drawer.style.DrawerHeaderBackdrop
import ai.opencode.feature.drawer.style.DrawerMetrics
import ai.opencode.feature.drawer.style.DrawerSectionBreak
import ai.opencode.feature.drawer.style.DrawerTunables
import ai.opencode.feature.drawer.switcher.ServerFlowTitle
import ai.opencode.feature.session.ComposerTunables
import ai.opencode.feature.session.SessionListContext
import ai.opencode.server.model.OpenCodeProject
import ai.opencode.feature.settings.whatsnew.WhatsNewFeature
import ai.opencode.feature.voice.FloatingCallCenter
import ai.opencode.feature.voice.floatingCallDrawerButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import ai.opencode.core.ui.OpenCodeAlertDialog
import ai.opencode.core.ui.OpenCodeTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The drawer's chrome (its title, which is the server switcher; New Session, Floating Ball and
 * Settings at its bottom; the phone quick band's all-sessions filter field), the list's inputs and
 * selection mode's bar. The container (`SessionDrawerContainer`) places [HomeDrawer] in its drawer
 * slot.
 *
 * The title and the bottom controls lie over the list rather than beside it: rows scroll on beneath
 * them and soften into their edges, and they set the list's content padding, so the first row
 * starts below the title and the last scrolls clear of the controls.
 *
 * The drawer always draws its own footer wash. `drawerControlsRaisedTargets` is n/a: the controls
 * draw above the list, so Compose's hit testing already gives the part of New Session and Settings
 * that rises above their bar to the buttons. `scrawlScreenName` and `tuningContext` live with
 * [HomeViewState] / have no Tuning Panel.
 */

/** The title's top inset on the session header buttons' centre line. */
private val DrawerHeaderTop: Dp = 8.dp

/**
 * New Session and Settings centred on the resting composer's line (`ComposerTunables.bottomGap` 0 +
 * (bar 56 − footer 50) / 2).
 */
private val DrawerFooterBottom: Dp = ((ComposerTunables.barHeight - DrawerTunables.footerHeight.value) / 2).dp

/**
 * The session drawer's panel: everything inside the drawer, for the container's `drawer` slot.
 *
 * Size it with [modifier] (the drawer's width, full height); it pads itself by the system bars,
 * display cutout and the keyboard (the bottom controls rise above the IME so the filter field stays
 * visible) and fills its background with the theme's canvas. It owns the drawer's
 * [DrawerPinDrag] and installs [HomeViewState.cancelPinDrag] while composed; it reads
 * [HomeViewState.shortcutMotion] and [HomeViewState.keyboardHold] when the container has set them.
 *
 * @param hostsDeleteConfirmation Shows the delete confirmation for
 *     [HomeFeature.State.pendingDeletion]. Pass `false` when the container places
 *     [HomeDeleteConfirmation] at Home's root instead.
 */
@Composable
fun HomeDrawer(
    store: StoreOf<HomeFeature.State, HomeFeature.Action>,
    viewState: HomeViewState,
    modifier: Modifier = Modifier,
    hostsDeleteConfirmation: Boolean = true,
    /** The phone's drawer (not the tablet's sidebar): the list rests at its bottom. */
    bottomAnchored: Boolean = true,
) {
    val density = LocalDensity.current
    val colors = OpenCodeTheme.colors
    val reducedMotion = rememberReduceMotion()
    val highContrast = rememberHighContrast()
    val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val insetTop = with(density) { safe.getTop(this).toDp() }
    val insetBottom = with(density) { safe.getBottom(this).toDp() }
    val imeBottom = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val bottomInset = maxOf(insetBottom, imeBottom)
    val focusManager = LocalFocusManager.current

    val pinDrag = remember { DrawerPinDrag() }
    DisposableEffect(pinDrag, viewState) {
        viewState.cancelPinDrag = { pinDrag.cancelDrag() }
        onDispose {
            pinDrag.cancelDrag()
            viewState.cancelPinDrag = {}
        }
    }
    val localShortcutMotion = rememberDrawerShortcutMotion()
    val shortcutMotion = viewState.shortcutMotion ?: localShortcutMotion

    val isDrawerVisible = rememberIsDrawerVisible(store, viewState)
    var phoneFilter by remember { mutableStateOf(DrawerPhoneFilter.All) }
    val sessionProject by store.observe { it.drawerSessionProject() }
    LaunchedEffect(isDrawerVisible, phoneFilter, sessionProject?.id) {
        val project = sessionProject
        if (isDrawerVisible && phoneFilter == DrawerPhoneFilter.Project && project != null) {
            store.send(HomeFeature.Action.SessionPages(SessionPagesAction.ProjectRequested(project.id)))
        } else {
            if (!isDrawerVisible || phoneFilter == DrawerPhoneFilter.Project) phoneFilter = DrawerPhoneFilter.All
            store.send(HomeFeature.Action.SessionPages(SessionPagesAction.ProjectClosed))
        }
    }
    val selectedSessionID by store.observe { viewState.drawerSelectedSessionID(it) }
    val disconnected by store.observe { it.connectionStatus == HomeConnectionFeature.State.ConnectionStatus.disconnected }
    val search by store.observe { it.search }
    val failure by store.observe { it.deletionError ?: it.inboxSidebarStatus.archiveError }
    val inboxSidebarOn = rememberInboxSidebarOn()
    val current by store.observe { it.server }
    val switchingTo by store.observe { it.switchingTo }
    val serverSwapTarget = ServerSwapTarget(current, switchingTo)

    // Always draws its own bottom edge.
    val hardBottomEdge = highContrast || DrawerTunables.bottomEdge == DrawerEdgeStyle.Hard

    // Measured: the first row starts below the title, the last scrolls clear of the controls.
    var headerHeight by remember { mutableFloatStateOf(0f) }
    var controlsHeight by remember { mutableFloatStateOf(DrawerTunables.footerHeight.value) }
    // The phone's bottom band holds the shortcuts and capsules too, so its wash covers the whole band.
    val controlsReach = if (bottomAnchored) 0.dp else (controlsHeight * DrawerTunables.controlsReach.coerceIn(0f, 1f)).dp
    val footerBottom = DrawerFooterBottom

    // Selection mode: while rows are chosen a tap adds or removes one, and system back, ✕ or the
    // drawer closing ends it.
    val selection = viewState.selection
    val haptics = remember { dependency(HapticsClient) }
    val select: (String) -> Unit = remember(viewState) {
        { id ->
            if (selection.isActive) {
                haptics.play(Haptic.selection)
                selection.toggle(id)
            } else {
                viewState.selectSession(id)
            }
        }
    }
    val sessionListStored by remember { shared(ExperimentalFeature.sessionList.key).flow }.collectAsState()
    val sessionListOn = ExperimentalFeature.sessionList.isActive(sessionListStored)
    val debugBubble by remember { shared(DevToolsKeys.debugBubble).flow }.collectAsState()
    val listsOneProject by store.observe { it.drawerProject != null }
    BackHandler(enabled = sessionListOn && listsOneProject && isDrawerVisible) { store.send(HomeFeature.Action.DrawerProjectChanged(null)) }
    BackHandler(enabled = isDrawerVisible && (viewState.search.isSearching || search.isNotBlank())) {
        focusManager.clearFocus()
        viewState.endSearch()
    }
    var drawerWasVisible by remember { mutableStateOf(isDrawerVisible) }
    LaunchedEffect(isDrawerVisible) {
        if (drawerWasVisible && !isDrawerVisible) {
            focusManager.clearFocus()
            viewState.endSearch()
        }
        drawerWasVisible = isDrawerVisible
    }
    // The Archived page: back (system back, or once the selection has ended) returns to the list,
    // and a predictive back drag moves the page with the finger.
    val archivedTransition = rememberArchivedTransition(viewState.showsArchived, reducedMotion)
    PredictiveBackHandler(enabled = viewState.showsArchived) { events ->
        try {
            events.collect { archivedTransition.back.snapTo(it.progress) }
            viewState.showsArchived = false
        } catch (cancel: CancellationException) {
            // Let go before the system's threshold: the page settles back.
            archivedTransition.back.animateTo(0f, MotionRole.Layout.animation(MotionPhase.Enter, reducedMotion))
            throw cancel
        }
    }
    BackHandler(enabled = selection.isActive) { selection.clear() }
    LaunchedEffect(selection.isActive) {
        if (selection.isActive) viewState.clearSessionSwipe()
    }
    // The bar keeps its last count while it leaves.
    var shownCount by remember { mutableIntStateOf(0) }
    if (selection.isActive) shownCount = selection.ids.size
    LaunchedEffect(isDrawerVisible) {
        if (!isDrawerVisible) {
            selection.clear()
            viewState.showsArchived = false
        }
    }
    // Archived's count is fetched each time the drawer shows, so another client's archiving shows too.
    val serverID by store.observe { it.server.persistenceID }
    LaunchedEffect(serverID, isDrawerVisible) {
        if (isDrawerVisible) store.send(HomeFeature.Action.InboxSidebar(InboxSidebarFeature.Action.ArchivedListRequested))
    }
    val openArchived: () -> Unit = remember(viewState) {
        {
            selection.clear()
            store.send(HomeFeature.Action.InboxSidebar(InboxSidebarFeature.Action.ArchivedSearchChanged("")))
            store.send(HomeFeature.Action.InboxSidebar(InboxSidebarFeature.Action.ArchivedListRequested))
            viewState.showsArchived = true
        }
    }

    val showsOpen by remember { shared(SharedKeys.sessionListShowsOpen).flow }.collectAsState()
    val grouping by remember { shared(SharedKeys.sessionListGrouping).flow }.collectAsState()
    val savedServers by remember { shared(ServerSharedKeys.savedServers).flow }.collectAsState()
    val hiddenServerIDs by remember { shared(SharedKeys.sessionListHiddenServerIDs).flow }.collectAsState()
    val cachedSnapshots by remember { shared(ServerSharedKeys.cachedHomeSnapshots).flow }.collectAsState()
    val otherServers = remember(savedServers, hiddenServerIDs, cachedSnapshots, serverID) {
        val listed = mutableListOf<DrawerOtherServer>()
        for (server in savedServers) {
            val id = server.persistenceID
            if (id == serverID || id in hiddenServerIDs) continue
            val cached = cachedSnapshots[id] ?: continue
            listed += DrawerOtherServer(server, cached.snapshot)
        }
        listed
    }
    val inputs = DrawerListInputs(
        sessionList = if (sessionListOn) DrawerSessionListOptions(showsOpen, grouping, otherServers) else null,
        selectedSessionID = selectedSessionID,
        reducedMotion = reducedMotion,
        increasedContrast = highContrast,
        alwaysShowsHeaders = DrawerTunables.sectionBreak == DrawerSectionBreak.Header,
        serverSwap = serverSwapTarget,
        checkedIDs = selection.ids,
        allowPinDrag = !bottomAnchored,
    )
    val actions = remember(store, viewState) {
        DrawerListActions(
            select = select,
            held = selection::toggle,
            openCatchUp = viewState::openCatchUp,
            openWhatsNew = viewState::openWhatsNew,
            hideWhatsNew = { store.send(HomeFeature.Action.WhatsNew(WhatsNewFeature.Action.HideTapped)) },
            openArchived = openArchived,
            newSessionInProject = viewState::startNewSessionInProject,
            selectOnServer = viewState::selectSessionOnServer,
        )
    }

    Box(
        modifier
            .fillMaxSize()
            .background(colors.drawerCanvas)
            // TalkBack reads top to bottom, list and bottom bar: the title and search, the list,
            // then New Session and Settings. The bands lie over the full-height list, so without an
            // order TalkBack read the controls first.
            .semantics { isTraversalGroup = true },
    ) {
        val listPadding = PaddingValues(
            top = headerHeight.dp + DrawerTunables.topGap,
            bottom = controlsHeight.dp + bottomInset + footerBottom + DrawerTunables.bottomGap,
        )
        // TalkBack reads only the Archived page while it covers the list and its title band.
        val beneathArchived = (if (viewState.showsArchived) Modifier.clearAndSetSemantics {} else Modifier)
            .archivedBeneath(archivedTransition, reducedMotion)
        // Inbox Sidebar: the sessions as an inbox.
        if (inboxSidebarOn) InboxSidebarList(
            store = store,
            selectedSessionID = selectedSessionID,
            headerScroll = viewState.headerScroll,
            contentPadding = listPadding,
            checkedIDs = selection.ids,
            select = select,
            held = selection::toggle,
            modifier = Modifier.fillMaxSize().then(beneathArchived),
        ) else DrawerListView(
            store = store,
            pinDrag = pinDrag,
            headerScroll = viewState.headerScroll,
            shortcutMotion = shortcutMotion,
            inputs = inputs,
            isDrawerVisible = isDrawerVisible,
            catchUpFocusRequests = viewState.catchUpFocusRequests,
            actions = actions,
            contentPadding = listPadding,
            modifier = Modifier.fillMaxSize().then(beneathArchived),
            bottomAnchored = bottomAnchored,
            phoneFilter = phoneFilter,
            swipedSessionID = viewState.swipedSessionID,
            onSwipeSession = viewState::toggleSessionSwipe,
        )
        // The list as the drawer's pan sees it: between the title band and the controls, which take
        // their own touches.
        Spacer(
            Modifier
                .fillMaxSize()
                .padding(top = headerHeight.dp, bottom = controlsHeight.dp + bottomInset + footerBottom)
                .drawerPanList(viewState.panRegions),
        )

        // The title band: the server's name (the switcher), over the list.
        Box(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { headerHeight = it.height / density.density }
                // The band takes its own touches: a row scrolled beneath it is never tapped through it.
                .swallowingTouches()
                .semantics {
                    isTraversalGroup = true
                    traversalIndex = -1f
                }
                .then(beneathArchived),
        ) {
            // Revealed by the list's scroll, so the list at rest reads clear.
            DrawerHeaderBackdrop(
                opaque = highContrast,
                safeTop = insetTop,
                scrollState = viewState.headerScroll,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DrawerMetrics.rowEdge)
                    .padding(top = insetTop + DrawerHeaderTop, bottom = DrawerTunables.headerBottom),
                contentAlignment = Alignment.CenterEnd,
            ) {
                SelectionHeaderSwap(
                    active = selection.isActive,
                    bar = {
                        val (main, overflow) = selectionActions(store, selection, pins = !inboxSidebarOn)
                        DrawerSelectionBar(count = shownCount, onClose = selection::clear, actions = main, overflow = overflow)
                    },
                ) {
                    val titleModifier = Modifier
                        .fillMaxWidth()
                        .padding(start = DrawerMetrics.textInset)
                    ServerFlowTitle(store = store, onManage = viewState::manageServers, modifier = titleModifier)
                }
            }
        }

        if (viewState.showsArchived || archivedTransition.isVisible) ArchivedPage(
            store = store,
            checkedIDs = selection.ids,
            select = { id ->
                if (selection.isActive) {
                    select(id)
                } else {
                    store.send(HomeFeature.Action.InboxSidebar(InboxSidebarFeature.Action.ArchivedRowTapped(id)))
                    viewState.selectSession(id)
                }
            },
            held = selection::toggle,
            onBack = { viewState.showsArchived = false },
            contentPadding = PaddingValues(top = insetTop + DrawerHeaderTop, bottom = listPadding.calculateBottomPadding()),
            modifier = Modifier.archivedPage(archivedTransition, reducedMotion).swallowingTouches(),
            header = if (selection.isActive) {
                { DrawerSelectionBar(count = selection.ids.size, onClose = selection::clear, actions = archivedSelectionActions(store, selection), overflow = emptyList()) }
            } else {
                null
            },
        )

        OpenCodeNoticePresence(
            failure,
            Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = DrawerMetrics.rowEdge)
                .padding(bottom = controlsHeight.dp + bottomInset + footerBottom + 12.dp),
        ) {
            OpenCodeNotice(it.title, detail = it.detail, modifier = Modifier.testTag("drawer-failure-notice"))
        }

        // New Session, Floating Ball and Settings, pinned above the keyboard at the drawer's bottom.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .semantics {
                    isTraversalGroup = true
                    traversalIndex = 1f
                },
        ) {
            // From the buttons' top edge to the screen's bottom: rows run on behind their upper
            // part (`controlsReach`), then fade into the drawer's colour.
            DrawerFooterBackdrop(
                opaque = hardBottomEdge,
                reach = controlsReach,
                insetBottom = bottomInset,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DrawerMetrics.rowEdge)
                    .padding(bottom = bottomInset + footerBottom)
                    // Their band takes its own touches, the disabled pill's included.
                    .swallowingTouches(),
            ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { controlsHeight = it.height / density.density },
                verticalArrangement = Arrangement.spacedBy(if (bottomAnchored) 8.dp else 0.dp),
            ) {
                if (bottomAnchored && !viewState.showsArchived && !selection.isActive) {
                    DrawerQuickBand(
                        store = store,
                        viewState = viewState,
                        filter = phoneFilter,
                        onFilterChange = { selected ->
                            val hadSearch = search.isNotBlank()
                            if (hadSearch) {
                                focusManager.clearFocus()
                                viewState.endSearch()
                            }
                            // Tapping the active filter again returns to all sessions.
                            phoneFilter = if (!hadSearch && phoneFilter == selected) DrawerPhoneFilter.All else selected
                        },
                        searchText = search,
                        onSearchTextChange = { store.send(HomeFeature.Action.SearchChanged(it)) },
                        project = sessionProject,
                        modifier = Modifier.semantics {
                            isTraversalGroup = true
                            traversalIndex = 0f
                        },
                    )
                }
                if (bottomAnchored) {
                    val leftHanded = LocalHandedness.current == Handedness.Left
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (leftHanded) {
                            FloatingBallQuickButton()
                            DebugBubbleQuickButton(
                                on = debugBubble,
                                onToggle = { store.send(HomeFeature.Action.DebugBubbleChanged(!debugBubble)) },
                            )
                            DrawerFooterSettings(onOpenSettings = viewState::openSettings)
                            DrawerNewSessionButton(
                                enabled = !disconnected,
                                onClick = viewState::startNewSessionFromDrawer,
                                onTemporary = viewState::startTemporaryNewSession,
                                onDefaultProject = viewState::editDefaultProject,
                                modifier = Modifier.weight(1f),
                                compact = true,
                            )
                        } else {
                            DrawerNewSessionButton(
                                enabled = !disconnected,
                                onClick = viewState::startNewSessionFromDrawer,
                                onTemporary = viewState::startTemporaryNewSession,
                                onDefaultProject = viewState::editDefaultProject,
                                modifier = Modifier.weight(1f),
                                compact = true,
                            )
                            FloatingBallQuickButton()
                            DebugBubbleQuickButton(
                                on = debugBubble,
                                onToggle = { store.send(HomeFeature.Action.DebugBubbleChanged(!debugBubble)) },
                            )
                            DrawerFooterSettings(onOpenSettings = viewState::openSettings)
                        }
                    }
                } else {
                    val leftHanded = LocalHandedness.current == Handedness.Left
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (leftHanded) {
                            DrawerFooterTrailing(store, disconnected, reducedMotion, onOpenSettings = viewState::openSettings)
                            Spacer(Modifier.weight(1f))
                            DrawerNewSessionButton(
                                enabled = !disconnected,
                                onClick = viewState::startNewSessionFromDrawer,
                                onTemporary = viewState::startTemporaryNewSession,
                                onDefaultProject = viewState::editDefaultProject,
                            )
                        } else {
                            DrawerNewSessionButton(
                                enabled = !disconnected,
                                onClick = viewState::startNewSessionFromDrawer,
                                onTemporary = viewState::startTemporaryNewSession,
                                onDefaultProject = viewState::editDefaultProject,
                            )
                            Spacer(Modifier.weight(1f))
                            DrawerFooterTrailing(store, disconnected, reducedMotion, onOpenSettings = viewState::openSettings)
                        }
                    }
                }
            }
            }
        }
    }

    if (hostsDeleteConfirmation) HomeDeleteConfirmation(store)
    DeleteSelectionConfirmation(store, selection)
}

/**
 * Whether the drawer can be seen: in the foreground, not catching up, and open (or, beside a
 * sidebar, the sidebar showing).
 */
@Composable
private fun rememberIsDrawerVisible(store: StoreOf<HomeFeature.State, HomeFeature.Action>, viewState: HomeViewState): Boolean {
    val catchingUp by store.observe { it.catchUp != null }
    val showsDrawerLabel by store.observe { it.showsDrawerLabel }
    val isDrawerOpen by store.observe { it.isDrawerOpen }
    val sidebarShown by store.observe { it.isSidebarShown }
    return viewState.isSceneActive && !catchingUp &&
        (if (showsDrawerLabel) viewState.isSessionDrawerPresented || isDrawerOpen else sidebarShown)
}

/**
 * The rename prompt for a row's swipe action: a field with the session's title, Rename and
 * Cancel. A refused rename keeps the prompt open with the server's reason under the field.
 */
@Composable
fun HomeRenameDialog(store: StoreOf<HomeFeature.State, HomeFeature.Action>) {
    val sessionID by store.observe { it.renamingSessionID }
    if (sessionID == null) return
    val draft by store.observe { it.renameDraft }
    val error by store.observe { it.renameError }
    val focus = remember { FocusRequester() }
    LaunchedEffect(sessionID) { focus.requestFocus() }
    OpenCodeAlertDialog(
        onDismissRequest = { store.send(HomeFeature.Action.RenameCancelled) },
        title = { Text(stringResource(R.string.drawer_rename_session_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OpenCodeTextField(
                    value = draft,
                    onValueChange = { store.send(HomeFeature.Action.RenameDraftChanged(it)) },
                    placeholder = stringResource(R.string.drawer_rename_session_placeholder),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { store.send(HomeFeature.Action.RenameSubmitted) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                error?.let { Text(it, style = OpenCodeTextStyles.footnote, color = OpenCodeTheme.colors.destructive) }
            }
        },
        confirmButton = {
            TextButton(onClick = { store.send(HomeFeature.Action.RenameSubmitted) }) {
                Text(stringResource(CoreR.string.common_rename))
            }
        },
        dismissButton = {
            TextButton(onClick = { store.send(HomeFeature.Action.RenameCancelled) }) { Text(stringResource(CoreR.string.common_cancel)) }
        },
        modifier = Modifier.testTag("drawer-rename-dialog"),
    )
}

/**
 * The delete confirmation: “Delete “<title>”?”, This removes the session from the server for all
 * clients., Delete (destructive) and Cancel.
 */
@Composable
fun HomeDeleteConfirmation(store: StoreOf<HomeFeature.State, HomeFeature.Action>) {
    val pending by store.observe { it.pendingDeletion }
    val session = pending ?: return
    OpenCodeAlertDialog(
        onDismissRequest = { store.send(HomeFeature.Action.DeleteSessionCancelled) },
        title = { Text(stringResource(R.string.drawer_delete_session_title, session.title)) },
        text = { Text(stringResource(R.string.drawer_delete_session_message)) },
        confirmButton = {
            TextButton(onClick = { store.send(HomeFeature.Action.DeleteSessionConfirmed) }) {
                Text(stringResource(CoreR.string.common_delete), color = OpenCodeTheme.colors.destructive)
            }
        },
        dismissButton = {
            TextButton(onClick = { store.send(HomeFeature.Action.DeleteSessionCancelled) }) { Text(stringResource(CoreR.string.common_cancel)) }
        },
        modifier = Modifier.testTag("drawer-delete-confirmation"),
    )
}

private enum class NewSessionOption { Temporary, DefaultProject }

private val NewSessionOptionHeight = 40.dp
private val NewSessionMenuGap = 8.dp
private val NewSessionOptionGap = 8.dp
private val NewSessionDragThreshold = 36.dp

/**
 * New Session's pill. The symbol's ink sits as far from the pill's leading end as from its top at
 * every text size, so its leading padding shrinks as the symbol grows; the trailing stays
 * `footerPadding`. Disconnected, the label dims (not the capsule) and it takes no taps.
 *
 * Pressing and dragging up reveals [NewSessionOption.Temporary] and
 * [NewSessionOption.DefaultProject] above the pill; releasing on one picks it, while a plain tap
 * starts a session in the current project.
 */
@Composable
private fun DrawerNewSessionButton(
    enabled: Boolean,
    onClick: () -> Unit,
    onTemporary: () -> Unit,
    onDefaultProject: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = OpenCodeTheme.colors
    val density = LocalDensity.current
    val leftHanded = LocalHandedness.current == Handedness.Left
    // The label caps at accessibility1 (28 sp over 17 sp body).
    val fontScale = min(density.fontScale, 28f / 17f)
    val glyph = 17f * fontScale
    val height = DrawerTunables.footerHeight.value
    val bearing = DrawerTunables.footerGlyphBearing.value * glyph / 17f
    val rise = DrawerTunables.footerGlyphRise.value * glyph / 17f
    val tint = if (enabled) colors.text else colors.tertiaryText
    val newSession = stringResource(R.string.drawer_new_session)
    val temporaryLabel = stringResource(R.string.drawer_new_session_temporary)
    val defaultProjectLabel = stringResource(R.string.drawer_new_session_default_project)
    val haptics = remember { dependency(HapticsClient) }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnTemporary by rememberUpdatedState(onTemporary)
    val currentOnDefaultProject by rememberUpdatedState(onDefaultProject)
    var dragMenuVisible by remember { mutableStateOf(false) }
    var dragOption by remember { mutableStateOf<NewSessionOption?>(null) }
    val menuGapPx = with(density) { NewSessionMenuGap.toPx() }
    val optionHeightPx = with(density) { NewSessionOptionHeight.toPx() }
    val optionGapPx = with(density) { NewSessionOptionGap.toPx() }
    val thresholdPx = with(density) { NewSessionDragThreshold.toPx() }

    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Surface(
                // The desktop's floating control: the popover fill, hairline ring and a soft shadow, at the
                // floating panels' radius so the tall footer buttons don't read as keys.
                shape = RoundedCornerShape(OpenCodeRadius.panel),
                color = OpenCodeSurfaces.color,
                border = OpenCodeSurfaces.border,
                shadowElevation = OpenCodeSurfaces.raisedShadow,
                contentColor = tint,
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(enabled) {
                        if (!enabled) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var dragging = false
                            var selected: NewSessionOption? = null
                            down.consume()
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        dragMenuVisible = false
                                        dragOption = null
                                        if (dragging) {
                                            when (selected) {
                                                NewSessionOption.Temporary -> currentOnTemporary()
                                                NewSessionOption.DefaultProject -> currentOnDefaultProject()
                                                null -> Unit
                                            }
                                        } else {
                                            currentOnClick()
                                        }
                                        change.consume()
                                        break
                                    }
                                    val dy = change.position.y - down.position.y
                                    if (!dragging && -dy >= thresholdPx) {
                                        dragging = true
                                        dragMenuVisible = true
                                        haptics.play(Haptic.selection)
                                    }
                                    if (dragging) {
                                        val next = newSessionOptionAt(
                                            y = change.position.y,
                                            menuGapPx = menuGapPx,
                                            optionHeightPx = optionHeightPx,
                                            optionGapPx = optionGapPx,
                                        )
                                        if (next != selected) {
                                            selected = next
                                            dragOption = next
                                            if (next != null) haptics.play(Haptic.selection)
                                        }
                                        change.consume()
                                    }
                                }
                            } finally {
                                dragMenuVisible = false
                                dragOption = null
                            }
                        }
                    }
                    .openCodeTapTarget()
                    .testTag("drawer-new-session")
                    .clearAndSetSemantics {
                        contentDescription = newSession
                        role = Role.Button
                        if (!enabled) disabled()
                        onClick { if (enabled) currentOnClick(); true }
                        customActions = listOf(
                            CustomAccessibilityAction(temporaryLabel) {
                                if (enabled) currentOnTemporary()
                                true
                            },
                            CustomAccessibilityAction(defaultProjectLabel) {
                                if (enabled) currentOnDefaultProject()
                                true
                            },
                        )
                    },
            ) {
                Row(
                    Modifier
                        .heightIn(min = DrawerTunables.footerHeight)
                        .padding(
                            start = if (compact) 8.dp else max(4f, (height - glyph) / 2 - bearing).dp,
                            end = if (compact) 8.dp else DrawerTunables.footerPadding,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
                ) {
                    OpenCodeIcon(
                        SFSymbol.SquareAndPencil,
                        contentDescription = null,
                        size = glyph.dp,
                        tint = tint,
                        modifier = Modifier.offset(y = -rise.dp),
                    )
                    Text(
                        newSession,
                        style = OpenCodeTextStyles.subheadline.copy(fontWeight = FontWeight.Medium),
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
            if (dragMenuVisible) {
                NewSessionDragMenu(
                    option = dragOption,
                    temporaryLabel = temporaryLabel,
                    defaultProjectLabel = defaultProjectLabel,
                )
            }
        },
    ) { measurables, constraints ->
        val button = measurables[0].measure(constraints)
        val minMenuWidth = with(density) { 116.dp.roundToPx() }
        val menuWidth = max(button.width, minMenuWidth)
        val menu = measurables.getOrNull(1)?.measure(Constraints(minWidth = menuWidth, maxWidth = menuWidth))
        layout(button.width, button.height) {
            button.place(0, 0)
            menu?.place(
                x = if (leftHanded) button.width - menu.width else 0,
                y = -menu.height - menuGapPx.roundToInt(),
            )
        }
    }
}

/** Which drag-up option [y] (in the button's local coordinates) is over, if any. */
private fun newSessionOptionAt(y: Float, menuGapPx: Float, optionHeightPx: Float, optionGapPx: Float): NewSessionOption? {
    val bottomTop = -(menuGapPx + optionHeightPx)
    val bottomBottom = -menuGapPx
    val topTop = bottomTop - optionGapPx - optionHeightPx
    val topBottom = bottomTop - optionGapPx
    return when {
        y in bottomTop..bottomBottom -> NewSessionOption.Temporary
        y in topTop..topBottom -> NewSessionOption.DefaultProject
        else -> null
    }
}

@Composable
private fun NewSessionDragMenu(
    option: NewSessionOption?,
    temporaryLabel: String,
    defaultProjectLabel: String,
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NewSessionOptionGap),
    ) {
        NewSessionDragOption(defaultProjectLabel, selected = option == NewSessionOption.DefaultProject)
        NewSessionDragOption(temporaryLabel, selected = option == NewSessionOption.Temporary)
    }
}

@Composable
private fun NewSessionDragOption(label: String, selected: Boolean) {
    Surface(
        shape = RoundedCornerShape(OpenCodeRadius.panel),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else OpenCodeSurfaces.color,
        border = OpenCodeSurfaces.border,
        shadowElevation = OpenCodeSurfaces.raisedShadow,
        contentColor = OpenCodeTheme.colors.text,
        modifier = Modifier.fillMaxWidth().height(NewSessionOptionHeight),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                label,
                style = OpenCodeTextStyles.footnote.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DrawerFooterSettings(onOpenSettings: () -> Unit) {
    val square = DrawerTunables.footerHeight
    Surface(
        shape = RoundedCornerShape(OpenCodeRadius.panel),
        color = OpenCodeSurfaces.color,
        border = OpenCodeSurfaces.border,
        shadowElevation = OpenCodeSurfaces.raisedShadow,
        contentColor = OpenCodeTheme.colors.text,
    ) {
        OpenCodeIconButton(
            symbol = SFSymbol.GearshapeFill,
            contentDescription = stringResource(CoreR.string.common_settings),
            onClick = onOpenSettings,
            style = OpenCodeIconButtonStyle.Standard,
            size = square,
            modifier = Modifier.testTag("drawer-settings"),
        )
    }
}

/** Takes the touches that land on this band, so nothing beneath it reacts. */
private fun Modifier.swallowingTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent()
    }
}

/**
 * The footer's trailing controls: the call button and Settings in one tonal capsule, the New
 * Session pill's colour and height, each a `footerHeight` square. Without the call button (during a
 * call, or Voice not set up) the capsule is Settings' circle alone: Settings keeps its place, and
 * the call's half folds into it.
 */
@Composable
private fun DrawerFooterTrailing(
    store: StoreOf<HomeFeature.State, HomeFeature.Action>,
    disconnected: Boolean,
    reducedMotion: Boolean,
    onOpenSettings: () -> Unit,
) {
    val center = remember { FloatingCallCenter.shared }
    val isDrawerOpen by store.observe { it.isDrawerOpen }
    val offersCall by store.observe { it.drawerOffersCall }
    val showsCall by store.observe { it.drawerShowsCallButton }
    SideEffect { center.isDrawerOpen = isDrawerOpen }
    DisposableEffect(center) {
        onDispose {
            center.isDrawerOpen = false
            center.drawerCallButton = null
        }
    }
    val square = DrawerTunables.footerHeight
    Box(contentAlignment = Alignment.CenterEnd) {
        if (offersCall) {
            // The call's half stands left of Settings, shown or not, so a call ending with the
            // drawer open lands back there. The circle a floating call breaks out of and lands in,
            // as the composer's call button's.
            Box(
                Modifier.align(Alignment.CenterEnd).offset(x = -square).size(square),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(ComposerTunables.buttonDiameter.dp).floatingCallDrawerButton())
            }
        }
        Surface(
            shape = RoundedCornerShape(OpenCodeRadius.panel),
            color = OpenCodeSurfaces.color,
            border = OpenCodeSurfaces.border,
            shadowElevation = OpenCodeSurfaces.raisedShadow,
            contentColor = OpenCodeTheme.colors.text,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = offersCall && showsCall,
                    // The call button comes on layout and goes on collapse.
                    enter = if (reducedMotion) {
                        fadeIn(MotionRole.Layout.animation(reduceMotion = true))
                    } else {
                        expandHorizontally(MotionRole.Layout.animation(visibilityThreshold = IntSize.VisibilityThreshold), expandFrom = Alignment.End) +
                            fadeIn(MotionRole.Layout.animation())
                    },
                    exit = if (reducedMotion) {
                        fadeOut(MotionRole.Layout.animation(MotionPhase.Exit, reduceMotion = true))
                    } else {
                        shrinkHorizontally(MotionRole.Layout.animation(MotionPhase.Exit, visibilityThreshold = IntSize.VisibilityThreshold), shrinkTowards = Alignment.End) +
                            fadeOut(MotionRole.Layout.animation(MotionPhase.Exit))
                    },
                ) {
                    OpenCodeIconButton(
                        symbol = SFSymbol.PhoneFill,
                        contentDescription = stringResource(R.string.drawer_start_voice_call_description),
                        onClick = {
                            // The orb breaks out of this button, not the composer's under the drawer.
                            center.breakoutFrom = center.drawerCallButton
                            store.send(HomeFeature.Action.DrawerCallTapped)
                        },
                        style = OpenCodeIconButtonStyle.Standard,
                        size = square,
                        enabled = !disconnected,
                        modifier = Modifier.testTag("drawer-call"),
                    )
                }
                FloatingBallIconButton(size = square)
                OpenCodeIconButton(
                    symbol = SFSymbol.GearshapeFill,
                    contentDescription = stringResource(CoreR.string.common_settings),
                    onClick = onOpenSettings,
                    style = OpenCodeIconButtonStyle.Standard,
                    size = square,
                    modifier = Modifier.testTag("drawer-settings"),
                )
            }
        }
    }
}

/**
 * The project the phone drawer's Project Sessions filter lists: the open session's project, or
 * the draft's while composing one. Null for global sessions and drafts without a listed project.
 */
internal fun HomeFeature.State.drawerSessionProject(): OpenCodeProject? {
    val detail = sessionDetail ?: return null
    detail.session?.let { return SessionListContext.project(it, projects) }
    val draft = detail.draftProject ?: return null
    return projects.firstOrNull { it.id == draft.id }
}
