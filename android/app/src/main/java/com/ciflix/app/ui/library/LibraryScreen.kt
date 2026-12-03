package com.ciflix.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ciflix.app.ui.components.mediaTypeArabicLabel
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXSurfaceVariant
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary

@Composable
fun LibraryScreen(
    onOpenMedia: (compositeKey: String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("السجل", "المفضلة", "المشاهدة لاحقاً")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack)
    ) {
        Text(
            text = "مكتبتي",
            style = MaterialTheme.typography.headlineMedium,
            color = CifliXAmber,
            modifier = Modifier.padding(16.dp)
        )

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = CifliXSurface,
            contentColor = CifliXAmber
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    if (state.history.isEmpty()) {
                        item { Text("لا يوجد سجل مشاهدة بعد.", color = CifliXTextSecondary) }
                    } else {
                        items(state.history, key = { it.mediaKey }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CifliXSurfaceVariant)
                                    .clickable { onOpenMedia(entry.mediaId) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = entry.posterUrl,
                                    contentDescription = entry.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 64.dp, height = 88.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.title, color = CifliXTextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    entry.episodeTitle?.let { ep ->
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(ep, color = CifliXAmber, style = MaterialTheme.typography.labelMedium)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val mins = (entry.positionMs / 60_000L).coerceAtLeast(0L)
                                    Text("توقفت عند الدقيقة $mins", color = CifliXTextSecondary, style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(onClick = { viewModel.removeHistory(entry.mediaKey) }) {
                                    Text("حذف", color = CifliXTextSecondary)
                                }
                            }
                        }
                    }
                }
                1, 2 -> {
                    val itemsList = if (selectedTab == 1) state.favorites else state.watchLater
                    if (itemsList.isEmpty()) {
                        item { Text("القائمة فارغة حالياً.", color = CifliXTextSecondary) }
                    } else {
                        items(itemsList, key = { it.mediaId }) { bookmark ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CifliXSurfaceVariant)
                                    .clickable { onOpenMedia(bookmark.mediaId) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = bookmark.posterUrl,
                                    contentDescription = bookmark.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 64.dp, height = 88.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bookmark.title, color = CifliXTextPrimary, fontWeight = FontWeight.SemiBold)
                                    Text(mediaTypeArabicLabel(bookmark.type), color = CifliXAmber, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
