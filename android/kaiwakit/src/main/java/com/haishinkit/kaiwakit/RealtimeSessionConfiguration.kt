package com.haishinkit.kaiwakit

/**
 * Obtain a fresh, short-lived client secret from your authenticated backend per call.
 * The session uses the model selected by the backend. For local development, a manually
 * entered API key can be exchanged for a client secret via [RealtimeClientSecrets].
 */
class RealtimeSessionConfiguration(
    val clientSecretProvider: suspend () -> String,
    val iceServers: List<String> = emptyList(),
    val connectionTimeoutMillis: Long = 30_000,
) {
    init {
        require(connectionTimeoutMillis > 0)
    }
}
