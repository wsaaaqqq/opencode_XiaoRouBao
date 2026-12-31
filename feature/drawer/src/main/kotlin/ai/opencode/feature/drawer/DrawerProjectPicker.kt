package ai.opencode.feature.drawer

import ai.opencode.core.sharing.shared
import ai.opencode.core.store.PresentationAction
import ai.opencode.core.store.Reduced
import ai.opencode.feature.session.FolderBrowserFeature
import ai.opencode.server.ServerSharedKeys
import ai.opencode.server.model.OpenCodeProject

/**
 * The project picker opened from New Session's drag-up options. Each pick saves the server's
 * default project; [purpose] decides whether it also opens a new session draft.
 */
enum class DrawerProjectPickerPurpose { DefaultClick, Temporary, SetDefault }

data class DrawerProjectPicker(
    val purpose: DrawerProjectPickerPurpose,
    val filter: String = "",
) {
    val opensSession: Boolean get() = purpose != DrawerProjectPickerPurpose.SetDefault
}

/** Directory of the server's saved default project, if any. */
internal fun HomeFeature.State.defaultProjectDirectory(): String? =
    shared(ServerSharedKeys.defaultProjectByServer).value[server.persistenceID]?.takeIf { it.isNotBlank() }

/** The saved default project resolved against the current list, or a folder project when unlisted. */
internal fun HomeFeature.State.defaultProject(): OpenCodeProject? =
    defaultProjectDirectory()?.let { directory ->
        projects.firstOrNull { it.directory == directory } ?: OpenCodeProject.folder(directory, projects)
    }

internal fun HomeFeature.State.savingDefaultProject(directory: String): HomeFeature.State {
    val key = shared(ServerSharedKeys.defaultProjectByServer)
    if (key.value[server.persistenceID] == directory) return this
    key.update { it + (server.persistenceID to directory) }
    return this
}

private fun HomeFeature.State.openingDrawerProjectPicker(purpose: DrawerProjectPickerPurpose): HomeFeature.State =
    copy(
        drawerProjectPicker = DrawerProjectPicker(purpose = purpose),
        drawerProjectFolderBrowser = FolderBrowserFeature.State(server = server),
    )

internal fun HomeFeature.reduceNewSession(state: HomeFeature.State, action: HomeFeature.Action): Reduced<HomeFeature.State, HomeFeature.Action>? = when (action) {
    HomeFeature.Action.NewSessionTapped -> newSessionFromDrawer(state, DrawerProjectPickerPurpose.DefaultClick)
    HomeFeature.Action.NewSessionTemporaryTapped -> newSessionFromDrawer(state, DrawerProjectPickerPurpose.Temporary)
    HomeFeature.Action.NewSessionDefaultProjectTapped ->
        if (state.connectionStatus == HomeConnectionFeature.State.ConnectionStatus.disconnected) {
            Reduced(state)
        } else {
            Reduced(state.openingDrawerProjectPicker(DrawerProjectPickerPurpose.SetDefault))
        }
    is HomeFeature.Action.DrawerProjectPickerFilterChanged -> {
        val picker = state.drawerProjectPicker ?: return Reduced(state)
        Reduced(state.copy(drawerProjectPicker = picker.copy(filter = action.text)))
    }
    HomeFeature.Action.DrawerProjectPickerDismissed ->
        Reduced(state.copy(drawerProjectPicker = null, drawerProjectFolderBrowser = null))
    is HomeFeature.Action.DrawerProjectPicked -> reduceDrawerProjectPicked(state, action.directory)
    is HomeFeature.Action.DrawerProjectFolderBrowser -> {
        val delegate = ((action.action as? PresentationAction.Presented)?.action as? FolderBrowserFeature.Action.Delegate)?.delegate
        if (delegate is FolderBrowserFeature.Delegate.Selected) {
            reduceDrawerProjectPicked(state, delegate.directory)
        } else {
            Reduced(state)
        }
    }
    else -> null
}

private fun newSessionFromDrawer(state: HomeFeature.State, purpose: DrawerProjectPickerPurpose): Reduced<HomeFeature.State, HomeFeature.Action> {
    if (state.connectionStatus == HomeConnectionFeature.State.ConnectionStatus.disconnected) return Reduced(state)
    val directory = if (purpose == DrawerProjectPickerPurpose.Temporary) {
        state.defaultProjectDirectory()
    } else {
        state.drawerSessionProject()?.directory ?: state.defaultProjectDirectory()
    }
    if (directory != null) {
        val reason = if (purpose == DrawerProjectPickerPurpose.Temporary) {
            "you tapped Temporary New Session"
        } else {
            "you tapped New Session"
        }
        return Reduced(state.leavingCatchUp().openingDraft(directory = directory, reason = reason))
    }
    return Reduced(state.openingDrawerProjectPicker(purpose))
}

private fun reduceDrawerProjectPicked(state: HomeFeature.State, directory: String): Reduced<HomeFeature.State, HomeFeature.Action> {
    val picker = state.drawerProjectPicker ?: return Reduced(state)
    var s = state.savingDefaultProject(directory).copy(
        drawerProjectPicker = null,
        drawerProjectFolderBrowser = null,
    )
    if (picker.opensSession) {
        val reason = when (picker.purpose) {
            DrawerProjectPickerPurpose.Temporary -> "you tapped Temporary New Session"
            else -> "you tapped New Session"
        }
        s = s.leavingCatchUp().openingDraft(directory = directory, reason = reason)
    }
    return Reduced(s)
}
