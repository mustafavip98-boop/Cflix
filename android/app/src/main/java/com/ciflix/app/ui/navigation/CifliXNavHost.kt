package com.ciflix.app.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ciflix.app.ui.detail.DetailScreen
import com.ciflix.app.ui.home.HomeScreen
import com.ciflix.app.ui.library.LibraryScreen
import com.ciflix.app.ui.player.PlayerRouteScreen
import com.ciflix.app.ui.plugins.PluginsScreen
import com.ciflix.app.ui.search.SearchScreen
import com.ciflix.app.ui.section.SectionAllScreen
import com.ciflix.app.ui.settings.SettingsScreen
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXAmberSoft
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary
import com.ciflix.app.ui.update.CifliXUpdateDialog
import com.ciflix.app.ui.update.UpdateViewModel
import com.ciflix.app.update.UpdateUiState

private data class BottomNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isSelected: (NavDestination?) -> Boolean,
    val navigate: (NavHostController) -> Unit
)

private inline fun <reified T : CifliXRoute> NavHostController.navigateTopLevel(route: T) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

private val phoneBottomTabs = listOf(
    BottomNavItem(
        label = "الرئيسية",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        isSelected = { dest -> dest?.hierarchy?.any { it.hasRoute<CifliXRoute.Home>() } == true },
        navigate = { it.navigateTopLevel(CifliXRoute.Home) }
    ),
    BottomNavItem(
        label = "البحث",
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search,
        isSelected = { dest -> dest?.hierarchy?.any { it.hasRoute<CifliXRoute.Search>() } == true },
        navigate = { it.navigateTopLevel(CifliXRoute.Search) }
    ),
    BottomNavItem(
        label = "مكتبتي",
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        isSelected = { dest -> dest?.hierarchy?.any { it.hasRoute<CifliXRoute.Library>() } == true },
        navigate = { it.navigateTopLevel(CifliXRoute.Library) }
    ),
    BottomNavItem(
        label = "الإضافات",
        selectedIcon = Icons.Rounded.Extension,
        unselectedIcon = Icons.Outlined.Extension,
        isSelected = { dest -> dest?.hierarchy?.any { it.hasRoute<CifliXRoute.Plugins>() } == true },
        navigate = { it.navigateTopLevel(CifliXRoute.Plugins) }
    ),
    BottomNavItem(
        label = "الإعدادات",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        isSelected = { dest -> dest?.hierarchy?.any { it.hasRoute<CifliXRoute.Settings>() } == true },
        navigate = { it.navigateTopLevel(CifliXRoute.Settings) }
    )
)

