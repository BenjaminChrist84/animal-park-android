package io.github.benjaminchrist84.animalpark

import android.app.Application
import io.github.benjaminchrist84.animalpark.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class AnimalParkApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.ERROR)
            androidContext(this@AnimalParkApplication)
            modules(appModule)
        }
    }
}
