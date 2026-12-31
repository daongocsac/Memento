package com.example.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AppContainer
import com.example.ui.screens.backup.BackupRestoreScreen
import com.example.ui.screens.backup.BackupRestoreViewModel
import com.example.ui.screens.calendar.CalendarScreen
import com.example.ui.screens.calendar.CalendarViewModel
import com.example.ui.screens.detail.EventDetailScreen
import com.example.ui.screens.detail.EventDetailViewModel
import com.example.ui.screens.editorial.EditorialStudioScreen
import com.example.ui.screens.editorial.EditorialStudioViewModel
import com.example.ui.screens.editorial.PublicationLibraryScreen
import com.example.ui.screens.editor.EventEditorScreen
import com.example.ui.screens.editor.EventEditorViewModel
import com.example.ui.screens.journal.JournalScreen
import com.example.ui.screens.journal.JournalViewModel
import com.example.ui.screens.search.SearchScreen
import com.example.ui.screens.search.SearchViewModel
import com.example.ui.screens.settings.CategoryManagementScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel

object MementoRoutes {
    const val JOURNAL = "journal"
    const val CALENDAR = "calendar"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val CATEGORY_MANAGEMENT = "category_management"
    const val BACKUP_RESTORE = "backup_restore"
    const val EVENT_DETAIL = "event_detail/{eventId}"
    const val EVENT_EDITOR = "event_editor?eventId={eventId}&initialDate={initialDate}"
    const val EDITORIAL_STUDIO = "editorial_studio/{eventId}?projectId={projectId}"
    const val PUBLICATION_LIBRARY = "publication_library"

    fun eventDetail(eventId: Long): String = "event_detail/$eventId"

    fun editorialStudio(eventId: Long, projectId: String? = null): String {
        val pid = projectId.orEmpty()
        return "editorial_studio/$eventId?projectId=$pid"
    }

    fun eventEditor(eventId: Long? = null, initialDateMillis: Long? = null): String {
        val eid = eventId ?: -1L
        val date = initialDateMillis ?: -1L
        return "event_editor?eventId=$eid&initialDate=$date"
    }
}

