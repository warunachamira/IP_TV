package com.example.ui.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session

class IptvCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        return ChannelListScreen(carContext)
    }
}
