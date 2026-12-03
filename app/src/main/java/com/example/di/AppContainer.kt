package com.example.di

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.ads.DramaMaghrebAdsManager
import com.example.data.demo.DataStoreUserPreferencesRepository
import com.example.data.firebase.FirebaseAdminRepository
import com.example.data.firebase.FirebaseAuthRepository
import com.example.data.firebase.FirestoreDramaRepository
import com.example.data.firebase.FirestoreMonetizationRepository
import com.example.data.firebase.FirestoreRewardsAndUnlockRepository
import com.example.data.firebase.FirestoreUserLibraryRepository
import com.example.data.firebase.FirestoreUserProfileRepository
import com.example.data.guest.GuestRewardsRepository
import com.example.data.guest.GuestUserProfileRepository
import com.example.data.guest.LocalGuestLibraryRepository
import com.example.data.media.FirebaseStorageMediaResolver
import com.example.domain.model.PaymentReturnDeepLink
import com.example.domain.repository.AdminRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.MediaAuthorizationRepository
import com.example.domain.repository.MonetizationRepository
import com.example.domain.repository.RewardsAndUnlockRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.domain.repository.UserProfileRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.storage
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient

class UserSessionContainer(
  val userId: String?,
  val dramaRepository: DramaRepository,
  val userLibraryRepository: UserLibraryRepository,
  val userProfileRepository: UserProfileRepository,
  val userPreferencesRepository: UserPreferencesRepository,
  val mediaAuthorizationRepository: MediaAuthorizationRepository,
  val rewardsAndUnlockRepository: RewardsAndUnlockRepository,
  val monetizationRepository: MonetizationRepository,
  val adminRepository: AdminRepository,
) {
  val isGuest: Boolean get() = userId.isNullOrBlank()
}

class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  private val _paymentReturnEvents = MutableSharedFlow<PaymentReturnDeepLink>(extraBufferCapacity = 4)
  val paymentReturnEvents: SharedFlow<PaymentReturnDeepLink> = _paymentReturnEvents.asSharedFlow()

  fun dispatchPaymentReturn(link: PaymentReturnDeepLink) {
    _paymentReturnEvents.tryEmit(link)
  }

  val adsManager: DramaMaghrebAdsManager by lazy {
    DramaMaghrebAdsManager(appContext)
  }

  val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .build()
  }

  val firestore: FirebaseFirestore by lazy {
    FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
  }

  val localPreferencesRepository: DataStoreUserPreferencesRepository by lazy {
    DataStoreUserPreferencesRepository(appContext)
  }

  val localGuestLibraryRepository: LocalGuestLibraryRepository by lazy {
    LocalGuestLibraryRepository(appContext)
  }

  val authRepository: AuthRepository by lazy {
    FirebaseAuthRepository(
      auth = Firebase.auth,
      streamBackendBaseUrl = BuildConfig.STREAM_BACKEND_BASE_URL,
      okHttpClient = okHttpClient,
    )
  }

  val dramaRepository: DramaRepository by lazy {
    FirestoreDramaRepository(
      db = firestore,
      auth = Firebase.auth,
    )
  }

  val mediaAuthorizationRepository: MediaAuthorizationRepository by lazy {
    FirebaseStorageMediaResolver(
      authProvider = { Firebase.auth },
      storageProvider = { Firebase.storage },
      okHttpClient = okHttpClient,
      streamBackendBaseUrl = BuildConfig.STREAM_BACKEND_BASE_URL,
    )
  }

  val adminRepository: AdminRepository by lazy {
    FirebaseAdminRepository(
      appContext = appContext,
      db = firestore,
      okHttpClient = okHttpClient,
      auth = Firebase.auth,
      storage = Firebase.storage,
      streamBackendBaseUrl = BuildConfig.STREAM_BACKEND_BASE_URL,
    )
  }

  fun createSessionContainer(userId: String?): UserSessionContainer {
    if (userId.isNullOrBlank()) {
      return UserSessionContainer(
        userId = null,
        dramaRepository = dramaRepository,
        userLibraryRepository = localGuestLibraryRepository,
        userProfileRepository = GuestUserProfileRepository(),
        userPreferencesRepository = localPreferencesRepository,
        mediaAuthorizationRepository = mediaAuthorizationRepository,
        rewardsAndUnlockRepository = GuestRewardsRepository(),
        monetizationRepository = FirestoreMonetizationRepository(
          db = firestore,
          userId = "",
          okHttpClient = okHttpClient,
          auth = Firebase.auth,
          streamBackendBaseUrl = BuildConfig.STREAM_BACKEND_BASE_URL,
        ),
        adminRepository = adminRepository,
      )
    }

    val profileRepo = FirestoreUserProfileRepository(
      db = firestore,
      userId = userId,
      localPreferencesRepository = localPreferencesRepository,
      auth = Firebase.auth,
    )
    return UserSessionContainer(
      userId = userId,
      dramaRepository = dramaRepository,
      userLibraryRepository = FirestoreUserLibraryRepository(
        db = firestore,
        userId = userId,
        auth = Firebase.auth,
      ),
      userProfileRepository = profileRepo,
      userPreferencesRepository = profileRepo,
      mediaAuthorizationRepository = mediaAuthorizationRepository,
      rewardsAndUnlockRepository = FirestoreRewardsAndUnlockRepository(
        db = firestore,
        userId = userId,
        okHttpClient = okHttpClient,
        auth = Firebase.auth,
        streamBackendBaseUrl = BuildConfig.STREAM_BACKEND_BASE_URL,
      ),
      monetizationRepository = FirestoreMonetizationRepository(
        db = firestore,
        userId = userId,
        okHttpClient = okHttpClient,
        auth = Firebase.auth,
        streamBackendBaseUrl = BuildConfig.STREAM_BACKEND_BASE_URL,
      ),
      adminRepository = adminRepository,
    )
  }
}
