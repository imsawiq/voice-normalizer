param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string] $Target,

    [ValidateSet("svc", "plasmo")]
    [string] $Voice = "svc",

    [int] $TimeoutSeconds = 240
)

# Starts the dev client of one target with one voice mod and waits until
# Voice Normalizer is up, hooked into the voice mod, and the sound engine runs.
# Fails on a crash, a mixin error, or when the markers never show up.

$ErrorActionPreference = "Stop"

$Root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$Gradle = Join-Path $Root "gradlew.bat"
$Log = Join-Path $Root "run\$Target\logs\latest.log"
$SmokeDirectory = Join-Path $Root "build\smoke"
$Stdout = Join-Path $SmokeDirectory "$Target-$Voice.stdout.log"
$Stderr = Join-Path $SmokeDirectory "$Target-$Voice.stderr.log"
$HookMarker = if ($Voice -eq "plasmo") { "Normalizing Plasmo Voice" } else { "Normalizing Simple Voice Chat" }
$StartedAt = Get-Date

New-Item -ItemType Directory -Path $SmokeDirectory -Force | Out-Null
Remove-Item -LiteralPath $Stdout, $Stderr -Force -ErrorAction SilentlyContinue

Write-Host "Runtime smoke: $Target with $Voice"
$Process = Start-Process `
    -FilePath $Gradle `
    -ArgumentList @("--configure-on-demand", "--console=plain", "-Pvoice=$Voice", ":${Target}:runClient") `
    -WorkingDirectory $Root `
    -WindowStyle Hidden `
    -RedirectStandardOutput $Stdout `
    -RedirectStandardError $Stderr `
    -PassThru

function Stop-ProcessTree([int] $RootProcessId) {
    $AllProcesses = Get-CimInstance Win32_Process
    $Ids = [System.Collections.Generic.List[int]]::new()

    function Add-Children([int] $ParentProcessId) {
        foreach ($Child in $AllProcesses | Where-Object ParentProcessId -eq $ParentProcessId) {
            Add-Children $Child.ProcessId
            $Ids.Add($Child.ProcessId)
        }
    }

    Add-Children $RootProcessId
    $Ids.Add($RootProcessId)
    foreach ($Id in $Ids) {
        Stop-Process -Id $Id -Force -ErrorAction SilentlyContinue
    }
}

function Get-Tail {
    if (Test-Path $Log) { (Get-Content $Log -Tail 40) -join [Environment]::NewLine } else { "No Minecraft log was created." }
}

try {
    $Deadline = $StartedAt.AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $Deadline) {
        if ((Test-Path $Log) -and (Get-Item $Log).LastWriteTime -ge $StartedAt.AddSeconds(-2)) {
            $Contents = Get-Content $Log -Raw -ErrorAction SilentlyContinue
            if ($Contents -match "Mixin apply failed|MixinTransformerError|The game crashed|Could not guard") {
                throw "Fatal error in $Log`n$(Get-Tail)"
            }
            $IsReady = $Contents -match "Voice Normalizer ready"
            $IsHooked = $Contents -match [regex]::Escape($HookMarker)
            $HasSound = $Contents -match "OpenAL initialized|Sound engine started"
            if ($IsReady -and $IsHooked -and $HasSound) {
                Write-Host "PASS $Target $Voice"
                return
            }
        }

        if ($Process.HasExited) {
            $Exit = if (Test-Path $Stdout) { (Select-String -Path $Stdout -Pattern "NTSTATUS[^)]*" | Select-Object -First 1).Matches.Value } else { "" }
            throw "Client exited before the smoke markers for $Target $Voice. $Exit`n$(Get-Tail)"
        }

        Start-Sleep -Seconds 1
        $Process.Refresh()
    }

    throw "Timed out after $TimeoutSeconds seconds waiting for $Target $Voice.`n$(Get-Tail)"
} finally {
    Stop-ProcessTree $Process.Id
}
