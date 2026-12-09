if (Test-Path ".env") {
    Get-Content ".env" | ForEach-Object {
        if ($_ -match '^\s*([^#=]+?)\s*=\s*(.+?)\s*$') {
            [Environment]::SetEnvironmentVariable($matches[1], $matches[2], "Process")
        }
    }
}

New-Item -ItemType Directory -Force -Path "app/src/main/res/drawable-nodpi" | Out-Null

$accountId = if ($env:CLOUDFLARE_ACCOUNT_ID) { $env:CLOUDFLARE_ACCOUNT_ID } else { "3d01667a1ebe9b7a0734098389c60bcd" }
$apiToken = $env:CLOUDFLARE_API_TOKEN

if (-not $apiToken) {
    Write-Error "CLOUDFLARE_API_TOKEN не задан!"
    exit 1
}

$endpoint = "https://api.cloudflare.com" + "/client/v4/accounts/" + $accountId + "/ai/run/@cf/black-forest-labs/flux-1-schnell"
$headers = @{
    "Authorization" = "Bearer $apiToken"
    "Content-Type"  = "application/json"
}
$body = @{
    prompt = "Casual mobile game saga map background, vertical portrait orientation, winding sandy dirt path through bright green grass meadow, cute cozy house at the top, top-down 2d vector illustration style, clean composition, no text, no buttons, no numbers"
    steps  = 4
} | ConvertTo-Json -Compress

$response = Invoke-RestMethod -Uri $endpoint -Method Post -Headers $headers -Body $body
$bytes = [System.Convert]::FromBase64String($response.result.image)
[System.IO.File]::WriteAllBytes("$PWD/app/src/main/res/drawable-nodpi/bg_saga_map.png", $bytes)
Write-Host "Картинка bg_saga_map.png успешно сгенерирована!"