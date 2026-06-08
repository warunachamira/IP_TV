package com.example.ui

import kotlinx.serialization.Serializable

@Serializable
object ChannelsRoute

@Serializable
object LocalChannelsRoute

@Serializable
object PlaylistsRoute

@Serializable
object AboutRoute

@Serializable
data class PlayerRoute(val streamUrl: String, val channelName: String)
