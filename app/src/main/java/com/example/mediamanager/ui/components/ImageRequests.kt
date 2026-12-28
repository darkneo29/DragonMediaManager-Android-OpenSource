package com.example.mediamanager.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import coil.size.Precision

@Composable
fun rememberPosterImageRequest(
    url: String?,
    widthPx: Int,
    heightPx: Int
): ImageRequest? {
    val context = LocalContext.current
    return remember(url, widthPx, heightPx) {
        if (url.isNullOrBlank()) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .size(widthPx, heightPx)
                .precision(Precision.INEXACT)
                .build()
        }
    }
}
