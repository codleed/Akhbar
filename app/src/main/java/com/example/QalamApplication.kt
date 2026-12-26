package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.core.database.PreferencesRepository
import com.example.core.database.QalamDatabase
import com.example.core.firebase.CloudSyncRepository
import com.example.core.pdfengine.NativePdfEngine
import com.example.feature.epaper.data.EpaperRepository
import com.example.feature.epaper.network.EpaperFetcher
import com.example.feature.epaper.worker.EpaperPrefetchWorker
import com.example.feature.reader.data.ReaderRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Application) {
    val database: QalamDatabase = QalamDatabase.getInstance(context)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(context)
    val epaperFetcher: EpaperFetcher = EpaperFetcher(context)
    val epaperRepository: EpaperRepository = EpaperRepository(
        context = context,
        epaperDao = database.epaperDao(),
        readerDao = database.readerDao(),
        fetcher = epaperFetcher,
    )
    val readerRepository: ReaderRepository = ReaderRepository(database.readerDao())
    val pdfEngine: NativePdfEngine = NativePdfEngine(context)
    val cloudSyncRepository: CloudSyncRepository = CloudSyncRepository(context)
}

class QalamApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            if (container.preferencesRepository.getEpaperParserVersion() <
                com.example.feature.epaper.network.EpaperFetcher.PARSER_VERSION
            ) {
                container.epaperRepository.invalidateLegacyPageSequenceCache()
                container.preferencesRepository.setEpaperParserVersion(
                    com.example.feature.epaper.network.EpaperFetcher.PARSER_VERSION,
                )
            }
            container.epaperRepository.seedRecentDays(days = 7)
            if (container.preferencesRepository.isAutoPrefetchEnabledOnce()) {
                EpaperPrefetchWorker.scheduleMorningPrefetch(this@QalamApplication)
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            container.pdfEngine.trimMemory()
        }
    }
}
