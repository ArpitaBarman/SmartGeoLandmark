package edu.bracu.cse489.smartlandmarks.shared

import io.ktor.client.HttpClient

expect fun createPlatformHttpClient(): HttpClient
