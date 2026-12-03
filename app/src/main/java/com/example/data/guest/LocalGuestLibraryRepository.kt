package com.example.data.guest

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.EpisodeProgress
import com.example.domain.model.GuestDataSummary
import com.example.domain.model.GuestLibrarySnapshot
import com.example.domain.model.WatchProgress
import com.example.domain.repository.UserLibraryRepository
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.guestLibraryDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "drama_maghreb_guest_library"
)

class LocalGuestLibraryRepository(
  private val dataStore: DataStore<Preferences>,
) : UserLibraryRepository {

  constructor(context: Context) : this(context.applicationContext.guestLibraryDataStore)

  private object Keys {
    val FAVORITE_IDS_JSON = stringPreferencesKey("guest_favorite_ids_json")
    val WATCH_PROGRESS_JSON = stringPreferencesKey("guest_watch_progress_json")
    val EPISODE_PROGRESS_JSON = stringPreferencesKey("guest_episode_progress_json")
    val LAST_UPDATED_MS = longPreferencesKey("guest_last_updated_ms")
    val MERGED_BY_UID_JSON = stringPreferencesKey("guest_handled_by_uid_json")
  }

  override fun observeFavoriteIds(): Flow<Set<String>> =
    dataStore.data.map { prefs -> decodeFavoriteIds(prefs[Keys.FAVORITE_IDS_JSON]) }

  override fun observeWatchProgress(): Flow<List<WatchProgress>> =
    dataStore.data.map { prefs ->
      decodeWatchProgress(prefs[Keys.WATCH_PROGRESS_JSON])
        .sortedByDescending { it.updatedAtEpochMs }
    }

  override fun observeEpisodeProgress(dramaId: String): Flow<List<EpisodeProgress>> =
    dataStore.data.map { prefs ->
      if (dramaId.isBlank()) {
        emptyList()
      } else {
        decodeEpisodeProgress(prefs[Keys.EPISODE_PROGRESS_JSON])
          .filter { it.dramaId == dramaId }
          .sortedBy { it.episodeNumber }
      }
    }

  override fun observeUnlockedEpisodeIds(): Flow<Set<String>> = flowOf(emptySet())

  fun observeGuestDataSummary(): Flow<GuestDataSummary> =
    dataStore.data.map { prefs ->
      val favs = decodeFavoriteIds(prefs[Keys.FAVORITE_IDS_JSON])
      val watch = decodeWatchProgress(prefs[Keys.WATCH_PROGRESS_JSON])
      val ep = decodeEpisodeProgress(prefs[Keys.EPISODE_PROGRESS_JSON])
      GuestDataSummary(
        favoriteCount = favs.size,
        watchHistoryCount = watch.size,
        episodeProgressCount = ep.size,
      )
    }

  fun observeShouldOfferMergeForUser(uid: String): Flow<Boolean> {
    if (uid.isBlank()) return flowOf(false)
    return dataStore.data.map { prefs ->
      shouldOfferMerge(prefs, uid)
    }
  }

  suspend fun getGuestSnapshot(): GuestLibrarySnapshot {
    val prefs = dataStore.data.first()
    return GuestLibrarySnapshot(
      favoriteIds = decodeFavoriteIds(prefs[Keys.FAVORITE_IDS_JSON]),
      watchProgress = decodeWatchProgress(prefs[Keys.WATCH_PROGRESS_JSON]),
      episodeProgress = decodeEpisodeProgress(prefs[Keys.EPISODE_PROGRESS_JSON]),
      lastUpdatedEpochMs = prefs[Keys.LAST_UPDATED_MS] ?: 0L,
    )
  }

  suspend fun markGuestDataHandledForUser(uid: String) {
    if (uid.isBlank()) return
    dataStore.edit { prefs ->
      val snapshotTs = prefs[Keys.LAST_UPDATED_MS] ?: 0L
      val map = decodeUidTimestampMap(prefs[Keys.MERGED_BY_UID_JSON]).toMutableMap()
      map[uid] = maxOf(snapshotTs, System.currentTimeMillis())
      prefs[Keys.MERGED_BY_UID_JSON] = encodeUidTimestampMap(map)
    }
  }

  override suspend fun toggleFavorite(dramaId: String): Result<Unit> {
    return try {
      require(dramaId.isNotBlank() && dramaId.length <= 128) { "Invalid dramaId" }
      val now = System.currentTimeMillis()
      dataStore.edit { prefs ->
        val current = decodeFavoriteIds(prefs[Keys.FAVORITE_IDS_JSON]).toMutableSet()
        if (dramaId in current) {
          current.remove(dramaId)
        } else {
          current.add(dramaId)
        }
        prefs[Keys.FAVORITE_IDS_JSON] = encodeFavoriteIds(current)
        prefs[Keys.LAST_UPDATED_MS] = now
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun recordPreviewProgress(dramaId: String, episodeNumber: Int): Result<Unit> =
    savePlaybackPosition(
      dramaId = dramaId,
      episodeNumber = episodeNumber,
      positionMs = 0L,
      durationMs = 0L,
      completed = false,
    )

  override suspend fun savePlaybackPosition(
    dramaId: String,
    episodeNumber: Int,
    positionMs: Long,
    durationMs: Long,
    completed: Boolean,
  ): Result<Unit> {
    return try {
      require(dramaId.isNotBlank() && dramaId.length <= 128) { "Invalid dramaId" }
      require(episodeNumber in 1..500) { "Invalid episodeNumber" }

      val now = System.currentTimeMillis()
      val safeDuration = durationMs.coerceIn(0L, 86_400_000L)
      val safePosition = positionMs.coerceIn(0L, if (safeDuration > 0L) safeDuration else 86_400_000L)
      val fraction = when {
        completed -> 1.0f
        safeDuration > 0L -> (safePosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
        else -> 0f
      }
      val remainingMs = if (safeDuration > 0L) (safeDuration - safePosition).coerceAtLeast(0L) else 0L
      val remSeconds = (remainingMs / 1000L).toInt()
      val remainingLabel = String.format(Locale.US, "%d:%02d", remSeconds / 60, remSeconds % 60).take(32)
      val epDocId = "${dramaId}_ep_${episodeNumber}"

      dataStore.edit { prefs ->
        val watchList = decodeWatchProgress(prefs[Keys.WATCH_PROGRESS_JSON]).toMutableList()
        watchList.removeAll { it.dramaId == dramaId }
        watchList.add(
          0,
          WatchProgress(
            dramaId = dramaId,
            episodeNumber = episodeNumber,
            progressFraction = fraction,
            remainingLabel = remainingLabel,
            updatedAtEpochMs = now,
            positionMs = safePosition,
            durationMs = safeDuration,
          )
        )
        prefs[Keys.WATCH_PROGRESS_JSON] = encodeWatchProgress(watchList)

        val epList = decodeEpisodeProgress(prefs[Keys.EPISODE_PROGRESS_JSON]).toMutableList()
        val prev = epList.firstOrNull { it.id == epDocId || (it.dramaId == dramaId && it.episodeNumber == episodeNumber) }
        val mergedCompleted = completed || (prev?.completed == true)
        epList.removeAll { it.id == epDocId || (it.dramaId == dramaId && it.episodeNumber == episodeNumber) }
        epList.add(
          EpisodeProgress(
            id = epDocId,
            dramaId = dramaId,
            episodeNumber = episodeNumber,
            progressFraction = if (mergedCompleted) 1.0f else fraction,
            completed = mergedCompleted,
            updatedAtEpochMs = now,
            positionMs = safePosition,
            durationMs = safeDuration,
          )
        )
        prefs[Keys.EPISODE_PROGRESS_JSON] = encodeEpisodeProgress(epList)
        prefs[Keys.LAST_UPDATED_MS] = now
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun mergeGuestData(snapshot: GuestLibrarySnapshot): Result<Unit> {
    return try {
      if (snapshot.isEmpty) return Result.success(Unit)
      val now = System.currentTimeMillis()
      dataStore.edit { prefs ->
        val mergedFavs = decodeFavoriteIds(prefs[Keys.FAVORITE_IDS_JSON]) + snapshot.favoriteIds
        prefs[Keys.FAVORITE_IDS_JSON] = encodeFavoriteIds(mergedFavs)

        val currentWatch = decodeWatchProgress(prefs[Keys.WATCH_PROGRESS_JSON]).associateBy { it.dramaId }.toMutableMap()
        snapshot.watchProgress.forEach { incoming ->
          val existing = currentWatch[incoming.dramaId]
          if (existing == null || incoming.updatedAtEpochMs >= existing.updatedAtEpochMs) {
            currentWatch[incoming.dramaId] = incoming
          }
        }
        prefs[Keys.WATCH_PROGRESS_JSON] = encodeWatchProgress(currentWatch.values.toList())

        val currentEp = decodeEpisodeProgress(prefs[Keys.EPISODE_PROGRESS_JSON])
          .associateBy { "${it.dramaId}_ep_${it.episodeNumber}" }
          .toMutableMap()
        snapshot.episodeProgress.forEach { incoming ->
          val key = "${incoming.dramaId}_ep_${incoming.episodeNumber}"
          val existing = currentEp[key]
          currentEp[key] = mergeEpisodeProgress(existing, incoming)
        }
        prefs[Keys.EPISODE_PROGRESS_JSON] = encodeEpisodeProgress(currentEp.values.toList())
        prefs[Keys.LAST_UPDATED_MS] = maxOf(now, snapshot.lastUpdatedEpochMs)
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun shouldOfferMerge(prefs: Preferences, uid: String): Boolean {
    val favs = decodeFavoriteIds(prefs[Keys.FAVORITE_IDS_JSON])
    val watch = decodeWatchProgress(prefs[Keys.WATCH_PROGRESS_JSON])
    val ep = decodeEpisodeProgress(prefs[Keys.EPISODE_PROGRESS_JSON])
    if (favs.isEmpty() && watch.isEmpty() && ep.isEmpty()) return false
    val lastUpdated = prefs[Keys.LAST_UPDATED_MS] ?: 0L
    val handledMap = decodeUidTimestampMap(prefs[Keys.MERGED_BY_UID_JSON])
    val handledAt = handledMap[uid] ?: 0L
    return lastUpdated == 0L || handledAt < lastUpdated
  }

  companion object {
    fun mergeEpisodeProgress(
      existing: EpisodeProgress?,
      incoming: EpisodeProgress,
    ): EpisodeProgress {
      if (existing == null) return incoming
      val mergedCompleted = existing.completed || incoming.completed
      val preferIncoming = incoming.updatedAtEpochMs > existing.updatedAtEpochMs ||
        (incoming.updatedAtEpochMs == existing.updatedAtEpochMs && incoming.positionMs >= existing.positionMs)
      val chosen = if (preferIncoming) incoming else existing
      return chosen.copy(
        id = chosen.id.ifBlank { "${incoming.dramaId}_ep_${incoming.episodeNumber}" },
        completed = mergedCompleted,
        progressFraction = if (mergedCompleted) 1.0f else maxOf(chosen.progressFraction, 0f),
      )
    }

    private fun decodeFavoriteIds(raw: String?): Set<String> {
      if (raw.isNullOrBlank()) return emptySet()
      return runCatching {
        val arr = JSONArray(raw)
        buildSet {
          for (i in 0 until arr.length()) {
            val value = arr.optString(i).trim()
            if (value.isNotEmpty()) add(value)
          }
        }
      }.getOrDefault(emptySet())
    }

    private fun encodeFavoriteIds(ids: Set<String>): String {
      val arr = JSONArray()
      ids.sorted().forEach { arr.put(it) }
      return arr.toString()
    }

    private fun decodeWatchProgress(raw: String?): List<WatchProgress> {
      if (raw.isNullOrBlank()) return emptyList()
      return runCatching {
        val arr = JSONArray(raw)
        buildList {
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val dramaId = obj.optString("dramaId").trim()
            if (dramaId.isEmpty()) continue
            add(
              WatchProgress(
                dramaId = dramaId,
                episodeNumber = obj.optInt("episodeNumber", 1).coerceAtLeast(1),
                progressFraction = obj.optDouble("progressFraction", 0.0).toFloat().coerceIn(0f, 1f),
                remainingLabel = obj.optString("remainingLabel", "0:00").ifBlank { "0:00" },
                updatedAtEpochMs = obj.optLong("updatedAtEpochMs", 0L).coerceAtLeast(0L),
                positionMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L),
                durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
              )
            )
          }
        }
      }.getOrDefault(emptyList())
    }

    private fun encodeWatchProgress(list: List<WatchProgress>): String {
      val arr = JSONArray()
      list.forEach { item ->
        arr.put(
          JSONObject()
            .put("dramaId", item.dramaId)
            .put("episodeNumber", item.episodeNumber)
            .put("progressFraction", item.progressFraction.toDouble())
            .put("remainingLabel", item.remainingLabel)
            .put("updatedAtEpochMs", item.updatedAtEpochMs)
            .put("positionMs", item.positionMs)
            .put("durationMs", item.durationMs)
        )
      }
      return arr.toString()
    }

    private fun decodeEpisodeProgress(raw: String?): List<EpisodeProgress> {
      if (raw.isNullOrBlank()) return emptyList()
      return runCatching {
        val arr = JSONArray(raw)
        buildList {
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val dramaId = obj.optString("dramaId").trim()
            val epNum = obj.optInt("episodeNumber", 1).coerceAtLeast(1)
            if (dramaId.isEmpty()) continue
            val id = obj.optString("id").ifBlank { "${dramaId}_ep_$epNum" }
            add(
              EpisodeProgress(
                id = id,
                dramaId = dramaId,
                episodeNumber = epNum,
                progressFraction = obj.optDouble("progressFraction", 0.0).toFloat().coerceIn(0f, 1f),
                completed = obj.optBoolean("completed", false),
                updatedAtEpochMs = obj.optLong("updatedAtEpochMs", 0L).coerceAtLeast(0L),
                positionMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L),
                durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
              )
            )
          }
        }
      }.getOrDefault(emptyList())
    }

    private fun encodeEpisodeProgress(list: List<EpisodeProgress>): String {
      val arr = JSONArray()
      list.forEach { item ->
        arr.put(
          JSONObject()
            .put("id", item.id)
            .put("dramaId", item.dramaId)
            .put("episodeNumber", item.episodeNumber)
            .put("progressFraction", item.progressFraction.toDouble())
            .put("completed", item.completed)
            .put("updatedAtEpochMs", item.updatedAtEpochMs)
            .put("positionMs", item.positionMs)
            .put("durationMs", item.durationMs)
        )
      }
      return arr.toString()
    }

    private fun decodeUidTimestampMap(raw: String?): Map<String, Long> {
      if (raw.isNullOrBlank()) return emptyMap()
      return runCatching {
        val obj = JSONObject(raw)
        buildMap {
          obj.keys().forEach { key ->
            put(key, obj.optLong(key, 0L))
          }
        }
      }.getOrDefault(emptyMap())
    }

    private fun encodeUidTimestampMap(map: Map<String, Long>): String {
      val obj = JSONObject()
      map.forEach { (k, v) -> obj.put(k, v) }
      return obj.toString()
    }
  }
}
