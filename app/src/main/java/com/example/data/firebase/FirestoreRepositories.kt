package com.example.data.firebase

import com.example.BuildConfig
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.data.demo.DataStoreUserPreferencesRepository
import com.example.data.media.BackendNotConfiguredException
import com.example.data.media.DailyRewardAlreadyClaimedException
import com.example.data.media.InsufficientCoinsException
import com.example.domain.model.AudioTrackSource
import com.example.domain.model.AuthState
import com.example.domain.model.BackendReadinessItem
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.domain.model.DramaOriginFormat
import com.example.domain.model.DramaPublishStatus
import com.example.domain.model.Episode
import com.example.domain.model.EpisodeProgress
import com.example.domain.model.IntegrationStage
import com.example.domain.model.LocalizedText
import com.example.domain.model.RecentEpisodeItem
import com.example.domain.model.RewardTransaction
import com.example.domain.model.SubtitleTrackSource
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.SubscriptionTier
import com.example.domain.model.UnlockedEpisode
import com.example.domain.model.UserPreferences
import com.example.domain.model.UserProfile
import com.example.domain.model.VideoProcessingStatus
import com.example.domain.model.WatchProgress
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.RewardsAndUnlockRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.domain.repository.UserProfileRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
    trySend(firebaseAuth.currentUser)
  }
  addAuthStateListener(listener)
  trySend(currentUser)
  awaitClose { removeAuthStateListener(listener) }
}

fun FirebaseAuth.idTokenUserFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.IdTokenListener { firebaseAuth ->
    trySend(firebaseAuth.currentUser)
  }
  addIdTokenListener(listener)
  trySend(currentUser)
  awaitClose { removeIdTokenListener(listener) }
}

class FirebaseAuthRepository(
  private val auth: FirebaseAuth = Firebase.auth,
  private val streamBackendBaseUrl: String = BuildConfig.STREAM_BACKEND_BASE_URL,
  private val okHttpClient: OkHttpClient = OkHttpClient(),
) : AuthRepository {

  override fun observeAuthState(): Flow<AuthState> =
    auth.authStateFlow().map { user ->
      if (user == null) {
        AuthState.GuestPreview
      } else {
        AuthState.Authenticated(
          uid = user.uid,
          displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Drama Maghreb Member",
          email = user.email,
          photoUrl = user.photoUrl?.toString(),
        )
      }
    }

  @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
  override fun observeIsAdmin(): Flow<Boolean> =
    auth.idTokenUserFlow().mapLatest { user ->
      if (user == null) {
        false
      } else {
        runCatching {
          user.getIdToken(false).await().claims["admin"] == true
        }.getOrDefault(false)
      }
    }

  override suspend fun refreshAdminClaim(): Boolean {
    val user = auth.currentUser ?: return false
    return runCatching {
      val base = streamBackendBaseUrl.trim().trimEnd('/')
      if (base.isNotEmpty()) {
        runCatching {
          val token = user.getIdToken(false).await().token
          if (!token.isNullOrBlank()) {
            val req = Request.Builder()
              .url("$base/syncAdminClaim")
              .header("Authorization", "Bearer $token")
              .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
              .build()
            withContext(Dispatchers.IO) {
              okHttpClient.newCall(req).execute().close()
            }
          }
        }
      }
      user.getIdToken(true).await().claims["admin"] == true
    }.getOrDefault(false)
  }

  override fun observeBackendReadiness(): Flow<List<BackendReadinessItem>> = flowOf(
    listOf(
      BackendReadinessItem("firebase_auth", IntegrationStage.CONNECTED),
      BackendReadinessItem("firestore", IntegrationStage.CONNECTED),
      BackendReadinessItem(
        serviceKey = "video_storage",
        stage = if (streamBackendBaseUrl.isNotBlank()) {
          IntegrationStage.CONNECTED
        } else {
          IntegrationStage.PENDING_CONSOLE_SETUP
        },
      ),
    )
  )
}

