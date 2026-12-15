package io.github.caixiaotong

import io.github.caixiaotong.data.AccountRepository
import io.github.caixiaotong.data.AppPreferencesRepository
import io.github.caixiaotong.di.createAppKoin
import io.github.caixiaotong.platform.PlatformContext

class StartupApplication : YktApplication() {
    var preferences: AppPreferencesRepository? = null
    var repository: AccountRepository? = null
    override fun initializeApplication() = Unit
    override val appKoin by lazy {
        createAppKoin(PlatformContext(this), preferences = preferences, repository = repository)
    }
}
