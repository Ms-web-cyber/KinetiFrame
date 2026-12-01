package com.donnclab.kinetiframe.presentation.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.donnclab.kinetiframe.core.actor.document.LibraryItemKind
import com.donnclab.kinetiframe.library.model.BrowserPosition
import com.donnclab.kinetiframe.presentation.R
import com.donnclab.kinetiframe.presentation.actors.ActorManagerEffect
import com.donnclab.kinetiframe.presentation.actors.ActorManagerIntent
import com.donnclab.kinetiframe.presentation.actors.ActorManagerViewModel
import com.donnclab.kinetiframe.presentation.common.asString
import com.donnclab.kinetiframe.presentation.common.shareFile
import com.donnclab.kinetiframe.presentation.library.HierarchyBrowserIntent
import com.donnclab.kinetiframe.presentation.library.LibraryPickerDialog
import com.donnclab.kinetiframe.presentation.library.packs.PacksTabEffect
import com.donnclab.kinetiframe.presentation.library.packs.PacksTabIntent
import com.donnclab.kinetiframe.presentation.library.packs.PacksTabViewModel
import com.donnclab.kinetiframe.presentation.project.ProjectManagerEffect
import com.donnclab.kinetiframe.presentation.project.ProjectManagerIntent
import com.donnclab.kinetiframe.presentation.project.ProjectManagerViewModel
import com.donnclab.kinetiframe.ui.appViewModel
import kotlinx.coroutines.launch

/**
 * The app's Home destination: one tabbed dashboard (Projects / Packs / Actors, see [HomeScreen]).
 * Sharing, importing and the bundled content go through [HomeActionsViewModel]; this route turns
 * its effects into share sheets and messages.
 */
