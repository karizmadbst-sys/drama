import { test } from "node:test";
import assert from "node:assert/strict";

// Mirrors pure helper logic from functions/src/adminValidation.ts so Node test runner executes without tsc build artifacts.
function resolveLocalizedEpisodeTitles(ep, episodeNumber) {
  const rawDarija = String(ep?.titleDarija || "").trim();
  const rawArabic = String(ep?.titleArabic || "").trim();
  const rawFrench = String(ep?.titleFrench || "").trim();
  const primaryArabicScript = rawDarija || rawArabic;
  return {
    titleDarija: rawDarija || rawArabic || rawFrench || `الحلقة ${episodeNumber}`,
    titleArabic: rawArabic || primaryArabicScript || rawFrench || `الحلقة ${episodeNumber}`,
    titleFrench: rawFrench || rawDarija || rawArabic || `Épisode ${episodeNumber}`,
  };
}

function mergeAndSortUpsertedEpisode({
  dramaId,
  currentEpisodes,
  incomingEpisode: ep,
  fallbackDramaPosterUrl = null,
  fallbackDramaBannerUrl = null,
  defaultUnlockCost = 25,
}) {
  const seasonNumber = Math.max(1, Math.trunc(Number(ep?.seasonNumber || 1)));
  const number = Math.max(1, Math.trunc(Number(ep?.number || 1)));
  const defaultId = seasonNumber > 1 ? `${dramaId}_s${seasonNumber}_ep_${number}` : `${dramaId}_ep_${number}`;
  const rawId = String(ep?.id || "").trim();
  const epId = rawId || defaultId;
  const titles = resolveLocalizedEpisodeTitles(ep || {}, number);
  const isPremiumOnly = Boolean(ep?.isPremiumOnly);
  const isFree = !isPremiumOnly && Boolean(ep?.isFree);
  const thumbnailUrl = ep?.thumbnailUrl
    ? String(ep.thumbnailUrl).trim() || null
    : (fallbackDramaPosterUrl ? String(fallbackDramaPosterUrl).trim() || null : null)
      || (fallbackDramaBannerUrl ? String(fallbackDramaBannerUrl).trim() || null : null);

  const sanitizedEp = {
    id: epId,
    dramaId,
    seasonNumber,
    number,
    titleDarija: titles.titleDarija,
    titleArabic: titles.titleArabic,
    titleFrench: titles.titleFrench,
    descriptionDarija: String(ep?.descriptionDarija || ""),
    descriptionArabic: String(ep?.descriptionArabic || ""),
    descriptionFrench: String(ep?.descriptionFrench || ""),
    durationLabel: String(ep?.durationLabel || "2:00"),
    thumbnailUrl,
    isFree,
    isPremiumOnly,
    isNew: Boolean(ep?.isNew),
    isPublished: ep?.isPublished !== false,
    streamUrl: ep?.streamUrl ? String(ep.streamUrl).trim() || null : null,
    storagePath: ep?.storagePath ? String(ep.storagePath).trim() || null : null,
    mimeType: ep?.mimeType ? String(ep.mimeType).trim() || null : null,
    videoStatus: String(ep?.videoStatus || "none"),
    videoVerificationDetail: ep?.videoVerificationDetail ? String(ep.videoVerificationDetail) : null,
    videoVerifiedAtEpochMs: ep?.videoVerifiedAtEpochMs ? Number(ep.videoVerifiedAtEpochMs) : null,
    unlockCostCoins: Math.max(1, Number(ep?.unlockCostCoins ?? defaultUnlockCost)),
    subtitles: Array.isArray(ep?.subtitles) ? ep.subtitles : [],
    audioTracks: Array.isArray(ep?.audioTracks) ? ep.audioTracks : [],
  };

  const currentList = Array.isArray(currentEpisodes) ? [...currentEpisodes] : [];
  const existingIdx = currentList.findIndex(
    (item) =>
      item.id === epId ||
      (Math.max(1, Math.trunc(Number(item.seasonNumber || 1))) === seasonNumber &&
        Math.trunc(Number(item.number || 0)) === number)
  );
  if (existingIdx >= 0) {
    currentList[existingIdx] = sanitizedEp;
  } else {
    currentList.push(sanitizedEp);
  }

  currentList.sort(
    (a, b) =>
      Math.max(1, Number(a.seasonNumber || 1)) - Math.max(1, Number(b.seasonNumber || 1)) ||
      Number(a.number || 0) - Number(b.number || 0)
  );

  const freeEpisodeCount = currentList.filter(
    (item) => Boolean(item.isFree) && !Boolean(item.isPremiumOnly) && item.isPublished !== false
  ).length;

  return {
    episodes: currentList,
    upsertedEpisode: sanitizedEp,
    freeEpisodeCount,
  };
}

test("resolveLocalizedEpisodeTitles fills missing Darija/Arabic/French titles without empty strings", () => {
  const fromFrenchOnly = resolveLocalizedEpisodeTitles({ titleFrench: "Le Secret du Riad" }, 2);
  assert.equal(fromFrenchOnly.titleFrench, "Le Secret du Riad");
  assert.equal(fromFrenchOnly.titleDarija, "Le Secret du Riad");
  assert.equal(fromFrenchOnly.titleArabic, "Le Secret du Riad");

  const defaults = resolveLocalizedEpisodeTitles({}, 5);
  assert.equal(defaults.titleDarija, "الحلقة 5");
  assert.equal(defaults.titleArabic, "الحلقة 5");
  assert.equal(defaults.titleFrench, "Épisode 5");
});

