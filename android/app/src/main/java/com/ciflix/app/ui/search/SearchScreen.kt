package com.ciflix.app.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.ui.components.MediaPosterCard
import com.ciflix.app.ui.components.SectionHeaderRow
import com.ciflix.app.ui.components.ShimmerBox
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXAmberSoft
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXError
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXSurfaceVariant
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onOpenMedia: (compositeKey: String) -> Unit,
    bottomPadding: Dp = 0.dp,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current
    val gridState = rememberLazyGridState()
    val discoveryGridState = rememberLazyGridState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack)
    ) {
        // Sticky Cinema Search Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(color = CifliXAmberSoft, shape = RoundedCornerShape(13.dp), border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.42f)), modifier = Modifier.size(42.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Search, contentDescription = null, tint = CifliXAmber, modifier = Modifier.size(22.dp)) }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "البحث الذكي",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CifliXTextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "بحث فوري عبر جميع المصادر والإضافات المفعّلة",
                        style = MaterialTheme.typography.labelSmall,
                        color = CifliXTextSecondary
                    )
                    }
                }

                if (state.query.isNotBlank() && state.filteredResults.isNotEmpty()) {
                    Surface(
                        color = CifliXAmberSoft,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.42f))
                    ) {
                        Text(
                            text = "${state.filteredResults.size} نتيجة",
                            color = CifliXAmber,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = {
                    Text(
                        text = "ابحث عن فيلم، مسلسل، أنمي، ممثل أو تصنيف...",
                        color = CifliXTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (state.query.isNotBlank()) CifliXAmber else CifliXTextSecondary
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = state.query.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        IconButton(onClick = viewModel::clearQuery) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "مسح البحث",
                                tint = CifliXTextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CifliXSurfaceElevated,
                    unfocusedContainerColor = CifliXSurfaceElevated,
                    focusedBorderColor = CifliXAmber,
                    unfocusedBorderColor = CifliXCardBorder,
                    focusedTextColor = CifliXTextPrimary,
                    unfocusedTextColor = CifliXTextPrimary,
                    cursorColor = CifliXAmber
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        viewModel.executeSearch()
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Type Filter Chips with real counts
            val filterOptions = listOf(
                Triple(null, "الكل", state.countAll),
                Triple(MediaType.MOVIE, "أفلام", state.countMovies),
                Triple(MediaType.SERIES, "مسلسلات", state.countSeries),
                Triple(MediaType.ANIME, "أنمي", state.countAnime)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filterOptions, key = { it.second }) { (type, label, count) ->
                    val selected = state.selectedType == type
                    val chipText = if (state.query.isNotBlank() && state.countAll > 0) "$label ($count)" else label
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.onFilterType(type) },
                        label = {
                            Text(
                                text = chipText,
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

        if (state.isSearchingRemote) {
            LinearProgressIndicator(
                color = CifliXAmber,
                trackColor = CifliXSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }

        if (state.query.isBlank()) {
            // Pre-search Hub: Persistent Search History + Real Suggestions + Real Discovery Grid
            LazyVerticalGrid(
                state = discoveryGridState,
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 24.dp + bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.recentSearches.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "search_history_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = CifliXAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "عمليات البحث السابقة",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CifliXTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                TextButton(onClick = viewModel::clearHistory) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteSweep,
                                        contentDescription = null,
                                        tint = CifliXTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "مسح الكل",
                                        color = CifliXTextSecondary,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.recentSearches.forEach { historyQuery ->
                                    Surface(
                                        color = CifliXSurfaceElevated,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, CifliXCardBorder),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                keyboardController?.hide()
                                                viewModel.selectSuggestion(historyQuery)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = historyQuery,
                                                color = CifliXTextPrimary,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .clickable { viewModel.removeHistoryItem(historyQuery) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "حذف",
                                                    tint = CifliXTextSecondary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.suggestions.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "search_suggestions_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = CifliXAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "اقتراحات من المصادر المتصلة",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CifliXTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.suggestions.forEach { term ->
                                    Surface(
                                        color = CifliXAmberSoft,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                keyboardController?.hide()
                                                viewModel.selectSuggestion(term)
                                            }
                                    ) {
                                        Text(
                                            text = term,
                                            color = CifliXAmber,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.discoveryItems.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "search_discovery_header") {
                        SectionHeaderRow(
                            title = "أعمال شائعة في مصادرك",
                            countBadge = state.discoveryItems.size,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(
                        items = state.discoveryItems,
                        key = { "disc_${viewModel.compositeKey(it)}" }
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
                } else if (!state.isInitialCatalogLoading && state.recentSearches.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "search_empty_prompt") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = CifliXAmber,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "اكتب اسم أي فيلم أو مسلسل أو أنمي للبحث الفوري عبر مصادرك.",
                                    color = CifliXTextSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Live Query Mode: Instant Suggestions Strip + Real Results Grid
            if (state.suggestions.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.suggestions, key = { "live_sug_$it" }) { term ->
                        Surface(
                            color = CifliXSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CifliXCardBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    keyboardController?.hide()
                                    viewModel.selectSuggestion(term)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = CifliXAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = term,
                                    color = CifliXTextPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            when {
                state.isSearching -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = 24.dp + bottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        userScrollEnabled = false
                    ) {
                        items(9) {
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
                state.filteredResults.isEmpty() && (state.hasSearchedRemote || !state.isSearchingRemote) -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 32.dp)
                            .padding(bottom = bottomPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(CifliXSurfaceElevated)
                                .border(1.dp, CifliXCardBorder, RoundedCornerShape(18.dp))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SearchOff,
                                contentDescription = null,
                                tint = if (state.error != null) CifliXError else CifliXAmber,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = state.error ?: "لم يتم العثور على نتائج مطابقة لعبارة «${state.query.trim()}»",
                                color = if (state.error != null) CifliXError else CifliXTextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "جرّب كتابة جزء من الاسم أو التبديل بين اللغة العربية والإنجليزية أو تصفير الفلاتر.",
                                color = CifliXTextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (state.selectedType != null) {
                                    Button(
                                        onClick = { viewModel.onFilterType(null) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CifliXAmber,
                                            contentColor = Color.Black
                                        )
                                    ) {
                                        Text("عرض كل الأنواع", fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            keyboardController?.hide()
                                            viewModel.executeSearch()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CifliXAmber,
                                            contentColor = Color.Black
                                        )
                                    ) {
                                        Text("بحث شامل الآن", fontWeight = FontWeight.Bold)
                                    }
                                }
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
                            top = 10.dp,
                            bottom = 24.dp + bottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = state.filteredResults,
                            key = { viewModel.compositeKey(it) }
                        ) { item ->
                            val key = viewModel.compositeKey(item)
                            MediaPosterCard(
                                item = item,
                                onClick = {
                                    keyboardController?.hide()
                                    onOpenMedia(key)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                isWatched = key in state.watchedMediaIds,
                                progressFraction = state.progressByMediaId[key]
                            )
                        }
                    }
                }
            }
        }
    }
}
