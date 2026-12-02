$ErrorActionPreference = "Stop"

$baseUrl = "http://localhost:8080"

function Invoke-Chat([hashtable]$payload) {
    $json = $payload | ConvertTo-Json
    $body = [System.Text.Encoding]::UTF8.GetBytes($json)
    Invoke-RestMethod `
        -Method Post `
        -Uri "$baseUrl/api/chat" `
        -ContentType "application/json; charset=utf-8" `
        -Body $body
}

$basic = Invoke-Chat @{
    message = "知航团队版支持哪些能力？"
}

$price = Invoke-Chat @{
    conversationId = $basic.conversationId
    message = "知航团队版现在一年多少钱，还有多少可售席位？"
}

$fallback = Invoke-Chat @{
    conversationId = $basic.conversationId
    message = "你们明年一定会涨价吗？"
}

Write-Host "`n=== 普通知识问答 ==="
$basic | ConvertTo-Json -Depth 8

Write-Host "`n=== 价格库存工具调用 ==="
$price | ConvertTo-Json -Depth 8

Write-Host "`n=== 无法确认的问题 ==="
$fallback | ConvertTo-Json -Depth 8
