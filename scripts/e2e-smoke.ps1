<#
.SYNOPSIS
    Smoke test end-to-end cho toàn hệ thống booking-order-microservices (Phase 7.1).

.DESCRIPTION
    Kiểm tra: health các service → lấy JWT Keycloak → tìm bàn trống → đặt bàn → check-in
    → tạo đơn + thêm món + confirm (gRPC + outbox) → KDS nhận đơn → tạo payment
    → AI assistant status / MCP tools / SSE streaming.

    Yêu cầu: docker compose đã chạy infra + toàn bộ service. Nếu chưa cấu hình OPENAI_API_KEY,
    AI assistant tự chạy chế độ demo và script vẫn pass.

.EXAMPLE
    pwsh ./scripts/e2e-smoke.ps1
    pwsh ./scripts/e2e-smoke.ps1 -Gateway http://localhost:8087
#>
param(
    [string]$Gateway = "http://localhost:8087",
    [string]$Keycloak = "http://localhost:8180",
    [string]$Booking = "http://localhost:8081",
    [string]$Menu = "http://localhost:8082",
    [string]$Payment = "http://localhost:8083",
    [string]$Mcp = "http://localhost:8084",
    [string]$Ai = "http://localhost:8085",
    [string]$Realm = "restaurant-realm",
    [string]$ClientId = "api-gateway",
    [string]$Username = "customer",
    [string]$Password = "customer",
    [int]$HealthTimeoutSeconds = 120
)

$ErrorActionPreference = "Stop"
$script:passed = 0

function Write-Step([string]$message) {
    Write-Host "`n=== $message ===" -ForegroundColor Cyan
}

function Assert-Ok([string]$name, [scriptblock]$action) {
    try {
        & $action
        $script:passed++
        Write-Host "  [PASS] $name" -ForegroundColor Green
    } catch {
        Write-Host "  [FAIL] $name -> $($_.Exception.Message)" -ForegroundColor Red
        throw
    }
}

function Wait-Health([string]$name, [string]$baseUrl) {
    Write-Step "Health: $name ($baseUrl)"
    $deadline = (Get-Date).AddSeconds($HealthTimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $response = Invoke-RestMethod -Uri "$baseUrl/actuator/health" -TimeoutSec 5
            if ($response.status -eq "UP") {
                Write-Host "  [PASS] $name UP" -ForegroundColor Green
                $script:passed++
                return
            }
        } catch {
            Start-Sleep -Seconds 3
        }
    }
    throw "Service $name không healthy sau $HealthTimeoutSeconds giây"
}

function Get-AccessToken {
    $body = @{
        grant_type = "password"
        client_id  = $ClientId
        username   = $Username
        password   = $Password
    }
    $token = Invoke-RestMethod -Method Post `
        -Uri "$Keycloak/realms/$Realm/protocol/openid-connect/token" `
        -ContentType "application/x-www-form-urlencoded" `
        -Body $body
    return $token.access_token
}

$startTime = (Get-Date).ToUniversalTime().AddHours(1).ToString("yyyy-MM-ddTHH:mm:ssZ")
$endTime = (Get-Date).ToUniversalTime().AddHours(2).ToString("yyyy-MM-ddTHH:mm:ssZ")

Write-Host "Booking window: $startTime -> $endTime"

Wait-Health "booking-order-service" $Booking
Wait-Health "menu-review-service" $Menu
Wait-Health "payment-kitchen-service" $Payment
Wait-Health "mcp-server-service" $Mcp
Wait-Health "ai-assistant-service" $Ai
Wait-Health "api-gateway" $Gateway

Write-Step "Keycloak token (password grant)"
$token = Get-AccessToken
$script:passed++
Write-Host "  [PASS] Nhận access token" -ForegroundColor Green
$headers = @{ Authorization = "Bearer $token" }

Write-Step "Gateway: tìm bàn trống"
$tables = (Invoke-RestMethod -Uri "$Gateway/api/tables/available?startTime=$startTime&endTime=$endTime&partySize=4" -Headers $headers).data
$table = $tables | Select-Object -First 1
if (-not $table) { throw "Không có bàn trống phù hợp (cần seed bàn)" }
$script:passed++
Write-Host "  [PASS] Bàn trống: $($table.number) (id=$($table.id))" -ForegroundColor Green

Write-Step "Gateway: đặt bàn (Idempotency-Key)"
$bookingBody = @{
    tableId       = $table.id
    customerPhone = "0901234567"
    customerName  = "Smoke Test"
    partySize     = 4
    startTime     = $startTime
    endTime       = $endTime
    note          = "e2e smoke test"
} | ConvertTo-Json
$bookingResponse = Invoke-RestMethod -Method Post -Uri "$Gateway/api/bookings" `
    -Headers ($headers + @{ "Idempotency-Key" = [guid]::NewGuid().ToString() }) `
    -ContentType "application/json" -Body $bookingBody
$booking = $bookingResponse.data
if (-not $booking.id) { throw "Tạo booking thất bại: $($bookingResponse | ConvertTo-Json -Depth 5)" }
$script:passed++
Write-Host "  [PASS] Booking $($booking.id) status=$($booking.status)" -ForegroundColor Green

Write-Step "Gateway: check-in bàn"
$checkedIn = (Invoke-RestMethod -Method Post -Uri "$Gateway/api/bookings/$($booking.id)/checkin" -Headers $headers).data
$script:passed++
Write-Host "  [PASS] Check-in status=$($checkedIn.status)" -ForegroundColor Green

Write-Step "Gateway: lấy món từ menu"
$dishes = (Invoke-RestMethod -Uri "$Gateway/api/dishes" -Headers $headers).data
$dish = $dishes | Where-Object { $_.active -ne $false } | Select-Object -First 1
if (-not $dish) { throw "Menu chưa có món (cần seed menu)" }
$script:passed++
Write-Host "  [PASS] Món: $($dish.name) (id=$($dish.id))" -ForegroundColor Green

Write-Step "Gateway: tạo đơn + thêm món + confirm (gRPC check stock + outbox)"
$orderBody = @{ bookingId = $booking.id; tableId = $table.id } | ConvertTo-Json
$order = (Invoke-RestMethod -Method Post -Uri "$Gateway/api/orders" -Headers $headers `
        -ContentType "application/json" -Body $orderBody).data
