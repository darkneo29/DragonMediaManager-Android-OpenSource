package com.example.mediamanager.wear.util

sealed class WearResource<T> {
    class Loading<T> : WearResource<T>()
    data class Success<T>(val data: T) : WearResource<T>()
    data class Error<T>(val message: String) : WearResource<T>()
}
