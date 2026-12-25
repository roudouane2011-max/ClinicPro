# Creates the ClinicPro-App logon task for the installed copy.
# Called by the installer ([Run]); -InstallDir is the {app} folder.
param([string]$InstallDir)
schtasks /Create /TN 'ClinicPro-App' /TR "powershell -ExecutionPolicy Bypass -File `"$InstallDir\ClinicPro.ps1`"" /SC ONLOGON /RL HIGHEST /F
