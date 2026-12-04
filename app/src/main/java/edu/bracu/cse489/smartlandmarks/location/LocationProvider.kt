package edu.bracu.cse489.smartlandmarks.location

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

class LocationProvider(context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): LocationPoint = suspendCancellableCoroutine { continuation ->
        val tokenSource = CancellationTokenSource()
        continuation.invokeOnCancellation { tokenSource.cancel() }

        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
            .addOnSuccessListener { location ->
                if (!continuation.isActive) return@addOnSuccessListener
                if (location != null) {
                    continuation.resume(LocationPoint(location.latitude, location.longitude))
                } else {
                    client.lastLocation
                        .addOnSuccessListener { last ->
                            if (!continuation.isActive) return@addOnSuccessListener
                            if (last != null) {
                                continuation.resume(LocationPoint(last.latitude, last.longitude))
                            } else {
                                continuation.resumeWithException(
                                    IllegalStateException("Location is unavailable. Turn on Location/GPS and try again.")
                                )
                            }
                        }
                        .addOnFailureListener { error ->
                            if (continuation.isActive) continuation.resumeWithException(error)
                        }
                }
            }
            .addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
    }
}

data class LocationPoint(
    val lat: Double,
    val lon: Double,
)
