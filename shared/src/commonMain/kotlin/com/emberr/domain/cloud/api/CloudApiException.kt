// The errors the app throws when the Emberr Cloud server refuses a request or can't be reached.
package com.emberr.domain.cloud.api

/** The reasons the server sends for refusing a request, and UNKNOWN for a reason the app does not know. */
enum class CloudApiErrorCode {
    BAD_REQUEST,
    REQUEST_TOO_LARGE,
    TOO_MANY_REQUESTS,
    INTERNAL_ERROR,
    INVALID_PASSWORD,
    INCORRECT_CODE,
    EXPIRED_CODE,
    INVALID_TOKEN,
    UPGRADE_REQUIRED,
    NOT_FOUND,
    EMAIL_ALREADY_USED,
    INVITE_ONLY,
    CONFLICT,
    NO_ACTIVE_SUBSCRIPTION,
    STORAGE_LIMIT_EXCEEDED,
    UNKNOWN
}

/** Thrown when the server answers a request with an error. */
class CloudApiException(val code: CloudApiErrorCode, val httpStatus: Int) :
    Exception("Emberr Cloud refused the request: $code (HTTP $httpStatus)")

/** Thrown when no answer came back from the server. */
class CloudServerUnreachableException :
    Exception("Could not reach the Emberr Cloud server")
