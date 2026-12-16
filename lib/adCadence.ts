export const ROUNDS_PER_OPPORTUNITY = 3;

export function isRoundAdOpportunity(completedRounds: number, hasVerifiedAdFree = false): boolean {
  return !hasVerifiedAdFree && Number.isSafeInteger(completedRounds) &&
    completedRounds >= ROUNDS_PER_OPPORTUNITY && completedRounds % ROUNDS_PER_OPPORTUNITY === 0;
}
