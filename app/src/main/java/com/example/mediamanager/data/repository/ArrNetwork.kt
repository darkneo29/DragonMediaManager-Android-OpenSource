package com.example.mediamanager.data.repository

import java.io.InterruptedIOException
import java.net.SocketException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

internal fun isLanHost(host: String): Boolean {
    val name = host.trim('[', ']').trimEnd('.').lowercase()
    if (name == "localhost" || name == "::1" ||
        listOf(".local", ".lan", ".home.arpa").any(name::endsWith)) return true
    if (':' in name) {
        val prefix = name.substringBefore(':').toIntOrNull(16) ?: return false
        return prefix and 0xffc0 == 0xfe80 || prefix and 0xfe00 == 0xfc00
    }
    val octets = name.split('.')
    if (octets.size != 4 || octets.any { it.toIntOrNull() !in 0..255 }) return false
    val second = octets[1].toInt()
    return when (octets.first().toInt()) {
        10, 127 -> true
        169 -> second == 254
        172 -> second in 16..31
        192 -> second == 168
        else -> false
    }
}

// A single budget covers retries and DNS. Keep longer-running mutations on the original client.
internal fun OkHttpClient.forArr(baseUrl: String): okhttp3.Call.Factory {
    if (!isLanHost(baseUrl.toHttpUrl().host)) return this
    val reads = newBuilder().callTimeout(8, TimeUnit.SECONDS).build()
    return okhttp3.Call.Factory { request ->
        if (request.method == "GET") reads.newCall(request) else newCall(request)
    }
}

internal fun Exception.isConnectivityFailure() =
    this is UnknownHostException || this is SocketException || this is InterruptedIOException
