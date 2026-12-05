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
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Share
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
                            onBack = onBack,
                            onPlay = { viewModel.loadStreams(activeSeasonGroup?.episodes?.firstOrNull()) }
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
private fun DetailHeroHeader(item: MediaItem, onBack: () -> Unit, onPlay: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(590.dp).background(Color(0xFF030405))) {
        val backdrop = item.backdropUrl ?: item.posterUrl
        if (!backdrop.isNullOrBlank()) AsyncImage(model = backdrop, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(500.dp))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .12f), .48f to Color.Black.copy(alpha = .12f), .72f to Color(0xFF030405).copy(alpha = .92f), 1f to Color(0xFF030405))))
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha = .58f)).border(1.dp, Color.White.copy(alpha = .14f), CircleShape)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", tint = Color.White) }
            Text("CifliX", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { DetailTopCircle("⏏"); DetailTopCircle("⋮") }
        }
        Surface(color = Color.Black.copy(alpha = .56f), shape = CircleShape, border = BorderStroke(1.dp, Color.White.copy(alpha = .25f)), modifier = Modifier.align(Alignment.Center).size(66.dp).clip(CircleShape).clickable(onClick = onPlay)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, "تشغيل", tint = Color.White, modifier = Modifier.size(42.dp)) }
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(item.title, color = Color.White, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(color = Color(0xFF19150D), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, CifliXAmber.copy(alpha = .85f))) {
                    Text(item.pluginName + " (🇮🇶)", color = CifliXAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                item.year?.let { Text("•", color = CifliXAmber); Text(it.toString(), color = Color.White, fontSize = 13.sp) }
                item.ageRating?.takeIf { it.isNotBlank() }?.let { Surface(color = Color(0xFF15191D), shape = RoundedCornerShape(50)) { Text(it, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) } }
                item.rating?.takeIf { it > 0.0 }?.let { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Star, null, tint = CifliXAmber, modifier = Modifier.size(17.dp)); Text(String.format(Locale.US, "%.1f", it), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) } }
            }
            if (item.seasons.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailInfoPill("▱", item.seasons.size.toString() + " مواسم")
                val count = item.seasons.sumOf { it.episodes.size }
                if (count > 0) DetailInfoPill("▷", count.toString() + " حلقة")
                item.genres.firstOrNull()?.let { DetailInfoPill("✺", it) }
            }
        }
    }
}
@Composable
private fun DetailTopCircle(symbol: String) {
    Surface(color = Color.Black.copy(alpha = .58f), shape = CircleShape, border = BorderStroke(1.dp, Color.White.copy(alpha = .14f)), modifier = Modifier.size(42.dp)) {
        Box(contentAlignment = Alignment.Center) { Text(symbol, color = Color.White, fontSize = 22.sp) }
    }
}
@Composable
private fun DetailInfoPill(symbol: String, label: String) {
    Surface(color = Color(0xFF101318).copy(alpha = .88f), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, Color.White.copy(alpha = .10f))) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(symbol, color = CifliXAmber, fontSize = 15.sp)
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailFactsAndGenresSection(item: MediaItem) {
    if (item.genres.isEmpty() && item.country.isNullOrBlank() && item.language.isNullOrBlank()) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (item.genres.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("◆", color = CifliXAmber, fontSize = 17.sp)
                    Text("التصنيفات", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    item.genres.forEachIndexed { index, genre ->
                        val selected = index == 0
                        Surface(color = if (selected) Color(0xFF3A2A0D) else Color(0xFF0B0D10), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, if (selected) CifliXAmber.copy(alpha = .8f) else Color.White.copy(alpha = .12f))) {
                            Text(genre, color = if (selected) CifliXAmber else Color.White, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp))
                        }
                    }
                }
            }
        }
        val extraFacts = listOfNotNull(item.country, item.language).filter { it.isNotBlank() }
        if (extraFacts.isNotEmpty()) Text(extraFacts.joinToString(" • "), color = CifliXTextSecondary, style = MaterialTheme.typography.labelSmall)
    }
}
@Composable
private fun DetailActionsBlock(movieResumeFraction: Float?, primaryEpisode: EpisodeItem?, isResumingEpisode: Boolean, isFavorite: Boolean, isWatchLater: Boolean, onWatchClick: () -> Unit, onToggleFavorite: () -> Unit, onToggleWatchLater: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val shareAction = {
        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, "شاهد هذا العمل على CifliX") }
        context.startActivity(android.content.Intent.createChooser(sendIntent, "مشاركة"))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val resumeText = when {
            primaryEpisode != null && isResumingEpisode -> "جاهز للمتابعة: الموسم " + primaryEpisode.season + " • الحلقة " + primaryEpisode.episode
            primaryEpisode != null -> "الحلقة المختارة: " + primaryEpisode.title
            movieResumeFraction != null && movieResumeFraction > .03f -> "توقفت عند " + (movieResumeFraction * 100).toInt() + "% من الفيلم"
            else -> null
        }
        if (resumeText != null) Surface(color = Color(0xFF151316), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, CifliXAmber.copy(alpha = .22f)), modifier = Modifier.fillMaxWidth()) { Text(resumeText, color = CifliXAmber, modifier = Modifier.padding(12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            DetailRoundAction("مشاركة", Icons.Rounded.Share, onClick = shareAction, modifier = Modifier.weight(1f))
            DetailRoundAction("تحميل", Icons.Rounded.FileDownload, onClick = onWatchClick, modifier = Modifier.weight(1f))
            DetailRoundAction("المشاهدة لاحقاً", if (isWatchLater) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, active = isWatchLater, onClick = onToggleWatchLater, modifier = Modifier.weight(1f))
            DetailRoundAction("المفضلة", if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, active = isFavorite, onClick = onToggleFavorite, modifier = Modifier.weight(1f))
            Surface(color = CifliXAmber, shape = RoundedCornerShape(50), shadowElevation = 12.dp, border = BorderStroke(1.dp, Color(0xFFFFD879)), modifier = Modifier.weight(1.55f).height(54.dp).clip(RoundedCornerShape(50)).clickable { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onWatchClick() }) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text("تشغيل الآن", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                    Spacer(Modifier.width(5.dp)); Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}
@Composable
private fun DetailRoundAction(label: String, icon: ImageVector, active: Boolean = false, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Surface(color = if (active) Color(0xFF33250D) else Color(0xFF101216), shape = CircleShape, border = BorderStroke(1.dp, if (active) CifliXAmber.copy(alpha = .75f) else Color.White.copy(alpha = .15f)), modifier = Modifier.size(48.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, label, tint = CifliXAmber, modifier = Modifier.size(22.dp)) }
        }
        Text(label, color = Color.White, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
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
