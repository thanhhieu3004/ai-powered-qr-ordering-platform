# Lấy access token client-credentials từ Keycloak (dùng cho MCP client / test tay).
param(
    [string]$Keycloak = "http://localhost:8180",
    [string]$Realm = "restaurant-realm",
    [string]$ClientId = "mcp-client",
    [string]$ClientSecret = $env:MCP_CLIENT_SECRET,
    [string]$Scope = "mcp:read mcp:write"
)

if (-not $ClientSecret) { $ClientSecret = "mcp-client-secret" }

$body = @{
    grant_type    = "client_credentials"
    client_id     = $ClientId
    client_secret = $ClientSecret
    scope         = $Scope
}

$response = Invoke-RestMethod -Method Post `
    -Uri "$Keycloak/realms/$Realm/protocol/openid-connect/token" `
    -ContentType "application/x-www-form-urlencoded" `
    -Body $body

Write-Output $response.access_token
