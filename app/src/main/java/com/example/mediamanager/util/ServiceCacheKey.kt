package com.example.mediamanager.util

import java.security.MessageDigest

/** Each request keeps its own namespace, including when another server is selected mid-flight. */
fun serviceCacheKey(baseUrl: String, apiKey: String, resource: String): String {
    val identity = "${baseUrl.trim().trimEnd('/')}\u0000$apiKey"
    val digest = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    return "$digest:$resource"
}
