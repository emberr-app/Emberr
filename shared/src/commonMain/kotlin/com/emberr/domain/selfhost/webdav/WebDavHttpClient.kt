package com.emberr.domain.selfhost.webdav

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

internal const val WEBDAV_REQUESTS_ALLOWED_AT_ONCE_PER_SERVER = 6

internal expect fun createWebDavHttpClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient
