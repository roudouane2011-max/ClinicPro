# ClinicPro launcher (EL GOLEA DEV) — installed copy only, ASCII safe, PS 5.1.
# Starts the backend (java -jar, working dir = run\) then opens the Electron
# shell. When the window closes, the backend is stopped too, so no orphan
# java process is left behind. The dev tree keeps its own run-app.ps1.
# No GUI popups here: this script also runs from the logon scheduled task,
# so failures go to run\app.log (stdout) and run\app-error.log (stderr).
$ErrorActionPreference = 'Stop'
$install = $PSScriptRoot
$runDir = Join-Path $install 'run'
$dataDir = Join-Path $runDir 'data'
New-Item -ItemType Directory -Force -Path $dataDir | Out-Null
$jar = Join-Path $install 'backend\clinicpro-backend-1.0.0-SNAPSHOT-exec.jar'
$log = Join-Path $runDir 'app.log'
$errLog = Join-Path $runDir 'app-error.log'
$electron = Join-Path $install 'desktop\electron\electron.exe'
$mainJs = Join-Path $install 'desktop\main.js'

if (-not (Test-Path $jar)) {
    Add-Content -Path $log -Value "ClinicPro backend jar not found: $jar"
    exit 1
}

# NOTE: PowerShell 5.1 Start-Process REFUSES to redirect stdout and stderr to
# the same file ("RedirectStandardOutput and RedirectStandardError are same")
# and throws before the process starts — so the two streams get two files.
$java = Start-Process -FilePath 'java' -ArgumentList "-jar `"$jar`"" `
    -WorkingDirectory $runDir -PassThru -NoNewWindow `
    -RedirectStandardOutput $log -RedirectStandardError $errLog

try {
    $up = $false
    for ($i = 0; $i -lt 60; $i++) {
        # curl, not Invoke-WebRequest: IWR false-negatives on the actuator
        # body (Items 3-4 lesson).
        $c = & curl.exe -s 'http://127.0.0.1:8096/actuator/health' 2>$null
        if ($c -like '*UP*') { $up = $true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $up) {
        Add-Content -Path $log -Value 'ClinicPro backend did not become healthy in 60s.'
        exit 1
    }
    if (Test-Path $electron) {
        & $electron $mainJs
    } else {
        Start-Process 'http://127.0.0.1:8096/'
    }
} finally {
    if ($java -and -not $java.HasExited) {
        Stop-Process -Id $java.Id -Force -ErrorAction SilentlyContinue
    }
}
