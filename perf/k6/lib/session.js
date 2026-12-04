import http from 'k6/http';
import { check, fail } from 'k6';
import { BASE_URL, VERIFICATION_CODE, phoneNumberOf } from './config.js';

const TOKEN_LIFETIME_MS = 25 * 60 * 1000;
const sessions = {};

export function tokenOf(memberId) {
  const session = sessions[memberId];
  if (session && Date.now() - session.issuedAt < TOKEN_LIFETIME_MS) {
    return session.token;
  }
  const res = http.post(
    `${BASE_URL}/member/login`,
    JSON.stringify({ phoneNumber: phoneNumberOf(memberId), code: VERIFICATION_CODE }),
    { headers: { 'Content-Type': 'application/json' }, tags: { name: 'POST /member/login', type: 'auth' } },
  );
  if (!check(res, { 'login 200': (r) => r.status === 200 })) {
    fail(`login failed memberId=${memberId} status=${res.status}`);
  }
  sessions[memberId] = { token: res.json('accessToken'), issuedAt: Date.now() };
  return sessions[memberId].token;
}
