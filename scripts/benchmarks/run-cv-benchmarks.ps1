# ============================================================
# Chạy 2 benchmark dẫn chứng CV (Redis rate limiter + Kafka outbox)
# và in vị trí báo cáo before/after.
#
# Yêu cầu: Docker đang chạy (cho Redis Testcontainers).
# Kafka dùng Embedded KRaft broker nên không cần Docker.
# ============================================================
$ErrorActionPreference = 'Stop'

$backend = Join-Path $PSScriptRoot '..\..\backend'
$backend = (Resolve-Path $backend).Path

Push-Location $backend
try {
    Write-Host '==> [1/2] Redis Token Bucket rate limiter benchmark...' -ForegroundColor Cyan
    mvn -pl api-gateway -am test '-Dtest=TokenBucketRateLimiterBenchmarkTest' '-DfailIfNoTests=false' '-Dsurefire.failIfNoSpecifiedTests=false'

    Write-Host '==> [2/2] Kafka Transactional Outbox benchmark...' -ForegroundColor Cyan
    mvn -pl booking-order-service -am test '-Dtest=OutboxKafkaBenchmarkTest' '-DfailIfNoTests=false' '-Dsurefire.failIfNoSpecifiedTests=false'
}
finally {
    Pop-Location
}

Write-Host ''
Write-Host 'Báo cáo before/after:' -ForegroundColor Green
Write-Host ' - backend/api-gateway/target/cv-evidence/redis-rate-limiter-before-after.md'
Write-Host ' - backend/booking-order-service/target/cv-evidence/kafka-outbox-before-after.md'
