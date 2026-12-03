package com.example.data.media

import com.example.BuildConfig
import com.example.domain.model.AuthorizedStreamSource
import com.example.domain.model.Episode
import com.example.domain.model.StreamSourceOrigin
import com.example.domain.model.SubtitleTrackSource
import com.example.domain.repository.MediaAuthorizationRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.storage
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

enum class StreamFailureReason {
  EPISODE_LOCKED,
  BACKEND_UNCONFIGURED,
  NO_STREAM_CONFIGURED,
  STORAGE_ASSET_MISSING,
  UNAUTHORIZED,
  NETWORK_ERROR,
  UNKNOWN,
}

class StreamResolutionException(
  val reason: StreamFailureReason,
  override val message: String,
  override val cause: Throwable? = null,
) : Exception(message, cause)

class BackendNotConfiguredException :
  IllegalStateException("STREAM_BACKEND_BASE_URL is not configured for Cloud Functions.")

class InsufficientCoinsException :
  IllegalStateException("Insufficient reward coins to unlock this episode.")

class DailyRewardAlreadyClaimedException :
  IllegalStateException("Daily check-in reward has already been claimed today.")

class FirebaseStorageMediaResolver(
  private val authProvider: () -> FirebaseAuth = { Firebase.auth },
  private val storageProvider: () -> FirebaseStorage = { Firebase.storage },
  private val okHttpClient: OkHttpClient = OkHttpClient(),
  private val streamBackendBaseUrl: String = BuildConfig.STREAM_BACKEND_BASE_URL,
) : MediaAuthorizationRepository {

  private val auth: FirebaseAuth by lazy { authProvider() }
  private val storage: FirebaseStorage by lazy { storageProvider() }

  override suspend fun resolveEpisodeStream(
    dramaId: String,
    episode: Episode,
    isUnlocked: Boolean,
  ): Result<AuthorizedStreamSource> {
    // 1. Prefer server-verified Cloud Function signing when STREAM_BACKEND_BASE_URL is configured
    // and the user is signed in. Guests stream published content directly without requiring sign-in.
    val backendBase = streamBackendBaseUrl.trim().trimEnd('/')
    val signedInUser = runCatching { auth.currentUser }.getOrNull()
    if (backendBase.isNotEmpty() && signedInUser != null) {
      val backendResult = fetchFromBackend(backendBase, dramaId, episode.number)
      if (backendResult.isSuccess) {
        return backendResult
      }
      val err = backendResult.exceptionOrNull()
      if (err is StreamResolutionException &&
        (err.reason == StreamFailureReason.UNAUTHORIZED ||
          err.reason == StreamFailureReason.STORAGE_ASSET_MISSING ||
          err.reason == StreamFailureReason.NETWORK_ERROR)
      ) {
        return Result.failure(err)
      }
    }

    // 2. When signed in and a real Firebase Storage path is stored alongside a Firebase download URL
    // (or alone), resolve via Firebase Storage SDK first to ensure fresh authenticated download access.
    val directUrl = episode.streamUrl?.trim().orEmpty()
    val storagePath = episode.storagePathPlaceholder.trim()
    val hasRealStoragePath = storagePath.isNotEmpty() && !storagePath.startsWith("gs://drama-maghreb-media/")

    if (signedInUser != null && hasRealStoragePath && (directUrl.isBlank() || isFirebaseStorageDownloadUrl(directUrl))) {
      val storageResult = resolveFromFirebaseStorage(storagePath, episode)
      if (storageResult.isSuccess || directUrl.isBlank()) {
        return storageResult
      }
    }

    // 3. Authorized HTTPS/HTTP stream URL (including tokenized Firebase Storage download URLs
    // saved by the Admin uploader) works seamlessly for both Guests and authenticated users.
    if (directUrl.startsWith("https://", ignoreCase = true) ||
      directUrl.startsWith("http://", ignoreCase = true)
    ) {
      val isHls = isHlsUrl(directUrl, episode.streamMimeType)
      val mimeType = resolveMimeType(
        url = directUrl,
        storagePath = storagePath,
        explicitMimeType = episode.streamMimeType,
      )
      return Result.success(
        AuthorizedStreamSource(
          streamUrl = directUrl,
          mimeType = mimeType,
          isHls = isHls,
          subtitles = resolveSubtitleSources(episode.subtitles),
          catalogAudioTracks = episode.audioTracks,
          sourceOrigin = StreamSourceOrigin.REMOTE_CATALOG,
        )
      )
    }

    // 4. Fallback Firebase Storage gs:// or relative path resolution.
    if (storagePath.isNotEmpty()) {
      return resolveFromFirebaseStorage(storagePath, episode)
    }

    return Result.failure(
      StreamResolutionException(
        reason = StreamFailureReason.NO_STREAM_CONFIGURED,
        message = "No authorized video media URL or Storage path configured for ${episode.id}.",
      )
    )
  }

  private suspend fun fetchFromBackend(
    backendBase: String,
    dramaId: String,
    episodeNumber: Int,
  ): Result<AuthorizedStreamSource> {
    return try {
      val currentUser = auth.currentUser
        ?: return Result.failure(
          StreamResolutionException(
            reason = StreamFailureReason.UNAUTHORIZED,
            message = "User session required.",
          )
        )
      val token = currentUser.getIdToken(false).await().token
        ?: return Result.failure(
          StreamResolutionException(
            reason = StreamFailureReason.UNAUTHORIZED,
            message = "Missing Firebase ID token.",
          )
        )

      val payload = JSONObject()
        .put("dramaId", dramaId)
        .put("episodeNumber", episodeNumber)
        .toString()

      val request = Request.Builder()
        .url("$backendBase/getAuthorizedStream")
        .header("Authorization", "Bearer $token")
        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

      withContext(Dispatchers.IO) {
        okHttpClient.newCall(request).execute().use { response ->
          val bodyString = response.body?.string().orEmpty()
          val json = runCatching { JSONObject(bodyString) }.getOrNull()
          val errorCode = json?.optString("error").orEmpty()
          if (!response.isSuccessful) {
            val reason = when {
              response.code == 401 -> StreamFailureReason.UNAUTHORIZED
              response.code == 403 || errorCode == "EPISODE_LOCKED" -> StreamFailureReason.EPISODE_LOCKED
              errorCode == "MEDIA_NOT_FOUND" -> StreamFailureReason.STORAGE_ASSET_MISSING
              errorCode == "STREAM_NOT_CONFIGURED" -> StreamFailureReason.NO_STREAM_CONFIGURED
              else -> StreamFailureReason.UNKNOWN
            }
            return@withContext Result.failure(
              StreamResolutionException(
                reason = reason,
                message = errorCode.ifBlank { "HTTP ${response.code}" },
              )
            )
          }
          val streamUrl = json?.optString("streamUrl").orEmpty()
          if (streamUrl.isBlank()) {
            return@withContext Result.failure(
              StreamResolutionException(
                reason = StreamFailureReason.NO_STREAM_CONFIGURED,
                message = "Empty streamUrl from backend.",
              )
            )
          }
          val isHls = json?.optBoolean("isHls", isHlsUrl(streamUrl, null)) ?: isHlsUrl(streamUrl, null)
          val mimeType = json?.optString("mimeType")?.takeIf { it.isNotBlank() }
            ?: if (isHls) MIME_HLS else MIME_MP4

          val subsArray = json?.optJSONArray("subtitles")
          val subtitles = buildList {
            if (subsArray != null) {
              for (i in 0 until subsArray.length()) {
                val item = subsArray.optJSONObject(i) ?: continue
                val url = item.optString("url")
                if (url.isNotBlank()) {
                  add(
                    SubtitleTrackSource(
                      languageCode = item.optString("languageCode", "ary"),
                      label = item.optString("label", "Darija"),
                      url = url,
                      mimeType = item.optString("mimeType", "text/vtt"),
                    )
                  )
                }
              }
            }
          }

          val audioArray = json?.optJSONArray("audioTracks")
          val audioTracks = buildList {
            if (audioArray != null) {
              for (i in 0 until audioArray.length()) {
                val item = audioArray.optJSONObject(i) ?: continue
                add(
                  com.example.domain.model.AudioTrackSource(
                    id = item.optString("id", "audio_$i"),
                    languageCode = item.optString("languageCode", "ary"),
                    label = item.optString("label", "Audio ${i + 1}"),
                    codec = item.optString("codec", "aac"),
                    url = item.optString("url").takeIf { it.isNotBlank() },
                    storagePath = item.optString("storagePath").takeIf { it.isNotBlank() },
                    isDefault = item.optBoolean("isDefault", false),
                  )
                )
              }
            }
          }

          val adFree = json?.optBoolean("adFree", false) ?: false

          Result.success(
            AuthorizedStreamSource(
              streamUrl = streamUrl,
              mimeType = mimeType,
              isHls = isHls,
              subtitles = resolveSubtitleSources(subtitles),
              catalogAudioTracks = audioTracks,
              sourceOrigin = StreamSourceOrigin.AUTHORIZED_BACKEND,
              adFree = adFree,
            )
          )
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: IOException) {
      Result.failure(
        StreamResolutionException(
          reason = StreamFailureReason.NETWORK_ERROR,
          message = e.localizedMessage ?: "Network error",
          cause = e,
        )
      )
    } catch (e: Exception) {
      Result.failure(
        StreamResolutionException(
          reason = StreamFailureReason.UNKNOWN,
          message = e.localizedMessage ?: "Failed to resolve stream",
          cause = e,
        )
      )
    }
  }

  private suspend fun resolveFromFirebaseStorage(
    storagePath: String,
    episode: Episode,
  ): Result<AuthorizedStreamSource> {
    return try {
      val ref = if (storagePath.startsWith("gs://", ignoreCase = true)) {
        runCatching { storage.getReferenceFromUrl(storagePath) }
          .getOrElse {
            val relative = storagePath.removePrefix("gs://").substringAfter('/', missingDelimiterValue = "")
            if (relative.isBlank()) throw it
            storage.reference.child(relative)
          }
      } else {
        storage.reference.child(storagePath.trimStart('/'))
      }

      val downloadUri = ref.downloadUrl.await().toString()
      val isHls = isHlsUrl(downloadUri, episode.streamMimeType) || isHlsUrl(storagePath, episode.streamMimeType)
      val mimeType = resolveMimeType(
        url = downloadUri,
        storagePath = storagePath,
        explicitMimeType = episode.streamMimeType,
      )

      Result.success(
        AuthorizedStreamSource(
          streamUrl = downloadUri,
          mimeType = mimeType,
          isHls = isHls,
          subtitles = resolveSubtitleSources(episode.subtitles),
          catalogAudioTracks = episode.audioTracks,
          sourceOrigin = StreamSourceOrigin.FIREBASE_STORAGE,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: StorageException) {
      val reason = when (e.errorCode) {
        StorageException.ERROR_OBJECT_NOT_FOUND,
        StorageException.ERROR_BUCKET_NOT_FOUND,
        StorageException.ERROR_PROJECT_NOT_FOUND -> StreamFailureReason.STORAGE_ASSET_MISSING
        StorageException.ERROR_NOT_AUTHENTICATED,
        StorageException.ERROR_NOT_AUTHORIZED -> StreamFailureReason.UNAUTHORIZED
        else -> StreamFailureReason.STORAGE_ASSET_MISSING
      }
      Result.failure(
        StreamResolutionException(
          reason = reason,
          message = e.localizedMessage ?: "Firebase Storage asset unavailable.",
          cause = e,
        )
      )
    } catch (e: Exception) {
      Result.failure(
        StreamResolutionException(
          reason = StreamFailureReason.STORAGE_ASSET_MISSING,
          message = e.localizedMessage ?: "Storage asset unavailable.",
          cause = e,
        )
      )
    }
  }

  private suspend fun resolveSubtitleSources(
    subtitles: List<SubtitleTrackSource>,
  ): List<SubtitleTrackSource> {
    if (subtitles.isEmpty()) return emptyList()
    return subtitles.mapNotNull { sub ->
      val trimmedUrl = sub.url.trim()
      if (trimmedUrl.startsWith("http://", ignoreCase = true) ||
        trimmedUrl.startsWith("https://", ignoreCase = true)
      ) {
        sub
      } else if (trimmedUrl.startsWith("gs://", ignoreCase = true)) {
        runCatching {
          val ref = storage.getReferenceFromUrl(trimmedUrl)
          sub.copy(url = ref.downloadUrl.await().toString())
        }.getOrNull()
      } else {
        null
      }
    }
  }

  companion object {
    const val MIME_HLS = "application/x-mpegURL"
    const val MIME_MP4 = "video/mp4"
    const val MIME_QUICKTIME = "video/quicktime"
    const val MIME_WEBM = "video/webm"
    const val MIME_MKV = "video/x-matroska"
    const val MIME_3GP = "video/3gpp"

    fun isFirebaseStorageDownloadUrl(url: String): Boolean =
      url.contains("firebasestorage.googleapis.com", ignoreCase = true) ||
        url.contains("storage.googleapis.com", ignoreCase = true)

    fun isHlsUrl(url: String, explicitMimeType: String?): Boolean {
      if (explicitMimeType?.contains("mpegurl", ignoreCase = true) == true) return true
      val cleanPath = url.substringBefore('?').substringBefore('#')
      return cleanPath.endsWith(".m3u8", ignoreCase = true)
    }

    fun resolveMimeType(
      url: String?,
      storagePath: String?,
      explicitMimeType: String?,
    ): String {
      val explicit = explicitMimeType?.trim()?.takeIf { it.isNotBlank() }
      if (explicit != null) return explicit

      val cleanUrl = url.orEmpty().substringBefore('?').substringBefore('#').lowercase(java.util.Locale.US)
      val cleanPath = storagePath.orEmpty().substringBefore('?').substringBefore('#').lowercase(java.util.Locale.US)
      return when {
        cleanUrl.endsWith(".m3u8") || cleanPath.endsWith(".m3u8") -> MIME_HLS
        cleanUrl.endsWith(".mov") || cleanPath.endsWith(".mov") -> MIME_QUICKTIME
        cleanUrl.endsWith(".webm") || cleanPath.endsWith(".webm") -> MIME_WEBM
        cleanUrl.endsWith(".mkv") || cleanPath.endsWith(".mkv") -> MIME_MKV
        cleanUrl.endsWith(".3gp") || cleanPath.endsWith(".3gp") -> MIME_3GP
        else -> MIME_MP4
      }
    }
  }
}
