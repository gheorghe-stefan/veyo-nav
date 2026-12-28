package com.veyo.nav.car

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * Android Auto projected navigation entry point.
 * Declares `androidx.car.app.category.NAVIGATION` in AndroidManifest.xml and reuses the
 * shared [com.veyo.nav.state.NavigationController] owned by [com.veyo.nav.VeyoApplication].
 */
class VeyoCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = VeyoCarSession()
}
