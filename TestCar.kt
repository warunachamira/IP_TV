package com.example

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.Screen
import androidx.car.app.validation.HostValidator
import androidx.car.app.model.Template
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.Row

class TestCarAppService : CarAppService() {
    override fun createHostValidator() = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    override fun onCreateSession() = TestSession()
}

class TestSession : Session() {
    override fun onCreateScreen(intent: android.content.Intent) = TestScreen(carContext)
}

class TestScreen(carContext: androidx.car.app.CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val row = Row.Builder().setTitle("Hello Video").build()
        val pane = Pane.Builder().addRow(row).build()
        return PaneTemplate.Builder(pane).setTitle("Video App").build()
    }
}
