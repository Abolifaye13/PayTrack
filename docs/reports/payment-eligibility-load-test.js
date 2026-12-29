import http from 'k6/http';
import encoding from 'k6/encoding';
import { check, sleep } from 'k6';

export const options = {
    stages: [
        { duration: '30s', target: 5 },
        { duration: '1m', target: 10 },
        { duration: '30s', target: 0 },
    ],
    thresholds: {
        http_req_failed: ['rate<0.01'],
        http_req_duration: ['p(95)<1000'],
    },
};

export default function () {
    const auth = encoding.b64encode(
        `${__ENV.K6_USERNAME}:${__ENV.K6_PASSWORD}`
    );

    const response = http.get(
        'http://localhost:8080/api/payments/pay-now-eligibility?customerId=620',
        {
            headers: { Authorization: `Basic ${auth}` },
        }
    );

    check(response, {
        'eligibility API returns 200': (r) => r.status === 200,
    });

    sleep(1);
}
