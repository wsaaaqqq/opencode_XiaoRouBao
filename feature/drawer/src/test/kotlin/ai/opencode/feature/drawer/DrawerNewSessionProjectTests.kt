package ai.opencode.feature.drawer

import ai.opencode.core.store.PresentationAction
import ai.opencode.core.testing.TestIsolationRule
import ai.opencode.feature.drawer.HomeFeature.Action
import ai.opencode.feature.drawer.HomeFeatureTestSupport.Harness
import ai.opencode.feature.drawer.HomeFeatureTestSupport.homeTest
import ai.opencode.feature.drawer.HomeFeatureTestSupport.snapshot
import ai.opencode.feature.session.FolderBrowserFeature
import ai.opencode.feature.session.SessionFeature
import ai.opencode.feature.session.isDraft
import ai.opencode.server.OpenCodeServer
import ai.opencode.server.ServerSharedKeys
import ai.opencode.server.model.OpenCodeProject
import ai.opencode.server.model.OpenCodeSession
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DrawerNewSessionProjectTests {
    @get:Rule val isolation = TestIsolationRule()

    private val server = OpenCodeServer(url = "http://localhost:9", username = "", password = "")
    private val noPC = OpenCodeProject(id = "p_nopc", name = "NoPC", directory = "/work/nopc")
    private val jj = OpenCodeProject(id = "p_jj", name = "jj", directory = "/work/jj")

    private fun Harness.homeWithProject(
        project: OpenCodeProject,
        projects: List<OpenCodeProject> = listOf(noPC, jj),
    ): HomeFeature.State = state {
        val session = OpenCodeSession(
            id = "ses_current",
            serverTitle = "Current work",
            projectID = project.id,
            directory = project.directory,
            updatedAt = Instant.EPOCH,
        )
        HomeFeature.State(server, snapshot(listOf(session), projects = projects))
            .openingDetail(session, cachedItems = emptyList())
    }

    private fun Harness.relaxedStore(state: HomeFeature.State) =
        store(state) {}.also { it.exhaustive = false }

    @Test
    fun defaultTapUsesTheCurrentProjectsNotTheSavedDefault() = homeTest { h ->
        h.setShared(ServerSharedKeys.defaultProjectByServer, mapOf(server.persistenceID to jj.directory))
        val store = h.relaxedStore(h.homeWithProject(noPC))

        store.send(Action.NewSessionTapped)

        assertTrue(store.state.sessionDetail?.isDraft == true)
        assertEquals(noPC.directory, store.state.sessionDetail?.draftProject?.directory)
        assertNull(store.state.drawerProjectPicker)
        h.skipInFlightEffects()
    }

    @Test
    fun temporaryWithoutADefaultPromptsThenSavesAndOpensTheProject() = homeTest { h ->
        val store = h.relaxedStore(h.homeWithProject(noPC))

        store.send(Action.NewSessionTemporaryTapped)
        assertNotNull(store.state.drawerProjectPicker)
        assertEquals(DrawerProjectPickerPurpose.Temporary, store.state.drawerProjectPicker?.purpose)

        store.send(Action.DrawerProjectPicked(jj.directory))

        assertNull(store.state.drawerProjectPicker)
        assertEquals(mapOf(server.persistenceID to jj.directory), h.shared(ServerSharedKeys.defaultProjectByServer))
        assertEquals(jj.directory, store.state.sessionDetail?.draftProject?.directory)
        h.skipInFlightEffects()
    }

    @Test
    fun laterTemporaryUsesTheSavedDefaultDirectly() = homeTest { h ->
        h.setShared(ServerSharedKeys.defaultProjectByServer, mapOf(server.persistenceID to jj.directory))
        val store = h.relaxedStore(h.homeWithProject(noPC))

        store.send(Action.NewSessionTemporaryTapped)

        assertNull(store.state.drawerProjectPicker)
        assertEquals(jj.directory, store.state.sessionDetail?.draftProject?.directory)
        h.skipInFlightEffects()
    }

    @Test
    fun defaultProjectChoiceOnlyChangesTheSavedDefault() = homeTest { h ->
        h.setShared(ServerSharedKeys.defaultProjectByServer, mapOf(server.persistenceID to noPC.directory))
        val store = h.relaxedStore(h.homeWithProject(noPC))
        val before = store.state.sessionDetail?.navigationID

        store.send(Action.NewSessionDefaultProjectTapped)
        assertNotNull(store.state.drawerProjectPicker)
        assertFalse(store.state.drawerProjectPicker!!.opensSession)

        store.send(Action.DrawerProjectPicked(jj.directory))

        assertNull(store.state.drawerProjectPicker)
        assertEquals(jj.directory, h.shared(ServerSharedKeys.defaultProjectByServer)[server.persistenceID])
        assertEquals("changing the default does not open a new session", before, store.state.sessionDetail?.navigationID)
        assertEquals(noPC.directory, store.state.sessionDetail?.session?.directory)
        h.skipInFlightEffects()
    }

    @Test
    fun folderBrowserSelectionPicksTheFolderAsDefault() = homeTest { h ->
        val folder = "/work/from-folder"
        val store = h.relaxedStore(h.homeWithProject(noPC))

        store.send(Action.NewSessionDefaultProjectTapped)
        store.send(
            Action.DrawerProjectFolderBrowser(
                PresentationAction.Presented(
                    FolderBrowserFeature.Action.Delegate(FolderBrowserFeature.Delegate.Selected(folder)),
                ),
            ),
        )

        assertNull(store.state.drawerProjectPicker)
        assertEquals(folder, h.shared(ServerSharedKeys.defaultProjectByServer)[server.persistenceID])
        h.skipInFlightEffects()
    }

    @Test
    fun dismissingThePickerLeavesTheDefaultUnchanged() = homeTest { h ->
        h.setShared(ServerSharedKeys.defaultProjectByServer, mapOf(server.persistenceID to noPC.directory))
        val store = h.relaxedStore(h.homeWithProject(noPC))

        store.send(Action.NewSessionDefaultProjectTapped)
        store.send(Action.DrawerProjectPickerDismissed)

        assertNull(store.state.drawerProjectPicker)
        assertEquals(noPC.directory, h.shared(ServerSharedKeys.defaultProjectByServer)[server.persistenceID])
        h.skipInFlightEffects()
    }
}
