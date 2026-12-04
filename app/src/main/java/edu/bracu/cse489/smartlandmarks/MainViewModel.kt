package edu.bracu.cse489.smartlandmarks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.bracu.cse489.smartlandmarks.data.LandmarkEntity
import edu.bracu.cse489.smartlandmarks.data.LandmarksRepository
import edu.bracu.cse489.smartlandmarks.data.SettingsRepository
import edu.bracu.cse489.smartlandmarks.data.VisitEntity
import edu.bracu.cse489.smartlandmarks.data.VisitStatus
import edu.bracu.cse489.smartlandmarks.location.LocationPoint
import edu.bracu.cse489.smartlandmarks.location.LocationProvider
import edu.bracu.cse489.smartlandmarks.shared.UploadImage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: LandmarksRepository,
    private val settingsRepository: SettingsRepository,
    private val locationProvider: LocationProvider,
) : ViewModel() {

    val landmarks = repository.landmarks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val visits = repository.visits.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val darkTheme = settingsRepository.darkMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = true,
    )

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    private val _isWorking = MutableStateFlow(false)
    val isWorking = _isWorking.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()

    private val lastVisitStatuses = mutableMapOf<Long, String>()

    init {
        viewModelScope.launch {
            repository.resumePendingVisits()
            refreshLandmarks(silent = false)
        }

        viewModelScope.launch {
            repository.visits.collect { current ->
                announceVisitTransitions(current)
            }
        }
    }

    fun refreshLandmarks(silent: Boolean = false) {
        viewModelScope.launch {
            _isRefreshing.value = true
            runCatching { repository.refreshLandmarks() }
                .onSuccess { count ->
                    if (!silent) _messages.emit("Loaded $count landmarks")
                }
                .onFailure { error ->
                    if (!silent) _messages.emit(error.userMessage("Could not refresh landmarks"))
                }
            _isRefreshing.value = false
        }
    }

    fun visitLandmark(landmark: LandmarkEntity) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                val location = locationProvider.currentLocation()
                repository.queueVisit(
                    landmark = landmark,
                    userLat = location.lat,
                    userLon = location.lon,
                )
                _messages.emit("Visit queued for ${landmark.title}. It will sync in the background.")
            } catch (error: Exception) {
                _messages.emit(error.userMessage("Could not queue visit"))
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun getCurrentLocation(onSuccess: (LocationPoint) -> Unit) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                onSuccess(locationProvider.currentLocation())
            } catch (error: Exception) {
                _messages.emit(error.userMessage("Could not get current location"))
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun createLandmark(
        title: String,
        lat: Double,
        lon: Double,
        image: UploadImage,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                val id = repository.createLandmark(title, lat, lon, image)
                _messages.emit("Landmark created${id?.let { " (ID $it)" } ?: ""}")
                onSuccess()
            } catch (error: Exception) {
                _messages.emit(error.userMessage("Could not create landmark"))
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun deleteLandmark(id: Int) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                repository.deleteLandmark(id)
                _messages.emit("Landmark $id deleted (soft delete)")
            } catch (error: Exception) {
                _messages.emit(error.userMessage("Could not delete landmark"))
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun restoreLandmark(id: Int) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                repository.restoreLandmark(id)
                _messages.emit("Landmark $id restored")
            } catch (error: Exception) {
                _messages.emit(error.userMessage("Could not restore landmark"))
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDarkMode(enabled)
        }
    }

    fun showMessage(message: String) {
        _messages.tryEmit(message)
    }

    private suspend fun announceVisitTransitions(current: List<VisitEntity>) {
        current.forEach { visit ->
            val previous = lastVisitStatuses.put(visit.localId, visit.status)
            if (previous == null || previous == visit.status) return@forEach

            when (visit.status) {
                VisitStatus.DONE -> {
                    val distance = visit.distanceMeters?.let { "%.2f m".format(it) } ?: "distance unavailable"
                    _messages.emit("Visit complete: ${visit.landmarkTitle} — $distance")
                }
                VisitStatus.FAILED -> {
                    _messages.emit("Visit failed: ${visit.landmarkTitle} — ${visit.error ?: "unknown error"}")
                }
            }
        }
    }

    private fun Throwable.userMessage(prefix: String): String {
        val detail = message?.takeIf { it.isNotBlank() }
        return if (detail == null) prefix else "$prefix: $detail"
    }

    class Factory(private val app: SmartLandmarksApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (!modelClass.isAssignableFrom(MainViewModel::class.java)) {
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
            return MainViewModel(
                repository = app.container.repository,
                settingsRepository = app.container.settingsRepository,
                locationProvider = app.container.locationProvider,
            ) as T
        }
    }
}
