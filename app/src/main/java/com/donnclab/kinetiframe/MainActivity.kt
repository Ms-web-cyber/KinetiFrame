package com.donnclab.kinetiframe

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.donnclab.kinetiframe.core.actor.document.LibraryScope
import com.donnclab.kinetiframe.core.actor.document.PerformanceDocument
import com.donnclab.kinetiframe.designsystem.theme.KinetiFrameTheme
import com.donnclab.kinetiframe.navigation.ActorStudioKey
import com.donnclab.kinetiframe.navigation.EditorKey
import com.donnclab.kinetiframe.navigation.ExitConfirmationDialog
import com.donnclab.kinetiframe.navigation.ExportKey
import com.donnclab.kinetiframe.navigation.LibraryKey
import com.donnclab.kinetiframe.navigation.PackCreatorKey
import com.donnclab.kinetiframe.navigation.ProjectGalleryKey
import com.donnclab.kinetiframe.navigation.SettingsKey
import com.donnclab.kinetiframe.navigation.StoryStudioKey
import com.donnclab.kinetiframe.preferences.model.AppTheme
import com.donnclab.kinetiframe.preferences.model.StudioOrientation
import com.donnclab.kinetiframe.presentation.actors.ActorStudioTarget
import com.donnclab.kinetiframe.presentation.common.AppRootFrame
import com.donnclab.kinetiframe.presentation.common.BottomNavDestination
import com.donnclab.kinetiframe.presentation.common.LocalAppPreferences
import com.donnclab.kinetiframe.presentation.common.LocalRememberPenColour
import com.donnclab.kinetiframe.presentation.common.LocalShowMenuLabels
import com.donnclab.kinetiframe.presentation.export.ExportRoute
import com.donnclab.kinetiframe.presentation.home.HomeRoute
import com.donnclab.kinetiframe.presentation.library.LibraryOpenTarget
import com.donnclab.kinetiframe.presentation.library.LibraryRoute
import com.donnclab.kinetiframe.presentation.library.packs.PackCreatorRoute
import com.donnclab.kinetiframe.presentation.settings.SettingsIntent
import com.donnclab.kinetiframe.presentation.settings.SettingsScreen
import com.donnclab.kinetiframe.presentation.settings.SettingsViewModel
import com.donnclab.kinetiframe.presentation.storystudio.StoryStudioRoute
import com.donnclab.kinetiframe.presentation.studio.EditorScreen
import com.donnclab.kinetiframe.presentation.studio.actorstudio.ActorStudioScreen
import com.donnclab.kinetiframe.presentation.studio.color.ScreenColorPickerHost
import com.donnclab.kinetiframe.ui.LocalViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as KinetiFrameApplication).container
        val viewModels = appViewModelFactory(container)
        setContent {
            val settings: SettingsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(factory = viewModels)
            val settingsState by settings.state.collectAsStateWithLifecycle()
            val preferences = settingsState.preferences
            // Stable, so providing it never recomposes the whole app.
            val rememberPenColour: (Int) -> Unit = remember(settings) {
                { argb -> settings.handleIntent(SettingsIntent.PenColour(argb)) }
            }
            val dark = when (preferences.theme) {
                AppTheme.SYSTEM -> isSystemInDarkTheme()
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
            }
            CompositionLocalProvider(
                LocalAppPreferences provides preferences,
                LocalRememberPenColour provides rememberPenColour,
                LocalViewModelFactory provides viewModels,
                LocalShowMenuLabels provides preferences.showMenuLabels,
            ) {
                KinetiFrameTheme(darkTheme = dark, dynamicColor = false) {
                    ScreenColorPickerHost {
                        Surface(
                            modifier = Modifier.fillMaxSize().background(
                                MaterialTheme.colorScheme.background,
                            ).windowInsetsPadding(WindowInsets.safeDrawing),
                            color = MaterialTheme.colorScheme.background,
                        ) {
                            val backStack = rememberNavBackStack(ProjectGalleryKey)
                            var confirmExit by androidx.compose.runtime.saveable.rememberSaveable {
                                mutableStateOf(false)
                            }
                            BackHandler(enabled = backStack.size == 1) { confirmExit = true }
                            if (confirmExit) {
                                ExitConfirmationDialog(onDismiss = {
                                    confirmExit = false
                                }, onExit = { finish() })
                            }
                            var returnedPerformance by remember {
                                mutableStateOf<PerformanceDocument?>(null)
                            }

                            /**
                             * Bumped every time a destination is popped, so Home can refresh the lists it
                             * loaded once when its entry was created. Home sits in the back stack the whole
                             * time an editor is open, so its ViewModels' `init { reload() }` never runs
                             * again -- an actor, pack or project saved in a child screen simply never
                             * appeared until the app was restarted. Hoisted here, next to
                             * [returnedPerformance], because MainActivity owns the back stack and is the
                             * only place that knows a pop happened.
                             */
                            var homeRefreshToken by remember { mutableIntStateOf(0) }
                            val goBack: () -> Unit = {
                                if (backStack.size >
                                    1
                                ) {
                                    backStack.removeLastOrNull()
                                    homeRefreshToken++
                                }
                            }
                            val goHome: () -> Unit = {
                                while (backStack.size >
                                    1
                                ) {
                                    backStack.removeLastOrNull()
                                }
                                homeRefreshToken++
                            }

                            val studio = backStack.lastOrNull().let {
                                it is EditorKey || it is ActorStudioKey ||
                                    it is PackCreatorKey
                            }
                            SideEffect {
                                if (!settingsState.loading) {
                                    // The app follows the phone's orientation. Only the studios
                                    // honour an animator's explicit choice to lock one.
                                    requestedOrientation =
                                        if (!studio) {
                                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                        } else {
                                            preferences.orientation.activityOrientation()
                                        }
                                }
                                WindowCompat.getInsetsController(window, window.decorView).apply {
                                    isAppearanceLightStatusBars = !dark
                                    isAppearanceLightNavigationBars = !dark
                                    systemBarsBehavior =
                                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                    if (studio && preferences.hideSystemBars) {
                                        hide(WindowInsetsCompat.Type.systemBars())
                                    } else {
                                        show(WindowInsetsCompat.Type.systemBars())
                                    }
                                }
                            }

                            // Studio orientation is independent of export geometry.

                            NavDisplay(
                                backStack = backStack,
                                onBack = goBack,
                                // WHY this list is spelled out rather than left to default: NavDisplay's
                                // default is `listOf(rememberSaveableStateHolderNavEntryDecorator())`
                                // ONLY -- ViewModel scoping is deliberately opt-in and ships in a separate
                                // artifact (lifecycle-viewmodel-navigation3). Without
                                // rememberViewModelStoreNavEntryDecorator, LocalViewModelStoreOwner inside
                                // every entry resolves to this *Activity*, so a `viewModel()` call is
                                // stored process-wide: the StudioViewModel built for an actor sketch was
                                // handed straight back to the next project opened (same class, same
                                // default key, same owner -> the factory never even ran, so the project's
                                // own document and cache directories were silently discarded and the
                                // actor's canvas persisted until the Activity died -- i.e. until an app
                                // restart). It also meant StudioViewModel.onCleared() never fired on
                                // leaving a screen, so the animation engine kept running and pooled
                                // bitmaps/audio/video handles were never released. Scoping stores to the
                                // NavEntry gives every destination its own store, cleared on pop.
                                // Restating the saveable-state-holder default is required: passing this
                                // parameter replaces the default list rather than adding to it.
                                entryDecorators = listOf(
                                    rememberSaveableStateHolderNavEntryDecorator(),
                                    rememberViewModelStoreNavEntryDecorator(),
                                ),
                                entryProvider = entryProvider {
                                    entry<ProjectGalleryKey> {
                                        // Home is one tabbed dashboard for projects, packs and actors.
                                        AppRootFrame(BottomNavDestination.HOME, { destination ->
                                            when (destination) {
                                                BottomNavDestination.HOME -> Unit
                                                BottomNavDestination.LIBRARY -> backStack.add(LibraryKey)
                                                BottomNavDestination.SETTINGS -> backStack.add(SettingsKey)
                                            }
                                        }) {
                                            HomeRoute(
                                                refreshToken = homeRefreshToken,
                                                onOpenProject = { projectId -> backStack.add(EditorKey(projectId)) },
                                                onOpenPackCreator = { itemId ->
                                                    backStack.add(PackCreatorKey(editItemId = itemId))
                                                },
                                                onOpenExport = { projectId -> backStack.add(ExportKey(projectId)) },
                                                onOpenActor = { actorId -> backStack.add(ActorStudioKey(actorId)) },
                                                onOpenLibrary = { backStack.add(LibraryKey) },
                                                onOpenSettings = { backStack.add(SettingsKey) },
                                                onOpenStoryStudio = { backStack.add(StoryStudioKey) },
                                            )
                                        }
                                    }
                                    entry<StoryStudioKey> {
                                        StoryStudioRoute(
                                            onBack = goBack,
                                            onOpenProject = { projectId -> backStack.add(EditorKey(projectId)) },
                                        )
                                    }
                                    entry<LibraryKey> {
                                        // Top-level destinations share one bottom nav (AppBottomNavBar),
                                        // or a rail on wider windows. Home pops the back stack instead
                                        // of stacking another copy.
                                        val libraryNavigate: (BottomNavDestination) -> Unit = { destination ->
                                            when (destination) {
                                                BottomNavDestination.HOME -> goBack()
                                                BottomNavDestination.SETTINGS -> backStack.add(SettingsKey)
                                                BottomNavDestination.LIBRARY -> Unit
                                            }
                                        }
                                        AppRootFrame(BottomNavDestination.LIBRARY, libraryNavigate) {
                                            LibraryRoute(onEditPack = { item ->
                                                backStack.add(
                                                    PackCreatorKey(
                                                        editItemId = item.libraryItemId,
                                                        editScope = item.scope.name,
                                                        sourceProjectId = item.sourceProjectId,
                                                    ),
                                                )
                                            }, onOpenDocument = { target ->
                                                when (target) {
                                                    is LibraryOpenTarget.Project -> backStack.add(
                                                        EditorKey(target.id),
                                                    )

                                                    is LibraryOpenTarget.Actor -> backStack.add(
                                                        ActorStudioKey(target.id),
                                                    )
                                                }
                                            }, onNavigate = libraryNavigate)
                                        }
                                    }
                                    entry<SettingsKey> {
                                        val settingsNavigate: (BottomNavDestination) -> Unit = { destination ->
                                            goHome()
                                            when (destination) {
                                                BottomNavDestination.HOME -> Unit
                                                BottomNavDestination.LIBRARY -> backStack.add(LibraryKey)
                                                BottomNavDestination.SETTINGS -> backStack.add(SettingsKey)
                                            }
                                        }
                                        AppRootFrame(BottomNavDestination.SETTINGS, settingsNavigate) {
                                            SettingsScreen(
                                                settingsState,
                                                settings::handleIntent,
                                                goBack,
                                                onShareDiagnostics = { shareDiagnostics(this@MainActivity) },
                                                onNavigate = settingsNavigate,
                                            )
                                        }
                                    }
                                    entry<ExportKey> { key ->
                                        ExportRoute(key.projectId, onExit = goBack)
                                    }
                                    entry<PackCreatorKey> { key ->
                                        PackCreatorRoute(
                                            onExit = goBack,
                                            editingItemId = key.editItemId,
                                            editingScope = LibraryScope.valueOf(
                                                key.editScope,
                                            ),
                                            sourceProjectId = key.sourceProjectId,
                                            onHome = goHome,
                                        )
                                    }
                                    entry<EditorKey> { key ->
                                        EditorScreen(
                                            projectId = key.projectId,
                                            returnedPerformance = returnedPerformance,
                                            onBackClick = goBack,
                                            onSettingsClick = { backStack.add(SettingsKey) },
                                            onHomeClick = goHome,
                                            onExport = key.projectId?.let { id -> { backStack.add(ExportKey(id)) } },
                                            onReturnedPerformanceConsumed = { returnedPerformance = null },
                                            onCreatePerformance = { actorId, projectId ->
                                                backStack.add(ActorStudioKey(actorId, projectId))
                                            },
                                            onEditPerformance = { placement, projectId ->
                                                backStack.add(
                                                    ActorStudioKey(
                                                        placement.actorId,
                                                        projectId,
                                                        placement.performanceId,
                                                        placement.placementId,
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                    entry<ActorStudioKey> { key ->
                                        ActorStudioScreen(
                                            target = ActorStudioTarget(
                                                actorId = key.actorId,
                                                projectId = key.projectId,
                                                performanceId = key.performanceId,
                                                returnPlacementId = key.returnPlacementId,
                                            ),
                                            onExit = goBack,
                                            onPerformanceSaved = { returnedPerformance = it },
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun StudioOrientation.activityOrientation(): Int = when (this) {
    StudioOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    StudioOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    StudioOrientation.DEVICE -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}
