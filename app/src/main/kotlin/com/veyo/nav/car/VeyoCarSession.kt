package com.veyo.nav.car

import android.content.Intent
import androidx.car.app.AppManager
import androidx.car.app.Screen
import androidx.car.app.Session
import com.veyo.nav.VeyoApplication

class VeyoCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        val app = carContext.applicationContext as VeyoApplication
        val controller = app.controller
        val renderer = VeyoCarSurfaceRenderer(carContext, controller)
        lifecycle.addObserver(renderer)
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(renderer)
        return VeyoCarNavigationScreen(carContext, controller)
    }
}
