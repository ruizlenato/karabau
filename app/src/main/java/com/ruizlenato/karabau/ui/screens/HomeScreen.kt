package com.ruizlenato.karabau.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ruizlenato.karabau.data.model.BookmarkItem
import com.ruizlenato.karabau.data.local.SettingsDataStore
import com.ruizlenato.karabau.data.model.Settings
import com.ruizlenato.karabau.data.model.canAcceptBookmarks
import com.ruizlenato.karabau.data.remote.ApiResult
import com.ruizlenato.karabau.ui.viewmodel.ListOptions
import com.ruizlenato.karabau.ui.viewmodel.HomeViewModel
import com.ruizlenato.karabau.R
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.core.net.toUri

private data class HomeDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val homeDestinations = listOf(
    HomeDestination(
        labelRes = R.string.home_tab,
        selectedIcon = Icons.Default.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    HomeDestination(
        labelRes = R.string.tags_tab,
        selectedIcon = Icons.Default.LocalOffer,
        unselectedIcon = Icons.Outlined.LocalOffer
    ),
    HomeDestination(
        labelRes = R.string.lists_tab,
        selectedIcon = Icons.AutoMirrored.Filled.FormatListBulleted,
        unselectedIcon = Icons.AutoMirrored.Outlined.FormatListBulleted
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    onLogout: () -> Unit,
    onAddBookmark: () -> Unit = {},
    onManageCustomHeaders: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: androidx.compose.animation.AnimatedContentScope,
    savedStateHandle: androidx.lifecycle.SavedStateHandle? = null
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val homeViewModel: HomeViewModel = viewModel()
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val displayedBookmarks by homeViewModel.displayedBookmarks.collectAsStateWithLifecycle()
    var selectedBookmark by remember { mutableStateOf<BookmarkItem?>(null) }
    var addingBookmark by remember { mutableStateOf<BookmarkItem?>(null) }
    var targetListId by remember { mutableStateOf<String?>(null) }
    var addToListError by remember { mutableStateOf<String?>(null) }
    var isAddingToList by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val settingsDataStore = remember(context) { SettingsDataStore(context.applicationContext) }
    val currentSettings by settingsDataStore.settingsFlow.collectAsStateWithLifecycle(initialValue = Settings())
    val snackBarHostState = remember { SnackbarHostState() }
    val snackBarScope = rememberCoroutineScope()
    val bookmarkDeletedMessage = stringResource(R.string.bookmark_deleted)
    val undoActionLabel = stringResource(R.string.undo)

    fun dismissSelectedBookmark() {
        selectedBookmark = null
    }

    fun updateSelectedBookmark(updated: BookmarkItem) {
        selectedBookmark = updated
    }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { homeViewModel.loadSavedItems() }
            launch { homeViewModel.loadTags() }
            launch { homeViewModel.loadLists() }
        }
    }

    LaunchedEffect(homeUiState.hasCompletedInitialBookmarksLoad) {
        if (homeUiState.hasCompletedInitialBookmarksLoad) {
            homeViewModel.syncArchiveDisplayBehaviourAfterInitialLoad()
        }
    }

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.let { handle ->
            val flow = handle.getStateFlow("bookmark_created", false)
            flow.collect { created ->
                if (created) {
                    handle["bookmark_created"] = false
                    homeViewModel.refreshSavedItems()
                    homeViewModel.refreshListBookmarks()
                }
            }
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) {
            homeViewModel.loadTags()
        } else if (selectedTab == 2) {
            homeViewModel.loadLists()
        }
    }

    LaunchedEffect(homeUiState.profileImage, homeUiState.profileImageHeaders) {
        val profileImage = homeUiState.profileImage
        if (!profileImage.isNullOrBlank()) {
            context.imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(profileImage)
                    .apply {
                        homeUiState.profileImageHeaders.forEach { (key, value) ->
                            setHeader(key, value)
                        }
                    }
                    .build()
            )
        }
    }

    BackHandler(enabled = selectedTab == 0 && homeUiState.isSearchActive) {
        homeViewModel.onSearchActiveChange(false)
        homeViewModel.onSearchQueryChange("")
    }

    BackHandler(enabled = selectedTab == 3) {
        selectedTab = 0
    }

    BackHandler(enabled = selectedTab == 1 && homeUiState.selectedTag != null) {
        homeViewModel.closeTagDetail()
    }

    BackHandler(enabled = selectedTab == 2 && homeUiState.selectedList != null) {
        homeViewModel.closeListDetail()
    }

    if (homeUiState.isCreateListOpen) {
        CreateListDialog(
            lists = homeUiState.lists,
            isCreating = homeUiState.isCreatingList,
            error = homeUiState.createListError,
            onEdit = homeViewModel::clearCreateListError,
            onDismiss = homeViewModel::closeCreateList,
            onCreate = homeViewModel::createList
        )
    }

    AnimatedContent(
        targetState = selectedTab,
        transitionSpec = {
            val emphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
            val emphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

            when {
                targetState == 3 && initialState != 3 -> {
                    (slideInHorizontally(
                        initialOffsetX = { fullWidth -> (fullWidth * 0.30f).toInt() },
                        animationSpec = tween(durationMillis = 400, easing = emphasizedDecelerate)
                    ) + fadeIn(animationSpec = tween(200, delayMillis = 50, easing = LinearOutSlowInEasing)))
                        .togetherWith(
                            slideOutHorizontally(
                                targetOffsetX = { fullWidth -> -(fullWidth * 0.10f).toInt() },
                                animationSpec = tween(durationMillis = 350, easing = emphasizedAccelerate)
                            ) + fadeOut(animationSpec = tween(150, easing = FastOutLinearInEasing))
                        ).using(SizeTransform(clip = false))
                }

                initialState == 3 && targetState != 3 -> {
                    (slideInHorizontally(
                        initialOffsetX = { fullWidth -> -(fullWidth * 0.10f).toInt() },
                        animationSpec = tween(durationMillis = 400, easing = emphasizedDecelerate)
                    ) + fadeIn(animationSpec = tween(250, delayMillis = 100, easing = LinearOutSlowInEasing)))
                        .togetherWith(
                            slideOutHorizontally(
                                targetOffsetX = { fullWidth -> (fullWidth * 0.30f).toInt() },
                                animationSpec = tween(durationMillis = 350, easing = emphasizedAccelerate)
                            ) + fadeOut(animationSpec = tween(200, easing = FastOutLinearInEasing))
                        ).using(SizeTransform(clip = false))
                }

                else -> {
                    fadeIn(animationSpec = tween(120))
                        .togetherWith(fadeOut(animationSpec = tween(90)))
                }
            }
        },
        label = "mainTabTransition"
    ) { activeTab ->
        if (activeTab == 3) {
            SettingsContent(
                onLogout = onLogout,
                onBack = { selectedTab = 0 },
                onCustomHeadersClick = onManageCustomHeaders
            )
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackBarHostState) },
                topBar = {
                    if (activeTab == 0) {
                        HomeTopBar(
                            query = homeUiState.searchQuery,
                            isSearchActive = homeUiState.isSearchActive,
                            profileName = homeUiState.profileName,
                            profileImage = homeUiState.profileImage,
                            profileImageHeaders = homeUiState.profileImageHeaders,
                            onQueryChange = homeViewModel::onSearchQueryChange,
                            onSearchActiveChange = homeViewModel::onSearchActiveChange,
                            onClearQuery = { homeViewModel.onSearchQueryChange("") },
                            onProfileClick = {
                                homeViewModel.onSearchActiveChange(false)
                                homeViewModel.onSearchQueryChange("")
                                selectedTab = 3
                            }
                        )
                    }
                },
                floatingActionButton = {
                    if (activeTab == 0 && !homeUiState.isSearchActive) {
                        with(sharedTransitionScope) {
                            FloatingActionButton(
                                onClick = onAddBookmark,
                                modifier = Modifier
                                    .size(70.dp)
                                    .sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "create_bookmark_container"),
                                        animatedVisibilityScope = animatedContentScope,
                                        boundsTransform = BoundsTransform { _, _ ->
                                            tween(
                                                durationMillis = 600,
                                                easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
                                            )
                                        },
                                        clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(16.dp)),
                                        enter = fadeIn(tween(250, delayMillis = 200, easing = FastOutSlowInEasing)),
                                        exit = fadeOut(tween(100, easing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)))
                                    ),
                                shape = RoundedCornerShape(16.dp),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = stringResource(R.string.add_bookmark),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    } else if (activeTab == 2 && homeUiState.selectedList == null) {
                        FloatingActionButton(
                            onClick = homeViewModel::openCreateList,
                            modifier = Modifier.size(70.dp),
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.create_list), modifier = Modifier.size(28.dp))
                        }
                    }
                },
                floatingActionButtonPosition = FabPosition.End,
                bottomBar = {
                    if (!homeUiState.isSearchActive) {
                        val navigationBarColor = NavigationBarDefaults.containerColor
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = navigationBarColor
                        ) {
                            NavigationBar(
                                modifier = Modifier.navigationBarsPadding(),
                                containerColor = navigationBarColor,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets(0.dp)
                            ) {
                                homeDestinations.forEachIndexed { index, destination ->
                                    NavigationBarItem(
                                        selected = activeTab == index,
                                        onClick = { selectedTab = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (activeTab == index) {
                                                    destination.selectedIcon
                                                } else {
                                                    destination.unselectedIcon
                                                },
                                                contentDescription = stringResource(destination.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(destination.labelRes)) }
                                    )
                                }
                            }
                        }
                    }
                }
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    when (activeTab) {
                        0 -> HomeContent(
                            isLoading = homeUiState.isLoading,
                            isRefreshing = homeUiState.isRefreshing,
                            hasCompletedInitialLoad = homeUiState.hasCompletedInitialBookmarksLoad,
                            errorMessage = homeUiState.errorMessage,
                            bookmarks = displayedBookmarks,
                            isSearchActive = homeUiState.isSearchActive,
                            searchQuery = homeUiState.searchQuery,
                            onRetry = { homeViewModel.loadSavedItems() },
                            onRefresh = { homeViewModel.refreshSavedItems() },
                            onBookmarkClick = { selectedBookmark = it }
                        )

                        1 -> TagsContent(
                            isLoading = homeUiState.isTagsLoading,
                            isRefreshing = homeUiState.isTagsRefreshing,
                            errorMessage = homeUiState.tagsErrorMessage,
                            tags = homeUiState.tags,
                            selectedTag = homeUiState.selectedTag,
                            selectedTagDetails = homeUiState.selectedTagDetails,
                            isTagBookmarksLoading = homeUiState.isTagBookmarksLoading,
                            tagBookmarks = homeUiState.tagBookmarks,
                            tagBookmarksErrorMessage = homeUiState.tagBookmarksErrorMessage,
                            onRefresh = { homeViewModel.refreshTags() },
                            onTagClick = homeViewModel::openTag,
                            onCloseTagDetail = homeViewModel::closeTagDetail,
                            onRefreshTagBookmarks = homeViewModel::refreshTagBookmarks,
                            onBookmarkClick = { selectedBookmark = it }
                        )

                        2 -> ListsContent(
                            isLoading = homeUiState.isListsLoading,
                            isRefreshing = homeUiState.isListsRefreshing,
                            errorMessage = homeUiState.listsErrorMessage,
                            showListIcons = currentSettings.showListIcons,
                            lists = homeUiState.lists,
                            selectedList = homeUiState.selectedList,
                            selectedListDetails = homeUiState.selectedListDetails,
                            isListBookmarksLoading = homeUiState.isListBookmarksLoading,
                            listBookmarks = homeUiState.listBookmarks,
                            listBookmarksErrorMessage = homeUiState.listBookmarksErrorMessage,
                            onRefresh = { homeViewModel.refreshLists() },
                            onOpenFavorites = homeViewModel::openFavoritesList,
                            onListClick = homeViewModel::openList,
                            onCloseListDetail = homeViewModel::closeListDetail,
                            onRefreshListBookmarks = homeViewModel::refreshListBookmarks,
                            onBookmarkClick = { selectedBookmark = it }
                        )
                    }
                }
            }
        }
    }

    selectedBookmark?.let { bookmark ->
        BookmarkDetailBottomSheet(
            bookmark = bookmark,
            onDismiss = { dismissSelectedBookmark() },
            onOpenLink = { url ->
                val uri = url.toUri()
                if (uri.scheme == "http" || uri.scheme == "https") {
                    val intent = Intent(Intent.ACTION_VIEW, uri)
                    context.startActivity(intent)
                }
            },
            onShare = { item ->
                val shareText = item.linkUrl ?: item.title ?: item.id
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    item.title?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
                }
                context.startActivity(Intent.createChooser(shareIntent, null))
            },
            onAddToList = { item ->
                addingBookmark = item
                targetListId = null
                addToListError = null
                homeViewModel.refreshLists()
            },
            onDelete = { item ->
                dismissSelectedBookmark()
                homeViewModel.deleteBookmarkWithUndo(item)

                snackBarScope.launch {
                    val result = snackBarHostState.showSnackbar(
                        message = bookmarkDeletedMessage,
                        actionLabel = undoActionLabel,
                        withDismissAction = true
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        homeViewModel.undoDeleteBookmark(item)
                    }
                }
            },
            onToggleFavourite = { item ->
                homeViewModel.toggleBookmarkFavourite(item) { updated ->
                    updateSelectedBookmark(updated)
                }
            },
            onToggleArchived = { item ->
                homeViewModel.toggleBookmarkArchived(item) { updated ->
                    updateSelectedBookmark(updated)
                }
            }
        )
    }

    addingBookmark?.let { bookmark ->
        val options = when {
            homeUiState.lists.isNotEmpty() -> ListOptions.Ready(homeUiState.lists)
            homeUiState.isListsLoading || homeUiState.isListsRefreshing -> ListOptions.Loading
            homeUiState.listsErrorMessage != null -> ListOptions.Failed(homeUiState.listsErrorMessage!!)
            else -> ListOptions.Ready(emptyList())
        }
        val successMessage = stringResource(R.string.bookmark_added_to_list)
        AlertDialog(
            onDismissRequest = { if (!isAddingToList) addingBookmark = null },
            title = { Text(stringResource(R.string.choose_list)) },
            text = {
                Column {
                    BookmarkListPicker(
                        options = options,
                        selectedListId = targetListId,
                        onSelect = {
                            targetListId = it
                            addToListError = null
                        },
                        onRetry = homeViewModel::refreshLists,
                        enabled = !isAddingToList,
                        optional = false
                    )
                    addToListError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = targetListId != null && options is ListOptions.Ready && options.lists.any { it.id == targetListId && it.canAcceptBookmarks() } && !isAddingToList, onClick = {
                    val listId = targetListId ?: return@TextButton
                    snackBarScope.launch {
                        isAddingToList = true
                        addToListError = null
                        when (val result = homeViewModel.addBookmarkToList(listId, bookmark.id)) {
                            is ApiResult.Success -> {
                                addingBookmark = null
                                Toast.makeText(context, successMessage, Toast.LENGTH_SHORT).show()
                            }
                            is ApiResult.Error -> addToListError = result.message
                            is ApiResult.NetworkError -> addToListError = result.message
                        }
                        isAddingToList = false
                    }
                }) { Text(stringResource(R.string.add)) }
            },
            dismissButton = { TextButton(onClick = { addingBookmark = null }, enabled = !isAddingToList) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeContent(
    isLoading: Boolean,
    isRefreshing: Boolean,
    hasCompletedInitialLoad: Boolean,
    errorMessage: String?,
    bookmarks: List<BookmarkItem>,
    isSearchActive: Boolean,
    searchQuery: String,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onBookmarkClick: (BookmarkItem) -> Unit
) {
    val pullToRefreshState = rememberPullToRefreshState()

    when {
        isLoading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ExpressiveLoadingIndicator()
                }
            }
        }

        errorMessage != null -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.failed_load_bookmarks),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
        }

        bookmarks.isEmpty() && isSearchActive && searchQuery.isNotBlank() -> {
            SearchEmptyState()
        }

        bookmarks.isEmpty() && !hasCompletedInitialLoad -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ExpressiveLoadingIndicator()
                }
            }
        }

        bookmarks.isEmpty() -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.no_bookmarks),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.saved_bookmarks_here),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }

        else -> {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                state = pullToRefreshState,
                indicator = {
                    PullToRefreshExpressiveIndicator(
                        isRefreshing = isRefreshing,
                        state = pullToRefreshState
                    )
                }
            ) {
                val contentModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val threshold = PullToRefreshDefaults.PositionalThreshold.roundToPx()
                        translationY = pullToRefreshState.distanceFraction.coerceIn(0f, 1f) * threshold
                    }

                AnimatedContent(
                    targetState = isSearchActive,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(200)) togetherWith
                                fadeOut(animationSpec = tween(150))
                    },
                    label = "content"
                ) { active ->
                    if (active) {
                        SearchResultsContent(
                            bookmarks = bookmarks,
                            modifier = contentModifier,
                            onBookmarkClick = onBookmarkClick
                        )
                    } else {
                        BookmarkGridContent(
                            bookmarks = bookmarks,
                            modifier = contentModifier,
                            onBookmarkClick = onBookmarkClick
                        )
                    }
                }
            }
        }
    }
}