object DramaCatalogMapper {
  fun toDomainOrNull(
    dto: FirestoreCatalogDrama,
    includeUnpublished: Boolean = false,
  ): Drama? {
    if (dto.id.isBlank()) return null
    val status = DramaPublishStatus.fromWire(dto.publishStatus)
    if (!includeUnpublished && status != DramaPublishStatus.PUBLISHED) {
      return null
    }
    val resolvedCategory = DramaCategory.entries.firstOrNull { it.name == dto.category } ?: DramaCategory.ROMANCE
    val resolvedOrigin = DramaOriginFormat.entries.firstOrNull { it.name == dto.originFormat }
      ?: DramaOriginFormat.MOROCCAN_EXCLUSIVE
    val seenEpisodeIds = mutableSetOf<String>()

    val mappedRemoteEpisodes = dto.episodes
      .filter { includeUnpublished || it.isPublished }
      .sortedWith(compareBy<FirestoreCatalogEpisode> { it.seasonNumber.coerceAtLeast(1L) }.thenBy { it.number })
      .mapIndexed { idx, epDto ->
        val epSeason = epDto.seasonNumber.toInt().coerceAtLeast(1)
        val epNum = epDto.number.toInt().coerceAtLeast(1)
        val descDarija = epDto.descriptionDarija
        val descArabic = epDto.descriptionArabic.ifBlank { descDarija }
        val descFrench = epDto.descriptionFrench.ifBlank { descDarija }
        val hasDescription = descDarija.isNotBlank() || descArabic.isNotBlank() || descFrench.isNotBlank()

        val epTitleDarija = epDto.titleDarija.ifBlank {
          epDto.titleArabic.ifBlank { epDto.titleFrench.ifBlank { "الحلقة $epNum" } }
        }
        val epTitleArabic = epDto.titleArabic.ifBlank {
          epDto.titleDarija.ifBlank { epDto.titleFrench.ifBlank { "الحلقة $epNum" } }
        }
        val epTitleFrench = epDto.titleFrench.ifBlank {
          epDto.titleDarija.ifBlank { epDto.titleArabic.ifBlank { "Épisode $epNum" } }
        }

        val defaultEpId = if (epSeason > 1) "${dto.id}_s${epSeason}_ep_$epNum" else "${dto.id}_ep_$epNum"
        val candidateEpId = epDto.id.ifBlank { defaultEpId }
        val uniqueEpId = when {
          seenEpisodeIds.add(candidateEpId) -> candidateEpId
          seenEpisodeIds.add("${defaultEpId}_$idx") -> "${defaultEpId}_$idx"
          else -> "${candidateEpId}_$idx"
        }

        val resolvedThumb = epDto.thumbnailUrl?.takeIf { it.isNotBlank() }
          ?: dto.posterUrl?.takeIf { it.isNotBlank() }
          ?: dto.bannerUrl?.takeIf { it.isNotBlank() }

        Episode(
          id = uniqueEpId,
          dramaId = epDto.dramaId.takeIf { it.isNotBlank() } ?: dto.id,
          number = epNum,
          title = LocalizedText(
            darija = epTitleDarija,
            arabic = epTitleArabic,
            french = epTitleFrench,
          ),
          durationLabel = epDto.durationLabel.ifBlank { "2:05" },
          isFree = true,
          isNew = epDto.isNew,
          storagePathPlaceholder = epDto.storagePath?.takeIf { it.isNotBlank() } ?: "",
          description = if (hasDescription) LocalizedText(descDarija, descArabic, descFrench) else null,
          thumbnailUrl = resolvedThumb,
          streamUrl = epDto.streamUrl?.takeIf { it.isNotBlank() },
          streamMimeType = epDto.mimeType?.takeIf { it.isNotBlank() },
          subtitles = epDto.subtitles
            .filter { it.url.isNotBlank() }
            .map { sub ->
              SubtitleTrackSource(
                languageCode = sub.languageCode.ifBlank { "ary" },
                label = sub.label.ifBlank { sub.languageCode.uppercase(Locale.US) },
                url = sub.url,
                mimeType = sub.mimeType.ifBlank { "text/vtt" },
              )
            },
          unlockCostCoins = 0L,
          seasonNumber = epSeason,
          isPublished = epDto.isPublished,
          videoStatus = VideoProcessingStatus.fromWire(epDto.videoStatus),
          videoVerificationDetail = epDto.videoVerificationDetail?.takeIf { it.isNotBlank() },
          audioTracks = epDto.audioTracks.mapIndexed { audioIdx, track ->
            AudioTrackSource(
              id = track.id.ifBlank { "audio_${epNum}_$audioIdx" },
              languageCode = track.languageCode.ifBlank { "ary" },
              label = track.label.ifBlank { track.languageCode.uppercase(Locale.US) },
              codec = track.codec.ifBlank { "aac" },
              url = track.url?.takeIf { it.isNotBlank() },
              storagePath = track.storagePath?.takeIf { it.isNotBlank() },
              isDefault = track.defaultTrack,
            )
          },
          isPremiumOnly = false,
        )
      }

    val resolvedEpisodes = if (dto.episodes.isNotEmpty()) mappedRemoteEpisodes else emptyList()

    val resolvedTitleDarija = dto.titleDarija.ifBlank { dto.titleArabic.ifBlank { dto.titleFrench } }
    val resolvedTitleArabic = dto.titleArabic.ifBlank { resolvedTitleDarija }
    val resolvedTitleFrench = dto.titleFrench.ifBlank { resolvedTitleDarija }

    val resolvedSynopsisDarija = dto.synopsisDarija.ifBlank { dto.synopsisArabic.ifBlank { dto.synopsisFrench } }
    val resolvedSynopsisArabic = dto.synopsisArabic.ifBlank { resolvedSynopsisDarija }
    val resolvedSynopsisFrench = dto.synopsisFrench.ifBlank { resolvedSynopsisDarija }

    return Drama(
      id = dto.id,
      title = LocalizedText(
        darija = resolvedTitleDarija,
        arabic = resolvedTitleArabic,
        french = resolvedTitleFrench,
      ),
      synopsis = LocalizedText(
        darija = resolvedSynopsisDarija,
        arabic = resolvedSynopsisArabic,
        french = resolvedSynopsisFrench,
      ),
      category = resolvedCategory,
      originFormat = resolvedOrigin,
      audioLanguage = LocalizedText(dto.audioLanguageDarija, dto.audioLanguageArabic, dto.audioLanguageFrench),
      releaseYear = dto.releaseYear.toInt().coerceIn(2020, 2035),
      rating = dto.rating.coerceIn(1.0, 5.0),
      viewsLabel = dto.viewsLabel.ifBlank { "0" },
      isFeatured = dto.featured,
      isTrending = dto.trending,
      trendingRank = dto.trendingRank?.toInt(),
      isPopular = dto.popular,
      posterRes = resolveDrawableKey(dto.posterKey),
      bannerRes = resolveDrawableKey(dto.bannerKey),
      accentTintHex = dto.accentTintHex,
      episodes = resolvedEpisodes,
      countryOfOrigin = dto.countryOfOrigin.ifBlank { "Morocco" },
      publishStatus = status,
      posterUrl = dto.posterUrl?.takeIf { it.isNotBlank() },
      bannerUrl = dto.bannerUrl?.takeIf { it.isNotBlank() },
    )
  }