$itemBody = @{ dishId = $dish.id; quantity = 1; note = "e2e" } | ConvertTo-Json
$order = (Invoke-RestMethod -Method Post -Uri "$Gateway/api/orders/$($order.id)/items" -Headers $headers `
        -ContentType "application/json" -Body $itemBody).data
$order = (Invoke-RestMethod -Method Post -Uri "$Gateway/api/orders/$($order.id)/confirm" -Headers $headers).data
$script:passed++
Write-Host "  [PASS] Order $($order.id) status=$($order.status) total=$($order.totalAmount)" -ForegroundColor Green

Write-Step "KDS: chờ nhận đơn realtime (consumer Kafka)"
$kdsOrder = $null
for ($i = 0; $i -lt 20; $i++) {
    Start-Sleep -Seconds 1
    $kdsOrders = (Invoke-RestMethod -Uri "$Payment/api/kds/orders?kitchenId=KITCHEN-1").data
    $kdsOrder = $kdsOrders | Where-Object { $_.orderId -eq $order.id } | Select-Object -First 1
    if ($kdsOrder) { break }
}
if (-not $kdsOrder) { throw "KDS không nhận được order.confirmed sau 20s" }
$script:passed++
Write-Host "  [PASS] KDS order $($kdsOrder.id) status=$($kdsOrder.status)" -ForegroundColor Green

Write-Step "Payment: tạo giao dịch VNPay (idempotency)"
$payBody = @{
    method    = "VNPAY"
    amount    = [long]$order.totalAmount
    bookingId = $booking.id
    orderId   = $order.id
    orderInfo = "Thanh toan don $($order.id)"
} | ConvertTo-Json
$pay = (Invoke-RestMethod -Method Post -Uri "$Payment/api/payment/pay" `
        -Headers @{ "Idempotency-Key" = [guid]::NewGuid().ToString() } `
        -ContentType "application/json" -Body $payBody).data
if (-not $pay.transactionId) { throw "Tạo payment thất bại" }
$script:passed++
Write-Host "  [PASS] Transaction $($pay.transactionId) status=$($pay.status)" -ForegroundColor Green

Write-Step "AI Assistant: status + MCP tools"
$aiStatus = (Invoke-RestMethod -Uri "$Ai/api/ai/status").data
Write-Host "  demo=$($aiStatus.demo) toolCalling=$($aiStatus.toolCalling)"
$tools = (Invoke-RestMethod -Uri "$Ai/api/ai/mcp/tools").data
if ($tools.Count -lt 4) { throw "MCP tools < 4 (nhận $($tools.Count)). Kiểm tra Keycloak client mcp-client + MCP_SECURITY_ENABLED" }
$script:passed++
Write-Host "  [PASS] MCP tools: $($tools.name -join ', ')" -ForegroundColor Green

Write-Step "AI Assistant: SSE streaming"
$session = (Invoke-RestMethod -Method Post -Uri "$Ai/api/ai/sessions").data.sessionId
$stream = & curl.exe -s -N --max-time 30 "$Ai/api/ai/chat/stream?sessionId=$session&message=Tim%20mon%20chay%20khong%20cay"
if ($stream -notmatch "event:token" -and $stream -notmatch "event: token") {
    throw "SSE không trả token: $stream"
}
$script:passed++
Write-Host "  [PASS] SSE stream nhận token (session=$session)" -ForegroundColor Green

Write-Host "`nTất cả $script:passed bước smoke test đã PASS." -ForegroundColor Green
Write-Host "Gợi ý: xem trace tại http://localhost:9411 và dashboard http://localhost:3000" -ForegroundColor DarkGray
