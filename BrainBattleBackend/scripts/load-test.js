import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
    vus: 100,
    duration: '1m',
    thresholds: {
        http_req_failed: ['rate<0.05'], // Request failures must be below 5%
        http_req_duration: ['p(95)<1500'], // 95% of requests must complete below 1.5s (1500ms)
    },
};

export default function () {
    const baseUrl = __ENV.BACKEND_URL || 'http://127.0.0.1:5000';
    const targetUrl = `${baseUrl.replace(/\/+$/, '')}/api/health`;

    const res = http.get(targetUrl, {
        headers: {
            'Accept': 'application/json',
            'User-Agent': 'k6-load-test-agent/1.0',
        },
    });

    check(res, {
        'status is 200': (r) => r.status === 200,
        'response time < 1500ms': (r) => r.timings.duration < 1500,
    });

    sleep(1);
}
