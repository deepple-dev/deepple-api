export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
export const VERIFICATION_CODE = __ENV.VERIFICATION_CODE || '008008';

export const MEMBER_COUNT = 50000;
export const GENERAL_MEMBER_START = 1001;
export const HEAVY_LIKER_IDS = range(1, 10);
export const HEAVY_BLOCKER_IDS = range(11, 20);
export const HOT_FEED_IDS = [1, 2, 3];

export function phoneNumberOf(memberId) {
  return `0100${String(memberId).padStart(7, '0')}`;
}

export function gradeOf(memberId) {
  const bucket = Math.floor(memberId / 2) % 10;
  if (bucket === 0) {
    return 'DIAMOND';
  }
  return bucket <= 3 ? 'GOLD' : 'SILVER';
}

export function range(from, to) {
  return Array.from({ length: to - from + 1 }, (_, i) => from + i);
}

export function pick(items) {
  return items[Math.floor(Math.random() * items.length)];
}