@Composable
fun CifliXNavHost(
    updateViewModel: UpdateViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val isUpdateDialogOpen by updateViewModel.isDialogOpen.collectAsStateWithLifecycle()
    val dismissedOptionalVersionCode by updateViewModel.dismissedOptionalVersionCode.collectAsStateWithLifecycle()

    val showBottomBar = phoneBottomTabs.any { it.isSelected(currentDestination) }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val tabBottomPadding = 78.dp + navBarBottom
    val tabFadeIn = fadeIn(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
        scaleIn(initialScale = 0.99f, animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing))
    val tabFadeOut = fadeOut(animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack)
    ) {
        NavHost(
            navController = navController,
            startDestination = CifliXRoute.Home,
            enterTransition = { tabFadeIn },
            exitTransition = { tabFadeOut },
            popEnterTransition = { tabFadeIn },
            popExitTransition = { tabFadeOut },
            modifier = Modifier
                .fillMaxSize()
                .background(CifliXBlack)
        ) {
            composable<CifliXRoute.Home> {
                HomeScreen(
                    onOpenMedia = { key -> navController.navigate(CifliXRoute.Detail(key, autoResolve = false)) },
                    onWatchNow = { key -> navController.navigate(CifliXRoute.Detail(key, autoResolve = true)) },
                    onOpenPlugins = { navController.navigateTopLevel(CifliXRoute.Plugins) },
                    onOpenSection = { sectionId, title ->
                        navController.navigate(CifliXRoute.SectionAll(sectionId = sectionId, title = title))
                    },
                    bottomPadding = tabBottomPadding,
                    updateState = updateState,
                    dismissedUpdateVersionCode = dismissedOptionalVersionCode,
                    onUpdateNowClick = updateViewModel::startDownloadAndShowDialog,
                    onDismissUpdateBanner = updateViewModel::dismissOptionalBanner
                )
            }
            composable<CifliXRoute.Search> {
                SearchScreen(
                    onOpenMedia = { key -> navController.navigate(CifliXRoute.Detail(key)) },
                    bottomPadding = tabBottomPadding
                )
            }
            composable<CifliXRoute.Library> {
                LibraryScreen(
                    onOpenMedia = { key -> navController.navigate(CifliXRoute.Detail(key)) },
                    bottomPadding = tabBottomPadding
                )
            }
            composable<CifliXRoute.Plugins> {
                PluginsScreen(bottomPadding = tabBottomPadding)
            }
            composable<CifliXRoute.Settings> {
                SettingsScreen(
                    bottomPadding = tabBottomPadding,
                    installedVersionName = updateViewModel.installedInfo.versionName,
                    installedVersionCode = updateViewModel.installedInfo.versionCode,
                    updateState = updateState,
                    onCheckForUpdates = updateViewModel::checkManuallyOrOpenActive
                )
            }
            composable<CifliXRoute.SectionAll>(
                enterTransition = {
                    slideInHorizontally(
                        animationSpec = tween(250, easing = FastOutSlowInEasing),
                        initialOffsetX = { fullWidth -> -fullWidth / 5 }
                    ) + fadeIn(animationSpec = tween(220))
                },
                exitTransition = {
                    fadeOut(animationSpec = tween(180))
                },
                popEnterTransition = {
                    fadeIn(animationSpec = tween(200))
                },
                popExitTransition = {
                    slideOutHorizontally(
                        animationSpec = tween(230, easing = FastOutSlowInEasing),
                        targetOffsetX = { fullWidth -> -fullWidth / 5 }
                    ) + fadeOut(animationSpec = tween(180))
                }
            ) {
                SectionAllScreen(
                    onBack = { navController.popBackStack() },
                    onOpenMedia = { key -> navController.navigate(CifliXRoute.Detail(key, autoResolve = false)) }
                )
            }
            composable<CifliXRoute.Detail>(
                enterTransition = {
                    slideInHorizontally(
                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                        initialOffsetX = { fullWidth -> -fullWidth / 5 }
                    ) + fadeIn(animationSpec = tween(240))
                },
                exitTransition = {
                    fadeOut(animationSpec = tween(200))
                },
                popEnterTransition = {
                    fadeIn(animationSpec = tween(220))
                },
                popExitTransition = {
                    slideOutHorizontally(
                        animationSpec = tween(240, easing = FastOutSlowInEasing),
                        targetOffsetX = { fullWidth -> -fullWidth / 5 }
                    ) + fadeOut(animationSpec = tween(200))
                }
            ) {
                DetailScreen(
                    onBack = { navController.popBackStack() },
                    onPlaySession = { mediaKey -> navController.navigate(CifliXRoute.Player(mediaKey)) },
                    onOpenMedia = { key -> navController.navigate(CifliXRoute.Detail(key, autoResolve = false)) }
                )
            }
            composable<CifliXRoute.Player>(
                enterTransition = { fadeIn(animationSpec = tween(220)) },
                exitTransition = { fadeOut(animationSpec = tween(220)) },
                popEnterTransition = { fadeIn(animationSpec = tween(200)) },
                popExitTransition = { fadeOut(animationSpec = tween(220)) }
            ) {
                PlayerRouteScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }

        AnimatedVisibility(
            visible = showBottomBar,
            enter = slideInVertically(
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ) + fadeIn(animationSpec = tween(200)),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                targetOffsetY = { it }
            ) + fadeOut(animationSpec = tween(150)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            CifliXCinematicBottomBar(
                currentDestination = currentDestination,
                onTabClick = { tab ->
                    if (!tab.isSelected(currentDestination)) {
                        tab.navigate(navController)
                    }
                }
            )
        }

        val isMandatoryUpdateActive = when (val s = updateState) {
            is UpdateUiState.Available -> s.manifest.mandatory
            is UpdateUiState.Downloading -> s.manifest.mandatory
            is UpdateUiState.Verifying -> s.manifest.mandatory
            is UpdateUiState.ReadyToInstall -> s.manifest.mandatory
            is UpdateUiState.InstallerLaunched -> s.manifest.mandatory
            is UpdateUiState.Error -> s.manifest?.mandatory == true
            else -> false
        }

        if (isUpdateDialogOpen || isMandatoryUpdateActive) {
            CifliXUpdateDialog(
                state = updateState,
                installedVersionName = updateViewModel.installedInfo.versionName,
                installedVersionCode = updateViewModel.installedInfo.versionCode,
                onStartDownload = updateViewModel::startDownload,
                onCancelDownload = updateViewModel::cancelDownload,
                onInstallClick = updateViewModel::triggerInstallOrRequestPermission,
                onRefreshPermission = updateViewModel::refreshInstallPermission,
                onRetryCheck = updateViewModel::checkManually,
                onDismiss = updateViewModel::closeDialogIfAllowed
            )
        }
    }
}

@Composable
private fun CifliXCinematicBottomBar(
    currentDestination: NavDestination?,
    onTabClick: (BottomNavItem) -> Unit
) {
    val barShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    Surface(
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 16.dp,
        shape = barShape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(barShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        CifliXSurfaceElevated.copy(alpha = 0.97f),
                        CifliXSurface.copy(alpha = 0.99f),
                        CifliXBlack
                    )
                )
            )
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        CifliXCardBorder.copy(alpha = 0.85f),
                        Color.Transparent
                    )
                ),
                shape = barShape
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle top amber sheen across the crest of the navigation dock
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                CifliXAmber.copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                phoneBottomTabs.forEach { tab ->
                    CifliXBottomTabButton(
                        item = tab,
                        selected = tab.isSelected(currentDestination),
                        onClick = { onTabClick(tab) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CifliXBottomTabButton(
    item: BottomNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bottomTabPressScale"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "bottomTabIconScale"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 24.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bottomTabIndicatorWidth"
    )
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "bottomTabIndicatorAlpha"
    )
    val pillBackground by animateColorAsState(
        targetValue = if (selected) CifliXAmberSoft.copy(alpha = 0.95f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "bottomTabPillBg"
    )
    val pillBorder by animateColorAsState(
        targetValue = if (selected) CifliXAmber.copy(alpha = 0.36f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "bottomTabPillBorder"
    )
    val contentTint by animateColorAsState(
        targetValue = if (selected) CifliXAmber else CifliXTextSecondary,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "bottomTabContentTint"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .width(indicatorWidth)
                .height(2.5.dp)
                .alpha(indicatorAlpha)
                .clip(CircleShape)
                .background(CifliXAmber)
        )

        Box(
            modifier = Modifier
                .width(50.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(pillBackground)
                .border(width = 0.8.dp, color = pillBorder, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = contentTint,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }

        Text(
            text = item.label,
            color = contentTint,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                letterSpacing = 0.sp
            ),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

