package dev.openlingo.app.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.openlingo.app.AppContainer
import dev.openlingo.app.ui.home.HomeScreen
import dev.openlingo.app.ui.home.HomeViewModel
import dev.openlingo.app.ui.lesson.LessonScreen
import dev.openlingo.app.ui.lesson.LessonViewModel
import dev.openlingo.app.ui.settings.SettingsScreen
import dev.openlingo.app.ui.settings.SettingsViewModel

private const val HOME = "home"
private const val SETTINGS = "settings"
private const val LESSON = "lesson/{id}"

@Composable
fun OpenLingoNav(container: AppContainer) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = HOME) {
        composable(HOME) {
            HomeScreen(
                viewModel = viewModel<HomeViewModel> { HomeViewModel(container) },
                onOpenLesson = { nav.navigate("lesson/$it") },
                onOpenSettings = { nav.navigate(SETTINGS) },
            )
        }
        composable(LESSON) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            LessonScreen(
                viewModel = viewModel<LessonViewModel>(key = id) { LessonViewModel(container, id) },
                models = container.models,
                onOpenSettings = { nav.navigate(SETTINGS) },
                onBack = { nav.popBackStack() },
            )
        }
        composable(SETTINGS) {
            SettingsScreen(
                viewModel = viewModel<SettingsViewModel> { SettingsViewModel(container) },
                models = container.models,
                onBack = { nav.popBackStack() },
            )
        }
    }
}
