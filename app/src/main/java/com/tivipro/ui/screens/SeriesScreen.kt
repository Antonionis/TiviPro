package com.tivipro.ui.screens

import com.tivipro.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import com.tivipro.ui.components.FocusBlue
import androidx.compose.ui.focus.onFocusChanged
import com.tivipro.ui.theme.StatusSuccess
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tivipro.model.Episode
import com.tivipro.model.Series
import com.tivipro.ui.components.FocusableCard
import com.tivipro.ui.components.TiviProLogo
import com.tivipro.ui.components.SeriesDetailDialog
import com.tivipro.ui.theme.DarkBackground
import com.tivipro.ui.theme.GoldAccent
import com.tivipro.ui.theme.OrangeGlow
import com.tivipro.ui.theme.OrangePrimary
import com.tivipro.ui.theme.SurfaceDarkCard
import com.tivipro.ui.theme.TextMuted
import com.tivipro.ui.theme.TextSecondary
import com.tivipro.ui.viewmodel.VodViewModel

@Composable
fun SeriesScreen(
    viewModel: VodViewModel,
    onEpisodePlay: (Episode, Long) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val watchedSet by viewModel.repository.watchedItemIdsFlow.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var hideWatched by remember { mutableStateOf(false) }
    var filteredSeriesList by remember { mutableStateOf(uiState.seriesList) }

    var matchedActorMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    // Step 1: Instant Local Search (runs in < 1ms on every single keypress as you type)
    LaunchedEffect(uiState.seriesList, searchQuery, hideWatched, watchedSet) {
        val query = searchQuery.trim()
        val allSeries = uiState.seriesList

        if (query.isBlank() && !hideWatched) {
            filteredSeriesList = allSeries
            matchedActorMap = emptyMap()
            return@LaunchedEffect
        }

        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val persistentIndex = viewModel.repository.getPersistentCastIndex()

            val localMatchResults = com.tivipro.data.network.SearchNormalization.filterAndMatchSeries(
                allSeries = allSeries,
                query = query,
                actorResults = emptyList(),
                persistentIndex = persistentIndex,
                repository = viewModel.repository
            )

            val localFilteredResults = localMatchResults.filter { match ->
                if (hideWatched) {
                    val status = viewModel.getSeriesWatchStatus(match.series, emptyList())
                    val isCompletedLocally = viewModel.isSeriesWatched(match.series.id)
                    status != com.tivipro.data.repository.WatchStatus.COMPLETED && !isCompletedLocally
                } else true
            }

            val localMatchedActorMap = mutableMapOf<String, String>()
            localFilteredResults.forEach { match ->
                if (!match.isTitleMatch && !match.matchedActorName.isNullOrBlank()) {
                    localMatchedActorMap[match.series.id] = match.matchedActorName
                }
            }

            val localSeriesList = localFilteredResults.map { it.series }

            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                matchedActorMap = localMatchedActorMap
                filteredSeriesList = localSeriesList
            }
        }
    }

    // Step 2: Async TMDB Person Search (debounced 250ms for background network credits query)
    LaunchedEffect(uiState.seriesList, searchQuery, hideWatched) {
        val query = searchQuery.trim()
        if (query.length < 3) return@LaunchedEffect

        kotlinx.coroutines.delay(250L)

        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            try {
                val actorResults = com.tivipro.data.network.TmdbHelper.searchActorCredits(query)
                if (actorResults.isNotEmpty()) {
                    val persistentIndex = viewModel.repository.getPersistentCastIndex()
                    val tmdbMatchResults = com.tivipro.data.network.SearchNormalization.filterAndMatchSeries(
                        allSeries = uiState.seriesList,
                        query = query,
                        actorResults = actorResults,
                        persistentIndex = persistentIndex,
                        repository = viewModel.repository
                    )

                    val tmdbFilteredResults = tmdbMatchResults.filter { match ->
                        if (hideWatched) {
                            val status = viewModel.getSeriesWatchStatus(match.series, emptyList())
                            val isCompletedLocally = viewModel.isSeriesWatched(match.series.id)
                            status != com.tivipro.data.repository.WatchStatus.COMPLETED && !isCompletedLocally
                        } else true
                    }

                    val tmdbMatchedActorMap = mutableMapOf<String, String>()
                    tmdbFilteredResults.forEach { match ->
                        if (!match.isTitleMatch && !match.matchedActorName.isNullOrBlank()) {
                            tmdbMatchedActorMap[match.series.id] = match.matchedActorName
                        }
                    }

                    val tmdbSeriesList = tmdbFilteredResults.map { it.series }

                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        matchedActorMap = tmdbMatchedActorMap
                        filteredSeriesList = tmdbSeriesList
                    }
                }
            } catch (_: Exception) {}
        }
    }

    val gridState = rememberLazyGridState()
    val firstSeriesFocusRequester = remember { FocusRequester() }
    val selectedCategoryFocusRequester = remember { FocusRequester() }
    var hasFocusedForCategory by remember(uiState.selectedSeriesCategory, uiState.isSeriesFavoritesSelected) { mutableStateOf(false) }
    var focusedSeriesId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.seriesList, uiState.selectedSeriesCategory, uiState.isSeriesFavoritesSelected) {
        if (!hasFocusedForCategory && uiState.seriesList.isNotEmpty()) {
            try {
                firstSeriesFocusRequester.requestFocus()
                hasFocusedForCategory = true
            } catch (_: Exception) {}
        }
    }

    // Series Detail Modal
    uiState.selectedSeries?.let { selectedSeries ->
        SeriesDetailDialog(
            series = selectedSeries,
            selectedSeasonNum = uiState.selectedSeasonNum,
            episodes = uiState.seriesEpisodes,
            isLoading = uiState.isLoading,
            onSeasonSelect = { num -> viewModel.selectSeason(num) },
            onEpisodePlay = { ep, startPos ->
                viewModel.selectSeries(null)
                onEpisodePlay(ep, startPos)
            },
            onToggleFavorite = { id -> viewModel.toggleSeriesFavorite(id) },
            onDismiss = { viewModel.selectSeries(null) }
        )
    }

    LaunchedEffect(Unit) {
        viewModel.selectSeriesCategory(null)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        val screenWidth = maxWidth
        val isCompactWidth = screenWidth < 600.dp
        val isMobile = maxHeight < 450.dp || screenWidth < 600.dp
        val horizontalPadding = if (isCompactWidth) 14.dp else 28.dp
        val verticalPadding = if (maxHeight < 500.dp) 8.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = "Series",
                        tint = OrangePrimary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Series",
                        fontSize = if (isCompactWidth) 16.sp else 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

                    // Hide Watched Button
                    FocusableCard(
                        onClick = { hideWatched = !hideWatched },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (hideWatched) StatusSuccess else Color(0xFF1B1B2C)
                        ),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (hideWatched) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Ocultar vistos",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (hideWatched) "VISTOS OCULTOS" else "OCULTAR VISTOS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    var isSearchFocused by remember { mutableStateOf(false) }

                    // Real-time Search Box for SERIES
                    @OptIn(ExperimentalMaterial3Api::class)
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(FocusBlue),
                        decorationBox = { innerTextField ->
                            OutlinedTextFieldDefaults.DecorationBox(
                                value = searchQuery,
                                innerTextField = innerTextField,
                                enabled = true,
                                singleLine = true,
                                visualTransformation = VisualTransformation.None,
                                interactionSource = remember { MutableInteractionSource() },
                                placeholder = {
                                    Text(
                                        text = "Buscar serie o actor...",
                                        fontSize = 10.5.sp,
                                        color = TextMuted,
                                        maxLines = 1
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Buscar serie",
                                        tint = if (isSearchFocused) FocusBlue else OrangePrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { searchQuery = "" },
                                            modifier = Modifier.size(16.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Limpiar",
                                                tint = Color.White,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                container = {
                                    OutlinedTextFieldDefaults.Container(
                                        enabled = true,
                                        isError = false,
                                        interactionSource = remember { MutableInteractionSource() },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = Color(0xFF1B1B2C),
                                            unfocusedContainerColor = Color(0xFF1B1B2C),
                                            focusedBorderColor = FocusBlue,
                                            unfocusedBorderColor = Color(0xFF33334A)
                                        ),
                                        shape = RoundedCornerShape(16.dp),
                                        focusedBorderThickness = 2.dp,
                                        unfocusedBorderThickness = 1.dp
                                    )
                                }
                            )
                        },
                        modifier = Modifier
                            .width(if (isCompactWidth) 140.dp else 180.dp)
                            .height(36.dp)
                            .onFocusChanged { state ->
                                isSearchFocused = state.isFocused
                                if (state.isFocused) {
                                    keyboardController?.show()
                                }
                            }
                    )

                    TiviProLogo(sizeScale = if (isCompactWidth) 0.65f else 0.75f, showGlow = false)
                }
            }

            // Category Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                item {
                    val isAllSelected = uiState.selectedSeriesCategory == null && !uiState.isSeriesFavoritesSelected
                    FocusableCard(
                        onClick = { viewModel.selectSeriesCategory(null) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = if (isAllSelected) Modifier.focusRequester(selectedCategoryFocusRequester) else Modifier
                    ) {
                        Box(
                            modifier = Modifier
                                .background(if (isAllSelected) OrangePrimary else Color(0xFF222232))
                                .border(
                                    width = if (isAllSelected) 2.dp else 1.dp,
                                    color = if (isAllSelected) OrangeGlow else Color(0xFF33334A),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Todas las Series",
                                color = if (isAllSelected) Color.White else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isAllSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    }
                }

                item {
                    val isFavSelected = uiState.isSeriesFavoritesSelected
                    FocusableCard(
                        onClick = { viewModel.selectSeriesFavorites() },
                        shape = RoundedCornerShape(18.dp),
                        modifier = if (isFavSelected) Modifier.focusRequester(selectedCategoryFocusRequester) else Modifier
                    ) {
                        Box(
                            modifier = Modifier
                                .background(if (isFavSelected) OrangePrimary else Color(0xFF222232))
                                .border(
                                    width = if (isFavSelected) 2.dp else 1.dp,
                                    color = if (isFavSelected) OrangeGlow else Color(0xFF33334A),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "⭐ Favoritos",
                                color = if (isFavSelected) Color.White else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isFavSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    }
                }

                items(uiState.seriesCategories, key = { it.id }) { cat ->
                    val isSelected = uiState.selectedSeriesCategory?.id == cat.id
                    FocusableCard(
                        onClick = { viewModel.selectSeriesCategory(cat) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = if (isSelected) Modifier.focusRequester(selectedCategoryFocusRequester) else Modifier
                    ) {
                        Box(
                            modifier = Modifier
                                .background(if (isSelected) OrangePrimary else Color(0xFF222232))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) OrangeGlow else Color(0xFF33334A),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.name,
                                color = if (isSelected) Color.White else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = OrangePrimary)
                }
            } else if (uiState.seriesList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = "No se encontraron series de TV.", color = TextMuted, fontSize = 13.sp)
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = if (isMobile) 75.dp else 110.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(filteredSeriesList, key = { index, s -> if (s.id.isNotBlank()) "${s.id}_$index" else "item_$index" }) { index, series ->
                        val watchStatus = remember(series.id, watchedSet, uiState.seriesEpisodes) { viewModel.getSeriesWatchStatus(series, uiState.seriesEpisodes) }
                        SeriesCard(
                            series = series,
                            watchStatus = watchStatus,
                            matchedActorBadge = matchedActorMap[series.id],
                            onClick = {
                                focusedSeriesId = series.id
                                viewModel.selectSeries(series)
                            },
                            isRecentlyClosedDetail = (uiState.selectedSeries == null && series.id == focusedSeriesId),
                            onFocusRestored = { focusedSeriesId = null },
                            modifier = Modifier
                                .focusProperties {
                                    if (index == 0) {
                                        up = selectedCategoryFocusRequester
                                    }
                                }
                                .then(if (index == 0) Modifier.focusRequester(firstSeriesFocusRequester) else Modifier)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SeriesCard(
    series: Series,
    watchStatus: com.tivipro.data.repository.WatchStatus = com.tivipro.data.repository.WatchStatus.NONE,
    matchedActorBadge: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRecentlyClosedDetail: Boolean = false,
    onFocusRestored: () -> Unit = {}
) {
    val cardFocusRequester = remember(series.id) { FocusRequester() }

    LaunchedEffect(isRecentlyClosedDetail) {
        if (isRecentlyClosedDetail) {
            try {
                cardFocusRequester.requestFocus()
                onFocusRestored()
            } catch (_: Exception) {}
        }
    }

    FocusableCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .focusRequester(cardFocusRequester),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!series.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = series.posterUrl,
                    contentDescription = series.name,
                    contentScale = ContentScale.Fit,
                    error = painterResource(id = R.drawable.logo),
                    placeholder = painterResource(id = R.drawable.logo),
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SurfaceDarkCard)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SurfaceDarkCard)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = series.name,
                            tint = OrangePrimary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = series.name,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            series.rating?.let { rating ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Calificación",
                            tint = GoldAccent,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "$rating",
                            color = GoldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Watched Checkmark Badge ("Stick" on top-left: ✓ VISTO only if completed, ▶ VIENDO if in progress)
            if (watchStatus == com.tivipro.data.repository.WatchStatus.COMPLETED) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(com.tivipro.ui.theme.StatusSuccess)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✓ VISTO",
                        color = Color.White,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            } else if (watchStatus == com.tivipro.data.repository.WatchStatus.IN_PROGRESS) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(OrangePrimary)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "▶ VIENDO",
                        color = Color.White,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(55.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))
                        )
                    )
                    .padding(6.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Column {
                    Text(
                        text = series.name,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
