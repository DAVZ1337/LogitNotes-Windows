# Installs the package layout for the current user, opens the app and checks where it keeps its data.
# Meant for the build server: it turns on developer mode.
$ErrorActionPreference = 'Stop'
$layout = Resolve-Path "$PSScriptRoot\..\..\build\msix\layout"
$data = "$env:APPDATA\LogitNotes"
if (Test-Path $data) { throw "$data already exists" }
reg add 'HKLM\SOFTWARE\Microsoft\Windows\CurrentVersion\AppModelUnlock' /t REG_DWORD /f /v AllowDevelopmentWithoutDevLicense /d 1 | Out-Null
Add-AppxPackage -Register "$layout\AppxManifest.xml"
$package = Get-AppxPackage LogitProject.LogitNotes
Start-Process "shell:AppsFolder\$($package.PackageFamilyName)!LogitNotes"
$limit = (Get-Date).AddSeconds(60)
while (-not (Get-Process LogitNotes -ErrorAction SilentlyContinue | Where-Object MainWindowTitle -eq 'LogitNotes')) {
    if ((Get-Date) -gt $limit) { throw 'The window did not open' }
    Start-Sleep 1
}
$request = "$env:TEMP\mcp.json"
[IO.File]::WriteAllText($request, '{"jsonrpc":"2.0","id":1,"method":"tools/list"}' + "`n")
$tools = cmd /c "`"$env:LOCALAPPDATA\Microsoft\WindowsApps\LogitNotes.exe`" --mcp < `"$request`""
if ("$tools" -notmatch 'read_note') { throw "The MCP server did not answer: $tools" }
Get-Process LogitNotes | Stop-Process -Force
Start-Sleep 2
Remove-AppxPackage $package.PackageFullName
# This process is outside the package, so it only sees files that were really written there
if (-not (Test-Path "$data\.lock")) { throw 'Uninstalling the app deletes its data' }
'The app opens and its data survives uninstalling it.'
