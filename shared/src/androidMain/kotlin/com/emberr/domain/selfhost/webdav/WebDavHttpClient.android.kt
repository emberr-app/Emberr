package com.emberr.domain.selfhost.webdav

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.Dispatcher

internal actual fun createWebDavHttpClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(OkHttp) {
        engine {
            config {
                dispatcher(Dispatcher().apply { maxRequestsPerHost = WEBDAV_REQUESTS_ALLOWED_AT_ONCE_PER_SERVER })
            }
        }
        configure()
    }