  fun resolveDrawableKey(key: String): Int = when (key) {
    "img_hero_casablanca_nights" -> R.drawable.img_hero_casablanca_nights
    "img_poster_tangier_noir" -> R.drawable.img_poster_tangier_noir
    "img_poster_atlas_crown" -> R.drawable.img_poster_atlas_crown
    else -> R.drawable.img_poster_riad_secrets
  }
}

class FirestoreDramaRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : DramaRepository {

  private val isRemoteCatalogActiveFlow = MutableStateFlow(false)

  override fun observeIsRemoteCatalogActive(): Flow<Boolean> = isRemoteCatalogActiveFlow.asStateFlow()

  override fun observeAllDramas(): Flow<List<Drama>> {
    val path = "dramas"
    return db.collection(path)
      .whereEqualTo("publishStatus", DramaPublishStatus.PUBLISHED.wireValue)
      .snapshots()
      .map { snapshot ->
        val remoteDramas = snapshot
          .toObjects(FirestoreCatalogDrama::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .mapNotNull { DramaCatalogMapper.toDomainOrNull(it, includeUnpublished = false) }
        isRemoteCatalogActiveFlow.value = true
        remoteDramas
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null) {
          handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
      }
  }

  override fun observeDramaById(dramaId: String): Flow<Drama?> =
    observeAllDramas().map { list -> list.firstOrNull { it.id == dramaId } }

  override fun observeFeaturedDramas(): Flow<List<Drama>> =
    observeAllDramas().map { list -> list.filter { it.isFeatured } }

  override fun observeTrendingDramas(): Flow<List<Drama>> =
    observeAllDramas().map { list ->
      list.filter { it.isTrending }.sortedBy { it.trendingRank ?: Int.MAX_VALUE }
    }

  override fun observeMoroccanExclusives(): Flow<List<Drama>> =
    observeAllDramas().map { list ->
      list.filter { it.originFormat == DramaOriginFormat.MOROCCAN_EXCLUSIVE }
    }

  override fun observeInternationalDarijaDramas(): Flow<List<Drama>> =
    observeAllDramas().map { list ->
      list.filter {
        it.originFormat == DramaOriginFormat.INTERNATIONAL_DUBBED_DARIJA ||
          it.originFormat == DramaOriginFormat.INTERNATIONAL_SUBTITLED_DARIJA
      }
    }

  override fun observeMostPopularDramas(): Flow<List<Drama>> =
    observeAllDramas().map { list -> list.filter { it.isPopular } }

  override fun observeRecentEpisodes(): Flow<List<RecentEpisodeItem>> =
    observeAllDramas().map { list ->
      list.flatMap { drama ->
        drama.episodes
          .filter { it.isNew }
          .map { ep -> RecentEpisodeItem(drama = drama, episode = ep) }
      }
    }

  override fun observeDramasByCategory(category: DramaCategory): Flow<List<Drama>> =
    observeAllDramas().map { list -> list.filter { it.category == category } }
}

class FirestoreUserLibraryRepository(
  private val db: FirebaseFirestore,
  private val userId: String,
  private val auth: FirebaseAuth = Firebase.auth,
) : UserLibraryRepository {

  private fun requireUserId(): String {
    val uid = auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    check(uid == userId) { "Signed-in user changed; refusing cross-user Firestore access." }
    return uid
  }

  override fun observeFavoriteIds(): Flow<Set<String>> = flow {
    if (userId.isBlank() || auth.currentUser?.uid != userId) {
      emit(emptySet())
      return@flow
    }
    val path = "users/$userId/favorites"
    emitAll(
      db.collection("users").document(userId).collection("favorites")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(FirestoreFavorite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .mapNotNull { it.dramaId.takeIf(String::isNotBlank) ?: it.id.takeIf(String::isNotBlank) }
            .toSet()
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override fun observeWatchProgress(): Flow<List<WatchProgress>> = flow {
    if (userId.isBlank() || auth.currentUser?.uid != userId) {
      emit(emptyList())
      return@flow
    }
    val path = "users/$userId/watchProgress"
    emitAll(
      db.collection("users").document(userId).collection("watchProgress")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(FirestoreWatchProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { doc ->
              WatchProgress(
                dramaId = doc.dramaId.ifBlank { doc.id },
                episodeNumber = doc.episodeNumber.toInt().coerceAtLeast(1),
                progressFraction = doc.progressFraction.toFloat().coerceIn(0f, 1f),
                remainingLabel = doc.remainingLabel.ifBlank { "1:30" },
                updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: doc.createdAt?.toDate()?.time ?: 0L,
                positionMs = doc.positionMs.coerceAtLeast(0L),
                durationMs = doc.durationMs.coerceAtLeast(0L),
              )
            }
            .sortedByDescending { it.updatedAtEpochMs }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override fun observeEpisodeProgress(dramaId: String): Flow<List<EpisodeProgress>> = flow {
    if (userId.isBlank() || dramaId.isBlank() || auth.currentUser?.uid != userId) {
      emit(emptyList())
      return@flow
    }
    val path = "users/$userId/episodeProgress"
    emitAll(
      db.collection("users").document(userId).collection("episodeProgress")
        .whereEqualTo("dramaId", dramaId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(FirestoreEpisodeProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { doc ->
              EpisodeProgress(
                id = doc.id,
                dramaId = doc.dramaId,
                episodeNumber = doc.episodeNumber.toInt().coerceAtLeast(1),
                progressFraction = doc.progressFraction.toFloat().coerceIn(0f, 1f),
                completed = doc.completed,
                updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: doc.createdAt?.toDate()?.time ?: 0L,
                positionMs = doc.positionMs.coerceAtLeast(0L),
                durationMs = doc.durationMs.coerceAtLeast(0L),
              )
            }
            .sortedBy { it.episodeNumber }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override fun observeUnlockedEpisodeIds(): Flow<Set<String>> = flow {
    if (userId.isBlank() || auth.currentUser?.uid != userId) {
      emit(emptySet())
      return@flow
    }
    val path = "users/$userId/unlockedEpisodes"
    emitAll(
      db.collection("users").document(userId).collection("unlockedEpisodes")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(FirestoreUnlockedEpisode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .mapNotNull { doc ->
              doc.id.takeIf(String::isNotBlank)
                ?: if (doc.dramaId.isNotBlank() && doc.episodeNumber > 0L) {
                  "${doc.dramaId}_ep_${doc.episodeNumber}"
                } else {
                  null
                }
            }
            .toSet()
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override suspend fun toggleFavorite(dramaId: String): Result<Unit> {
    val path = "users/$userId/favorites/$dramaId"
    return try {
      val uid = requireUserId()
      require(dramaId.isNotBlank() && dramaId.length <= 128) { "Invalid dramaId" }
      val docRef = db.collection("users").document(uid).collection("favorites").document(dramaId)
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef.delete().await()
      } else {
        docRef.set(
          mapOf(
            "userId" to uid,
            "dramaId" to dramaId,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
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
    val watchPath = "users/$userId/watchProgress/$dramaId"
    val epDocId = "${dramaId}_ep_${episodeNumber}"
    val epPath = "users/$userId/episodeProgress/$epDocId"
    return try {
      val uid = requireUserId()
      require(dramaId.isNotBlank() && dramaId.length <= 128) { "Invalid dramaId" }
      require(episodeNumber in 1..500) { "Invalid episodeNumber" }

      val safeDuration = durationMs.coerceIn(0L, 86_400_000L)
      val safePosition = positionMs.coerceIn(0L, if (safeDuration > 0L) safeDuration else 86_400_000L)
      val fraction = when {
        completed -> 1.0
        safeDuration > 0L -> (safePosition.toDouble() / safeDuration.toDouble()).coerceIn(0.0, 1.0)
        else -> 0.0
      }
      val remainingMs = if (safeDuration > 0L) (safeDuration - safePosition).coerceAtLeast(0L) else 0L
      val remSeconds = (remainingMs / 1000L).toInt()
      val remainingLabel = String.format(Locale.US, "%d:%02d", remSeconds / 60, remSeconds % 60).take(32)

      val watchRef = db.collection("users").document(uid).collection("watchProgress").document(dramaId)
      val watchSnapshot = watchRef.get().await()
      if (watchSnapshot.exists()) {
        watchRef.update(
          mapOf(
            "episodeNumber" to episodeNumber.toLong(),
            "progressFraction" to fraction,
            "positionMs" to safePosition,
            "durationMs" to safeDuration,
            "remainingLabel" to remainingLabel,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        watchRef.set(
          mapOf(
            "userId" to uid,
            "dramaId" to dramaId,
            "episodeNumber" to episodeNumber.toLong(),
            "progressFraction" to fraction,
            "positionMs" to safePosition,
            "durationMs" to safeDuration,
            "remainingLabel" to remainingLabel,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      val epRef = db.collection("users").document(uid).collection("episodeProgress").document(epDocId)
      val epSnapshot = epRef.get().await()
      val mergedCompleted = completed || (epSnapshot.getBoolean("completed") == true)
      if (epSnapshot.exists()) {
        epRef.update(
          mapOf(
            "progressFraction" to if (mergedCompleted) 1.0 else fraction,
            "positionMs" to safePosition,
            "durationMs" to safeDuration,
            "completed" to mergedCompleted,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        epRef.set(
          mapOf(
            "userId" to uid,
            "dramaId" to dramaId,
            "episodeNumber" to episodeNumber.toLong(),
            "progressFraction" to fraction,
            "positionMs" to safePosition,
            "durationMs" to safeDuration,
            "completed" to completed,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "$watchPath | $epPath")
      Result.failure(e)
    }
  }

  override suspend fun mergeGuestData(
    snapshot: com.example.domain.model.GuestLibrarySnapshot,
  ): Result<Unit> {
    if (snapshot.isEmpty) return Result.success(Unit)
    val basePath = "users/$userId"
    return try {
      val uid = requireUserId()
      val validIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")

      // 1. Non-destructively add missing favorites without removing existing cloud favorites
      snapshot.favoriteIds.forEach { dramaId ->
        if (dramaId.length in 1..128 && validIdRegex.matches(dramaId)) {
          val favRef = db.collection("users").document(uid).collection("favorites").document(dramaId)
          val existing = favRef.get().await()
          if (!existing.exists()) {
            favRef.set(
              mapOf(
                "userId" to uid,
                "dramaId" to dramaId,
                "createdAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
        }
      }

      // 2. Non-destructively merge per-drama watchProgress (keep whichever has newer timestamp/existing data)
      snapshot.watchProgress.forEach { item ->
        if (item.dramaId.length in 1..128 && validIdRegex.matches(item.dramaId) && item.episodeNumber in 1..500) {
          val safeDuration = item.durationMs.coerceIn(0L, 86_400_000L)
          val safePosition = item.positionMs.coerceIn(0L, if (safeDuration > 0L) safeDuration else 86_400_000L)
          val fraction = item.progressFraction.toDouble().coerceIn(0.0, 1.0)
          val safeRemaining = item.remainingLabel.ifBlank { "0:00" }.take(32)

          val watchRef = db.collection("users").document(uid).collection("watchProgress").document(item.dramaId)
          val watchSnap = watchRef.get().await()
          if (!watchSnap.exists()) {
            watchRef.set(
              mapOf(
                "userId" to uid,
                "dramaId" to item.dramaId,
                "episodeNumber" to item.episodeNumber.toLong(),
                "progressFraction" to fraction,
                "positionMs" to safePosition,
                "durationMs" to safeDuration,
                "remainingLabel" to safeRemaining,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          } else {
            val cloudUpdatedMs = watchSnap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val cloudPos = watchSnap.getLong("positionMs") ?: 0L
            val cloudEp = watchSnap.getLong("episodeNumber") ?: 1L
            if (item.updatedAtEpochMs > cloudUpdatedMs || (cloudPos == 0L && safePosition > 0L && cloudEp <= item.episodeNumber)) {
              watchRef.update(
                mapOf(
                  "episodeNumber" to item.episodeNumber.toLong(),
                  "progressFraction" to fraction,
                  "positionMs" to safePosition,
                  "durationMs" to safeDuration,
                  "remainingLabel" to safeRemaining,
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
              ).await()
            }
          }
        }
      }

      // 3. Non-destructively merge per-episode progress (never downgrade completed=true)
      snapshot.episodeProgress.forEach { item ->
        if (item.dramaId.length in 1..128 && validIdRegex.matches(item.dramaId) && item.episodeNumber in 1..500) {
          val epDocId = "${item.dramaId}_ep_${item.episodeNumber}"
          if (epDocId.length in 1..128 && validIdRegex.matches(epDocId)) {
            val safeDuration = item.durationMs.coerceIn(0L, 86_400_000L)
            val safePosition = item.positionMs.coerceIn(0L, if (safeDuration > 0L) safeDuration else 86_400_000L)
            val safeFraction = if (item.completed) 1.0 else item.progressFraction.toDouble().coerceIn(0.0, 1.0)

            val epRef = db.collection("users").document(uid).collection("episodeProgress").document(epDocId)
            val epSnap = epRef.get().await()
            if (!epSnap.exists()) {
              epRef.set(
                mapOf(
                  "userId" to uid,
                  "dramaId" to item.dramaId,
                  "episodeNumber" to item.episodeNumber.toLong(),
                  "progressFraction" to safeFraction,
                  "positionMs" to safePosition,
                  "durationMs" to safeDuration,
                  "completed" to item.completed,
                  "createdAt" to FieldValue.serverTimestamp(),
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
              ).await()
            } else {
              val cloudCompleted = epSnap.getBoolean("completed") == true
              val cloudUpdatedMs = epSnap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
              val cloudPositionMs = epSnap.getLong("positionMs") ?: 0L
              val cloudDurationMs = epSnap.getLong("durationMs") ?: 0L
              val cloudFraction = epSnap.getDouble("progressFraction") ?: 0.0
              val mergedCompleted = cloudCompleted || item.completed
              val preferLocal = item.updatedAtEpochMs > cloudUpdatedMs || (!cloudCompleted && safePosition > cloudPositionMs)
              if (preferLocal || (mergedCompleted && !cloudCompleted)) {
                epRef.update(
                  mapOf(
                    "progressFraction" to if (mergedCompleted) 1.0 else if (preferLocal) safeFraction else cloudFraction,
                    "positionMs" to if (preferLocal) safePosition else cloudPositionMs,
                    "durationMs" to if (preferLocal) safeDuration else cloudDurationMs,
                    "completed" to mergedCompleted,
                    "updatedAt" to FieldValue.serverTimestamp(),
                  )
                ).await()
              }
            }
          }
        }
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "$basePath/mergeGuestData")
      Result.failure(e)
    }
  }
}

class FirestoreUserProfileRepository(
  private val db: FirebaseFirestore,
  private val userId: String,
  private val localPreferencesRepository: DataStoreUserPreferencesRepository,
  private val auth: FirebaseAuth = Firebase.auth,
) : UserProfileRepository, UserPreferencesRepository {

  private fun requireUserId(): String {
    val uid = auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in before accessing profile.")
    check(uid == userId) { "Signed-in user changed; refusing cross-user profile operation." }
    return uid
  }

  override fun observeUserProfile(): Flow<UserProfile?> = flow {
    if (userId.isBlank() || auth.currentUser?.uid != userId) {
      emit(null)
      return@flow
    }
    val path = "users/$userId"
    emitAll(
      db.collection("users").document(userId)
        .snapshots()
        .map { snapshot ->
          val doc = snapshot.toObject(FirestoreUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          doc?.let {
            UserProfile(
              userId = it.userId.ifBlank { it.id },
              displayName = it.displayName,
              email = it.email,
              photoUrl = it.photoUrl,
              preferredLanguage = AppLanguage.fromCode(it.preferredLanguage),
              autoPlayNext = it.autoPlayNext,
              defaultDarijaSubtitles = it.defaultDarijaSubtitles,
              rewardCoins = it.rewardCoins,
              accountStatus = it.accountStatus.ifBlank { "active" },
              subscriptionTier = SubscriptionTier.fromWire(it.subscriptionTier),
              subscriptionStatus = SubscriptionStatus.fromWire(it.subscriptionStatus),
              subscriptionExpiresAtMs = it.subscriptionExpiresAtMs,
              subscriptionAutoRenew = it.subscriptionAutoRenew,
              subscriptionProvider = it.subscriptionProvider?.takeIf { p -> p.isNotBlank() },
              subscriptionPlanId = it.subscriptionPlanId?.takeIf { p -> p.isNotBlank() },
            )
          }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  override suspend fun ensureProfileInitialized(defaultLanguage: AppLanguage): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      val firebaseUser = auth.currentUser!!
      val docRef = db.collection("users").document(uid)
      val existing = docRef.get().await()
      val safeDisplayName = (firebaseUser.displayName?.takeIf { it.isNotBlank() }
        ?: firebaseUser.email?.substringBefore("@")
        ?: "Drama Maghreb Member").take(80)

      if (!existing.exists()) {
        val payload = mapOf(
          "userId" to uid,
          "displayName" to safeDisplayName,
          "email" to firebaseUser.email?.take(160),
          "photoUrl" to firebaseUser.photoUrl?.toString()?.take(500),
          "preferredLanguage" to defaultLanguage.code,
          "autoPlayNext" to true,
          "defaultDarijaSubtitles" to true,
          "rewardCoins" to 0L,
          "accountStatus" to "active",
          "subscriptionTier" to "free",
          "subscriptionStatus" to "none",
          "subscriptionExpiresAtMs" to 0L,
          "subscriptionAutoRenew" to false,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        docRef.set(payload).await()
      } else {
        val remoteLangCode = existing.getString("preferredLanguage")
        if (remoteLangCode != null) {
          localPreferencesRepository.setLanguage(AppLanguage.fromCode(remoteLangCode))
        }
        existing.getBoolean("autoPlayNext")?.let { localPreferencesRepository.setAutoPlayNext(it) }
        existing.getBoolean("defaultDarijaSubtitles")?.let { localPreferencesRepository.setDefaultDarijaSubtitles(it) }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override fun observePreferences(): Flow<UserPreferences> = localPreferencesRepository.observePreferences()

  override suspend fun setLanguage(language: AppLanguage) {
    localPreferencesRepository.setLanguage(language)
    updateRemoteField("preferredLanguage", language.code)
  }

  override suspend fun setAutoPlayNext(enabled: Boolean) {
    localPreferencesRepository.setAutoPlayNext(enabled)
    updateRemoteField("autoPlayNext", enabled)
  }

  override suspend fun setDefaultDarijaSubtitles(enabled: Boolean) {
    localPreferencesRepository.setDefaultDarijaSubtitles(enabled)
    updateRemoteField("defaultDarijaSubtitles", enabled)
  }

  private suspend fun updateRemoteField(field: String, value: Any) {
    val path = "users/$userId"
    try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid)
      val snap = docRef.get().await()
      if (snap.exists()) {
        docRef.update(
          mapOf(
            field to value,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
    }
  }
}

class FirestoreRewardsAndUnlockRepository(
  private val db: FirebaseFirestore,
  private val userId: String,
  private val okHttpClient: OkHttpClient,
  private val auth: FirebaseAuth = Firebase.auth,
  private val streamBackendBaseUrl: String = BuildConfig.STREAM_BACKEND_BASE_URL,
) : RewardsAndUnlockRepository {

  override fun observeRewardTransactions(): Flow<List<RewardTransaction>> = flow {
    if (userId.isBlank() || auth.currentUser?.uid != userId) {
      emit(emptyList())
      return@flow
    }
    val path = "users/$userId/rewardTransactions"
    emitAll(
      db.collection("users").document(userId).collection("rewardTransactions")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            FirestoreRewardTransaction::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).map { doc ->
            RewardTransaction(
              id = doc.id,
              amount = doc.amount,
              type = doc.type,
              reason = doc.reason,
              createdAtEpochMs = doc.createdAt?.toDate()?.time ?: 0L,
            )
          }.sortedByDescending { it.createdAtEpochMs }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override suspend fun unlockEpisodeWithCoins(
    dramaId: String,
    episodeNumber: Int,
  ): Result<UnlockedEpisode> {
    val baseUrl = streamBackendBaseUrl.trim().trimEnd('/')
    if (baseUrl.isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return try {
      val currentUser = auth.currentUser ?: return Result.failure(IllegalStateException("UNAUTHORIZED"))
      check(currentUser.uid == userId) { "Signed-in user mismatch." }
      val token = currentUser.getIdToken(false).await().token
        ?: return Result.failure(IllegalStateException("Missing Firebase ID token"))

      val payload = JSONObject()
        .put("dramaId", dramaId)
        .put("episodeNumber", episodeNumber)
        .toString()

      val request = Request.Builder()
        .url("$baseUrl/unlockEpisodeWithCoins")
        .header("Authorization", "Bearer $token")
        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

      withContext(Dispatchers.IO) {
        okHttpClient.newCall(request).execute().use { response ->
          val bodyString = response.body?.string().orEmpty()
          val json = runCatching { JSONObject(bodyString) }.getOrNull()
          val errorCode = json?.optString("error").orEmpty()
          if (!response.isSuccessful) {
            return@withContext when (errorCode) {
              "INSUFFICIENT_COINS" -> Result.failure(InsufficientCoinsException())
              else -> Result.failure(
                IllegalStateException(errorCode.ifBlank { "HTTP ${response.code}" })
              )
            }
          }
          Result.success(
            UnlockedEpisode(
              episodeId = json?.optString("episodeId", "${dramaId}_ep_${episodeNumber}")
                ?: "${dramaId}_ep_${episodeNumber}",
              dramaId = dramaId,
              episodeNumber = episodeNumber,
              unlockMethod = json?.optString("unlockMethod", "reward_coins") ?: "reward_coins",
              coinsSpent = json?.optLong("coinsSpent", 25L) ?: 25L,
              unlockedAtEpochMs = System.currentTimeMillis(),
            )
          )
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: IOException) {
      Result.failure(e)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun claimDailyCheckIn(): Result<Long> {
    val baseUrl = streamBackendBaseUrl.trim().trimEnd('/')
    if (baseUrl.isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return try {
      val currentUser = auth.currentUser ?: return Result.failure(IllegalStateException("UNAUTHORIZED"))
      check(currentUser.uid == userId) { "Signed-in user mismatch." }
      val token = currentUser.getIdToken(false).await().token
        ?: return Result.failure(IllegalStateException("Missing Firebase ID token"))

      val request = Request.Builder()
        .url("$baseUrl/claimDailyReward")
        .header("Authorization", "Bearer $token")
        .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

      withContext(Dispatchers.IO) {
        okHttpClient.newCall(request).execute().use { response ->
          val bodyString = response.body?.string().orEmpty()
          val json = runCatching { JSONObject(bodyString) }.getOrNull()
          val errorCode = json?.optString("error").orEmpty()
          if (!response.isSuccessful) {
            return@withContext when (errorCode) {
              "ALREADY_CLAIMED_TODAY" -> Result.failure(DailyRewardAlreadyClaimedException())
              else -> Result.failure(
                IllegalStateException(errorCode.ifBlank { "HTTP ${response.code}" })
              )
            }
          }
          val updatedBalance = json?.optLong("rewardCoins", 0L) ?: 0L
          Result.success(updatedBalance)
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: IOException) {
      Result.failure(e)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}
