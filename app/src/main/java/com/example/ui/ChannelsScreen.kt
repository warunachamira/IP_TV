package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Channel
import com.example.data.Playlist

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelsScreen(
    viewModel: IptvViewModel,
    onNavigateToPlayer: (String, String) -> Unit,
    onNavigateToPlaylists: () -> Unit,
    title: String,
    isLocalOnly: Boolean
) {
    val channels by viewModel.channels.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isTileView by viewModel.isTileView.collectAsState()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsState()

    var showSortMenu by remember { mutableStateOf(false) }
    var sortAscending by remember { mutableStateOf(true) }

    var groupFilter by remember { mutableStateOf("All") }

    val dynamicGroups = remember(channels, isLocalOnly, playlists, selectedPlaylistId) {
        val baseList = if (isLocalOnly) {
            val localPlaylist = playlists.find { it.isLocal }
            channels.filter { it.playlistId == localPlaylist?.id }
        } else {
            channels.filter { it.playlistId == selectedPlaylistId }
        }
        val groups = baseList.mapNotNull { it.groupName?.takeIf { name -> name.isNotBlank() } }.distinct().sorted()
        listOf("All") + groups
    }

    // Filter logic
    val filteredChannels = remember(channels, isLocalOnly, playlists, sortAscending, groupFilter, selectedPlaylistId) {
        var baseList = channels
        if (isLocalOnly) {
            val localPlaylist = playlists.find { it.isLocal }
            baseList = channels.filter { it.playlistId == localPlaylist?.id }
        } else {
            baseList = channels.filter { it.playlistId == selectedPlaylistId }
        }
        
        if (groupFilter != "All") {
            baseList = baseList.filter { it.groupName == groupFilter }
        }
        
        if (sortAscending) {
            baseList.sortedBy { it.name }
        } else {
            baseList.sortedByDescending { it.name }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                actions = {
                    if (isLocalOnly) {
                        IconButton(onClick = { viewModel.refreshLocalChannels() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Channels")
                        }
                    }
                    IconButton(onClick = { viewModel.setTileView(!isTileView) }) {
                        Icon(
                            imageVector = if (isTileView) Icons.AutoMirrored.Filled.List else Icons.Default.GridView,
                            contentDescription = "Toggle View"
                        )
                    }
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.Default.SortByAlpha, contentDescription = "Sort")
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("A to Z") },
                            onClick = { sortAscending = true; showSortMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Z to A") },
                            onClick = { sortAscending = false; showSortMenu = false }
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val currentUrl by viewModel.currentStreamUrl.collectAsState()
            val currentChannelName by viewModel.currentChannelName.collectAsState()
            
            if (currentUrl != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clickable { onNavigateToPlayer(currentUrl!!, currentChannelName ?: "Unknown") },
                    colors = CardDefaults.cardColors(containerColor = Color.Black)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { ctx ->
                                androidx.media3.ui.PlayerView(ctx).apply {
                                    player = viewModel.getPlayer()
                                    useController = true
                                    setShowNextButton(false)
                                    setShowPreviousButton(false)
                                    setFullscreenButtonClickListener {
                                        onNavigateToPlayer(currentUrl!!, currentChannelName ?: "Unknown")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (currentChannelName != null) {
                            Text(
                                text = currentChannelName!!,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .background(Color.Black.copy(alpha = 0.5f))
                                    .padding(8.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.getPlayer().stop()
                                viewModel.currentStreamUrl.value = null
                                viewModel.currentChannelName.value = null
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .background(Color.Black.copy(alpha = 0.5f), shape = CircleShape)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Player", tint = Color.White)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                placeholder = { Text("Search channels...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape
            )

            if (!isLocalOnly) {
                // Dropdown or list to select playlist
                val availablePlaylists = playlists.filter { !it.isLocal }
                if (availablePlaylists.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No playlists available.")
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onNavigateToPlaylists) {
                                Text("Manage Playlists")
                            }
                        }
                    }
                    return@Column
                }

                ScrollableTabRow(
                    selectedTabIndex = availablePlaylists.indexOfFirst { it.id == selectedPlaylistId }.coerceAtLeast(0),
                    edgePadding = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    availablePlaylists.forEach { playlist ->
                        Tab(
                            selected = selectedPlaylistId == playlist.id,
                            onClick = { 
                                viewModel.selectPlaylist(playlist.id)
                                groupFilter = "All" 
                            },
                            text = { Text(playlist.name) }
                        )
                    }
                }
            } else {
                // Ensure local is selected if local only
                LaunchedEffect(playlists) {
                    val local = playlists.find { it.isLocal }
                    if (local != null) {
                        viewModel.selectPlaylist(local.id)
                    }
                }
            }
            
            if (dynamicGroups.size > 1) {
                ScrollableTabRow(
                    selectedTabIndex = dynamicGroups.indexOf(groupFilter).coerceAtLeast(0),
                    edgePadding = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    dynamicGroups.forEach { group ->
                        Tab(
                            selected = groupFilter == group,
                            onClick = { groupFilter = group },
                            text = { Text(group) }
                        )
                    }
                }
            }

            if (filteredChannels.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No channels found.")
                }
            } else {
                if (isTileView) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 160.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredChannels) { channel ->
                            ChannelTile(channel = channel) {
                                onNavigateToPlayer(channel.streamUrl, channel.name)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredChannels) { channel ->
                            ChannelListItem(channel = channel) {
                                onNavigateToPlayer(channel.streamUrl, channel.name)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChannelTile(channel: Channel, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFocused) 8.dp else 0.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isFocused) 3.dp else 1.dp,
            color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.secondaryContainer, androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!channel.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Inside
                    )
                } else {
                    Text(
                        text = channel.name.take(4).uppercase(),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (channel.groupName.isNullOrBlank()) "Live" else "${channel.groupName} • Live",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ChannelListItem(channel: Channel, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFocused) 8.dp else 0.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isFocused) 3.dp else 1.dp,
            color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!channel.logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Inside
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = channel.name.take(1).uppercase(),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                if (!channel.groupName.isNullOrBlank()) {
                    Text(
                        text = channel.groupName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
