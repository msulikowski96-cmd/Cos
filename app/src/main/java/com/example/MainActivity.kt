package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.AuthHelper
import com.example.ui.screens.*
import com.example.ui.theme.LocalNexusColors
import com.example.ui.theme.NexusDraftTheme
import com.example.viewmodel.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object RouteHome
@Serializable data object RouteDraft
@Serializable data object RouteOptimizer
@Serializable data object RouteTeamCoach
@Serializable data object RouteGuide
@Serializable data class RouteMatchDetail(val matchId: String)
@Serializable data class RouteChampionDetail(val championName: String)
@Serializable data class RouteArticleDetail(val slug: String)

private data class TopTabItem(
    val label: String,
    val icon: ImageVector,
    val route: Any,
    val testTag: String
)

private val TOP_TABS = listOf(
    TopTabItem("Profil", Icons.Default.PersonSearch, RouteHome, "nav_tab_home"),
    TopTabItem("Draft", Icons.Default.Shield, RouteDraft, "nav_tab_draft"),
    TopTabItem("Buildy", Icons.Default.Build, RouteOptimizer, "nav_tab_optimizer"),
    TopTabItem("Trener", Icons.Default.Groups, RouteTeamCoach, "nav_tab_team"),
    TopTabItem("Poradnik", Icons.Default.MenuBook, RouteGuide, "nav_tab_guide")
)

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure Firebase App Check with launch intent before setContent / ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            NexusDraftTheme {
                NexusDraftApp(windowSizeClass = windowSizeClass)
            }
        }
    }
}

