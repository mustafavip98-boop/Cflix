package com.ciflix.app.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.ui.account.AccountAccessSheet
import com.ciflix.app.ui.account.AccountAccessViewModel
import com.ciflix.app.ui.components.CifliXBrandLogo
import com.ciflix.app.ui.components.CifliXHeroQualityTagsRow
import com.ciflix.app.ui.components.ContinueWatchingCard
import com.ciflix.app.ui.components.HomeSkeletonLoading
import com.ciflix.app.ui.components.MediaPosterCard
import com.ciflix.app.ui.components.SectionHeaderRow
import com.ciflix.app.ui.components.mediaTypeArabicLabel
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXAmberSoft
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXError
import com.ciflix.app.ui.theme.CifliXOrange
import com.ciflix.app.ui.theme.CifliXSuccess
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXSurfaceVariant
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary
import com.ciflix.app.ui.update.HomeUpdateBanner
import com.ciflix.app.update.UpdateUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenMedia: (compositeKey: String) -> Unit,
    onWatchNow: (compositeKey: String) -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenSection: (sectionId: String, title: String) -> Unit,
    bottomPadding: Dp = 0.dp,
    updateState: UpdateUiState = UpdateUiState.Idle,
    dismissedUpdateVersionCode: Int? = null,
    onUpdateNowClick: () -> Unit = {},
    onDismissUpdateBanner: (Int) -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenUpdates: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val accountViewModel: AccountAccessViewModel = hiltViewModel()
    val accountState by accountViewModel.uiState.collectAsStateWithLifecycle()
    val pullState = rememberPullToRefreshState()
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    val compositeKeyOf = remember(viewModel) { viewModel::compositeKey }

    val hasUnreadNotification = when (updateState) {
        is UpdateUiState.Available,
        is UpdateUiState.Downloading,
        is UpdateUiState.Verifying,
        is UpdateUiState.ReadyToInstall -> true
        else -> state.errorMessage != null || state.activeSourceCount == 0
    }

    // Check if plugins changed when returning to Home without triggering unnecessary network calls
    LaunchedEffect(Unit) {
        viewModel.refresh(force = false)
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.refresh(force = true) },
        state = pullState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = state.isRefreshing,
                containerColor = CifliXSurfaceElevated,
                color = CifliXAmber,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(CifliXBlack),
            contentPadding = PaddingValues(bottom = 32.dp + bottomPadding),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            item(key = "home_fullbleed_hero", contentType = "hero") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    when {
                        state.isLoading && !state.hasAnyCatalogContent -> {
                            HomeSkeletonLoading(
                                modifier = Modifier.padding(top = 86.dp)
                            )
                        }
                        state.heroItems.isNotEmpty() -> {
                            HeroCarouselBanner(
                                items = state.heroItems,
                                favoriteIds = state.favoriteIds,
                                compositeKeyOf = compositeKeyOf,
                                onWatchClick = { item -> onWatchNow(compositeKeyOf(item)) },
                                onDetailsClick = { item -> onOpenMedia(compositeKeyOf(item)) },
                                onToggleFavorite = viewModel::toggleFavorite
                            )
                        }
                        else -> {
                            EmptyLibraryHeroCard(
                                errorMessage = state.errorMessage,
                                onOpenPlugins = onOpenPlugins,
                                onRetry = { viewModel.refresh(force = true) },
                                modifier = Modifier.padding(top = 92.dp)
                            )
                        }
                    }

                    // Translucent edge-to-edge top bar floating cleanly above hero artwork
                    HomeTopOverlayBar(
                        hasUnreadNotification = hasUnreadNotification,
                        hasFavorites = state.favoriteIds.isNotEmpty(),
                        onNotificationsClick = { showNotificationsSheet = true },
                        onProfileClick = { showProfileSheet = true }
                    )
                }
            }

            item(key = "home_quick_filters_and_update", contentType = "quick_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    HomeUpdateBanner(
                        state = updateState,
                        dismissedVersionCode = dismissedUpdateVersionCode,
                        onUpdateNowClick = onUpdateNowClick,
                        onDismissClick = onDismissUpdateBanner
                    )

                    if (state.hasAnyCatalogContent || state.activeSourceCount > 0) {
                        HomeSegmentedFilterBar(
                            selectedFilter = state.selectedQuickFilter,
                            onSelectFilter = viewModel::selectQuickFilter
                        )
                    }
                }
            }

            if (state.continueWatching.isNotEmpty()) {
                item(key = "continue_watching_section", contentType = "continue_rail") {
                    val rowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
                    val openContinueAll = remember(onOpenSection) {
                        { onOpenSection("continue_watching", "متابعة المشاهدة") }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SectionHeaderRow(
                            title = "متابعة المشاهدة",
                            subtitle = "${state.continueWatching.size} عمل",
                            countBadge = state.continueWatching.size,
                            sectionId = "continue_watching",
                            onSeeAllClick = openContinueAll
                        )
                        LazyRow(
                            state = rowState,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = state.continueWatching,
                                key = { it.mediaKey },
                                contentType = { "continue_card" }
                            ) { entry ->
                                val openEntry = remember(entry.mediaId, onOpenMedia) {
                                    { onOpenMedia(entry.mediaId) }
                                }
                                ContinueWatchingCard(
                                    item = entry,
                                    onClick = openEntry
                                )
                            }
                        }
                    }
                }
            }

            if (state.continueEpisodes.isNotEmpty()) {
                item(key = "continue_episodes_section", contentType = "continue_rail") {
                    val rowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
                    val openEpisodesAll = remember(onOpenSection) {
                        { onOpenSection("continue_episodes", "أكمل مشاهدة الحلقات") }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SectionHeaderRow(
                            title = "أكمل مشاهدة الحلقات",
                            subtitle = "${state.continueEpisodes.size} حلقة",
                            countBadge = state.continueEpisodes.size,
                            sectionId = "continue_episodes",
                            onSeeAllClick = openEpisodesAll
                        )
                        LazyRow(
                            state = rowState,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = state.continueEpisodes,
                                key = { "ep_${it.mediaKey}" },
                                contentType = { "continue_card" }
                            ) { entry ->
                                val openEntry = remember(entry.mediaId, onOpenMedia) {
                                    { onOpenMedia(entry.mediaId) }
                                }
                                ContinueWatchingCard(
                                    item = entry,
                                    onClick = openEntry
                                )
                            }
                        }
                    }
                }
            }

            items(
                items = state.curatedSections,
                key = { it.id },
                contentType = { "media_section" }
            ) { section ->
                val openSectionAction = remember(section.id, section.title, onOpenSection) {
                    { onOpenSection(section.id, section.title) }
                }
                MediaSectionRail(
                    sectionId = section.id,
                    title = section.title,
                    subtitle = section.totalCount?.let { "$it عمل" },
                    items = section.items,
                    watchedMediaIds = state.watchedMediaIds,
                    progressByMediaId = state.progressByMediaId,
                    compositeKeyOf = compositeKeyOf,
                    onOpenMedia = onOpenMedia,
                    onPlayMedia = onWatchNow,
                    onSeeAllClick = openSectionAction
                )
            }

            if (state.availableGenres.isNotEmpty()) {
                item(key = "genre_chips_bar", contentType = "genre_strip") {
                    val genreRowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "تصفح حسب التصنيف",
                            color = CifliXTextSecondary.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        LazyRow(
                            state = genreRowState,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "genre_all", contentType = "genre_pill") {
                                GenreChipPill(
                                    label = "كل التصنيفات",
                                    selected = state.selectedGenre == null,
                                    onClick = { viewModel.selectGenre(null) }
                                )
                            }
                            items(
                                items = state.availableGenres,
                                key = { it },
                                contentType = { "genre_pill" }
                            ) { genre ->
                                val selectGenreAction = remember(genre, viewModel) {
                                    { viewModel.selectGenre(genre) }
                                }
                                GenreChipPill(
                                    label = genre,
                                    selected = state.selectedGenre.equals(genre, ignoreCase = true),
                                    onClick = selectGenreAction
                                )
                            }
                        }
                    }
                }
            }

            items(
                items = state.pluginSections,
                key = { "plugin_${it.id}" },
                contentType = { "media_section" }
            ) { section ->
                val openPluginSection = remember(section.id, section.title, onOpenSection) {
                    { onOpenSection(section.id, section.title) }
                }
                MediaSectionRail(
                    sectionId = "plugin_${section.id}",
                    title = section.title,
                    subtitle = (section.totalCount ?: section.items.size).takeIf { it > 0 }?.let { "$it عمل" },
                    items = section.items,
                    watchedMediaIds = state.watchedMediaIds,
                    progressByMediaId = state.progressByMediaId,
                    compositeKeyOf = compositeKeyOf,
                    onOpenMedia = onOpenMedia,
                    onPlayMedia = onWatchNow,
                    onSeeAllClick = openPluginSection
                )
            }
        }
    }

    if (showNotificationsSheet) {
        HomeNotificationsBottomSheet(
            state = state,
            updateState = updateState,
            onDismiss = { showNotificationsSheet = false },
            onOpenUpdates = {
                showNotificationsSheet = false
                onOpenUpdates()
            },
            onOpenPlugins = {
                showNotificationsSheet = false
                onOpenPlugins()
            }
        )
    }

    if (showProfileSheet) {
        HomeProfileBottomSheet(
            state = state,
            accountEmail = accountState.email,
            onDismiss = { showProfileSheet = false },
            onOpenLibrary = {
                showProfileSheet = false
                onOpenLibrary()
            },
            onOpenPlugins = {
                showProfileSheet = false
                onOpenPlugins()
            },
            onOpenSettings = {
                showProfileSheet = false
                onOpenSettings()
            },
            onOpenAccount = {
                showProfileSheet = false
                showAccountSheet = true
            }
        )
    }

    if (showAccountSheet) {
        AccountAccessSheet(onDismiss = { showAccountSheet = false })
    }
}