@Composable
fun HomeRoute(
    refreshToken: Int = 0,
    onOpenProject: (String) -> Unit,
    onOpenPackCreator: (String?) -> Unit = {},
    onOpenExport: (String) -> Unit = {},
    onOpenActor: (String) -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenStoryStudio: () -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val projectModel: ProjectManagerViewModel = appViewModel()
    val actorModel: ActorManagerViewModel = appViewModel()
    val hierarchyModel: com.donnclab.kinetiframe.presentation.library.HierarchyBrowserViewModel = appViewModel()
    val hierarchyState by hierarchyModel.state.collectAsStateWithLifecycle()
    // Home opens on Recent each time the app starts, not on the last filter used (R3-12). Coming
    // back from a project keeps the filter, since this flag survives the trip.
    var openedOnRecent by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!openedOnRecent) {
            openedOnRecent = true
            hierarchyModel.handleIntent(HierarchyBrowserIntent.Browse(HOME_PROJECTS_BROWSER, BrowserPosition()))
        }
    }
    val packModel: PacksTabViewModel = appViewModel()

    val projectState by projectModel.state.collectAsStateWithLifecycle()
    val actorState by actorModel.state.collectAsStateWithLifecycle()
    val packState by packModel.state.collectAsStateWithLifecycle()

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showLibraryImportPicker by remember { mutableStateOf(false) }
    val actions: HomeActionsViewModel = appViewModel()
    val actionsState by actions.state.collectAsStateWithLifecycle()

    if (actionsState.cleanupOffered) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { actions.handleIntent(HomeActionsIntent.DismissCleanup) },
            title = { androidx.compose.material3.Text(stringResource(R.string.home_cleanup_title)) },
            text = {
                androidx.compose.material3.Text(
                    stringResource(R.string.home_cleanup_message),
                )
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    actions.handleIntent(HomeActionsIntent.DismissCleanup)
                }) { androidx.compose.material3.Text(stringResource(R.string.home_cleanup_not_now)) }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    actions.handleIntent(HomeActionsIntent.CleanUp)
                }) { androidx.compose.material3.Text(stringResource(R.string.home_cleanup_confirm)) }
            },
        )
    }

    // Home stays in the back stack while an editor is open, so its ViewModels only ever ran their
    // own `init { reload() }` once -- anything saved in a child screen (a new actor revision, a
    // saved pack, a project) was invisible here until the process restarted. MainActivity bumps
    // [refreshToken] on every pop; re-reading all three lists on that change is cheap next to
    // silently showing the animator stale work. Skipped at 0 so the first composition doesn't
    // duplicate the load each ViewModel already performs on construction.
    LaunchedEffect(refreshToken) {
        if (refreshToken > 0) {
            projectModel.handleIntent(ProjectManagerIntent.Reload)
            actorModel.handleIntent(ActorManagerIntent.Reload)
            packModel.handleIntent(PacksTabIntent.Reload)
        }
    }

    LaunchedEffect(projectModel) {
        projectModel.effect.collect { effect ->
            when (effect) {
                is ProjectManagerEffect.OpenProject -> onOpenProject(effect.projectId)
                is ProjectManagerEffect.ShowError -> snackbar.showSnackbar(effect.message.asString(resources))
            }
        }
    }
    LaunchedEffect(actorModel) {
        actorModel.effect.collect { effect ->
            when (effect) {
                is ActorManagerEffect.OpenActorStudio -> onOpenActor(effect.actorId)
                is ActorManagerEffect.ShowError -> snackbar.showSnackbar(effect.message.asString(resources))
            }
        }
    }
    LaunchedEffect(packModel) {
        packModel.effect.collect { effect ->
            when (effect) {
                is PacksTabEffect.ShowError -> snackbar.showSnackbar(effect.message.asString(resources))
            }
        }
    }

    LaunchedEffect(actions) {
        actions.effect.collect { effect ->
            when (effect) {
                is HomeActionsEffect.Share -> shareFile(context, effect.file, effect.title.asString(resources))

                is HomeActionsEffect.ShowMessage -> snackbar.showSnackbar(effect.message.asString(resources))

                HomeActionsEffect.ProjectsChanged -> projectModel.handleIntent(ProjectManagerIntent.Reload)

                HomeActionsEffect.EverythingChanged -> {
                    projectModel.handleIntent(ProjectManagerIntent.Reload)
                    actorModel.handleIntent(ActorManagerIntent.Reload)
                    packModel.handleIntent(PacksTabIntent.Reload)
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        actions.handleIntent(HomeActionsIntent.ImportArchive { context.contentResolver.openInputStream(uri) })
    }

    // On-disk pack drawings for each Packs-tab card's 2x2 collage, read in place, never copied.
    val packPreviewFiles = remember(packState.previewItems) {
        packState.previewItems.mapValues { (itemId, entries) ->
            entries.map { packModel.packItemFile(itemId, it.file) }
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Box(Modifier.padding(padding)) {
            HomeScreen(
                states = HomeStates(
                    projects = projectState,
                    packs = packState,
                    packPreviewFiles = packPreviewFiles,
                    actors = actorState,
                    hierarchy = hierarchyState,
                ),
                intents = HomeIntents(
                    onProject = projectModel::handleIntent,
                    onPack = packModel::handleIntent,
                    onActor = actorModel::handleIntent,
                    onHierarchy = hierarchyModel::handleIntent,
                ),
                onShareProject = { actions.handleIntent(HomeActionsIntent.ShareProject(it)) },
                onSaveToLibraryProject = { actions.handleIntent(HomeActionsIntent.SaveToLibrary(it)) },
                onExportVideoProject = { project -> onOpenExport(project.projectId) },
                onSharePack = { actions.handleIntent(HomeActionsIntent.SharePack(it)) },
                onImportFromFile = { importLauncher.launch("*/*") },
                onImportFromLibrary = { showLibraryImportPicker = true },
                onOpenPackCreator = onOpenPackCreator,
                detailsPreviewFile = { itemId, entry -> packModel.packItemFile(itemId, entry.file) },
                // The bottom-nav Library tab opens the full browse screen. The Import sheet's
                // "From Library" row opens LibraryPickerDialog to pick a single project instead.
                onBrowseLibrary = onOpenLibrary,
                onSettingsTapped = onOpenSettings,
                onOpenStoryStudio = onOpenStoryStudio,
            )
        }
    }

    if (showLibraryImportPicker) {
        LibraryPickerDialog(
            allowedKinds = setOf(LibraryItemKind.PROJECT),
            onDismiss = { showLibraryImportPicker = false },
            onPick = { item ->
                showLibraryImportPicker = false
                actions.handleIntent(HomeActionsIntent.ImportFromLibrary(item))
            },
        )
    }
}
