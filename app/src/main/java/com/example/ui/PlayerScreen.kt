package com.example.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.material3.ExperimentalMaterial3Api

import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultAllocator
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NetworkWifi
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.MediaMetadata


@OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)
@Composable
fun PlayerScreen(
    initialStreamUrl: String,
    initialChannelName: String,
    viewModel: IptvViewModel,
    onNavigateUp: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var isRecording by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }

    var showNetworkStats by remember { mutableStateOf(false) }
    val bandwidthEstimate by viewModel.bandwidthEstimate.collectAsState()
    var connectionStatus by remember { mutableStateOf("Connecting") }
    var isReconnecting by remember { mutableStateOf(false) }

    val channels by viewModel.channels.collectAsState()
    var currentChannelName by remember { mutableStateOf(initialChannelName) }

    val exoPlayer = remember { viewModel.getPlayer() }
    val currentUrl by viewModel.currentStreamUrl.collectAsState()

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                super.onMediaItemTransition(mediaItem, reason)
                mediaItem?.mediaMetadata?.title?.let {
                    currentChannelName = it.toString()
                    viewModel.currentChannelName.value = it.toString()
                }
            }
            
            override fun onPlaybackStateChanged(state: Int) {
                when(state) {
                    Player.STATE_READY -> {
                        connectionStatus = "Connected"
                        isReconnecting = false
                    }
                    Player.STATE_BUFFERING -> connectionStatus = "Buffering"
                    Player.STATE_ENDED -> connectionStatus = "Ended"
                    Player.STATE_IDLE -> connectionStatus = "Idle"
                }
            }
            
            override fun onPlayerError(error: PlaybackException) {
                connectionStatus = "Error: ${error.errorCodeName}"
                isReconnecting = true
                exoPlayer.prepare()
                exoPlayer.play() // Auto Reconnect
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    LaunchedEffect(channels, initialStreamUrl) {
        if (currentUrl != initialStreamUrl) {
            viewModel.currentStreamUrl.value = initialStreamUrl
            viewModel.currentChannelName.value = initialChannelName
            currentChannelName = initialChannelName
            
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                try {
                    if (channels.isNotEmpty()) {
                        val validChannels = channels.filter { it.streamUrl.isNotBlank() }
                        var initialIndex = validChannels.indexOfFirst { it.streamUrl == initialStreamUrl }
                        initialIndex = initialIndex.coerceAtLeast(0)
                        
                        // Take a window of channels to avoid OOM/freezes for massive playlists
                        val windowStart = (initialIndex - 100).coerceAtLeast(0)
                        val windowEnd = (initialIndex + 100).coerceAtMost(validChannels.lastIndex.coerceAtLeast(0))
                        val windowChannels = if (validChannels.isNotEmpty()) validChannels.slice(windowStart..windowEnd) else emptyList()
                        val relativeIndex = initialIndex - windowStart

                        val mediaItems = windowChannels.mapNotNull { ch ->
                            try {
                                MediaItem.Builder()
                                    .setUri(ch.streamUrl)
                                    .setMediaId(ch.streamUrl.hashCode().toString())
                                    .setMediaMetadata(MediaMetadata.Builder().setTitle(ch.name).build())
                                    .build()
                            } catch (e: Exception) { null }
                        }
                        
                        val safeIndex = relativeIndex.coerceIn(0, (mediaItems.size - 1).coerceAtLeast(0))

                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            if (mediaItems.isNotEmpty()) {
                                exoPlayer.setMediaItems(mediaItems, safeIndex, 0L)
                            } else {
                                exoPlayer.setMediaItem(MediaItem.fromUri(initialStreamUrl))
                            }
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        }
                    } else {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            val mediaItem = MediaItem.Builder()
                                .setUri(initialStreamUrl)
                                .setMediaId(initialStreamUrl.hashCode().toString())
                                .setMediaMetadata(MediaMetadata.Builder().setTitle(initialChannelName).build())
                                .build()
                            exoPlayer.setMediaItem(mediaItem)
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current

    DisposableEffect(Unit) {
        val listener = object : android.view.OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == android.view.OrientationEventListener.ORIENTATION_UNKNOWN) return
                
                val isAutoRotateOn = android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.ACCELEROMETER_ROTATION, 0) == 1
                if (!isAutoRotateOn) return
                
                val isLandscape = (orientation > 250 && orientation < 290) || (orientation > 70 && orientation < 110)
                val isPortrait = (orientation > 340 || orientation < 20) || (orientation > 160 && orientation < 200)

                if (isLandscape && !isFullscreen) {
                     isFullscreen = true
                } else if (isPortrait && isFullscreen) {
                     isFullscreen = false
                }
            }
        }
        listener.enable()
        onDispose {
            listener.disable()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(isFullscreen) {
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        
        if (isFullscreen) {
            insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            kotlinx.coroutines.delay(1000)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Scaffold(
        topBar = {
            if (!isFullscreen) {
                TopAppBar(
                    title = { Text(currentChannelName) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateUp) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showNetworkStats = !showNetworkStats }) {
                            Icon(Icons.Default.NetworkWifi, contentDescription = "Network Stats")
                        }
                        IconButton(onClick = {
                            isRecording = !isRecording
                            val msg = if (isRecording) "Recording started (Mock)" else "Recording stopped (Mock)"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(
                                imageVector = Icons.Default.FiberManualRecord,
                                contentDescription = "Record",
                                tint = if (isRecording) Color.Red else LocalContentColor.current
                            )
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        setShowNextButton(true)
                        setShowPreviousButton(true)
                        setFullscreenButtonClickListener { isFullScreen ->
                            isFullscreen = isFullScreen
                        }
                        isFocusable = true
                        isFocusableInTouchMode = true
                        requestFocus()
                    }
                },
                update = { view ->
                    // Set icon state if available in future updates, currently handled by internal state
                },
                modifier = Modifier.fillMaxSize()
            )
            
            if (showNetworkStats) {
                Surface(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.padding(16.dp).align(Alignment.TopStart)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Network & Performance", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Status: $connectionStatus", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        Text("Bandwidth: ${bandwidthEstimate / 1000} kbps", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        if (isReconnecting) {
                            Text("Auto Reconnecting...", color = Color.Yellow, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (isRecording) {
                Surface(
                    color = Color.Black.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.padding(16.dp).align(Alignment.TopEnd)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(Color.Red, shape = androidx.compose.foundation.shape.CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("REC", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
