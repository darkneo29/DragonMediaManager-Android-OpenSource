package com.example.mediamanager.data.repository

import com.example.mediamanager.domain.model.HistoryItem
import com.example.mediamanager.domain.model.QueueStatus
import com.example.mediamanager.domain.model.SabWarning
import com.example.mediamanager.util.Resource

interface SabnzbdRepository {
    suspend fun testConnection(baseUrl: String, apiKey: String): Resource<Boolean>
    suspend fun getQueue(): Resource<QueueStatus>
    suspend fun getHistory(limit: Int = 50): Resource<List<HistoryItem>>
    suspend fun pauseQueue(): Resource<Boolean>
    suspend fun resumeQueue(): Resource<Boolean>
    suspend fun pauseDownload(nzoId: String): Resource<Boolean>
    suspend fun resumeDownload(nzoId: String): Resource<Boolean>
    suspend fun deleteDownload(nzoId: String, deleteFiles: Boolean): Resource<Boolean>

    // Downloads screen additions
    /** Limits speed to [percent] (0–100) of SABnzbd's configured maximum line speed. */
    suspend fun setSpeedLimit(percent: Int): Resource<Boolean>
    suspend fun deleteHistoryItem(nzoId: String): Resource<Boolean>
    suspend fun clearHistory(): Resource<Boolean>
    suspend fun getWarnings(): Resource<List<SabWarning>>
    suspend fun clearWarnings(): Resource<Boolean>
}
