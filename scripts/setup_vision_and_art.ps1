$ErrorActionPreference = "Stop"
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

function Write-Utf8NoBomLF {
    param([string]$Path, [string]$Content)
    $dir = Split-Path -Parent $Path
    if ($dir -and -not (Test-Path $dir)) {
        New-Item -ItemType Directory -Force -Path $dir | Out-Null
    }
    $normalized = $Content -replace "`r`n", "`n"
    [System.IO.File]::WriteAllText($Path, $normalized, $utf8NoBom)
    Write-Host "[OK] Обновлён: $Path" -ForegroundColor Green
}

# 1. Универсальный scripts/gen_art.ps1 с параметрами -Prompt и -OutPath
$genArtContent = @'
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
'@
Write-Utf8NoBomLF -Path "scripts/gen_art.ps1" -Content $genArtContent

# 2. Обновляем .kilo/kilo.jsonc — ставим Vision-модель для game-analyst
$kiloPath = ".kilo/kilo.jsonc"
if (Test-Path $kiloPath) {
    $kiloText = [System.IO.File]::ReadAllText($kiloPath, $utf8NoBom)
    $kiloText = $kiloText -replace 'cloudflare-workers-ai/@cf/google/gemma-4-26b-a4b-it', 'modelscopeai/Qwen/Qwen2.5-VL-72B-Instruct'
    Write-Utf8NoBomLF -Path $kiloPath -Content $kiloText
}

# 3. Обновляем app/build.gradle.kts — ресайз скриншотов до 480px в updateDocsScreens для стабильного Vision API
$gradlePath = "app/build.gradle.kts"
if (Test-Path $gradlePath) {
    $gradleText = [System.IO.File]::ReadAllText($gradlePath, $utf8NoBom)
    if ($gradleText -notmatch "javax\.imageio\.ImageIO") {
        $gradleText = "import java.awt.Image`nimport java.awt.image.BufferedImage`nimport javax.imageio.ImageIO`n`n" + $gradleText
        $oldCopyBlock = 'png.copyTo(File(outDir, png.name), overwrite = true)'
        $newCopyBlock = @'
val src = ImageIO.read(png)
                    if (src != null) {
                        val maxSide = 480
                        val scale = minOf(1.0, maxSide.toDouble() / maxOf(src.width, src.height))
                        val w = (src.width * scale).toInt().coerceAtLeast(1)
                        val h = (src.height * scale).toInt().coerceAtLeast(1)
                        val scaled = src.getScaledInstance(w, h, Image.SCALE_SMOOTH)
                        val outImg = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
                        val g = outImg.createGraphics()
                        g.drawImage(scaled, 0, 0, null)
                        g.dispose()
                        ImageIO.write(outImg, "png", File(outDir, png.name))
                    } else {
                        png.copyTo(File(outDir, png.name), overwrite = true)
                    }
'@
        $gradleText = $gradleText.Replace($oldCopyBlock, $newCopyBlock)
        Write-Utf8NoBomLF -Path $gradlePath -Content $gradleText
    } else {
        Write-Host "[SKIP] Ресайз скриншотов в app/build.gradle.kts уже настроен" -ForegroundColor Yellow
    }
}

# 4. Обновляем .kilo/agents/game-analyst.md — разрешаем запуск gen_art.ps1, подключаем скилл и запрещаем ревью вслепую
$analystPath = ".kilo/agents/game-analyst.md"
if (Test-Path $analystPath) {
    $analystText = [System.IO.File]::ReadAllText($analystPath, $utf8NoBom)
    if ($analystText -notmatch 'casual-game-art-direction' -or $analystText -match 'bash:\s*"deny"') {
        $analystText = $analystText -replace 'bash:\s*"deny"', "skills:`n  - casual-game-art-direction`npermission:`n  read: `"allow`"`n  edit: `"allow`"`n  bash:`n    `"*`": `"deny`"`n    `"powershell*scripts/gen_art.ps1*`": `"allow`""
        $analystText = $analystText -replace 'permission:\s*\n\s*read:\s*"allow"\s*\n\s*edit:\s*"allow"\s*\n\s*skills:', 'skills:'
        $analystText = $analystText -replace 'У тебя \*\*НЕТ\*\* инструментов `ls`, `find` или `bash`\.', 'Инструмент `bash` разрешён **строго** для запуска `powershell -ExecutionPolicy Bypass -File scripts/gen_art.ps1 -Prompt "..." -OutPath "..."`.'
        $analystText = $analystText -replace '(?s)### Протокол UX-аудита при сбое Vision API:.*$', @'
### Железный запрет на ревью скриншотов вслепую:
- Запрещено ставить `[VISUAL_APPROVED]` без фактического просмотра PNG-файлов из `docs/screens/` через инструмент `read` (открывай по 2 файла за вызов).
- Если инструмент `read` на `.png` вернул ошибку провайдера, запрещено одобрять фичу по коду: поставь статус `ESCALATED_TO_USER` в `docs/STATE.md` с точным текстом ошибки Vision API.
'@
        Write-Utf8NoBomLF -Path $analystPath -Content $analystText
    } else {
        Write-Host "[SKIP] Профиль game-analyst.md уже обновлён" -ForegroundColor Yellow
    }
}

Write-Host "`nГотово! Все настройки применены в UTF-8 без BOM (LF)." -ForegroundColor Cyan
