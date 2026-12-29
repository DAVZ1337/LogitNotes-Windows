# Builds the MSIX package for the Microsoft Store from the output of `gradlew createDistributable`.
# The Store signs it. The identity comes from Partner Center, under "Product identity".
param(
    [string]$BuildDir = "$PSScriptRoot\..\..\build",
    [string]$MakeAppx
)
$identity = 'LogitProject.LogitNotes'
$publisher = 'CN=5F2824CA-DF8A-4C37-99C8-4C013D1C46EF'
$publisherName = 'LogitProject'
$displayName = 'LogitNotes'
$ErrorActionPreference = 'Stop'
$root = Resolve-Path "$PSScriptRoot\..\.."
$version = [regex]::Match((Get-Content "$root\build.gradle.kts" -Raw), '(?m)^version = "([\d.]+)"').Groups[1].Value
$layout = "$BuildDir\msix\layout"
if (Test-Path "$BuildDir\msix") { Remove-Item "$BuildDir\msix" -Recurse -Force }
New-Item -ItemType Directory -Force "$layout\Assets" | Out-Null
Copy-Item "$BuildDir\compose\binaries\main\app\LogitNotes\*" $layout -Recurse

Add-Type -AssemblyName System.Drawing
$source = [System.Drawing.Image]::FromFile("$root\src\main\resources\icon.png")
foreach ($image in @{ StoreLogo = 50; Square44x44Logo = 44; Square150x150Logo = 150 }.GetEnumerator()) {
    $bitmap = New-Object System.Drawing.Bitmap $image.Value, $image.Value
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.InterpolationMode = 'HighQualityBicubic'
    $graphics.DrawImage($source, 0, 0, $image.Value, $image.Value)
    $bitmap.Save("$layout\Assets\$($image.Key).png", [System.Drawing.Imaging.ImageFormat]::Png)
    $graphics.Dispose(); $bitmap.Dispose()
}
$source.Dispose()

$manifest = [IO.File]::ReadAllText("$PSScriptRoot\AppxManifest.xml")
$values = @{ identity = $Identity; publisher = $Publisher; publisherName = $PublisherName; displayName = $DisplayName; version = "$version.0" }
foreach ($value in $values.GetEnumerator()) {
    $manifest = $manifest.Replace("{$($value.Key)}", [Security.SecurityElement]::Escape($value.Value))
}
[IO.File]::WriteAllText("$layout\AppxManifest.xml", $manifest)

if (-not $MakeAppx) {
    $MakeAppx = Get-ChildItem "${env:ProgramFiles(x86)}\Windows Kits\10\bin\*\x64\makeappx.exe" |
        Sort-Object FullName | Select-Object -Last 1 -ExpandProperty FullName
}
if (-not $MakeAppx) { throw 'makeappx.exe is missing. Install the Windows SDK.' }
& $MakeAppx pack /o /d $layout /p "$BuildDir\msix\LogitNotes-$version.msix"
if ($LASTEXITCODE -ne 0) { throw "makeappx failed with code $LASTEXITCODE" }
