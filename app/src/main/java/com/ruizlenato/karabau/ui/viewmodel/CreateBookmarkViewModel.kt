package com.ruizlenato.karabau.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ruizlenato.karabau.data.local.LocalCacheManager
import com.ruizlenato.karabau.data.local.SettingsDataStore
import com.ruizlenato.karabau.data.model.TagItem
import com.ruizlenato.karabau.data.model.SavedListItem
import com.ruizlenato.karabau.data.remote.ApiResult
import com.ruizlenato.karabau.data.remote.KarabauRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface ListOptions {
    data object Loading : ListOptions
    data class Ready(val lists: List<SavedListItem>) : ListOptions
    data class Failed(val message: String) : ListOptions
}

sealed interface BookmarkSaveState {
    data object Idle : BookmarkSaveState
    data object Saving : BookmarkSaveState
    data class Finished(val result: ApiResult<Unit>) : BookmarkSaveState
}

class CreateBookmarkViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsDataStore = SettingsDataStore(application)
    private val repository = KarabauRepository()
    private val cacheManager = LocalCacheManager(application)

    private val _tags = MutableStateFlow<ImmutableList<TagItem>>(persistentListOf())
    val tags: StateFlow<ImmutableList<TagItem>> = _tags.asStateFlow()

    private val _listOptions = MutableStateFlow<ListOptions>(ListOptions.Loading)
    val listOptions: StateFlow<ListOptions> = _listOptions.asStateFlow()

    fun loadLists() {
        viewModelScope.launch {
            _listOptions.value = ListOptions.Loading
            repository.configure(settingsDataStore.settingsFlow.first())
            _listOptions.value = when (val result = repository.getLists()) {
                is ApiResult.Success -> ListOptions.Ready(result.data)
                is ApiResult.Error -> ListOptions.Failed(result.message)
                is ApiResult.NetworkError -> ListOptions.Failed(result.message)
            }
        }
    }

    private var hasLoadedTags = false

    fun loadTags() {
        if (hasLoadedTags && _tags.value.isNotEmpty()) return
        viewModelScope.launch {
            if (_tags.value.isEmpty()) {
                val cached = cacheManager.loadCachedTags()
                if (!cached.isNullOrEmpty()) {
                    _tags.value = cached.toImmutableList()
                }
            }

            val settings = settingsDataStore.settingsFlow.first()
            repository.configure(settings)

            when (
                val result = repository.getTags(
                    limit = 50,
                    sortBy = "usage",
                    page = 0
                )
            ) {
                is ApiResult.Success -> {
                    hasLoadedTags = true
                    _tags.value = result.data.toImmutableList()
                    launch { cacheManager.saveTags(result.data) }
                }

                is ApiResult.Error -> Unit
                is ApiResult.NetworkError -> Unit
            }
        }
    }

    private val _saveState = MutableStateFlow<BookmarkSaveState>(BookmarkSaveState.Idle)
    val saveState: StateFlow<BookmarkSaveState> = _saveState.asStateFlow()

    fun clearSaveResult() { _saveState.value = BookmarkSaveState.Idle }

    fun submitBookmark(
        url: String,
        title: String,
        note: String,
        tags: List<String> = emptyList(),
        listId: String? = null
    ) {
        if (_saveState.value is BookmarkSaveState.Saving) return
        _saveState.value = BookmarkSaveState.Saving
        viewModelScope.launch {
            val settings = settingsDataStore.settingsFlow.first()
            repository.configure(settings)
            val result = repository.createLinkBookmark(
                url = url.trim(),
                title = title.trim().takeIf { it.isNotEmpty() },
                note = note.trim().takeIf { it.isNotEmpty() },
                tags = tags,
                listId = listId
            )
            _saveState.value = BookmarkSaveState.Finished(result)
        }
    }
}
