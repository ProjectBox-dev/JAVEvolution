param([ValidateSet("a", "b", "c")][string]$IconStyle = "a")
$ErrorActionPreference = "Stop"
$repo = $PSScriptRoot
$project = Split-Path -Parent $repo
. (Join-Path $repo "scripts\jdk.ps1")

& (Join-Path $repo "build.ps1")
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$jdk = Find-Jdk
$java = Join-Path $jdk "bin\java.exe"
$jlink = Join-Path $jdk "bin\jlink.exe"
$jpackage = Join-Path $jdk "bin\jpackage.exe"
$classes = Join-Path $repo "build\classes"
$ico = Join-Path $repo "assets\icon\JAVEvolution.ico"

if (-not (Test-Path $ico)) {
    & $java -cp $classes javevolution.tools.IconTool --style $IconStyle
    if ($LASTEXITCODE -ne 0) { throw "Icon generation failed." }
}

$runtime = Join-Path $repo "build\runtime"
if (Test-Path $runtime) { Remove-Item -Recurse -Force $runtime }
Write-Host "Creating trimmed runtime..."
& $jlink --module-path (Join-Path $jdk "jmods") `
    --add-modules java.base,java.desktop,jdk.localedata `
    --strip-debug --no-header-files --no-man-pages `
    --output $runtime
if ($LASTEXITCODE -ne 0) { throw "jlink failed." }

$releases = Join-Path $project "Releases"
New-Item -ItemType Directory -Force -Path $releases | Out-Null
$appDir = Join-Path $releases "JAVEvolution"
if (Test-Path $appDir) { Remove-Item -Recurse -Force $appDir }

Write-Host "Packaging portable application..."
& $jpackage --type app-image `
    --name JAVEvolution `
    --dest $releases `
    --input (Join-Path $repo "build\dist") `
    --main-jar JAVEvolution.jar `
    --main-class javevolution.Main `
    --runtime-image $runtime `
    --icon $ico `
    --app-version 1.0.0 `
    --description "Portable creature evolution sandbox" `
    --vendor "ProjectBox" `
    --copyright "(c) 2026 ProjectBox" `
    --java-options "-Xmx3g" `
    --java-options "-Dfile.encoding=UTF-8"
if ($LASTEXITCODE -ne 0) { throw "jpackage failed." }

$fontsDir = Join-Path $repo "assets\fonts"
if (Test-Path $fontsDir) {
    Copy-Item -Path $fontsDir -Destination (Join-Path $appDir "fonts") -Recurse -Force
}
$notices = Join-Path $repo "THIRD_PARTY_NOTICES.txt"
if (Test-Path $notices) {
    Copy-Item -Path $notices -Destination (Join-Path $appDir "THIRD_PARTY_NOTICES.txt") -Force
}
$license = Join-Path $repo "LICENSE"
if (-not (Test-Path $license)) { $license = Join-Path $project "LICENSE" }
if (Test-Path $license) {
    Copy-Item -Path $license -Destination (Join-Path $appDir "LICENSE") -Force
}

$releaseReadme = Join-Path $repo "README.release.txt"
if (-not (Test-Path $releaseReadme)) { throw "README.release.txt was not found." }
Copy-Item -Path $releaseReadme -Destination (Join-Path $appDir "README.txt") -Force

$exe = Join-Path $appDir "JAVEvolution.exe"
if (-not (Test-Path $exe)) { throw "Packaging finished but the exe was not found." }
$sizeMb = [math]::Round(((Get-ChildItem $appDir -Recurse | Measure-Object -Property Length -Sum).Sum / 1MB), 1)
Write-Host ""
Write-Host "Packed: $exe"
Write-Host "Size:   $sizeMb MB"
