import http from 'k6/http';
import { check } from 'k6';

// Phase 7.2 - Rate limit test cho API Gateway (Redis token bucket).
//
//   $env:TOKEN = (keycloak token)
//   k6 run -e TOKEN=$env:TOKEN scripts/perf/rate-limit.js
//
// Kỳ vọng: phần lớn request 200, phần vượt bucket trả 429; rate limit fail-open nếu Redis lỗi.

export const options = {
  scenarios: {
    burst: {
      executor: 'ramping-arrival-rate',
      startRate: 10,
      timeUnit: '1s',
      preAllocatedVUs: 50,
      maxVUs: 400,
      stages: [
        { target: 200, duration: '10s' },
        { target: 1000, duration: '10s' },
        { target: 1000, duration: '20s' },
        { target: 0, duration: '5s' },
      ],
    },
  },
  thresholds: {
    http_req_duration: ['p(99)<500'],
    checks: ['rate>0.99'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8087';
const TOKEN = __ENV.TOKEN || '';
const URL = `${BASE_URL}/api/tables/available?startTime=2026-12-06T19:00:00Z&endTime=2026-12-06T21:00:00Z&partySize=2`;

export default function () {
  const params = TOKEN ? { headers: { Authorization: `Bearer ${TOKEN}` } } : {};
  const res = http.get(URL, params);
  check(res, {
    'status is 200 (ok) or 429 (rate limited)': (r) => r.status === 200 || r.status === 429,
    'rate limit headers present when limited': (r) => r.status !== 429 || r.headers['X-RateLimit-Capacity'] !== undefined,
  });
}
