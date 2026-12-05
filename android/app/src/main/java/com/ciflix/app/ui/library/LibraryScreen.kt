package com.ciflix.app.ui.library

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ciflix.app.ui.components.mediaTypeArabicLabel
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXOrange
import com.ciflix.app.ui.theme.CifliXSuccess
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXSurfaceVariant
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary

@Composable
fun LibraryScreen(
    onOpenMedia: (compositeKey: String) -> Unit,
    bottomPadding: Dp = 0.dp,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "السجل (${state.history.size})",
        "المفضلة (${state.favorites.size})",
        "لاحقاً (${state.watchLater.size})"
    )
    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = CifliXSurfaceVariant, shape = RoundedCornerShape(13.dp), border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.42f)), modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = CifliXAmber, modifier = Modifier.size(22.dp)) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                text = "مكتبتي",
                style = MaterialTheme.typography.headlineMedium,
                color = CifliXTextPrimary,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "سجل المشاهدة والأعمال المفضلة وقائمة الانتظار",
                style = MaterialTheme.typography.labelSmall,
                color = CifliXTextSecondary
            )
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = CifliXSurface,
            contentColor = CifliXAmber,
            indicator = { tabPositions ->
                SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    height = 2.5.dp,
                    color = CifliXAmber
                )
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    selectedContentColor = CifliXAmber,
                    unselectedContentColor = CifliXTextSecondary,
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 24.dp + bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    if (state.history.isEmpty()) {
                        item(key = "lib_empty_history") {
                            LibraryEmptyState(
                                icon = Icons.Rounded.History,
                                title = "لا يوجد سجل مشاهدة بعد",
                                subtitle = "أي فيلم أو حلقة تشاهدها ستظهر هنا لمتابعتها لاحقاً من نفس النقطة."
                            )
                        }
                    } else {
                        items(state.history, key = { it.mediaKey }) { entry ->
                            val frac = if (entry.durationMs > 0L) {
                                (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val isDone = frac >= 0.90f

                            Surface(
                                color = CifliXSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CifliXCardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenMedia(entry.mediaId) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 64.dp, height = 92.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(CifliXSurfaceVariant)
                                            .border(0.8.dp, CifliXCardBorder, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = entry.title.take(2),
                                            color = CifliXAmber,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!entry.posterUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = entry.posterUrl,
                                                contentDescription = entry.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        if (frac > 0.02f) {
                                            LinearProgressIndicator(
                                                progress = { frac },
                                                color = if (isDone) CifliXSuccess else CifliXOrange,
                                                trackColor = CifliXBlack.copy(alpha = 0.65f),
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
                                            text = entry.title,
                                            color = CifliXTextPrimary,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        entry.episodeTitle?.let { ep ->
                                            Text(
                                                text = ep,
                                                color = CifliXAmber,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val mins = (entry.positionMs / 60_000L).coerceAtLeast(0L)
                                        Text(
                                            text = if (isDone) "تمت المشاهدة" else "توقفت عند الدقيقة $mins (${(frac * 100).toInt()}%)",
                                            color = if (isDone) CifliXSuccess else CifliXTextSecondary,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.removeHistory(entry.mediaKey) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "حذف من السجل",
                                            tint = CifliXTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1, 2 -> {
                    val itemsList = if (selectedTab == 1) state.favorites else state.watchLater
                    if (itemsList.isEmpty()) {
                        item(key = "lib_empty_tab_$selectedTab") {
                            LibraryEmptyState(
                                icon = if (selectedTab == 1) Icons.Rounded.Favorite else Icons.Rounded.Bookmark,
                                title = if (selectedTab == 1) "قائمة المفضلة فارغة" else "قائمة المشاهدة لاحقاً فارغة",
                                subtitle = if (selectedTab == 1) {
                                    "أضف الأفلام والمسلسلات التي تعجبك من صفحة التفاصيل بالضغط على زر المفضلة."
                                } else {
                                    "احفظ الأعمال التي ترغب في مشاهدتها لاحقاً لتصل إليها بضغطة واحدة."
                                }
                            )
                        }
                    } else {
                        items(itemsList, key = { it.mediaId }) { bookmark ->
                            Surface(
                                color = CifliXSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CifliXCardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenMedia(bookmark.mediaId) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 64.dp, height = 92.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(CifliXSurfaceVariant)
                                            .border(0.8.dp, CifliXCardBorder, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = bookmark.title.take(2),
                                            color = CifliXAmber,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!bookmark.posterUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = bookmark.posterUrl,
                                                contentDescription = bookmark.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = bookmark.title,
                                            color = CifliXTextPrimary,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = mediaTypeArabicLabel(bookmark.type),
                                            color = CifliXAmber,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(CifliXSurfaceElevated)
            .border(1.dp, CifliXCardBorder, RoundedCornerShape(18.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CifliXAmber,
            modifier = Modifier.size(40.dp)
        )
        Text(
            text = title,
            color = CifliXTextPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            color = CifliXTextSecondary,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}
