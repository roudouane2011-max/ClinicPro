# Stops and removes the ClinicPro-App task on uninstall, and stops the
# installed app's own processes first: ending the scheduled task kills the
# PowerShell launcher, but its java.exe / electron.exe children survive as
# orphans and keep the jar + DB open, so the uninstaller cannot delete the
# install dir. Only processes belonging to THIS install dir are touched
# (matched on the literal install path in their command line) — a dev copy
# or another Java app is never killed.
# Errors are ignored: the task may already be gone.
param([string]$InstallDir)
schtasks /End /TN 'ClinicPro-App' 2>$null
Start-Sleep -Seconds 2
if ($InstallDir) {
    $targets = @('java.exe', 'electron.exe')
    foreach ($name in $targets) {
        Get-CimInstance Win32_Process -Filter "Name='$name'" -ErrorAction SilentlyContinue |
            Where-Object { ($_.CommandLine -and $_.CommandLine.Contains($InstallDir)) -or ($_.ExecutablePath -and $_.ExecutablePath.StartsWith($InstallDir, [System.StringComparison]::OrdinalIgnoreCase)) } |
            ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force -ErrorAction Stop } catch {} }
    }
    # Give the processes a moment to release the jar + DB files.
    for ($i = 0; $i -lt 10; $i++) {
        $left = Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='electron.exe'" -ErrorAction SilentlyContinue |
            Where-Object { ($_.CommandLine -and $_.CommandLine.Contains($InstallDir)) -or ($_.ExecutablePath -and $_.ExecutablePath.StartsWith($InstallDir, [System.StringComparison]::OrdinalIgnoreCase)) }
        if (-not $left) { break }
        Start-Sleep -Seconds 1
    }
}
schtasks /Delete /TN 'ClinicPro-App' /F 2>$null
