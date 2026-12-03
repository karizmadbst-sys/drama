package com.example.data.firebase

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.example.BuildConfig
import com.example.data.media.BackendNotConfiguredException
import com.example.domain.model.AdRewardClaimResult
import com.example.domain.model.AdsConfig
import com.example.domain.model.CoinPackage
import com.example.domain.model.LocalizedText
import com.example.domain.model.MonetizationConfig
import com.example.domain.model.MonetizationMapper
import com.example.domain.model.PaymentCheckoutLaunchResult
import com.example.domain.model.PaymentProvider
import com.example.domain.model.PaymentSession
import com.example.domain.model.PaymentSessionKind
import com.example.domain.model.PaymentSessionStatus
import com.example.domain.model.PaymentVerificationResult
import com.example.domain.model.PromoClaimResult
import com.example.domain.model.SubscriptionPlanConfig
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.SubscriptionTier
import com.example.domain.model.UserSubscriptionRecord
import com.example.domain.repository.MonetizationRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class FirestoreMonetizationRepository(
  private val db: FirebaseFirestore,
  private val userId: String,
  private val okHttpClient: OkHttpClient,
  private val auth: FirebaseAuth = Firebase.auth,
  private val streamBackendBaseUrl: String = BuildConfig.STREAM_BACKEND_BASE_URL,
) : MonetizationRepository {

  private fun cleanBaseUrl(): String = streamBackendBaseUrl.trim().trimEnd('/')

  override fun observeMonetizationConfig(): Flow<MonetizationConfig> = flow {
    emitAll(
      db.collection("monetizationConfig").document("default")
        .snapshots()
        .map { snapshot ->
          val dto = snapshot.toObject(FirestoreMonetizationConfig::class.java)
          if (dto == null) {
            MonetizationConfig()
          } else {
            MonetizationConfig(
              currency = dto.currency.ifBlank { "MAD" },
              activePaymentProvider = PaymentProvider.fromWire(dto.activePaymentProvider),
              sandboxModeEnabled = dto.sandboxModeEnabled,
              plans = SubscriptionPlanConfig(
                monthlyPriceMad = dto.monthlyPriceMad.coerceAtLeast(1.0),
                monthlyDurationDays = dto.monthlyDurationDays.toInt().coerceAtLeast(1),
                monthlyActive = dto.monthlyActive,
                annualPriceMad = dto.annualPriceMad.coerceAtLeast(1.0),
                annualDurationDays = dto.annualDurationDays.toInt().coerceAtLeast(1),
                annualActive = dto.annualActive,
              ),
              ads = AdsConfig(
                adsEnabled = dto.adsEnabled,
                preRollEnabled = dto.preRollEnabled,
                interstitialEnabled = dto.interstitialEnabled,
                rewardedEnabled = dto.rewardedEnabled,
                preRollFrequency = dto.preRollFrequency.toInt().coerceAtLeast(1),
                interstitialFrequency = dto.interstitialFrequency.toInt().coerceAtLeast(1),
                rewardedCoinsAmount = dto.rewardedCoinsAmount.coerceAtLeast(1L),
                rewardedDailyLimit = dto.rewardedDailyLimit.toInt().coerceAtLeast(1),
                rewardedCooldownSeconds = dto.rewardedCooldownSeconds.toInt().coerceAtLeast(0),
                adMobRewardedUnitId = dto.adMobRewardedUnitId.ifBlank { AdsConfig().adMobRewardedUnitId },
                adMobInterstitialUnitId = dto.adMobInterstitialUnitId.ifBlank { AdsConfig().adMobInterstitialUnitId },
              ),
            )
          }
        }
        .catch { error ->
          if (error is CancellationException) throw error
          emit(MonetizationConfig())
        }
    )
  }

  override fun observeCoinPackages(): Flow<List<CoinPackage>> = flow {
    emitAll(
      db.collection("coinPackages")
        .snapshots()
        .map { snapshot ->
          val items = snapshot.toObjects(FirestoreCoinPackage::class.java)
            .filter { it.active }
            .map { dto ->
              CoinPackage(
                id = dto.id,
                title = LocalizedText(
                  darija = dto.titleDarija.ifBlank { dto.id },
                  arabic = dto.titleArabic.ifBlank { dto.titleDarija.ifBlank { dto.id } },
                  french = dto.titleFrench.ifBlank { dto.titleDarija.ifBlank { dto.id } },
                ),
                coins = dto.coins.coerceAtLeast(1L),
                bonusCoins = dto.bonusCoins.coerceAtLeast(0L),
                priceMad = dto.priceMad.coerceAtLeast(1.0),
                badge = dto.badge,
                active = dto.active,
                sortOrder = dto.sortOrder.toInt(),
              )
            }
            .sortedWith(compareBy<CoinPackage> { it.sortOrder }.thenBy { it.priceMad })
          if (items.isEmpty()) MonetizationMapper.defaultCoinPackages else items
        }
        .catch { error ->
          if (error is CancellationException) throw error
          emit(MonetizationMapper.defaultCoinPackages)
        }
    )
  }

  override fun observeSubscriptionHistory(): Flow<List<UserSubscriptionRecord>> = flow {
    if (userId.isBlank() || auth.currentUser?.uid != userId) {
      emit(emptyList())
      return@flow
    }
    emitAll(
      db.collection("users").document(userId).collection("subscriptions")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(FirestoreUserSubscription::class.java)
            .map { dto ->
              UserSubscriptionRecord(
                id = dto.id,
                planId = dto.planId,
                tier = SubscriptionTier.fromWire(dto.tier),
                status = SubscriptionStatus.fromWire(dto.status),
                provider = dto.provider,
                amountMad = dto.amountMad,
                startedAtMs = dto.startedAtMs,
                expiresAtMs = dto.expiresAtMs,
                autoRenew = dto.autoRenew,
              )
            }
            .sortedByDescending { it.startedAtMs }
        }
        .catch { error ->
          val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
          if (fe == null && error is CancellationException) throw error
          emit(emptyList())
        }
    )
  }

  override fun observePaymentSessions(): Flow<List<PaymentSession>> = flow {
    if (userId.isBlank() || auth.currentUser?.uid != userId) {
      emit(emptyList())
      return@flow
    }
    emitAll(
      db.collection("paymentSessions")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            FirestorePaymentSession::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).map { dto ->
            PaymentSession(
              id = dto.id,
              userId = dto.userId,
              kind = PaymentSessionKind.fromWire(dto.kind),
              itemId = dto.itemId,
              title = dto.title.ifBlank { dto.itemId },
              provider = PaymentProvider.fromWire(dto.provider),
              isSandbox = dto.isSandbox,
              amountMad = dto.amountMad,
              currency = dto.currency.ifBlank { "MAD" },
              coinsToCredit = dto.coinsToCredit,
              status = PaymentSessionStatus.fromWire(dto.status),
              providerReference = dto.providerReference,
              checkoutUrl = dto.checkoutUrl,
              createdAtEpochMs = dto.createdAt?.toDate()?.time ?: 0L,
            )
          }.sortedByDescending { it.createdAtEpochMs }
        }
        .catch { error ->
          if (error is CancellationException) throw error
          emit(emptyList())
        }
    )
  }

  private suspend fun postAuthed(endpoint: String, payload: JSONObject = JSONObject()): Result<JSONObject> {
    val base = cleanBaseUrl()
    if (base.isEmpty()) {
      return Result.failure(BackendNotConfiguredException())
    }
    return try {
      val currentUser = auth.currentUser ?: return Result.failure(IllegalStateException("UNAUTHORIZED"))
      check(currentUser.uid == userId) { "Signed-in user mismatch." }
      val token = currentUser.getIdToken(false).await().token
        ?: return Result.failure(IllegalStateException("MISSING_ID_TOKEN"))

      val request = Request.Builder()
        .url("$base/$endpoint")
        .header("Authorization", "Bearer $token")
        .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

      withContext(Dispatchers.IO) {
        okHttpClient.newCall(request).execute().use { response ->
          val raw = response.body?.string().orEmpty()
          val json = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
          if (!response.isSuccessful) {
            val code = json.optString("error").ifBlank { "HTTP ${response.code}" }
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

  override suspend fun createCheckoutSession(
    kind: PaymentSessionKind,
    itemId: String,
    provider: PaymentProvider,
    idempotencyKey: String,
  ): Result<PaymentCheckoutLaunchResult> {
    val payload = JSONObject()
      .put("kind", kind.wireValue)
      .put("itemId", itemId)
      .put("provider", provider.wireValue)
      .put("idempotencyKey", idempotencyKey)

    return postAuthed("createPaymentSession", payload).map { json ->
      PaymentCheckoutLaunchResult(
        sessionId = json.optString("sessionId"),
        provider = PaymentProvider.fromWire(json.optString("provider")),
        status = PaymentSessionStatus.fromWire(json.optString("status")),
        amountMad = json.optDouble("amountMad", 0.0),
        currency = json.optString("currency", "MAD"),
        checkoutUrl = json.optString("checkoutUrl"),
        returnDeepLink = json.optString("returnDeepLink"),
        isSandbox = json.optBoolean("isSandbox", false),
      )
    }
  }

  override suspend fun verifyPaymentSession(sessionId: String): Result<PaymentVerificationResult> {
    return postAuthed("verifyPayment", JSONObject().put("sessionId", sessionId)).map { json ->
      PaymentVerificationResult(
        sessionId = json.optString("sessionId", sessionId),
        alreadyProcessed = json.optBoolean("alreadyProcessed", false),
        status = PaymentSessionStatus.fromWire(json.optString("status")),
        rewardCoins = json.optLong("rewardCoins", 0L),
        subscriptionTier = SubscriptionTier.fromWire(json.optString("subscriptionTier")),
        subscriptionStatus = SubscriptionStatus.fromWire(json.optString("subscriptionStatus")),
        subscriptionExpiresAtMs = json.optLong("subscriptionExpiresAtMs", 0L),
      )
    }
  }

  override suspend fun refreshSubscriptionStatus(): Result<Unit> {
    return postAuthed("getSubscriptionStatus").map { }
  }

  override suspend fun manageSubscription(action: String): Result<Unit> {
    return postAuthed("manageSubscription", JSONObject().put("action", action)).map { }
  }

  override suspend fun claimPromoCode(code: String): Result<PromoClaimResult> {
    return postAuthed("claimPromoCode", JSONObject().put("code", code)).map { json ->
      PromoClaimResult(
        code = json.optString("code", code),
        bonusCoins = json.optLong("bonusCoins", 0L),
        rewardCoins = json.optLong("rewardCoins", 0L),
      )
    }
  }

  override suspend fun claimRewardedAdBonus(
    claimNonce: String,
    adUnitId: String,
  ): Result<AdRewardClaimResult> {
    val payload = JSONObject()
      .put("claimNonce", claimNonce)
      .put("adUnitId", adUnitId)
    return postAuthed("claimAdReward", payload).map { json ->
      AdRewardClaimResult(
        rewardCoins = json.optLong("rewardCoins", 0L),
        newBalance = json.optLong("newBalance", 0L),
        remainingToday = json.optInt("remainingToday", 0),
      )
    }
  }

  companion object {
    fun launchExternalCheckout(context: Context, checkoutUrl: String) {
      val uri = Uri.parse(checkoutUrl)
      runCatching {
        val customTabs = CustomTabsIntent.Builder()
          .setShowTitle(true)
          .build()
        customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        customTabs.launchUrl(context, uri)
      }.onFailure {
        val fallback = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(fallback)
      }
    }
  }
}
