package com.example.mediamanager.car

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator
import com.example.mediamanager.R
import com.example.mediamanager.data.repository.SabnzbdRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.domain.actions.MediaActionExecutor
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CarAppDependencies @Inject constructor(
    val mediaActionExecutor: MediaActionExecutor,
    val settingsRepository: SettingsRepository,
    val sabnzbdRepository: SabnzbdRepository,
    val unraidRepository: UnraidRepository
)

@AndroidEntryPoint
class MediaManagerCarAppService : CarAppService() {

    @Inject
    lateinit var dependencies: CarAppDependencies

    override fun createHostValidator(): HostValidator {
        val isDebuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return if (isDebuggable) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(this)
                .addAllowedHosts(R.array.car_hosts_allowlist)
                .build()
        }
    }

    override fun onCreateSession(): Session = MediaManagerCarSession(dependencies)
}

private class MediaManagerCarSession(
    private val dependencies: CarAppDependencies
) : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        return CarHomeScreen(carContext, dependencies)
    }
}
