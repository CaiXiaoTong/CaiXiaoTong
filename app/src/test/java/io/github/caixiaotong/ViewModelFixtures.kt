package io.github.caixiaotong

import io.github.caixiaotong.platform.PlatformContext
import io.github.caixiaotong.data.appUpdateInstallerFixture
import io.github.caixiaotong.ui.testPreferences
import io.github.caixiaotong.analytics.AnalyticsFixtures
import android.app.Application
import io.github.caixiaotong.analytics.AppAnalytics
import io.github.caixiaotong.data.*
import io.github.caixiaotong.data.life.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

// Unit fixtures construct the same models without the Android component or service locator.
internal fun appUpdateViewModelFixture(
    app: Application, store: UpdateCheckStore,
    checkUpdate: suspend () -> UpdateCheckResult,
    installer: AppUpdateInstaller = appUpdateInstallerFixture(app),
    now: () -> Long = System::currentTimeMillis,
): AppUpdateViewModel =
    AppUpdateViewModel(store = store, checkUpdate = checkUpdate, installer = AndroidUpdateInstallerClient(installer), now = now, analytics = AnalyticsFixtures.from(app))

internal fun avatarViewModelFixture(
    app: Application, store: LocalAvatarStore = LocalAvatarStore(PlatformContext(app)),
    decode: (String) -> ByteArray = AvatarDecoder(PlatformContext(app))::readBytes,
): AvatarViewModel =
    AvatarViewModel(store = store, decode = decode)

internal fun billViewModelFixture(
    app: Application,
    repository: AccountRepository = defaultRepositoryFixture(app),
    now: () -> Long = ReadCachePolicy::now,
    retryDelaysMillis: List<Long> = TransactionRefresh.DefaultDelaysMillis,
    initialEnvironment: ReadEnvironment = ReadEnvironment.standalone(ReadPage.Bill),
): BillViewModel =
    BillViewModel(repository = repository, now = now, retryDelaysMillis = retryDelaysMillis, initialEnvironment = initialEnvironment, analytics = AnalyticsFixtures.from(app))

internal fun cardPasswordViewModelFixture(app: Application, repository: AccountRepository): CardPasswordViewModel =
    CardPasswordViewModel(repository = repository)

internal fun cardServiceViewModelFixture(app: Application, repository: AccountRepository = defaultRepositoryFixture(app)): CardServiceViewModel =
    CardServiceViewModel(repository = repository)

internal fun feeViewModelFixture(
    app: Application,
    repository: AccountRepository,
    checkDelayMillis: Long = 5000,
    checkTimeoutMillis: Long = 15_000,
): FeeViewModel =
    FeeViewModel(repository = repository, checkDelayMillis = checkDelayMillis, checkTimeoutMillis = checkTimeoutMillis, analytics = AnalyticsFixtures.from(app))

internal fun hallViewModelFixture(
    app: Application, repository: AccountRepository,
    retryDelaysMillis: List<Long> = TransactionRefresh.DefaultDelaysMillis,
    initialEnvironment: ReadEnvironment = ReadEnvironment.standalone(ReadPage.Hall),
    preferences: AppPreferencesRepository = testPreferences(app),
): HallViewModel =
    HallViewModel(repository = repository, retryDelaysMillis = retryDelaysMillis, initialEnvironment = initialEnvironment, preferences = preferences)

internal fun hui798ViewModelFixture(
    app: Application, api: Hui798Service, store: Hui798Store,
    io: CoroutineDispatcher = Dispatchers.IO, now: () -> Long = System::currentTimeMillis,
): Hui798ViewModel =
    Hui798ViewModel(api = api, store = store, io = io, now = now, analytics = AnalyticsFixtures.from(app))

internal fun lifeDevicesViewModelFixture(
    app: Application, api: LifeDeviceService, store: LifeDeviceStore,
    io: CoroutineDispatcher = Dispatchers.IO, now: () -> Long = System::currentTimeMillis,
): LifeDevicesViewModel =
    LifeDevicesViewModel(api = api, store = store, io = io, now = now, analytics = AnalyticsFixtures.from(app))

internal fun myViewModelFixture(app: Application, repository: AccountRepository,
    retryDelaysMillis: List<Long> = TransactionRefresh.DefaultDelaysMillis,
    initialEnvironment: ReadEnvironment = ReadEnvironment.standalone(ReadPage.My)): MyViewModel =
    MyViewModel(repository = repository, retryDelaysMillis = retryDelaysMillis, initialEnvironment = initialEnvironment)

internal fun paymentViewModelFixture(app: Application, repository: AccountRepository = defaultRepositoryFixture(app),
    retryDelaysMillis: List<Long> = TransactionRefresh.DefaultDelaysMillis,
    initialEnvironment: ReadEnvironment = ReadEnvironment.standalone(ReadPage.Payment)): PaymentViewModel =
    PaymentViewModel(repository = repository, retryDelaysMillis = retryDelaysMillis, initialEnvironment = initialEnvironment, analytics = AnalyticsFixtures.from(app))

internal fun rechargeViewModelFixture(
    app: Application,
    repository: AccountRepository,
    checkDelayMillis: Long = 5_000,
): RechargeViewModel =
    RechargeViewModel(repository = repository, checkDelayMillis = checkDelayMillis, analytics = AnalyticsFixtures.from(app))
