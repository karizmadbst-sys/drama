package com.example.core.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.domain.model.DramaCategory
import com.example.domain.model.DramaOriginFormat
import com.example.domain.model.DramaPublishStatus
import com.example.domain.model.VideoProcessingStatus

data class AppStrings(
  val brandName: String,
  val brandTagline: String,
  // Bottom Nav
  val navHome: String,
  val navDiscover: String,
  val navLibrary: String,
  val navRewards: String,
  val navProfile: String,
  // Home sections
  val featuredBadge: String,
  val watchNow: String,
  val detailsLabel: String,
  val sectionContinueWatching: String,
  val sectionTrending: String,
  val sectionMoroccanExclusives: String,
  val sectionInternationalDarija: String,
  val sectionCategories: String,
  val sectionRecentEpisodes: String,
  val sectionMostPopular: String,
  val seeAll: String,
  val newEpisodeBadge: String,
  val episodesShort: (Int) -> String,
  val episodeLabel: (Int) -> String,
  val episodeShortPrefix: (Int) -> String,
  // Categories
  val allCategories: String,
  val categoryRomance: String,
  val categoryAction: String,
  val categoryComedy: String,
  val categoryThriller: String,
  val categoryHorror: String,
  // Origin / Format badges
  val originMoroccanExclusive: String,
  val originDubbedDarija: String,
  val originSubtitledDarija: String,
  // Discover
  val discoverTitle: String,
  val searchHint: String,
  val filterAllFormats: String,
  val noSearchResultsTitle: String,
  val noSearchResultsSubtitle: String,
  val emptyCatalogTitle: String,
  val emptyCatalogSubtitle: String,
  val freeAccessSupportedByAdsBadge: String,
  // Drama Details
  val playEpisodeCta: (Int) -> String,
  val resumeEpisodeCta: (Int) -> String,
  val addFavorite: String,
  val removeFavorite: String,
  val episodesHeader: String,
  val emptyEpisodesNotice: String,
  val freeEpisodesSummary: (Int, Int) -> String,
  val badgeFree: String,
  val badgeLocked: String,
  val lockedEpisodeTitle: String,
  val lockedEpisodeMessage: String,
  val previewPlayerTitle: String,
  val previewPlayerNotice: String,
  val previewPlayerNextNotice: String,
  val closeLabel: String,
  val backContentDescription: String,
  // Library
  val libraryTitle: String,
  val libraryTabFavorites: String,
  val libraryTabHistory: String,
  val emptyFavoritesTitle: String,
  val emptyFavoritesSubtitle: String,
  val emptyHistoryTitle: String,
  val emptyHistorySubtitle: String,
  val exploreCatalogCta: String,
  // Rewards
  val rewardsTitle: String,
  val rewardsSubtitle: String,
  val rewardsPreviewBannerTitle: String,
  val rewardsPreviewBannerBody: String,
  val rewardsDailyCheckInTitle: String,
  val rewardsDailyCheckInSubtitle: String,
  val rewardsDayLabel: (Int) -> String,
  val rewardsHowItWorksTitle: String,
  val rewardsRule1: String,
  val rewardsRule2: String,
  val rewardsRule3: String,
  val rewardsNoPaymentsNotice: String,
  // Profile & Settings
  val profileTitle: String,
  val guestModeBadge: String,
  val guestProfileTitle: String,
  val guestProfileSubtitle: String,
  val authReadyHint: String,
  val settingsSectionTitle: String,
  val languageSettingTitle: String,
  val languageSettingSubtitle: String,
  val autoPlaySettingTitle: String,
  val autoPlaySettingSubtitle: String,
  val subtitlesSettingTitle: String,
  val subtitlesSettingSubtitle: String,
  val integrationSectionTitle: String,
  val serviceFirebaseAuth: String,
  val serviceFirestore: String,
  val serviceVideoStorage: String,
  val statusIntegrationReady: String,
  val demoDataDisclaimer: String,
  val viewsLabel: (String) -> String,
  // Phase 2: Firebase Auth & Firestore Sync
  val authGateTitle: String,
  val authGateSubtitle: String,
  val signInWithGoogle: String,
  val signingInProgress: String,
  val authErrorGeneric: String,
  val authErrorCancelled: String,
  val authErrorNetwork: String,
  val authErrorConfig: String,
  val emailAuthConsoleNoticeTitle: String,
  val emailAuthConsoleNoticeBody: String,
  val signOutButton: String,
  val signedInBadge: String,
  val cloudSyncActiveLabel: String,
  val serviceConnectedLabel: String,
  val servicePendingSetupLabel: String,
  val firestoreLoadingLabel: String,
  val firestoreErrorTitle: String,
  val retryLabel: String,
  val rewardBalanceLabel: String,
  val rewardCoinsUnit: String,
  val watchedBadge: String,
  val catalogRemoteLabel: String,
  val catalogFallbackLabel: String,
  // Phase 3: Real Video Player, Subtitles/Audio & Server-Verified Unlocks
  val playerBufferingLabel: String,
  val playerResolvingStreamLabel: String,
  val playerSpeedLabel: String,
  val playerAudioAndSubtitlesTitle: String,
  val playerAudioTracksSection: String,
  val playerSubtitlesSection: String,
  val playerSubtitlesOff: String,
  val playerNoAudioTracksAvailable: String,
  val playerNoSubtitlesAvailable: String,
  val playerSubtitleSyncLabel: String,
  val playerEpisodesTitle: String,
  val playerFullscreenEnter: String,
  val playerFullscreenExit: String,
  val playerVolumeLabel: String,
  val playerBrightnessLabel: String,
  val playerBackgroundPlaybackLabel: String,
  val playerNextEpisodeCountdown: (Int, Int) -> String,
  val playerPlayNow: String,
  val playerCancelAutoPlay: String,
  val playerNextEpisodeLabel: String,
  val playerPreviousEpisodeLabel: String,
  val playerResizeFit: String,
  val playerResizeFill: String,
  val playerAdaptiveBitrateLabel: String,
  val playerErrorTitle: String,
  val playerErrorNoStreamConfigured: String,
  val playerErrorStorageNotUploaded: String,
  val playerErrorNetwork: String,
  val playerErrorUnauthorized: String,
  val playerErrorGeneric: String,
  val badgeUnlocked: String,
  val unlockCostLabel: (Long) -> String,
  val unlockWithCoinsButton: (Long) -> String,
  val unlockingInProgress: String,
  val unlockBackendRequiredNotice: String,
  val unlockInsufficientCoinsError: String,
  val claimDailyCheckInCta: String,
  val claimDailyAlreadyClaimed: String,
  val rewardTransactionsTitle: String,
  // Phase 4: Developer Admin Dashboard (nested to stay safely under the 255-param JVM constructor limit)
  val admin: AdminStrings,
  // Phase 5: APK-Only Monetization, External Moroccan Payments & Ads
  val monetization: MonetizationStrings,
  // Phase 6: Optional Google Sign-In & Local Guest Persistence
  val guestAuth: GuestAuthStrings,
) {
  val adminEntryTitle: String get() = admin.adminEntryTitle
  val adminEntrySubtitle: String get() = admin.adminEntrySubtitle
  val adminOpenDashboardCta: String get() = admin.adminOpenDashboardCta
  val adminRefreshClaimsCta: String get() = admin.adminRefreshClaimsCta
  val adminAccessDeniedTitle: String get() = admin.adminAccessDeniedTitle
  val adminAccessDeniedBody: String get() = admin.adminAccessDeniedBody
  val adminTabAnalytics: String get() = admin.adminTabAnalytics
  val adminTabDramas: String get() = admin.adminTabDramas
  val adminTabEpisodes: String get() = admin.adminTabEpisodes
  val adminTabRewards: String get() = admin.adminTabRewards
  val adminTabUsers: String get() = admin.adminTabUsers
  val adminMetricTotalUsers: String get() = admin.adminMetricTotalUsers
  val adminMetricActiveUsers: String get() = admin.adminMetricActiveUsers
  val adminMetricSuspendedUsers: String get() = admin.adminMetricSuspendedUsers
  val adminMetricTotalDramas: String get() = admin.adminMetricTotalDramas
  val adminMetricPublishedDramas: String get() = admin.adminMetricPublishedDramas
  val adminMetricTotalEpisodes: String get() = admin.adminMetricTotalEpisodes
  val adminMetricWatchEvents: String get() = admin.adminMetricWatchEvents
  val adminMetricCompletedEpisodes: String get() = admin.adminMetricCompletedEpisodes
  val adminMetricRewardsEarned: String get() = admin.adminMetricRewardsEarned
  val adminMetricRewardsSpent: String get() = admin.adminMetricRewardsSpent
  val adminTopDramasTitle: String get() = admin.adminTopDramasTitle
  val adminTopEpisodesTitle: String get() = admin.adminTopEpisodesTitle
  val adminNoAnalyticsData: String get() = admin.adminNoAnalyticsData
  val adminSearchHint: String get() = admin.adminSearchHint
  val adminFilterAllStatuses: String get() = admin.adminFilterAllStatuses
  val adminStatusDraft: String get() = admin.adminStatusDraft
  val adminStatusPublished: String get() = admin.adminStatusPublished
  val adminStatusArchived: String get() = admin.adminStatusArchived
  val adminSortTitle: String get() = admin.adminSortTitle
  val adminSortNewest: String get() = admin.adminSortNewest
  val adminSortRating: String get() = admin.adminSortRating
  val adminCreateDramaCta: String get() = admin.adminCreateDramaCta
  val adminEditDramaTitle: String get() = admin.adminEditDramaTitle
  val adminNewDramaTitle: String get() = admin.adminNewDramaTitle
  val adminFieldIdSlug: String get() = admin.adminFieldIdSlug
  val adminFieldTitleDarija: String get() = admin.adminFieldTitleDarija
  val adminFieldTitleArabic: String get() = admin.adminFieldTitleArabic
  val adminFieldTitleFrench: String get() = admin.adminFieldTitleFrench
  val adminFieldSynopsisDarija: String get() = admin.adminFieldSynopsisDarija
  val adminFieldSynopsisArabic: String get() = admin.adminFieldSynopsisArabic
  val adminFieldSynopsisFrench: String get() = admin.adminFieldSynopsisFrench
  val adminFieldCountryOrigin: String get() = admin.adminFieldCountryOrigin
  val adminFieldCategory: String get() = admin.adminFieldCategory
  val adminFieldOriginFormat: String get() = admin.adminFieldOriginFormat
  val adminFieldReleaseYear: String get() = admin.adminFieldReleaseYear
  val adminFieldFreeCount: String get() = admin.adminFieldFreeCount
  val adminFieldFeaturedToggle: String get() = admin.adminFieldFeaturedToggle
  val adminFieldTrendingToggle: String get() = admin.adminFieldTrendingToggle
  val adminFieldPopularToggle: String get() = admin.adminFieldPopularToggle
  val adminUploadPosterCta: String get() = admin.adminUploadPosterCta
  val adminUploadBannerCta: String get() = admin.adminUploadBannerCta
  val adminSaveDramaCta: String get() = admin.adminSaveDramaCta
  val adminPublishCta: String get() = admin.adminPublishCta
  val adminUnpublishCta: String get() = admin.adminUnpublishCta
  val adminArchiveCta: String get() = admin.adminArchiveCta
  val adminDeleteCta: String get() = admin.adminDeleteCta
  val adminConfirmDeleteTitle: String get() = admin.adminConfirmDeleteTitle
  val adminConfirmDeleteBody: String get() = admin.adminConfirmDeleteBody
  val adminSelectDramaPrompt: String get() = admin.adminSelectDramaPrompt
  val adminCreateEpisodeCta: String get() = admin.adminCreateEpisodeCta
  val adminEditEpisodeTitle: String get() = admin.adminEditEpisodeTitle
  val adminFieldSeasonNumber: String get() = admin.adminFieldSeasonNumber
  val adminFieldEpisodeNumber: String get() = admin.adminFieldEpisodeNumber
  val adminFieldDuration: String get() = admin.adminFieldDuration
  val adminFieldCoinPrice: String get() = admin.adminFieldCoinPrice
  val adminFieldIsFreeToggle: String get() = admin.adminFieldIsFreeToggle
  val adminFieldIsPublishedToggle: String get() = admin.adminFieldIsPublishedToggle
  val adminFieldStreamUrl: String get() = admin.adminFieldStreamUrl
  val adminUploadThumbnailCta: String get() = admin.adminUploadThumbnailCta
  val adminUploadVideoCta: String get() = admin.adminUploadVideoCta
  val adminVerifyVideoCta: String get() = admin.adminVerifyVideoCta
  val adminVideoStatusLabel: String get() = admin.adminVideoStatusLabel
  val adminVideoStatusNone: String get() = admin.adminVideoStatusNone
  val adminVideoStatusUploading: String get() = admin.adminVideoStatusUploading
  val adminVideoStatusPending: String get() = admin.adminVideoStatusPending
  val adminVideoStatusReady: String get() = admin.adminVideoStatusReady
  val adminVideoStatusFailed: String get() = admin.adminVideoStatusFailed
  val adminSubtitlesManagerTitle: String get() = admin.adminSubtitlesManagerTitle
  val adminUploadSubtitleCta: String get() = admin.adminUploadSubtitleCta
  val adminPreviewSubtitleCta: String get() = admin.adminPreviewSubtitleCta
  val adminDeleteTrackCta: String get() = admin.adminDeleteTrackCta
  val adminAudioManagerTitle: String get() = admin.adminAudioManagerTitle
  val adminAddAudioTrackCta: String get() = admin.adminAddAudioTrackCta
  val adminMoveUpCta: String get() = admin.adminMoveUpCta
  val adminMoveDownCta: String get() = admin.adminMoveDownCta
  val adminSaveEpisodeCta: String get() = admin.adminSaveEpisodeCta
  val adminEpisodesManagementTitle: String get() = admin.adminEpisodesManagementTitle
  val adminEpisodesManagementSubtitle: String get() = admin.adminEpisodesManagementSubtitle
  val adminSaveAsDraftCta: String get() = admin.adminSaveAsDraftCta
  val adminPublishEpisodeCta: String get() = admin.adminPublishEpisodeCta
  val adminUploadCompleteLabel: String get() = admin.adminUploadCompleteLabel
  val adminUploadFailedLabel: String get() = admin.adminUploadFailedLabel
  val adminConfirmDeleteEpisodeBody: String get() = admin.adminConfirmDeleteEpisodeBody
  val adminUploadingProgress: (Int) -> String get() = admin.adminUploadingProgress
  val adminSubtitleValidBadge: (String, Int) -> String get() = admin.adminSubtitleValidBadge
  val adminSubtitleInvalidError: String get() = admin.adminSubtitleInvalidError
  val adminDailyRewardAmountLabel: String get() = admin.adminDailyRewardAmountLabel
  val adminDefaultUnlockCostLabel: String get() = admin.adminDefaultUnlockCostLabel
  val adminSaveRewardConfigCta: String get() = admin.adminSaveRewardConfigCta
  val adminCampaignsTitle: String get() = admin.adminCampaignsTitle
  val adminAddCampaignCta: String get() = admin.adminAddCampaignCta
  val adminCampaignCodeLabel: String get() = admin.adminCampaignCodeLabel
  val adminCampaignBonusLabel: String get() = admin.adminCampaignBonusLabel
  val adminCampaignActiveToggle: String get() = admin.adminCampaignActiveToggle
  val adminGrantCoinsTitle: String get() = admin.adminGrantCoinsTitle
  val adminGrantCoinsDeltaLabel: String get() = admin.adminGrantCoinsDeltaLabel
  val adminGrantCoinsReasonLabel: String get() = admin.adminGrantCoinsReasonLabel
  val adminGrantCoinsCta: String get() = admin.adminGrantCoinsCta
  val adminRecentTransactionsTitle: String get() = admin.adminRecentTransactionsTitle
  val adminUsersSearchHint: String get() = admin.adminUsersSearchHint
  val adminUserStatusActive: String get() = admin.adminUserStatusActive
  val adminUserStatusSuspended: String get() = admin.adminUserStatusSuspended
  val adminSuspendUserCta: String get() = admin.adminSuspendUserCta
  val adminReactivateUserCta: String get() = admin.adminReactivateUserCta
  val adminViewActivityCta: String get() = admin.adminViewActivityCta
  val adminUserActivityTitle: String get() = admin.adminUserActivityTitle
  val adminPaginationLabel: (Int, Int) -> String get() = admin.adminPaginationLabel
  val adminPrevPageCta: String get() = admin.adminPrevPageCta
  val adminNextPageCta: String get() = admin.adminNextPageCta
  val adminBackendRequiredWarning: String get() = admin.adminBackendRequiredWarning
  val adminActionSuccessMessage: String get() = admin.adminActionSuccessMessage
  val adminPreviewVideoCta: String get() = admin.adminPreviewVideoCta
  val adminVideoPreviewTitle: String get() = admin.adminVideoPreviewTitle

  fun categoryName(category: DramaCategory): String = when (category) {
    DramaCategory.ROMANCE -> categoryRomance
    DramaCategory.ACTION -> categoryAction
    DramaCategory.COMEDY -> categoryComedy
    DramaCategory.THRILLER -> categoryThriller
    DramaCategory.HORROR -> categoryHorror
  }

  fun originLabel(format: DramaOriginFormat): String = when (format) {
    DramaOriginFormat.MOROCCAN_EXCLUSIVE -> originMoroccanExclusive
    DramaOriginFormat.INTERNATIONAL_DUBBED_DARIJA -> originDubbedDarija
    DramaOriginFormat.INTERNATIONAL_SUBTITLED_DARIJA -> originSubtitledDarija
  }

  fun publishStatusLabel(status: DramaPublishStatus): String = when (status) {
    DramaPublishStatus.DRAFT -> adminStatusDraft
    DramaPublishStatus.PUBLISHED -> adminStatusPublished
    DramaPublishStatus.ARCHIVED -> adminStatusArchived
  }

  fun videoStatusLabel(status: VideoProcessingStatus): String = when (status) {
    VideoProcessingStatus.NONE -> adminVideoStatusNone
    VideoProcessingStatus.UPLOADING -> adminVideoStatusUploading
    VideoProcessingStatus.PENDING_VERIFICATION -> adminVideoStatusPending
    VideoProcessingStatus.VERIFIED_READY -> adminVideoStatusReady
    VideoProcessingStatus.VERIFICATION_FAILED -> adminVideoStatusFailed
  }
}

