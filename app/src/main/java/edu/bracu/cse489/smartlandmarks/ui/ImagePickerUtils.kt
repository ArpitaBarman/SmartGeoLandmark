package edu.bracu.cse489.smartlandmarks.ui

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import edu.bracu.cse489.smartlandmarks.shared.UploadImage

private const val MAX_IMAGE_BYTES = 2 * 1024 * 1024
private val allowedMimeTypes = setOf("image/jpeg", "image/png", "image/webp")

fun readUploadImage(contentResolver: ContentResolver, uri: Uri): UploadImage {
    val mime = contentResolver.getType(uri) ?: "application/octet-stream"
    require(mime in allowedMimeTypes) {
        "Image must be JPEG, PNG, or WebP (selected type: $mime)"
    }

    var fileName = "landmark_image"
    var declaredSize: Long? = null
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) declaredSize = cursor.getLong(sizeIndex)
            }
        }

    require(declaredSize == null || declaredSize!! <= MAX_IMAGE_BYTES) {
        "Image is larger than the API limit of 2 MB"
    }

    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: error("Could not read selected image")

    require(bytes.size <= MAX_IMAGE_BYTES) {
        "Image is larger than the API limit of 2 MB"
    }

    return UploadImage(
        bytes = bytes,
        fileName = fileName,
        mimeType = mime,
    )
}
