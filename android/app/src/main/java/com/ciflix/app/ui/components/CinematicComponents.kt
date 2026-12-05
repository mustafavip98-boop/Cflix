package com.ciflix.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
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
import androidx.compose.material.icons.rounded.Movie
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
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.util.MediaDomainUtils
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
    cornerRadiusDp: Int = 14
) {
    val transition = rememberInfiniteTransition(label = "ciflix_shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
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

@Composable
fun HomeSkeletonLoading(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(430.dp),
            cornerRadiusDp = 0
        )
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShimmerBox(
                        modifier = Modifier
                            .width(160.dp)
                            .height(22.dp),
                        cornerRadiusDp = 6
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .width(78.dp)
                            .height(28.dp),
                        cornerRadiusDp = 20
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    userScrollEnabled = false
                ) {
                    items(3) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShimmerBox(
                                modifier = Modifier
                                    .width(118.dp)
                                    .aspectRatio(2f / 3f),
                                cornerRadiusDp = 16
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .width(96.dp)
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
            verticalAlignment = Alignment.Top,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .width(3.5.dp)
                    .height(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFFF6C453),
                                CifliXAmber,
                                CifliXOrange
                            )
                        )
                    )
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        letterSpacing = (-0.2).sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = CifliXTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val resolvedSubtitle = subtitle?.takeIf { it.isNotBlank() }
                    ?: countBadge?.takeIf { it > 0 }?.let { "$it عمل" }
                if (!resolvedSubtitle.isNullOrBlank()) {
                    Text(
                        text = resolvedSubtitle,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        color = CifliXTextSecondary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
                shape = RoundedCornerShape(50),
                color = CifliXAmberSoft.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.52f)),
                modifier = Modifier.graphicsLayer {
                    scaleX = seeAllScale
                    scaleY = seeAllScale
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = seeAllLabel,
                        color = Color(0xFFF6C453),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                        contentDescription = null,
                        tint = Color(0xFFF6C453),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else if (countBadge != null && countBadge > 0) {
            Surface(
                color = CifliXSurfaceElevated,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, CifliXCardBorder)
            ) {
                Text(
                    text = "$countBadge",
                    color = CifliXAmber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun MediaPosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(118.dp),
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
    val cardShape = RoundedCornerShape(16.dp)
    val has4k = MediaDomainUtils.has4kQuality(item.qualityTags)
    val safeRating = item.rating?.takeIf { it > 0.0 }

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
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            CifliXSurfaceVariant,
                            CifliXSurfaceElevated
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), cardShape)
        ) {
            // Sleek dark cinematic placeholder if poster URL is absent or still loading
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = CifliXAmber.copy(alpha = 0.42f),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.title.take(2).uppercase(Locale.getDefault()),
                    color = CifliXTextSecondary.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.titleMedium,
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

            // Top-Start type pill ("فيلم" / "مسلسل" / "أنمي") matching reference screenshot
            Surface(
                color = Color.Black.copy(alpha = 0.66f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            ) {
                Text(
                    text = mediaTypeArabicLabel(item.type),
                    color = Color.White.copy(alpha = 0.94f),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                )
            }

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

            // Bottom gradient with real Rating + real 4K badge + optional watch progress bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.35f to Color.Black.copy(alpha = 0.56f),
                            1.0f to Color.Black.copy(alpha = 0.92f)
                        )
                    )
            ) {
                if (safeRating != null || has4k) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (safeRating != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFF6C453),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f", safeRating),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }

                        if (has4k) {
                            Surface(
                                color = Color(0xFFE5A93C),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    text = "4K",
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 0.2.sp
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }
                }
                if (progressFraction != null && progressFraction > 0.02f) {
                    LinearProgressIndicator(
                        progress = { progressFraction.coerceIn(0f, 1f) },
                        color = if (isWatched) CifliXSuccess else CifliXAmber,
                        trackColor = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.title,
                color = CifliXTextPrimary,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 17.sp
                ),
                fontWeight = FontWeight.Bold,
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
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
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
            .clip(RoundedCornerShape(16.dp))
            .background(CifliXSurfaceElevated)
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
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
                                Color.Black.copy(alpha = 0.20f),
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
                    shape = RoundedCornerShape(8.dp),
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
                shape = RoundedCornerShape(8.dp),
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
            color = if (item.isCompleted) CifliXSuccess else CifliXAmber,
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
