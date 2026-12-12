param(
    [switch]$DryRun,
    [string]$ReleaseType = "",
    [switch]$SkipPrompt
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root "publish.env"

$required = @(
    "MODRINTH_TOKEN",
    "MODRINTH_ID",
    "CURSEFORGE_TOKEN",
    "CURSEFORGE_SLUG",
    "CURSEFORGE_ID"
)

# 读 publish.env（KEY=VALUE，支持 # 注释和引号）；已存在的环境变量不覆盖
if (Test-Path $envFile) {
    Get-Content $envFile -Encoding utf8 | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and $line -match '^([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
            $key = $matches[1]
            $value = $matches[2].Trim().Trim('"').Trim("'")
            if ($value -and -not [Environment]::GetEnvironmentVariable($key)) {
                Set-Item -Path ("env:" + $key) -Value $value
            }
        }
    }
}

$missing = @()
foreach ($name in $required) {
    if (-not [Environment]::GetEnvironmentVariable($name)) { $missing += $name }
}
if ($missing.Count -gt 0) {
    Write-Host ""
    Write-Host "缺少这些值：$($missing -join ', ')" -ForegroundColor Yellow
    Write-Host "填进 $envFile（模板：publish.env.example），或先设成环境变量。" -ForegroundColor Yellow
    Write-Host ""
    exit 1
}

if (-not $SkipPrompt) {
    if (-not $ReleaseType) {
        Write-Host "`n请选择 Release 类型:" -ForegroundColor Cyan
        Write-Host " [1] Stable (稳定版)"
        Write-Host " [2] Beta   (测试版)"
        Write-Host " [3] Alpha  (内测版)"

        do {
            $choice = Read-Host "输入数字 (1/2/3，默认 1)"
            if ([string]::IsNullOrWhiteSpace($choice)) { $choice = "1" }

            switch ($choice) {
                "1" { $ReleaseType = "STABLE"; break }
                "2" { $ReleaseType = "BETA";   break }
                "3" { $ReleaseType = "ALPHA";  break }
                default { Write-Host "无效输入，请重新输入。" -ForegroundColor Red }
            }
        } while ($ReleaseType -notin @("STABLE", "BETA", "ALPHA"))
    }

    $publishState = if ($DryRun) { "否 (DryRun)" } else { "是" }
    Write-Host "`n即将执行以下操作:" -ForegroundColor Yellow
    Write-Host " - Release 类型 : $ReleaseType"
    Write-Host " - 实际上传    : $publishState"

    $confirm = Read-Host "确认继续? (y/N)"
    if ($confirm -notmatch "^[Yy]$") {
        Write-Host "已取消发布。" -ForegroundColor Yellow
        exit 0
    }
}
if ($ReleaseType) { $env:RELEASE_TYPE = $ReleaseType.ToUpper() }

    # 二次确认
    $publishState = if ($DryRun) { "否 (DryRun)" } else { "是" }
    Write-Host "`n即将执行以下操作:" -ForegroundColor Yellow
    Write-Host " - Release 类型 : $ReleaseType"
    Write-Host " - 实际上传    : $publishState"

    $confirm = Read-Host "确认继续? (y/N)"
    if ($confirm -notmatch "^[Yy]$") {
        Write-Host "已取消发布。" -ForegroundColor Yellow
        exit 0
    }


if ($ReleaseType) { $env:RELEASE_TYPE = $ReleaseType }
$env:DO_PUBLISH = if ($DryRun) { "false" } else { "true" }

Write-Host ""
Write-Host "Modrinth 项目 : $env:MODRINTH_ID"
Write-Host "CurseForge 项目: $env:CURSEFORGE_ID ($env:CURSEFORGE_SLUG)"
Write-Host "DO_PUBLISH   : $env:DO_PUBLISH"
Write-Host "RELEASE_TYPE : $([Environment]::GetEnvironmentVariable('RELEASE_TYPE'))"
Write-Host ""

& (Join-Path $root "gradlew.bat") publishMods --console=plain
exit $LASTEXITCODE
