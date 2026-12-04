param(
    [ValidateSet("all", "core", "data", "springlab", "platform")]
    [string]$Module = "all"
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$modules = if ($Module -eq "all") {
    @("core", "data", "springlab", "platform")
} else {
    @($Module)
}
$failed = @()

foreach ($m in $modules) {
    $main = Join-Path $projectRoot "$m\src\main\java"
    $solution = Join-Path $projectRoot "solutions\$m\src\main\java"
    if (-not (Test-Path $solution)) {
        continue
    }

    $backup = Join-Path ([System.IO.Path]::GetTempPath()) "jst-$m-main-backup"
    if (Test-Path $backup) {
        Remove-Item $backup -Recurse -Force
    }
    Copy-Item -Path $main -Destination $backup -Recurse

    try {
        Get-ChildItem -Path $solution -Recurse -File | ForEach-Object {
            $relative = $_.FullName.Substring($solution.Length).TrimStart('\')
            $target = Join-Path $main $relative
            New-Item -ItemType Directory -Force -Path (Split-Path $target -Parent) | Out-Null
            Copy-Item $_.FullName $target -Force
        }

        Write-Host "=== ${m}: tests with reference solutions ===" -ForegroundColor Cyan
        & (Join-Path $projectRoot "gradlew.bat") ":$m`:test" --console=plain --rerun-tasks
        if ($LASTEXITCODE -ne 0) {
            throw "Tests failed for $m"
        }
    } catch {
        $failed += $m
        Write-Host $_.Exception.Message -ForegroundColor Red
    } finally {
        Remove-Item $main -Recurse -Force
        Copy-Item -Path $backup -Destination $main -Recurse
        Remove-Item $backup -Recurse -Force
    }
}

if ($failed.Count -gt 0) {
    throw "Failed modules: $($failed -join ', ')"
}
Write-Host "All reference solutions pass." -ForegroundColor Green
