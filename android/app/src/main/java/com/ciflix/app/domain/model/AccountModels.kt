package com.ciflix.app.domain.model

data class CifliXAccountProfile(
    val uid: String,
    val displayName: String,
    val email: String?,
    val phone: String?,
    val photoUrl: String?,
    val createdAtEpochMs: Long
)

data class CifliXViewingStats(
    val membershipDays: Long = 0,
    val totalWatchTimeMs: Long = 0,
    val completedMovies: Int = 0,
    val completedEpisodes: Int = 0,
    val mostWatchedTitles: List<String> = emptyList()
)
