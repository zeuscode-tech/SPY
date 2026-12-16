import assert from "node:assert/strict";
import test from "node:test";
import { applyVerifiedAdFreeSnapshot, decideAdFree } from "../lib/adFreePolicy.ts";

const owned = { revision: 1, ownership: "owned" };
const revoked = { revision: 2, ownership: "not-owned" };

test("unknown or unavailable verification has no ownership without a prior snapshot", () => {
  for (const current of [false, true]) {
    assert.deepEqual(decideAdFree(null, current), { ownership: "unknown", suppressAds: false });
  }
});

test("a verified owner stays ad-free during an outage without asserting current ownership", () => {
  const snapshot = applyVerifiedAdFreeSnapshot(null, owned);
  assert.deepEqual(decideAdFree(snapshot, true), { ownership: "owned", suppressAds: true });
  assert.deepEqual(decideAdFree(snapshot, false), { ownership: "unknown", suppressAds: true });
});

test("newer authoritative non-ownership clears suppression, including during a subsequent outage", () => {
  const snapshot = applyVerifiedAdFreeSnapshot(owned, revoked);
  assert.deepEqual(decideAdFree(snapshot, true), { ownership: "not-owned", suppressAds: false });
  assert.deepEqual(decideAdFree(snapshot, false), { ownership: "unknown", suppressAds: false });
});

test("duplicates, conflicts at the same revision, and out-of-order callbacks do not overwrite evidence", () => {
  assert.equal(applyVerifiedAdFreeSnapshot(revoked, owned), revoked);
  assert.equal(applyVerifiedAdFreeSnapshot(revoked, { ...revoked }), revoked);
  assert.equal(applyVerifiedAdFreeSnapshot(revoked, { ...revoked, ownership: "owned" }), revoked);
  assert.deepEqual(applyVerifiedAdFreeSnapshot(revoked, { revision: 3, ownership: "owned" }),
    { revision: 3, ownership: "owned" });
});

test("invalid revisions and non-authoritative ownership cannot grant access", () => {
  for (const revision of [-1, 0.1, Infinity, NaN, Number.MAX_SAFE_INTEGER + 1, "3"]) {
    assert.equal(applyVerifiedAdFreeSnapshot(null, { revision, ownership: "owned" }), null);
  }
  for (const ownership of ["unknown", "pending", "canceled", "unavailable", "error"]) {
    assert.equal(applyVerifiedAdFreeSnapshot(null, { revision: 1, ownership }), null);
  }
});

test("the policy snapshots evidence instead of holding a mutable callback object", () => {
  const incoming = { ...owned };
  const snapshot = applyVerifiedAdFreeSnapshot(null, incoming);
  incoming.ownership = "not-owned";
  assert.deepEqual(snapshot, owned);
});
