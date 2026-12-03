package com.ciflix.app.ui.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ciflix.app.domain.model.CastMember
import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.ui.components.MediaPosterCard
import com.ciflix.app.ui.components.SectionHeaderRow
import com.ciflix.app.ui.components.ShimmerBox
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
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    onPlaySession: (mediaKey: String) -> Unit,
    onOpenMedia: (compositeKey: String) -> Unit = {},
    viewModel: DetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var storyExpanded by remember(viewModel.compositeKey) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack)
    ) {
        when {
            state.isLoading && state.item == null -> {
                DetailSkeletonLoading(onBack = onBack)
            }
            state.item == null -> {
                DetailErrorState(
                    message = state.error ?: "تعذر تحميل تفاصيل العمل.",
                    onRetry = viewModel::loadDetail,
                    onBack = onBack
                )
            }
            else -> {
                val item = state.item!!
                val activeSeasonGroup = if (item.seasons.isNotEmpty()) {
                    item.seasons.firstOrNull { it.season == state.selectedSeason } ?: item.seasons.first()
                } else null

                val listState = rememberLazyListState()
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CifliXBlack)
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // 1. High-res Backdrop + Poster + Dual Titles + Real Rating + Inline Key Facts
                    item(key = "detail_hero_header") {
                        DetailHeroHeader(
                            item = item,
                            onBack = onBack
                        )
                    }

                    // 2. Crisp Genre Pills & Additional Facts
                    item(key = "detail_facts_and_genres") {
                        DetailFactsAndGenresSection(item = item)
                    }

                    // 3. Dedicated Gold "تشغيل" CTA + Independent "المفضلة" & "المشاهدة لاحقاً" Buttons
                    item(key = "detail_actions_row") {
                        val primaryEpisode = if (item.seasons.isNotEmpty()) {
                            state.resumeEpisode ?: item.seasons.firstOrNull()?.episodes?.firstOrNull()
                        } else null

                        DetailActionsBlock(
                            movieResumeFraction = state.movieResumeFraction,
                            primaryEpisode = primaryEpisode,
                            isResumingEpisode = state.resumeEpisode != null,
                            isFavorite = state.isFavorite,
                            isWatchLater = state.isWatchLater,
                            onWatchClick = { viewModel.loadStreams(primaryEpisode) },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onToggleWatchLater = viewModel::toggleWatchLater
                        )
                    }

                    // 4. Story / Synopsis (strictly hidden if blank)
                    val plot = item.description?.trim()
                    if (!plot.isNullOrBlank()) {
                        item(key = "detail_synopsis") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeaderRow(title = "القصة")
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(CifliXSurfaceElevated)
                                        .border(1.dp, CifliXCardBorder, RoundedCornerShape(16.dp))
                                        .clickable { storyExpanded = !storyExpanded }
                                        .animateContentSize(animationSpec = tween(240, easing = FastOutSlowInEasing))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = plot,
                                        color = CifliXTextSecondary,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            lineHeight = 23.sp
                                        ),
                                        maxLines = if (storyExpanded) Int.MAX_VALUE else 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (plot.length > 150) {
                                        Text(
                                            text = if (storyExpanded) "عرض أقل" else "قراءة المزيد",
                                            color = CifliXAmber,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Cast Section with photos, names & roles (strictly hidden if empty)
                    if (item.cast.isNotEmpty()) {
                        item(key = "detail_cast") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeaderRow(
                                    title = "طاقم التمثيل",
                                    countBadge = item.cast.size
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(
                                        items = item.cast,
                                        key = { "${it.name}_${it.role.orEmpty()}" }
                                    ) { actor ->
                                        CastMemberCard(member = actor)
                                    }
                                }
                            }
                        }
                    }

                    // 6. Director & Writers (strictly hidden if both empty)
                    if (item.directors.isNotEmpty() || item.writers.isNotEmpty()) {
                        item(key = "detail_crew") {
                            DetailCrewSection(
                                directors = item.directors,
                                writers = item.writers
                            )
                        }
                    }

                    // 7. Seasons & Episodes (thumbnails, runtime, overview, watch progress)
                    if (activeSeasonGroup != null) {
                        item(key = "detail_seasons_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeaderRow(
                                    title = "المواسم والحلقات",
                                    subtitle = "${activeSeasonGroup.episodes.size} حلقة"
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(item.seasons, key = { it.season }) { seasonGroup ->
                                        val selected = activeSeasonGroup.season == seasonGroup.season
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.selectSeason(seasonGroup.season) },
                                            label = {
                                                Text(
                                                    text = seasonGroup.name,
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
                                }
                            }
                        }

                        items(
                            items = activeSeasonGroup.episodes,
                            key = { "ep_${it.id}" }
                        ) { ep ->
                            EpisodeDetailCard(
                                episode = ep,
                                fallbackBackdrop = item.backdropUrl ?: item.posterUrl,
                                progressFraction = state.episodeProgressById[ep.id],
                                isWatched = ep.id in state.watchedEpisodeIds,
                                onClick = { viewModel.loadStreams(ep) }
                            )
                        }
                    }

                    // 8. Similar Works (strictly hidden if empty)
                    if (state.similarWorks.isNotEmpty()) {
                        item(key = "detail_similar_works") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeaderRow(
                                    title = "أعمال مشابهة",
                                    countBadge = state.similarWorks.size
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(
                                        items = state.similarWorks,
                                        key = { "sim_${viewModel.compositeKeyOf(it)}" }
                                    ) { sim ->
                                        MediaPosterCard(
                                            item = sim,
                                            onClick = { onOpenMedia(viewModel.compositeKeyOf(sim)) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 11. Real Watch Sources Sheet (preserving loadLinks + headers + Media3 launch)
        if (state.showStreamsSheet) {
            ModalBottomSheet(
                onDismissRequest = viewModel::dismissStreamsSheet,
                containerColor = CifliXSurface,
                contentColor = CifliXTextPrimary
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.activeEpisode?.let { "مصادر ${it.title}" } ?: "مصادر المشاهدة الحقيقية",
                        style = MaterialTheme.typography.titleLarge,
                        color = CifliXAmber
                    )

                    when {
                        state.isResolvingStreams -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(vertical = 18.dp)
                            ) {
                                CircularProgressIndicator(color = CifliXAmber, modifier = Modifier.size(26.dp))
                                Text(
                                    text = "جاري استدعاء المصادر والتحقق من روابط التشغيل المباشرة...",
                                    color = CifliXTextPrimary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        state.resolvedStreams.isEmpty() -> {
                            Surface(
                                color = CifliXSurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CifliXError.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = state.streamError ?: "لم يتم العثور على روابط فيديو قابلة للتشغيل.",
                                    color = CifliXError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                        else -> {
                            state.resolvedStreams.forEachIndexed { idx, source ->
                                Surface(
                                    color = CifliXSurfaceElevated,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, CifliXCardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            viewModel.preparePlaybackSession(idx)?.let(onPlaySession)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = source.title,
                                                color = CifliXTextPrimary,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = listOfNotNull(
                                                        source.pluginName,
                                                        source.container.name,
                                                        source.quality
                                                    ).joinToString(" • "),
                                                    color = CifliXTextSecondary,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                                if (source.verified) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Verified,
                                                        contentDescription = "متحقق",
                                                        tint = CifliXSuccess,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                if (source.subtitles.isNotEmpty() || state.resolvedSubtitles.isNotEmpty()) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Subtitles,
                                                        contentDescription = "ترجمة",
                                                        tint = CifliXAmber,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Surface(
                                            color = CifliXAmber,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "تشغيل",
                                                color = Color.Black,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailHeroHeader(
    item: MediaItem,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(376.dp)
    ) {
        val backdrop = item.backdropUrl ?: item.posterUrl
        if (!backdrop.isNullOrBlank()) {
            AsyncImage(
                model = backdrop,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CifliXSurfaceElevated)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.62f),
                        0.36f to Color.Black.copy(alpha = 0.28f),
                        0.70f to CifliXBlack.copy(alpha = 0.88f),
                        1.0f to CifliXBlack
                    )
                )
        )

        // Floating Top Bar: Back + Source Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.68f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                    tint = Color.White
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.42f))
            ) {
                Text(
                    text = "${mediaTypeArabicLabel(item.type)} • ${item.pluginName}",
                    color = CifliXAmber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Poster + Title + Compact Facts + Real Rating at bottom of hero
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .width(114.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CifliXSurfaceElevated)
                    .border(1.2.dp, CifliXCardBorder, RoundedCornerShape(16.dp))
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = item.title.take(2),
                        color = CifliXAmber,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (!item.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.posterUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.title,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                val original = item.originalTitle?.trim()
                if (!original.isNullOrBlank() && !original.equals(item.title, ignoreCase = true)) {
                    Text(
                        text = original,
                        color = CifliXTextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val quickMeta = buildList {
                    item.year?.let { add(it.toString()) }
                    item.runtimeMinutes?.takeIf { it > 0 }?.let { add(formatRuntimeArabic(it)) }
                    item.ageRating?.takeIf { it.isNotBlank() }?.let { add(it) }
                }.joinToString(" • ")

                if (quickMeta.isNotBlank()) {
                    Text(
                        text = quickMeta,
                        color = CifliXTextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val safeRating = item.rating?.takeIf { it > 0.0 }
                if (safeRating != null) {
                    val sourceTag = item.ratingSource?.takeIf { it.isNotBlank() }
                        ?: if (!item.imdbId.isNullOrBlank()) "IMDb" else item.pluginName
                    Surface(
                        color = CifliXAmberSoft,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = CifliXAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", safeRating),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "• $sourceTag",
                                color = CifliXAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            item.ratingVoteCount?.takeIf { it > 0 }?.let { votes ->
                                Text(
                                    text = "(${formatCompactVotes(votes)})",
                                    color = CifliXTextSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailFactsAndGenresSection(item: MediaItem) {
    val extraFacts = buildList {
        item.country?.takeIf { it.isNotBlank() }?.let { add(it) }
        item.language?.takeIf { it.isNotBlank() }?.let { add(it) }
        if (item.seasons.isNotEmpty()) {
            add("${item.seasons.size} مواسم")
            val totalEps = item.seasons.sumOf { it.episodes.size }
            if (totalEps > 0) add("$totalEps حلقة")
        }
    }
    if (extraFacts.isEmpty() && item.genres.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (extraFacts.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                extraFacts.forEach { fact ->
                    Surface(
                        color = CifliXSurfaceElevated,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, CifliXCardBorder)
                    ) {
                        Text(
                            text = fact,
                            color = CifliXTextPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        if (item.genres.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item.genres.forEach { genre ->
                    Surface(
                        color = CifliXSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.6.dp, CifliXAmber.copy(alpha = 0.22f))
                    ) {
                        Text(
                            text = genre,
                            color = CifliXAmber,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailActionsBlock(
    movieResumeFraction: Float?,
    primaryEpisode: EpisodeItem?,
    isResumingEpisode: Boolean,
    isFavorite: Boolean,
    isWatchLater: Boolean,
    onWatchClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatchLater: () -> Unit
) {
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Contextual Watch Resume / Active Episode Info Strip (keeps the Play button label strictly "تشغيل")
        val resumeContextText = when {
            primaryEpisode != null && isResumingEpisode ->
                "جاهز للمتابعة: الموسم ${primaryEpisode.season} • الحلقة ${primaryEpisode.episode}"
            primaryEpisode != null ->
                "الحلقة المختارة: ${primaryEpisode.title}"
            movieResumeFraction != null && movieResumeFraction > 0.03f ->
                "توقفت عند ${(movieResumeFraction * 100).toInt()}% من الفيلم"
            else -> null
        }

        if (resumeContextText != null) {
            Surface(
                color = CifliXSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CifliXCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = resumeContextText,
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (movieResumeFraction != null && movieResumeFraction > 0.03f) {
                        LinearProgressIndicator(
                            progress = { movieResumeFraction.coerceIn(0f, 1f) },
                            color = CifliXAmber,
                            trackColor = CifliXSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }

        // Primary Gold Play Button — strictly labeled "تشغيل"
        val playInteraction = remember { MutableInteractionSource() }
        val isPlayPressed by playInteraction.collectIsPressedAsState()
        val playScale by animateFloatAsState(
            targetValue = if (isPlayPressed) 0.965f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "detailPlayScale"
        )

        Surface(
            color = CifliXAmber,
            contentColor = Color.Black,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = playInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onWatchClick()
                    }
                )
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "تشغيل",
                    tint = Color.Black,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "تشغيل",
                    color = Color.Black,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Secondary Independent Single-Function Buttons: "المفضلة" + "المشاهدة لاحقاً"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DetailToggleActionButton(
                label = "المفضلة",
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                active = isFavorite,
                activeAccentColor = Color(0xFFFF4D6D),
                activeContainerColor = Color(0xFF281018),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFavorite()
                },
                modifier = Modifier.weight(1f)
            )

            DetailToggleActionButton(
                label = "المشاهدة لاحقاً",
                icon = if (isWatchLater) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                active = isWatchLater,
                activeAccentColor = CifliXAmber,
                activeContainerColor = CifliXAmberSoft,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleWatchLater()
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DetailToggleActionButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeAccentColor: Color,
    activeContainerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "detailActionPressScale"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (active) 1.14f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "detailActionIconScale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (active) activeContainerColor else CifliXSurfaceElevated,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "detailActionBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) activeAccentColor.copy(alpha = 0.72f) else CifliXCardBorder,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "detailActionBorder"
    )
    val contentTint by animateColorAsState(
        targetValue = if (active) activeAccentColor else CifliXTextPrimary,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "detailActionTint"
    )

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentTint,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                color = contentTint,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CastMemberCard(member: CastMember) {
    Column(
        modifier = Modifier.width(102.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(CifliXSurfaceElevated)
                .border(1.dp, CifliXCardBorder, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = member.name.split(" ")
                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                    .take(2)
                    .joinToString(""),
                color = CifliXAmber,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (!member.profileImageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = member.profileImageUrl,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = member.name,
            color = CifliXTextPrimary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (!member.role.isNullOrBlank()) {
            Text(
                text = member.role,
                color = CifliXTextSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DetailCrewSection(
    directors: List<String>,
    writers: List<String>
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeaderRow(title = "فريق العمل")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CifliXSurfaceElevated)
                .border(1.dp, CifliXCardBorder, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (directors.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "المخرج:",
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = directors.joinToString("، "),
                        color = CifliXTextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (directors.isNotEmpty() && writers.isNotEmpty()) {
                HorizontalDivider(color = CifliXCardBorder.copy(alpha = 0.6f))
            }
            if (writers.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "الكُتّاب:",
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = writers.joinToString("، "),
                        color = CifliXTextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeDetailCard(
    episode: EpisodeItem,
    fallbackBackdrop: String?,
    progressFraction: Float?,
    isWatched: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CifliXSurfaceElevated)
            .border(1.dp, CifliXCardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(128.dp)
                .height(76.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(CifliXSurfaceVariant)
        ) {
            val thumb = episode.thumbnailUrl ?: fallbackBackdrop
            if (!thumb.isNullOrBlank()) {
                AsyncImage(
                    model = thumb,
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
            )
            Surface(
                color = CifliXAmber.copy(alpha = 0.92f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "تشغيل الحلقة",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
            ) {
                Text(
                    text = "ح${episode.episode}",
                    color = CifliXAmber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            if (isWatched) {
                Surface(
                    color = CifliXSuccess,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "مكتمل",
                            tint = Color.Black,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
            if (progressFraction != null && progressFraction > 0.02f) {
                LinearProgressIndicator(
                    progress = { progressFraction.coerceIn(0f, 1f) },
                    color = if (isWatched) CifliXSuccess else CifliXOrange,
                    trackColor = Color.White.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = episode.title,
                color = CifliXTextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val metaLine = buildList {
                episode.runtimeMinutes?.takeIf { it > 0 }?.let { add("$it د") }
                episode.released?.takeIf { it.isNotBlank() }?.let { add(it) }
            }.joinToString(" • ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    color = CifliXAmber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium
                )
            }
            if (!episode.overview.isNullOrBlank()) {
                Text(
                    text = episode.overview,
                    color = CifliXTextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DetailSkeletonLoading(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.statusBarsPadding()) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(CifliXSurfaceElevated)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                    tint = Color.White
                )
            }
        }
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp),
            cornerRadiusDp = 18
        )
        ShimmerBox(
            modifier = Modifier
                .width(220.dp)
                .height(26.dp),
            cornerRadiusDp = 6
        )
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            cornerRadiusDp = 12
        )
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
            cornerRadiusDp = 12
        )
    }
}

@Composable
private fun DetailErrorState(
    message: String,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(CifliXSurfaceElevated)
                .border(1.dp, CifliXCardBorder, RoundedCornerShape(18.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = message,
                color = CifliXError,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber, contentColor = Color.Black)
                ) {
                    Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onBack,
                    border = BorderStroke(1.dp, CifliXCardBorder)
                ) {
                    Text("رجوع", color = CifliXTextPrimary)
                }
            }
        }
    }
}

private fun formatRuntimeArabic(totalMinutes: Int): String {
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 && mins > 0 -> "$hours س $mins د"
        hours > 0 -> "$hours ساعة"
        else -> "$mins دقيقة"
    }
}

private fun formatCompactVotes(votes: Int): String = when {
    votes >= 1_000_000 -> String.format(Locale.US, "%.1fM", votes / 1_000_000.0)
    votes >= 1_000 -> String.format(Locale.US, "%.1fK", votes / 1_000.0)
    else -> votes.toString()
}
