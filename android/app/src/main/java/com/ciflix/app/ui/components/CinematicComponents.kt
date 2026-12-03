package com.ciflix.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXAmberSoft
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXOrange
import com.ciflix.app.ui.theme.CifliXSuccess
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXSurfaceVariant
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary
import java.util.Locale

@Immutable
data class ContinueWatchingCardModel(
    val mediaKey: String,
    val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val episodeBadge: String?,
    val progressFraction: Float,
    val progressPercent: Int,
    val remainingMinutes: Int,
    val isCompleted: Boolean
)

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadiusDp: Int = 12
) {
    val transition = rememberInfiniteTransition(label = "ciflix_shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteTransitionSpec(),
        label = "shimmer_offset"
    )
    val brush = Brush.linearGradient(
        colors = listOf(
            CifliXSurfaceElevated,
            CifliXSurfaceVariant.copy(alpha = 0.9f),
            CifliXSurfaceElevated
        ),
        start = Offset(shift - 300f, 0f),
        end = Offset(shift, 300f)
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadiusDp.dp))
            .background(brush)
    )
}

private fun infiniteTransitionSpec() = androidx.compose.animation.core.infiniteRepeatable<Float>(
    animation = tween(durationMillis = 1250, easing = LinearEasing),
    repeatMode = RepeatMode.Restart
)

@Composable
fun HomeSkeletonLoading(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(370.dp),
            cornerRadiusDp = 22
        )
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShimmerBox(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .width(150.dp)
                        .height(20.dp),
                    cornerRadiusDp = 6
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false
                ) {
                    items(4) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShimmerBox(
                                modifier = Modifier
                                    .width(130.dp)
                                    .aspectRatio(2f / 3f),
                                cornerRadiusDp = 14
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(14.dp),
                                cornerRadiusDp = 4
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    subtitle: String? = null,
    countBadge: Int? = null,
    onSeeAllClick: (() -> Unit)? = null,
    seeAllLabel: String = "عرض الكل",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(listOf(CifliXAmber, CifliXOrange))
                    )
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = CifliXTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = CifliXTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (countBadge != null && countBadge > 0 && onSeeAllClick == null) {
                Surface(
                    color = CifliXSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CifliXCardBorder)
                ) {
                    Text(
                        text = "$countBadge",
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (onSeeAllClick != null) {
                val seeAllInteraction = remember { MutableInteractionSource() }
                val seeAllPressed by seeAllInteraction.collectIsPressedAsState()
                val seeAllScale by animateFloatAsState(
                    targetValue = if (seeAllPressed) 0.94f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "seeAllPressScale"
                )
                Surface(
                    onClick = onSeeAllClick,
                    interactionSource = seeAllInteraction,
                    shape = RoundedCornerShape(10.dp),
                    color = CifliXAmberSoft.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.graphicsLayer {
                        scaleX = seeAllScale
                        scaleY = seeAllScale
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = seeAllLabel,
                            color = CifliXAmber,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                            contentDescription = null,
                            tint = CifliXAmber,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MediaPosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(132.dp),
    isWatched: Boolean = false,
    progressFraction: Float? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "posterCardScale"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(CifliXSurfaceElevated)
                .border(1.dp, CifliXCardBorder, RoundedCornerShape(14.dp))
        ) {
            // Subtle fallback behind image so failed/slow loads never look broken
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.title.take(2).uppercase(Locale.getDefault()),
                    color = CifliXAmber.copy(alpha = 0.7f),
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

            // Bottom cinema gradient with plugin source & optional watch progress bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.94f)
                            )
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.pluginName,
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    val safeRating = item.rating?.takeIf { it > 0.0 }
                    if (safeRating != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = CifliXAmber,
                                modifier = Modifier.size(11.dp)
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
                if (progressFraction != null && progressFraction > 0.02f) {
                    LinearProgressIndicator(
                        progress = { progressFraction.coerceIn(0f, 1f) },
                        color = if (isWatched) CifliXSuccess else CifliXOrange,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }

            // Top-Start type badge
            Surface(
                color = when (item.type) {
                    MediaType.ANIME -> CifliXOrange.copy(alpha = 0.92f)
                    MediaType.SERIES -> CifliXAmber.copy(alpha = 0.92f)
                    MediaType.MOVIE -> Color.Black.copy(alpha = 0.76f)
                },
                shape = RoundedCornerShape(7.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            ) {
                Text(
                    text = mediaTypeArabicLabel(item.type),
                    color = if (item.type == MediaType.MOVIE) Color.White else Color.Black,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // Top-End watched badge when completed
            if (isWatched) {
                Surface(
                    color = CifliXSuccess.copy(alpha = 0.92f),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(20.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "مكتمل",
                            tint = Color.Black,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.title,
                color = CifliXTextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val metaLine = buildList {
                item.year?.let { add(it.toString()) }
                item.genres.firstOrNull()?.takeIf { it.isNotBlank() }?.let { add(it) }
            }.joinToString(" • ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    color = CifliXTextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ContinueWatchingCard(
    item: ContinueWatchingCardModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(214.dp)
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CifliXSurfaceElevated)
            .border(1.dp, CifliXCardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .background(CifliXSurfaceVariant)
        ) {
            if (!item.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
            )
            Surface(
                color = CifliXAmber,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "استئناف",
                        tint = Color.Black,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            if (!item.episodeBadge.isNullOrBlank()) {
                Surface(
                    color = CifliXAmberSoft.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = item.episodeBadge,
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Surface(
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(7.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            ) {
                val badgeText = when {
                    item.isCompleted -> "مكتمل ✓"
                    item.remainingMinutes > 0 -> "متبقي ${item.remainingMinutes} د"
                    else -> "${item.progressPercent}%"
                }
                Text(
                    text = badgeText,
                    color = if (item.isCompleted) CifliXSuccess else Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        LinearProgressIndicator(
            progress = { item.progressFraction },
            color = if (item.isCompleted) CifliXSuccess else CifliXOrange,
            trackColor = CifliXSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
        )

        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.title,
                color = CifliXTextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (item.isCompleted) "تمت المشاهدة" else "نسبة التقدم ${item.progressPercent}%",
                color = CifliXTextSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

fun mediaTypeArabicLabel(type: MediaType): String = when (type) {
    MediaType.MOVIE -> "فيلم"
    MediaType.SERIES -> "مسلسل"
    MediaType.ANIME -> "أنمي"
}