data class AdminStrings(
  val adminEntryTitle: String,
  val adminEntrySubtitle: String,
  val adminOpenDashboardCta: String,
  val adminRefreshClaimsCta: String,
  val adminAccessDeniedTitle: String,
  val adminAccessDeniedBody: String,
  val adminTabAnalytics: String,
  val adminTabDramas: String,
  val adminTabEpisodes: String,
  val adminTabRewards: String,
  val adminTabUsers: String,
  val adminMetricTotalUsers: String,
  val adminMetricActiveUsers: String,
  val adminMetricSuspendedUsers: String,
  val adminMetricTotalDramas: String,
  val adminMetricPublishedDramas: String,
  val adminMetricTotalEpisodes: String,
  val adminMetricWatchEvents: String,
  val adminMetricCompletedEpisodes: String,
  val adminMetricRewardsEarned: String,
  val adminMetricRewardsSpent: String,
  val adminTopDramasTitle: String,
  val adminTopEpisodesTitle: String,
  val adminNoAnalyticsData: String,
  val adminSearchHint: String,
  val adminFilterAllStatuses: String,
  val adminStatusDraft: String,
  val adminStatusPublished: String,
  val adminStatusArchived: String,
  val adminSortTitle: String,
  val adminSortNewest: String,
  val adminSortRating: String,
  val adminCreateDramaCta: String,
  val adminEditDramaTitle: String,
  val adminNewDramaTitle: String,
  val adminFieldIdSlug: String,
  val adminFieldTitleDarija: String,
  val adminFieldTitleArabic: String,
  val adminFieldTitleFrench: String,
  val adminFieldSynopsisDarija: String,
  val adminFieldSynopsisArabic: String,
  val adminFieldSynopsisFrench: String,
  val adminFieldCountryOrigin: String,
  val adminFieldCategory: String,
  val adminFieldOriginFormat: String,
  val adminFieldReleaseYear: String,
  val adminFieldFreeCount: String,
  val adminFieldFeaturedToggle: String,
  val adminFieldTrendingToggle: String,
  val adminFieldPopularToggle: String,
  val adminUploadPosterCta: String,
  val adminUploadBannerCta: String,
  val adminSaveDramaCta: String,
  val adminPublishCta: String,
  val adminUnpublishCta: String,
  val adminArchiveCta: String,
  val adminDeleteCta: String,
  val adminConfirmDeleteTitle: String,
  val adminConfirmDeleteBody: String,
  val adminSelectDramaPrompt: String,
  val adminCreateEpisodeCta: String,
  val adminEditEpisodeTitle: String,
  val adminFieldSeasonNumber: String,
  val adminFieldEpisodeNumber: String,
  val adminFieldDuration: String,
  val adminFieldCoinPrice: String,
  val adminFieldIsFreeToggle: String,
  val adminFieldIsPublishedToggle: String,
  val adminFieldStreamUrl: String,
  val adminUploadThumbnailCta: String,
  val adminUploadVideoCta: String,
  val adminVerifyVideoCta: String,
  val adminVideoStatusLabel: String,
  val adminVideoStatusNone: String,
  val adminVideoStatusUploading: String,
  val adminVideoStatusPending: String,
  val adminVideoStatusReady: String,
  val adminVideoStatusFailed: String,
  val adminSubtitlesManagerTitle: String,
  val adminUploadSubtitleCta: String,
  val adminPreviewSubtitleCta: String,
  val adminDeleteTrackCta: String,
  val adminAudioManagerTitle: String,
  val adminAddAudioTrackCta: String,
  val adminMoveUpCta: String,
  val adminMoveDownCta: String,
  val adminSaveEpisodeCta: String,
  val adminEpisodesManagementTitle: String,
  val adminEpisodesManagementSubtitle: String,
  val adminSaveAsDraftCta: String,
  val adminPublishEpisodeCta: String,
  val adminUploadCompleteLabel: String,
  val adminUploadFailedLabel: String,
  val adminConfirmDeleteEpisodeBody: String,
  val adminUploadingProgress: (Int) -> String,
  val adminSubtitleValidBadge: (String, Int) -> String,
  val adminSubtitleInvalidError: String,
  val adminDailyRewardAmountLabel: String,
  val adminDefaultUnlockCostLabel: String,
  val adminSaveRewardConfigCta: String,
  val adminCampaignsTitle: String,
  val adminAddCampaignCta: String,
  val adminCampaignCodeLabel: String,
  val adminCampaignBonusLabel: String,
  val adminCampaignActiveToggle: String,
  val adminGrantCoinsTitle: String,
  val adminGrantCoinsDeltaLabel: String,
  val adminGrantCoinsReasonLabel: String,
  val adminGrantCoinsCta: String,
  val adminRecentTransactionsTitle: String,
  val adminUsersSearchHint: String,
  val adminUserStatusActive: String,
  val adminUserStatusSuspended: String,
  val adminSuspendUserCta: String,
  val adminReactivateUserCta: String,
  val adminViewActivityCta: String,
  val adminUserActivityTitle: String,
  val adminPaginationLabel: (Int, Int) -> String,
  val adminPrevPageCta: String,
  val adminNextPageCta: String,
  val adminBackendRequiredWarning: String,
  val adminActionSuccessMessage: String,
  val adminSelectVideoGalleryCta: String,
  val adminSupportedVideoFormatsHint: String,
  val adminCancelUploadCta: String,
  val adminRetryUploadCta: String,
  val adminUploadCancelledLabel: String,
  val adminUnsupportedVideoFormatError: String,
  val adminVideoTooLargeError: String,
  val adminVideoRequiredToPublishError: String,
  val adminTargetDramaLabel: String,
  val adminEpisodeLanguageLabel: String,
  val adminOptionalExternalUrlToggle: String,
  val adminDuplicateEpisodeWarning: String,
  val adminStoragePathSavedLabel: String,
  val adminPreviewVideoCta: String,
  val adminVideoPreviewTitle: String,
)

