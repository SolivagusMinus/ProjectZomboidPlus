<#
.SYNOPSIS
  Отключает патч движка PZ Plus. Игра снова становится ванильной.

  powershell -ExecutionPolicy Bypass -File install\windows\uninstall.ps1 [-PlayDir <папка>] [-RemoveMod]

  -PlayDir   папка, где стоит агент (по умолчанию %USERPROFILE%\Games\PZ_Plus)
  -RemoveMod также удалить Lua-мод из %USERPROFILE%\Zomboid\mods
  Саму копию игры скрипт не удаляет — удалите папку вручную, если она не нужна.
#>
param(
    [string]$PlayDir = "$env:USERPROFILE\Games\PZ_Plus",
    [switch]$RemoveMod
)
$ErrorActionPreference = 'Stop'
$ZomboidDir = Join-Path $env:USERPROFILE 'Zomboid'

$json = Join-Path $PlayDir 'ProjectZomboid64.json'
if (Test-Path $json) {
    $cfg = Get-Content -Raw $json | ConvertFrom-Json
    $cfg.vmArgs = @($cfg.vmArgs | Where-Object { $_ -notmatch 'pzplus-agent' })
    [System.IO.File]::WriteAllText($json, ($cfg | ConvertTo-Json -Depth 20), (New-Object System.Text.UTF8Encoding $false))
    Write-Host "Убран -javaagent из $json"
} else {
    Write-Warning "Не найден $json"
}
Remove-Item -Force -ErrorAction SilentlyContinue (Join-Path $PlayDir 'pzplus-agent.jar')
Remove-Item -Force -ErrorAction SilentlyContinue (Join-Path $ZomboidDir 'Lua\pzplus\engine_status.txt')

if ($RemoveMod) {
    $mod = Join-Path $ZomboidDir 'mods\ProjectZomboidPlus'
    if (Test-Path $mod) { Remove-Item -Recurse -Force $mod; Write-Host "Удалён мод $mod" }
}
Write-Host 'Готово: патч движка отключён.' -ForegroundColor Green
