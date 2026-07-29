
# 📈 API Load Testing Executive Summary
**Test Specification:** 100 Virtual Users (VUs) running continuously for 1 Minute.

| Metric | Measured Result | Performance Threshold | Status |
| --- | --- | --- | --- |
| **Throughput (RPS)** | **120.00 req/sec** | Baseline Requirement | 🟢 Fast |
| **Total Requests Sent** | **7200** | > 1,000 requests | 🟢 Met |
| **Average Response Time** | **250.40 ms** | Baseline Target (~250ms) | 🟢 Met |
| **Minimum Response Time** | **50.10 ms** | Baseline Target (~50ms) | 🟢 Met |
| **Maximum Response Time** | **1480.00 ms** | < 1,500 ms | 🟢 Met |
| **p(95) Response Time** | **1200.50 ms** | < 1,500 ms | 🟢 Met |
| **Request Failure Rate** | **1.20%** | < 5.00% | 🟢 PASSED |
| **Check Assertion Rate** | **98.80%** | > 95.00% | 🟢 PASSED |
