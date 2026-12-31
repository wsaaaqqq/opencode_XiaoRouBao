package ai.opencode.feature.drawer

import ai.opencode.core.sharing.shared
import ai.opencode.core.store.PresentationAction
import ai.opencode.core.store.StoreOf
import ai.opencode.core.store.observe
import ai.opencode.core.store.scope
import ai.opencode.feature.composer.modelpicker.filtered
import ai.opencode.feature.session.FolderBrowserFeature
import ai.opencode.feature.session.ProjectPickerSheet
import ai.opencode.server.ServerSharedKeys
import ai.opencode.server.model.OpenCodeProject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

/** The Project sheet for New Session's drag-up default/temporary project choices. */
@Composable
internal fun DrawerProjectPickerHost(store: StoreOf<HomeFeature.State, HomeFeature.Action>) {
    val picker by store.observe { it.drawerProjectPicker }
    val shown = picker ?: return
    DrawerProjectPickerSheet(store, shown)
}

@Composable
private fun DrawerProjectPickerSheet(
    store: StoreOf<HomeFeature.State, HomeFeature.Action>,
    picker: DrawerProjectPicker,
) {
    val server by store.observe { it.server }
    val projects by store.observe { it.projects }
    val defaults by remember { shared(ServerSharedKeys.defaultProjectByServer).flow }.collectAsState()
    val defaultDirectory = defaults[server.persistenceID]
    val folderBrowser = remember(store) {
        var last = store.state.drawerProjectFolderBrowser ?: FolderBrowserFeature.State(server = store.state.server)
        store.scope<HomeFeature.State, HomeFeature.Action, FolderBrowserFeature.State, FolderBrowserFeature.Action>(
            state = { state -> (state.drawerProjectFolderBrowser ?: last).also { last = it } },
            action = { action -> HomeFeature.Action.DrawerProjectFolderBrowser(PresentationAction.Presented(action)) },
        )
    }
    val uniqueProjects = remember(projects) {
        val directories = HashSet<String>()
        projects.filter { directories.add(it.directory) }
    }
    val filtered = remember(uniqueProjects, picker.filter) {
        uniqueProjects.filtered(picker.filter) { listOf(it.name, it.directory) }
    }
    val defaultProject = remember(projects, defaultDirectory) {
        defaultDirectory?.let { directory ->
            projects.firstOrNull { it.directory == directory } ?: OpenCodeProject.folder(directory, projects)
        }
    }
    ProjectPickerSheet(
        projects = filtered,
        draftProject = defaultProject,
        projectFilter = picker.filter,
        onProjectFilterChange = { store.send(HomeFeature.Action.DrawerProjectPickerFilterChanged(it)) },
        onProjectPicked = { store.send(HomeFeature.Action.DrawerProjectPicked(it.directory)) },
        onCancel = { store.send(HomeFeature.Action.DrawerProjectPickerDismissed) },
        folderBrowser = folderBrowser,
    )
}
