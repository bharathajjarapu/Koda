package com.ivor.ivormusic.ui.search

import androidx.compose.ui.res.stringResource
import com.ivor.ivormusic.R

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.TextButton
import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.ui.library.OfferSongsForSelection
import com.ivor.ivormusic.ui.library.songRowClick
import com.ivor.ivormusic.data.isUnknownArtist
import com.ivor.ivormusic.data.isUnknownTitle
import com.ivor.ivormusic.ui.home.HomeViewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.SegmentedListItem
import com.ivor.ivormusic.ui.components.SegmentedFooterShape
import com.ivor.ivormusic.ui.components.SegmentedGroup
import com.ivor.ivormusic.ui.components.segmentedRowShape
import kotlinx.coroutines.delay

/**
 * A result row's place in its segmented group. [hasMore] means a closing
 * footer segment is drawn below the last row.
 */
private fun getSegmentedShape(index: Int, count: Int, hasMore: Boolean = false): Shape =
    segmentedRowShape(index, count, continues = hasMore)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchScreen(
    songs: List<Song>,
    onPlayQueue: (List<Song>, Song?) -> Unit,
    onShuffleQueue: (List<Song>) -> Unit,
    /** Long-press a song result: opens the shared song options sheet. */
    onSongLongPress: ((Song) -> Unit)? = null,
    contentPadding: PaddingValues,
    viewModel: HomeViewModel,
    /** False while an expanded player covers this freshly composed screen. */
    requestInitialFocus: Boolean = true,
    modifier: Modifier = Modifier,
    /**
     * Hoisted by HomeScreen so the results keep their place across a tab switch
     * and the nav bar can send them back to the top on a re-tap. Still drives
     * the paging trigger below, which is what it was remembered here for.
     */
    listState: androidx.compose.foundation.lazy.LazyListState =
        androidx.compose.foundation.lazy.rememberLazyListState()
) {
    var initialFocusConsumed by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var visibleLocalCount by rememberSaveable(query) { mutableIntStateOf(20) }
    val focusManager = LocalFocusManager.current
    
    // Search history and focus state
    val searchHistory by viewModel.searchHistory.collectAsState()
    // Read here rather than threaded from MainActivity: ThemePreferences
    // instances listen to the same preference file, so a flip in Settings
    // reaches this one, and the alternative is another parameter through a
    // screen that already takes a long list of them.
    val searchScreenContext = androidx.compose.ui.platform.LocalContext.current
    val searchThemePreferences = remember(searchScreenContext) {
        com.ivor.ivormusic.data.ThemePreferences(searchScreenContext)
    }
    val showRecentSearches by searchThemePreferences.showRecentSearches.collectAsState()
    var isSearchFocused by remember { mutableStateOf(false) }

    // Theme colors from MaterialTheme
    val backgroundColor = MaterialTheme.colorScheme.background
    val cardColor = MaterialTheme.colorScheme.surfaceContainer
    val textColor = MaterialTheme.colorScheme.onBackground
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    // Filter local songs based on query
    val filteredLocalSongs = remember(query, songs) {
        if (query.isEmpty()) songs
        else songs.filter { song ->
            song.title.contains(query, ignoreCase = true) ||
            song.artist.contains(query, ignoreCase = true) ||
            song.album.contains(query, ignoreCase = true)
        }
    }
    OfferSongsForSelection(filteredLocalSongs)

    LaunchedEffect(query, filteredLocalSongs.size) {
        androidx.compose.runtime.snapshotFlow {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount.takeIf { lastVisible >= 0 && lastVisible >= it - 3 }
        }.collect { itemCount ->
            if (itemCount != null && visibleLocalCount < filteredLocalSongs.size) visibleLocalCount += 20
        }
    }

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
    ) {
        // Wide windows: results in columns rather than one long strip, and
        // the page centred past a reading width so a desktop-sized window does
        // not put a result's title a metre from its play button.
        val searchWide = maxWidth >= SEARCH_WIDE_MIN_WIDTH
        val pageSidePadding = ((maxWidth - SEARCH_PAGE_MAX_WIDTH) / 2).coerceAtLeast(0.dp)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = pageSidePadding,
                end = pageSidePadding,
                bottom = contentPadding.calculateBottomPadding() + 140.dp
            )
        ) {
            item {
                SearchHeroHeader(
                    query = query,
                    onQueryChange = { query = it },
                    onFocusChanged = { isSearchFocused = it },
                    onSearch = {
                        if (it.isNotBlank()) {
                            viewModel.addToSearchHistory(it)
                            focusManager.clearFocus()
                        }
                    },
                    placeholderText = stringResource(R.string.search_placeholder_music),
                    primaryColor = primaryColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    requestInitialFocus = requestInitialFocus && !initialFocusConsumed,
                    onInitialFocusConsumed = { initialFocusConsumed = true }
                )
            }

            when {
                isSearchFocused && query.isEmpty() && showRecentSearches &&
                    searchHistory.isNotEmpty() -> {
                    item {
                        // A list of short queries across a whole tablet puts
                        // each one's remove button a screen away from it; on
                        // a wide window it is a reading column instead.
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = SEARCH_HISTORY_MAX_WIDTH)
                                    .fillMaxWidth()
                            ) {
                                SearchHistoryList(
                                    history = searchHistory,
                                    onHistoryClick = {
                                        query = it
                                        focusManager.clearFocus()
                                    },
                                    onRemoveClick = { viewModel.removeFromSearchHistory(it) },
                                    onClearAll = { viewModel.clearSearchHistory() },
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor
                                )
                            }
                        }
                    }
                }

                filteredLocalSongs.isEmpty() -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    shape = CircleShape,
                                    color = secondaryTextColor.copy(alpha = 0.1f),
                                    modifier = Modifier.size(100.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(48.dp),
                                            tint = secondaryTextColor.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    stringResource(R.string.search_no_results),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textColor
                                )
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(onClick = { onPlayQueue(filteredLocalSongs, null) }) {
                                Text(stringResource(R.string.action_play_all))
                            }
                            TextButton(onClick = { onShuffleQueue(filteredLocalSongs) }) {
                                Text(stringResource(R.string.cd_shuffle))
                            }
                        }
                    }

                    val displayedLocal = filteredLocalSongs.take(visibleLocalCount)
                    val hasMoreLocal = filteredLocalSongs.size > visibleLocalCount

                    if (searchWide) {
                        wideSongResults(
                            songs = displayedLocal,
                            keyPrefix = "local",
                            hasMore = hasMoreLocal,
                            onPlay = { onPlayQueue(filteredLocalSongs, it) },
                            onLongPress = onSongLongPress,
                            cardColor = cardColor,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = primaryColor,
                        )
                    } else {
                        itemsIndexed(displayedLocal) { index, song ->
                            SearchSongCard(
                                song = song,
                                onClick = { onPlayQueue(filteredLocalSongs, song) },
                                onLongClick = onSongLongPress?.let { press -> { press(song) } },
                                cardColor = cardColor,
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor,
                                accentColor = primaryColor,
                                shape = getSegmentedShape(index, displayedLocal.size, hasMoreLocal),
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                            if (index < displayedLocal.size - 1) {
                                Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
                            }
                        }
                    }
                    if (hasMoreLocal) {
                        item {
                            Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
                            ShowMoreButton(
                                onClick = { visibleLocalCount += 20 },
                                cardColor = cardColor,
                                primaryColor = primaryColor
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Hero Header with Search Bar
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchHeroHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onSearch: (String) -> Unit,
    placeholderText: String,
    primaryColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    requestInitialFocus: Boolean,
    onInitialFocusConsumed: () -> Unit
) {
    // Once per visit: this header is a lazy item, so it re-enters composition
    // on scroll and relayout, and each re-entry used to pop the keyboard.
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val stillWanted by androidx.compose.runtime.rememberUpdatedState(requestInitialFocus)
    LaunchedEffect(Unit) {
        if (!requestInitialFocus) return@LaunchedEffect
        delay(150)
        if (!stillWanted) return@LaunchedEffect
        onInitialFocusConsumed()
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Guard against invalid dimensions during transitions
        if (maxWidth <= 0.dp) {
            return@BoxWithConstraints
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                stringResource(R.string.search_title),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))

            // Flat expressive search field: no elevation, no shadow. The shape
            // is the design - a pill container on surfaceContainerHigh with a
            // hairline outlineVariant border that becomes a 1.5dp primary ring
            // on focus - instead of depth. PixelPlayer's DockedSearchBar this
            // is measured against tints everything primaryContainer and paints
            // its placeholder in primary; this stays neutral until focus, then
            // answers with the primary border and leading icon.
            val searchInteraction = remember { MutableInteractionSource() }
            val isFieldFocused by searchInteraction.collectIsFocusedAsState()
            LaunchedEffect(isFieldFocused) { onFocusChanged(isFieldFocused) }
            val fieldContainer by animateColorAsState(
                targetValue = if (isFieldFocused || query.isNotEmpty()) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                label = "searchFieldContainer"
            )
            val fieldBorder by animateColorAsState(
                targetValue = if (isFieldFocused) {
                    primaryColor
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                label = "searchFieldBorder"
            )
            val fieldBorderWidth by animateFloatAsState(
                targetValue = if (isFieldFocused) 1.5f else 1f,
                label = "searchFieldBorderWidth"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(fieldContainer)
                    .border(
                        width = fieldBorderWidth.dp,
                        color = fieldBorder,
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = if (isFieldFocused) primaryColor else secondaryTextColor,
                    modifier = Modifier.size(40.dp).padding(9.dp)
                )

                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            placeholderText,
                            color = secondaryTextColor,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(primaryColor),
                        interactionSource = searchInteraction,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onSearch = { onSearch(query) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }

                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = stringResource(R.string.cd_clear),
                            tint = secondaryTextColor
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

/**
 * Show More Button for segmented lists
 */
@Composable
private fun ShowMoreButton(
    onClick: () -> Unit,
    cardColor: Color,
    primaryColor: Color
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(SegmentedFooterShape)
            .clickable(onClick = onClick),
        shape = SegmentedFooterShape,
        color = cardColor,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                stringResource(R.string.action_show_more),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = primaryColor
            )
        }
    }
}

/**
 * Song Card for search results
 */
@Composable
private fun SearchSongCard(
    song: Song,
    onClick: () -> Unit,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    shape: Shape = RoundedCornerShape(20.dp),
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .songRowClick(onClick = onClick, onLongClick = onLongClick, song = song),
        shape = shape,
        color = cardColor,
        tonalElevation = 1.dp
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = song.title.takeIf { !isUnknownTitle(it) } ?: stringResource(R.string.untitled_song),
                    color = com.ivor.ivormusic.ui.components.nowPlayingTitleColor(song.id, textColor),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            supportingContent = {
                Text(
                    text = song.artist.takeIf { !isUnknownArtist(it) } ?: stringResource(R.string.unknown_artist),
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingContent = {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(14.dp),
                        color = accentColor.copy(alpha = 0.15f),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(24.dp)
                            )
                            com.ivor.ivormusic.ui.components.SongArtwork(song, null, Modifier.matchParentSize())
                        }
                    }
                    com.ivor.ivormusic.ui.components.NowPlayingMark(song.id, Modifier.matchParentSize())
                    com.ivor.ivormusic.ui.components.SongSelectedMark(song, Modifier.matchParentSize().zIndex(1f))
                }
            },
            trailingContent = {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play),
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                headlineColor = textColor,
                supportingColor = secondaryTextColor
            )
        )
    }
}

