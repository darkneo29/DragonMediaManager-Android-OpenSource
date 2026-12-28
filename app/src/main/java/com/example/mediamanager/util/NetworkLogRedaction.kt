package com.example.mediamanager.util

private val credentialQuery = Regex("([?&](?:apikey|api_key|token)=)[^&\\s]*", RegexOption.IGNORE_CASE)

// OkHttp 4 BASIC logs include query strings, including SABnzbd's API key.
internal fun redactApiCredentials(message: String): String =
    credentialQuery.replace(message) { "${it.groupValues[1]}[REDACTED]" }
