package io.github.caixiaotong.di

import androidx.compose.runtime.Composable
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.core.okio.OkioStorage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.caixiaotong.analytics.AnalyticsBackend
import io.github.caixiaotong.analytics.AppAnalytics
import io.github.caixiaotong.analytics.NoOpAnalyticsBackend
import io.github.caixiaotong.data.AccountRepository
import io.github.caixiaotong.data.AppPreferences
import io.github.caixiaotong.data.AppPreferencesRepository
import io.github.caixiaotong.data.AppPreferencesSerializer
import io.github.caixiaotong.platform.LocalAppKoin
import io.github.caixiaotong.platform.PlatformContext
import io.github.caixiaotong.platform.cleanupRetiredStorage
import io.github.caixiaotong.platform.createAppDirectories
import io.github.caixiaotong.platform.platformClientIp
import io.github.caixiaotong.ui.UsageConsent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import org.koin.core.Koin
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import kotlin.reflect.KClass

internal fun createPreferencesStore(context: PlatformContext, scope: CoroutineScope): DataStore<AppPreferences> {
    val dirs = createAppDirectories(context)
    return DataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { AppPreferences() },
        storage = OkioStorage(
            fileSystem = dirs.fileSystem,
            serializer = AppPreferencesSerializer,
            producePath = { dirs.filesDir.resolve("datastore").resolve("app-preferences.json") },
        ),
        scope = scope,
    )
}

fun createAppKoin(
    context: PlatformContext,
    analyticsBackend: AnalyticsBackend = NoOpAnalyticsBackend,
    alipayInstalled: () -> Boolean = { false },
    clientIp: () -> String = ::platformClientIp,
    preferences: AppPreferencesRepository? = null,
    repository: AccountRepository? = null,
): Koin = koinApplication {
    modules(
        platformModule(context, analyticsBackend),
        storageModule(preferences),
        networkModule(),
        businessModule(repository, alipayInstalled, clientIp),
        viewModelModule(),
    )
}.koin

fun Koin.initializeApplicationServices() {
    get<AppAnalytics>().initialize(get<UsageConsent>().accepted)
    get<CoroutineScope>(ApplicationScope).launch(Dispatchers.IO) { cleanupRetiredStorage(get()) }
}

internal class AppViewModelFactory(private val koin: Koin) : ViewModelProvider.Factory {
    override fun <Model : ViewModel> create(modelClass: KClass<Model>, extras: CreationExtras): Model =
        koin.get(modelClass) { parametersOf(extras.createSavedStateHandle()) }
}

@Composable
internal inline fun <reified Model : ViewModel> appViewModel(key: String? = null): Model =
    viewModel(key = key, factory = LocalAppKoin.current.get<ViewModelProvider.Factory>())