/** From this width results go into columns; below it, the phone's one list. */
private val SEARCH_WIDE_MIN_WIDTH = 840.dp

/** The widest the results page grows before it centres. */
private val SEARCH_PAGE_MAX_WIDTH = 1440.dp

/** Recent searches: a reading column, whatever the window. */
private val SEARCH_HISTORY_MAX_WIDTH = 720.dp

/** How many results the opening band shows: the top result and four beside it. */
private const val SEARCH_LEAD_COUNT = 5

/**
 * Song results on a wide window.
 *
 * The first result is what most searches were for, so it gets the room: a
 * Lead with one large card and four nearby rows, then show two columns.
 *
 * Paging is unchanged: it fires when the last visible row nears the end of
 * the list, which rows of two reach the same way rows of one do.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.wideSongResults(
    songs: List<Song>,
    keyPrefix: String,
    hasMore: Boolean,
    onPlay: (Song) -> Unit,
    onLongPress: ((Song) -> Unit)?,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
) {
    val lead = songs.take(SEARCH_LEAD_COUNT)
    val top = lead.firstOrNull() ?: return
    val beside = lead.drop(1)
    item(key = "$keyPrefix-lead") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SearchTopResultCard(
                song = top,
                onPlay = { onPlay(top) },
                onLongClick = onLongPress?.let { press -> { press(top) } },
                modifier = Modifier
                    .weight(0.42f)
                    .height(SEARCH_TOP_RESULT_HEIGHT)
            )
            Column(
                modifier = Modifier.weight(0.58f),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                beside.forEachIndexed { index, song ->
                    SearchSongCard(
                        song = song,
                        onClick = { onPlay(song) },
                        onLongClick = onLongPress?.let { press -> { press(song) } },
                        cardColor = cardColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = accentColor,
                        shape = getSegmentedShape(index, beside.size)
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    val rows = songs.drop(SEARCH_LEAD_COUNT).chunked(2)
    itemsIndexed(rows, key = { index, _ -> "$keyPrefix-row-$index" }) { rowIndex, pair ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            pair.forEach { song ->
                SearchSongCard(
                    song = song,
                    onClick = { onPlay(song) },
                    onLongClick = onLongPress?.let { press -> { press(song) } },
                    cardColor = cardColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    accentColor = accentColor,
                    shape = getSegmentedShape(rowIndex, rows.size, hasMore = hasMore),
                    modifier = Modifier.weight(1f)
                )
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
        if (rowIndex < rows.lastIndex) Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
    }
}

/** Four result rows and their gaps, so the card and the rows beside it end together. */
private val SEARCH_TOP_RESULT_HEIGHT = 312.dp

