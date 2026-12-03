"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.isAdminClaims = isAdminClaims;
exports.parseAdminAllowlist = parseAdminAllowlist;
exports.isConfiguredAdminCaller = isConfiguredAdminCaller;
exports.isValidDocumentId = isValidDocumentId;
exports.sanitizeStoragePath = sanitizeStoragePath;
exports.isBlockedHostOrIp = isBlockedHostOrIp;
exports.isSafeHttpsStreamUrl = isSafeHttpsStreamUrl;
exports.canUserWatchDrama = canUserWatchDrama;
exports.resolveLocalizedEpisodeTitles = resolveLocalizedEpisodeTitles;
exports.mergeAndSortUpsertedEpisode = mergeAndSortUpsertedEpisode;
exports.removeEpisodeFromDrama = removeEpisodeFromDrama;
exports.computeAdminAnalytics = computeAdminAnalytics;
function isAdminClaims(decoded) {
    return decoded?.admin === true;
}
function parseAdminAllowlist(rawEmails, rawUids) {
    const emails = new Set(String(rawEmails || "")
        .split(",")
        .map((s) => s.trim().toLowerCase())
        .filter(Boolean));
    const uids = new Set(String(rawUids || "")
        .split(",")
        .map((s) => s.trim())
        .filter(Boolean));
    return { emails, uids };
}
function isConfiguredAdminCaller(decoded, allowlist) {
    if (!decoded)
        return false;
    const uid = typeof decoded.uid === "string" ? decoded.uid.trim() : "";
    if (uid && allowlist.uids.has(uid)) {
        return true;
    }
    const email = typeof decoded.email === "string" ? decoded.email.trim().toLowerCase() : "";
    const emailVerified = decoded.email_verified === true;
    return Boolean(email && emailVerified && allowlist.emails.has(email));
}
function isValidDocumentId(id) {
    return typeof id === "string" && id.length >= 1 && id.length <= 128 && /^[a-zA-Z0-9_-]+$/.test(id);
}
function sanitizeStoragePath(rawPath) {
    const trimmed = String(rawPath || "").trim();
    if (!trimmed)
        return null;
    const withoutBucket = trimmed.replace(/^gs:\/\/[^/]+\//i, "").replace(/^\/+/, "");
    if (!withoutBucket || withoutBucket.includes("..") || withoutBucket.includes("\0")) {
        return null;
    }
    return withoutBucket;
}
function isBlockedHostOrIp(hostname) {
    const host = hostname.trim().toLowerCase().replace(/^\[|\]$/g, "");
    if (!host)
        return true;
    if (host === "localhost" ||
        host === "0.0.0.0" ||
        host === "::1" ||
        host.endsWith(".localhost") ||
        host.endsWith(".local") ||
        host.endsWith(".internal") ||
        host === "metadata.google.internal") {
        return true;
    }
    if (/^127\./.test(host) || /^10\./.test(host) || /^169\.254\./.test(host) || /^192\.168\./.test(host)) {
        return true;
    }
    const match172 = host.match(/^172\.(\d+)\./);
    if (match172) {
        const second = Number(match172[1]);
        if (second >= 16 && second <= 31)
            return true;
    }
    if (/^fc00:|^fd00:|^fe80:/i.test(host)) {
        return true;
    }
    return false;
}
function isSafeHttpsStreamUrl(rawUrl) {
    try {
        const parsed = new URL(rawUrl.trim());
        if (parsed.protocol !== "https:")
            return false;
        if (isBlockedHostOrIp(parsed.hostname))
            return false;
        return true;
    }
    catch {
        return false;
    }
}
function canUserWatchDrama(dramaPublishStatus, episodeIsPublished, callerIsAdmin) {
    if (callerIsAdmin)
        return true;
    const normalizedDramaStatus = typeof dramaPublishStatus === "string" ? dramaPublishStatus : "published";
    if (normalizedDramaStatus !== "published")
        return false;
    if (episodeIsPublished === false)
        return false;
    return true;
}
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
function mergeAndSortUpsertedEpisode(params) {
    const { dramaId, currentEpisodes, incomingEpisode: ep, fallbackDramaPosterUrl = null, fallbackDramaBannerUrl = null, defaultUnlockCost = 25, } = params;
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
    const existingIdx = currentList.findIndex((item) => item.id === epId ||
        (Math.max(1, Math.trunc(Number(item.seasonNumber || 1))) === seasonNumber &&
            Math.trunc(Number(item.number || 0)) === number));
    if (existingIdx >= 0) {
        currentList[existingIdx] = sanitizedEp;
    }
    else {
        currentList.push(sanitizedEp);
    }
    currentList.sort((a, b) => Math.max(1, Number(a.seasonNumber || 1)) - Math.max(1, Number(b.seasonNumber || 1)) ||
        Number(a.number || 0) - Number(b.number || 0));
    const freeEpisodeCount = currentList.filter((item) => Boolean(item.isFree) && !Boolean(item.isPremiumOnly) && item.isPublished !== false).length;
    return {
        episodes: currentList,
        upsertedEpisode: sanitizedEp,
        freeEpisodeCount,
    };
}
function removeEpisodeFromDrama(params) {
    const { dramaId, currentEpisodes, episodeId } = params;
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
    nextEpisodes.sort((a, b) => Math.max(1, Number(a.seasonNumber || 1)) - Math.max(1, Number(b.seasonNumber || 1)) ||
        Number(a.number || 0) - Number(b.number || 0));
    const freeEpisodeCount = nextEpisodes.filter((item) => Boolean(item.isFree) && !Boolean(item.isPremiumOnly) && item.isPublished !== false).length;
    return {
        episodes: nextEpisodes,
        removed,
        freeEpisodeCount,
    };
}
function computeAdminAnalytics(params) {
    const thirtyDaysAgoMs = params.nowMs - 30 * 24 * 60 * 60 * 1000;
    let activeUsers30d = 0;
    let suspendedUsers = 0;
    for (const user of params.users) {
        if (user.accountStatus === "suspended") {
            suspendedUsers++;
        }
        if ((user.updatedAtMs || 0) >= thirtyDaysAgoMs) {
            activeUsers30d++;
        }
    }
    let publishedDramas = 0;
    let draftDramas = 0;
    let archivedDramas = 0;
    let totalEpisodes = 0;
    const dramaTitleMap = new Map();
    for (const drama of params.dramas) {
        const status = drama.publishStatus || "published";
        if (status === "published")
            publishedDramas++;
        else if (status === "archived")
            archivedDramas++;
        else
            draftDramas++;
        totalEpisodes += Array.isArray(drama.episodes) ? drama.episodes.length : 0;
        dramaTitleMap.set(drama.id, drama.titleFrench || drama.titleDarija || drama.titleArabic || drama.id);
    }
    const dramaWatches = new Map();
    for (const watch of params.watchDocs) {
        if (!watch.dramaId)
            continue;
        const entry = dramaWatches.get(watch.dramaId) || { watchCount: 0, completionCount: 0 };
        entry.watchCount++;
        dramaWatches.set(watch.dramaId, entry);
    }
    let completedEpisodesCount = 0;
    const episodeStats = new Map();
    for (const ep of params.episodeProgressDocs) {
        if (!ep.dramaId || !ep.episodeNumber)
            continue;
        const key = `${ep.dramaId}_ep_${ep.episodeNumber}`;
        const entry = episodeStats.get(key) || {
            dramaId: ep.dramaId,
            episodeNumber: ep.episodeNumber,
            watchCount: 0,
            completionCount: 0,
        };
        entry.watchCount++;
        if (ep.completed) {
            entry.completionCount++;
            completedEpisodesCount++;
            const dEntry = dramaWatches.get(ep.dramaId) || { watchCount: 0, completionCount: 0 };
            dEntry.completionCount++;
            dramaWatches.set(ep.dramaId, dEntry);
        }
        episodeStats.set(key, entry);
    }
    let totalRewardsEarned = 0;
    let totalRewardsSpent = 0;
    for (const tx of params.transactions) {
        if (tx.amount > 0)
            totalRewardsEarned += tx.amount;
        else if (tx.amount < 0)
            totalRewardsSpent += Math.abs(tx.amount);
    }
    const topDramas = Array.from(dramaWatches.entries())
        .map(([dramaId, stats]) => ({
        dramaId,
        title: dramaTitleMap.get(dramaId) || dramaId,
        watchCount: stats.watchCount,
        completionCount: stats.completionCount,
    }))
        .sort((a, b) => b.watchCount - a.watchCount || b.completionCount - a.completionCount)
        .slice(0, 10);
    const topEpisodes = Array.from(episodeStats.values())
        .map((entry) => ({
        dramaId: entry.dramaId,
        dramaTitle: dramaTitleMap.get(entry.dramaId) || entry.dramaId,
        episodeNumber: entry.episodeNumber,
        watchCount: entry.watchCount,
        completionCount: entry.completionCount,
    }))
        .sort((a, b) => b.watchCount - a.watchCount || b.completionCount - a.completionCount)
        .slice(0, 10);
    return {
        totalUsers: params.users.length,
        activeUsers30d,
        suspendedUsers,
        totalDramas: params.dramas.length,
        publishedDramas,
        draftDramas,
        archivedDramas,
        totalEpisodes,
        totalWatchEvents: params.watchDocs.length,
        completedEpisodesCount,
        totalRewardsEarned,
        totalRewardsSpent,
        totalTransactions: params.transactions.length,
        topDramas,
        topEpisodes,
    };
}
//# sourceMappingURL=adminValidation.js.map