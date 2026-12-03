package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.data.firebase.authStateFlow
import com.example.di.AppContainer
import com.example.domain.model.AdsConfig
import com.example.domain.model.UserPreferences
import com.example.player.VideoPlayerScreen
import com.example.player.VideoPlayerViewModel
import com.example.ui.screens.admin.AdminDashboardScreen
import com.example.ui.screens.admin.AdminDashboardViewModel
import com.example.ui.screens.detail.DramaDetailScreen
import com.example.ui.screens.detail.DramaDetailViewModel
import com.example.ui.screens.discover.DiscoverScreen
import com.example.ui.screens.discover.DiscoverViewModel
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.home.HomeViewModel
import com.example.ui.screens.library.LibraryScreen
import com.example.ui.screens.library.LibraryViewModel
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.profile.ProfileViewModel
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DramaMaghrebTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutlineVariant
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WarmMutedText
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

object DramaMaghrebRoutes {
  const val HOME = "home"
  const val DISCOVER = "discover"
  const val LIBRARY = "library"
  const val REWARDS = "rewards"
  const val PROFILE = "profile"
  const val ADMIN = "admin"
  const val DRAMA_DETAIL = "drama/{dramaId}"
  const val PLAYER = "player/{dramaId}/{episodeNumber}"

  fun dramaDetail(dramaId: String): String = "drama/$dramaId"
  fun player(dramaId: String, episodeNumber: Int): String = "player/$dramaId/$episodeNumber"
}

private enum class TopLevelTab(
  val route: String,
  val labelSelector: (AppStrings) -> String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
) {
  HOME(
    route = DramaMaghrebRoutes.HOME,
    labelSelector = { it.navHome },
    selectedIcon = Icons.Rounded.Home,
    unselectedIcon = Icons.Outlined.Home,
    testTag = "nav_tab_home",
  ),
  DISCOVER(
    route = DramaMaghrebRoutes.DISCOVER,
    labelSelector = { it.navDiscover },
    selectedIcon = Icons.Rounded.Explore,
    unselectedIcon = Icons.Outlined.Explore,
    testTag = "nav_tab_discover",
  ),
  LIBRARY(
    route = DramaMaghrebRoutes.LIBRARY,
    labelSelector = { it.navLibrary },
    selectedIcon = Icons.Rounded.Bookmarks,
    unselectedIcon = Icons.Outlined.Bookmarks,
    testTag = "nav_tab_library",
  ),
  PROFILE(
    route = DramaMaghrebRoutes.PROFILE,
    labelSelector = { it.navProfile },
    selectedIcon = Icons.Rounded.Person,
    unselectedIcon = Icons.Outlined.Person,
    testTag = "nav_tab_profile",
  ),
}

