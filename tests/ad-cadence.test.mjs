import assert from 'node:assert/strict';
import { test } from 'node:test';
import { isRoundAdOpportunity } from '../lib/adCadence.ts';

test('interstitial opportunities are every third completed round, never the first', () => {
  assert.deepEqual(Array.from({ length: 10 }, (_, i) => i).filter(n => isRoundAdOpportunity(n)), [3, 6, 9]);
});

test('verified ad-free entitlement suppresses opportunities; bad counts are rejected', () => {
  for (const n of [NaN, Infinity, -3, 3.1]) assert.equal(isRoundAdOpportunity(n), false);
  assert.equal(isRoundAdOpportunity(3, true), false);
});
