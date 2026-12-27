package com.ruizlenato.karabau.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ruizlenato.karabau.data.remote.ApiResult
import com.ruizlenato.karabau.data.model.canAcceptBookmarks
import com.ruizlenato.karabau.ui.viewmodel.CreateBookmarkViewModel
import com.ruizlenato.karabau.ui.viewmodel.ListOptions
import com.ruizlenato.karabau.ui.viewmodel.BookmarkSaveState
import java.net.URI

private const val SHARED_ELEMENT_KEY = "create_bookmark_container"
private const val COLLAPSED_TAG_LIMIT = 8

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CreateBookmarkScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    initialUrl: String = "",
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope
) {
    var url by rememberSaveable(initialUrl) { mutableStateOf(initialUrl) }
    var title by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var urlTouched by rememberSaveable { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var newTagInput by rememberSaveable { mutableStateOf("") }
    var isCreateTagDialogOpen by rememberSaveable { mutableStateOf(false) }

    val createBookmarkViewModel: CreateBookmarkViewModel = viewModel()
    val saveState by createBookmarkViewModel.saveState.collectAsStateWithLifecycle()
    val isSaving = saveState is BookmarkSaveState.Saving
    val tags by createBookmarkViewModel.tags.collectAsStateWithLifecycle()
    val listOptions by createBookmarkViewModel.listOptions.collectAsStateWithLifecycle()
    var selectedListId by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var selectedTags by rememberSaveable { mutableStateOf(setOf<String>()) }
    var tagsExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        createBookmarkViewModel.loadTags()
        createBookmarkViewModel.loadLists()
    }

    BackHandler(enabled = isSaving) { }

    LaunchedEffect(saveState) {
        val result = (saveState as? BookmarkSaveState.Finished)?.result ?: return@LaunchedEffect
        createBookmarkViewModel.clearSaveResult()
        when (result) {
            is ApiResult.Success -> onSaved()
            is ApiResult.Error -> if (result.code == "BOOKMARK_SAVED_LIST_FAILED") {
                Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                onSaved()
            } else saveError = result.message
            is ApiResult.NetworkError -> saveError = result.message
        }
    }

    val urlError = when {
        !urlTouched -> null
        url.isBlank() -> "URL is required"
        !isValidHttpUrl(url) -> "Enter a valid http(s) URL"
        else -> null
    }

    fun addNewTagFromInput() {
        val candidate = newTagInput.trim()
        if (candidate.isBlank()) return

        val alreadyInKnownTags = tags.any { it.name.equals(candidate, ignoreCase = true) }
        val alreadySelected = selectedTags.any { it.equals(candidate, ignoreCase = true) }
        if (!alreadySelected) {
            val normalizedTag = tags.firstOrNull { it.name.equals(candidate, ignoreCase = true) }?.name
                ?: candidate
            selectedTags = selectedTags + normalizedTag
        }

        if (!alreadyInKnownTags) {
            createBookmarkViewModel.loadTags()
        }
        newTagInput = ""
    }

    with(sharedTransitionScope) {
        val transition = animatedContentScope.transition

        val cornerRadius by transition.animateDp(
            transitionSpec = {
                if (targetState == EnterExitState.PostExit) {
                    tween(durationMillis = 400, easing = EaseInCubic)
                } else {
                    tween(durationMillis = 600, easing = EaseOutCubic)
                }
            },
            label = "containerCornerRadius"
        ) { state ->
            when (state) {
                EnterExitState.Visible -> 0.dp
                EnterExitState.PreEnter -> 16.dp
                EnterExitState.PostExit -> 16.dp
            }
        }

        val containerColor by transition.animateColor(
            transitionSpec = {
                if (targetState == EnterExitState.PostExit) {
                    tween(durationMillis = 400, easing = EaseInCubic)
                } else {
                    tween(durationMillis = 600, easing = FastOutSlowInEasing)
                }
            },
            label = "containerColor"
        ) { state ->
            when (state) {
                EnterExitState.Visible -> MaterialTheme.colorScheme.surface
                EnterExitState.PreEnter -> MaterialTheme.colorScheme.primaryContainer
                EnterExitState.PostExit -> MaterialTheme.colorScheme.primaryContainer
            }
        }

        val emphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
        val emphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

        Box(
            modifier = Modifier
                .sharedBounds(
                    sharedContentState = rememberSharedContentState(key = SHARED_ELEMENT_KEY),
                    animatedVisibilityScope = animatedContentScope,
                    boundsTransform = BoundsTransform { _, _ ->
                        tween(
                            durationMillis = 600,
                            easing = emphasizedDecelerate
                        )
                    },
                    clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(16.dp)),
                    enter = fadeIn(tween(350, delayMillis = 150, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(200, easing = emphasizedAccelerate))
                )
                .fillMaxSize(),
            contentAlignment = Alignment.TopStart
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(cornerRadius),
                color = containerColor
            ) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("New Bookmark") },
                            navigationIcon = {
                                IconButton(onClick = onBack, enabled = !isSaving) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                            },
                            actions = {
                                TextButton(
                                    onClick = {
                                        urlTouched = true
                                        if (urlError != null || isSaving) return@TextButton
                                        saveError = null
                                        createBookmarkViewModel.submitBookmark(
                                            url = url,
                                            title = title,
                                            note = note,
                                            tags = selectedTags.toList(),
                                            listId = selectedListId
                                        )
                                    },
                                    enabled = !isSaving && url.isNotBlank() && (selectedListId == null || (listOptions as? ListOptions.Ready)?.lists?.any { it.id == selectedListId && it.canAcceptBookmarks() } == true)
                                ) {
                                    Text(if (isSaving) "Saving..." else "Save")
                                }
                            },
                            modifier = Modifier.statusBarsPadding()
                        )
                    }
                ) { paddingValues ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .imePadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = {
                                url = it
                                if (!urlTouched) urlTouched = true
                            },
                            label = { Text("URL") },
                            placeholder = { Text("https://example.com") },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next
                            ),
                            singleLine = true,
                            isError = urlError != null,
                            supportingText = {
                                if (urlError != null) Text(urlError)
                            }
                        )

                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Title (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("Note (optional)") },
                            placeholder = { Text("Add context for this bookmark") },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            minLines = 4,
                            maxLines = 8
                        )

                        BookmarkListPicker(
                            options = listOptions,
                            selectedListId = selectedListId,
                            onSelect = { selectedListId = it },
                            onRetry = createBookmarkViewModel::loadLists,
                            enabled = !isSaving
                        )

                        Text(
                            text = "Tags",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        val visibleTags = if (tagsExpanded) {
                            tags
                        } else {
                            tags.filterIndexed { index, tag ->
                                index < COLLAPSED_TAG_LIMIT || selectedTags.contains(tag.name)
                            }
                        }
                        val hiddenTagCount = tags.size - visibleTags.size
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (tagsExpanded) 180f else 0f,
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                            label = "tagsToggleChevron"
                        )

                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = { isCreateTagDialogOpen = true },
                                label = { Text("+ New tag") }
                            )

                            visibleTags.forEach { tag ->
                                val isSelected = selectedTags.contains(tag.name)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedTags = if (isSelected) {
                                            selectedTags - tag.name
                                        } else {
                                            selectedTags + tag.name
                                        }
                                    },
                                    label = { Text(tag.name) }
                                )
                            }

                            if (tags.size > COLLAPSED_TAG_LIMIT && (tagsExpanded || hiddenTagCount > 0)) {
                                AssistChip(
                                    onClick = { tagsExpanded = !tagsExpanded },
                                    label = {
                                        Text(
                                            if (tagsExpanded) {
                                                "Show less"
                                            } else {
                                                "Show $hiddenTagCount more"
                                            }
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowDown,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .rotate(chevronRotation)
                                        )
                                    }
                                )
                            }
                        }

                        saveError?.let { message ->
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        if (isCreateTagDialogOpen) {
            AlertDialog(
                onDismissRequest = { isCreateTagDialogOpen = false },
                title = { Text("Create tag") },
                text = {
                    OutlinedTextField(
                        value = newTagInput,
                        onValueChange = { newTagInput = it },
                        placeholder = { Text("example-tag") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            addNewTagFromInput()
                            isCreateTagDialogOpen = false
                        }
                    ) {
                        Text("Add")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { isCreateTagDialogOpen = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

private fun isValidHttpUrl(value: String): Boolean {
    val normalized = value.trim()
    if (normalized.isBlank()) return false

    return runCatching {
        val uri = URI(normalized)
        val scheme = uri.scheme?.lowercase()
        (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }.getOrDefault(false)
}