/**
 * The first result, given the room its likelihood earns: cover, title and
 * artist large, with Play as a real button.
 */
@Composable
private fun SearchTopResultCard(
    song: Song,
    onPlay: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .songRowClick(onClick = onPlay, onLongClick = onLongClick, song = song)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                com.ivor.ivormusic.ui.components.SongArtwork(song, null, Modifier.matchParentSize())
                com.ivor.ivormusic.ui.components.NowPlayingMark(song.id, Modifier.matchParentSize(), barSize = 32.dp)
                com.ivor.ivormusic.ui.components.SongSelectedMark(song, Modifier.matchParentSize().zIndex(1f))
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.search_top_result),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = song.title.takeIf { !isUnknownTitle(it) } ?: stringResource(R.string.untitled_song),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = com.ivor.ivormusic.ui.components.nowPlayingTitleColor(
                    song.id,
                    MaterialTheme.colorScheme.onSurface
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist.takeIf { !isUnknownArtist(it) } ?: stringResource(R.string.unknown_artist),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.Button(onClick = onPlay) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.cd_play))
            }
        }
    }
}

/**
 * Search History List Composable
 */
@Composable
fun SearchHistoryList(
    history: List<String>,
    onHistoryClick: (String) -> Unit,
    onRemoveClick: (String) -> Unit,
    onClearAll: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.recent_searches),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = secondaryTextColor
            )
            TextButton(onClick = onClearAll) {
                Text(
                    stringResource(R.string.action_clear_all),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        
        // Real segmented rows: the press morph, the group's own gap, and a
        // full-size remove target (it was a 32dp button).
        SegmentedGroup(history) { index, count, query ->
            SegmentedListItem(
                onClick = { onHistoryClick(query) },
                shapes = ListItemDefaults.segmentedShapes(index, count),
                colors = com.ivor.ivormusic.ui.components.segmentedColorsOver(MaterialTheme.colorScheme.background),
                leadingContent = { Icon(Icons.Rounded.History, contentDescription = null) },
                trailingContent = {
                    IconButton(onClick = { onRemoveClick(query) }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_remove))
                    }
                }
            ) {
                Text(query, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
