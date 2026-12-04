package com.ciflix.app.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ciflix.app.domain.model.MediaItem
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
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXSurfaceVariant
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary
import com.ciflix.app.ui.update.HomeUpdateBanner
import com.ciflix.app.update.UpdateUiState
import kotlinx.coroutines.delay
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
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pullState = rememberPullToRefreshState()
    val listState = rememberLazyListState()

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
                modifier = Modifier.align(Alignment.TopCenter)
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
            contentPadding = PaddingValues(bottom = 28.dp + bottomPadding),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item(key = "home_top_bar_and_hero") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HomeTranslucentHeader(
                        activeSourceCount = state.activeSourceCount,
                        selectedFilter = state.selectedQuickFilter,
                        onSelectFilter = viewModel::selectQuickFilter,
                        onRefreshClick = { viewModel.refresh(force = true) }
                    )

                    HomeUpdateBanner(
                        state = updateState,
                        dismissedVersionCode = dismissedUpdateVersionCode,
                        onUpdateNowClick = onUpdateNowClick,
                        onDismissClick = onDismissUpdateBanner,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    when {
                        state.isLoading && !state.hasAnyCatalogContent -> {
                            HomeSkeletonLoading()
                        }
                        state.heroItems.isNotEmpty() -> {
                            HeroCarouselBanner(
                                items = state.heroItems,
                                onWatchClick = { item -> onWatchNow(viewModel.compositeKey(item)) },
                                onDetailsClick = { item -> onOpenMedia(viewModel.compositeKey(item)) }
                            )
                        }
                        else -> {
                            EmptyLibraryHeroCard(
                                errorMessage = state.errorMessage,
                                onOpenPlugins = onOpenPlugins,
                                onRetry = { viewModel.refresh(force = true) }
                            )
                        }
                    }
                }
            }

            if (state.continueWatching.isNotEmpty()) {
                item(key = "continue_watching_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeaderRow(
                            title = "متابعة المشاهدة",
                            subtitle = "استأنف من آخر لحظة توقفت عندها",
                            countBadge = state.continueWatching.size,
                            onSeeAllClick = { onOpenSection("continue_watching", "متابعة المشاهدة") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.continueWatching, key = { it.mediaKey }) { entry ->
                                ContinueWatchingCard(
                                    item = entry,
                                    onClick = { onOpenMedia(entry.mediaId) }
                                )
                            }
                        }
                    }
                }
            }

            if (state.continueEpisodes.isNotEmpty()) {
                item(key = "continue_episodes_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeaderRow(
                            title = "أكمل مشاهدة الحلقات",
                            subtitle = "حلقات لم تكتمل بعد",
                            countBadge = state.continueEpisodes.size,
                            onSeeAllClick = { onOpenSection("continue_episodes", "أكمل مشاهدة الحلقات") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.continueEpisodes, key = { "ep_${it.mediaKey}" }) { entry ->
                                ContinueWatchingCard(
                                    item = entry,
                                    onClick = { onOpenMedia(entry.mediaId) }
                                )
                            }
                        }
                    }
                }
            }

            if (state.availableGenres.isNotEmpty()) {
                item(key = "genre_chips_bar") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeaderRow(
                            title = "حسب التصنيف",
                            subtitle = if (state.selectedGenre != null) "التصنيف المحدد: ${state.selectedGenre}" else null
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "genre_all") {
                                GenreChipPill(
                                    label = "الكل",
                                    selected = state.selectedGenre == null,
                                    onClick = { viewModel.selectGenre(null) }
                                )
                            }
                            items(state.availableGenres, key = { it }) { genre ->
                                GenreChipPill(
                                    label = genre,
                                    selected = state.selectedGenre.equals(genre, ignoreCase = true),
                                    onClick = { viewModel.selectGenre(genre) }
                                )
                            }
                        }
                    }
                }
            }

            items(state.curatedSections, key = { it.id }) { section ->
                MediaSectionRail(
                    title = section.title,
                    subtitle = section.totalCount?.let { "$it عمل" },
                    items = section.items,
                    watchedMediaIds = state.watchedMediaIds,
                    progressByMediaId = state.progressByMediaId,
                    compositeKeyOf = viewModel::compositeKey,
                    onOpenMedia = onOpenMedia,
                    onSeeAllClick = { onOpenSection(section.id, section.title) }
                )
            }

            items(state.pluginSections, key = { "plugin_${it.id}" }) { section ->
                MediaSectionRail(
                    title = section.title,
                    subtitle = (section.totalCount ?: section.items.size).takeIf { it > 0 }?.let { "$it عمل" },
                    items = section.items,
                    watchedMediaIds = state.watchedMediaIds,
                    progressByMediaId = state.progressByMediaId,
                    compositeKeyOf = viewModel::compositeKey,
                    onOpenMedia = onOpenMedia,
                    onSeeAllClick = { onOpenSection(section.id, section.title) }
                )
            }
        }
    }
}

