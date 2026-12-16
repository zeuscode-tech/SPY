/**
 * Pure policy for future Remove Ads integration. Only a trusted verifier's
 * authoritative snapshots belong here: never pass an SDK callback, localStorage,
 * or an unverified purchase as a snapshot. The integration must bind the
 * evidence to the correct subject and product and enforce cache expiry before
 * passing it here. This module grants no purchases.
 */
export type VerifiedOwnership = "owned" | "not-owned";

export type VerifiedAdFreeSnapshot = Readonly<{
  revision: number;
  ownership: VerifiedOwnership;
}>;

/** Apply newer authoritative evidence only. Equal revisions are immutable. */
export function applyVerifiedAdFreeSnapshot(
  previous: VerifiedAdFreeSnapshot | null,
  incoming: VerifiedAdFreeSnapshot,
): VerifiedAdFreeSnapshot | null {
  if (
    !Number.isSafeInteger(incoming.revision) ||
    incoming.revision < 0 ||
    (incoming.ownership !== "owned" && incoming.ownership !== "not-owned") ||
    (previous !== null && incoming.revision <= previous.revision)
  ) {
    return previous;
  }
  return { revision: incoming.revision, ownership: incoming.ownership };
}

export type AdFreeDecision =
  | Readonly<{ ownership: "unknown"; suppressAds: boolean }>
  | Readonly<{ ownership: VerifiedOwnership; suppressAds: boolean }>;

/**
 * A temporary verification outage does not create or revoke ownership. A
 * previously verified owner stays ad-free without asserting current ownership.
 * This decision is not permission to request ads (consent/offline gates still apply).
 */
export function decideAdFree(
  lastVerified: VerifiedAdFreeSnapshot | null,
  verificationCurrent: boolean,
): AdFreeDecision {
  const suppressAds = lastVerified?.ownership === "owned";
  return {
    ownership: verificationCurrent ? (lastVerified?.ownership ?? "unknown") : "unknown",
    suppressAds,
  };
}
