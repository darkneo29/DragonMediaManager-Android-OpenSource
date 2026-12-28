package com.example.mediamanager.domain.model

data class QualityProfile(
    val id: Int,
    val name: String
)

data class RootFolder(
    val id: Int,
    val path: String,
    val freeSpace: Long
)

data class MediaTag(
    val id: Int,
    val label: String
)
