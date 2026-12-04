<#
.SYNOPSIS
  Устанавливает Project Zomboid Plus: Lua-мод + патч движка (pzplus-agent.jar).

.DESCRIPTION
  По умолчанию делает ОТДЕЛЬНУЮ копию игры (чтобы обновления Steam не ломали патч)
  и подключает агент только к ней. Steam-версия остаётся чистой.

  Запуск (PowerShell из корня репозитория):
    powershell -ExecutionPolicy Bypass -File install\windows\install.ps1

  Параметры:
    -GameDir   папка игры в Steam (по умолчанию ищется автоматически)
    -TargetDir куда сделать копию (по умолчанию %USERPROFILE%\Games\PZ_Plus)
    -InPlace   не копировать, а патчить прямо Steam-версию (Steam при обновлении сбросит патч)
    -Recopy    перекопировать игру заново (после обновления игры в Steam)
    -NoBuild   не собирать агент, взять готовый dist\pzplus-agent.jar
#>
param(
    [string]$GameDir = "",
    [string]$TargetDir = "$env:USERPROFILE\Games\PZ_Plus",
    [switch]$InPlace,
    [switch]$Recopy,
    [switch]$NoBuild
)

$ErrorActionPreference = 'Stop'
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$ModSrc = Join-Path $RepoRoot 'mod\ProjectZomboidPlus'
$ZomboidDir = Join-Path $env:USERPROFILE 'Zomboid'
$PZAppId = '108600'

function Step($msg) { Write-Host "==> $msg" -ForegroundColor Cyan }
function Info($msg) { Write-Host "    $msg" }

function Find-GameDir {
    $candidates = @()
    $steam = (Get-ItemProperty -Path 'HKCU:\Software\Valve\Steam' -Name SteamPath -ErrorAction SilentlyContinue).SteamPath
    if ($steam) {
        $candidates += (Join-Path $steam 'steamapps\common\ProjectZomboid')
        $vdf = Join-Path $steam 'steamapps\libraryfolders.vdf'
        if (Test-Path $vdf) {
            foreach ($m in [regex]::Matches((Get-Content -Raw $vdf), '"path"\s+"([^"]+)"')) {
                $lib = $m.Groups[1].Value -replace '\\\\', '\'
                $candidates += (Join-Path $lib 'steamapps\common\ProjectZomboid')
            }
        }
    }
    $candidates += 'C:\Program Files (x86)\Steam\steamapps\common\ProjectZomboid'
    foreach ($c in $candidates) {
        if (Test-Path (Join-Path $c 'ProjectZomboid64.exe')) { return $c }
    }
    return $null
}

function Get-AgentJar {
    $built = Join-Path $RepoRoot 'engine\build\libs\pzplus-agent.jar'
    $dist = Join-Path $RepoRoot 'dist\pzplus-agent.jar'
    if (-not $NoBuild -and (Get-Command java -ErrorAction SilentlyContinue)) {
        Step 'Сборка агента (gradlew)'
        Push-Location (Join-Path $RepoRoot 'engine')
        try {
            & .\gradlew.bat shadowJar --quiet
            if ($LASTEXITCODE -eq 0 -and (Test-Path $built)) { return $built }
            Write-Warning 'Сборка не удалась, беру готовый dist\pzplus-agent.jar'
        } finally { Pop-Location }
    } elseif (-not $NoBuild) {
        Info 'JDK не найден (нужен для сборки) — беру готовый dist\pzplus-agent.jar'
    }
    if (Test-Path $dist) { return $dist }
    throw 'Нет pzplus-agent.jar: установите JDK 17+ (например Temurin 21) или положите jar в dist\'
}

