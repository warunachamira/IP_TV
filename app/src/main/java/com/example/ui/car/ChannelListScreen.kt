package com.example.ui.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.model.ParkedOnlyOnClickListener
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChannelListScreen(carContext: CarContext) : Screen(carContext) {
    private var channels: List<com.example.data.Channel> = emptyList()
    private var isLoading = true

    init {
        CoroutineScope(Dispatchers.IO).launch {
            val db = androidx.room.Room.databaseBuilder(
                carContext,
                AppDatabase::class.java, "iptv_db"
            ).build()
            val list = db.channelDao().getAllChannelsList()
            withContext(Dispatchers.Main) {
                channels = list
                isLoading = false
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()
        if (channels.isEmpty()) {
            listBuilder.setNoItemsMessage("No channels found. Add them on your phone.")
        } else {
            channels.forEach { channel ->
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle(channel.name)
                        .setOnClickListener {
                            screenManager.push(VideoPlayerScreen(carContext, channel.streamUrl, channel.name))
                        }
                        .build()
                )
            }
        }
        
        return ListTemplate.Builder()
            .setTitle("IPTV Channels")
            .setSingleList(listBuilder.build())
            .setLoading(isLoading)
            .build()
    }
}
