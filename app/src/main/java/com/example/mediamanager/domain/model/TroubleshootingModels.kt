package com.example.mediamanager.domain.model

data class LogRecord(
    val id: Int,
    val time: String,
    val level: String,
    val logger: String,
    val message: String,
    val exception: String?
)

data class ServiceBackup(
    val id: Int,
    val name: String,
    val path: String,
    val type: String,
    val time: String
)