enum class TopLevelDestination(
    val route: String,
    val labelVi: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    JOURNAL(
        route = MementoRoutes.JOURNAL,
        labelVi = "Nhật ký",
        selectedIcon = Icons.Rounded.AutoStories,
        unselectedIcon = Icons.Outlined.AutoStories,
        testTag = "nav_journal"
    ),
    CALENDAR(
        route = MementoRoutes.CALENDAR,
        labelVi = "Lịch",
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_calendar"
    ),
    SEARCH(
        route = MementoRoutes.SEARCH,
        labelVi = "Tìm kiếm",
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search,
        testTag = "nav_search"
    ),
    SETTINGS(
        route = MementoRoutes.SETTINGS,
        labelVi = "Cài đặt",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
}

@Composable
fun MementoAppShell(
    appContainer: AppContainer,
    onRouteChanged: (String?) -> Unit = {},
    onSuppressNextAutoLock: () -> Unit = {},
    onLockAppNow: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    LaunchedEffect(currentRoute) {
        onRouteChanged(currentRoute)
    }

    val showTopLevelChrome = TopLevelDestination.entries.any { it.route == currentRoute }

    fun navigateTopLevel(dest: TopLevelDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showTopLevelChrome && useNavigationRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    TopLevelDestination.entries.forEach { dest ->
                        val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.labelVi
                                )
                            },
                            label = {
                                Text(
                                    text = dest.labelVi,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                }
                VerticalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showTopLevelChrome && !useNavigationRail) {
                        Column {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                TopLevelDestination.entries.forEach { dest ->
                                    val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.labelVi
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.labelVi,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = MementoRoutes.JOURNAL,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                    enterTransition = { fadeIn(animationSpec = tween(220)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None }
                ) {
                    composable(MementoRoutes.JOURNAL) {
                        val vm: JournalViewModel = viewModel(
                            factory = JournalViewModel.Factory(appContainer.repository, appContainer.preferences)
                        )
                        JournalScreen(
                            viewModel = vm,
                            onAddEventClick = {
                                navController.navigate(MementoRoutes.eventEditor())
                            },
                            onEventClick = { eventId ->
                                navController.navigate(MementoRoutes.eventDetail(eventId))
                            },
                            onOpenSearchClick = {
                                navigateTopLevel(TopLevelDestination.SEARCH)
                            }
                        )
                    }

                    composable(MementoRoutes.CALENDAR) {
                        val vm: CalendarViewModel = viewModel(
                            factory = CalendarViewModel.Factory(appContainer.repository)
                        )
                        CalendarScreen(
                            viewModel = vm,
                            onEventClick = { eventId ->
                                navController.navigate(MementoRoutes.eventDetail(eventId))
                            },
                            onAddEventForDate = { selectedDateMillis ->
                                navController.navigate(
                                    MementoRoutes.eventEditor(initialDateMillis = selectedDateMillis)
                                )
                            }
                        )
                    }

                    composable(MementoRoutes.SEARCH) {
                        val vm: SearchViewModel = viewModel(
                            factory = SearchViewModel.Factory(appContainer.repository)
                        )
                        SearchScreen(
                            viewModel = vm,
                            onEventClick = { eventId ->
                                navController.navigate(MementoRoutes.eventDetail(eventId))
                            }
                        )
                    }

                    composable(MementoRoutes.SETTINGS) {
                        val vm: SettingsViewModel = viewModel(
                            factory = SettingsViewModel.Factory(
                                repository = appContainer.repository,
                                preferences = appContainer.preferences
                            )
                        )
                        SettingsScreen(
                            viewModel = vm,
                            onOpenCategoryManagement = {
                                navController.navigate(MementoRoutes.CATEGORY_MANAGEMENT)
                            },
                            onOpenBackupRestore = {
                                navController.navigate(MementoRoutes.BACKUP_RESTORE)
                            },
                            onOpenPublicationLibrary = {
                                navController.navigate(MementoRoutes.PUBLICATION_LIBRARY)
                            },
                            onLockAppNow = onLockAppNow
                        )
                    }

                    composable(MementoRoutes.CATEGORY_MANAGEMENT) {
                        val vm: SettingsViewModel = viewModel(
                            factory = SettingsViewModel.Factory(
                                repository = appContainer.repository,
                                preferences = appContainer.preferences
                            )
                        )
                        CategoryManagementScreen(
                            viewModel = vm,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(MementoRoutes.BACKUP_RESTORE) {
                        val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
                        val vm: BackupRestoreViewModel = viewModel(
                            factory = BackupRestoreViewModel.Factory(
                                appContext = context,
                                repository = appContainer.repository,
                                preferences = appContainer.preferences,
                                backupRestoreManager = appContainer.backupRestoreManager,
                                monthlyBackupScheduler = appContainer.monthlyBackupScheduler
                            )
                        )
                        BackupRestoreScreen(
                            viewModel = vm,
                            onSuppressNextAutoLock = onSuppressNextAutoLock,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = MementoRoutes.EVENT_DETAIL,
                        arguments = listOf(
                            navArgument("eventId") { type = NavType.LongType }
                        )
                    ) { backStackEntry ->
                        val eventId = backStackEntry.arguments?.getLong("eventId") ?: -1L
                        val vm: EventDetailViewModel = viewModel(
                            factory = EventDetailViewModel.Factory(
                                repository = appContainer.repository,
                                eventId = eventId,
                                preferences = appContainer.preferences
                            )
                        )
                        EventDetailScreen(
                            viewModel = vm,
                            onSuppressNextAutoLock = onSuppressNextAutoLock,
                            onNavigateBack = { navController.popBackStack() },
                            onEditClick = { id ->
                                navController.navigate(MementoRoutes.eventEditor(eventId = id))
                            },
                            onPublishMagazineClick = { id ->
                                navController.navigate(MementoRoutes.editorialStudio(eventId = id))
                            }
                        )
                    }

                    composable(
                        route = MementoRoutes.EDITORIAL_STUDIO,
                        arguments = listOf(
                            navArgument("eventId") { type = NavType.LongType },
                            navArgument("projectId") {
                                type = NavType.StringType
                                defaultValue = ""
                            }
                        )
                    ) { backStackEntry ->
                        val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
                        val eventId = backStackEntry.arguments?.getLong("eventId") ?: -1L
                        val rawPid = backStackEntry.arguments?.getString("projectId").orEmpty()
                        val vm: EditorialStudioViewModel = viewModel(
                            factory = EditorialStudioViewModel.Factory(
                                appContext = context,
                                repository = appContainer.repository,
                                publicationManager = appContainer.publicationManager,
                                eventId = eventId,
                                projectId = rawPid.takeIf { it.isNotBlank() }
                            )
                        )
                        EditorialStudioScreen(
                            viewModel = vm,
                            onSuppressNextAutoLock = onSuppressNextAutoLock,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(MementoRoutes.PUBLICATION_LIBRARY) {
                        PublicationLibraryScreen(
                            publicationManager = appContainer.publicationManager,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenProject = { eventId, projectId ->
                                navController.navigate(MementoRoutes.editorialStudio(eventId, projectId))
                            }
                        )
                    }

                    composable(
                        route = MementoRoutes.EVENT_EDITOR,
                        arguments = listOf(
                            navArgument("eventId") {
                                type = NavType.LongType
                                defaultValue = -1L
                            },
                            navArgument("initialDate") {
                                type = NavType.LongType
                                defaultValue = -1L
                            }
                        )
                    ) { backStackEntry ->
                        val rawEventId = backStackEntry.arguments?.getLong("eventId") ?: -1L
                        val rawDate = backStackEntry.arguments?.getLong("initialDate") ?: -1L
                        val vm: EventEditorViewModel = viewModel(
                            factory = EventEditorViewModel.Factory(
                                repository = appContainer.repository,
                                eventId = rawEventId.takeIf { it > 0L },
                                initialDateMillis = rawDate.takeIf { it != -1L },
                                preferences = appContainer.preferences
                            )
                        )
                        EventEditorScreen(
                            viewModel = vm,
                            onSuppressNextAutoLock = onSuppressNextAutoLock,
                            onNavigateBack = { navController.popBackStack() },
                            onSaved = { navController.popBackStack() },
                            onDeleted = {
                                if (!navController.popBackStack(MementoRoutes.EVENT_DETAIL, inclusive = true)) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
