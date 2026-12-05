package com.ciflix.app.ui.navigation

import android.os.Build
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
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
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
    val tabBottomPadding = 96.dp + navBarBottom
    // Keep the existing visual transition style, but shorten it for a more responsive feel.
    val tabFadeIn = fadeIn(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)) +
        scaleIn(initialScale = 0.99f, animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing))
    val tabFadeOut = fadeOut(animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing))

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
                    onDismissUpdateBanner = updateViewModel::dismissOptionalBanner,
                    onOpenLibrary = { navController.navigateTopLevel(CifliXRoute.Library) },
                    onOpenSettings = { navController.navigateTopLevel(CifliXRoute.Settings) },
                    onOpenUpdates = updateViewModel::checkManuallyOrOpenActive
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
    val barShape = RoundedCornerShape(28.dp)
    val selectedIndex = phoneBottomTabs.indexOfFirst { it.isSelected(currentDestination) }
        .coerceAtLeast(0)
    val animatedTabIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 380f
        ),
        label = "floatingDockActiveIndex"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        CifliXBlack.copy(alpha = 0.55f),
                        CifliXBlack.copy(alpha = 0.88f)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    shadowElevation = 24.dp.toPx()
                    shape = barShape
                    clip = false
                    ambientShadowColor = Color.Black
                    spotShadowColor = CifliXAmber.copy(alpha = 0.24f)
                }
                .clip(barShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF171720).copy(alpha = 0.82f),
                            Color(0xFF0E0E14).copy(alpha = 0.88f),
                            Color(0xFF07070B).copy(alpha = 0.93f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.22f),
                            CifliXAmber.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.05f)
                        )
                    ),
                    shape = barShape
                )
        ) {
            // Preserve the original frosted-glass blur and visual appearance.
            val glassBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(radius = 22.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(glassBlurModifier)
                    .drawBehind {
                        val slotCount = phoneBottomTabs.size.coerceAtLeast(1)
                        val slotWidth = size.width / slotCount
                        val centerRatio = (animatedTabIndex + 0.5f) / slotCount
                        // Account for RTL in NavHost layout direction
                        val isRtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                        val glowX = if (isRtl) size.width * (1f - centerRatio) else size.width * centerRatio

                        // Soft moving golden optical bloom inside the dark glass
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    CifliXAmber.copy(alpha = 0.26f),
                                    CifliXAmber.copy(alpha = 0.09f),
                                    Color.Transparent
                                ),
                                center = Offset(glowX, size.height * 0.48f),
                                radius = (slotWidth * 1.15f).coerceAtLeast(1f)
                            ),
                            radius = (slotWidth * 1.15f).coerceAtLeast(1f),
                            center = Offset(glowX, size.height * 0.48f)
                        )

                        val coolSpecularRadius = (size.width * 0.45f).coerceAtLeast(1f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.11f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.18f, 0f),
                                radius = coolSpecularRadius
                            ),
                            radius = coolSpecularRadius,
                            center = Offset(size.width * 0.18f, 0f)
                        )
                    }
            )

            // Crisp top glass specular hairline rim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.24f),
                                CifliXAmber.copy(alpha = 0.52f),
                                Color.White.copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Sliding golden active capsule + tab row
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val tabCount = phoneBottomTabs.size.coerceAtLeast(1)
                val slotWidth = maxWidth / tabCount

                // Smoothly sliding glass-gold pill behind the active tab (RTL-aware via offset)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = slotWidth * animatedTabIndex)
                        .width(slotWidth)
                        .height(54.dp)
                        .padding(horizontal = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        CifliXAmber.copy(alpha = 0.20f),
                                        CifliXAmberSoft.copy(alpha = 0.55f),
                                        CifliXAmber.copy(alpha = 0.08f)
                                    )
                                )
                            )
                            .border(
                                width = 0.9.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        CifliXAmber.copy(alpha = 0.62f),
                                        CifliXAmber.copy(alpha = 0.18f)
                                    )
                                ),
                                shape = RoundedCornerShape(22.dp)
                            )
                    ) {
                        // Top luminous amber jewel accent on active pill
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 3.dp)
                                .width(22.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            CifliXAmber.copy(alpha = 0.5f),
                                            Color(0xFFFFD885),
                                            CifliXAmber.copy(alpha = 0.5f)
                                        )
                                    )
                                )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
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
    var isFocused by remember { mutableStateOf(false) }

    val pressScale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.90f
            isFocused -> 1.04f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bottomTabPressScale"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 0.98f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "bottomTabIconScale"
    )
    val iconOffsetY by animateDpAsState(
        targetValue = if (selected) (-1.5).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bottomTabIconOffsetY"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "bottomTabGlowAlpha"
    )
    val pressOverlayAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.14f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "bottomTabPressOverlay"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) Color(0xFFF6C453) else CifliXTextSecondary.copy(alpha = 0.88f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "bottomTabIconTint"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) CifliXTextPrimary else CifliXTextSecondary.copy(alpha = 0.82f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "bottomTabLabelColor"
    )

    val focusBorderModifier = if (isFocused) {
        Modifier.border(
            width = 1.2.dp,
            color = CifliXAmber.copy(alpha = 0.85f),
            shape = RoundedCornerShape(22.dp)
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .height(54.dp)
            .padding(horizontal = 3.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(22.dp))
            .then(focusBorderModifier)
            .background(Color.White.copy(alpha = pressOverlayAlpha))
            .onFocusChanged { isFocused = it.isFocused }
            .focusable(interactionSource = interactionSource)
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
            .padding(top = 6.dp, bottom = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .offset(y = iconOffsetY)
                .drawBehind {
                    if (glowAlpha > 0.01f && size.minDimension > 0f) {
                        val iconGlowRadius = (size.minDimension * 0.92f).coerceAtLeast(1f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    CifliXAmber.copy(alpha = 0.38f * glowAlpha),
                                    CifliXAmber.copy(alpha = 0.12f * glowAlpha),
                                    Color.Transparent
                                ),
                                radius = iconGlowRadius
                            ),
                            radius = iconGlowRadius
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = iconTint,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }

        Spacer(Modifier.height(2.dp))

        Text(
            text = item.label,
            color = labelColor,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                letterSpacing = 0.sp
            ),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

