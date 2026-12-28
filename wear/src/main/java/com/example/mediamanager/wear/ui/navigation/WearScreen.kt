package com.example.mediamanager.wear.ui.navigation

import android.net.Uri

sealed class WearScreen(val route: String) {
    data object Home : WearScreen("home")
    data object Search : WearScreen("search/{mediaType}") {
        fun createRoute(mediaType: String) = "search/$mediaType"
    }
    data object Results : WearScreen("results/{mediaType}/{query}") {
        fun createRoute(mediaType: String, query: String) = "results/$mediaType/${Uri.encode(query)}"
    }
    data object Add : WearScreen("add/{mediaType}/{itemIndex}") {
        fun createRoute(mediaType: String, itemIndex: Int) = "add/$mediaType/$itemIndex"
    }
    data object Find : WearScreen("find")
    data object Downloads : WearScreen("downloads")
    data object Summary : WearScreen("summary")
    data object Upcoming : WearScreen("upcoming")
    data object SubtitleStatus : WearScreen("subtitle_status")
    data object NotConfigured : WearScreen("not_configured")
}
