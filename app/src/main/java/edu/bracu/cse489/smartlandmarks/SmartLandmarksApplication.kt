package edu.bracu.cse489.smartlandmarks

import android.app.Application
import androidx.room.Room
import edu.bracu.cse489.smartlandmarks.data.AppDatabase
import edu.bracu.cse489.smartlandmarks.data.LandmarksRepository
import edu.bracu.cse489.smartlandmarks.data.SettingsRepository
import edu.bracu.cse489.smartlandmarks.location.LocationProvider
import edu.bracu.cse489.smartlandmarks.shared.SmartLandmarksApi
import org.osmdroid.config.Configuration

class SmartLandmarksApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()

        Configuration.getInstance().userAgentValue = packageName

        val database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "smart_landmarks.db",
        ).build()

        val api = SmartLandmarksApi(studentKey = BuildConfig.STUDENT_KEY)
        val repository = LandmarksRepository(
            context = applicationContext,
            database = database,
            api = api,
        )

        container = AppContainer(
            repository = repository,
            settingsRepository = SettingsRepository(applicationContext),
            locationProvider = LocationProvider(applicationContext),
        )
    }
}

data class AppContainer(
    val repository: LandmarksRepository,
    val settingsRepository: SettingsRepository,
    val locationProvider: LocationProvider,
)
