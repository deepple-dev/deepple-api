import http from 'k6/http';
import { check } from 'k6';

const BASE_URL = __ENV.BASE_URL;
const VERIFICATION_CODE = __ENV.VERIFICATION_CODE;
const JSON_HEADERS = { 'Content-Type': 'application/json' };

export const options = {
  scenarios: {
    smoke: {
      executor: 'constant-arrival-rate',
      rate: 2,
      timeUnit: '1s',
      duration: '1m',
      preAllocatedVUs: 5,
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<300'],
  },
};

function phoneNumber() {
  return `0109${String(Math.floor(Math.random() * 1e7)).padStart(7, '0')}`;
}

export default function () {
  const phone = phoneNumber();

  const login = http.post(
    `${BASE_URL}/member/login`,
    JSON.stringify({ phoneNumber: phone, code: VERIFICATION_CODE }),
    { headers: JSON_HEADERS, tags: { name: 'POST /member/login' } },
  );
  check(login, { 'login 200': (r) => r.status === 200 });
  if (login.status !== 200) {
    return;
  }

  const status = http.get(`${BASE_URL}/member/status`, {
    headers: { Authorization: `Bearer ${login.json('accessToken')}` },
    tags: { name: 'GET /member/status' },
  });
  check(status, { 'status 200': (r) => r.status === 200 });
}
