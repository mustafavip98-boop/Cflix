package com.ciflix.app.ui.section

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ciflix.app.ui.components.MediaPosterCard
import com.ciflix.app.ui.components.ShimmerBox
import com.ciflix.app.ui.components.mediaTypeArabicLabel
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXAmberSoft
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary

@Composable
fun SectionAllScreen(
    onBack: () -> Unit,
    onOpenMedia: (compositeKey: String) -> Unit,
    viewModel: SectionAllViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()

    val shouldLoadMore by remember {
        derivedStateOf {
            val layout = gridState.layoutInfo
            val total = layout.totalItemsCount
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 6
        }
    }

    LaunchedEffect(shouldLoadMore, state.canLoadMore, state.isLoadingMore) {
        if (shouldLoadMore && state.canLoadMore && !state.isLoadingMore) {
            viewModel.loadMore()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack)
    ) {
        // Cinema Sticky Header
        Surface(
            color = CifliXBlack.copy(alpha = 0.96f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(CifliXSurfaceElevated)
                            .border(1.dp, CifliXCardBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaSub = buildList {
                            if (state.pluginName.isNotBlank()) add(state.pluginName)
                            if (state.filteredItems.isNotEmpty()) {
                                add("${state.filteredItems.size} نتيجة")
                            }
                        }.joinToString("  •  ")
                        if (metaSub.isNotBlank()) {
                            Text(
                                text = metaSub,
                                style = MaterialTheme.typography.labelMedium,
                                color = CifliXAmber,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    if (state.filteredItems.isNotEmpty()) {
                        Surface(
                            color = CifliXAmberSoft,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "${state.filteredItems.size}",
                                color = CifliXAmber,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                if (state.availableTypes.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "sec_type_all") {
                            FilterChip(
                                selected = state.selectedTypeFilter == null,
                                onClick = { viewModel.selectTypeFilter(null) },
                                label = { Text("الكل (${state.items.size})") },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CifliXAmber,
                                    selectedLabelColor = Color.Black,
                                    containerColor = CifliXSurfaceElevated,
                                    labelColor = CifliXTextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = state.selectedTypeFilter == null,
                                    borderColor = CifliXCardBorder,
                                    selectedBorderColor = CifliXAmber
                                )
                            )
                        }
                        items(state.availableTypes, key = { it.name }) { type ->
                            val count = state.items.count { it.type == type }
                            val selected = state.selectedTypeFilter == type
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectTypeFilter(type) },
                                label = { Text("${mediaTypeArabicLabel(type)} ($count)") },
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
        }

        when {
            state.isInitialLoading -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false
                ) {
                    items(12) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f),
                                cornerRadiusDp = 14
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(14.dp),
                                cornerRadiusDp = 4
                            )
                        }
                    }
                }
            }
            state.filteredItems.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = state.errorMessage ?: "لا توجد عناصر متاحة حالياً في هذا القسم.",
                            color = CifliXTextSecondary,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onBack,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CifliXAmber,
                                contentColor = Color.Black
                            )
                        ) {
                            Text("العودة للرئيسية", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                ) {
                    items(
                        items = state.filteredItems,
                        key = { viewModel.compositeKey(it) }
                    ) { item ->
                        val key = viewModel.compositeKey(item)
                        MediaPosterCard(
                            item = item,
                            onClick = { onOpenMedia(key) },
                            modifier = Modifier.fillMaxWidth(),
                            isWatched = key in state.watchedMediaIds,
                            progressFraction = state.progressByMediaId[key]
                        )
                    }

                    if (state.isLoadingMore) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "grid_loading_more") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    color = CifliXAmber,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "جاري تحميل المزيد...",
                                    color = CifliXTextSecondary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    } else if (state.canLoadMore) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "grid_load_more_btn") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    onClick = viewModel::loadMore,
                                    shape = RoundedCornerShape(12.dp),
                                    color = CifliXSurfaceElevated,
                                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "تحميل المزيد",
                                        color = CifliXAmber,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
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
