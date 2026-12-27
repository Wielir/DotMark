package ru.dotmark.app

import android.app.Application
import okhttp3.OkHttpClient
import ru.dotmark.app.data.DiaryRepository
import ru.dotmark.app.data.api.RegionalApiClient
import ru.dotmark.app.data.auth.AuthInterceptor
import ru.dotmark.app.data.auth.IrTechAuthApi
import ru.dotmark.app.data.auth.TokenStorage
import ru.dotmark.app.data.local.AppSettingsStore
import ru.dotmark.app.data.local.DotMarkDatabase
import ru.dotmark.app.worker.GradeCheckWorker
import java.util.concurrent.TimeUnit

class DotMarkApp : Application() {
    lateinit var tokenStorage: TokenStorage
        private set
    lateinit var settingsStore: AppSettingsStore
        private set
    lateinit var database: DotMarkDatabase
        private set
    lateinit var authApi: IrTechAuthApi
        private set
    lateinit var regionalApi: RegionalApiClient
        private set
    lateinit var repository: DiaryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        tokenStorage = TokenStorage(this)
        settingsStore = AppSettingsStore(this)
        database = DotMarkDatabase.getInstance(this)

        val plainHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        authApi = IrTechAuthApi(httpClient = plainHttp)

        val authedHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(tokenStorage, authApi))
            .build()

        regionalApi = RegionalApiClient(httpClient = authedHttp, tokenStorage = tokenStorage)
        repository = DiaryRepository(
            api = regionalApi,
            tokenStorage = tokenStorage,
            cacheDao = database.cacheDao(),
            textbookDao = database.textbookDao(),
            seenEventDao = database.seenEventDao()
        )
        GradeCheckWorker.ensureChannels(this)
    }
}
