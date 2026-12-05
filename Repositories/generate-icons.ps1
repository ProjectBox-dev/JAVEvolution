param([ValidateSet("a", "b", "c")][string]$Style = "a")
$ErrorActionPreference = "Stop"
$repo = $PSScriptRoot
. (Join-Path $repo "scripts\jdk.ps1")

& (Join-Path $repo "build.ps1")
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$jdk = Find-Jdk
$java = Join-Path $jdk "bin\java.exe"
$classes = Join-Path $repo "build\classes"
& $java -cp $classes javevolution.tools.IconTool --style $Style
exit $LASTEXITCODE
