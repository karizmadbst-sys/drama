package com.example.data.firebase

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.data.media.BackendNotConfiguredException
import com.example.domain.model.AdminAnalytics
import com.example.domain.model.AdminDramaWatchStat
import com.example.domain.model.AdminEpisodeWatchStat
import com.example.domain.model.AdminRewardTransactionItem
import com.example.domain.model.AdminRewardsOverview
import com.example.domain.model.AdminUserActivity
import com.example.domain.model.AdminUserSummary
import com.example.domain.model.AdminUserWatchActivityItem
import com.example.domain.model.AudioTrackSource
import com.example.domain.model.Drama
import com.example.domain.model.DramaPublishStatus
import com.example.domain.model.Episode
import com.example.domain.model.LocalizedText
import com.example.domain.model.MediaUploadState
import com.example.domain.model.AdminMonetizationAnalytics
import com.example.domain.model.AdminMonetizationOverview
import com.example.domain.model.AdminSubscriberSummary
import com.example.domain.model.AdsConfig
import com.example.domain.model.CoinPackage
import com.example.domain.model.MonetizationConfig
import com.example.domain.model.PaymentProvider
import com.example.domain.model.PaymentSession
import com.example.domain.model.PaymentSessionKind
import com.example.domain.model.PaymentSessionStatus
import com.example.domain.model.PromoCampaign
import com.example.domain.model.RewardConfig
import com.example.domain.model.RewardTransaction
import com.example.domain.model.SubscriptionPlanConfig
import android.provider.OpenableColumns
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.SubscriptionTier
import com.example.domain.model.VideoUploadValidator
import com.example.domain.repository.AdminRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storage
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class FirebaseAdminRepository(
  private val appContext: Context,
  private val db: FirebaseFirestore,
  private val okHttpClient: OkHttpClient,
  private val auth: FirebaseAuth = Firebase.auth,
  private val storage: FirebaseStorage = Firebase.storage,
  private val streamBackendBaseUrl: String = BuildConfig.STREAM_BACKEND_BASE_URL,
) : AdminRepository {

  private fun cleanBaseUrl(): String = streamBackendBaseUrl.trim().trimEnd('/')

  override suspend fun verifyAdminClaim(forceRefresh: Boolean): Boolean {
    val user = auth.currentUser ?: return false
    return runCatching {
      if (forceRefresh) {
        val base = cleanBaseUrl()
        if (base.isNotEmpty()) {
          runCatching {
            val initialToken = user.getIdToken(false).await().token
            if (!initialToken.isNullOrBlank()) {
              val req = Request.Builder()
                .url("$base/syncAdminClaim")
                .header("Authorization", "Bearer $initialToken")
                .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
              withContext(Dispatchers.IO) {
                okHttpClient.newCall(req).execute().close()
              }
            }
          }
        }
      }
      user.getIdToken(forceRefresh).await().claims["admin"] == true
    }.getOrDefault(false)
  }

  private suspend fun requireAdminIdToken(): String {
    val user = auth.currentUser ?: throw SecurityException("UNAUTHORIZED")
    val tokenResult = user.getIdToken(false).await()
    if (tokenResult.claims["admin"] != true) {
      throw SecurityException("FORBIDDEN_ADMIN_ONLY")
    }
    return tokenResult.token ?: throw SecurityException("MISSING_ID_TOKEN")
  }

  private suspend fun callAdminEndpoint(
    endpoint: String,
    payload: JSONObject = JSONObject(),
  ): Result<JSONObject> {
    val base = cleanBaseUrl()
    if (base.isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return try {
      val token = requireAdminIdToken()
      val request = Request.Builder()
        .url("$base/$endpoint")
        .header("Authorization", "Bearer $token")
        .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

      withContext(Dispatchers.IO) {
        okHttpClient.newCall(request).execute().use { response ->
          val body = response.body?.string().orEmpty()
          val json = runCatching { JSONObject(body) }.getOrNull() ?: JSONObject()
          if (!response.isSuccessful) {
            val code = json.optString("error").ifBlank {
              json.optString("detail").ifBlank { "HTTP ${response.code}" }
            }
            return@withContext Result.failure(IllegalStateException(code))
          }
          Result.success(json)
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

  override suspend fun fetchAnalytics(): Result<AdminAnalytics> {
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint("adminGetAnalytics").map { json -> parseAnalyticsJson(json) }
    }
    return try {
      requireAdminIdToken()
      val usersSnap = db.collection("users").get().await()
      val dramasSnap = db.collection("dramas").get().await()
      val thirtyDaysAgo = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L

      var activeUsers30d = 0
      var suspendedUsers = 0
      val dramaWatchCounts = mutableMapOf<String, Int>()
      val dramaCompletions = mutableMapOf<String, Int>()
      val epWatchCounts = mutableMapOf<Pair<String, Int>, Int>()
      val epCompletions = mutableMapOf<Pair<String, Int>, Int>()
      var totalWatchEvents = 0
      var completedEpisodes = 0
      var totalEarned = 0L
      var totalSpent = 0L
      var totalTransactions = 0

      for (userDoc in usersSnap.documents) {
        if (userDoc.getString("accountStatus") == "suspended") suspendedUsers++
        val updated = userDoc.getTimestamp("updatedAt")?.toDate()?.time
          ?: userDoc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
        if (updated >= thirtyDaysAgo) activeUsers30d++

        val watchSnap = userDoc.reference.collection("watchProgress").get().await()
        totalWatchEvents += watchSnap.size()
        for (w in watchSnap.documents) {
          val dId = w.getString("dramaId") ?: w.id
          dramaWatchCounts[dId] = (dramaWatchCounts[dId] ?: 0) + 1
        }

        val epSnap = userDoc.reference.collection("episodeProgress").get().await()
        for (epDoc in epSnap.documents) {
          val dId = epDoc.getString("dramaId") ?: continue
          val epNum = (epDoc.getLong("episodeNumber") ?: 1L).toInt()
          val completed = epDoc.getBoolean("completed") == true
          val key = dId to epNum
          epWatchCounts[key] = (epWatchCounts[key] ?: 0) + 1
          if (completed) {
            completedEpisodes++
            epCompletions[key] = (epCompletions[key] ?: 0) + 1
            dramaCompletions[dId] = (dramaCompletions[dId] ?: 0) + 1
          }
        }

        val txSnap = userDoc.reference.collection("rewardTransactions").get().await()
        totalTransactions += txSnap.size()
        for (txDoc in txSnap.documents) {
          val amt = txDoc.getLong("amount") ?: 0L
          if (amt > 0L) totalEarned += amt else totalSpent += kotlin.math.abs(amt)
        }
      }

      val dramas = dramasSnap
        .toObjects(FirestoreCatalogDrama::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      val titleMap = dramas.associate { it.id to it.titleFrench.ifBlank { it.titleDarija.ifBlank { it.id } } }

      var published = 0
      var draft = 0
      var archived = 0
      var totalEps = 0
      for (d in dramas) {
        when (DramaPublishStatus.fromWire(d.publishStatus)) {
          DramaPublishStatus.PUBLISHED -> published++
          DramaPublishStatus.DRAFT -> draft++
          DramaPublishStatus.ARCHIVED -> archived++
        }
        totalEps += d.episodes.size
      }

      val topDramas = dramaWatchCounts.entries
        .map { (dramaId, count) ->
          AdminDramaWatchStat(
            dramaId = dramaId,
            title = titleMap[dramaId] ?: dramaId,
            watchCount = count,
            completionCount = dramaCompletions[dramaId] ?: 0,
          )
        }
        .sortedByDescending { it.watchCount }
        .take(10)

      val topEpisodes = epWatchCounts.entries
        .map { (key, count) ->
          AdminEpisodeWatchStat(
            dramaId = key.first,
            dramaTitle = titleMap[key.first] ?: key.first,
            episodeNumber = key.second,
            watchCount = count,
            completionCount = epCompletions[key] ?: 0,
          )
        }
        .sortedByDescending { it.watchCount }
        .take(10)

      Result.success(
        AdminAnalytics(
          totalUsers = usersSnap.size(),
          activeUsers30d = activeUsers30d,
          suspendedUsers = suspendedUsers,
          totalDramas = dramas.size,
          publishedDramas = published,
          draftDramas = draft,
          archivedDramas = archived,
          totalEpisodes = totalEps,
          totalWatchEvents = totalWatchEvents,
          completedEpisodesCount = completedEpisodes,
          totalRewardsEarned = totalEarned,
          totalRewardsSpent = totalSpent,
          totalTransactions = totalTransactions,
          topDramas = topDramas,
          topEpisodes = topEpisodes,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun listAllDramas(): Result<List<Drama>> {
    return try {
      requireAdminIdToken()
      val snap = db.collection("dramas").get().await()
      val list = snap
        .toObjects(FirestoreCatalogDrama::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .mapNotNull { DramaCatalogMapper.toDomainOrNull(it, includeUnpublished = true) }
      Result.success(list)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun upsertDrama(drama: Drama): Result<Unit> {
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint(
        "adminUpsertDrama",
        JSONObject().put("drama", dramaToJson(drama)),
      ).map { }
    }
    return try {
      requireAdminIdToken()
      val docRef = db.collection("dramas").document(drama.id)
      val existingSnap = docRef.get().await()
      val payload = dramaToFirestoreMap(drama).toMutableMap()
      if (!existingSnap.exists()) {
        payload["createdAt"] = FieldValue.serverTimestamp()
      } else if (drama.episodes.isEmpty()) {
        val existingEpisodes = existingSnap.get("episodes") as? List<*>
        if (!existingEpisodes.isNullOrEmpty()) {
          payload["episodes"] = existingEpisodes
          payload["episodeCount"] = existingEpisodes.size.toLong()
        }
      }
      docRef.set(payload, SetOptions.merge()).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun setDramaPublishStatus(
    dramaId: String,
    status: DramaPublishStatus,
    featured: Boolean?,
  ): Result<Unit> {
    if (cleanBaseUrl().isNotEmpty()) {
      val body = JSONObject()
        .put("dramaId", dramaId)
        .put("publishStatus", status.wireValue)
      if (featured != null) body.put("featured", featured)
      return callAdminEndpoint("adminSetDramaStatus", body).map { }
    }
    return try {
      requireAdminIdToken()
      val updates = mutableMapOf<String, Any>(
        "publishStatus" to status.wireValue,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (featured != null) updates["featured"] = featured
      db.collection("dramas").document(dramaId).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun deleteDrama(dramaId: String): Result<Unit> {
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint("adminDeleteDrama", JSONObject().put("dramaId", dramaId)).map { }
    }
    return try {
      requireAdminIdToken()
      db.collection("dramas").document(dramaId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun upsertEpisode(dramaId: String, episode: Episode): Result<Unit> {
    val resolvedThumb = episode.thumbnailUrl?.takeIf { it.isNotBlank() }
    val normalizedEpisode = episode.copy(
      dramaId = dramaId,
      isFree = !episode.isPremiumOnly && episode.isFree,
      thumbnailUrl = resolvedThumb,
    )
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint(
        "adminUpsertEpisode",
        JSONObject()
          .put("dramaId", dramaId)
          .put("episode", episodeToJson(normalizedEpisode)),
      ).map { }
    }
    return try {
      requireAdminIdToken()
      val docRef = db.collection("dramas").document(dramaId)
      val snap = docRef.get().await()
      val dto = snap.toObject(FirestoreCatalogDrama::class.java)
        ?: return Result.failure(IllegalStateException("DRAMA_NOT_FOUND"))
      val effectiveThumb = normalizedEpisode.thumbnailUrl
        ?: dto.posterUrl?.takeIf { it.isNotBlank() }
        ?: dto.bannerUrl?.takeIf { it.isNotBlank() }
      val epWithThumb = normalizedEpisode.copy(thumbnailUrl = effectiveThumb)
      val epMap = episodeToFirestoreMap(epWithThumb)
      val currentMaps = dto.episodes.map { episodeDtoToMap(it, dramaId) }.toMutableList()
      val targetSeason = epWithThumb.seasonNumber.coerceAtLeast(1)
      val idx = currentMaps.indexOfFirst { existing ->
        val existingId = existing["id"] as? String
        val existingSeason = (existing["seasonNumber"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
        val existingNumber = (existing["number"] as? Number)?.toInt() ?: 0
        existingId == epWithThumb.id ||
          (existingSeason == targetSeason && existingNumber == epWithThumb.number)
      }
      if (idx >= 0) currentMaps[idx] = epMap else currentMaps.add(epMap)
      val sorted = currentMaps.sortedWith(
        compareBy<Map<String, Any?>> { (it["seasonNumber"] as? Number)?.toLong()?.coerceAtLeast(1L) ?: 1L }
          .thenBy { (it["number"] as? Number)?.toLong() ?: 1L }
      )
      val freeCount = sorted.count {
        it["isFree"] == true && it["isPremiumOnly"] != true && it["isPublished"] != false
      }.toLong()
      docRef.update(
        mapOf(
          "episodes" to sorted,
          "episodeCount" to sorted.size.toLong(),
          "freeEpisodeCount" to freeCount,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun deleteEpisode(dramaId: String, episodeId: String): Result<Unit> {
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint(
        "adminDeleteEpisode",
        JSONObject()
          .put("dramaId", dramaId)
          .put("episodeId", episodeId),
      ).map { }
    }
    return try {
      requireAdminIdToken()
      val docRef = db.collection("dramas").document(dramaId)
      val dto = docRef.get().await().toObject(FirestoreCatalogDrama::class.java)
        ?: return Result.failure(IllegalStateException("DRAMA_NOT_FOUND"))
      val remainingMaps = dto.episodes
        .filterNot { ep ->
          val fallbackId = if (ep.seasonNumber > 1L) "${dramaId}_s${ep.seasonNumber}_ep_${ep.number}" else "${dramaId}_ep_${ep.number}"
          val resolvedId = ep.id.ifBlank { fallbackId }
          resolvedId == episodeId || fallbackId == episodeId
        }
        .map { episodeDtoToMap(it, dramaId) }
        .sortedWith(
          compareBy<Map<String, Any?>> { (it["seasonNumber"] as? Number)?.toLong()?.coerceAtLeast(1L) ?: 1L }
            .thenBy { (it["number"] as? Number)?.toLong() ?: 1L }
        )
      if (remainingMaps.size == dto.episodes.size) {
        return Result.failure(IllegalStateException("EPISODE_NOT_FOUND"))
      }
      val freeCount = remainingMaps.count {
        it["isFree"] == true && it["isPremiumOnly"] != true && it["isPublished"] != false
      }.toLong()
      docRef.update(
        mapOf(
          "episodes" to remainingMaps,
          "episodeCount" to remainingMaps.size.toLong(),
          "freeEpisodeCount" to freeCount,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun reorderEpisodes(dramaId: String, orderedEpisodeIds: List<String>): Result<Unit> {
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint(
        "adminReorderEpisodes",
        JSONObject()
          .put("dramaId", dramaId)
          .put("orderedEpisodeIds", JSONArray(orderedEpisodeIds)),
      ).map { }
    }
    return try {
      requireAdminIdToken()
      val docRef = db.collection("dramas").document(dramaId)
      val dto = docRef.get().await().toObject(FirestoreCatalogDrama::class.java)
        ?: return Result.failure(IllegalStateException("DRAMA_NOT_FOUND"))
      val byId = dto.episodes.associateBy {
        it.id.ifBlank {
          if (it.seasonNumber > 1L) "${dramaId}_s${it.seasonNumber}_ep_${it.number}" else "${dramaId}_ep_${it.number}"
        }
      }
      val reordered = mutableListOf<FirestoreCatalogEpisode>()
      val seen = mutableSetOf<String>()
      orderedEpisodeIds.forEach { id ->
        byId[id]?.let {
          seen.add(id)
          reordered += it
        }
      }
      dto.episodes.forEach { ep ->
        val id = ep.id.ifBlank {
          if (ep.seasonNumber > 1L) "${dramaId}_s${ep.seasonNumber}_ep_${ep.number}" else "${dramaId}_ep_${ep.number}"
        }
        if (seen.add(id)) reordered += ep
      }
      val updatedMaps = reordered.mapIndexed { index, ep ->
        episodeDtoToMap(ep.copy(dramaId = ep.dramaId.ifBlank { dramaId }, number = (index + 1).toLong()), dramaId)
      }
      val freeCount = reordered.count { it.isFree && !it.isPremiumOnly && it.isPublished }.toLong()
      docRef.update(
        mapOf(
          "episodes" to updatedMaps,
          "episodeCount" to updatedMaps.size.toLong(),
          "freeEpisodeCount" to freeCount,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun verifyVideoSource(
    dramaId: String,
    episodeNumber: Int,
    streamUrl: String?,
    storagePath: String?,
  ): Result<String> {
    if (cleanBaseUrl().isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    val payload = JSONObject()
      .put("dramaId", dramaId)
      .put("episodeNumber", episodeNumber)
    if (!streamUrl.isNullOrBlank()) payload.put("streamUrl", streamUrl.trim())
    if (!storagePath.isNullOrBlank()) payload.put("storagePath", storagePath.trim())

    return callAdminEndpoint("adminVerifyVideoSource", payload).map { json ->
      json.optString("detail", "verified_ready")
    }
  }

  override fun uploadMediaAsset(
    storagePath: String,
    fileUri: Uri,
    contentType: String?,
  ): Flow<MediaUploadState> = callbackFlow {
    val currentUser = auth.currentUser
    if (currentUser == null) {
      trySend(MediaUploadState.Failed("Authentication required to upload media.", canRetry = false))
      close()
      return@callbackFlow
    }

    var uploadTask: UploadTask? = null

    launch {
      val hasAdminClaim = runCatching {
        val initial = currentUser.getIdToken(false).await()
        if (initial.claims["admin"] == true) {
          true
        } else {
          verifyAdminClaim(forceRefresh = true)
        }
      }.getOrDefault(false)

      if (!hasAdminClaim) {
        trySend(
          MediaUploadState.Failed(
            message = "Admin permission required (admin=true custom claim missing).",
            canRetry = false,
          )
        )
        close()
        return@launch
      }

      val cleanPath = storagePath.trimStart('/')
      val fileName = queryUriDisplayName(fileUri)
      val fileSize = queryUriFileSize(fileUri)
      val formatLabel = VideoUploadValidator.inspect(fileName, contentType, fileSize).formatLabel

      if (cleanPath.startsWith("videos/") && fileSize != null && fileSize > VideoUploadValidator.MAX_VIDEO_BYTES) {
        trySend(
          MediaUploadState.Failed(
            message = "Video exceeds the 500 MB Firebase Storage upload limit.",
            fileName = fileName,
            canRetry = false,
          )
        )
        close()
        return@launch
      }

      val ref = storage.reference.child(cleanPath)
      val metadata = StorageMetadata.Builder().apply {
        if (!contentType.isNullOrBlank()) setContentType(contentType)
      }.build()

      trySend(
        MediaUploadState.Uploading(
          bytesTransferred = 0L,
          totalBytes = fileSize?.coerceAtLeast(1L) ?: 1L,
          progressFraction = 0f,
          fileName = fileName,
          formatLabel = formatLabel,
        )
      )

      val task = ref.putFile(fileUri, metadata)
      uploadTask = task
      task
        .addOnProgressListener { snapshot ->
          val total = snapshot.totalByteCount.takeIf { it > 0L } ?: fileSize ?: 1L
          val transferred = snapshot.bytesTransferred.coerceAtLeast(0L)
          trySend(
            MediaUploadState.Uploading(
              bytesTransferred = transferred,
              totalBytes = total.coerceAtLeast(1L),
              progressFraction = (transferred.toFloat() / total.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
              fileName = fileName,
              formatLabel = formatLabel,
            )
          )
        }
        .addOnSuccessListener { taskSnapshot ->
          val uploadedBytes = taskSnapshot.totalByteCount.takeIf { it > 0L } ?: fileSize ?: 0L
          ref.downloadUrl
            .addOnSuccessListener { downloadUri ->
              trySend(
                MediaUploadState.Completed(
                  downloadUrl = downloadUri.toString(),
                  storagePath = cleanPath,
                  mimeType = contentType,
                  fileName = fileName,
                  totalBytes = uploadedBytes,
                )
              )
              close()
            }
            .addOnFailureListener { err ->
              trySend(
                MediaUploadState.Failed(
                  message = err.localizedMessage ?: "Failed to retrieve Firebase Storage download URL.",
                  fileName = fileName,
                  canRetry = true,
                )
              )
              close()
            }
        }
        .addOnFailureListener { err ->
          if (err is StorageException && err.errorCode == StorageException.ERROR_CANCELED) {
            trySend(MediaUploadState.Cancelled(fileName = fileName))
          } else {
            val message = when ((err as? StorageException)?.errorCode) {
              StorageException.ERROR_NOT_AUTHENTICATED,
              StorageException.ERROR_NOT_AUTHORIZED ->
                "Upload rejected by Firebase Storage rules. Verify your admin custom claim."
              StorageException.ERROR_QUOTA_EXCEEDED ->
                "Firebase Storage quota exceeded."
              StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                "Network connection lost during upload. Tap Retry to resume."
              else -> err.localizedMessage ?: "Upload failed"
            }
            val canRetry = (err as? StorageException)?.errorCode !in setOf(
              StorageException.ERROR_NOT_AUTHENTICATED,
              StorageException.ERROR_NOT_AUTHORIZED,
              StorageException.ERROR_QUOTA_EXCEEDED,
            )
            trySend(
              MediaUploadState.Failed(
                message = message,
                fileName = fileName,
                canRetry = canRetry,
              )
            )
          }
          close()
        }
    }

    awaitClose {
      val task = uploadTask
      if (task != null && (task.isInProgress || task.isPaused)) {
        task.cancel()
      }
    }
  }

  private fun queryUriDisplayName(uri: Uri): String? =
    runCatching {
      appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) cursor.getString(idx) else null
        } else {
          null
        }
      }
    }.getOrNull() ?: uri.lastPathSegment

  private fun queryUriFileSize(uri: Uri): Long? =
    runCatching {
      appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
        } else {
          null
        }
      }
    }.getOrNull() ?: runCatching {
      appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
        afd.length.takeIf { it > 0L }
      }
    }.getOrNull()

  override suspend fun readTextPreviewFromUri(fileUri: Uri): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      appContext.contentResolver.openInputStream(fileUri)?.bufferedReader()?.use { reader ->
        reader.readText().take(48_000)
      } ?: throw IOException("Unable to read selected subtitle file.")
    }
  }

  override suspend fun readTextPreviewFromUrl(url: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val trimmed = url.trim()
      require(trimmed.startsWith("https://", ignoreCase = true)) { "HTTPS required for subtitle preview." }
      val req = Request.Builder().url(trimmed).get().build()
      okHttpClient.newCall(req).execute().use { response ->
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        response.body?.string()?.take(48_000).orEmpty()
      }
    }
  }

  override suspend fun listUsers(): Result<List<AdminUserSummary>> {
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint("adminListUsers").map { json ->
        val arr = json.optJSONArray("users") ?: JSONArray()
        buildList {
          for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            add(
              AdminUserSummary(
                userId = item.optString("userId"),
                displayName = item.optString("displayName", "Member"),
                email = item.optString("email").takeIf { it.isNotBlank() && it != "null" },
                preferredLanguage = item.optString("preferredLanguage", "ary"),
                rewardCoins = item.optLong("rewardCoins", 0L),
                accountStatus = item.optString("accountStatus", "active"),
                subscriptionTier = item.optString("subscriptionTier", "free"),
                subscriptionStatus = item.optString("subscriptionStatus", "none"),
                subscriptionExpiresAtMs = item.optLong("subscriptionExpiresAtMs", 0L),
                createdAtEpochMs = item.optLong("createdAtEpochMs", 0L),
                updatedAtEpochMs = item.optLong("updatedAtEpochMs", 0L),
              )
            )
          }
        }
      }
    }
    return try {
      requireAdminIdToken()
      val snap = db.collection("users").limit(200).get().await()
      val list = snap
        .toObjects(FirestoreUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .map { doc ->
          AdminUserSummary(
            userId = doc.userId.ifBlank { doc.id },
            displayName = doc.displayName.ifBlank { "Member" },
            email = doc.email,
            preferredLanguage = doc.preferredLanguage,
            rewardCoins = doc.rewardCoins,
            accountStatus = doc.accountStatus.ifBlank { "active" },
            subscriptionTier = doc.subscriptionTier.ifBlank { "free" },
            subscriptionStatus = doc.subscriptionStatus.ifBlank { "none" },
            subscriptionExpiresAtMs = doc.subscriptionExpiresAtMs,
            createdAtEpochMs = doc.createdAt?.toDate()?.time ?: 0L,
            updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: 0L,
          )
        }
      Result.success(list)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun getUserActivity(targetUserId: String): Result<AdminUserActivity> {
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint(
        "adminGetUserActivity",
        JSONObject().put("targetUserId", targetUserId),
      ).map { json ->
        val watchArr = json.optJSONArray("recentWatchProgress") ?: JSONArray()
        val txArr = json.optJSONArray("recentTransactions") ?: JSONArray()
        AdminUserActivity(
          targetUserId = targetUserId,
          favoritesCount = json.optInt("favoritesCount", 0),
          unlockedCount = json.optInt("unlockedCount", 0),
          completedEpisodesCount = json.optInt("completedEpisodesCount", 0),
          recentWatchProgress = buildList {
            for (i in 0 until watchArr.length()) {
              val w = watchArr.optJSONObject(i) ?: continue
              add(
                AdminUserWatchActivityItem(
                  dramaId = w.optString("dramaId"),
                  episodeNumber = w.optInt("episodeNumber", 1),
                  progressFraction = w.optDouble("progressFraction", 0.0).toFloat(),
                  updatedAtEpochMs = w.optLong("updatedAtEpochMs", 0L),
                )
              )
            }
          },
          recentTransactions = buildList {
            for (i in 0 until txArr.length()) {
              val t = txArr.optJSONObject(i) ?: continue
              add(
                RewardTransaction(
                  id = t.optString("id"),
                  amount = t.optLong("amount", 0L),
                  type = t.optString("type"),
                  reason = t.optString("reason"),
                  createdAtEpochMs = t.optLong("createdAtEpochMs", 0L),
                )
              )
            }
          },
        )
      }
    }
    return try {
      requireAdminIdToken()
      val userRef = db.collection("users").document(targetUserId)
      val favSnap = userRef.collection("favorites").get().await()
      val watchSnap = userRef.collection("watchProgress").get().await()
      val epSnap = userRef.collection("episodeProgress").get().await()
      val unlockedSnap = userRef.collection("unlockedEpisodes").get().await()
      val txSnap = userRef.collection("rewardTransactions").get().await()

      val watchItems = watchSnap
        .toObjects(FirestoreWatchProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .map {
          AdminUserWatchActivityItem(
            dramaId = it.dramaId.ifBlank { it.id },
            episodeNumber = it.episodeNumber.toInt(),
            progressFraction = it.progressFraction.toFloat(),
            updatedAtEpochMs = it.updatedAt?.toDate()?.time ?: 0L,
          )
        }
        .sortedByDescending { it.updatedAtEpochMs }

      val txItems = txSnap
        .toObjects(FirestoreRewardTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .map {
          RewardTransaction(
            id = it.id,
            amount = it.amount,
            type = it.type,
            reason = it.reason,
            createdAtEpochMs = it.createdAt?.toDate()?.time ?: 0L,
          )
        }
        .sortedByDescending { it.createdAtEpochMs }

      Result.success(
        AdminUserActivity(
          targetUserId = targetUserId,
          favoritesCount = favSnap.size(),
          unlockedCount = unlockedSnap.size(),
          completedEpisodesCount = epSnap.documents.count { it.getBoolean("completed") == true },
          recentWatchProgress = watchItems,
          recentTransactions = txItems,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun setUserAccountStatus(targetUserId: String, accountStatus: String): Result<Unit> {
    if (cleanBaseUrl().isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return callAdminEndpoint(
      "adminModerateUser",
      JSONObject()
        .put("targetUserId", targetUserId)
        .put("accountStatus", accountStatus),
    ).map { }
  }

  override suspend fun getRewardsOverview(): Result<AdminRewardsOverview> {
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint("adminGetRewardsOverview").map { json ->
        val cfgObj = json.optJSONObject("config")
        val config = RewardConfig(
          dailyCheckInRewardCoins = cfgObj?.optLong("dailyCheckInRewardCoins", 15L) ?: 15L,
          defaultUnlockCostCoins = cfgObj?.optLong("defaultUnlockCostCoins", 25L) ?: 25L,
        )
        val campArr = json.optJSONArray("campaigns") ?: JSONArray()
        val campaigns = buildList {
          for (i in 0 until campArr.length()) {
            val c = campArr.optJSONObject(i) ?: continue
            add(
              PromoCampaign(
                id = c.optString("id"),
                title = LocalizedText(
                  darija = c.optString("titleDarija"),
                  arabic = c.optString("titleArabic"),
                  french = c.optString("titleFrench"),
                ),
                code = c.optString("code"),
                bonusCoins = c.optLong("bonusCoins", 25L),
                active = c.optBoolean("active", true),
              )
            )
          }
        }
        val txArr = json.optJSONArray("transactions") ?: JSONArray()
        val transactions = buildList {
          for (i in 0 until txArr.length()) {
            val t = txArr.optJSONObject(i) ?: continue
            add(
              AdminRewardTransactionItem(
                id = t.optString("id"),
                userId = t.optString("userId"),
                amount = t.optLong("amount", 0L),
                type = t.optString("type"),
                reason = t.optString("reason"),
                createdAtEpochMs = t.optLong("createdAtEpochMs", 0L),
              )
            )
          }
        }
        AdminRewardsOverview(config = config, campaigns = campaigns, transactions = transactions)
      }
    }
    return try {
      requireAdminIdToken()
      val cfgDoc = db.collection("rewardConfig").document("default").get().await()
        .toObject(FirestoreRewardConfig::class.java)
      val campSnap = db.collection("promoCampaigns").get().await()
        .toObjects(FirestorePromoCampaign::class.java)

      val config = RewardConfig(
        dailyCheckInRewardCoins = cfgDoc?.dailyCheckInRewardCoins ?: 15L,
        defaultUnlockCostCoins = cfgDoc?.defaultUnlockCostCoins ?: 25L,
      )
      val campaigns = campSnap.map { c ->
        PromoCampaign(
          id = c.id,
          title = LocalizedText(c.titleDarija, c.titleArabic, c.titleFrench),
          code = c.code,
          bonusCoins = c.bonusCoins,
          active = c.active,
        )
      }
      Result.success(AdminRewardsOverview(config = config, campaigns = campaigns, transactions = emptyList()))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun updateRewardConfig(config: RewardConfig): Result<Unit> {
    if (cleanBaseUrl().isNotEmpty()) {
      return callAdminEndpoint(
        "adminUpdateRewardConfig",
        JSONObject()
          .put("dailyCheckInRewardCoins", config.dailyCheckInRewardCoins)
          .put("defaultUnlockCostCoins", config.defaultUnlockCostCoins),
      ).map { }
    }
    return try {
      requireAdminIdToken()
      db.collection("rewardConfig").document("default").set(
        mapOf(
          "dailyCheckInRewardCoins" to config.dailyCheckInRewardCoins,
          "defaultUnlockCostCoins" to config.defaultUnlockCostCoins,
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun upsertPromoCampaign(campaign: PromoCampaign): Result<Unit> {
    if (cleanBaseUrl().isNotEmpty()) {
      val obj = JSONObject()
        .put("id", campaign.id)
        .put("titleDarija", campaign.title.darija)
        .put("titleArabic", campaign.title.arabic)
        .put("titleFrench", campaign.title.french)
        .put("code", campaign.code)
        .put("bonusCoins", campaign.bonusCoins)
        .put("active", campaign.active)
      return callAdminEndpoint("adminUpsertPromoCampaign", JSONObject().put("campaign", obj)).map { }
    }
    return try {
      requireAdminIdToken()
      db.collection("promoCampaigns").document(campaign.id).set(
        mapOf(
          "titleDarija" to campaign.title.darija,
          "titleArabic" to campaign.title.arabic,
          "titleFrench" to campaign.title.french,
          "code" to campaign.code.uppercase(Locale.US),
          "bonusCoins" to campaign.bonusCoins,
          "active" to campaign.active,
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun adjustUserCoins(
    targetUserId: String,
    deltaCoins: Long,
    reason: String,
  ): Result<Long> {
    if (cleanBaseUrl().isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return callAdminEndpoint(
      "adminAdjustUserCoins",
      JSONObject()
        .put("targetUserId", targetUserId)
        .put("deltaCoins", deltaCoins)
        .put("reason", reason),
    ).map { json -> json.optLong("rewardCoins", 0L) }
  }

  override suspend fun getMonetizationOverview(): Result<AdminMonetizationOverview> {
    if (cleanBaseUrl().isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return callAdminEndpoint("adminGetMonetizationOverview").map { json ->
      val cfgObj = json.optJSONObject("config") ?: JSONObject()
      val config = MonetizationConfig(
        currency = cfgObj.optString("currency", "MAD"),
        activePaymentProvider = PaymentProvider.fromWire(cfgObj.optString("activePaymentProvider")),
        sandboxModeEnabled = cfgObj.optBoolean("sandboxModeEnabled", true),
        plans = SubscriptionPlanConfig(
          monthlyPriceMad = cfgObj.optDouble("monthlyPriceMad", 39.0),
          monthlyDurationDays = cfgObj.optInt("monthlyDurationDays", 30),
          monthlyActive = cfgObj.optBoolean("monthlyActive", true),
          annualPriceMad = cfgObj.optDouble("annualPriceMad", 349.0),
          annualDurationDays = cfgObj.optInt("annualDurationDays", 365),
          annualActive = cfgObj.optBoolean("annualActive", true),
        ),
        ads = AdsConfig(
          adsEnabled = cfgObj.optBoolean("adsEnabled", true),
          preRollEnabled = cfgObj.optBoolean("preRollEnabled", true),
          interstitialEnabled = cfgObj.optBoolean("interstitialEnabled", true),
          rewardedEnabled = cfgObj.optBoolean("rewardedEnabled", true),
          preRollFrequency = cfgObj.optInt("preRollFrequency", 1),
          interstitialFrequency = cfgObj.optInt("interstitialFrequency", 3),
          rewardedCoinsAmount = cfgObj.optLong("rewardedCoinsAmount", 15L),
          rewardedDailyLimit = cfgObj.optInt("rewardedDailyLimit", 5),
          rewardedCooldownSeconds = cfgObj.optInt("rewardedCooldownSeconds", 60),
          adMobRewardedUnitId = cfgObj.optString("adMobRewardedUnitId", AdsConfig().adMobRewardedUnitId),
          adMobInterstitialUnitId = cfgObj.optString("adMobInterstitialUnitId", AdsConfig().adMobInterstitialUnitId),
        ),
      )

      val pkgArr = json.optJSONArray("coinPackages") ?: JSONArray()
      val coinPackages = buildList {
        for (i in 0 until pkgArr.length()) {
          val p = pkgArr.optJSONObject(i) ?: continue
          add(
            CoinPackage(
              id = p.optString("id"),
              title = LocalizedText(
                darija = p.optString("titleDarija"),
                arabic = p.optString("titleArabic"),
                french = p.optString("titleFrench"),
              ),
              coins = p.optLong("coins", 100L),
              bonusCoins = p.optLong("bonusCoins", 0L),
              priceMad = p.optDouble("priceMad", 19.0),
              badge = p.optString("badge"),
              active = p.optBoolean("active", true),
              sortOrder = p.optInt("sortOrder", i),
            )
          )
        }
      }

      val sessArr = json.optJSONArray("sessions") ?: JSONArray()
      val sessions = buildList {
        for (i in 0 until sessArr.length()) {
          val s = sessArr.optJSONObject(i) ?: continue
          add(
            PaymentSession(
              id = s.optString("id"),
              userId = s.optString("userId"),
              kind = PaymentSessionKind.fromWire(s.optString("kind")),
              itemId = s.optString("itemId"),
              title = s.optString("title"),
              provider = PaymentProvider.fromWire(s.optString("provider")),
              isSandbox = s.optBoolean("isSandbox", false),
              amountMad = s.optDouble("amountMad", 0.0),
              currency = s.optString("currency", "MAD"),
              coinsToCredit = s.optLong("coinsToCredit", 0L),
              status = PaymentSessionStatus.fromWire(s.optString("status")),
              providerReference = s.optString("providerReference"),
              createdAtEpochMs = s.optLong("createdAtEpochMs", 0L),
            )
          )
        }
      }

      val subArr = json.optJSONArray("subscribers") ?: JSONArray()
      val subscribers = buildList {
        for (i in 0 until subArr.length()) {
          val u = subArr.optJSONObject(i) ?: continue
          add(
            AdminSubscriberSummary(
              userId = u.optString("userId"),
              displayName = u.optString("displayName", "Member"),
              email = u.optString("email").takeIf { it.isNotBlank() && it != "null" },
              tier = SubscriptionTier.fromWire(u.optString("tier")),
              status = SubscriptionStatus.fromWire(u.optString("status")),
              expiresAtMs = u.optLong("expiresAtMs", 0L),
              autoRenew = u.optBoolean("autoRenew", false),
              provider = u.optString("provider"),
            )
          )
        }
      }

      val ana = json.optJSONObject("analytics") ?: JSONObject()
      val analytics = AdminMonetizationAnalytics(
        grossMad = ana.optDouble("grossMad", 0.0),
        refundedMad = ana.optDouble("refundedMad", 0.0),
        netMad = ana.optDouble("netMad", 0.0),
        subscriptionMad = ana.optDouble("subscriptionMad", 0.0),
        coinsMad = ana.optDouble("coinsMad", 0.0),
        paidTransactions = ana.optInt("paidTransactions", 0),
        failedTransactions = ana.optInt("failedTransactions", 0),
        pendingTransactions = ana.optInt("pendingTransactions", 0),
        refundedTransactions = ana.optInt("refundedTransactions", 0),
        activeMonthlySubscribers = ana.optInt("activeMonthlySubscribers", 0),
        activeAnnualSubscribers = ana.optInt("activeAnnualSubscribers", 0),
      )

      AdminMonetizationOverview(
        config = config,
        coinPackages = coinPackages,
        sessions = sessions,
        subscribers = subscribers,
        analytics = analytics,
      )
    }
  }

  override suspend fun updateSubscriptionPlans(
    plans: SubscriptionPlanConfig,
    activeProvider: PaymentProvider,
    sandboxModeEnabled: Boolean,
  ): Result<Unit> {
    if (cleanBaseUrl().isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return callAdminEndpoint(
      "adminUpdateSubscriptionPlans",
      JSONObject()
        .put("monthlyPriceMad", plans.monthlyPriceMad)
        .put("monthlyDurationDays", plans.monthlyDurationDays)
        .put("monthlyActive", plans.monthlyActive)
        .put("annualPriceMad", plans.annualPriceMad)
        .put("annualDurationDays", plans.annualDurationDays)
        .put("annualActive", plans.annualActive)
        .put("activePaymentProvider", activeProvider.wireValue)
        .put("sandboxModeEnabled", sandboxModeEnabled),
    ).map { }
  }

  override suspend fun upsertCoinPackage(coinPackage: CoinPackage): Result<Unit> {
    if (cleanBaseUrl().isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    val obj = JSONObject()
      .put("id", coinPackage.id)
      .put("titleDarija", coinPackage.title.darija)
      .put("titleArabic", coinPackage.title.arabic)
      .put("titleFrench", coinPackage.title.french)
      .put("coins", coinPackage.coins)
      .put("bonusCoins", coinPackage.bonusCoins)
      .put("priceMad", coinPackage.priceMad)
      .put("badge", coinPackage.badge)
      .put("active", coinPackage.active)
      .put("sortOrder", coinPackage.sortOrder)
    return callAdminEndpoint("adminUpsertCoinPackage", JSONObject().put("coinPackage", obj)).map { }
  }

  override suspend fun updateAdsConfig(adsConfig: AdsConfig): Result<Unit> {
    if (cleanBaseUrl().isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return callAdminEndpoint(
      "adminUpdateAdsConfig",
      JSONObject()
        .put("adsEnabled", adsConfig.adsEnabled)
        .put("preRollEnabled", adsConfig.preRollEnabled)
        .put("interstitialEnabled", adsConfig.interstitialEnabled)
        .put("rewardedEnabled", adsConfig.rewardedEnabled)
        .put("preRollFrequency", adsConfig.preRollFrequency)
        .put("interstitialFrequency", adsConfig.interstitialFrequency)
        .put("rewardedCoinsAmount", adsConfig.rewardedCoinsAmount)
        .put("rewardedDailyLimit", adsConfig.rewardedDailyLimit)
        .put("rewardedCooldownSeconds", adsConfig.rewardedCooldownSeconds)
        .put("adMobRewardedUnitId", adsConfig.adMobRewardedUnitId)
        .put("adMobInterstitialUnitId", adsConfig.adMobInterstitialUnitId),
    ).map { }
  }

  override suspend fun manageUserSubscription(
    targetUserId: String,
    action: String,
    tier: SubscriptionTier,
    durationDays: Int,
  ): Result<Unit> {
    if (cleanBaseUrl().isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return callAdminEndpoint(
      "adminManageSubscription",
      JSONObject()
        .put("targetUserId", targetUserId)
        .put("action", action)
        .put("tier", tier.wireValue)
        .put("durationDays", durationDays),
    ).map { }
  }

  override suspend fun processPaymentRefund(sessionId: String, reason: String): Result<Unit> {
    if (cleanBaseUrl().isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return callAdminEndpoint(
      "adminProcessRefund",
      JSONObject()
        .put("sessionId", sessionId)
        .put("reason", reason),
    ).map { }
  }

  private fun parseAnalyticsJson(json: JSONObject): AdminAnalytics {
    val topDramasArr = json.optJSONArray("topDramas") ?: JSONArray()
    val topDramas = buildList {
      for (i in 0 until topDramasArr.length()) {
        val item = topDramasArr.optJSONObject(i) ?: continue
        add(
          AdminDramaWatchStat(
            dramaId = item.optString("dramaId"),
            title = item.optString("title"),
            watchCount = item.optInt("watchCount", 0),
            completionCount = item.optInt("completionCount", 0),
          )
        )
      }
    }
    val topEpsArr = json.optJSONArray("topEpisodes") ?: JSONArray()
    val topEps = buildList {
      for (i in 0 until topEpsArr.length()) {
        val item = topEpsArr.optJSONObject(i) ?: continue
        add(
          AdminEpisodeWatchStat(
            dramaId = item.optString("dramaId"),
            dramaTitle = item.optString("dramaTitle"),
            episodeNumber = item.optInt("episodeNumber", 1),
            watchCount = item.optInt("watchCount", 0),
            completionCount = item.optInt("completionCount", 0),
          )
        )
      }
    }
    return AdminAnalytics(
      totalUsers = json.optInt("totalUsers", 0),
      activeUsers30d = json.optInt("activeUsers30d", 0),
      suspendedUsers = json.optInt("suspendedUsers", 0),
      totalDramas = json.optInt("totalDramas", 0),
      publishedDramas = json.optInt("publishedDramas", 0),
      draftDramas = json.optInt("draftDramas", 0),
      archivedDramas = json.optInt("archivedDramas", 0),
      totalEpisodes = json.optInt("totalEpisodes", 0),
      totalWatchEvents = json.optInt("totalWatchEvents", 0),
      completedEpisodesCount = json.optInt("completedEpisodesCount", 0),
      totalRewardsEarned = json.optLong("totalRewardsEarned", 0L),
      totalRewardsSpent = json.optLong("totalRewardsSpent", 0L),
      totalTransactions = json.optInt("totalTransactions", 0),
      topDramas = topDramas,
      topEpisodes = topEps,
    )
  }

  private fun dramaToJson(drama: Drama): JSONObject = JSONObject().apply {
    put("id", drama.id)
    put("titleDarija", drama.title.darija)
    put("titleArabic", drama.title.arabic)
    put("titleFrench", drama.title.french)
    put("synopsisDarija", drama.synopsis.darija)
    put("synopsisArabic", drama.synopsis.arabic)
    put("synopsisFrench", drama.synopsis.french)
    put("countryOfOrigin", drama.countryOfOrigin)
    put("category", drama.category.name)
    put("originFormat", drama.originFormat.name)
    put("audioLanguageDarija", drama.audioLanguage.darija)
    put("audioLanguageArabic", drama.audioLanguage.arabic)
    put("audioLanguageFrench", drama.audioLanguage.french)
    put("releaseYear", drama.releaseYear)
    put("rating", drama.rating)
    put("viewsLabel", drama.viewsLabel)
    put("featured", drama.isFeatured)
    put("trending", drama.isTrending)
    if (drama.trendingRank != null) put("trendingRank", drama.trendingRank)
    put("popular", drama.isPopular)
    put("posterUrl", drama.posterUrl)
    put("bannerUrl", drama.bannerUrl)
    put("accentTintHex", drama.accentTintHex)
    put("publishStatus", drama.publishStatus.wireValue)
    put("freeEpisodeCount", drama.freeEpisodeCount)
    put("episodes", JSONArray().apply { drama.episodes.forEach { put(episodeToJson(it)) } })
  }

  private fun episodeToJson(ep: Episode): JSONObject = JSONObject().apply {
    put("id", ep.id)
    put("dramaId", ep.dramaId)
    put("seasonNumber", ep.seasonNumber)
    put("number", ep.number)
    put("titleDarija", ep.title.darija)
    put("titleArabic", ep.title.arabic)
    put("titleFrench", ep.title.french)
    put("descriptionDarija", ep.description?.darija ?: "")
    put("descriptionArabic", ep.description?.arabic ?: "")
    put("descriptionFrench", ep.description?.french ?: "")
    put("durationLabel", ep.durationLabel)
    put("thumbnailUrl", ep.thumbnailUrl)
    put("isFree", ep.isFree)
    put("isNew", ep.isNew)
    put("isPublished", ep.isPublished)
    put("isPremiumOnly", ep.isPremiumOnly)
    put("streamUrl", ep.streamUrl)
    put("storagePath", ep.storagePathPlaceholder)
    put("mimeType", ep.streamMimeType)
    put("videoStatus", ep.videoStatus.wireValue)
    put("videoVerificationDetail", ep.videoVerificationDetail)
    put("unlockCostCoins", ep.unlockCostCoins)
    put(
      "subtitles",
      JSONArray().apply {
        ep.subtitles.forEach { sub ->
          put(
            JSONObject()
              .put("languageCode", sub.languageCode)
              .put("label", sub.label)
              .put("url", sub.url)
              .put("mimeType", sub.mimeType)
          )
        }
      },
    )
    put(
      "audioTracks",
      JSONArray().apply {
        ep.audioTracks.forEach { audio ->
          put(
            JSONObject()
              .put("id", audio.id)
              .put("languageCode", audio.languageCode)
              .put("label", audio.label)
              .put("codec", audio.codec)
              .put("url", audio.url)
              .put("storagePath", audio.storagePath)
              .put("isDefault", audio.isDefault)
          )
        }
      },
    )
  }

  private fun dramaToFirestoreMap(drama: Drama): Map<String, Any?> {
    val sortedEpisodes = drama.episodes.sortedWith(
      compareBy<Episode> { it.seasonNumber.coerceAtLeast(1) }.thenBy { it.number }
    )
    val computedFreeCount = if (sortedEpisodes.isNotEmpty()) {
      sortedEpisodes.count { it.isFree && !it.isPremiumOnly && it.isPublished }.toLong()
    } else {
      drama.freeEpisodeCount.toLong()
    }
    return mapOf(
      "titleDarija" to drama.title.darija,
      "titleArabic" to drama.title.arabic,
      "titleFrench" to drama.title.french,
      "synopsisDarija" to drama.synopsis.darija,
      "synopsisArabic" to drama.synopsis.arabic,
      "synopsisFrench" to drama.synopsis.french,
      "countryOfOrigin" to drama.countryOfOrigin,
      "category" to drama.category.name,
      "originFormat" to drama.originFormat.name,
      "publishStatus" to drama.publishStatus.wireValue,
      "audioLanguageDarija" to drama.audioLanguage.darija,
      "audioLanguageArabic" to drama.audioLanguage.arabic,
      "audioLanguageFrench" to drama.audioLanguage.french,
      "releaseYear" to drama.releaseYear.toLong(),
      "rating" to drama.rating,
      "viewsLabel" to drama.viewsLabel,
      "featured" to drama.isFeatured,
      "trending" to drama.isTrending,
      "trendingRank" to drama.trendingRank?.toLong(),
      "popular" to drama.isPopular,
      "posterKey" to "img_poster_riad_secrets",
      "posterUrl" to drama.posterUrl,
      "bannerKey" to "img_hero_casablanca_nights",
      "bannerUrl" to drama.bannerUrl,
      "accentTintHex" to drama.accentTintHex,
      "episodeCount" to sortedEpisodes.size.toLong(),
      "freeEpisodeCount" to computedFreeCount,
      "episodes" to sortedEpisodes.map { episodeToFirestoreMap(it.copy(dramaId = drama.id)) },
      "updatedAt" to FieldValue.serverTimestamp(),
    )
  }

  private fun episodeToFirestoreMap(ep: Episode): Map<String, Any?> = mapOf(
    "id" to ep.id,
    "dramaId" to ep.dramaId,
    "seasonNumber" to ep.seasonNumber.coerceAtLeast(1).toLong(),
    "number" to ep.number.toLong(),
    "titleDarija" to ep.title.darija,
    "titleArabic" to ep.title.arabic,
    "titleFrench" to ep.title.french,
    "descriptionDarija" to (ep.description?.darija ?: ""),
    "descriptionArabic" to (ep.description?.arabic ?: ""),
    "descriptionFrench" to (ep.description?.french ?: ""),
    "durationLabel" to ep.durationLabel,
    "isFree" to (!ep.isPremiumOnly && ep.isFree),
    "isNew" to ep.isNew,
    "isPublished" to ep.isPublished,
    "isPremiumOnly" to ep.isPremiumOnly,
    "thumbnailUrl" to ep.thumbnailUrl,
    "streamUrl" to ep.streamUrl,
    "storagePath" to ep.storagePathPlaceholder,
    "mimeType" to ep.streamMimeType,
    "videoStatus" to ep.videoStatus.wireValue,
    "videoVerificationDetail" to ep.videoVerificationDetail,
    "unlockCostCoins" to ep.unlockCostCoins,
    "subtitles" to ep.subtitles.map {
      mapOf(
        "languageCode" to it.languageCode,
        "label" to it.label,
        "url" to it.url,
        "mimeType" to it.mimeType,
      )
    },
    "audioTracks" to ep.audioTracks.map {
      mapOf(
        "id" to it.id,
        "languageCode" to it.languageCode,
        "label" to it.label,
        "codec" to it.codec,
        "url" to it.url,
        "storagePath" to it.storagePath,
        "defaultTrack" to it.isDefault,
      )
    },
  )

  private fun episodeDtoToMap(ep: FirestoreCatalogEpisode, fallbackDramaId: String = ""): Map<String, Any?> = mapOf(
    "id" to ep.id,
    "dramaId" to ep.dramaId.ifBlank { fallbackDramaId },
    "seasonNumber" to ep.seasonNumber.coerceAtLeast(1L),
    "number" to ep.number,
    "titleDarija" to ep.titleDarija,
    "titleArabic" to ep.titleArabic,
    "titleFrench" to ep.titleFrench,
    "descriptionDarija" to ep.descriptionDarija,
    "descriptionArabic" to ep.descriptionArabic,
    "descriptionFrench" to ep.descriptionFrench,
    "durationLabel" to ep.durationLabel,
    "isFree" to (!ep.isPremiumOnly && ep.isFree),
    "isNew" to ep.isNew,
    "isPublished" to ep.isPublished,
    "isPremiumOnly" to ep.isPremiumOnly,
    "thumbnailUrl" to ep.thumbnailUrl,
    "streamUrl" to ep.streamUrl,
    "storagePath" to ep.storagePath,
    "mimeType" to ep.mimeType,
    "videoStatus" to ep.videoStatus,
    "videoVerificationDetail" to ep.videoVerificationDetail,
    "unlockCostCoins" to ep.unlockCostCoins,
    "subtitles" to ep.subtitles.map {
      mapOf(
        "languageCode" to it.languageCode,
        "label" to it.label,
        "url" to it.url,
        "mimeType" to it.mimeType,
      )
    },
    "audioTracks" to ep.audioTracks.map {
      mapOf(
        "id" to it.id,
        "languageCode" to it.languageCode,
        "label" to it.label,
        "codec" to it.codec,
        "url" to it.url,
        "storagePath" to it.storagePath,
        "defaultTrack" to it.defaultTrack,
      )
    },
  )
}
