package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Channel
import com.example.data.IptvRepository
import com.example.data.Playlist
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class IptvViewModel(private val repository: IptvRepository) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.initializeLocalChannels()
        }
    }

    val playlists: StateFlow<List<Playlist>> = repository.allPlaylists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedPlaylistId = MutableStateFlow<Int?>(null)
    val selectedPlaylistId = _selectedPlaylistId.asStateFlow()
    
    private val _isTileView = MutableStateFlow(true)
    val isTileView = _isTileView.asStateFlow()

    fun setTileView(isTile: Boolean) {
        _isTileView.value = isTile
    }

    fun selectPlaylist(id: Int?) {
        _selectedPlaylistId.value = id
        _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    val channels: StateFlow<List<Channel>> = combine(
        _selectedPlaylistId,
        _searchQuery
    ) { playlistId, query ->
        Pair(playlistId, query)
    }.flatMapLatest { (playlistId, query) ->
        if (playlistId != null) {
            repository.getChannelsForPlaylistWithSearch(playlistId, query)
        } else {
            if (query.isNotBlank()) {
                repository.searchChannels(query)
            } else {
                flowOf(emptyList()) // Or maybe all channels, but let's just return empty until a playlist is selected
            }
        }
    }.stateIn(
         scope = viewModelScope,
         started = SharingStarted.WhileSubscribed(5000),
         initialValue = emptyList()
    )

    fun addPlaylist(name: String, url: String) {
        viewModelScope.launch {
            repository.addPlaylist(name, url)
        }
    }

    fun removePlaylist(id: Int) {
        viewModelScope.launch {
            repository.removePlaylist(id)
            if (_selectedPlaylistId.value == id) {
                _selectedPlaylistId.value = null
            }
        }
    }

    fun toggleFavorite(channel: Channel) {
        viewModelScope.launch {
            repository.toggleFavorite(channel.id, channel.isFavorite)
        }
    }
}

class IptvViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(IptvViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return IptvViewModel(IptvRepository(context.applicationContext)) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
