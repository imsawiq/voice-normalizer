param(
    [int] $Attempts = 3
)

# Smoke-tests every target with both voice mods. A client that dies natively
# at startup (an NTSTATUS exit before any marker) is retried: some machines
# crash 26.x dev clients that way at random, with or without Voice Normalizer.

$ErrorActionPreference = "Stop"

$Versions = @("26.1.x", "26.2.x", "26.3.x", "26.4.x")
$Loaders = @("fabric", "neoforge")
$Voices = @("svc", "plasmo")
$Smoke = Join-Path $PSScriptRoot "smoke-version.ps1"
$Failures = @()

foreach ($Version in $Versions) {
    foreach ($Loader in $Loaders) {
        foreach ($Voice in $Voices) {
            $Target = "$Version-$Loader"
            $Passed = $false
            for ($Attempt = 1; $Attempt -le $Attempts -and -not $Passed; $Attempt++) {
                try {
                    & $Smoke $Target -Voice $Voice
                    $Passed = $true
                } catch {
                    $Message = $_.Exception.Message
                    $IsNativeCrash = $Message -match "exited before the smoke markers" -and $Message -match "NTSTATUS"
                    Write-Host "attempt $Attempt failed: $(($Message -split "`n")[0])"
                    if (-not $IsNativeCrash) {
                        break
                    }
                }
            }
            if (-not $Passed) {
                $Failures += "$Target $Voice"
            }
        }
    }
}

if ($Failures.Count -gt 0) {
    Write-Host "FAILED: $($Failures -join ', ')"
    exit 1
}
Write-Host "All $($Versions.Count * $Loaders.Count * $Voices.Count) smoke runs passed"
