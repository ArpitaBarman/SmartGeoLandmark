package edu.bracu.cse489.smartlandmarks.shared

class ApiException(
    val statusCode: Int,
    override val message: String,
) : Exception("HTTP $statusCode: $message")