@Composable
private fun NexusDraftApp(windowSizeClass: WindowSizeClass) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileViewModel: ProfileViewModel = viewModel()
    val draftViewModel: DraftViewModel = viewModel()
    val optimizerViewModel: OptimizerViewModel = viewModel()
    val teamCoachViewModel: TeamCoachViewModel = viewModel()
    val guideViewModel: GuideViewModel = viewModel()

    val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val draftState by draftViewModel.uiState.collectAsStateWithLifecycle()
    val optimizerState by optimizerViewModel.uiState.collectAsStateWithLifecycle()
    val teamState by teamCoachViewModel.uiState.collectAsStateWithLifecycle()
    val guideState by guideViewModel.uiState.collectAsStateWithLifecycle()

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var authLoading by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        profileViewModel.bindAuthenticatedUser(uid)
        optimizerViewModel.bindAuthenticatedUser(uid)
    }

    LaunchedEffect(Unit) {
        AuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = { currentUser = Firebase.auth.currentUser }
        )
    }

    LaunchedEffect(profileState.favoriteMessage) {
        val msg = profileState.favoriteMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            profileViewModel.clearFavoriteMessage()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val isTopLevel = currentDest == null || TOP_TABS.any { tab ->
        currentDest.hierarchy.any { it.hasRoute(tab.route::class) }
    }

    fun navigateTopTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun triggerGoogleSignIn() {
        authLoading = true
        AuthHelper.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                authLoading = false
                currentUser = Firebase.auth.currentUser
                scope.launch { snackbarHostState.showSnackbar("Zalogowano przez Google.") }
            },
            onAuthError = { msg ->
                authLoading = false
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onAuthCancelled = {
                authLoading = false
            }
        )
    }

    fun triggerGoogleSignOut() {
        AuthHelper.signOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = {
                currentUser = null
                scope.launch { snackbarHostState.showSnackbar("Wylogowano.") }
            }
        )
    }

    val useNavRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    val colors = LocalNexusColors.current

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (isTopLevel && !useNavRail) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    TOP_TABS.forEach { tab ->
                        val selected = currentDest?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag(tab.testTag),
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.goldBright,
                                selectedTextColor = colors.goldBright,
                                indicatorColor = colors.gold.copy(alpha = 0.16f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(colors.bgTop, colors.bgBottom)))
                .padding(innerPadding)
        ) {
            if (isTopLevel && useNavRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(Modifier.height(12.dp))
                    TOP_TABS.forEach { tab ->
                        val selected = currentDest?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                NavHost(
                    navController = navController,
                    startDestination = RouteHome,
                    modifier = Modifier.fillMaxSize().widthIn(max = 1040.dp)
                ) {
                    composable<RouteHome> {
                        HomeScreen(
                            state = profileState,
                            userEmail = currentUser?.email,
                            userName = currentUser?.displayName,
                            authLoading = authLoading,
                            onSignInClick = ::triggerGoogleSignIn,
                            onSignOutClick = ::triggerGoogleSignOut,
                            onUpdateInputs = profileViewModel::updateInputs,
                            onSearch = { profileViewModel.searchSummoner() },
                            onQuickSearch = { name, tag, region ->
                                profileViewModel.searchSummoner(name, tag, region)
                            },
                            onSelectSubTab = profileViewModel::selectSubTab,
                            onToggleFavorite = { profileViewModel.toggleFavorite(currentUser != null) },
                            onLoadMoreMatches = profileViewModel::loadMoreMatches,
                            onOpenMatchDetail = { matchId ->
                                profileViewModel.loadMatchDetail(matchId)
                                navController.navigate(RouteMatchDetail(matchId))
                            },
                            onOpenChampionDetail = { champName ->
                                profileViewModel.openChampionDetail(champName)
                                navController.navigate(RouteChampionDetail(champName))
                            },
                            onCheckLiveGame = { profileViewModel.checkLiveGame() },
                            onGenerateLiveInsights = profileViewModel::generateLiveInsights,
                            onGenerateAiReport = profileViewModel::generateAiReport,
                            onNavigateToDraft = {
                                (profileState.bundleState as? AsyncState.Success)?.data?.let { b ->
                                    draftViewModel.importFromRiot(b.profile.gameName, b.profile.tagLine, b.profile.region)
                                }
                                navigateTopTab(RouteDraft)
                            }
                        )
                    }

                    composable<RouteDraft> {
                        DraftScreen(
                            state = draftState,
                            defaultRegion = profileState.regionInput,
                            onOpenPicker = draftViewModel::openPicker,
                            onSelectSlotOnly = draftViewModel::selectSlotOnly,
                            onClosePicker = draftViewModel::closePicker,
                            onAssignChamp = draftViewModel::assignChampionToActiveSlot,
                            onClearSlot = draftViewModel::clearSlot,
                            onSetMySide = draftViewModel::setMySide,
                            onRandomDraft = draftViewModel::randomDraft,
                            onClearDraft = draftViewModel::clearDraft,
                            onImportFromRiot = draftViewModel::importFromRiot,
                            onRunAiCoach = draftViewModel::runAiCoach
                        )
                    }

                    composable<RouteOptimizer> {
                        OptimizerScreen(
                            state = optimizerState,
                            isSignedIn = currentUser != null,
                            onSelectChampion = optimizerViewModel::selectChampion,
                            onSelectLane = optimizerViewModel::selectLane,
                            onSetEnemy = optimizerViewModel::setEnemy,
                            onClearEnemies = optimizerViewModel::clearEnemies,
                            onRunAiOptimize = optimizerViewModel::runAiOptimize,
                            onSaveBuild = { optimizerViewModel.saveBuild(currentUser != null) },
                            onDeleteBuild = optimizerViewModel::deleteSavedBuild,
                            onDismissSaveMessage = optimizerViewModel::clearSaveMessage
                        )
                    }

                    composable<RouteTeamCoach> {
                        TeamCoachScreen(
                            state = teamState,
                            defaultRegion = profileState.regionInput,
                            onSelectSubTab = teamCoachViewModel::selectSubTab,
                            onSetOpponent = teamCoachViewModel::setOpponentPlayer,
                            onClearOpponent = teamCoachViewModel::clearOpponentSlot,
                            onScoutSlot = teamCoachViewModel::scoutSlot,
                            onScoutAll = teamCoachViewModel::scoutAll,
                            onSetSeriesFormat = teamCoachViewModel::setSeriesFormat,
                            onSetFearlessMode = teamCoachViewModel::setFearlessMode,
                            onSelectGameIndex = teamCoachViewModel::selectGameIndex,
                            onAddNextGame = teamCoachViewModel::addNextSeriesGame,
                            onSetGameOurSide = teamCoachViewModel::setGameOurSide,
                            onSetGameResult = teamCoachViewModel::setGameResult,
                            onSetGamePick = teamCoachViewModel::setGameDraftPick,
                            onResetSeries = teamCoachViewModel::resetSeries,
                            onSendDraftToAnalyzer = {
                                teamCoachViewModel.syncDraftFromCurrentGame { draft ->
                                    draftViewModel.applyDraft(draft)
                                    navigateTopTab(RouteDraft)
                                }
                            },
                            onLoadLeagueMeta = teamCoachViewModel::loadLeagueMeta,
                            onSelectProTeam = teamCoachViewModel::selectProTeam
                        )
                    }

                    composable<RouteGuide> {
                        GuideScreen(
                            state = guideState,
                            onSelectCategory = guideViewModel::selectCategory,
                            onUpdateSearch = guideViewModel::updateSearch,
                            onOpenArticle = { slug ->
                                navController.navigate(RouteArticleDetail(slug))
                            }
                        )
                    }

                    composable<RouteMatchDetail> { entry ->
                        val route = entry.toRoute<RouteMatchDetail>()
                        MatchDetailScreen(
                            matchDetailState = profileState.matchDetailState,
                            onRetry = { profileViewModel.loadMatchDetail(route.matchId) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteChampionDetail> {
                        ChampionDetailScreen(
                            stats = profileState.championDetail,
                            onOpenMatch = { matchId ->
                                profileViewModel.loadMatchDetail(matchId)
                                navController.navigate(RouteMatchDetail(matchId))
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteArticleDetail> { entry ->
                        val route = entry.toRoute<RouteArticleDetail>()
                        ArticleDetailScreen(
                            slug = route.slug,
                            onOpenRelated = { relSlug ->
                                navController.navigate(RouteArticleDetail(relSlug))
                            },
                            onCtaNavigate = { cta ->
                                when (cta.lowercase()) {
                                    "draft" -> navigateTopTab(RouteDraft)
                                    "optimizer" -> navigateTopTab(RouteOptimizer)
                                    "team" -> navigateTopTab(RouteTeamCoach)
                                    else -> navigateTopTab(RouteHome)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
