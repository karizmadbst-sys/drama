package com.example.domain.model

/**
 * Snapshot of locally persisted guest data (favorites, per-drama resume history, and per-episode progress).
 */
data class GuestLibrarySnapshot(
  val favoriteIds: Set<String> = emptySet(),
  val watchProgress: List<WatchProgress> = emptyList(),
  val episodeProgress: List<EpisodeProgress> = emptyList(),
  val lastUpdatedEpochMs: Long = 0L,
) {
  val isEmpty: Boolean
    get() = favoriteIds.isEmpty() && watchProgress.isEmpty() && episodeProgress.isEmpty()
}

data class GuestDataSummary(
  val favoriteCount: Int = 0,
  val watchHistoryCount: Int = 0,
  val episodeProgressCount: Int = 0,
) {
  val hasAnyData: Boolean
    get() = favoriteCount > 0 || watchHistoryCount > 0 || episodeProgressCount > 0

  val totalSavedEntries: Int
    get() = favoriteCount + maxOf(watchHistoryCount, episodeProgressCount)
}
