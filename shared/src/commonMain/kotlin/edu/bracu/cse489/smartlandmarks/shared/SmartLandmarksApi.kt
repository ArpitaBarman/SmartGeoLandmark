package edu.bracu.cse489.smartlandmarks.shared

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

class SmartLandmarksApi(
    private val studentKey: String,
    private val client: HttpClient = createPlatformHttpClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    suspend fun getLandmarks(): List<LandmarkDto> =
        client.get(API_URL) {
            parameter("action", "get_landmarks")
            parameter("key", studentKey)
        }.decodeOrThrow()

    suspend fun visitLandmark(
        landmarkId: Int,
        userLat: Double,
        userLon: Double,
    ): VisitJobDto =
        client.post(API_URL) {
            parameter("action", "visit_landmark")
            parameter("key", studentKey)
            contentType(ContentType.Application.Json)
            setBody(
                VisitRequest(
                    landmarkId = landmarkId,
                    userLat = userLat,
                    userLon = userLon,
                )
            )
        }.decodeOrThrow()

    suspend fun getJobStatus(jobId: Int): VisitJobDto =
        client.get(API_URL) {
            parameter("action", "get_job_status")
            parameter("key", studentKey)
            parameter("job_id", jobId)
        }.decodeOrThrow()

    suspend fun createLandmark(
        title: String,
        lat: Double,
        lon: Double,
        image: UploadImage?,
    ): CreateLandmarkResponse =
        client.post(API_URL) {
            parameter("action", "create_landmark")
            parameter("key", studentKey)
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append("title", title)
                        append("lat", lat.toString())
                        append("lon", lon.toString())
                        image?.let { upload ->
                            val safeName = upload.fileName.replace('"', '_')
                            append(
                                key = "image",
                                value = upload.bytes,
                                headers = Headers.build {
                                    append(HttpHeaders.ContentType, upload.mimeType)
                                    append(HttpHeaders.ContentDisposition, "filename=\"$safeName\"")
                                },
                            )
                        }
                    }
                )
            )
        }.decodeOrThrow()

    suspend fun deleteLandmark(id: Int): StatusResponse =
        client.post(API_URL) {
            parameter("action", "delete_landmark")
            parameter("key", studentKey)
            setBody(
                FormDataContent(
                    Parameters.build {
                        append("id", id.toString())
                    }
                )
            )
        }.decodeOrThrow()

    suspend fun restoreLandmark(id: Int): StatusResponse =
        client.post(API_URL) {
            parameter("action", "restore_landmark")
            parameter("key", studentKey)
            setBody(
                FormDataContent(
                    Parameters.build {
                        append("id", id.toString())
                    }
                )
            )
        }.decodeOrThrow()

    private suspend inline fun <reified T> HttpResponse.decodeOrThrow(): T {
        if (!status.isSuccess()) {
            val raw = bodyAsText()
            val message = runCatching {
                json.decodeFromString<ErrorResponse>(raw).error
            }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: raw.takeIf { it.isNotBlank() }
                ?: status.description
            throw ApiException(status.value, message)
        }
        return body()
    }

    companion object {
        const val BASE_URL = "https://labs.anontech.info/cse489/exm3"
        const val API_URL = "$BASE_URL/api.php"

        fun resolveImageUrl(path: String?): String? {
            if (path.isNullOrBlank()) return null
            if (path.startsWith("http://") || path.startsWith("https://")) return path
            return "$BASE_URL/${path.trimStart('/')}"
        }
    }
}
