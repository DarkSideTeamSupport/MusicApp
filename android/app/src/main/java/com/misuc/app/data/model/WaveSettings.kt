package com.misuc.app.data.model

data class WaveSettings(
    val occupation: String? = null,
    val character: String? = null,
    val mood: String? = null,
    val language: String? = null,
) {
    val active: Boolean
        get() = occupation != null || character != null || mood != null || language != null
}
