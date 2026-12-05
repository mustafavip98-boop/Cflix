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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Recommend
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.util.MediaDomainUtils
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXAmberSoft
import com.ciflix.app.ui.theme.CifliXCardBorder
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

@Immutable
private data class SectionVisualIdentity(
    val icon: ImageVector,
    val accentTag: String? = null
)

private fun resolveSectionVisualIdentity(sectionId: String, title: String): SectionVisualIdentity {
    val idLower = sectionId.lowercase(Locale.ROOT)
    val titleLower = title.lowercase(Locale.ROOT)
    return when {
        idLower.contains("continue") -> SectionVisualIdentity(
            icon = Icons.Rounded.PlayCircle,
            accentTag = "استئناف"
        )
        idLower.contains("trending") || idLower.contains("top_rated") ||
            titleLower.contains("الأكثر") || titleLower.contains("الأعلى") -> SectionVisualIdentity(
            icon = Icons.Rounded.LocalFireDepartment,
            accentTag = "مختارات القمة"
        )
        idLower.contains("movie") || titleLower.contains("أفلام") -> SectionVisualIdentity(
            icon = Icons.Rounded.Movie,
            accentTag = "سينما"
        )
        idLower.contains("series") || titleLower.contains("مسلسلات") -> SectionVisualIdentity(
            icon = Icons.Rounded.LiveTv,
            accentTag = "مواسم وحلقات"
        )
        idLower.contains("anime") || titleLower.contains("أنمي") -> SectionVisualIdentity(
            icon = Icons.Rounded.AutoAwesome,
            accentTag = "أنمي"
        )
        idLower.contains("recommended") || titleLower.contains("مقترح") -> SectionVisualIdentity(
            icon = Icons.Rounded.Recommend,
            accentTag = "لذوقك"
        )
        else -> SectionVisualIdentity(
            icon = Icons.Rounded.CollectionsBookmark,
            accentTag = null
        )
    }
}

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
                .height(390.dp),
            cornerRadiusDp = 0
        )
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(46.dp),
            cornerRadiusDp = 16
        )
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShimmerBox(modifier = Modifier.size(36.dp), cornerRadiusDp = 11)
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            ShimmerBox(
                                modifier = Modifier
                                    .width(140.dp)
                                    .height(18.dp),
                                cornerRadiusDp = 5
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(10.dp),
                                cornerRadiusDp = 4
                            )
                        }
                    }
                    ShimmerBox(
                        modifier = Modifier
                            .width(82.dp)
                            .height(32.dp),
                        cornerRadiusDp = 12
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false
                ) {
                    items(3) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShimmerBox(
                                modifier = Modifier
                                    .width(126.dp)
                                    .aspectRatio(2f / 3f),
                                cornerRadiusDp = 16
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .width(102.dp)
                                    .height(13.dp),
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
    sectionId: String = "",
    onSeeAllClick: (() -> Unit)? = null,
    seeAllLabel: String = "عرض الكل",
    modifier: Modifier = Modifier
) {
    val identity = remember(sectionId, title) {
        resolveSectionVisualIdentity(sectionId = sectionId, title = title)
    }
    val emblemBorderBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xFFF6C453).copy(alpha = 0.48f),
                CifliXAmber.copy(alpha = 0.14f)
            )
        )
    }
    val ruleBrush = remember {
        Brush.horizontalGradient(
            listOf(
                Color(0xFFF6C453),
                CifliXAmber.copy(alpha = 0.60f),
                Color.Transparent
            )
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            // Integrated obsidian-gold editorial emblem anchored inside the header
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFF14110A))
                    .border(0.9.dp, emblemBorderBrush, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = identity.icon,
                    contentDescription = null,
                    tint = Color(0xFFF6C453),
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        letterSpacing = 0.sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = CifliXTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val metaParts = buildList {
                    val countText = subtitle?.takeIf { it.isNotBlank() }
                        ?: countBadge?.takeIf { it > 0 }?.let { "$it عمل" }
                    if (!countText.isNullOrBlank()) add(countText)
                    identity.accentTag?.let { tag ->
                        if (countText == null || !countText.contains(tag)) {
                            add(tag)
                        }
                    }
                }.joinToString(" · ")

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(ruleBrush)
                    )
                    if (metaParts.isNotBlank()) {
                        Text(
                            text = metaParts,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            color = CifliXTextSecondary.copy(alpha = 0.88f),
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (onSeeAllClick != null) {
            Spacer(modifier = Modifier.width(12.dp))
            val seeAllInteraction = remember { MutableInteractionSource() }
            val seeAllPressed by seeAllInteraction.collectIsPressedAsState()
            val seeAllScale by animateFloatAsState(
                targetValue = if (seeAllPressed) 0.94f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessHigh
                ),
                label = "seeAllPressScale"
            )
            Surface(
                onClick = onSeeAllClick,
                interactionSource = seeAllInteraction,
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF121218),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.11f)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .graphicsLayer {
                        scaleX = seeAllScale
                        scaleY = seeAllScale
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = seeAllLabel,
                        color = Color(0xFFF6F6FA).copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color(0xFFF6C453),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else if (countBadge != null && countBadge > 0) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "$countBadge عمل",
                color = CifliXAmber.copy(alpha = 0.88f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun MediaPosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(126.dp),
    isWatched: Boolean = false,
    progressFraction: Float? = null,
    onPlayClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "posterCardScale"
    )
    val cardShape = remember { RoundedCornerShape(16.dp) }
    val cardBorderBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.17f),
                Color.White.copy(alpha = 0.05f)
            )
        )
    }
    val bottomScrimBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.35f to Color.Black.copy(alpha = 0.45f),
            1.0f to Color.Black.copy(alpha = 0.90f)
        )
    }
    val has4k = remember(item.qualityTags) { MediaDomainUtils.has4kQuality(item.qualityTags) }
    val safeRating = item.rating?.takeIf { it > 0.0 }
    val yearLabel = item.year?.takeIf { it > 1900 }?.toString()
    val imageRequest = remember(item.posterUrl, context) {
        item.posterUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(360, 540)
                .memoryCacheKey(url)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .crossfade(160)
                .build()
        }
    }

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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(cardShape)
                .background(CifliXSurfaceElevated)
                .border(0.85.dp, cardBorderBrush, cardShape)
        ) {
            // Sleek dark placeholder if poster URL is absent or still loading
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
                    tint = CifliXAmber.copy(alpha = 0.35f),
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = item.title.take(2).uppercase(Locale.getDefault()),
                    color = CifliXTextSecondary.copy(alpha = 0.60f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (imageRequest != null) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // In-poster quick play action. Uses the caller's real playback callback when supplied.
            Surface(
                onClick = { (onPlayClick ?: onClick).invoke() },
                color = Color(0xD90A0A0E),
                shape = CircleShape,
                border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.82f)),
                shadowElevation = 10.dp,
                modifier = Modifier.align(Alignment.Center).size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "تشغيل " + item.title,
                        tint = CifliXAmber,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Quiet frosted type label top-start ("فيلم" / "مسلسل" / "أنمي")
            Surface(
                color = Color(0xB809090D),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            ) {
                Text(
                    text = mediaTypeArabicLabel(item.type),
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                )
            }

            // Top-end stack: Premium obsidian-gold 4K emblem &/or watched checkmark
            if (has4k || isWatched) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (has4k) {
                        Surface(
                            color = Color(0xE6120E05),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(0.9.dp, Color(0xFFF6C453).copy(alpha = 0.80f))
                        ) {
                            Text(
                                text = "4K",
                                color = Color(0xFFF6C453),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.4.sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isWatched) {
                        Surface(
                            color = CifliXSuccess.copy(alpha = 0.92f),
                            shape = CircleShape,
                            modifier = Modifier.size(18.dp)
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
                }
            }

            // Smooth bottom scrim hosting real rating + optional release year + progress bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(bottomScrimBrush)
            ) {
                if (safeRating != null || yearLabel != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp, vertical = 7.dp),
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

                        if (yearLabel != null) {
                            Text(
                                text = yearLabel,
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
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
                            .height(2.5.dp)
                    )
                }
            }
        }

        // Uniform 2-line balanced title keeps horizontal rows optically level
        Text(
            text = item.title,
            color = CifliXTextPrimary,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 17.5.sp
            ),
            fontWeight = FontWeight.Bold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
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