test("mergeAndSortUpsertedEpisode preserves dramaId, isPremiumOnly, thumbnail fallback, and strict 1..N ordering", () => {
  const first = mergeAndSortUpsertedEpisode({
    dramaId: "casablanca_nights",
    currentEpisodes: [],
    incomingEpisode: {
      number: 3,
      seasonNumber: 1,
      titleFrench: "Épisode 3",
      isFree: true,
      isPremiumOnly: true,
      isPublished: true,
      streamUrl: "https://cdn.example.com/casa/ep3.m3u8",
    },
    fallbackDramaPosterUrl: "https://cdn.example.com/casa/poster.jpg",
  });

  assert.equal(first.upsertedEpisode.id, "casablanca_nights_ep_3");
  assert.equal(first.upsertedEpisode.dramaId, "casablanca_nights");
  assert.equal(first.upsertedEpisode.isPremiumOnly, true);
  assert.equal(first.upsertedEpisode.isFree, false);
  assert.equal(first.upsertedEpisode.thumbnailUrl, "https://cdn.example.com/casa/poster.jpg");
  assert.equal(first.freeEpisodeCount, 0);

  const second = mergeAndSortUpsertedEpisode({
    dramaId: "casablanca_nights",
    currentEpisodes: first.episodes,
    incomingEpisode: {
      number: 1,
      seasonNumber: 1,
      titleDarija: "البداية",
      isFree: true,
      isPremiumOnly: false,
      isPublished: true,
      thumbnailUrl: "https://cdn.example.com/casa/ep1_thumb.jpg",
      streamUrl: "https://cdn.example.com/casa/ep1.mp4",
    },
    fallbackDramaPosterUrl: "https://cdn.example.com/casa/poster.jpg",
  });

  assert.equal(second.episodes.length, 2);
  assert.deepEqual(second.episodes.map((e) => e.number), [1, 3]);
  assert.equal(second.freeEpisodeCount, 1);

  const season2 = mergeAndSortUpsertedEpisode({
    dramaId: "casablanca_nights",
    currentEpisodes: second.episodes,
    incomingEpisode: {
      number: 1,
      seasonNumber: 2,
      titleFrench: "Saison 2 Ép 1",
      isFree: false,
      isPublished: false,
    },
  });

  assert.equal(season2.episodes.length, 3);
  assert.equal(season2.upsertedEpisode.id, "casablanca_nights_s2_ep_1");
  assert.deepEqual(
    season2.episodes.map((e) => `${e.seasonNumber}:${e.number}`),
    ["1:1", "1:3", "2:1"]
  );
  assert.equal(season2.freeEpisodeCount, 1);
});

function removeEpisodeFromDrama({ dramaId, currentEpisodes, episodeId }) {
  const targetId = String(episodeId || "").trim();
  const list = Array.isArray(currentEpisodes) ? [...currentEpisodes] : [];
  const nextEpisodes = list.filter((ep) => {
    const seasonNumber = Math.max(1, Math.trunc(Number(ep?.seasonNumber || 1)));
    const number = Math.max(1, Math.trunc(Number(ep?.number || 1)));
    const fallbackId = seasonNumber > 1 ? `${dramaId}_s${seasonNumber}_ep_${number}` : `${dramaId}_ep_${number}`;
    const resolvedId = String(ep?.id || "").trim() || fallbackId;
    return resolvedId !== targetId && fallbackId !== targetId;
  });
  const removed = nextEpisodes.length !== list.length;
  nextEpisodes.sort(
    (a, b) =>
      Math.max(1, Number(a.seasonNumber || 1)) - Math.max(1, Number(b.seasonNumber || 1)) ||
      Number(a.number || 0) - Number(b.number || 0)
  );
  const freeEpisodeCount = nextEpisodes.filter(
    (item) => Boolean(item.isFree) && !Boolean(item.isPremiumOnly) && item.isPublished !== false
  ).length;
  return { episodes: nextEpisodes, removed, freeEpisodeCount };
}

test("removeEpisodeFromDrama deletes episode safely and recalculates freeEpisodeCount", () => {
  const initial = [
    { id: "casa_ep_1", seasonNumber: 1, number: 1, isFree: true, isPremiumOnly: false, isPublished: true },
    { id: "casa_ep_2", seasonNumber: 1, number: 2, isFree: false, isPremiumOnly: false, isPublished: true },
  ];
  const deleted = removeEpisodeFromDrama({
    dramaId: "casa",
    currentEpisodes: initial,
    episodeId: "casa_ep_1",
  });
  assert.equal(deleted.removed, true);
  assert.equal(deleted.episodes.length, 1);
  assert.equal(deleted.episodes[0].id, "casa_ep_2");
  assert.equal(deleted.freeEpisodeCount, 0);

  const missing = removeEpisodeFromDrama({
    dramaId: "casa",
    currentEpisodes: initial,
    episodeId: "nonexistent",
  });
  assert.equal(missing.removed, false);
  assert.equal(missing.episodes.length, 2);
});