@Composable
private fun HomeTopOverlayBar(
    hasUnreadNotification: Boolean,
    hasFavorites: Boolean,
    onNotificationsClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = 0.78f),
                    0.65f to Color.Black.copy(alpha = 0.36f),
                    1.0f to Color.Transparent
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // RTL Start (Right side on Arabic screen): Crisp CifliX Vector Logo
        CifliXBrandLogo(
            textSize = 27.sp,
            xHeight = 33.dp
        )

        // RTL End (Left side on Arabic screen): Notification Bell + Circular Avatar with Crown Badge
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(onClick = onNotificationsClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsNone,
                    contentDescription = "التنبيهات والتحديثات",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
                if (hasUnreadNotification) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 7.dp, end = 8.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(CifliXOrange)
                            .border(1.dp, Color.Black, CircleShape)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clickable(onClick = onProfileClick),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    CifliXSurfaceVariant,
                                    CifliXSurfaceElevated
                                )
                            )
                        )
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color(0xFFF6C453),
                                    CifliXAmber,
                                    CifliXOrange
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "حسابي ومكتبتي",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Surface(
                    color = Color(0xFFF6C453),
                    shape = CircleShape,
                    border = BorderStroke(1.2.dp, Color.Black),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 1.dp, y = 1.dp)
                        .size(16.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (hasFavorites) Icons.Rounded.Favorite else Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCarouselBanner(
    items: List<MediaItem>,
    favoriteIds: Set<String>,
    compositeKeyOf: (MediaItem) -> String,
    onWatchClick: (MediaItem) -> Unit,
    onDetailsClick: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(items.size, pagerState.isScrollInProgress) {
        if (items.size > 1 && !pagerState.isScrollInProgress) {
            while (true) {
                delay(5500L)
                if (!pagerState.isScrollInProgress && items.size > 1) {
                    val next = (pagerState.currentPage + 1) % items.size
                    pagerState.animateScrollToPage(next)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val item = items[page]
            val key = compositeKeyOf(item)
            FullBleedHeroSlide(
                item = item,
                isFavorite = key in favoriteIds,
                onWatchClick = { onWatchClick(item) },
                onDetailsClick = { onDetailsClick(item) },
                onToggleFavorite = { onToggleFavorite(item) }
            )
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { idx ->
                    val active = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(
                        targetValue = if (active) 22.dp else 6.dp,
                        label = "hero_dot_width"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (active) Color(0xFFF6C453) else Color.White.copy(alpha = 0.28f),
                        label = "hero_dot_color"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(dotWidth)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun FullBleedHeroSlide(
    item: MediaItem,
    isFavorite: Boolean,
    onWatchClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val watchInteraction = remember { MutableInteractionSource() }
    val watchPressed by watchInteraction.collectIsPressedAsState()
    val watchScale by animateFloatAsState(
        targetValue = if (watchPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "heroWatchScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(476.dp)
            .background(CifliXBlack)
            .clickable(onClick = onDetailsClick)
    ) {
        val imageUrl = item.backdropUrl ?: item.posterUrl
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Cinema vertical multi-stop gradient melting seamlessly into pure #000000
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.62f),
                        0.26f to Color.Black.copy(alpha = 0.14f),
                        0.55f to Color.Black.copy(alpha = 0.45f),
                        0.78f to Color.Black.copy(alpha = 0.86f),
                        1.0f to CifliXBlack
                    )
                )
        )

        // Subtle side vignette behind Arabic text area (RTL Start = Right)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Black.copy(alpha = 0.18f),
                        0.55f to Color.Black.copy(alpha = 0.38f),
                        1.0f to Color.Black.copy(alpha = 0.68f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val subtitleMeta = buildList {
                add(mediaTypeArabicLabel(item.type))
                item.year?.let { add(it.toString()) }
                item.rating?.takeIf { it > 0.0 }?.let { r ->
                    add("★ ${String.format(Locale.US, "%.1f", r)}")
                }
                item.genres.take(2).forEach { g -> if (g.isNotBlank()) add(g) }
            }.joinToString(" • ")

            if (subtitleMeta.isNotBlank()) {
                Text(
                    text = subtitleMeta,
                    color = Color(0xFFF6C453),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        letterSpacing = 0.3.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = item.title,
                color = Color.White,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 28.sp,
                    lineHeight = 34.sp
                ),
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (!item.description.isNullOrBlank()) {
                Text(
                    text = item.description,
                    color = Color.White.copy(alpha = 0.80f),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Strictly real metadata badges (4K UHD / HDR / Dolby Atmos) - hidden when absent
            CifliXHeroQualityTagsRow(
                tags = item.qualityTags,
                modifier = Modifier.padding(top = 2.dp)
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .height(46.dp)
                        .graphicsLayer {
                            scaleX = watchScale
                            scaleY = watchScale
                        }
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFF6C453),
                                    CifliXAmber,
                                    Color(0xFFD9931E)
                                )
                            )
                        )
                        .clickable(
                            interactionSource = watchInteraction,
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onWatchClick()
                            }
                        ),
                    color = Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "مشاهدة الآن",
                            color = Color.Black,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Circular (+) / (✓) Toggle Favorite Button matching reference screenshot
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFavorite()
                    },
                    shape = CircleShape,
                    color = if (isFavorite) CifliXAmberSoft.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.60f),
                    border = BorderStroke(
                        width = 1.2.dp,
                        color = if (isFavorite) Color(0xFFF6C453) else Color.White.copy(alpha = 0.34f)
                    ),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (isFavorite) "في المفضلة" else "أضف للمفضلة",
                            tint = if (isFavorite) Color(0xFFF6C453) else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSegmentedFilterBar(
    selectedFilter: HomeQuickFilter,
    onSelectFilter: (HomeQuickFilter) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val filters = remember { HomeQuickFilter.entries }
    val selectedIndex = filters.indexOf(selectedFilter).coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.84f,
            stiffness = 520f
        ),
        label = "segmentedCategoryIndex"
    )
    val trackShape = remember { RoundedCornerShape(18.dp) }
    val indicatorShape = remember { RoundedCornerShape(14.dp) }
    val indicatorBrush = remember {
        Brush.horizontalGradient(
            listOf(
                Color(0xFFF6C453),
                CifliXAmber,
                Color(0xFFD99A26)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(trackShape)
            .background(Color(0xFF0D0D12))
            .border(0.85.dp, Color.White.copy(alpha = 0.09f), trackShape)
            .padding(4.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
        ) {
            val count = filters.size.coerceAtLeast(1)
            val segmentWidth = maxWidth / count

            // Snappy spring-animated sliding golden indicator behind active segment
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = segmentWidth * animatedIndex)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(indicatorShape)
                    .background(indicatorBrush)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                filters.forEach { filter ->
                    val selected = filter == selectedFilter
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) Color(0xFF100B00) else Color(0xFFB4BAC7),
                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 140),
                        label = "segmentTextColor"
                    )
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(indicatorShape)
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) {
                                if (!selected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectFilter(filter)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter.label,
                            color = labelColor,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) CifliXAmber else Color(0xFF101016),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(
            0.8.dp,
            if (selected) Color(0xFFF6C453) else Color.White.copy(alpha = 0.09f)
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else CifliXTextSecondary,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun MediaSectionRail(
    sectionId: String,
    title: String,
    subtitle: String?,
    items: List<MediaItem>,
    watchedMediaIds: Set<String>,
    progressByMediaId: Map<String, Float>,
    compositeKeyOf: (MediaItem) -> String,
    onOpenMedia: (String) -> Unit,
    onPlayMedia: (String) -> Unit,
    onSeeAllClick: () -> Unit
) {
    val rowState = rememberSaveable(sectionId, saver = LazyListState.Saver) {
        LazyListState()
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionHeaderRow(
            title = title,
            subtitle = subtitle,
            countBadge = items.size,
            sectionId = sectionId,
            onSeeAllClick = onSeeAllClick
        )
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = items,
                key = { compositeKeyOf(it) },
                contentType = { "poster_card" }
            ) { media ->
                val key = compositeKeyOf(media)
                val openAction = remember(key, onOpenMedia) { { onOpenMedia(key) } }
                MediaPosterCard(
                    item = media,
                    onClick = openAction,
                    onPlayClick = { onPlayMedia(key) },
                    isWatched = key in watchedMediaIds,
                    progressFraction = progressByMediaId[key]
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryHeroCard(
    errorMessage: String?,
    onOpenPlugins: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(CifliXSurfaceElevated)
            .border(1.dp, CifliXCardBorder, RoundedCornerShape(22.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = CifliXAmberSoft,
            shape = CircleShape,
            modifier = Modifier.size(54.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = CifliXAmber,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Text(
            text = if (errorMessage != null) "تعذر تحميل العناوين" else "المكتبة بانتظار مصادرك",
            style = MaterialTheme.typography.titleLarge,
            color = if (errorMessage != null) CifliXError else CifliXAmber,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = errorMessage
                ?: "أضف مستودع CloudStream (CS3) مثل Shabakaty Cinemana أو رابط Nuvio / JSON من صفحة الإضافات لبدء المشاهدة فوراً.",
            style = MaterialTheme.typography.bodyMedium,
            color = CifliXTextSecondary,
            textAlign = TextAlign.Center
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onOpenPlugins,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CifliXAmber,
                    contentColor = Color.Black
                )
            ) {
                Text("الانتقال إلى الإضافات", fontWeight = FontWeight.Bold)
            }
            if (errorMessage != null) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, CifliXCardBorder)
                ) {
                    Text("إعادة المحاولة", color = CifliXTextPrimary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeNotificationsBottomSheet(
    state: HomeUiState,
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenPlugins: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CifliXSurface,
        contentColor = CifliXTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "مركز الإشعارات والتحديثات",
                style = MaterialTheme.typography.titleLarge,
                color = CifliXTextPrimary,
                fontWeight = FontWeight.ExtraBold
            )

            // Real App Update status card
            val updateLine = when (updateState) {
                is UpdateUiState.Available -> "يتوفر إصدار جديد v${updateState.manifest.versionName} جاهز للتنزيل."
                is UpdateUiState.Downloading -> "جاري تنزيل التحديث (${updateState.progressPercent}%)"
                is UpdateUiState.Verifying -> "جاري التحقق من التوقيع وبصمة SHA-256..."
                is UpdateUiState.ReadyToInstall -> "الإصدار v${updateState.manifest.versionName} جاهز للتثبيت."
                is UpdateUiState.UpToDate -> "التطبيق محدث على أحدث إصدار متاح."
                UpdateUiState.Checking -> "جاري التحقق من وجود تحديثات..."
                is UpdateUiState.Error -> updateState.message
                else -> "اضغط للتحقق من أحدث إصدارات CifliX الرسمية."
            }
            Surface(
                color = CifliXSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.38f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenUpdates)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = CifliXAmberSoft,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = CifliXAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "حالة تحديث التطبيق",
                            color = CifliXTextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = updateLine,
                            color = CifliXTextSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Real Connected Sources status card
            Surface(
                color = CifliXSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CifliXCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenPlugins)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (state.activeSourceCount > 0) CifliXSuccess.copy(alpha = 0.16f) else CifliXAmberSoft,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = if (state.activeSourceCount > 0) CifliXSuccess else CifliXAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "المصادر والإضافات المتصلة",
                            color = CifliXTextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.activeSourceCount > 0) {
                                "${state.activeSourceCount} مصادر نشطة • ${state.curatedSections.size + state.pluginSections.size} أقسام محملة"
                            } else {
                                "لا توجد مصادر مفعّلة حالياً. اضغط لإدارة الإضافات."
                            },
                            color = CifliXTextSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeProfileBottomSheet(
    state: HomeUiState,
    accountEmail: String?,
    onDismiss: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CifliXSurface,
        contentColor = CifliXTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                CifliXBrandLogo(textSize = 22.sp, xHeight = 27.dp)
                Surface(
                    color = CifliXAmberSoft,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${state.activeSourceCount} مصادر نشطة",
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Button(
                onClick = onOpenAccount,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CifliXAmber,
                    contentColor = Color.Black
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (accountEmail.isNullOrBlank()) "تسجيل الدخول / حسابي" else "حسابي • $accountEmail",
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Real local user stats row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileStatBox(
                    icon = Icons.Rounded.Favorite,
                    label = "المفضلة",
                    value = "${state.favoriteIds.size}",
                    modifier = Modifier.weight(1f)
                )
                ProfileStatBox(
                    icon = Icons.Rounded.History,
                    label = "متابعة",
                    value = "${state.continueWatching.size}",
                    modifier = Modifier.weight(1f)
                )
                ProfileStatBox(
                    icon = Icons.Rounded.Check,
                    label = "مكتمل",
                    value = "${state.watchedMediaIds.size}",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenLibrary,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CifliXAmber,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Bookmarks, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مكتبتي", fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = onOpenPlugins,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CifliXCardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = CifliXAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("الإضافات", color = CifliXTextPrimary, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CifliXCardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = CifliXTextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("الإعدادات", color = CifliXTextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ProfileStatBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CifliXSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CifliXCardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CifliXAmber,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                color = CifliXTextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                color = CifliXTextSecondary,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
