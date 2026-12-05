param([switch]$Clean)
$ErrorActionPreference = "Stop"
$repo = $PSScriptRoot
. (Join-Path $repo "scripts\jdk.ps1")

$jdk = Find-Jdk
$javac = Join-Path $jdk "bin\javac.exe"
$jarTool = Join-Path $jdk "bin\jar.exe"

$build = Join-Path $repo "build"
$classes = Join-Path $build "classes"
$dist = Join-Path $build "dist"

if ($Clean) {
    Remove-Item -Recurse -Force $classes, $dist -ErrorAction SilentlyContinue
}
New-Item -ItemType Directory -Force -Path $classes, $dist | Out-Null

$srcRoot = Join-Path $repo "src\main\java"
$sources = Get-ChildItem -Path $srcRoot -Recurse -Filter *.java
$argfile = Join-Path $build "sources.txt"
$lines = $sources | ForEach-Object { '"' + $_.FullName.Replace('\', '/') + '"' }
[System.IO.File]::WriteAllLines($argfile, $lines, (New-Object System.Text.UTF8Encoding($false)))

Write-Host "JDK: $jdk"
Write-Host "Compiling $($sources.Count) Java files..."
& $javac --release 21 -encoding UTF-8 -d $classes "@$argfile"
if ($LASTEXITCODE -ne 0) { throw "Compilation failed." }

$jar = Join-Path $dist "JAVEvolution.jar"
if (Test-Path $jar) { Remove-Item $jar -Force }
& $jarTool --create --file $jar --main-class javevolution.Main -C $classes .
if ($LASTEXITCODE -ne 0) { throw "Jar creation failed." }

Write-Host "Build OK: $jar"
