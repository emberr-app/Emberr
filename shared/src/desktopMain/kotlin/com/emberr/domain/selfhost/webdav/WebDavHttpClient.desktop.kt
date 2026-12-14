package com.emberr.domain.selfhost.webdav

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

internal actual fun createWebDavHttpClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(configure)
