param(
    [string]$Prompt = "Casual mobile game saga map background, vertical portrait orientation, winding sandy dirt path through bright green grass meadow, cute cozy house at the top, top-down 2d vector illustration style, clean composition, no text, no buttons, no numbers",
    [string]$OutPath = "app/src/main/res/drawable-nodpi/bg_saga_map.png",
    [int]$Steps = 4
)

Add-Type -AssemblyName System.Drawing

if (Test-Path ".env") {
    Get-Content ".env" -Encoding UTF8 | ForEach-Object {
        if ($_ -match '^\s*([^#=]+?)\s*=\s*(.+?)\s*$') {
            $val = $matches[2].Trim().Trim('"').Trim("'")
            [Environment]::SetEnvironmentVariable($matches[1].Trim(), $val, "Process")
        }
    }
}

$accountId = if ($env:CLOUDFLARE_ACCOUNT_ID) { $env:CLOUDFLARE_ACCOUNT_ID } else { "3d01667a1ebe9b7a0734098389c60bcd" }
$apiToken = $env:CLOUDFLARE_API_TOKEN

if (-not $apiToken) {
    Write-Error "CLOUDFLARE_API_TOKEN не задан в .env или переменных окружения!"
    exit 1
}

$fullOutPath = if ([System.IO.Path]::IsPathRooted($OutPath)) { $OutPath } else { Join-Path $PWD $OutPath }
$outDir = Split-Path -Parent $fullOutPath
New-Item -ItemType Directory -Force -Path $outDir | Out-Null
$tmpPath = "$fullOutPath.raw.tmp"

$cfApiBase = "https://api.cloudflare.com/client/v4/accounts/$accountId/ai/run/@cf/black-forest-labs/flux-1-schnell"
$headers = @{
    "Authorization" = "Bearer $apiToken"
    "Content-Type"  = "application/json"
}
$body = @{
    prompt = $Prompt
    steps  = $Steps
} | ConvertTo-Json -Compress

try {
    $response = Invoke-RestMethod -Uri $cfApiBase -Method Post -Headers $headers -Body $body
    if (-not $response.result.image) {
        throw "Cloudflare API не вернул изображение в поле result.image"
    }

    $bytes = [System.Convert]::FromBase64String($response.result.image)
    [System.IO.File]::WriteAllBytes($tmpPath, $bytes)

    $img = [System.Drawing.Image]::FromFile($tmpPath)
    $img.Save($fullOutPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $img.Dispose()
    Remove-Item $tmpPath -Force -ErrorAction SilentlyContinue

    $baseName = [System.IO.Path]::GetFileNameWithoutExtension($fullOutPath)
    $xmlDup = Join-Path $PWD "app/src/main/res/drawable/$baseName.xml"
    if (Test-Path $xmlDup) { Remove-Item $xmlDup -Force }

    $size = (Get-Item $fullOutPath).Length
    Write-Host "Арт $OutPath успешно сгенерирован ($size байт)" -ForegroundColor Green
} catch {
    if (Test-Path $tmpPath) { Remove-Item $tmpPath -Force -ErrorAction SilentlyContinue }
    if ((Test-Path $fullOutPath) -and ((Get-Item $fullOutPath).Length -eq 0)) { Remove-Item $fullOutPath -Force }
    Write-Error "Ошибка генерации арта: $($_.Exception.Message)"
    exit 1
}