@Composable
fun DramaMaghrebApp(appContainer: AppContainer) {
  val preferences by appContainer.localPreferencesRepository
    .observePreferences()
    .collectAsStateWithLifecycle(initialValue = UserPreferences())

  val currentUser by Firebase.auth
    .authStateFlow()
    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

  val language = preferences.language
  val strings = stringsFor(language)

  CompositionLocalProvider(
    LocalLayoutDirection provides language.layoutDirection,
    LocalAppStrings provides strings,
  ) {
    DramaMaghrebTheme(isRtl = language.isRtl) {
      val uid = currentUser?.uid
      val sessionKey = uid ?: "guest"
      key(sessionKey) {
        val sessionContainer = remember(sessionKey) { appContainer.createSessionContainer(uid) }

        LaunchedEffect(sessionKey) {
          if (uid != null) {
            sessionContainer.userProfileRepository.ensureProfileInitialized(language)
            appContainer.authRepository.refreshAdminClaim()
          }
          appContainer.adsManager.preloadInterstitial(AdsConfig(), isPremiumActive = false)
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination
        val showNavigationChrome = TopLevelTab.entries.any { tab ->
          currentDestination?.hierarchy?.any { it.route == tab.route } == true
        }

        fun navigateToTab(route: String) {
          navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
              saveState = true
            }
            launchSingleTop = true
            restoreState = true
          }
        }

        BoxWithConstraints(
          modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        ) {
          val useNavigationRail = maxWidth >= 600.dp

          Scaffold(
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
              if (showNavigationChrome && !useNavigationRail) {
                DramaMaghrebBottomBar(
                  strings = strings,
                  isRouteSelected = { route ->
                    currentDestination?.hierarchy?.any { it.route == route } == true
                  },
                  onTabClick = ::navigateToTab,
                )
              }
            },
          ) { innerPadding ->
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            ) {
              if (showNavigationChrome && useNavigationRail) {
                DramaMaghrebNavigationRail(
                  strings = strings,
                  isRouteSelected = { route ->
                    currentDestination?.hierarchy?.any { it.route == route } == true
                  },
                  onTabClick = ::navigateToTab,
                )
              }

              NavHost(
                navController = navController,
                startDestination = DramaMaghrebRoutes.HOME,
                enterTransition = { fadeIn(animationSpec = tween(220)) },
                exitTransition = { fadeOut(animationSpec = tween(180)) },
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight(),
              ) {
                composable(DramaMaghrebRoutes.HOME) {
                  val homeViewModel: HomeViewModel = viewModel(
                    key = "home_$sessionKey",
                    factory = HomeViewModel.Factory(
                      dramaRepository = sessionContainer.dramaRepository,
                      libraryRepository = sessionContainer.userLibraryRepository,
                    ),
                  )
                  HomeScreen(
                    viewModel = homeViewModel,
                    language = language,
                    onDramaClick = { dramaId ->
                      navController.navigate(DramaMaghrebRoutes.dramaDetail(dramaId))
                    },
                    onNavigateToDiscover = { navigateToTab(DramaMaghrebRoutes.DISCOVER) },
                    onNavigateToProfile = { navigateToTab(DramaMaghrebRoutes.PROFILE) },
                  )
                }

                composable(DramaMaghrebRoutes.DISCOVER) {
                  val discoverViewModel: DiscoverViewModel = viewModel(
                    key = "discover_$sessionKey",
                    factory = DiscoverViewModel.Factory(
                      dramaRepository = sessionContainer.dramaRepository,
                      libraryRepository = sessionContainer.userLibraryRepository,
                    ),
                  )
                  DiscoverScreen(
                    viewModel = discoverViewModel,
                    language = language,
                    onDramaClick = { dramaId ->
                      navController.navigate(DramaMaghrebRoutes.dramaDetail(dramaId))
                    },
                  )
                }

                composable(DramaMaghrebRoutes.LIBRARY) {
                  val libraryViewModel: LibraryViewModel = viewModel(
                    key = "library_$sessionKey",
                    factory = LibraryViewModel.Factory(
                      dramaRepository = sessionContainer.dramaRepository,
                      libraryRepository = sessionContainer.userLibraryRepository,
                    ),
                  )
                  LibraryScreen(
                    viewModel = libraryViewModel,
                    language = language,
                    onDramaClick = { dramaId ->
                      navController.navigate(DramaMaghrebRoutes.dramaDetail(dramaId))
                    },
                    onExploreCatalog = { navigateToTab(DramaMaghrebRoutes.DISCOVER) },
                  )
                }

                composable(DramaMaghrebRoutes.PROFILE) {
                  val profileViewModel: ProfileViewModel = viewModel(
                    key = "profile_$sessionKey",
                    factory = ProfileViewModel.Factory(
                      preferencesRepository = sessionContainer.userPreferencesRepository,
                      userProfileRepository = sessionContainer.userProfileRepository,
                      userLibraryRepository = sessionContainer.userLibraryRepository,
                      guestLibraryRepository = appContainer.localGuestLibraryRepository,
                      authRepository = appContainer.authRepository,
                      dramaRepository = sessionContainer.dramaRepository,
                    ),
                  )
                  ProfileScreen(
                    viewModel = profileViewModel,
                    onOpenAdminDashboard = {
                      navController.navigate(DramaMaghrebRoutes.ADMIN)
                    },
                  )
                }

                composable(DramaMaghrebRoutes.ADMIN) {
                  val adminViewModel: AdminDashboardViewModel = viewModel(
                    key = "admin_$sessionKey",
                    factory = AdminDashboardViewModel.Factory(
                      adminRepository = sessionContainer.adminRepository,
                    ),
                  )
                  AdminDashboardScreen(
                    viewModel = adminViewModel,
                    language = language,
                    onBackClick = { navController.popBackStack() },
                  )
                }

                composable(
                  route = DramaMaghrebRoutes.DRAMA_DETAIL,
                  arguments = listOf(navArgument("dramaId") { type = NavType.StringType }),
                  enterTransition = {
                    slideInHorizontally(animationSpec = tween(260)) { it / 4 } +
                      fadeIn(animationSpec = tween(220))
                  },
                  exitTransition = {
                    fadeOut(animationSpec = tween(180))
                  },
                  popExitTransition = {
                    slideOutHorizontally(animationSpec = tween(240)) { it / 4 } +
                      fadeOut(animationSpec = tween(180))
                  },
                ) { backStackEntry ->
                  val dramaId = backStackEntry.arguments?.getString("dramaId") ?: ""
                  val detailViewModel: DramaDetailViewModel = viewModel(
                    key = "detail_${sessionKey}_$dramaId",
                    factory = DramaDetailViewModel.Factory(
                      dramaId = dramaId,
                      dramaRepository = sessionContainer.dramaRepository,
                      libraryRepository = sessionContainer.userLibraryRepository,
                      userProfileRepository = sessionContainer.userProfileRepository,
                      rewardsAndUnlockRepository = sessionContainer.rewardsAndUnlockRepository,
                    ),
                  )
                  DramaDetailScreen(
                    viewModel = detailViewModel,
                    language = language,
                    onBackClick = { navController.popBackStack() },
                    onPlayEpisode = { targetDramaId, episodeNumber ->
                      navController.navigate(DramaMaghrebRoutes.player(targetDramaId, episodeNumber))
                    },
                  )
                }

                composable(
                  route = DramaMaghrebRoutes.PLAYER,
                  arguments = listOf(
                    navArgument("dramaId") { type = NavType.StringType },
                    navArgument("episodeNumber") { type = NavType.IntType },
                  ),
                  enterTransition = { fadeIn(animationSpec = tween(200)) },
                  exitTransition = { fadeOut(animationSpec = tween(180)) },
                  popExitTransition = { fadeOut(animationSpec = tween(180)) },
                ) { backStackEntry ->
                  val dramaId = backStackEntry.arguments?.getString("dramaId") ?: ""
                  val episodeNumber = backStackEntry.arguments?.getInt("episodeNumber") ?: 1
                  val appContext = LocalContext.current.applicationContext
                  val playerViewModel: VideoPlayerViewModel = viewModel(
                    key = "player_${sessionKey}_${dramaId}_$episodeNumber",
                    factory = VideoPlayerViewModel.Factory(
                      appContext = appContext,
                      dramaId = dramaId,
                      initialEpisodeNumber = episodeNumber,
                      language = language,
                      dramaRepository = sessionContainer.dramaRepository,
                      libraryRepository = sessionContainer.userLibraryRepository,
                      userProfileRepository = sessionContainer.userProfileRepository,
                      userPreferencesRepository = sessionContainer.userPreferencesRepository,
                      mediaAuthorizationRepository = sessionContainer.mediaAuthorizationRepository,
                      rewardsAndUnlockRepository = sessionContainer.rewardsAndUnlockRepository,
                      monetizationRepository = sessionContainer.monetizationRepository,
                    ),
                  )
                  VideoPlayerScreen(
                    viewModel = playerViewModel,
                    language = language,
                    onBackClick = { navController.popBackStack() },
                    adsManager = appContainer.adsManager,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DramaMaghrebBottomBar(
  strings: AppStrings,
  isRouteSelected: (String) -> Boolean,
  onTabClick: (String) -> Unit,
) {
  androidx.compose.foundation.layout.Column(
    modifier = Modifier.background(VelvetSurface),
  ) {
    HorizontalDivider(color = SubtleOutlineVariant, thickness = 1.dp)
    NavigationBar(
      containerColor = VelvetSurface,
      contentColor = ChampagneGold,
      windowInsets = WindowInsets.navigationBars,
      tonalElevation = 0.dp,
    ) {
      TopLevelTab.entries.forEach { tab ->
        val selected = isRouteSelected(tab.route)
        val label = tab.labelSelector(strings)
        NavigationBarItem(
          selected = selected,
          onClick = { onTabClick(tab.route) },
          icon = {
            Icon(
              imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
              contentDescription = label,
              modifier = Modifier.size(22.dp),
            )
          },
          label = {
            Text(
              text = label,
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors = NavigationBarItemDefaults.colors(
            selectedIconColor = ChampagneGold,
            selectedTextColor = ChampagneGold,
            indicatorColor = BurgundyPrimary.copy(alpha = 0.72f),
            unselectedIconColor = WarmMutedText,
            unselectedTextColor = WarmMutedText,
          ),
          modifier = Modifier.testTag(tab.testTag),
        )
      }
    }
  }
}

@Composable
private fun DramaMaghrebNavigationRail(
  strings: AppStrings,
  isRouteSelected: (String) -> Boolean,
  onTabClick: (String) -> Unit,
) {
  NavigationRail(
    containerColor = VelvetSurface,
    contentColor = RoyalGold,
    modifier = Modifier.fillMaxHeight(),
  ) {
    TopLevelTab.entries.forEach { tab ->
      val selected = isRouteSelected(tab.route)
      val label = tab.labelSelector(strings)
      NavigationRailItem(
        selected = selected,
        onClick = { onTabClick(tab.route) },
        icon = {
          Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = label,
          )
        },
        label = {
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        colors = NavigationRailItemDefaults.colors(
          selectedIconColor = ChampagneGold,
          selectedTextColor = ChampagneGold,
          indicatorColor = BurgundyPrimary.copy(alpha = 0.72f),
          unselectedIconColor = WarmMutedText,
          unselectedTextColor = WarmMutedText,
        ),
        modifier = Modifier.testTag(tab.testTag),
      )
    }
  }
}