@Composable
private fun HomeTranslucentHeader(
    activeSourceCount: Int,
    selectedFilter: HomeQuickFilter,
    onSelectFilter: (HomeQuickFilter) -> Unit,
    onRefreshClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        CifliXBlack,
                        CifliXSurface.copy(alpha = 0.94f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(top = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "CifliX",
                    style = MaterialTheme.typography.displaySmall,
                    color = CifliXAmber,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    color = CifliXAmberSoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = if (activeSourceCount > 0) "$activeSourceCount مصادر نشطة" else "بلا مصادر",
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            IconButton(
                onClick = onRefreshClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(CifliXSurfaceElevated)
                    .border(1.dp, CifliXCardBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "تحديث",
                    tint = CifliXTextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(HomeQuickFilter.entries, key = { it.name }) { filter ->
                val selected = filter == selectedFilter
                Surface(
                    color = if (selected) CifliXAmber else CifliXSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) CifliXAmber else CifliXCardBorder
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectFilter(filter) }
                ) {
                    Text(
                        text = filter.label,
                        color = if (selected) Color.Black else CifliXTextPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroCarouselBanner(
    items: List<MediaItem>,
    onWatchClick: (MediaItem) -> Unit,
    onDetailsClick: (MediaItem) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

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

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val item = items[page]
            HeroSlideCard(
                item = item,
                onWatchClick = { onWatchClick(item) },
                onDetailsClick = { onDetailsClick(item) }
            )
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { idx ->
                    val active = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(
                        targetValue = if (active) 22.dp else 7.dp,
                        label = "hero_dot_width"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (active) CifliXAmber else CifliXCardBorder,
                        label = "hero_dot_color"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(dotWidth)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSlideCard(
    item: MediaItem,
    onWatchClick: () -> Unit,
    onDetailsClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(392.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(CifliXSurfaceElevated)
            .border(1.dp, CifliXCardBorder, RoundedCornerShape(22.dp))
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

        // Cinema multi-stop AMOLED scrim for sharp readability in Arabic RTL
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.35f),
                        0.38f to Color.Black.copy(alpha = 0.18f),
                        0.68f to Color.Black.copy(alpha = 0.78f),
                        1.0f to CifliXBlack.copy(alpha = 0.98f)
                    )
                )
        )

        // Top metadata row (type + source + rating)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Text(
                    text = "${mediaTypeArabicLabel(item.type)} • ${item.pluginName}",
                    color = CifliXAmber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            val safeRating = item.rating?.takeIf { it > 0.0 }
            if (safeRating != null) {
                Surface(
                    color = Color.Black.copy(alpha = 0.74f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = CifliXAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", safeRating),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Bottom Title, Description, Year/Genres, Watch & Details CTAs
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val subtitleMeta = buildList {
                item.year?.let { add(it.toString()) }
                item.genres.take(2).forEach { g -> if (g.isNotBlank()) add(g) }
            }.joinToString(" • ")

            if (subtitleMeta.isNotBlank()) {
                Text(
                    text = subtitleMeta,
                    color = CifliXOrange,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = item.title,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (!item.description.isNullOrBlank()) {
                Text(
                    text = item.description,
                    color = CifliXTextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onWatchClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CifliXAmber,
                        contentColor = Color.Black
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                    modifier = Modifier.weight(1.15f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مشاهدة", fontWeight = FontWeight.ExtraBold)
                }

                OutlinedButton(
                    onClick = onDetailsClick,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.55f),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("التفاصيل", fontWeight = FontWeight.SemiBold)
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
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        },
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = CifliXAmber,
            selectedLabelColor = Color.Black,
            containerColor = CifliXSurfaceElevated,
            labelColor = CifliXTextPrimary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = CifliXCardBorder,
            selectedBorderColor = CifliXAmber
        )
    )
}

@Composable
private fun MediaSectionRail(
    title: String,
    subtitle: String?,
    items: List<MediaItem>,
    watchedMediaIds: Set<String>,
    progressByMediaId: Map<String, Float>,
    compositeKeyOf: (MediaItem) -> String,
    onOpenMedia: (String) -> Unit,
    onSeeAllClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeaderRow(
            title = title,
            subtitle = subtitle,
            countBadge = items.size,
            onSeeAllClick = onSeeAllClick
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = items,
                key = { compositeKeyOf(it) }
            ) { media ->
                val key = compositeKeyOf(media)
                MediaPosterCard(
                    item = media,
                    onClick = { onOpenMedia(key) },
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
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CifliXSurfaceElevated)
            .border(1.dp, CifliXCardBorder, RoundedCornerShape(20.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = CifliXAmberSoft,
            shape = CircleShape,
            modifier = Modifier.size(52.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = CifliXAmber,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Text(
            text = if (errorMessage != null) "تعذر تحميل العناوين" else "المكتبة بانتظار مصادرك",
            style = MaterialTheme.typography.titleLarge,
            color = if (errorMessage != null) CifliXError else CifliXAmber,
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
                shape = RoundedCornerShape(12.dp),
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
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CifliXCardBorder)
                ) {
                    Text("إعادة المحاولة", color = CifliXTextPrimary)
                }
            }
        }
    }
}