function Set-AgentVmArg($dir, $jarPath) {
    $json = Join-Path $dir 'ProjectZomboid64.json'
    if (-not (Test-Path $json)) { throw "Не найден $json" }
    $backup = "$json.pzplus-backup"
    if (-not (Test-Path $backup)) {
        Copy-Item $json $backup
        Info "Резервная копия: $backup"
    }
    $cfg = Get-Content -Raw $json | ConvertFrom-Json
    $rest = @($cfg.vmArgs | Where-Object { $_ -notmatch 'pzplus-agent' })
    $cfg.vmArgs = @("-javaagent:$jarPath") + $rest
    $text = $cfg | ConvertTo-Json -Depth 20
    # UTF-8 без BOM: лаунчер игры может не понять BOM.
    [System.IO.File]::WriteAllText($json, $text, (New-Object System.Text.UTF8Encoding $false))
    Info "vmArgs: добавлен -javaagent:$jarPath"
}

# --- 1. Папка игры ---
if (-not $GameDir) { $GameDir = Find-GameDir }
if (-not $GameDir -or -not (Test-Path (Join-Path $GameDir 'ProjectZomboid64.exe'))) {
    throw 'Не нашёл игру. Укажите путь: -GameDir "D:\SteamLibrary\steamapps\common\ProjectZomboid"'
}
Step "Игра в Steam: $GameDir"

# --- 2. Копия игры ---
if ($InPlace) {
    $PlayDir = $GameDir
    Write-Warning 'Режим -InPlace: патчится Steam-версия. После обновления игры запустите скрипт снова.'
} else {
    $PlayDir = $TargetDir
    if ($Recopy -or -not (Test-Path (Join-Path $PlayDir 'ProjectZomboid64.exe'))) {
        Step "Копирую игру в $PlayDir (несколько ГБ, подождите)"
        & robocopy $GameDir $PlayDir /MIR /NFL /NDL /NJH /NJS /NP | Out-Null
        if ($LASTEXITCODE -ge 8) { throw "robocopy завершился с ошибкой $LASTEXITCODE" }
    } else {
        Step "Копия игры уже есть: $PlayDir (для обновления: -Recopy)"
    }
    # Без steam_appid.txt Steam может перезапустить игру из своей папки, а не из копии.
    $appIdFile = Join-Path $PlayDir 'steam_appid.txt'
    if (-not (Test-Path $appIdFile)) { Set-Content -Path $appIdFile -Value $PZAppId -NoNewline -Encoding ASCII }
}

# --- 3. Агент ---
$jar = Get-AgentJar
$jarDest = Join-Path $PlayDir 'pzplus-agent.jar'
Copy-Item $jar $jarDest -Force
Step "Агент: $jarDest"
Set-AgentVmArg $PlayDir $jarDest

# --- 4. Lua-мод ---
$modsDir = Join-Path $ZomboidDir 'mods'
$modDest = Join-Path $modsDir 'ProjectZomboidPlus'
New-Item -ItemType Directory -Force -Path $modsDir | Out-Null
if (Test-Path $modDest) { Remove-Item -Recurse -Force $modDest }
Copy-Item -Recurse $ModSrc $modDest
Step "Мод: $modDest"

# --- 5. Ярлык ---
if (-not $InPlace) {
    $lnk = Join-Path ([Environment]::GetFolderPath('Desktop')) 'PZ Plus.lnk'
    $sh = (New-Object -ComObject WScript.Shell).CreateShortcut($lnk)
    $sh.TargetPath = Join-Path $PlayDir 'ProjectZomboid64.exe'
    $sh.WorkingDirectory = $PlayDir
    $sh.Save()
    Step "Ярлык на рабочем столе: $lnk"
}

Write-Host ''
Write-Host 'Готово.' -ForegroundColor Green
Info '1. Откройте Steam (он нужен для лицензии).'
Info ($(if ($InPlace) { '2. Запустите игру из Steam.' } else { '2. Запустите игру ярлыком "PZ Plus" на рабочем столе.' }))
Info '3. Моды -> включите Project Zomboid Plus.'
Info "4. Проверка: в $ZomboidDir\console.txt строка '[PZPlus] engine patch ON'"
Info "   Отчёт движка для следующих патчей: $ZomboidDir\pzplus\engine-report.txt"