data class MonetizationStrings(
  val membershipTitle: String,
  val tierFreeLabel: String,
  val tierMonthlyLabel: String,
  val tierAnnualLabel: String,
  val statusActiveLabel: String,
  val statusCancelledLabel: String,
  val statusExpiredLabel: String,
  val statusRefundedLabel: String,
  val statusNoneLabel: String,
  val adFreeBenefitLabel: String,
  val unlimitedAccessBenefitLabel: String,
  val subscribeMonthlyCta: (String) -> String,
  val subscribeAnnualCta: (String) -> String,
  val annualSavingsBadge: String,
  val expiresOnLabel: (String) -> String,
  val cancelAutoRenewCta: String,
  val enableAutoRenewCta: String,
  val subscriptionHistoryTitle: String,
  val premiumActiveBadge: String,
  val apkDistributionNoticeTitle: String,
  val apkDistributionNoticeBody: String,
  val paymentProviderTitle: String,
  val providerPayzoneLabel: String,
  val providerCmiLabel: String,
  val providerSandboxLabel: String,
  val sandboxBadgeLabel: String,
  val coinPackagesTitle: String,
  val coinPackageBonusLabel: (Long) -> String,
  val buyCoinsCta: (String) -> String,
  val checkoutOpeningLabel: String,
  val pendingCheckoutTitle: String,
  val verifyPaymentCta: String,
  val reopenCheckoutCta: String,
  val paymentVerifiedSuccess: String,
  val paymentFailedNotice: String,
  val paymentPendingNotice: String,
  val paymentHistoryTitle: String,
  val promoCodeTitle: String,
  val promoCodeHint: String,
  val redeemPromoCta: String,
  val promoClaimedSuccess: (Long) -> String,
  val promoClaimError: String,
  val rewardedAdTitle: String,
  val rewardedAdSubtitle: (Long) -> String,
  val watchRewardedAdCta: String,
  val rewardedAdEarned: (Long) -> String,
  val rewardedAdLoadingOrFailed: String,
  val goToWalletCta: String,
  val badgePremiumOnly: String,
  val adminTabMonetization: String,
  val adminRevenueTitle: String,
  val adminGrossMadLabel: String,
  val adminNetMadLabel: String,
  val adminRefundedMadLabel: String,
  val adminActiveSubsLabel: String,
  val adminPlansConfigTitle: String,
  val adminMonthlyPriceMadLabel: String,
  val adminAnnualPriceMadLabel: String,
  val adminActiveProviderLabel: String,
  val adminSandboxToggleLabel: String,
  val adminSavePlansCta: String,
  val adminCoinPackagesTitle: String,
  val adminAddPackageCta: String,
  val adminPackagePriceMadLabel: String,
  val adminPackageCoinsLabel: String,
  val adminPackageBonusLabel: String,
  val adminAdsConfigTitle: String,
  val adminAdsEnabledToggle: String,
  val adminPreRollToggle: String,
  val adminInterstitialToggle: String,
  val adminRewardedToggle: String,
  val adminPreRollFreqLabel: String,
  val adminInterstitialFreqLabel: String,
  val adminRewardedCoinsLabel: String,
  val adminRewardedDailyCapLabel: String,
  val adminRewardedCooldownLabel: String,
  val adminSaveAdsCta: String,
  val adminSubscribersTitle: String,
  val adminGrantMonthlyCta: String,
  val adminGrantAnnualCta: String,
  val adminRevokeSubCta: String,
  val adminPaymentSessionsTitle: String,
  val adminRefundCta: String,
  val adminConfirmRefundTitle: String,
  val adminConfirmRefundBody: (String, String) -> String,
  val adminEpisodePremiumOnlyToggle: String,
  val adminInterstitialUnitIdLabel: String,
)

data class GuestAuthStrings(
  val connectGoogleAccountCta: String,
  val disconnectAccountButton: String,
  val guestLocalSavedSummary: (Int, Int) -> String,
  val guestLocalSyncLabel: String,
  val guestContinueWithoutAccountHint: String,
  val guestMergeDialogTitle: String,
  val guestMergeDialogBody: (Int, Int) -> String,
  val guestMergeConfirmCta: String,
  val guestMergeSkipCta: String,
  val guestMergeInProgress: String,
  val guestMergeSuccessMessage: String,
  val guestMergeErrorMessage: String,
)

val LocalAppStrings = staticCompositionLocalOf { DarijaStrings }

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
  AppLanguage.DARIJA -> DarijaStrings
  AppLanguage.ARABIC -> ArabicStrings
  AppLanguage.FRENCH -> FrenchStrings
}
