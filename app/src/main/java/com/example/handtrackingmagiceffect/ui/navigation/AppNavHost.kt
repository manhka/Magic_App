package com.example.handtrackingmagiceffect.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.handtrackingmagiceffect.di.AppContainer
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.ui.camera.CameraArRouteScreen
import com.example.handtrackingmagiceffect.ui.camera.CameraArViewModel
import com.example.handtrackingmagiceffect.ui.collection.CollectionRouteScreen
import com.example.handtrackingmagiceffect.ui.collection.CollectionViewModel
import com.example.handtrackingmagiceffect.ui.home.HomeRouteScreen
import com.example.handtrackingmagiceffect.ui.home.HomeViewModel
import com.example.handtrackingmagiceffect.ui.result.ResultRouteScreen
import com.example.handtrackingmagiceffect.ui.result.ResultViewModel
import com.example.handtrackingmagiceffect.ui.settings.SettingsRouteScreen
import com.example.handtrackingmagiceffect.ui.settings.SettingsViewModel

/**
 * Biểu đồ điều hướng toàn màn hình (không dùng thanh điều hướng đáy để không gian game rộng rãi nhất).
 */
@Composable
fun AppNavHost(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable<HomeRoute> {
            val vm: HomeViewModel = viewModel()
            HomeRouteScreen(
                viewModel = vm,
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onOpenCollection = { navController.navigate(CollectionRoute) },
                onLaunchMode = { mode, loadout, isTwoPlayer ->
                    navController.navigate(
                        CameraArRoute(
                            modeId = mode.id,
                            primaryLoadoutId = loadout.primaryId,
                            secondaryLoadoutId = loadout.secondaryId,
                            isTwoPlayer = isTwoPlayer,
                        ),
                    )
                },
            )
        }

        composable<CollectionRoute> {
            val vm: CollectionViewModel = viewModel(
                factory = simpleFactory { CollectionViewModel(container.videoRepository) },
            )
            CollectionRouteScreen(
                viewModel = vm,
                onOpenVideo = { video ->
                    navController.navigate(ResultRoute(video.filePath, video.effectId))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable<CameraArRoute> { entry ->
            val args = entry.toRoute<CameraArRoute>()
            val vm: CameraArViewModel = viewModel(
                factory = simpleFactory {
                    CameraArViewModel(
                        modeId = args.modeId,
                        initialLoadout = SelectedLoadout(args.primaryLoadoutId, args.secondaryLoadoutId),
                        isTwoPlayer = args.isTwoPlayer,
                        videoRepository = container.videoRepository,
                        settingsRepository = container.settingsRepository,
                        soundPlayer = container.soundFeedbackPlayer,
                    )
                },
            )
            CameraArRouteScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onNavigateToResult = { path, modeId ->
                    navController.navigate(ResultRoute(path, modeId)) {
                        popUpTo<CameraArRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<ResultRoute> { entry ->
            val args = entry.toRoute<ResultRoute>()
            val vm: ResultViewModel = viewModel(
                factory = simpleFactory {
                    ResultViewModel(
                        videoPath = args.videoPath,
                        modeId = args.modeId,
                        videoRepository = container.videoRepository,
                    )
                },
            )
            ResultRouteScreen(
                viewModel = vm,
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onGoHome = {
                    navController.navigate(HomeRoute) {
                        popUpTo(HomeRoute) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<SettingsRoute> {
            val vm: SettingsViewModel = viewModel(
                factory = simpleFactory { SettingsViewModel(container.settingsRepository) },
            )
            SettingsRouteScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

@Suppress("UNCHECKED_CAST")
private inline fun <reified T : ViewModel> simpleFactory(crossinline creator: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }
