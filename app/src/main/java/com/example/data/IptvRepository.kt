package com.example.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.net.URL

class IptvRepository(private val context: Context) {
    val db = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java, "iptv_db"
    ).build()

    private val playlistDao = db.playlistDao()
    private val channelDao = db.channelDao()

    val allPlaylists = playlistDao.getAllPlaylists()
    val favoriteChannels = channelDao.getFavoriteChannels()

    fun getChannelsByPlaylist(playlistId: Int) = channelDao.getChannelsByPlaylist(playlistId)

    fun searchChannels(query: String) = channelDao.searchChannels(query)

    fun getChannelsForPlaylistWithSearch(playlistId: Int, query: String): Flow<List<Channel>> {
        return if (query.isBlank()) {
            channelDao.getChannelsByPlaylist(playlistId)
        } else {
            channelDao.searchChannelsInPlaylist(playlistId, query)
        }
    }

    suspend fun addPlaylist(name: String, url: String, isLocal: Boolean = false) {
        withContext(Dispatchers.IO) {
            val playlist = Playlist(name = name, sourceUrl = url, isLocal = isLocal)
            val playlistId = playlistDao.insertPlaylist(playlist).toInt()

            if (!isLocal) {
                try {
                    val channels = parseM3u(url, playlistId)
                    if (channels.isNotEmpty()) {
                        channelDao.insertChannels(channels)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    suspend fun initializeLocalChannels(forceRefresh: Boolean = false) {
        withContext(Dispatchers.IO) {
            val localPlaylist = playlistDao.getLocalPlaylist()
            val dbId = if (localPlaylist == null) {
                val playlist = Playlist(name = "Local Channels", sourceUrl = "https://drive.google.com/uc?export=download&id=1RQELNe_91o_AFrUzImNNdUeo_pWueknr", isLocal = true)
                playlistDao.insertPlaylist(playlist).toInt()
            } else {
                localPlaylist.id
            }

            if (!forceRefresh) {
                val count = channelDao.getChannelCountByPlaylist(dbId)
                if (count > 0) return@withContext
            }
            
            try {
                val driveUrl = "https://drive.google.com/uc?export=download&id=1RQELNe_91o_AFrUzImNNdUeo_pWueknr"
                val channels = parseM3u(driveUrl, dbId)
                channelDao.deleteChannelsByPlaylist(dbId)
                if (channels.isNotEmpty()) {
                    channelDao.insertChannels(channels)
                } else {
                    channelDao.insertChannels(getBundledLocalChannels(dbId))
                }
            } catch (e: Exception) {
                e.printStackTrace()
                channelDao.deleteChannelsByPlaylist(dbId)
                channelDao.insertChannels(getBundledLocalChannels(dbId))
            }
        }
    }

    suspend fun removePlaylist(id: Int) {
        withContext(Dispatchers.IO) {
            channelDao.deleteChannelsByPlaylist(id)
            playlistDao.deletePlaylist(id)
        }
    }

    suspend fun toggleFavorite(channelId: Int, currentFavorite: Boolean) {
        withContext(Dispatchers.IO) {
            channelDao.updateFavorite(channelId, !currentFavorite)
        }
    }

    private suspend fun parseM3u(urlStr: String, playlistId: Int): List<Channel> {
        val channels = mutableListOf<Channel>()
        try {
            val content = if (urlStr.startsWith("content://")) {
                context.contentResolver.openInputStream(android.net.Uri.parse(urlStr))?.bufferedReader()?.use { it.readText() } ?: ""
            } else {
                URL(urlStr).readText()
            }
            val lines = content.lines()
            var currentName = "Unknown"
            var currentLogo: String? = null
            var currentGroup: String? = null

            for (line in lines) {
                val l = line.trim()
                if (l.startsWith("#EXTINF:")) {
                    val commaIndex = l.indexOf(",")
                    if (commaIndex != -1) {
                        currentName = l.substring(commaIndex + 1).trim()
                        
                        val attributesStr = l.substring(8, commaIndex)
                        val logoMatch = Regex("tvg-logo=\"([^\"]+)\"").find(attributesStr)
                        currentLogo = logoMatch?.groupValues?.get(1)
                        
                        val groupMatch = Regex("group-title=\"([^\"]+)\"").find(attributesStr)
                        currentGroup = groupMatch?.groupValues?.get(1)
                    }
                } else if (l.isNotEmpty() && (!l.startsWith("#") || l.startsWith("http"))) {
                    channels.add(
                        Channel(
                            playlistId = playlistId,
                            name = currentName,
                            logoUrl = currentLogo?.takeIf { it.isNotBlank() },
                            streamUrl = l,
                            groupName = currentGroup
                        )
                    )
                    currentName = "Unknown"
                    currentLogo = null
                    currentGroup = null
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return channels
    }

    private fun getBundledLocalChannels(playlistId: Int): List<Channel> {
        return listOf(
            Channel(playlistId = playlistId, name = "NDTV LANKA (1080p)", logoUrl = "https://www.ndtvlanka.lk/wp-content/uploads/2026/01/ndtv-lanka-tv-logo.png.png", streamUrl = "https://g4wlkqqwl23a-hls-live.5centscdn.com/NDTVLANKA/1ff5fa54d14c3ff6c6bd3918bbb7db5d.sdp/playlist.m3u8?checkedby:iptvcat.net", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Hiru TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3446/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/IlJLKjhQejHywYze/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Sirasa TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3448/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/JlKbHLMYvvEFYvlu/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Derana TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3442/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/csdmTtJnkCwvXgod/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Siyatha TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3454/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/yToCCmhmNKkWaXku/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Swarnavahini", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3460/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/OplTHNHgJtgwGPen/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "ITN", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3440/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/fgJBeMeotXpvORaE/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Rupavahini", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3451/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/OpgmxjyZGoUQXJgO/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Suprime TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3532/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/7M3Q8X2K9A4ZD/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Event TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3435/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/YvUfMAiYuYLxcovY/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Music Plus TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3512/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/KM7X3F1A9Q2D8/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Haritha TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3492/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/9A2M1K7Q8X3DF/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Charana TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3432/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/koGURgmHSgCxLVmU/576p.m3u8", groupName = "Sinhala"),
            Channel(playlistId = playlistId, name = "Shakthi TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3522/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/GyGXfqdyLhAdUjFa/576p.m3u8", groupName = "Tamil"),
            Channel(playlistId = playlistId, name = "Vasantham TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3541/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/8F9Q7X1M3K2AD/576p.m3u8", groupName = "Tamil"),
            Channel(playlistId = playlistId, name = "Arirang", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3361/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/2A9KX7M1Q8D3F/576p.m3u8", groupName = "English"),
            Channel(playlistId = playlistId, name = "Shradhdha TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3528/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/7Q9K2D8F3X1MA/576p.m3u8", groupName = "Religious"),
            Channel(playlistId = playlistId, name = "Verbum TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3544/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/1F7M8A2XK9DQ3/576p.m3u8", groupName = "Religious"),
            Channel(playlistId = playlistId, name = "France 24", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3351/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/1M7QX8A9D2K3F-dash/576p_init.mp4", groupName = "English"),
            Channel(playlistId = playlistId, name = "Aljazeera", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3364/source.webp", streamUrl = "https://cdn.livestreaminfo.com/live/7A1M8Q2X9KDF3-dash/360p_init.mp4", groupName = "English"),
            Channel(playlistId = playlistId, name = "Perfect Game TV", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3812/source.webp", streamUrl = "https://6ebc93db.wurl.com/manifest/f36d25e7e52f1ba8d7e56eb859c636563214f541/U3BvcnRzVHJpYmFsLWV1X1BlcmZlY3RHYW1lVFZfSExT/22deaf62-8b29-4079-80b9-f80918a6945a/0.m3u8", groupName = "English"),
            Channel(playlistId = playlistId, name = "Perfect Game TV HD", logoUrl = "https://d126jq6a1mo2v5.cloudfront.net/assets/posters/3812/source.webp", streamUrl = "https://6ebc93db.wurl.com/manifest/f36d25e7e52f1ba8d7e56eb859c636563214f541/U3BvcnRzVHJpYmFsLWV1X1BlcmZlY3RHYW1lVFZfSExT/22deaf62-8b29-4079-80b9-f80918a6945a/6.m3u8", groupName = "English")
        )
    }
}
