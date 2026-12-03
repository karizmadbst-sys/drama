package com.example.data.demo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.i18n.AppLanguage
import com.example.domain.model.AuthState
import com.example.domain.model.BackendReadinessItem
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.domain.model.DramaOriginFormat
import com.example.domain.model.IntegrationStage
import com.example.domain.model.RecentEpisodeItem
import com.example.domain.model.UserPreferences
import com.example.domain.model.WatchProgress
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

private val Context.dramaMaghrebDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "drama_maghreb_prefs"
)

class DemoDramaRepository : DramaRepository {
  private val allDramasFlow = MutableStateFlow<List<Drama>>(emptyList())

  override fun observeAllDramas(): Flow<List<Drama>> = allDramasFlow.asStateFlow()

  override fun observeDramaById(dramaId: String): Flow<Drama?> =
    allDramasFlow.map { list -> list.firstOrNull { it.id == dramaId } }

  override fun observeFeaturedDramas(): Flow<List<Drama>> =
    allDramasFlow.map { list -> list.filter { it.isFeatured } }

  override fun observeTrendingDramas(): Flow<List<Drama>> =
    allDramasFlow.map { list ->
      list.filter { it.isTrending }.sortedBy { it.trendingRank ?: Int.MAX_VALUE }
    }

  override fun observeMoroccanExclusives(): Flow<List<Drama>> =
    allDramasFlow.map { list ->
      list.filter { it.originFormat == DramaOriginFormat.MOROCCAN_EXCLUSIVE }
    }

  override fun observeInternationalDarijaDramas(): Flow<List<Drama>> =
    allDramasFlow.map { list ->
      list.filter {
        it.originFormat == DramaOriginFormat.INTERNATIONAL_DUBBED_DARIJA ||
          it.originFormat == DramaOriginFormat.INTERNATIONAL_SUBTITLED_DARIJA
      }
    }

  override fun observeMostPopularDramas(): Flow<List<Drama>> =
    allDramasFlow.map { list -> list.filter { it.isPopular } }

  override fun observeRecentEpisodes(): Flow<List<RecentEpisodeItem>> =
    allDramasFlow.map { list ->
      list.flatMap { drama ->
        drama.episodes
          .filter { it.isNew }
          .map { ep -> RecentEpisodeItem(drama = drama, episode = ep) }
      }
    }

  override fun observeDramasByCategory(category: DramaCategory): Flow<List<Drama>> =
    allDramasFlow.map { list -> list.filter { it.category == category } }
}

class DemoUserLibraryRepository : UserLibraryRepository {
  private val favoriteIds = MutableStateFlow<Set<String>>(emptySet())
  private val watchProgress = MutableStateFlow<List<WatchProgress>>(emptyList())

  override fun observeFavoriteIds(): Flow<Set<String>> = favoriteIds.asStateFlow()

  override fun observeWatchProgress(): Flow<List<WatchProgress>> =
    watchProgress.map { list -> list.sortedByDescending { it.updatedAtEpochMs } }

  override suspend fun toggleFavorite(dramaId: String): Result<Unit> {
    favoriteIds.update { current ->
      if (dramaId in current) current - dramaId else current + dramaId
    }
    return Result.success(Unit)
  }

  override suspend fun recordPreviewProgress(dramaId: String, episodeNumber: Int): Result<Unit> {
    val now = System.currentTimeMillis()
    watchProgress.update { current ->
      val updatedItem = WatchProgress(
        dramaId = dramaId,
        episodeNumber = episodeNumber,
        progressFraction = 0.25f,
        remainingLabel = "1:30",
        updatedAtEpochMs = now,
      )
      listOf(updatedItem) + current.filterNot { it.dramaId == dramaId }
    }
    return Result.success(Unit)
  }
}

class DataStoreUserPreferencesRepository(
  private val context: Context,
) : UserPreferencesRepository {

  private object Keys {
    val LANGUAGE_CODE = stringPreferencesKey("language_code")
    val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
    val DEFAULT_DARIJA_SUBTITLES = booleanPreferencesKey("default_darija_subtitles")
  }

  override fun observePreferences(): Flow<UserPreferences> =
    context.dramaMaghrebDataStore.data.map { prefs ->
      UserPreferences(
        language = AppLanguage.fromCode(prefs[Keys.LANGUAGE_CODE]),
        autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
        defaultDarijaSubtitles = prefs[Keys.DEFAULT_DARIJA_SUBTITLES] ?: true,
      )
    }

  override suspend fun setLanguage(language: AppLanguage) {
    context.dramaMaghrebDataStore.edit { prefs ->
      prefs[Keys.LANGUAGE_CODE] = language.code
    }
  }

  override suspend fun setAutoPlayNext(enabled: Boolean) {
    context.dramaMaghrebDataStore.edit { prefs ->
      prefs[Keys.AUTO_PLAY_NEXT] = enabled
    }
  }

  override suspend fun setDefaultDarijaSubtitles(enabled: Boolean) {
    context.dramaMaghrebDataStore.edit { prefs ->
      prefs[Keys.DEFAULT_DARIJA_SUBTITLES] = enabled
    }
  }
}

class PlaceholderAuthRepository : AuthRepository {
  override fun observeAuthState(): Flow<AuthState> = flowOf(AuthState.GuestPreview)

  override fun observeBackendReadiness(): Flow<List<BackendReadinessItem>> = flowOf(
    listOf(
      BackendReadinessItem("firebase_auth", IntegrationStage.READY_FOR_INTEGRATION),
      BackendReadinessItem("firestore", IntegrationStage.READY_FOR_INTEGRATION),
      BackendReadinessItem("video_storage", IntegrationStage.READY_FOR_INTEGRATION),
    )
  )
}
