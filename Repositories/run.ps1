param([Parameter(ValueFromRemainingArguments = $true)][string[]]$AppArgs)
$ErrorActionPreference = "Stop"
$repo = $PSScriptRoot
. (Join-Path $repo "scripts\jdk.ps1")

& (Join-Path $repo "build.ps1")
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$jdk = Find-Jdk
$java = Join-Path $jdk "bin\java.exe"
$jar = Join-Path $repo "build\dist\JAVEvolution.jar"
& $java -jar $jar @AppArgs
