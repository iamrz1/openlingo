package dev.openlingo.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.Modifier
import dev.openlingo.app.AppContainer
import dev.openlingo.app.ui.components.AppTabs
import dev.openlingo.app.ui.components.Tab
import dev.openlingo.app.ui.home.HomeScreen
import dev.openlingo.app.ui.home.HomeViewModel
import dev.openlingo.app.ui.lesson.LessonScreen
import dev.openlingo.app.ui.lesson.LessonViewModel
import dev.openlingo.app.ui.review.ReviewScreen
import dev.openlingo.app.ui.review.ReviewViewModel
import dev.openlingo.app.ui.settings.SettingsScreen
import dev.openlingo.app.ui.settings.SettingsViewModel

private const val HOME = "home"
private const val REVIEW = "review"
private const val SETTINGS = "settings"
private const val LESSON = "lesson/{id}"

private fun Tab.route() = when (this) {
    Tab.Learn -> HOME
    Tab.Review -> REVIEW
    Tab.Settings -> SETTINGS
}

private fun NavHostController.openTab(tab: Tab) {
    navigate(tab.route()) {
        // the tabs are top level screens, so going between them does not pile up a back stack
        popUpTo(HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun OpenLingoNav(container: AppContainer) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val dueReviews by container.dueReviews.collectAsStateWithLifecycle()
    val tab = when (entry?.destination?.route) {
        HOME -> Tab.Learn
        REVIEW -> Tab.Review
        SETTINGS -> Tab.Settings
        else -> null
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            NavHost(navController = nav, startDestination = HOME) {
                composable(HOME) {
                    HomeScreen(
                        viewModel = viewModel<HomeViewModel> { HomeViewModel(container) },
                        onOpenLesson = { nav.navigate("lesson/$it") },
                        onOpenSettings = { nav.openTab(Tab.Settings) },
                    )
                }
                composable(REVIEW) {
                    ReviewScreen(
                        viewModel = viewModel<ReviewViewModel> { ReviewViewModel(container) },
                        onPractise = { nav.navigate("lesson/${LessonViewModel.REVIEW_LESSON_ID}") },
                    )
                }
                composable(LESSON) { backStackEntry ->
                    val id = backStackEntry.arguments?.getString("id").orEmpty()
                    LessonScreen(
                        viewModel = viewModel<LessonViewModel>(key = id) { LessonViewModel(container, id) },
                        models = container.models,
                        onOpenSettings = { nav.openTab(Tab.Settings) },
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(SETTINGS) {
                    SettingsScreen(
                        viewModel = viewModel<SettingsViewModel> { SettingsViewModel(container) },
                        models = container.models,
                    )
                }
            }
        }
        if (tab != null) AppTabs(selected = tab, dueReviews = dueReviews, onSelect = nav::openTab)
    }
}
